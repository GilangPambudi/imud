package dev.pambudi.imud.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.net.Uri
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgUser
import dev.pambudi.imud.log.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.random.Random

/**
 * Method B, "scroll the Instagram app": an Accessibility service that only sees the Instagram app.
 * imud arms it with a username and opens that profile in Instagram; the service taps Followers,
 * swipes the list down page after page and reads the usernames off the screen, then does the same
 * for Following. Instagram's own app loads the pages, exactly as when a person scrolls.
 *
 * The screen gives usernames, not Instagram ids, so each name is matched to an id that an earlier
 * snapshot saw; a name never seen before is saved with the made-up id "u:<username>".
 */
class AppScrollService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val tag = ScrollCapture.TAG

    override fun onServiceConnected() {
        instance = this
        AppLog.i(tag, "app: Accessibility service connected")
        scope.launch {
            while (true) {
                delay(400)
                val target = armed ?: continue
                armed = null
                runCatching { drive(target) }.onFailure {
                    AppLog.e(tag, "app: run broke", it)
                    if (ScrollCapture.running) ScrollCapture.finish(applicationContext, "error: ${it.message}")
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        scope.cancel()
        AppLog.i(tag, "app: Accessibility service stopped")
        super.onDestroy()
    }

    // ---------- screen reading ----------

    private fun igRoot(): AccessibilityNodeInfo? {
        rootInActiveWindow?.takeIf { it.packageName?.toString() == IG }?.let { return it }
        return runCatching { windows.mapNotNull { it.root }.firstOrNull { it.packageName?.toString() == IG } }.getOrNull()
    }

    private fun nodes(root: AccessibilityNodeInfo, limit: Int = 3000): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue += root
        while (queue.isNotEmpty() && out.size < limit) {
            val n = queue.removeFirst()
            out += n
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue += it }
        }
        return out
    }

    private fun label(n: AccessibilityNodeInfo): String =
        listOfNotNull(n.text?.toString(), n.contentDescription?.toString()).joinToString(" ").trim()

    /** All text in a node and its children, a few levels deep. */
    private fun subtreeText(n: AccessibilityNodeInfo, depth: Int = 3): String {
        val sb = StringBuilder(label(n))
        if (depth > 0) for (i in 0 until n.childCount) n.getChild(i)?.let { sb.append(' ').append(subtreeText(it, depth - 1)) }
        return sb.toString()
    }

    private fun bounds(n: AccessibilityNodeInfo) = Rect().also { n.getBoundsInScreen(it) }

    private fun byId(root: AccessibilityNodeInfo, ids: List<String>): List<AccessibilityNodeInfo> {
        for (id in ids) {
            val found = root.findAccessibilityNodeInfosByViewId("$IG:id/$id")
            if (!found.isNullOrEmpty()) return found
        }
        return emptyList()
    }

    /**
     * The followers or following count on a profile, or the tab of that list on the list screen:
     * the smallest clickable thing whose text holds both a number and the word.
     */
    private fun countNode(root: AccessibilityNodeInfo, kind: String): AccessibilityNodeInfo? {
        byId(root, if (kind == "followers") FOLLOWERS_IDS else FOLLOWING_IDS).firstOrNull()?.let { return clickable(it) ?: it }
        val word = if (kind == "followers") FOLLOWERS_WORD else FOLLOWING_WORD
        return nodes(root)
            .filter { it.isClickable }
            .map { it to subtreeText(it).lowercase() }
            .filter { (_, t) -> word.containsMatchIn(t) && t.any(Char::isDigit) && !(kind == "followers" && FOLLOWING_WORD.containsMatchIn(t)) && !(kind == "following" && FOLLOWERS_WORD.containsMatchIn(t)) }
            .minByOrNull { (_, t) -> t.length }
            ?.first
    }

    private fun clickable(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = n
        var hops = 0
        while (cur != null && hops < 6) {
            if (cur.isClickable) return cur
            cur = cur.parent
            hops++
        }
        return null
    }

    private suspend fun tap(n: AccessibilityNodeInfo): Boolean {
        if (n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        val r = bounds(n)
        return gesture(r.exactCenterX(), r.exactCenterY(), r.exactCenterX(), r.exactCenterY(), 60)
    }

    private suspend fun gesture(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long): Boolean =
        suspendCancellableCoroutine { c ->
            val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
            val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, ms)).build()
            val sent = dispatchGesture(
                g,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(d: GestureDescription?) { if (c.isActive) c.resume(true) }
                    override fun onCancelled(d: GestureDescription?) { if (c.isActive) c.resume(false) }
                },
                null,
            )
            if (!sent && c.isActive) c.resume(false)
        }

    /** The follow list itself: the biggest vertical list on screen (not the pager that holds the tabs). */
    private fun listNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? =
        nodes(root)
            .filter { it.isScrollable && it.className?.toString()?.let { c -> "Pager" !in c && "HorizontalScroll" !in c } != false }
            .maxByOrNull { val r = bounds(it); r.width().toLong() * r.height() }

    /** Usernames visible right now, and whether Instagram's "Suggested for you" part has started. */
    private fun visibleNames(root: AccessibilityNodeInfo): Pair<List<String>, Boolean> {
        val suggested = nodes(root).firstOrNull { SUGGESTED.containsMatchIn(label(it).lowercase()) }
        val cutoff = suggested?.let { bounds(it).top } ?: Int.MAX_VALUE
        val byIds = byId(root, USERNAME_IDS)
        val names = if (byIds.isNotEmpty()) {
            byIds.filter { bounds(it).top < cutoff }.mapNotNull { it.text?.toString() }
        } else {
            // No known id: take the first username-looking text of every row of the list.
            val list = listNode(root) ?: return emptyList<String>() to (suggested != null)
            (0 until list.childCount).mapNotNull { i ->
                val row = list.getChild(i) ?: return@mapNotNull null
                if (bounds(row).top >= cutoff) return@mapNotNull null
                nodes(row, 60).mapNotNull { it.text?.toString()?.trim() }.firstOrNull { isName(it) }
            }
        }
        return names.map { it.trim().removePrefix("@").lowercase() }.filter(::isName) to (suggested != null)
    }

    private fun dump(root: AccessibilityNodeInfo?, why: String) {
        if (root == null) {
            AppLog.w(tag, "app: $why; Instagram is not on screen (active: ${rootInActiveWindow?.packageName})")
            return
        }
        val all = nodes(root)
        val ids = all.mapNotNull { it.viewIdResourceName?.substringAfter(":id/") }.distinct().take(60)
        val texts = all.map(::label).filter { it.isNotBlank() }.distinct().take(25).map { it.take(40) }
        AppLog.w(tag, "app: $why. View ids: ${ids.joinToString(",")} | texts: ${texts.joinToString(" | ")}")
    }

    // ---------- the run ----------

    private suspend fun waitForRoot(timeoutMs: Long, test: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val until = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < until) {
            if (ScrollCapture.stopRequested) return null
            igRoot()?.let { if (test(it)) return it }
            delay(500)
        }
        return null
    }

    private suspend fun openList(kind: String): Boolean {
        repeat(2) { attempt ->
            val root = waitForRoot(15_000) { countNode(it, kind) != null }
            if (root == null) {
                dump(igRoot(), "no $kind count or tab found (try ${attempt + 1})")
                if (attempt == 0) { performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK); delay(1_500) }
                return@repeat
            }
            val node = countNode(root, kind) ?: return@repeat
            val ok = tap(node)
            AppLog.i(tag, "app: tap on $kind (\"${subtreeText(node).take(40)}\"): $ok")
            if (ok) return true
        }
        return false
    }

    private suspend fun drive(username: String) {
        val known = withContext(Dispatchers.IO) { runCatching { Db.knownByUsername() }.getOrDefault(emptyMap()) }
        ScrollCapture.phase("open", "followers")
        val profile = waitForRoot(30_000) { countNode(it, "followers") != null }
        if (profile == null) {
            dump(igRoot(), "the profile of @$username did not show up in Instagram within 30s")
            ScrollCapture.fail("Instagram did not show the profile")
            backToImud()
            return
        }
        for (kind in listOf("followers", "following")) {
            if (ScrollCapture.stopRequested) break
            ScrollCapture.phase("open", kind)
            if (!openList(kind)) {
                AppLog.w(tag, "app: could not open the $kind list")
                continue
            }
            delay(Random.nextLong(1_800, 2_800))
            ScrollCapture.phase(kind)
            scrollKind(kind, username, known)
        }
        ScrollCapture.finish(applicationContext, if (ScrollCapture.stopRequested) "stopped" else "")
        backToImud()
    }

    private suspend fun scrollKind(kind: String, target: String, known: Map<String, IgUser>) {
        var idle = 0
        var scrolls = 0
        var away = 0
        var firstDump = true
        while (!ScrollCapture.stopRequested) {
            val root = igRoot()
            if (root == null) {
                away++
                if (away % 10 == 1) AppLog.w(tag, "app: Instagram is not on screen")
                if (away >= AWAY_LIMIT) { AppLog.w(tag, "app: Instagram left the screen for too long, $kind stops"); return }
                delay(1_000)
                continue
            }
            away = 0
            val (names, suggested) = visibleNames(root)
            if (firstDump) {
                firstDump = false
                if (names.isEmpty()) dump(root, "no usernames readable on the $kind list")
                else AppLog.i(tag, "app: reading $kind by ${if (byId(root, USERNAME_IDS).isNotEmpty()) "view id" else "row text"}, first: ${names.take(3)}")
            }
            val users = names.filter { it != target.lowercase() }.map { n ->
                known[n] ?: IgUser(id = Db.USERNAME_ID_PREFIX + n, username = n, fullName = "", pic = "", verified = false)
            }
            val fresh = ScrollCapture.add(kind, users)
            if (fresh > 0) idle = 0 else idle++
            val now = ScrollCapture.count(kind)
            val st = ScrollCapture.state.value
            val total = if (kind == "followers") st?.followersTotal ?: 0 else st?.followingTotal ?: 0
            when {
                suggested -> { AppLog.i(tag, "app: reached \"Suggested for you\", $kind ends at $now"); return }
                total > 0 && now >= total -> { AppLog.i(tag, "app: $kind reached the profile count ($now/$total)"); return }
                idle >= IDLE_LIMIT -> { AppLog.w(tag, "app: $IDLE_LIMIT swipes in a row showed nobody new, $kind stops at $now"); return }
            }
            val list = listNode(root)
            val scrolled = list?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) == true
            if (!scrolled) {
                val dm = resources.displayMetrics
                val x = dm.widthPixels / 2f
                gesture(x, dm.heightPixels * 0.78f, x, dm.heightPixels * 0.25f, 280)
            }
            scrolls++
            ScrollCapture.scrolled()
            if (scrolls == 1 || scrolls % 15 == 0) {
                AppLog.i(tag, "app: swipe #$scrolls on $kind (${if (scrolled) "list scroll" else "finger swipe"}), now $now, $fresh new on the last screen")
            }
            delay(Random.nextLong(SWIPE_PAUSE_MIN, SWIPE_PAUSE_MAX))
        }
    }

    private fun backToImud() {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return
        runCatching { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)) }
    }

    companion object {
        const val IG = "com.instagram.android"
        private const val IDLE_LIMIT = 8
        private const val AWAY_LIMIT = 25
        private const val SWIPE_PAUSE_MIN = 900L
        private const val SWIPE_PAUSE_MAX = 1_700L

        @Volatile var instance: AppScrollService? = null
            private set

        /** The username the next run is for; the service picks it up and clears it. */
        @Volatile var armed: String? = null

        private val FOLLOWERS_IDS = listOf(
            "row_profile_header_followers_container",
            "profile_header_followers_stacked_familiar",
            "row_profile_header_textview_followers_count",
        )
        private val FOLLOWING_IDS = listOf(
            "row_profile_header_following_container",
            "profile_header_following_stacked_familiar",
            "row_profile_header_textview_following_count",
        )
        private val USERNAME_IDS = listOf("follow_list_username", "row_user_primary_name")
        val FOLLOWERS_WORD = Regex("\\b(followers?|pengikut)\\b")
        val FOLLOWING_WORD = Regex("\\b(following|mengikuti)\\b")
        private val SUGGESTED = Regex("^(suggested for you|disarankan untuk (anda|kamu)|saran untuk (anda|kamu))")
        private val nameRe = Regex("^[a-z0-9._]{1,30}$")
        private val NOT_NAMES = setOf(
            "follow", "following", "followers", "remove", "message", "ikuti", "mengikuti", "pengikut", "hapus", "kirim",
            "pesan", "verified", "terverifikasi", "search", "cari", "see", "all", "lihat", "semua",
        )

        fun isName(s: String): Boolean = nameRe.matches(s.lowercase()) && s.lowercase() !in NOT_NAMES && s.any { it.isLetterOrDigit() }

        fun isEnabled(context: Context): Boolean {
            val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val cn = ComponentName(context, AppScrollService::class.java)
            return on.split(':').any { it.equals(cn.flattenToString(), true) || it.equals(cn.flattenToShortString(), true) }
        }

        /** Opens the profile in the Instagram app; false when Instagram is not installed. */
        fun openProfile(context: Context, username: String): Boolean {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/_u/$username/"))
                .setPackage(IG)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching { context.startActivity(intent) }.isSuccess
        }
    }
}
