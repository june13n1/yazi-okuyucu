package org.yaziokuyucu.app.reminder

import androidx.annotation.StringRes
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.number
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.summary.StringLookup
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.rules.DeadlineKind
import java.time.Instant
import java.time.ZoneId

/**
 * Formats dates, times, and reminder notification texts exclusively via `strings.xml`.
 * Uses `java.time` only at the Android epoch/ZoneId boundary per Decision 5c.
 */
object ReminderDateFormatter {
    fun todayLocalDate(): LocalDate {
        val now = java.time.LocalDate.now()
        return LocalDate(now.year, now.monthValue, now.dayOfMonth)
    }

    fun nowLocalDateTime(): LocalDateTime {
        val now = java.time.LocalDateTime.now()
        return LocalDateTime(now.year, now.monthValue, now.dayOfMonth, now.hour, now.minute, now.second)
    }

    fun toEpochMillis(dateTime: LocalDateTime): Long {
        val javaDt = java.time.LocalDateTime.of(
            dateTime.year,
            dateTime.month.number,
            dateTime.day,
            dateTime.hour,
            dateTime.minute,
            dateTime.second,
        )
        return javaDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun fromEpochMillis(epochMillis: Long): LocalDateTime {
        val javaDt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
        return LocalDateTime(
            javaDt.year,
            javaDt.monthValue,
            javaDt.dayOfMonth,
            javaDt.hour,
            javaDt.minute,
            javaDt.second,
        )
    }

    fun localDateFromUtcPickerMillis(utcMillis: Long): LocalDate {
        val javaDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneId.of("UTC")).toLocalDate()
        return LocalDate(javaDate.year, javaDate.monthValue, javaDate.dayOfMonth)
    }

    fun formatShortDate(date: LocalDate, strings: StringLookup): String =
        strings.getString(R.string.date_short_format, date.day, monthName(date.month.number, strings))

    fun formatDateWithWeekday(date: LocalDate, strings: StringLookup): String =
        strings.getString(
            R.string.date_full_with_weekday_format,
            date.day,
            monthName(date.month.number, strings),
            weekdayName(date.dayOfWeek, strings),
        )

    fun formatReminderDateTime(dateTime: LocalDateTime, strings: StringLookup): String =
        strings.getString(
            R.string.datetime_reminder_format,
            dateTime.day,
            monthName(dateTime.month.number, strings),
            weekdayName(dateTime.dayOfWeek, strings),
            dateTime.hour,
            dateTime.minute,
        )

    fun formatNotificationBody(
        documentType: DocumentType,
        deadlineKind: DeadlineKind,
        effectiveDueDate: LocalDate,
        strings: StringLookup,
    ): String {
        val shortDate = formatShortDate(effectiveDueDate, strings)
        if (documentType == DocumentType.TRAFIK_CEZASI) {
            return when (deadlineKind) {
                DeadlineKind.OBJECTION ->
                    strings.getString(R.string.notification_body_traffic_objection, shortDate)
                DeadlineKind.DISCOUNTED_PAYMENT ->
                    strings.getString(R.string.notification_body_traffic_discount, shortDate)
                else ->
                    strings.getString(
                        R.string.notification_body_format,
                        strings.getString(spokenDocumentTypeRes(documentType)),
                        shortDate,
                    )
            }
        }
        return strings.getString(
            R.string.notification_body_format,
            strings.getString(spokenDocumentTypeRes(documentType)),
            shortDate,
        )
    }

    fun documentTypeLabel(documentType: DocumentType, strings: StringLookup): String =
        strings.getString(spokenDocumentTypeRes(documentType))

    @StringRes
    private fun spokenDocumentTypeRes(type: DocumentType): Int = when (type) {
        DocumentType.ICRA_ODEME_EMRI -> R.string.doc_type_spoken_icra
        DocumentType.KAMBIYO_ODEME_EMRI -> R.string.doc_type_spoken_kambiyo
        DocumentType.AMME_ODEME_EMRI -> R.string.doc_type_spoken_amme
        DocumentType.TRAFIK_CEZASI -> R.string.doc_type_spoken_trafik
        DocumentType.FATURA -> R.string.doc_type_spoken_fatura
        DocumentType.DAVA_DILEKCESI -> R.string.doc_type_spoken_dava
        DocumentType.MAHKEME_YAZISI_DIGER -> R.string.doc_type_spoken_mahkeme_diger
        DocumentType.ILAC_TALIMATI -> R.string.doc_type_spoken_ilac
        DocumentType.BILINMEYEN -> R.string.doc_type_spoken_bilinmeyen
    }

    private fun monthName(month: Int, strings: StringLookup): String {
        @StringRes val res = when (month) {
            1 -> R.string.month_1
            2 -> R.string.month_2
            3 -> R.string.month_3
            4 -> R.string.month_4
            5 -> R.string.month_5
            6 -> R.string.month_6
            7 -> R.string.month_7
            8 -> R.string.month_8
            9 -> R.string.month_9
            10 -> R.string.month_10
            11 -> R.string.month_11
            else -> R.string.month_12
        }
        return strings.getString(res)
    }

    private fun weekdayName(dayOfWeek: DayOfWeek, strings: StringLookup): String {
        @StringRes val res = when (dayOfWeek) {
            DayOfWeek.MONDAY -> R.string.weekday_1
            DayOfWeek.TUESDAY -> R.string.weekday_2
            DayOfWeek.WEDNESDAY -> R.string.weekday_3
            DayOfWeek.THURSDAY -> R.string.weekday_4
            DayOfWeek.FRIDAY -> R.string.weekday_5
            DayOfWeek.SATURDAY -> R.string.weekday_6
            DayOfWeek.SUNDAY -> R.string.weekday_7
        }
        return strings.getString(res)
    }
}
