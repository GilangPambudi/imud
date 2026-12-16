package dev.pambudi.imud.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.pambudi.imud.MainActivity
import dev.pambudi.imud.R

object Notifier {
    const val CHANNEL_PROGRESS = "snapshot_progress"
    const val CHANNEL_STATUS = "snapshot_status"
    const val ID_PROGRESS = 1001
    const val ID_STATUS = 1002

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PROGRESS, context.getString(R.string.notif_channel_progress), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_STATUS, context.getString(R.string.notif_channel_status), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun openApp(context: Context, request: Int = 0): PendingIntent =
        PendingIntent.getActivity(
            context, request,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun progress(context: Context, text: String, done: Int = -1, total: Int = 0): Notification {
        val stop = PendingIntent.getService(
            context, 10,
            Intent(context, SnapshotService::class.java).setAction(SnapshotService.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openApp(context))
            .addAction(0, context.getString(R.string.cancel), stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .apply { if (done >= 0 && total > 0) setProgress(total, done.coerceAtMost(total), false) else setProgress(0, 0, true) }
            .build()
    }

    fun updateProgress(context: Context, text: String, done: Int = -1, total: Int = 0) {
        notify(context, ID_PROGRESS, progress(context, text, done, total))
    }

    fun status(context: Context, title: String, body: String) {
        val n = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openApp(context, 1))
            .setAutoCancel(true)
            .build()
        notify(context, ID_STATUS, n)
    }

    private fun notify(context: Context, id: Int, n: Notification) {
        runCatching { context.getSystemService(NotificationManager::class.java)?.notify(id, n) }
    }
}
