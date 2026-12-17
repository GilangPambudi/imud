package dev.pambudi.imud.engine

import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.URLDecoder

/** A pretend instagram.com: profile 42 with [followers] followers (ids 1000+) and [following] following (ids 2000+). */
private class FakeIg(val followers: Int = 30, val following: Int = 20, val searchCap: Int = Int.MAX_VALUE) : Transport {
    override val name = "fake"
    val paths = mutableListOf<String>()
    var resets = 0

    /** Return a result to answer a request yourself, throw to fail it, or null for the normal answer. */
    var hook: (String) -> HttpResult? = { null }

    override suspend fun get(path: String, timeoutMs: Long): HttpResult {
        paths += path
        hook(path)?.let { return it }
        return answer(path)
    }

    override suspend fun reset() {
        resets++
    }

    fun ok(path: String, body: String, status: Int = 200) = HttpResult(status, "https://www.instagram.com$path", body)

    fun answer(path: String): HttpResult {
        if (path.startsWith("/api/v1/users/web_profile_info/")) {
            return ok(
                path,
                """{"data":{"user":{"id":"42","username":"me","full_name":"Me","is_private":false,
                    "edge_followed_by":{"count":$followers},"edge_follow":{"count":$following}}}}""",
            )
        }
        val m = Regex("/api/v1/friendships/(\\d+)/(followers|following)/\\?(.*)").find(path) ?: return ok(path, "<html></html>", 404)
        val kind = m.groupValues[2]
        val q = m.groupValues[3].split("&").associate {
            val (k, v) = it.split("=", limit = 2)
            k to URLDecoder.decode(v, "UTF-8")
        }
        val total = if (kind == "followers") followers else following
        val base = if (kind == "followers") 1000 else 2000
        val prefix = if (kind == "followers") "f" else "g"
        val users = JSONArray()
        val body = JSONObject()
        val query = q["query"]
        if (query != null) {
            (0 until total).filter { "$prefix$it".startsWith(query) }.take(searchCap).forEach { users.put(user(base + it, "$prefix$it")) }
        } else {
            val count = q.getValue("count").toInt()
            val start = q["max_id"]?.toInt() ?: 0
            (start until minOf(start + count, total)).forEach { users.put(user(base + it, "$prefix$it")) }
            if (start + count < total) body.put("next_max_id", (start + count).toString())
        }
        body.put("users", users).put("status", "ok")
        return ok(path, body.toString())
    }

    private fun user(id: Int, username: String) = JSONObject().put("pk", id).put("username", username).put("full_name", "")

    fun listPaths(kind: String) = paths.filter { it.contains("/friendships/42/$kind/") }
}

private class Recorder : EngineListener {
    val users = mutableMapOf("followers" to mutableListOf<String>(), "following" to mutableListOf())
    val cursors = mutableMapOf("followers" to mutableListOf<String>(), "following" to mutableListOf())
    val phases = mutableListOf<String>()
    val log = mutableListOf<String>()

    override fun onPage(kind: String, users: List<IgUser>) {
        this.users.getValue(kind) += users.map { it.id }
    }

    override fun onCursor(kind: String, cursor: String) {
        cursors.getValue(kind) += cursor
    }

    override fun onState(state: EngineState) {
        if (phases.lastOrNull() != state.phase) phases += state.phase
    }
}

class IgEngineTest {
    private val cfg = FetchConfig(pauseMinMs = 1_000, pauseMaxMs = 1_000, gapSearch = false)

    private fun TestScope.engine(
        ig: FakeIg,
        rec: Recorder,
        config: FetchConfig = cfg,
        online: MutableStateFlow<Boolean>? = null,
        budget: RequestBudget? = null,
    ) = IgEngine(config, ig, online, rec, EngineLog { level, msg -> rec.log += "$level $msg" }, now = { testScheduler.currentTime }, budget = budget)

    /** Followers paging ends after the first page, so the rest has to come from search. */
    private fun FakeIg.pagingStopsEarly() {
        hook = { p -> if (p.contains("/followers/") && p.contains("max_id")) ok(p, """{"users":[],"status":"ok"}""") else null }
    }

    private suspend fun expectError(code: String, block: suspend () -> Unit) {
        try {
            block()
            fail("expected IgError $code")
        } catch (e: IgError) {
            assertEquals(code, e.code)
        }
    }

