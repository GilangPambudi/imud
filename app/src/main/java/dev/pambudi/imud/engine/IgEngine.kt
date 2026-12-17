package dev.pambudi.imud.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgUser
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * Why a run stopped. Codes: cancelled, checkpoint, not_logged_in, rate_limited, not_found, private,
 * network, username_unknown, stall, unknown.
 */
class IgError(val code: String, message: String) : Exception(message)

data class IgProfile(
    val userId: String,
    val username: String,
    val fullName: String,
    val followers: Int,
    val following: Int,
    val isVerified: Boolean,
    val isPrivate: Boolean,
    val picUrl: String,
)

/** Where a run starts: ids already saved and the pagination cursor of each list (see [Db.CURSOR_DONE]). */
data class RunInput(
    val userId: String?,
    val username: String?,
    val followers: Set<String> = emptySet(),
    val following: Set<String> = emptySet(),
    val cursorFollowers: String? = null,
    val cursorFollowing: String? = null,
    /** Prefixes the gap search already tried: prefix to "the answer was full" (worth splitting). */
    val searchedFollowers: Map<String, Boolean> = emptyMap(),
    val searchedFollowing: Map<String, Boolean> = emptyMap(),
)

data class RunResult(
    val followersFetched: Int,
    val followingFetched: Int,
    val followersTotal: Int,
    val followingTotal: Int,
    val complete: Boolean,
)

/** phase: profile, followers, following, search, rest, retry, offline. */
data class EngineState(
    val phase: String,
    val waitLeftMs: Long = 0,
    val attempt: Int = 0,
    val maxAttempts: Int = 0,
    val rests: Int = 0,
    val maxRests: Int = 0,
)

interface EngineListener {
    fun onProfile(profile: IgProfile) {}
    fun onPage(kind: String, users: List<IgUser>) {}
    fun onCursor(kind: String, cursor: String) {}

    /** Paging of [kind] stopped because Instagram kept serving pages already seen. */
    fun onRepeating(kind: String) {}

    /** One gap search done; [all] holds every prefix tried so far for this list. */
    fun onSearched(kind: String, all: Map<String, Boolean>) {}
    fun onState(state: EngineState) {}
}

fun interface EngineLog {
    fun log(level: Char, message: String)
}

/** Follows the default network, so a run can pause while the phone is offline and go on when it is back. */
class NetworkMonitor(context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val _online = MutableStateFlow(check())
    val online: StateFlow<Boolean> = _online.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { _online.value = check() }
        override fun onLost(network: Network) { _online.value = check(lost = network) }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { _online.value = check() }
    }
    private var registered = false

    private fun check(lost: Network? = null): Boolean {
        val manager = cm ?: return false
        val active = manager.activeNetwork ?: return false
        if (active == lost) return false
        val caps = manager.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun start() {
        if (registered || cm == null) return
        registered = runCatching { cm.registerDefaultNetworkCallback(callback) }.isSuccess
        _online.value = check()
    }

    fun stop() {
        if (!registered) return
        runCatching { cm?.unregisterNetworkCallback(callback) }
        registered = false
    }
}

/**
 * At most [limit] requests in any 60 minutes, counted across runs ([load]/[save] keep the times).
 * Over the limit a run waits instead of failing.
 */
class RequestBudget(
    private val limit: Int,
    load: () -> List<Long> = { emptyList() },
    private val save: (List<Long>) -> Unit = {},
) {
    private val times = ArrayDeque(load().sorted())
    private var unsaved = 0

    private fun trim(now: Long) {
        while (times.isNotEmpty() && times.first() <= now - HOUR_MS) times.removeFirst()
    }

    /** How long to wait before the next request may go; 0 = now. */
    @Synchronized
    fun waitMs(now: Long): Long {
        if (limit <= 0) return 0
        trim(now)
        return if (times.size < limit) 0 else times.first() + HOUR_MS - now + 1_000
    }

    @Synchronized
    fun record(now: Long) {
        if (limit <= 0) return
        trim(now)
        times.addLast(now)
        if (++unsaved >= 5) flush()
    }

    @Synchronized
    fun flush() {
        unsaved = 0
        save(times.toList())
    }

    @Synchronized
    fun used(now: Long): Int {
        trim(now)
        return times.size
    }

    companion object {
        const val HOUR_MS = 60 * 60_000L
    }
}

