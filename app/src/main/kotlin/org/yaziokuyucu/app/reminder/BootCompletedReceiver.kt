package org.yaziokuyucu.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores pending minimal DataStore reminders after device reboot (Decision 4c).
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val store = ReminderStore(appContext)
                val scheduler = ReminderScheduler(appContext, store)
                val nowMillis = System.currentTimeMillis()
                val all = store.getAll()
                for (reminder in all) {
                    if (reminder.triggerEpochMillis > nowMillis) {
                        scheduler.registerAlarm(reminder)
                    } else {
                        store.deleteById(reminder.id)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
