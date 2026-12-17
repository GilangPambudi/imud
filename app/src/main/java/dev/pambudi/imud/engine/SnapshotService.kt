package dev.pambudi.imud.engine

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
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgUser
import dev.pambudi.imud.data.Lists
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.Status
import dev.pambudi.imud.log.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.ceil

data class LiveSnapshot(
    val snapshotId: Long = 0,
    /** profile, followers, following, search, rest, retry, offline, recover */
    val phase: String = "",
    val followers: Int = 0,
    val followersTotal: Int = 0,
    val following: Int = 0,
    val followingTotal: Int = 0,
    val waitLeftMs: Long = 0,
    val rests: Int = 0,
    val maxRests: Int = 0,
    val attempt: Int = 0,
    val maxAttempts: Int = 0,
    val recoveries: Int = 0,
    val maxRecoveries: Int = 0,
    val recent: List<FoundUser> = emptyList(),
)

data class FoundUser(val user: IgUser, val kind: String)

private const val RECENT_LIMIT = 60

/** Text for the phases that wait (rest, retry, offline, recover); null for the others. */
fun waitText(context: Context, live: LiveSnapshot): String? {
    val secs = ceil(live.waitLeftMs / 1000.0).toInt()
    return when (live.phase) {
        "rest" -> context.getString(R.string.resting, secs, live.rests, live.maxRests)
        "retry" -> context.getString(R.string.phase_retry, secs, live.attempt, live.maxAttempts)
        "offline" -> context.getString(R.string.phase_offline, ceil(live.waitLeftMs / 60_000.0).toInt())
        "recover" -> context.getString(R.string.phase_recover, secs, live.recoveries, live.maxRecoveries)
        "cooldown" -> context.getString(R.string.phase_cooldown, ceil(live.waitLeftMs / 60_000.0).toInt())
        else -> null
    }
}

class SnapshotService : Service() {

