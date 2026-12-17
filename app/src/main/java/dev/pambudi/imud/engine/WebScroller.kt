package dev.pambudi.imud.engine

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgUser
import dev.pambudi.imud.log.AppLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.random.Random

/**
 * Method A, "scroll on the web": opens the target's profile on instagram.com in a visible WebView, taps
 * Followers (then Following) and scrolls the list to the bottom again and again, like a person would.
 * Instagram's own page asks for every next page; a hook on fetch and XHR copies those answers. The
 * names the page shows are read off the screen too, as a backup when no answer could be copied.
 *
 * The log shows every page the site asked for and its cursor, so it tells whether Instagram's own
 * web client also gets a repeating list (then the limit is on Instagram's side, not imud's).
 */
class WebScroller(
    private val web: WebView,
    private val username: String,
    private val budget: RequestBudget?,
) {
    private val tag = ScrollCapture.TAG
    private var pageDone: CompletableDeferred<String>? = null
    private val pages = ConcurrentHashMap<String, Int>()
    private val ended = ConcurrentHashMap<String, Boolean>()
    private val askedCursors = ConcurrentHashMap<String, MutableSet<String>>()
    private val repeatedCursors = ConcurrentHashMap<String, Int>()
    private val byName = ConcurrentHashMap<String, IgUser>()
    @Volatile private var targetId: String? = null
    /** Answers copied on the JavaScript thread, counted into the hourly budget on the main thread. */
    private val unrecorded = java.util.concurrent.atomic.AtomicInteger()
    private val known: Map<String, IgUser> by lazy { runCatching { Db.knownByUsername() }.getOrDefault(emptyMap()) }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    fun attach() {
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.keepScreenOn = true
        web.addJavascriptInterface(Bridge(), "ImudScroll")
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(web, HOOK_JS, setOf("https://www.instagram.com"))
            AppLog.i(tag, "web: hook installed at document start")
        } else {
            AppLog.w(tag, "web: this WebView cannot run a script at document start; hooking after each page load")
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                view?.evaluateJavascript(HOOK_JS, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                view?.evaluateJavascript(HOOK_JS, null)
                pageDone?.complete(url.orEmpty())
            }
        }
    }

    private inner class Bridge {
        @JavascriptInterface
        fun onCapture(url: String, body: String) {
            runCatching { capture(url, body) }.onFailure { AppLog.w(tag, "web: could not read an answer from $url: ${it.message}") }
        }
    }

    private fun capture(url: String, body: String) {
        unrecorded.incrementAndGet()
        val kind = kindOf(url)
        if (kind != null) {
            idOf(url)?.let { targetId = it }
            val page = parseFriendships(body) ?: run {
                AppLog.w(tag, "web: $kind answer was not JSON (${body.take(80)})")
                return
            }
            page.users.forEach { byName[it.username.lowercase()] = it }
            val fresh = ScrollCapture.add(kind, page.users)
            val n = pages.merge(kind, 1) { a, b -> a + b } ?: 1
            val asked = maxIdOf(url)
            if (asked != null) {
                val seen = askedCursors.getOrPut(kind) { ConcurrentHashMap.newKeySet() }
                if (!seen.add(asked)) repeatedCursors.merge(kind, 1) { a, b -> a + b }
            }
            if (page.next == null) ended[kind] = true
            AppLog.i(
                tag,
                "web: $kind page #$n asked max_id=${asked ?: "-"}: ${page.users.size} users, $fresh new, " +
                    "now ${ScrollCapture.count(kind)}, next_max_id=${page.next ?: "none"}",
            )
            return
        }
        val graph = parseGraphql(body)
        for ((k, users) in graph) {
            users.forEach { byName[it.username.lowercase()] = it }
            val fresh = ScrollCapture.add(k, users)
            AppLog.i(tag, "web: graphql $k: ${users.size} users, $fresh new, now ${ScrollCapture.count(k)}")
        }
    }

    private suspend fun js(code: String): String = suspendCancellableCoroutine { c ->
        web.evaluateJavascript(code) { c.resume(it ?: "null") }
    }

    private suspend fun load(url: String): Boolean {
        val done = CompletableDeferred<String>()
        pageDone = done
        web.loadUrl(url)
        return withTimeoutOrNull(LOAD_TIMEOUT_MS) { done.await() } != null
    }

    private suspend fun pause(min: Long, max: Long) = delay(Random.nextLong(min, max))

    private fun stopping() = ScrollCapture.stopRequested

    /** Waits out the hourly request cap, if one is set. */
    private suspend fun brake(kind: String) {
        val b = budget ?: return
        var wait = b.waitMs(System.currentTimeMillis())
        if (wait <= 0) return
        AppLog.w(tag, "web: hourly request cap reached, waiting ${wait / 1000}s")
        while (wait > 0 && !stopping()) {
            ScrollCapture.phase("cooldown", "${wait / 1000}s")
            delay(minOf(wait, 5_000L))
            wait = b.waitMs(System.currentTimeMillis())
        }
        ScrollCapture.phase(kind)
    }

    suspend fun run() {
        val profileUrl = "https://www.instagram.com/$username/"
        for (kind in listOf("followers", "following")) {
            if (stopping()) break
            ScrollCapture.phase("open", kind)
            if (!load(profileUrl)) AppLog.w(tag, "web: profile page took over ${LOAD_TIMEOUT_MS / 1000}s to load")
            val at = web.url.orEmpty()
            if (at.contains("/accounts/login") || at.contains("/challenge")) {
                ScrollCapture.fail("Instagram opened $at: sign in again")
                return
            }
            pause(2_500, 4_000)
            val clicked = runCatching { JSONArray("[${js(clickJs(username, kind))}]").getString(0) }.getOrDefault("?")
            AppLog.i(tag, "web: tap on $kind: $clicked")
            if (clicked != "clicked") {
                AppLog.w(tag, "web: no $kind link on the profile page, opening the list address directly")
                load("https://www.instagram.com/$username/$kind/")
            }
            pause(2_000, 3_000)
            ScrollCapture.phase(kind)
            scrollList(kind)
            val repeats = repeatedCursors[kind] ?: 0
            AppLog.i(
                tag,
                "web: $kind finished with ${ScrollCapture.count(kind)} accounts, ${pages[kind] ?: 0} pages copied, " +
                    "end of list=${ended[kind] == true}, cursors asked twice=$repeats",
            )
            if (repeats > 0) AppLog.w(tag, "web: Instagram's own page asked for the same $kind page more than once: the list repeats on Instagram's side")
        }
        ScrollCapture.finish(web.context, if (stopping()) "stopped" else "")
    }

    private suspend fun scrollList(kind: String) {
        var idle = 0
        var scrolls = 0
        var last = ScrollCapture.count(kind)
        var lastHeight = -1
        while (!stopping()) {
            brake(kind)
            val raw = js(SCROLL_JS)
            scrolls++
            ScrollCapture.scrolled()
            // evaluateJavascript hands back the returned string JSON-encoded once more.
            val info = runCatching { JSONObject(JSONArray("[$raw]").getString(0)) }.getOrNull()
            repeat(unrecorded.getAndSet(0)) { budget?.record(System.currentTimeMillis()) }
            val height = info?.optInt("h") ?: -1
            val names = info?.optJSONArray("names")
            if (names != null && (pages[kind] ?: 0) == 0) addFromScreen(kind, names)
            pause(SCROLL_PAUSE_MIN, SCROLL_PAUSE_MAX)
            val now = ScrollCapture.count(kind)
            if (scrolls == 1 || scrolls % 10 == 0) {
                AppLog.i(tag, "web: scroll #$scrolls on ${info?.optString("el") ?: "?"} height=$height at ${info?.optString("url") ?: "?"}, $kind now $now")
            }
            if (now > last || height != lastHeight) idle = 0 else idle++
            last = now
            lastHeight = height
            val total = if (kind == "followers") ScrollCapture.state.value?.followersTotal ?: 0 else ScrollCapture.state.value?.followingTotal ?: 0
            when {
                total > 0 && now >= total -> { AppLog.i(tag, "web: $kind reached the profile count ($now/$total)"); return }
                ended[kind] == true && idle >= 2 -> { AppLog.i(tag, "web: Instagram says the $kind list ended"); return }
                idle >= IDLE_LIMIT -> { AppLog.w(tag, "web: $IDLE_LIMIT scrolls in a row brought nothing new, $kind stops at $now"); return }
                now == 0 && scrolls >= EMPTY_LIMIT -> { AppLog.w(tag, "web: $scrolls scrolls and no $kind seen at all; the list did not open"); return }
            }
        }
    }

    /** Names read off the page; used only while no answer of the list could be copied. */
    private fun addFromScreen(kind: String, names: JSONArray) {
        val users = ArrayList<IgUser>()
        for (i in 0 until names.length()) {
            val name = names.optString(i).lowercase()
            if (name.isBlank() || name == username.lowercase() || name in RESERVED) continue
            users += byName[name] ?: known[name] ?: IgUser(id = Db.USERNAME_ID_PREFIX + name, username = name, fullName = "", pic = "", verified = false)
        }
        val fresh = ScrollCapture.add(kind, users)
        if (fresh > 0) AppLog.i(tag, "web: read $fresh new $kind off the screen (no copied answer yet)")
    }

    data class Page(val users: List<IgUser>, val next: String?)

    companion object {
        private const val LOAD_TIMEOUT_MS = 45_000L
        private const val SCROLL_PAUSE_MIN = 1_300L
        private const val SCROLL_PAUSE_MAX = 2_600L
        /** Scrolls in a row with no new account and no growth of the page before a list is taken as done. */
        const val IDLE_LIMIT = 12
        private const val EMPTY_LIMIT = 25

        val RESERVED = setOf(
            "explore", "reels", "reel", "direct", "accounts", "stories", "p", "about", "legal", "developer",
            "web", "emails", "challenge", "privacy", "terms", "help", "session", "your_activity", "notifications",
        )

        private val kindRe = Regex("/friendships/(\\d+)/(followers|following)/")

        fun kindOf(url: String): String? = kindRe.find(url)?.groupValues?.get(2)

        fun idOf(url: String): String? = kindRe.find(url)?.groupValues?.get(1)

        fun maxIdOf(url: String): String? =
            Regex("[?&]max_id=([^&]+)").find(url)?.groupValues?.get(1)?.let { java.net.URLDecoder.decode(it, "UTF-8") }

        private fun user(u: JSONObject): IgUser? {
            val id = u.opt("pk")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                ?: u.opt("pk_id")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                ?: u.optString("id")
            val name = u.optString("username")
            if (id.isBlank() || name.isBlank()) return null
            return IgUser(id = id, username = name, fullName = u.optString("full_name"), pic = u.optString("profile_pic_url"), verified = u.optBoolean("is_verified"))
        }

        /** An answer of /api/v1/friendships/<id>/(followers|following)/, or null when it is not JSON. */
        fun parseFriendships(body: String): Page? {
            val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
            val arr = json.optJSONArray("users") ?: JSONArray()
            val users = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::user) }
            val next = json.opt("next_max_id")?.takeIf { it != JSONObject.NULL }?.toString()?.takeIf { it.isNotBlank() && it != "null" }
            return Page(users, next)
        }

        /** Users in edge_followed_by / edge_follow lists anywhere in a graphql answer, by kind. */
        fun parseGraphql(body: String): Map<String, List<IgUser>> {
            val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyMap()
            val out = HashMap<String, MutableList<IgUser>>()
            fun walk(v: Any?, depth: Int) {
                if (depth > 12) return
                when (v) {
                    is JSONObject -> {
                        for (key in v.keys()) {
                            val child = v.opt(key)
                            val kind = when (key) { "edge_followed_by" -> "followers"; "edge_follow" -> "following"; else -> null }
                            val edges = (child as? JSONObject)?.optJSONArray("edges")
                            if (kind != null && edges != null) {
                                for (i in 0 until edges.length()) {
                                    edges.optJSONObject(i)?.optJSONObject("node")?.let(::user)?.let { out.getOrPut(kind) { ArrayList() } += it }
                                }
                            } else walk(child, depth + 1)
                        }
                    }
                    is JSONArray -> for (i in 0 until v.length()) walk(v.opt(i), depth + 1)
                }
            }
            walk(root, 0)
            return out
        }

        /** Copies Instagram's own answers for the follow lists to ImudScroll.onCapture. Safe to run twice. */
        val HOOK_JS = """
            (() => {
              if (window.__imudHook) return; window.__imudHook = true;
              const list = (u) => /\/friendships\/\d+\/(followers|following)\//.test(u);
              const graph = (u) => /graphql/.test(u);
              const send = (u, t) => {
                if (!t) return;
                if (list(u) || (graph(u) && t.indexOf('"edge_follow') >= 0 && t.indexOf('"edges"') >= 0)) {
                  try { ImudScroll.onCapture(String(u), t); } catch (e) {}
                }
              };
              const of = window.fetch;
              if (of) window.fetch = function (input, init) {
                const u = typeof input === 'string' ? input : (input && input.url) || String(input || '');
                const p = of.apply(this, arguments);
                if (list(u) || graph(u)) p.then((r) => r.clone().text().then((t) => send(u, t))).catch(() => {});
                return p;
              };
              const oo = XMLHttpRequest.prototype.open;
              XMLHttpRequest.prototype.open = function (m, u) { this.__imudUrl = String(u || ''); return oo.apply(this, arguments); };
              const os = XMLHttpRequest.prototype.send;
              XMLHttpRequest.prototype.send = function () {
                const x = this;
                const u = x.__imudUrl || '';
                if (list(u) || graph(u)) x.addEventListener('load', () => { try { send(u, x.responseText); } catch (e) {} });
                return os.apply(this, arguments);
              };
            })();
        """.trimIndent()

        /** Scrolls the biggest scrollable box (the follow list) and the window to the bottom; reports what it saw. */
        val SCROLL_JS = """
            (() => {
              let el = window.__imudScrollEl;
              const ok = (e) => e && e.isConnected && e.scrollHeight > e.clientHeight + 40 && e.clientHeight > 100;
              if (!ok(el)) {
                el = null; let best = 0;
                for (const e of document.querySelectorAll('div,ul,section,main')) {
                  if (!ok(e)) continue;
                  const s = getComputedStyle(e).overflowY;
                  if ((s === 'auto' || s === 'scroll') && e.scrollHeight > best) { el = e; best = e.scrollHeight; }
                }
                window.__imudScrollEl = el;
              }
              if (el) el.scrollTop = el.scrollHeight;
              window.scrollTo(0, document.documentElement.scrollHeight);
              const scope = el || document;
              const names = [];
              for (const a of scope.querySelectorAll('a[href]')) {
                const m = /^\/([A-Za-z0-9._]{1,30})\/?$/.exec(a.getAttribute('href') || '');
                if (m && names.indexOf(m[1]) < 0) names.push(m[1]);
              }
              return JSON.stringify({
                el: el ? (el.tagName + '.' + String(el.className || '').slice(0, 24)) : 'window',
                h: el ? el.scrollHeight : document.documentElement.scrollHeight,
                url: location.pathname,
                names: names,
              });
            })()
        """.trimIndent()

        fun clickJs(username: String, kind: String): String = """
            (() => {
              const links = [...document.querySelectorAll('a[href]')];
              const want = '/$username/$kind/';
              let a = links.find((l) => (l.getAttribute('href') || '').toLowerCase() === want);
              if (!a) a = links.find((l) => (l.getAttribute('href') || '').toLowerCase().endsWith('/$kind/'));
              if (!a) return 'no link (' + links.length + ' links, at ' + location.pathname + ')';
              a.click();
              return 'clicked';
            })()
        """.trimIndent()
    }
}
