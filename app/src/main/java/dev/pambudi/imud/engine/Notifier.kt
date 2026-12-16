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
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.Status
import java.text.DateFormat
import java.util.Date

object Notifier {
    const val CHANNEL_PROGRESS = "snapshot_progress"
    const val CHANNEL_STATUS = "snapshot_status"
    const val CHANNEL_CHANGES = "snapshot_changes"
    const val ID_PROGRESS = 1001
    const val ID_STATUS = 1002
    const val ID_CHANGES = 1003
    const val EXTRA_OPEN = "dev.pambudi.imud.extra.OPEN"
    const val OPEN_LOGIN = "login"
    const val OPEN_RESULT = "result:"
    private const val RATE_LIMIT_WAIT_MS = 2 * 60 * 60 * 1000L

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PROGRESS, context.getString(R.string.notif_channel_progress), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_STATUS, context.getString(R.string.notif_channel_status), NotificationManager.IMPORTANCE_DEFAULT),
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_CHANGES, context.getString(R.string.notif_channel_changes), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    fun openApp(context: Context, request: Int = 0, open: String? = null): PendingIntent =
        PendingIntent.getActivity(
            context, request,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { if (open != null) putExtra(EXTRA_OPEN, open) },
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
        notify(context, ID_STATUS, statusBuilder(context, title, body).build())
    }

    fun failed(context: Context, code: String?, message: String) {
        val title = context.getString(R.string.err_title)
        when (code) {
            "session" -> {
                val n = statusBuilder(context, title, message)
                    .addAction(0, context.getString(R.string.login_again), openApp(context, 3, OPEN_LOGIN))
                    .build()
                notify(context, ID_STATUS, n)
            }
            "rate_limit" -> {
                val at = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(System.currentTimeMillis() + RATE_LIMIT_WAIT_MS))
                status(context, title, context.getString(R.string.notif_rate_limit, at))
            }
            else -> status(context, title, message)
        }
    }

    fun afterSnapshot(context: Context, snapshotId: Long) {
        if (!Prefs.settings.value.notifyChanges) return
        val s = Db.snapshot(snapshotId) ?: return
        if (s.status != Status.DONE || !s.complete || s.targetIgId.isEmpty() || s.targetIgId != s.ownerIgId) return
        val count = runCatching { unfollowedCount(s.id, s.targetIgId, s.createdAt) }.getOrDefault(0)
        if (count <= 0) return
        val title = context.resources.getQuantityString(R.plurals.notif_unfollow, count, count)
        val body = context.getString(R.string.notif_unfollow_body, s.targetUsername)
        val n = NotificationCompat.Builder(context, CHANNEL_CHANGES)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openApp(context, 2, OPEN_RESULT + s.id))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        notify(context, ID_CHANGES, n)
    }

    private fun unfollowedCount(snapshotId: Long, targetId: String, createdAt: Long): Int {
        val db = Db.db
        val prev = db.rawQuery(
            """SELECT id FROM snapshots WHERE target_ig_id = ? AND status = ? AND complete = 1 AND id != ? AND created_at < ?
                ORDER BY created_at DESC LIMIT 1""",
            arrayOf(targetId, Status.DONE, snapshotId.toString(), createdAt.toString()),
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else return 0 }
        return db.rawQuery(
            """SELECT COUNT(*) FROM snapshot_users p WHERE p.snapshot_id = ? AND p.follower = 1
                AND p.ig_user_id NOT IN (SELECT ig_user_id FROM exceptions)
                AND NOT EXISTS (SELECT 1 FROM snapshot_users c WHERE c.snapshot_id = ? AND c.ig_user_id = p.ig_user_id AND c.follower = 1)""",
            arrayOf(prev.toString(), snapshotId.toString()),
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    }

    private fun statusBuilder(context: Context, title: String, body: String) =
        NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openApp(context, 1))
            .setAutoCancel(true)

    private fun notify(context: Context, id: Int, n: Notification) {
        runCatching { context.getSystemService(NotificationManager::class.java)?.notify(id, n) }
    }
}
