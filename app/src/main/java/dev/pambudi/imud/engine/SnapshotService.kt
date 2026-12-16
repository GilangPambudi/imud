package dev.pambudi.imud.engine

import android.annotation.SuppressLint
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgUser
import dev.pambudi.imud.data.Lists
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.Status
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.concurrent.Executors

data class LiveSnapshot(
    val snapshotId: Long = 0,
    val phase: String = "",
    val followers: Int = 0,
    val followersTotal: Int = 0,
    val following: Int = 0,
    val followingTotal: Int = 0,
    val restLeftMs: Long = 0,
    val rests: Int = 0,
    val recent: List<FoundUser> = emptyList(),
)

data class FoundUser(val user: IgUser, val kind: String)

private const val RECENT_LIMIT = 60

class SnapshotService : Service() {

    companion object {
        const val ACTION_STOP = "dev.pambudi.imud.action.STOP"
        private const val EXTRA_USERNAME = "username"
        private const val EXTRA_SOURCE = "source"
        private const val EXTRA_RESUME = "resume"
        private const val LOAD_TIMEOUT_MS = 60_000L
        private const val CANCEL_GRACE_MS = 5_000L

        private val _live = MutableStateFlow<LiveSnapshot?>(null)
        val live: StateFlow<LiveSnapshot?> = _live.asStateFlow()

        fun isOnline(context: Context): Boolean {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        fun start(context: Context, username: String? = null, source: String = "manual", resumeId: Long = 0L) {
            val intent = Intent(context, SnapshotService::class.java)
                .putExtra(EXTRA_USERNAME, username)
                .putExtra(EXTRA_SOURCE, source)
                .putExtra(EXTRA_RESUME, resumeId)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, SnapshotService::class.java).setAction(ACTION_STOP))
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var webView: WebView? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var snapshotId = 0L
    private var ownerId = ""
    private var targetUsername: String? = null
    private var resumeIds: Pair<List<String>, List<String>>? = null
    private var jobId = ""
    private var injected = false
    private var finished = false
    private var lastNotify = 0L
    private val positions = mutableMapOf("followers" to 0, "following" to 0)

    private val loadTimeout = Runnable { finish(Status.FAILED, "network", getString(R.string.err_load)) }
    private val forceCancel = Runnable { finish(Status.CANCELLED, null, null) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Db.init(this)
        Prefs.init(this)
        Notifier.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground(getString(R.string.notif_preparing))
        if (intent?.action == ACTION_STOP) {
            if (snapshotId == 0L) {
                stopSelfNow()
            } else if (!finished) {
                webView?.evaluateJavascript("window.imudCancel(${JSONObject.quote(jobId)})", null)
                main.postDelayed(forceCancel, CANCEL_GRACE_MS)
            }
            return START_NOT_STICKY
        }
        if (snapshotId != 0L) return START_NOT_STICKY

        val owner = Session.userId()
        if (owner == null) {
            Notifier.failed(this, "session", getString(R.string.err_session))
            stopSelfNow()
            return START_NOT_STICKY
        }
        ownerId = owner
        targetUsername = intent?.getStringExtra(EXTRA_USERNAME)?.takeIf { it.isNotBlank() }
        val resume = intent?.getLongExtra(EXTRA_RESUME, 0L)?.let { Db.snapshot(it) }
        if (resume != null) {
            snapshotId = resume.id
            if (resume.targetIgId != owner) targetUsername = resume.targetUsername
            Lists.reopen(resume.id)
            val (followers, following) = Lists.resumeIds(resume.id)
            resumeIds = followers to following
            positions["followers"] = followers.size
            positions["following"] = following.size
            _live.value = LiveSnapshot(
                snapshotId = snapshotId, phase = "profile",
                followers = followers.size, followersTotal = resume.followersCount,
                following = following.size, followingTotal = resume.followingCount,
            )
        } else {
            val own = targetUsername == null
            snapshotId = Db.create(
                ownerIgId = owner,
                targetIgId = if (own) owner else "",
                targetUsername = targetUsername ?: Prefs.username(owner).orEmpty(),
                source = intent?.getStringExtra(EXTRA_SOURCE) ?: "manual",
            )
            _live.value = LiveSnapshot(snapshotId = snapshotId, phase = "profile")
        }
        jobId = "snap-$snapshotId"
        acquireWakeLock()
        main.post { createWebView() }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        finish(Status.FAILED, "timeout", getString(R.string.err_timeout))
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        destroyWebView()
        releaseWakeLock()
        if (!finished && snapshotId != 0L) finish(Status.FAILED, "timeout", getString(R.string.err_timeout))
        io.shutdown()
        super.onDestroy()
    }

    private fun goForeground(text: String) {
        runCatching {
            ServiceCompat.startForeground(
                this, Notifier.ID_PROGRESS, Notifier.progress(this, text),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        }
    }

    private fun acquireWakeLock() {
        wakeLock = getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "imud::snapshot")
            ?.apply { acquire(60L * 60 * 1000) }
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun createWebView() {
        val script = runCatching { assets.open("ig_fetch.js").bufferedReader().use { it.readText() } }.getOrElse {
            finish(Status.FAILED, "unknown", it.message)
            return
        }
        val wv = WebView(this)
        webView = wv
        wv.resumeTimers()
        Session.configure(wv)
        wv.addJavascriptInterface(Bridge(), "ImudBridge")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
                request?.url?.scheme?.startsWith("http") != true

            override fun onPageFinished(view: WebView?, url: String?) {
                if (injected || finished || url == null) return
                if (url.contains("/accounts/login") || url.contains("/challenge")) {
                    finish(Status.FAILED, "session", getString(R.string.err_session))
                    return
                }
                if (!url.startsWith(Session.HOME_URL)) return
                injected = true
                main.removeCallbacks(loadTimeout)
                val job = JSONObject().put("jobId", jobId).put("userId", ownerId)
                (targetUsername ?: Prefs.username(ownerId))?.let { job.put("username", it) }
                resumeIds?.let { (followers, following) ->
                    val resume = JSONObject()
                    if (followers.isNotEmpty()) resume.put("followers", JSONArray(followers))
                    if (following.isNotEmpty()) resume.put("following", JSONArray(following))
                    job.put("resume", resume)
                }
                view?.evaluateJavascript(script) {
                    view.evaluateJavascript("window.imudRun(${JSONObject.quote(job.toString())})", null)
                }
            }
        }
        wv.onResume()
        main.postDelayed(loadTimeout, LOAD_TIMEOUT_MS)
        wv.loadUrl(Session.HOME_URL)
    }

    private fun destroyWebView() {
        val wv = webView ?: return
        webView = null
        runCatching {
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.destroy()
        }
    }

    private fun bg(block: () -> Unit) {
        runCatching { io.execute(block) }
    }

    private fun fmt(n: Int) = NumberFormat.getIntegerInstance().format(n)

    private fun publish(live: LiveSnapshot, force: Boolean = false) {
        _live.value = live
        val now = System.currentTimeMillis()
        if (!force && now - lastNotify < 1000) return
        lastNotify = now
        val text = when (live.phase) {
            "rest" -> getString(R.string.resting, (live.restLeftMs / 1000).toInt(), live.rests)
            "following" -> getString(R.string.progress_following, fmt(live.following), fmt(live.followingTotal))
            "followers", "search" -> getString(R.string.progress_followers, fmt(live.followers), fmt(live.followersTotal))
            else -> getString(R.string.notif_preparing)
        }
        val (done, total) = if (live.phase == "following") live.following to live.followingTotal else live.followers to live.followersTotal
        Notifier.updateProgress(this, text, done, total)
    }

    private fun finish(status: String, code: String?, message: String?) {
        if (finished) return
        finished = true
        main.removeCallbacksAndMessages(null)
        val id = snapshotId
        val live = _live.value
        bg {
            Db.update(
                id,
                ContentValues().apply {
                    put("status", status)
                    put("error_code", code)
                    put("error_message", message)
                    put("phase", "")
                    if (live != null) {
                        put("fetched_followers", live.followers)
                        put("fetched_following", live.following)
                    }
                },
            )
        }
        _live.value = null
        if (status == Status.FAILED && message != null) Notifier.failed(this, code, message)
        stopSelfNow()
    }

    private fun stopSelfNow() {
        destroyWebView()
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun errorFor(code: String, message: String): Pair<String, String> = when (code) {
        "not_logged_in", "checkpoint" -> "session" to getString(R.string.err_session)
        "rate_limited" -> "rate_limit" to getString(R.string.err_rate_limit)
        "not_found" -> "not_found" to getString(R.string.err_not_found)
        "private" -> "private" to getString(R.string.err_private)
        "network" -> "network" to getString(R.string.err_network)
        "username_unknown" -> "not_found" to getString(R.string.err_username_unknown)
        else -> "unknown" to message
    }

    private inner class Bridge {
        @JavascriptInterface
        fun wait(token: String, ms: Int) {
            main.postDelayed({ webView?.evaluateJavascript("window.imudWake(${JSONObject.quote(token)})", null) }, ms.toLong().coerceAtLeast(0))
        }

        @JavascriptInterface
        fun onProfile(id: String, json: String) {
            val p = JSONObject(json)
            val userId = p.optString("userId")
            val username = p.optString("username")
            if (userId == ownerId && username.isNotBlank()) Prefs.setUsername(ownerId, username)
            val followers = p.optInt("followers")
            val following = p.optInt("following")
            bg {
                Db.update(
                    snapshotId,
                    ContentValues().apply {
                        put("target_ig_id", userId)
                        put("target_username", username)
                        put("target_full_name", p.optString("fullName"))
                        put("target_pic", p.optString("picUrl"))
                        put("target_verified", p.optBoolean("isVerified"))
                        put("followers_count", followers)
                        put("following_count", following)
                    },
                )
            }
            main.post {
                val cur = _live.value ?: return@post
                publish(cur.copy(followersTotal = followers, followingTotal = following), force = true)
            }
        }

        @JavascriptInterface
        fun onProgress(id: String, json: String) {
            val p = JSONObject(json)
            main.post {
                val cur = _live.value ?: return@post
                val phase = p.optString("phase")
                val rests = if (phase == "rest" && cur.phase != "rest") cur.rests + 1 else cur.rests
                publish(cur.copy(phase = phase, restLeftMs = p.optLong("restLeftMs"), rests = rests), force = phase != cur.phase)
            }
        }

        @JavascriptInterface
        fun onPage(id: String, kind: String, json: String) {
            val arr = JSONArray(json)
            val users = (0 until arr.length()).map { i ->
                val u = arr.getJSONObject(i)
                IgUser(u.optString("id"), u.optString("username"), u.optString("fullName"), u.optString("picUrl"), u.optBoolean("isVerified"))
            }
            val start = positions.getValue(kind)
            positions[kind] = start + users.size
            bg { Db.addUsers(snapshotId, kind, users, start) }
            main.post {
                val cur = _live.value ?: return@post
                val found = (users.reversed().map { FoundUser(it, kind) } + cur.recent).take(RECENT_LIMIT)
                publish(
                    if (kind == "followers") cur.copy(followers = cur.followers + users.size, recent = found)
                    else cur.copy(following = cur.following + users.size, recent = found),
                )
            }
        }

        @JavascriptInterface
        fun onDone(id: String, json: String) {
            val p = JSONObject(json)
            main.post {
                if (finished) return@post
                finished = true
                main.removeCallbacksAndMessages(null)
                val sid = snapshotId
                bg {
                    Db.update(
                        sid,
                        ContentValues().apply {
                            put("status", Status.DONE)
                            put("complete", p.optBoolean("complete"))
                            put("fetched_followers", p.optInt("followersFetched"))
                            put("fetched_following", p.optInt("followingFetched"))
                            put("phase", "")
                        },
                    )
                    Notifier.afterSnapshot(applicationContext, sid)
                }
                _live.value = null
                stopSelfNow()
            }
        }

        @JavascriptInterface
        fun onError(id: String, code: String, message: String) {
            main.post {
                if (code == "cancelled") {
                    finish(Status.CANCELLED, null, null)
                } else {
                    val (c, m) = errorFor(code, message)
                    finish(Status.FAILED, c, m)
                }
            }
        }
    }
}
