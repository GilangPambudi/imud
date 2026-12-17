package dev.pambudi.imud.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val onboardingDone: Boolean = false,
    val theme: String = "system",
    val dynamicColor: Boolean = true,
    val navStyle: String = "pill",
    val tabOrder: List<String> = DEFAULT_TABS,
    val navAutoHide: Boolean = true,
    val scheduleMode: String = "off",
    val scheduleDay: Int = 7,
    val scheduleTime: String = "09:00",
    val notifyChanges: Boolean = true,
    val fetchEngine: String = "webview",
    val profileSource: String = "auto",
    val fetchSpeed: String = "normal",
    val pageSize: Int = 12,
    val requestTimeoutSec: Int = 30,
    val maxRetries: Int = 6,
    val offlineWaitMin: Int = 15,
    val restSec: Int = 72,
    val maxRests: Int = 3,
    val adaptivePace: Boolean = true,
    val gapSearch: Boolean = true,
    val autoRecover: Boolean = true,
    val verboseLog: Boolean = true,
    /** Gap search: "save" (40 searches), "normal" (80), "deep" (160, up to 3 letters). */
    val searchDepth: String = "save",
    /** Most requests in any 60 minutes; 0 = no limit. */
    val hourlyCap: Int = 200,
    /** Minutes that must pass between two new snapshots; 0 = off. */
    val snapshotGapMin: Int = 0,
) {
    companion object {
        val DEFAULT_TABS = listOf("home", "history", "exceptions", "settings")
    }
}

