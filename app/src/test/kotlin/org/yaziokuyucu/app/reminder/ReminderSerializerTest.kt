package org.yaziokuyucu.app.reminder

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.rules.DeadlineKind

class ReminderSerializerTest {
    @Test
    fun roundTripsMinimalReminderFieldsOnly() {
        val original = StoredReminder(
            id = 42,
            triggerEpochMillis = 1_797_318_000_000L,
            effectiveDueDateIso = LocalDate(2026, 12, 17).toString(),
            documentType = DocumentType.ICRA_ODEME_EMRI,
            deadlineKind = DeadlineKind.PAYMENT_OR_OBJECTION,
        )

        val encoded = ReminderSerializer.encode(original)
        assertEquals(5, encoded.split("|").size)
        val decoded = ReminderSerializer.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun rejectsMalformedEncodedRecords() {
        assertNull(ReminderSerializer.decode("broken"))
        assertNull(ReminderSerializer.decode("1|not_a_long|2026-12-17|ICRA_ODEME_EMRI|PAYMENT_OR_OBJECTION"))
        assertNull(ReminderSerializer.decode("1|1000|17.12.2026|ICRA_ODEME_EMRI|PAYMENT_OR_OBJECTION"))
        assertNull(ReminderSerializer.decode("1|1000|2026-12-17|UNKNOWN_TYPE|PAYMENT_OR_OBJECTION"))
    }
}
