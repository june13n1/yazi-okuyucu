package org.yaziokuyucu.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.rules.DeadlineKind

/**
 * Schedules and cancels document reminders using `AlarmManager.setWindow` (30-minute window,
 * e.g. 10:00-10:30) without requesting `SCHEDULE_EXACT_ALARM` per Decision 4c.
 */
class ReminderScheduler(
    private val context: Context,
    private val store: ReminderStore,
) {
    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    suspend fun scheduleNew(
        triggerAt: LocalDateTime,
        effectiveDueDate: LocalDate,
        documentType: DocumentType,
        deadlineKind: DeadlineKind,
    ): StoredReminder {
        val triggerMillis = ReminderDateFormatter.toEpochMillis(triggerAt)
        val reminderId = generateId(triggerMillis, documentType, deadlineKind)
        val stored = StoredReminder(
            id = reminderId,
            triggerEpochMillis = triggerMillis,
            effectiveDueDateIso = effectiveDueDate.toString(),
            documentType = documentType,
            deadlineKind = deadlineKind,
        )
        store.save(stored)
        registerAlarm(stored)
        return stored
    }

    fun registerAlarm(reminder: StoredReminder) {
        val pendingIntent = buildPendingIntent(reminder)
        alarmManager.setWindow(
            AlarmManager.RTC_WAKEUP,
            reminder.triggerEpochMillis,
            WINDOW_LENGTH_MILLIS,
            pendingIntent,
        )
    }

    suspend fun cancel(reminderId: Int) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER_TRIGGER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        store.deleteById(reminderId)
    }

    private fun buildPendingIntent(reminder: StoredReminder): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER_TRIGGER
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_DUE_DATE_ISO, reminder.effectiveDueDateIso)
            putExtra(EXTRA_DOC_TYPE, reminder.documentType.name)
            putExtra(EXTRA_DEADLINE_KIND, reminder.deadlineKind.name)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun generateId(
        triggerMillis: Long,
        documentType: DocumentType,
        deadlineKind: DeadlineKind,
    ): Int {
        val raw = "${triggerMillis}_${documentType.name}_${deadlineKind.name}".hashCode()
        return if (raw == Int.MIN_VALUE) 1 else kotlin.math.abs(raw)
    }

    companion object {
        const val ACTION_REMINDER_TRIGGER = "org.yaziokuyucu.app.ACTION_REMINDER_TRIGGER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_DUE_DATE_ISO = "extra_due_date_iso"
        const val EXTRA_DOC_TYPE = "extra_doc_type"
        const val EXTRA_DEADLINE_KIND = "extra_deadline_kind"
        private const val WINDOW_LENGTH_MILLIS = 30L * 60L * 1000L
    }
}
