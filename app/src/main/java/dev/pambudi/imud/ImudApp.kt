package dev.pambudi.imud

import android.app.Application
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.engine.Notifier
import dev.pambudi.imud.engine.Scheduler
import dev.pambudi.imud.engine.SnapshotService

class ImudApp : Application() {
    override fun onCreate() {
        super.onCreate()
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
