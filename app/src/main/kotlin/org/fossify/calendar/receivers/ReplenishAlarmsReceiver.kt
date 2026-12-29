package org.fossify.calendar.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.fossify.calendar.extensions.scheduleAllEvents
import org.fossify.commons.helpers.ensureBackgroundThread

class ReplenishAlarmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        ensureBackgroundThread {
            try {
                context.scheduleAllEvents()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