    @Test
    fun pagesThroughBothLists() = runTest {
        val ig = FakeIg()
        val rec = Recorder()
        val r = engine(ig, rec).run(RunInput(userId = "42", username = "me"))
        assertEquals(30, r.followersFetched)
        assertEquals(20, r.followingFetched)
        assertTrue(r.complete)
        assertEquals(listOf("12", "24", Db.CURSOR_DONE), rec.cursors["followers"])
        assertEquals(listOf("12", Db.CURSOR_DONE), rec.cursors["following"])
        assertFalse(ig.listPaths("followers").first().contains("max_id"))
        assertTrue(ig.listPaths("followers").all { it.contains("search_surface=follow_list_page") })
        assertEquals(30, rec.users.getValue("followers").toSet().size)
    }

    @Test
    fun retriesAfterTheConnectionDrops() = runTest {
        val ig = FakeIg()
        var drops = 2
        ig.hook = { p -> if (p.contains("max_id=12") && p.contains("followers") && drops-- > 0) throw TransportException("io", "connection reset") else null }
        val rec = Recorder()
        val r = engine(ig, rec).run(RunInput(userId = "42", username = "me"))
        assertTrue(r.complete)
        assertEquals(30, r.followersFetched)
        assertTrue(rec.log.any { it.contains("retry 1/6") })
        assertTrue(rec.log.any { it.contains("retry 2/6") })
        assertTrue("retry" in rec.phases)
    }

    @Test
    fun serverErrorsAreRetriedToo() = runTest {
        val ig = FakeIg()
        var errors = 1
        ig.hook = { p -> if (p.contains("/following/") && errors-- > 0) ig.ok(p, "<html>oops</html>", 502) else null }
        val r = engine(ig, Recorder()).run(RunInput(userId = "42", username = "me"))
        assertTrue(r.complete)
    }

    @Test
    fun givesUpAfterTheRetryLimit() = runTest {
        val ig = FakeIg()
        ig.hook = { p -> if (p.contains("/friendships/")) throw TransportException("timeout", "no answer") else null }
        expectError("network") { engine(ig, Recorder()).run(RunInput(userId = "42", username = "me")) }
        assertEquals(cfg.maxRetries + 1, ig.listPaths("followers").size)
        assertTrue("a stuck connection is reset", ig.resets > 0)
    }

    @Test
    fun restsOn429AndGoesOn() = runTest {
        val ig = FakeIg()
        var limited = 1
        ig.hook = { p -> if (p.contains("max_id=24") && limited-- > 0) ig.ok(p, "{}", 429) else null }
        val rec = Recorder()
        val r = engine(ig, rec).run(RunInput(userId = "42", username = "me"))
        assertTrue(r.complete)
        assertTrue("rest" in rec.phases)
    }

    @Test
    fun stopsWhenInstagramKeepsLimiting() = runTest {
        val ig = FakeIg()
        ig.hook = { p -> if (p.contains("/friendships/")) ig.ok(p, "{}", 429) else null }
        expectError("rate_limited") { engine(ig, Recorder(), cfg.copy(maxRests = 2)).run(RunInput(userId = "42", username = "me")) }
        assertEquals(3, ig.listPaths("followers").size)
    }

    @Test
    fun continuesFromTheSavedCursor() = runTest {
        val ig = FakeIg()
        val rec = Recorder()
        val input = RunInput(
            userId = "42", username = "me",
            followers = (1000 until 1024).map { it.toString() }.toSet(),
            following = (2000 until 2020).map { it.toString() }.toSet(),
            cursorFollowers = "24",
            cursorFollowing = Db.CURSOR_DONE,
        )
        val r = engine(ig, rec).run(input)
        assertEquals(30, r.followersFetched)
        assertEquals(20, r.followingFetched)
        assertTrue(r.complete)
        assertEquals(1, ig.listPaths("followers").size)
        assertTrue(ig.listPaths("followers").first().contains("max_id=24"))
        assertTrue(ig.listPaths("following").isEmpty())
        assertEquals(6, rec.users.getValue("followers").size)
    }

    @Test
    fun aRejectedCursorStartsFromTheTop() = runTest {
        val ig = FakeIg()
        ig.hook = { p -> if (p.contains("max_id=stale")) ig.ok(p, """{"status":"fail","message":"bad cursor"}""", 400) else null }
        val r = engine(ig, Recorder()).run(
            RunInput(userId = "42", username = "me", followers = setOf("1000", "1001"), cursorFollowers = "stale"),
        )
        assertEquals(30, r.followersFetched)
        assertTrue(r.complete)
    }

