package dev.pambudi.imud.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.Prefs

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Scheduler.ACTION_ALARM) return
        Prefs.init(context)
        Db.init(context)
        Notifier.createChannels(context)
        Scheduler.onAlarm(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Prefs.init(context)
        if (Scheduler.nextAt(Prefs.settings.value) != null) Scheduler.arm(context)
    }
}
