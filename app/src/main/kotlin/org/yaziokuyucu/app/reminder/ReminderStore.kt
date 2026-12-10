package org.yaziokuyucu.app.reminder

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.rules.DeadlineKind

private val Context.reminderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yazi_okuyucu_reminders",
)

/**
 * Minimal reminder record persisted in app-private DataStore (Decision 4c).
 * Intentionally excludes amount, person name, institution name, case number, and document text.
 */
data class StoredReminder(
    val id: Int,
    val triggerEpochMillis: Long,
    val effectiveDueDateIso: String,
    val documentType: DocumentType,
    val deadlineKind: DeadlineKind,
)

object ReminderSerializer {
    private const val DELIMITER = "|"

    fun encode(reminder: StoredReminder): String = listOf(
        reminder.id.toString(),
        reminder.triggerEpochMillis.toString(),
        reminder.effectiveDueDateIso,
        reminder.documentType.name,
        reminder.deadlineKind.name,
    ).joinToString(DELIMITER)

    fun decode(raw: String): StoredReminder? {
        val parts = raw.split(DELIMITER)
        if (parts.size != 5) return null
        val id = parts[0].toIntOrNull() ?: return null
        val triggerMillis = parts[1].toLongOrNull() ?: return null
        val dueIso = parts[2]
        if (!ISO_DATE_REGEX.matches(dueIso)) return null
        val docType = runCatching { DocumentType.valueOf(parts[3]) }.getOrNull() ?: return null
        val kind = runCatching { DeadlineKind.valueOf(parts[4]) }.getOrNull() ?: return null
        return StoredReminder(
            id = id,
            triggerEpochMillis = triggerMillis,
            effectiveDueDateIso = dueIso,
            documentType = docType,
            deadlineKind = kind,
        )
    }

    private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
}

class ReminderStore(private val context: Context) {
    private val remindersKey = stringSetPreferencesKey("scheduled_reminders_v1")

    val remindersFlow: Flow<List<StoredReminder>> = context.reminderDataStore.data.map { prefs ->
        val rawSet = prefs[remindersKey].orEmpty()
        rawSet.mapNotNull(ReminderSerializer::decode).sortedBy { it.triggerEpochMillis }
    }

    suspend fun getAll(): List<StoredReminder> = remindersFlow.first()

    suspend fun save(reminder: StoredReminder) {
        context.reminderDataStore.edit { prefs ->
            val existing = prefs[remindersKey].orEmpty()
                .mapNotNull(ReminderSerializer::decode)
                .filterNot { it.id == reminder.id }
            prefs[remindersKey] = (existing + reminder).map(ReminderSerializer::encode).toSet()
        }
    }

    suspend fun deleteById(id: Int) {
        context.reminderDataStore.edit { prefs ->
            val updated = prefs[remindersKey].orEmpty()
                .mapNotNull(ReminderSerializer::decode)
                .filterNot { it.id == id }
                .map(ReminderSerializer::encode)
                .toSet()
            prefs[remindersKey] = updated
        }
    }
}
