package dev.pambudi.imud.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

const val IG_APP_ID = "936619743392459"
const val IG_ASBD_ID = "129477"
/** App id of the Instagram Android app, sent by the experimental "app" engine. */
const val IG_ANDROID_APP_ID = "567067343352427"
const val IG_API_HOST = "https://i.instagram.com"

data class HttpResult(val status: Int, val url: String, val text: String)

/** A request that never got an HTTP answer. [kind]: timeout, io, renderer, load, closed. */
class TransportException(val kind: String, message: String) : IOException(message)

/** Same-origin GET to www.instagram.com, signed in with the WebView's cookies. */
interface Transport {
    val name: String
    suspend fun get(path: String, timeoutMs: Long): HttpResult

    /** Throws away the current connection state; the next [get] starts fresh. */
    suspend fun reset() {}
    fun close() {}
}

/**
 * The app's own HTTP client. Reads the session cookies from the WebView's CookieManager and writes new ones back.
 * With [asApp] (the experimental "app" engine) every /api/v1/ call goes to i.instagram.com dressed as the
 * Instagram Android app, which pages lists up to about 200 accounts at a time; page loads stay on www.
 */
class NativeTransport(context: Context, private val asApp: Boolean = false) : Transport {
    override val name = if (asApp) "app" else "native"
    private val userAgent: String = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrDefault("Mozilla/5.0 (Linux; Android)")
    private val language = Locale.getDefault().toLanguageTag()
    private val rankToken = java.util.UUID.randomUUID().toString()
    private val appAgent: String = run {
        val dm = context.resources.displayMetrics
        val loc = Locale.getDefault().toString().ifBlank { "en_US" }
        "Instagram 361.0.0.46.88 Android (${android.os.Build.VERSION.SDK_INT}/${android.os.Build.VERSION.RELEASE}; " +
            "${dm.densityDpi}dpi; ${dm.widthPixels}x${dm.heightPixels}; ${android.os.Build.MANUFACTURER}; " +
            "${android.os.Build.MODEL}; ${android.os.Build.DEVICE}; ${android.os.Build.HARDWARE}; $loc; 674675155)"
    }

    override suspend fun get(path: String, timeoutMs: Long): HttpResult = withContext(Dispatchers.IO) {
        runInterruptible {
            val cookies = CookieManager.getInstance()
            var conn: HttpURLConnection? = null
            try {
                val app = asApp && path.startsWith("/api/v1/")
                val url = if (app) {
                    val withRank = if (path.contains("/friendships/") && !path.contains("rank_token=")) {
                        path + (if (path.contains('?')) "&" else "?") + "rank_token=$rankToken"
                    } else path
                    IG_API_HOST + withRank
                } else Session.HOME_URL.trimEnd('/') + path
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = timeoutMs.toInt()
                    readTimeout = timeoutMs.toInt()
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "*/*")
                    setRequestProperty("Accept-Language", language)
                    if (app) {
                        setRequestProperty("User-Agent", appAgent)
                        // web_profile_info only answers the web app id, also on i.instagram.com.
                        setRequestProperty("X-IG-App-ID", if (path.contains("web_profile_info")) IG_APP_ID else IG_ANDROID_APP_ID)
                        setRequestProperty("X-IG-Connection-Type", "WIFI")
                        setRequestProperty("X-IG-Capabilities", "3brTvx0=")
                    } else {
                        setRequestProperty("User-Agent", userAgent)
                        setRequestProperty("Referer", Session.HOME_URL)
                        setRequestProperty("X-IG-App-ID", IG_APP_ID)
                        setRequestProperty("X-ASBD-ID", IG_ASBD_ID)
                        setRequestProperty("X-Requested-With", "XMLHttpRequest")
                    }
                    cookies.getCookie(Session.HOME_URL)?.let { all ->
                        setRequestProperty("Cookie", all)
                        Regex("(?:^|;\\s*)csrftoken=([^;]+)").find(all)?.groupValues?.get(1)?.let { setRequestProperty("X-CSRFToken", it) }
                    }
                }
                val status = conn.responseCode
                conn.headerFields["Set-Cookie"]?.forEach { cookies.setCookie(Session.HOME_URL, it) }
                val stream = if (status >= 400) conn.errorStream else conn.inputStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                HttpResult(status, conn.url.toString(), text)
            } catch (e: SocketTimeoutException) {
                throw TransportException("timeout", "No answer within ${timeoutMs / 1000}s")
            } catch (e: TransportException) {
                throw e
            } catch (e: IOException) {
                throw TransportException("io", e.javaClass.simpleName + ": " + (e.message ?: ""))
            } finally {
                conn?.disconnect()
            }
        }
    }
}

/**
 * Runs fetch() inside a hidden WebView on instagram.com, the way the site itself calls its API.
 * Every request has a timeout on both sides (AbortController in JS, a Kotlin timeout around it),
 * and a WebView whose renderer died is thrown away and rebuilt on the next request.
 */
class WebViewTransport(private val context: Context, private val log: (String) -> Unit = {}) : Transport {
    override val name = "webview"
    private val main = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var ready: CompletableDeferred<Unit>? = null
    private val pending = ConcurrentHashMap<String, CompletableDeferred<HttpResult>>()
    private val seq = AtomicLong()
    @Volatile private var closed = false

