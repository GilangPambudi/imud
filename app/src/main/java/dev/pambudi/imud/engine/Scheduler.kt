package dev.pambudi.imud.engine

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.Settings
import java.time.LocalDateTime
import java.time.ZoneId

object Scheduler {
    const val ACTION_ALARM = "dev.pambudi.imud.action.SNAPSHOT_ALARM"
    private const val ALARM_REQUEST = 2001
    private const val RETRY_MS = 60 * 60 * 1000L
    private const val MAX_RETRIES = 3
    private const val LOST_SLACK_MS = 5 * 60 * 1000L

    fun minutes(time: String): Int {
        val h = time.substringBefore(':').toIntOrNull() ?: 9
        val m = time.substringAfter(':', "0").toIntOrNull() ?: 0
        return (h.coerceIn(0, 23)) * 60 + m.coerceIn(0, 59)
    }

    fun nextAt(s: Settings, now: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        if (s.scheduleMode != "daily" && s.scheduleMode != "weekly") return null
        val m = minutes(s.scheduleTime)
        var t = now.toLocalDate().atTime(m / 60, m % 60)
        if (s.scheduleMode == "daily") return if (t.isAfter(now)) t else t.plusDays(1)
        var add = (s.scheduleDay - t.dayOfWeek.value + 7) % 7
        if (add == 0 && !t.isAfter(now)) add = 7
        t = t.plusDays(add.toLong())
        return t
    }

    private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun arm(context: Context) {
        val next = nextAt(Prefs.settings.value)
        if (next == null) {
            cancel(context)
            return
        }
        Prefs.scheduleRetry = 0
        scheduleAt(context, millis(next))
    }

    fun rearmIfLost(context: Context) {
        if (nextAt(Prefs.settings.value) == null) return
        if (Prefs.nextRunAt < System.currentTimeMillis() - LOST_SLACK_MS) arm(context)
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context))
        Prefs.nextRunAt = 0L
        Prefs.scheduleRetry = 0
    }

    fun onAlarm(context: Context) {
        if (nextAt(Prefs.settings.value) == null) return
        if (SnapshotService.live.value != null) {
            arm(context)
            return
        }
        if (!SnapshotService.isOnline(context)) {
            val attempt = Prefs.scheduleRetry + 1
            if (attempt <= MAX_RETRIES) {
                scheduleAt(context, System.currentTimeMillis() + RETRY_MS)
                Prefs.scheduleRetry = attempt
            } else {
                arm(context)
                Notifier.status(context, context.getString(R.string.notif_sched_failed_title), context.getString(R.string.notif_sched_offline))
            }
            return
        }
        arm(context)
        runCatching { SnapshotService.start(context, source = "scheduled") }.onFailure {
            Notifier.status(context, context.getString(R.string.notif_sched_failed_title), context.getString(R.string.notif_sched_start_failed))
        }
    }

    @SuppressLint("MissingPermission")
    private fun scheduleAt(context: Context, triggerAt: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(context)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
                .onFailure { am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
        }
        Prefs.nextRunAt = triggerAt
    }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, ALARM_REQUEST,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

    @SuppressLint("BatteryLife")
    fun requestBatteryExemption(context: Context) {
        val intent = Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
}