class IgEngine(
    private val cfg: FetchConfig,
    private val transport: Transport,
    private val online: StateFlow<Boolean>?,
    private val listener: EngineListener,
    private val logger: EngineLog,
    /** Wall clock; tests pass the virtual clock of their scheduler. */
    private val now: () -> Long = System::currentTimeMillis,
    private val budget: RequestBudget? = null,
) {
    /** Last moment the run showed a sign of life. The service's watchdog reads it. */
    val lastActivity = AtomicLong(now())

    private var phase = "profile"
    private var rests = 0
    private var pace = 1.0
    private var goodStreak = 0

    private class Fetched(val status: Int, val url: String, val text: String, val json: JSONObject?)

    private fun touch() = lastActivity.set(now())

    private fun state(phase: String = this.phase, waitLeftMs: Long = 0, attempt: Int = 0) {
        listener.onState(EngineState(phase, waitLeftMs, attempt, cfg.maxRetries, rests, cfg.maxRests))
    }

    private fun short(path: String) = if (path.length > 90) path.take(90) + "…" else path

    // ---------- waiting ----------

    private suspend fun waitFor(ms: Long, shownPhase: String?, attempt: Int = 0) {
        val end = now() + ms
        while (true) {
            currentCoroutineContext().ensureActive()
            touch()
            val left = end - now()
            if (left <= 0) break
            if (shownPhase != null) state(shownPhase, left, attempt)
            delay(min(1_000L, left))
        }
        if (shownPhase != null) state()
    }

    private suspend fun pause() {
        val base = cfg.pauseMinMs + Random.nextDouble() * (cfg.pauseMaxMs - cfg.pauseMinMs)
        waitFor((base * pace).toLong(), null)
    }

    private suspend fun awaitOnline() {
        val net = online ?: return
        if (net.value) return
        val since = now()
        val deadline = since + cfg.offlineWaitMs
        logger.log('W', "offline, waiting up to ${cfg.offlineWaitMs / 60_000} min for the internet")
        while (!net.value) {
            currentCoroutineContext().ensureActive()
            touch()
            val left = deadline - now()
            if (left <= 0) throw IgError("network", "No internet for ${cfg.offlineWaitMs / 60_000} minutes")
            state("offline", left)
            withTimeoutOrNull(min(1_000L, left)) { net.first { it } }
        }
        logger.log('I', "back online after ${(now() - since) / 1000}s")
        // Give the new network a moment before the first request.
        waitFor(2_000, null)
        state()
    }

    private suspend fun awaitBudget() {
        val b = budget ?: return
        val wait = b.waitMs(now())
        if (wait <= 0) return
        logger.log('W', "hourly limit of ${cfg.hourlyCap} requests reached, waiting ${(wait + 59_999) / 60_000} min")
        waitFor(wait, "cooldown")
    }

    private suspend fun rest() {
        if (rests >= cfg.maxRests) throw IgError("rate_limited", "Instagram kept answering 429 after $rests rests")
        rests++
        if (cfg.adaptivePace) pace = min(3.0, pace * 1.5)
        goodStreak = 0
        logger.log('W', "HTTP 429, rest $rests/${cfg.maxRests} for ${cfg.restMs / 1000}s (pace x${"%.2f".format(pace)})")
        waitFor(cfg.restMs, "rest")
    }

    private fun onGood() {
        goodStreak++
        if (cfg.adaptivePace && pace > 1.0 && goodStreak >= 20) {
            pace = maxOf(1.0, pace / 1.25)
            goodStreak = 0
            logger.log('I', "20 good requests, pace back to x${"%.2f".format(pace)}")
        }
    }

    // ---------- one request, with retries ----------

    private suspend fun fetch(path: String, expectJson: Boolean): Fetched {
        var attempt = 0
        var pagesInsteadOfData = 0
        var timeoutsInRow = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            awaitOnline()
            awaitBudget()
            touch()
            budget?.record(now())
            val started = now()
            var problem: String
            try {
                val r = transport.get(path, cfg.requestTimeoutMs)
                touch()
                val took = now() - started
                if (cfg.verboseLog) logger.log('I', "GET ${short(path)} -> ${r.status} (${r.text.length} B, ${took} ms)")
                if (r.url.contains("/challenge")) throw IgError("checkpoint", "Instagram asks for a verification (challenge)")
                if (r.url.contains("/accounts/login")) throw IgError("not_logged_in", "Instagram sent the login page")
                if (r.status == 429) {
                    rest()
                    continue
                }
                timeoutsInRow = 0
                if (r.status == 0 || r.status >= 500) {
                    problem = "HTTP ${r.status}"
                } else if (!expectJson || r.status == 404) {
                    onGood()
                    return Fetched(r.status, r.url, r.text, runCatching { JSONObject(r.text) }.getOrNull())
                } else {
                    val json = runCatching { JSONObject(r.text) }.getOrNull()
                    if (json != null) {
                        onGood()
                        return Fetched(r.status, r.url, r.text, json)
                    }
                    pagesInsteadOfData++
                    if (pagesInsteadOfData >= 3) {
                        throw IgError("not_logged_in", "Instagram answered with a web page instead of data, 3 times (HTTP ${r.status})")
                    }
                    problem = "web page instead of data (HTTP ${r.status})"
                }
            } catch (e: TransportException) {
                if (e.kind == "closed") throw IgError("cancelled", "Stopped")
                problem = "${e.kind}: ${e.message}"
                if (e.kind == "timeout") timeoutsInRow++
                // A dead or stuck WebView is rebuilt before the next try.
                if (e.kind == "renderer" || e.kind == "load" || timeoutsInRow >= 2) {
                    logger.log('W', "resetting the ${transport.name} connection")
                    transport.reset()
                    timeoutsInRow = 0
                }
            }
            attempt++
            if (attempt > cfg.maxRetries) {
                throw IgError("network", "Gave up after ${attempt - 1} retries. Last problem: $problem")
            }
            val backoff = (min(60_000.0, 5_000.0 * 2.0.pow(attempt - 1)) * (0.8 + Random.nextDouble() * 0.4)).toLong()
            logger.log('W', "retry $attempt/${cfg.maxRetries} in ${backoff / 1000}s after $problem (${short(path)})")
            waitFor(backoff, "retry", attempt)
        }
    }

    // ---------- profile ----------

    private suspend fun resolveUsername(input: RunInput): String {
        input.username?.takeIf { it.isNotBlank() }?.let { return it }
        val id = input.userId ?: throw IgError("username_unknown", "No username and no user id")
        logger.log('I', "looking up the username of user id $id")
        val name = runCatching {
            val r = transport.get("/api/v1/users/${URLEncoder.encode(id, "UTF-8")}/info/", cfg.requestTimeoutMs)
            JSONObject(r.text).optJSONObject("user")?.optString("username")
        }.getOrNull()
        if (name.isNullOrBlank()) throw IgError("username_unknown", "Username of the signed-in account not found")
        return name
    }

    private suspend fun profileFromApi(username: String): IgProfile {
        val f = fetch("/api/v1/users/web_profile_info/?username=${URLEncoder.encode(username, "UTF-8")}", expectJson = true)
        if (f.status == 404) throw IgError("not_found", "web_profile_info: 404")
        val user = f.json?.optJSONObject("data")?.optJSONObject("user")
            ?: throw IgError("unknown", "web_profile_info answered HTTP ${f.status} without a user")
        val id = user.optString("id")
        if (id.isBlank()) throw IgError("unknown", "web_profile_info: user without id")
        return IgProfile(
            userId = id,
            username = user.optString("username").ifBlank { username },
            fullName = user.optString("full_name"),
            followers = user.optJSONObject("edge_followed_by")?.optInt("count") ?: 0,
            following = user.optJSONObject("edge_follow")?.optInt("count") ?: 0,
            isVerified = user.optBoolean("is_verified"),
            isPrivate = user.optBoolean("is_private"),
            picUrl = user.optString("profile_pic_url_hd").ifBlank { user.optString("profile_pic_url") },
        )
    }

    private suspend fun profileFromHtml(username: String): IgProfile {
        val f = fetch("/${URLEncoder.encode(username, "UTF-8")}/", expectJson = false)
        if (f.status == 404) throw IgError("not_found", "Profile page: 404")
        return parseProfileHtml(f.text, username) ?: throw IgError("not_found", "Profile page without a profile id (HTTP ${f.status})")
    }

    private suspend fun profile(username: String): IgProfile = when (cfg.profileSource) {
        "api" -> profileFromApi(username)
        "html" -> profileFromHtml(username)
        // The profile page works from the WebView; the JSON API often answers 404 there, so it is the fallback.
        else -> try {
            profileFromHtml(username)
        } catch (e: IgError) {
            if (e.code in FATAL) throw e
            logger.log('W', "profile page failed (${e.code}: ${e.message}), trying the profile API")
            profileFromApi(username)
        }
    }

    // ---------- lists ----------

    private suspend fun listRequest(userId: String, kind: String, params: Map<String, String>): JSONObject {
        val q = LinkedHashMap(params)
        if (kind == "followers") q["search_surface"] = "follow_list_page"
        val query = q.entries.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        val f = fetch("/api/v1/friendships/$userId/$kind/?$query", expectJson = true)
        val body = f.json ?: throw IgError("unknown", "friendships/$kind: HTTP ${f.status} without data")
        if (f.status == 400 || f.status == 401 || f.status == 403) {
            throw IgError("private", "friendships/$kind: HTTP ${f.status} ${body.optString("message")}".trim())
        }
        if (f.status != 200 || body.optString("status") == "fail") {
            throw IgError("unknown", "friendships/$kind: HTTP ${f.status} ${body.optString("message")}".trim())
        }
        return body
    }

    /** Adds the page's new users and returns (users on the page, new ones). */
    private fun collect(ids: MutableSet<String>, kind: String, body: JSONObject): Pair<Int, Int> {
        val arr = body.optJSONArray("users") ?: return 0 to 0
        val fresh = ArrayList<IgUser>()
        for (i in 0 until arr.length()) {
            val u = arr.optJSONObject(i) ?: continue
            val id = u.opt("pk")?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: u.optString("id")
            if (id.isBlank() || !ids.add(id)) continue
            fresh += IgUser(
                id = id,
                username = u.optString("username"),
                fullName = u.optString("full_name"),
                pic = u.optString("profile_pic_url"),
                verified = u.optBoolean("is_verified"),
            )
        }
        if (fresh.isNotEmpty()) listener.onPage(kind, fresh)
        return arr.length() to fresh.size
    }

    private fun nextCursor(body: JSONObject): String? {
        val v = body.opt("next_max_id") ?: return null
        if (v == JSONObject.NULL) return null
        return v.toString().takeIf { it.isNotBlank() && it != "null" }
    }

    /**
     * Fills a list that paging left short by searching usernames by prefix: every letter first, then
     * the prefixes whose answer was full (Instagram caps a search at about 25 accounts) split one letter
     * deeper, up to [FetchConfig.maxPrefix] letters. Tried prefixes are kept, so Fill in goes on from
     * where the last run stopped instead of repeating it.
     */
    private suspend fun fillBySearch(userId: String, kind: String, expected: Int, ids: MutableSet<String>, tried: Map<String, Boolean>) {
        if (expected <= 0 || isComplete(ids.size, expected)) return
        val done = LinkedHashMap(tried)
        val queue = ArrayDeque<String>()
        fun enqueueChildren(prefix: String) {
            if (prefix.length >= cfg.maxPrefix) return
            SEARCH_CHARS.forEach { c -> (prefix + c).let { if (it !in done && it !in queue) queue.addLast(it) } }
        }
        SEARCH_CHARS.forEach { c -> if (c.toString() !in done) queue.addLast(c.toString()) }
        done.filter { it.value }.keys.sortedBy { it.length }.forEach(::enqueueChildren)
        if (queue.isEmpty()) {
            logger.log('I', "$kind: ${ids.size}/$expected, every prefix up to ${cfg.maxPrefix} letters already searched")
            return
        }
        logger.log('I', "$kind: ${ids.size}/$expected after paging, searching by prefix (${done.size} tried before, ${queue.size} queued, budget ${cfg.maxSearches})")
        phase = "search"
        state()
        var searches = 0
        var found = 0
        while (queue.isNotEmpty() && !isComplete(ids.size, expected) && searches < cfg.maxSearches) {
            val prefix = queue.removeFirst()
            pause()
            val body = try {
                listRequest(userId, kind, mapOf("query" to prefix))
            } catch (e: IgError) {
                if (e.code in FATAL || e.code == "network") throw e
                logger.log('W', "prefix search stopped: ${e.code} ${e.message}")
                break
            }
            searches++
            val (seen, fresh) = collect(ids, kind, body)
            found += fresh
            val full = seen >= SEARCH_FULL || body.optBoolean("has_more") || nextCursor(body) != null
            done[prefix] = full
            listener.onSearched(kind, LinkedHashMap(done))
            if (full) enqueueChildren(prefix)
            if (searches >= USELESS_AFTER && found == 0) {
                logger.log(
                    'W',
                    "$kind: $searches searches found nobody new; the missing ${expected - ids.size} are likely hidden or deactivated accounts",
                )
                break
            }
        }
        logger.log('I', "$kind: ${ids.size}/$expected after $searches searches (+$found), ${queue.size} prefixes left for Fill in")
    }

    private suspend fun list(
        userId: String,
        kind: String,
        expected: Int,
        seed: Set<String>,
        startCursor: String?,
        tried: Map<String, Boolean>,
    ): Int {
        val ids = seed.toMutableSet()
        phase = kind
        state()
        if (startCursor == Db.CURSOR_DONE) {
            logger.log('I', "$kind: pages already read before (${ids.size}), skipping to the check")
        } else {
            var maxId = startCursor
            var fromSaved = maxId != null
            if (fromSaved) logger.log('I', "$kind: continuing from the saved cursor with ${ids.size} already saved")
            val maxPages = (expected / cfg.pageSize.coerceAtLeast(1)) * 3 + 50
            var pages = 0
            // (users seen, new users) of the last pages: Instagram can serve another account's list
            // in a loop of repeated pages, so paging stops once the last pages bring almost nothing new.
            val recent = ArrayDeque<Pair<Int, Int>>()
            while (true) {
                currentCoroutineContext().ensureActive()
                val params = buildMap {
                    put("count", cfg.pageSize.toString())
                    maxId?.let { put("max_id", it) }
                }
                val body = try {
                    listRequest(userId, kind, params)
                } catch (e: IgError) {
                    if (fromSaved && (e.code == "private" || e.code == "unknown")) {
                        logger.log('W', "$kind: saved cursor rejected (${e.message}), reading from the first page")
                        maxId = null
                        fromSaved = false
                        continue
                    }
                    throw e
                }
                fromSaved = false
                val page = collect(ids, kind, body)
                state()
                val next = nextCursor(body)
                listener.onCursor(kind, next ?: Db.CURSOR_DONE)
                if (next == null) break
                recent.addLast(page)
                if (recent.size > REPEAT_WINDOW) recent.removeFirst()
                val seen = recent.sumOf { it.first }
                val fresh = recent.sumOf { it.second }
                if (recent.size == REPEAT_WINDOW && seen > 0 && fresh < seen * REPEAT_MIN_NEW) {
                    logger.log(
                        'W',
                        "$kind: the last $REPEAT_WINDOW pages had $fresh new of $seen, Instagram is repeating this list; " +
                            "paging stopped at ${ids.size}/$expected",
                    )
                    listener.onCursor(kind, Db.CURSOR_DONE)
                    listener.onRepeating(kind)
                    break
                }
                if (next == maxId || ++pages > maxPages) {
                    logger.log('W', "$kind: paging stopped (cursor repeated or $pages pages)")
                    listener.onCursor(kind, Db.CURSOR_DONE)
                    break
                }
                maxId = next
                pause()
            }
        }
        if (cfg.gapSearch) fillBySearch(userId, kind, expected, ids, tried)
        return ids.size
    }

    /** Only the profile, with the same retries as a run. Scroll modes use it for the target's id and counts. */
    suspend fun lookup(username: String): IgProfile {
        touch()
        phase = "profile"
        val p = profile(username)
        logger.log('I', "profile @${p.username} id=${p.userId} followers=${p.followers} following=${p.following} private=${p.isPrivate}")
        return p
    }

    // ---------- run ----------

    suspend fun run(input: RunInput): RunResult {
        touch()
        phase = "profile"
        state()
        logger.log('I', "run with ${transport.name}: ${cfg.describe()}")
        val username = resolveUsername(input)
        val p = profile(username)
        logger.log('I', "profile @${p.username} id=${p.userId} followers=${p.followers} following=${p.following} private=${p.isPrivate}")
        listener.onProfile(p)
        val followers = list(p.userId, "followers", p.followers, input.followers, input.cursorFollowers, input.searchedFollowers)
        val following = list(p.userId, "following", p.following, input.following, input.cursorFollowing, input.searchedFollowing)
        val complete = isComplete(followers, p.followers) && isComplete(following, p.following)
        logger.log('I', "done: followers $followers/${p.followers}, following $following/${p.following}, complete=$complete")
        return RunResult(followers, following, p.followers, p.following, complete)
    }

    companion object {
        const val COMPLETE_RATIO = 0.98
        private const val SEARCH_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789_."
        /** A search answer this big is taken as capped by Instagram, so its prefix is split deeper. */
        private const val SEARCH_FULL = 20
        /** After this many searches with nobody new, the gap is not reachable by search. */
        private const val USELESS_AFTER = 8
        private const val REPEAT_WINDOW = 4
        private const val REPEAT_MIN_NEW = 0.15

        /** Codes that no retry or recovery can fix. */
        val FATAL = setOf("cancelled", "checkpoint", "not_logged_in", "rate_limited")

        /** Codes a fresh attempt from the saved cursor may fix. */
        val RECOVERABLE = setOf("network", "stall", "unknown")

        /** An account that follows nobody (expected 0) counts as complete. */
        fun isComplete(fetched: Int, expected: Int) = expected <= 0 || fetched >= ceil(expected * COMPLETE_RATIO).toInt()

        private fun decodeHtml(v: String) = v.replace("&amp;", "&").replace("&quot;", "\"").replace("&#039;", "'")
            .replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">")

        private fun meta(html: String, property: String): String =
            Regex("<meta[^>]+(?:property|name)=\"$property\"[^>]+content=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.let(::decodeHtml).orEmpty()

        fun parseCount(raw: String): Int {
            val m = Regex("^([\\d.,]+)\\s*(rb|jt|k|m|b)?$", RegexOption.IGNORE_CASE).find(raw.trim()) ?: return 0
            val suffix = m.groupValues[2].lowercase()
            if (suffix.isEmpty()) return m.groupValues[1].replace(".", "").replace(",", "").toIntOrNull() ?: 0
            val scale = when (suffix) { "k", "rb" -> 1e3; "m", "jt" -> 1e6; "b" -> 1e9; else -> 1.0 }
            return ((m.groupValues[1].replace(",", ".").toDoubleOrNull() ?: 0.0) * scale).toInt()
        }

        fun parseProfileHtml(html: String, username: String): IgProfile? {
            val id = (Regex("\"profile_id\":\"(\\d+)\"").find(html) ?: Regex("\"page_id\":\"profilePage_(\\d+)\"").find(html))
                ?.groupValues?.get(1) ?: return null
            val counts = Regex("^([\\d.,]+\\s*(?:rb|jt|k|m|b)?)\\s+\\S+,\\s*([\\d.,]+\\s*(?:rb|jt|k|m|b)?)\\s", RegexOption.IGNORE_CASE)
                .find(meta(html, "og:description"))
            return IgProfile(
                userId = id,
                username = username,
                fullName = Regex("^(.*?)\\s*\\(@").find(meta(html, "og:title"))?.groupValues?.get(1).orEmpty(),
                followers = counts?.let { parseCount(it.groupValues[1]) } ?: 0,
                following = counts?.let { parseCount(it.groupValues[2]) } ?: 0,
                isVerified = html.contains("\"is_verified\":true"),
                isPrivate = html.contains("\"is_private\":true"),
                picUrl = meta(html, "og:image"),
            )
        }
    }
}