object Prefs {
    private lateinit var prefs: SharedPreferences

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("imud", Context.MODE_PRIVATE)
        _settings.value = read()
    }

    fun username(userId: String?): String? = userId?.let { prefs.getString("username_$it", null) }

    fun setUsername(userId: String, username: String) {
        prefs.edit().putString("username_$userId", username).apply()
    }

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        _settings.value = s
        prefs.edit()
            .putBoolean(K_ONBOARDING, s.onboardingDone)
            .putString(K_THEME, s.theme)
            .putBoolean(K_DYNAMIC, s.dynamicColor)
            .putString(K_NAV_STYLE, s.navStyle)
            .putString(K_TAB_ORDER, s.tabOrder.joinToString(","))
            .putBoolean(K_NAV_AUTOHIDE, s.navAutoHide)
            .putString(K_SCHEDULE_MODE, s.scheduleMode)
            .putInt(K_SCHEDULE_DAY, s.scheduleDay)
            .putString(K_SCHEDULE_TIME, s.scheduleTime)
            .putBoolean(K_NOTIFY_CHANGES, s.notifyChanges)
            .putString(K_FETCH_ENGINE, s.fetchEngine)
            .putString(K_PROFILE_SOURCE, s.profileSource)
            .putString(K_FETCH_SPEED, s.fetchSpeed)
            .putInt(K_PAGE_SIZE, s.pageSize)
            .putInt(K_REQUEST_TIMEOUT, s.requestTimeoutSec)
            .putInt(K_MAX_RETRIES, s.maxRetries)
            .putInt(K_OFFLINE_WAIT, s.offlineWaitMin)
            .putInt(K_REST_SEC, s.restSec)
            .putInt(K_MAX_RESTS, s.maxRests)
            .putBoolean(K_ADAPTIVE_PACE, s.adaptivePace)
            .putBoolean(K_GAP_SEARCH, s.gapSearch)
            .putBoolean(K_AUTO_RECOVER, s.autoRecover)
            .putBoolean(K_VERBOSE_LOG, s.verboseLog)
            .putString(K_SEARCH_DEPTH, s.searchDepth)
            .putInt(K_HOURLY_CAP, s.hourlyCap)
            .putInt(K_SNAPSHOT_GAP, s.snapshotGapMin)
            .apply()
    }

    var scheduleRetry: Int
        get() = prefs.getInt(K_SCHEDULE_RETRY, 0)
        set(value) = prefs.edit().putInt(K_SCHEDULE_RETRY, value).apply()

    var nextRunAt: Long
        get() = prefs.getLong(K_NEXT_RUN, 0L)
        set(value) = prefs.edit().putLong(K_NEXT_RUN, value).apply()

    /** When the last new snapshot started (for the minimum gap between snapshots). */
    var lastSnapshotAt: Long
        get() = prefs.getLong(K_LAST_SNAPSHOT, 0L)
        set(value) = prefs.edit().putLong(K_LAST_SNAPSHOT, value).apply()

    /** 0 when a new snapshot may start now, else the moment it may. */
    fun nextSnapshotAllowedAt(now: Long = System.currentTimeMillis()): Long {
        val gap = settings.value.snapshotGapMin * 60_000L
        if (gap <= 0) return 0L
        val at = lastSnapshotAt + gap
        return if (at > now) at else 0L
    }

    /** Request times of the last hour, for the hourly cap; kept across runs. */
    var requestTimes: List<Long>
        get() = prefs.getString(K_REQUEST_TIMES, null).orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        set(value) = prefs.edit().putString(K_REQUEST_TIMES, value.joinToString(",")).apply()

    /** Prefixes the gap search already tried for one list of one snapshot: prefix to "was the answer full". */
    fun searched(snapshotId: Long, kind: String): Map<String, Boolean> =
        prefs.getString("searched_${snapshotId}_$kind", null).orEmpty().split(',').filter { it.length >= 2 }
            .associate { it.dropLast(1) to (it.last() == '1') }

    fun setSearched(snapshotId: Long, kind: String, done: Map<String, Boolean>) {
        prefs.edit().putString("searched_${snapshotId}_$kind", done.entries.joinToString(",") { (p, full) -> p + if (full) "1" else "0" }).apply()
    }

    private fun read() = Settings(
        onboardingDone = prefs.getBoolean(K_ONBOARDING, false),
        theme = prefs.getString(K_THEME, null) ?: "system",
        dynamicColor = prefs.getBoolean(K_DYNAMIC, true),
        navStyle = prefs.getString(K_NAV_STYLE, null) ?: "pill",
        tabOrder = readTabOrder(),
        navAutoHide = prefs.getBoolean(K_NAV_AUTOHIDE, true),
        scheduleMode = prefs.getString(K_SCHEDULE_MODE, null) ?: "off",
        scheduleDay = prefs.getInt(K_SCHEDULE_DAY, 7).coerceIn(1, 7),
        scheduleTime = prefs.getString(K_SCHEDULE_TIME, null) ?: "09:00",
        notifyChanges = prefs.getBoolean(K_NOTIFY_CHANGES, true),
        fetchEngine = prefs.getString(K_FETCH_ENGINE, null) ?: "webview",
        profileSource = prefs.getString(K_PROFILE_SOURCE, null) ?: "auto",
        fetchSpeed = prefs.getString(K_FETCH_SPEED, null) ?: "normal",
        pageSize = prefs.getInt(K_PAGE_SIZE, 12),
        requestTimeoutSec = prefs.getInt(K_REQUEST_TIMEOUT, 30),
        maxRetries = prefs.getInt(K_MAX_RETRIES, 6),
        offlineWaitMin = prefs.getInt(K_OFFLINE_WAIT, 15),
        restSec = prefs.getInt(K_REST_SEC, 72),
        maxRests = prefs.getInt(K_MAX_RESTS, 3),
        adaptivePace = prefs.getBoolean(K_ADAPTIVE_PACE, true),
        gapSearch = prefs.getBoolean(K_GAP_SEARCH, true),
        autoRecover = prefs.getBoolean(K_AUTO_RECOVER, true),
        verboseLog = prefs.getBoolean(K_VERBOSE_LOG, true),
        searchDepth = prefs.getString(K_SEARCH_DEPTH, null) ?: "save",
        hourlyCap = prefs.getInt(K_HOURLY_CAP, 200),
        snapshotGapMin = prefs.getInt(K_SNAPSHOT_GAP, 0),
    )

    private fun readTabOrder(): List<String> {
        val saved = prefs.getString(K_TAB_ORDER, null)?.split(',')?.filter { it in Settings.DEFAULT_TABS }.orEmpty().distinct()
        return saved + Settings.DEFAULT_TABS.filterNot { it in saved }
    }

    private const val K_ONBOARDING = "onboarding_done"
    private const val K_THEME = "theme"
    private const val K_DYNAMIC = "dynamic_color"
    private const val K_NAV_STYLE = "nav_style"
    private const val K_TAB_ORDER = "tab_order"
    private const val K_NAV_AUTOHIDE = "nav_autohide"
    private const val K_SCHEDULE_MODE = "schedule_mode"
    private const val K_SCHEDULE_DAY = "schedule_day"
    private const val K_SCHEDULE_TIME = "schedule_time"
    private const val K_SCHEDULE_RETRY = "schedule_retry"
    private const val K_NOTIFY_CHANGES = "notify_changes"
    private const val K_NEXT_RUN = "next_run_at"
    private const val K_FETCH_ENGINE = "fetch_engine"
    private const val K_PROFILE_SOURCE = "profile_source"
    private const val K_FETCH_SPEED = "fetch_speed"
    private const val K_PAGE_SIZE = "page_size"
    private const val K_REQUEST_TIMEOUT = "request_timeout_sec"
    private const val K_MAX_RETRIES = "max_retries"
    private const val K_OFFLINE_WAIT = "offline_wait_min"
    private const val K_REST_SEC = "rest_sec"
    private const val K_MAX_RESTS = "max_rests"
    private const val K_ADAPTIVE_PACE = "adaptive_pace"
    private const val K_GAP_SEARCH = "gap_search"
    private const val K_AUTO_RECOVER = "auto_recover"
    private const val K_VERBOSE_LOG = "verbose_log"
    private const val K_SEARCH_DEPTH = "search_depth"
    private const val K_HOURLY_CAP = "hourly_cap"
    private const val K_SNAPSHOT_GAP = "snapshot_gap_min"
    private const val K_LAST_SNAPSHOT = "last_snapshot_at"
    private const val K_REQUEST_TIMES = "request_times"
}