    @Test
    fun theLoginPageMeansSignedOut() = runTest {
        val ig = FakeIg()
        ig.hook = { p -> if (p.contains("/friendships/")) HttpResult(200, "https://www.instagram.com/accounts/login/", "<html/>") else null }
        expectError("not_logged_in") { engine(ig, Recorder()).run(RunInput(userId = "42", username = "me")) }
    }

    @Test
    fun webPagesInsteadOfDataMeanSignedOut() = runTest {
        val ig = FakeIg()
        ig.hook = { p -> if (p.contains("/friendships/")) ig.ok(p, "<html>login</html>") else null }
        expectError("not_logged_in") { engine(ig, Recorder()).run(RunInput(userId = "42", username = "me")) }
        assertEquals(3, ig.listPaths("followers").size)
    }

    @Test
    fun profileComesFromThePageFirst() = runTest {
        val ig = FakeIg()
        ig.hook = { p ->
            if (p == "/me/") {
                ig.ok(
                    p,
                    """<html><meta property="og:description" content="30 Followers, 20 Following, 5 Posts - Me (@me)" />
                       <meta property="og:title" content="Me (@me) • Instagram" /> "profile_id":"42" </html>""",
                )
            } else {
                null
            }
        }
        val r = engine(ig, Recorder()).run(RunInput(userId = "42", username = "me"))
        assertEquals(30, r.followersTotal)
        assertEquals(20, r.followingTotal)
        assertTrue(r.complete)
        assertTrue(ig.paths.none { it.startsWith("/api/v1/users/web_profile_info/") })
    }

    @Test
    fun profileFallsBackToTheApi() = runTest {
        // FakeIg answers the profile page with 404, the API with the profile.
        val rec = Recorder()
        val r = engine(FakeIg(), rec).run(RunInput(userId = "42", username = "me"))
        assertEquals(30, r.followersTotal)
        assertTrue(r.complete)
        assertTrue(rec.log.any { it.contains("trying the profile API") })
    }

    @Test
    fun stopsPagingWhenInstagramRepeatsTheList() = runTest {
        val ig = FakeIg(followers = 300)
        // After two real pages, every page is the first page again with a new cursor, forever.
        ig.hook = { p ->
            val maxId = Regex("max_id=(\\d+)").find(p)?.groupValues?.get(1)?.toInt()
            if (p.contains("/followers/") && maxId != null && maxId >= 24) {
                val again = ig.answer(p.replace("max_id=$maxId", "max_id=0"))
                val body = JSONObject(again.text).put("next_max_id", (maxId + 12).toString())
                ig.ok(p, body.toString())
            } else {
                null
            }
        }
        var repeated = ""
        val rec = object : EngineListener {
            override fun onRepeating(kind: String) {
                repeated = kind
            }
        }
        val log = mutableListOf<String>()
        val r = IgEngine(cfg, ig, null, rec, EngineLog { _, m -> log += m }, now = { testScheduler.currentTime })
            .run(RunInput(userId = "42", username = "me"))
        assertEquals("followers", repeated)
        assertEquals(24, r.followersFetched)
        assertFalse(r.complete)
        assertEquals(6, ig.listPaths("followers").size)
        assertTrue(log.any { it.contains("repeating this list") })
    }

    @Test
    fun waitsWhileOfflineAndGoesOn() = runTest {
        val ig = FakeIg()
        val online = MutableStateFlow(true)
        var dropped = false
        ig.hook = { p ->
            if (!dropped && p.contains("max_id=12")) {
                dropped = true
                online.value = false
                launch {
                    delay(90_000)
                    online.value = true
                }
                throw TransportException("io", "network unreachable")
            }
            null
        }
        val rec = Recorder()
        val r = engine(ig, rec, online = online).run(RunInput(userId = "42", username = "me"))
        assertTrue(r.complete)
        assertTrue("offline" in rec.phases)
        assertTrue(rec.log.any { it.contains("back online") })
    }

    @Test
    fun givesUpWhenOfflineTooLong() = runTest {
        val online = MutableStateFlow(false)
        expectError("network") {
            engine(FakeIg(), Recorder(), cfg.copy(offlineWaitMs = 60_000), online).run(RunInput(userId = "42", username = "me"))
        }
    }

