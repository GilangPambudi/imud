package dev.pambudi.imud

import android.app.Application
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.engine.Notifier
import dev.pambudi.imud.engine.Scheduler
import dev.pambudi.imud.engine.SnapshotService
import dev.pambudi.imud.log.AppLog

class ImudApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { AppLog.e("crash", "uncaught on ${thread.name}", error) }
            previous?.uncaughtException(thread, error)
        }
        AppLog.i("app", "start ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}), Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        Db.init(this)
        Prefs.init(this)
        Notifier.createChannels(this)
        if (SnapshotService.live.value == null) Db.failStaleRunning(getString(R.string.err_stale))
        Db.snapshots.value
            .firstOrNull { it.targetIgId.isNotEmpty() && it.targetIgId == it.ownerIgId && it.targetUsername.isNotBlank() }
            ?.let { if (Prefs.username(it.ownerIgId) == null) Prefs.setUsername(it.ownerIgId, it.targetUsername) }
        Scheduler.rearmIfLost(this)
    }
}