    companion object {
        const val ACTION_STOP = "dev.pambudi.imud.action.STOP"
        private const val EXTRA_USERNAME = "username"
        private const val EXTRA_SOURCE = "source"
        private const val EXTRA_RESUME = "resume"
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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var network: NetworkMonitor
    private var runJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile private var snapshotId = 0L
    private var ownerId = ""
    private var targetUsername: String? = null
    private var tag = "snap"
    @Volatile private var finished = false
    @Volatile private var cancelRequested = false
    @Volatile private var lastNotify = 0L
    @Volatile private var repeating = false

    // What this run has so far, so a recovery continues where it stopped.
    private val followerIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val followingIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    @Volatile private var cursorFollowers: String? = null
    @Volatile private var cursorFollowing: String? = null
    @Volatile private var searchedFollowers: Map<String, Boolean> = emptyMap()
    @Volatile private var searchedFollowing: Map<String, Boolean> = emptyMap()
    private val positions = ConcurrentHashMap(mapOf("followers" to 0, "following" to 0))

    private val forceCancel = Runnable { finish(Status.CANCELLED, null, null) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        Db.init(this)
        Prefs.init(this)
        Notifier.createChannels(this)
        network = NetworkMonitor(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground(getString(R.string.notif_preparing))
        if (intent?.action == ACTION_STOP) {
            if (snapshotId == 0L) {
                stopSelfNow()
            } else if (!finished) {
                AppLog.i(tag, "cancel requested")
                cancelRequested = true
                runJob?.cancel()
                main.postDelayed(forceCancel, CANCEL_GRACE_MS)
            }
            return START_NOT_STICKY
        }
        if (snapshotId != 0L) return START_NOT_STICKY

        val owner = Session.userId()
        if (owner == null) {
            AppLog.w("snap", "start refused: no Instagram session")
            Notifier.failed(this, "session", getString(R.string.err_session))
            stopSelfNow()
            return START_NOT_STICKY
        }
        ownerId = owner
        targetUsername = intent?.getStringExtra(EXTRA_USERNAME)?.takeIf { it.isNotBlank() }
        val source = intent?.getStringExtra(EXTRA_SOURCE) ?: "manual"
        val resume = intent?.getLongExtra(EXTRA_RESUME, 0L)?.takeIf { it > 0 }?.let { Db.snapshot(it) }
        if (resume != null) {
            snapshotId = resume.id
            if (resume.targetIgId != owner) targetUsername = resume.targetUsername
            Lists.reopen(resume.id)
            val (followers, following) = Lists.resumeIds(resume.id)
            followerIds += followers
            followingIds += following
            val (cf, cg) = Db.cursors(resume.id)
            cursorFollowers = cf
            cursorFollowing = cg
            searchedFollowers = Prefs.searched(resume.id, "followers")
            searchedFollowing = Prefs.searched(resume.id, "following")
            positions["followers"] = followers.size
            positions["following"] = following.size
            _live.value = LiveSnapshot(
                snapshotId = snapshotId, phase = "profile",
                followers = followers.size, followersTotal = resume.followersCount,
                following = following.size, followingTotal = resume.followingCount,
            )
        } else {
            val allowedAt = Prefs.nextSnapshotAllowedAt()
            if (allowedAt > 0) {
                val at = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(allowedAt))
                AppLog.w("snap", "new snapshot refused: minimum gap between snapshots, next one at $at")
                Notifier.status(this, getString(R.string.gap_title), getString(R.string.gap_body, at))
                stopSelfNow()
                return START_NOT_STICKY
            }
            Prefs.lastSnapshotAt = System.currentTimeMillis()
            val own = targetUsername == null
            snapshotId = Db.create(
                ownerIgId = owner,
                targetIgId = if (own) owner else "",
                targetUsername = targetUsername ?: Prefs.username(owner).orEmpty(),
                source = source,
            )
            _live.value = LiveSnapshot(snapshotId = snapshotId, phase = "profile")
        }
        tag = "snap#$snapshotId"
        AppLog.i(
            tag,
            "start source=$source target=${targetUsername ?: "own account"} " +
                if (resume != null) "resume with ${followerIds.size} followers, ${followingIds.size} following, cursors=${cursorFollowers}/${cursorFollowing}" else "new",
        )
        acquireWakeLock()
        network.start()
        runJob = scope.launch { runLoop() }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        AppLog.w(tag, "Android foreground time limit reached")
        finish(Status.FAILED, "timeout", getString(R.string.err_timeout))
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        if (!finished && snapshotId != 0L) {
            AppLog.w(tag, "service destroyed while running")
            finish(Status.FAILED, "timeout", getString(R.string.err_timeout))
        }
        scope.cancel()
        network.stop()
        releaseWakeLock()
        io.shutdown()
        super.onDestroy()
    }

    // ---------- the run ----------

    private fun log(level: Char, message: String) = when (level) {
        'E' -> AppLog.e(tag, message)
        'W' -> AppLog.w(tag, message)
        else -> AppLog.i(tag, message)
    }

    private fun input() = RunInput(
        userId = ownerId,
        username = targetUsername ?: Prefs.username(ownerId),
        followers = followerIds.toSet(),
        following = followingIds.toSet(),
        cursorFollowers = cursorFollowers,
        cursorFollowing = cursorFollowing,
        searchedFollowers = searchedFollowers,
        searchedFollowing = searchedFollowing,
    )

    private fun transportFor(cfg: FetchConfig): Transport =
        if (cfg.engine == "native" || cfg.engine == "app") NativeTransport(applicationContext, asApp = cfg.engine == "app")
        else WebViewTransport(applicationContext) { AppLog.w(tag, it) }

    private suspend fun runLoop() {
        val cfg = FetchConfig.from(Prefs.settings.value)
        val budget = RequestBudget(cfg.hourlyCap, { Prefs.requestTimes }, { Prefs.requestTimes = it })
        log('I', "requests in the last hour: ${budget.used(System.currentTimeMillis())}/${if (cfg.hourlyCap > 0) cfg.hourlyCap else "no limit"}")
        try {
            runAttempts(cfg, budget)
        } finally {
            budget.flush()
        }
    }

    private suspend fun runAttempts(cfg: FetchConfig, budget: RequestBudget) {
        var recoveries = 0
        while (true) {
            val transport = transportFor(cfg)
            val engine = IgEngine(cfg, transport, network.online, listener, EngineLog(::log), budget = budget)
            try {
                val result = coroutineScope {
                    val dog = launch { watchdog(engine, cfg) }
                    try {
                        engine.run(input())
                    } finally {
                        dog.cancel()
                    }
                }
                done(result)
                return
            } catch (e: CancellationException) {
                if (cancelRequested) finish(Status.CANCELLED, null, null)
                throw e
            } catch (e: Throwable) {
                val err = e as? IgError ?: IgError("unknown", "${e.javaClass.simpleName}: ${e.message}")
                if (err.code == "cancelled") {
                    finish(Status.CANCELLED, null, null)
                    return
                }
                if (e is IgError) log('E', "stopped: ${err.code}: ${err.message}") else AppLog.e(tag, "unexpected error", e)
                if (cfg.autoRecover && err.code in IgEngine.RECOVERABLE && recoveries < cfg.maxRecoveries && !cancelRequested) {
                    recoveries++
                    val waitMs = 15_000L * recoveries
                    log('W', "recovery $recoveries/${cfg.maxRecoveries} in ${waitMs / 1000}s, continuing from the saved cursor")
                    countdown(waitMs, recoveries, cfg.maxRecoveries)
                    continue
                }
                val (code, message) = errorFor(err.code, err.message.orEmpty())
                finish(Status.FAILED, code, message)
                return
            } finally {
                transport.close()
            }
        }
    }

    private suspend fun watchdog(engine: IgEngine, cfg: FetchConfig) {
        while (true) {
            delay(10_000)
            val idle = System.currentTimeMillis() - engine.lastActivity.get()
            if (idle > cfg.stallMs) {
                log('W', "no sign of life for ${idle / 1000}s, treating the run as stuck")
                throw IgError("stall", "No progress for ${idle / 1000}s")
            }
        }
    }

    private suspend fun countdown(ms: Long, recoveries: Int, max: Int) {
        val end = System.currentTimeMillis() + ms
        while (true) {
            val left = end - System.currentTimeMillis()
            if (left <= 0) break
            _live.value?.let {
                publish(it.copy(phase = "recover", waitLeftMs = left, recoveries = recoveries, maxRecoveries = max), force = it.phase != "recover")
            }
            delay(minOf(1_000L, left))
        }
    }

    private val listener = object : EngineListener {
        override fun onProfile(profile: IgProfile) {
            if (profile.userId == ownerId && profile.username.isNotBlank()) Prefs.setUsername(ownerId, profile.username)
            bg {
                Db.update(
                    snapshotId,
                    ContentValues().apply {
                        put("target_ig_id", profile.userId)
                        put("target_username", profile.username)
                        put("target_full_name", profile.fullName)
                        put("target_pic", profile.picUrl)
                        put("target_verified", profile.isVerified)
                        put("followers_count", profile.followers)
                        put("following_count", profile.following)
                    },
                )
            }
            _live.value?.let { publish(it.copy(followersTotal = profile.followers, followingTotal = profile.following), force = true) }
        }

        override fun onPage(kind: String, users: List<IgUser>) {
            val target = if (kind == "followers") followerIds else followingIds
            val fresh = users.filter { target.add(it.id) }
            if (fresh.isEmpty()) return
            val start = positions.getValue(kind)
            positions[kind] = start + fresh.size
            val sid = snapshotId
            bg { Db.addUsers(sid, kind, fresh, start) }
            val cur = _live.value ?: return
            val found = (fresh.reversed().map { FoundUser(it, kind) } + cur.recent).take(RECENT_LIMIT)
            publish(
                if (kind == "followers") cur.copy(followers = followerIds.size, recent = found)
                else cur.copy(following = followingIds.size, recent = found),
            )
        }

        override fun onCursor(kind: String, cursor: String) {
            if (kind == "followers") cursorFollowers = cursor else cursorFollowing = cursor
            val sid = snapshotId
            // Same single-thread executor as addUsers: the cursor is saved only after the page it follows.
            bg { Db.saveCursor(sid, kind, cursor) }
        }

        override fun onSearched(kind: String, all: Map<String, Boolean>) {
            if (kind == "followers") searchedFollowers = all else searchedFollowing = all
            Prefs.setSearched(snapshotId, kind, all)
        }

        override fun onRepeating(kind: String) {
            repeating = true
        }

        override fun onState(state: EngineState) {
            val cur = _live.value ?: return
            publish(
                cur.copy(
                    phase = state.phase,
                    waitLeftMs = state.waitLeftMs,
                    rests = state.rests,
                    maxRests = state.maxRests,
                    attempt = state.attempt,
                    maxAttempts = state.maxAttempts,
                ),
                force = state.phase != cur.phase,
            )
        }
    }

    // ---------- finishing ----------

    private fun done(r: RunResult) {
        synchronized(this) {
            if (finished) return
            finished = true
        }
        main.removeCallbacksAndMessages(null)
        val sid = snapshotId
        AppLog.i(tag, "saved: followers ${r.followersFetched}/${r.followersTotal}, following ${r.followingFetched}/${r.followingTotal}, complete=${r.complete}")
        bg {
            Db.update(
                sid,
                ContentValues().apply {
                    put("status", Status.DONE)
                    put("complete", r.complete)
                    // Not an error: tells Result why the snapshot is short (Instagram repeated the list).
                    if (repeating && !r.complete) put("error_code", "repeating") else putNull("error_code")
                    put("fetched_followers", r.followersFetched)
                    put("fetched_following", r.followingFetched)
                    put("phase", "")
                },
            )
            Notifier.afterSnapshot(applicationContext, sid)
        }
        _live.value = null
        stopSelfNow()
    }

    private fun finish(status: String, code: String?, message: String?) {
        synchronized(this) {
            if (finished) return
            finished = true
        }
        main.removeCallbacksAndMessages(null)
        runJob?.cancel()
        val id = snapshotId
        val live = _live.value
        AppLog.i(tag, "finished: $status ${code.orEmpty()} ${message.orEmpty()}".trim())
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

    private fun errorFor(code: String, message: String): Pair<String, String> = when (code) {
        "not_logged_in", "checkpoint" -> "session" to getString(R.string.err_session)
        "rate_limited" -> "rate_limit" to getString(R.string.err_rate_limit)
        "not_found" -> "not_found" to getString(R.string.err_not_found)
        "private" -> "private" to getString(R.string.err_private)
        "network", "stall" -> "network" to getString(R.string.err_network)
        "username_unknown" -> "not_found" to getString(R.string.err_username_unknown)
        else -> "unknown" to getString(R.string.err_unknown, message)
    }

    // ---------- plumbing ----------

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
            ?.apply { acquire(3L * 60 * 60 * 1000) }
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.let { runCatching { it.release() } }
        wakeLock = null
    }

    private fun stopSelfNow() {
        network.stop()
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun bg(block: () -> Unit) {
        runCatching {
            io.execute {
                runCatching(block).onFailure { AppLog.e(tag, "database write failed", it) }
            }
        }
    }

    private fun fmt(n: Int) = NumberFormat.getIntegerInstance().format(n)

    private fun publish(live: LiveSnapshot, force: Boolean = false) {
        _live.value = live
        val now = System.currentTimeMillis()
        if (!force && now - lastNotify < 1000) return
        lastNotify = now
        val text = waitText(this, live) ?: when (live.phase) {
            "following" -> getString(R.string.progress_following, fmt(live.following), fmt(live.followingTotal))
            "followers", "search" -> getString(R.string.progress_followers, fmt(live.followers), fmt(live.followersTotal))
            else -> getString(R.string.notif_preparing)
        }
        val (done, total) = if (live.phase == "following") live.following to live.followingTotal else live.followers to live.followersTotal
        Notifier.updateProgress(this, text, done, total)
    }
}