    @Test
    fun fillsGapsBySearch() = runTest {
        val ig = FakeIg(followers = 30)
        // Paging stops early at 12: the rest has to come from the prefix search.
        ig.hook = { p -> if (p.contains("/followers/") && p.contains("max_id")) ig.ok(p, """{"users":[],"status":"ok"}""") else null }
        val r = engine(ig, Recorder(), cfg.copy(gapSearch = true)).run(RunInput(userId = "42", username = "me"))
        assertEquals(30, r.followersFetched)
        assertTrue(r.complete)
    }

    @Test
    fun searchSplitsAFullAnswerOneLetterDeeper() = runTest {
        // 100 followers f0..f99; a search answers at most 20, so "f" alone cannot reach them all.
        val ig = FakeIg(followers = 100, searchCap = 20).apply { pagingStopsEarly() }
        val r = engine(ig, Recorder(), cfg.copy(gapSearch = true, maxSearches = 80)).run(RunInput(userId = "42", username = "me"))
        assertTrue(r.followersFetched >= 98)
        assertTrue(ig.paths.any { it.contains("query=f1&") })
    }

    @Test
    fun searchStopsWhenItFindsNobodyNew() = runTest {
        val ig = FakeIg(followers = 30)
        ig.hook = { p ->
            when {
                p.contains("/followers/") && p.contains("query=") -> ig.ok(p, """{"users":[],"status":"ok"}""")
                p.contains("/followers/") && p.contains("max_id") -> ig.ok(p, """{"users":[],"status":"ok"}""")
                else -> null
            }
        }
        val rec = Recorder()
        val r = engine(ig, rec, cfg.copy(gapSearch = true)).run(RunInput(userId = "42", username = "me"))
        assertEquals(12, r.followersFetched)
        assertEquals(8, ig.paths.count { it.contains("/followers/") && it.contains("query=") })
        assertTrue(rec.log.any { it.contains("hidden or deactivated") })
    }

    @Test
    fun searchGoesOnFromTheTriedPrefixes() = runTest {
        val ig = FakeIg(followers = 100, searchCap = 20).apply { pagingStopsEarly() }
        val tried = "abcdefghijklmnopqrstuvwxyz0123456789_.".associate { it.toString() to (it == 'f') }
        val saved = mutableMapOf<String, Boolean>()
        val rec = object : EngineListener {
            override fun onSearched(kind: String, all: Map<String, Boolean>) {
                if (kind == "followers") saved.putAll(all)
            }
        }
        IgEngine(cfg.copy(gapSearch = true, maxSearches = 5), ig, null, rec, EngineLog { _, _ -> }, now = { testScheduler.currentTime })
            .run(RunInput(userId = "42", username = "me", cursorFollowers = Db.CURSOR_DONE, searchedFollowers = tried))
        val searches = ig.paths.filter { it.contains("/followers/") && it.contains("query=") }
        assertEquals(5, searches.size)
        assertTrue("no single letter again", searches.none { Regex("query=[a-z0-9_.]&").containsMatchIn(it) })
        assertTrue(searches.first().contains("query=fa&"))
        assertTrue(saved.keys.containsAll(listOf("f", "fa")))
    }

    @Test
    fun theHourlyCapWaitsInsteadOfFailing() = runTest {
        val ig = FakeIg()
        val rec = Recorder()
        val budget = RequestBudget(4)
        val r = engine(ig, rec, budget = budget).run(RunInput(userId = "42", username = "me"))
        assertTrue(r.complete)
        assertTrue("cooldown" in rec.phases)
        assertTrue(rec.log.any { it.contains("hourly limit of") })
        assertTrue(testScheduler.currentTime >= RequestBudget.HOUR_MS)
    }

    @Test
    fun budgetCountsOnlyTheLastHour() {
        val b = RequestBudget(2, load = { listOf(0L, 1_000L) })
        assertTrue(b.waitMs(10_000) > 0)
        assertEquals(0L, b.waitMs(RequestBudget.HOUR_MS + 2_000))
        assertEquals(0L, RequestBudget(0).waitMs(0))
    }

    @Test
    fun helpers() {
        assertTrue(IgEngine.isComplete(0, 0))
        assertTrue(IgEngine.isComplete(98, 100))
        assertFalse(IgEngine.isComplete(97, 100))
        assertTrue(IgEngine.isComplete(2, 3).not())
        assertEquals(1200, IgEngine.parseCount("1,2 rb"))
        assertEquals(1234, IgEngine.parseCount("1.234"))
        assertEquals(5000, IgEngine.parseCount("5K"))
        assertEquals(2_500_000, IgEngine.parseCount("2,5 jt"))
    }
}