    private val shim = """
        (() => {
          if (window.imudFetch) return;
          const ctl = new Map();
          window.imudFetch = (token, path, timeoutMs) => {
            const ac = new AbortController();
            ctl.set(token, ac);
            const timer = setTimeout(() => ac.abort(), timeoutMs);
            fetch(path, {
              headers: { "X-IG-App-ID": "$IG_APP_ID", "X-ASBD-ID": "$IG_ASBD_ID", "X-Requested-With": "XMLHttpRequest" },
              credentials: "include",
              signal: ac.signal,
            })
              .then(async (r) => {
                const t = await r.text();
                clearTimeout(timer); ctl.delete(token);
                ImudBridge.onFetch(token, r.status, r.url, t, "");
              })
              .catch((e) => {
                clearTimeout(timer); ctl.delete(token);
                ImudBridge.onFetch(token, 0, "", "", e && e.name === "AbortError" ? "timeout" : String((e && e.message) || e));
              });
          };
          window.imudAbort = (token) => { const ac = ctl.get(token); if (ac) ac.abort(); };
          ImudBridge.onShimReady();
        })();
    """.trimIndent()

    private inner class Bridge {
        @JavascriptInterface
        fun onFetch(token: String, status: Int, url: String, text: String, error: String) {
            val d = pending.remove(token) ?: return
            if (error.isNotEmpty()) {
                val kind = if (error == "timeout") "timeout" else "io"
                d.completeExceptionally(TransportException(kind, "fetch: $error"))
            } else {
                d.complete(HttpResult(status, url, text))
            }
        }

        @JavascriptInterface
        fun onShimReady() {
            ready?.complete(Unit)
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun create(): CompletableDeferred<Unit> {
        val signal = CompletableDeferred<Unit>()
        ready = signal
        val wv = WebView(context)
        webView = wv
        wv.resumeTimers()
        Session.configure(wv)
        wv.addJavascriptInterface(Bridge(), "ImudBridge")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
                request?.url?.scheme?.startsWith("http") != true

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view !== webView || url == null || signal.isCompleted) return
                if (url.contains("/accounts/login") || url.contains("/challenge")) {
                    signal.completeExceptionally(IgError(if (url.contains("/challenge")) "checkpoint" else "not_logged_in", "Instagram opened $url"))
                    return
                }
                if (!url.startsWith(Session.HOME_URL)) return
                view?.evaluateJavascript(shim, null)
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                val crashed = detail?.didCrash() == true
                log("WebView renderer gone (${if (crashed) "crashed" else "killed by the system"}), rebuilding")
                if (view === webView) dropWebView()
                else runCatching { view?.destroy() }
                failPending(TransportException("renderer", "WebView renderer gone"))
                return true
            }
        }
        wv.onResume()
        wv.loadUrl(Session.HOME_URL)
        return signal
    }

    private fun dropWebView() {
        val wv = webView ?: return
        webView = null
        ready?.let { if (!it.isCompleted) it.completeExceptionally(TransportException("renderer", "WebView dropped")) }
        ready = null
        runCatching {
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.destroy()
        }
    }

    private fun failPending(e: Throwable) {
        val all = pending.values.toList()
        pending.clear()
        all.forEach { it.completeExceptionally(e) }
    }

    private suspend fun ensureReady() {
        if (closed) throw TransportException("closed", "Transport closed")
        val signal = withContext(Dispatchers.Main) {
            val current = ready
            if (webView != null && current != null && !(current.isCompleted && current.getCompletionExceptionOrNull() != null)) current
            else {
                dropWebView()
                log("loading instagram.com in the hidden WebView")
                create()
            }
        }
        val ok = withTimeoutOrNull(LOAD_TIMEOUT_MS) { signal.await() }
        if (ok == null) {
            withContext(Dispatchers.Main) { dropWebView() }
            throw TransportException("load", "instagram.com did not load within ${LOAD_TIMEOUT_MS / 1000}s")
        }
    }

    override suspend fun get(path: String, timeoutMs: Long): HttpResult {
        ensureReady()
        val token = "r" + seq.incrementAndGet()
        val result = CompletableDeferred<HttpResult>()
        pending[token] = result
        withContext(Dispatchers.Main) {
            val wv = webView ?: throw TransportException("renderer", "WebView gone")
            // The shim goes along with every call: if Instagram's page reloaded itself, the old one is gone.
            wv.evaluateJavascript(
                shim + "\nwindow.imudFetch(${JSONObject.quote(token)}, ${JSONObject.quote(path)}, $timeoutMs);",
                null,
            )
        }
        // Kotlin-side timeout too: a hidden WebView can throttle the JS timer.
        val r = try {
            withTimeoutOrNull(timeoutMs + 5_000) { result.await() }
        } finally {
            pending.remove(token)
        }
        if (r == null) {
            withContext(Dispatchers.Main) {
                webView?.evaluateJavascript("window.imudAbort && window.imudAbort(${JSONObject.quote(token)})", null)
            }
            throw TransportException("timeout", "No answer within ${timeoutMs / 1000}s")
        }
        return r
    }

    override suspend fun reset() {
        withContext(Dispatchers.Main) { dropWebView() }
        failPending(TransportException("io", "Transport reset"))
    }

    override fun close() {
        closed = true
        failPending(TransportException("closed", "Transport closed"))
        main.post { dropWebView() }
    }

    companion object {
        private const val LOAD_TIMEOUT_MS = 60_000L
    }
}
