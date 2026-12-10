package com.kartik.studentorganizer.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Fired by AlarmManager for deadline and check-in reminders: posts the
 * notification, then resyncs so the next check-in (and any changed tasks)
 * are scheduled from current data.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.postFromIntent(context, intent)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                reminderScheduler(context).resync()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun reminderScheduler(context: Context): ReminderScheduler {
            val appContext = context.applicationContext
            return ReminderScheduler(
                context = appContext,
                repository = OrganizerRepository(AppDatabase.get(appContext)),
                preferences = AppPreferences(appContext),
            )
        }
    }
}

/** Re-schedules reminders after a reboot (alarms do not survive one). */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderReceiver.reminderScheduler(context).resync()
            } finally {
                pending.finish()
            }
        }
    }
}
