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
        Scheduler.rearmIfLost(this)
    }
}
