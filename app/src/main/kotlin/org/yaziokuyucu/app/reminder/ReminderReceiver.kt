package org.yaziokuyucu.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.yaziokuyucu.app.MainActivity
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.summary.AndroidStringLookup
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.rules.DeadlineKind

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMINDER_TRIGGER) return

        val reminderId = intent.getIntExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1)
        val dueIso = intent.getStringExtra(ReminderScheduler.EXTRA_DUE_DATE_ISO) ?: return
        val docTypeName = intent.getStringExtra(ReminderScheduler.EXTRA_DOC_TYPE) ?: return
        val kindName = intent.getStringExtra(ReminderScheduler.EXTRA_DEADLINE_KIND) ?: return

        val dueDate = runCatching { LocalDate.parse(dueIso) }.getOrNull() ?: return
        val docType = runCatching { DocumentType.valueOf(docTypeName) }.getOrNull() ?: return
        val kind = runCatching { DeadlineKind.valueOf(kindName) }.getOrNull() ?: return

        showNotification(context, reminderId, docType, kind, dueDate)

        // Decision 4c: delete reminder record from DataStore once the alarm has fired.
        if (reminderId != -1) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    ReminderStore(context.applicationContext).deleteById(reminderId)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private fun showNotification(
        context: Context,
        notificationId: Int,
        docType: DocumentType,
        kind: DeadlineKind,
        dueDate: LocalDate,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val strings = AndroidStringLookup(context.resources)
        val body = ReminderDateFormatter.formatNotificationBody(docType, kind, dueDate, strings)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "yazi_okuyucu_deadlines"
    }
}
