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
            .apply()
    }

    var scheduleRetry: Int
        get() = prefs.getInt(K_SCHEDULE_RETRY, 0)
        set(value) = prefs.edit().putInt(K_SCHEDULE_RETRY, value).apply()

    var nextRunAt: Long
        get() = prefs.getLong(K_NEXT_RUN, 0L)
        set(value) = prefs.edit().putLong(K_NEXT_RUN, value).apply()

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
}
