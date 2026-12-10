package org.yaziokuyucu.core.deadline

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.yaziokuyucu.core.rules.DeadlineRule
import org.yaziokuyucu.core.rules.DeadlineUnit
import kotlin.time.Duration.Companion.hours

data class DeadlineCalculation(
    val serviceDate: LocalDate,
    val rule: DeadlineRule,
    val rawDueDate: LocalDate,
    val effectiveDueDate: LocalDate,
    val rolledOver: Boolean,
)

sealed interface ReminderSchedule {
    val effectiveDueDate: LocalDate

    /**
     * An alarm can be scheduled at [triggerAt].
     * When [isUrgent] is true, the standard (dueDate - 2 days, 10:00) slot was already in the past,
     * so the UI must display the urgent warning message.
     */
    data class Scheduled(
        val triggerAt: LocalDateTime,
        override val effectiveDueDate: LocalDate,
        val isUrgent: Boolean,
    ) : ReminderSchedule

    /**
     * Today is the final day and 10:00 has already passed; per Decision 4b, no alarm is scheduled
     * past 10:00 on the due date, while the urgent "deadline is very close" warning is shown.
     */
    data class DueTodayPastCutoff(
        override val effectiveDueDate: LocalDate,
    ) : ReminderSchedule

    /**
     * The effective due date has already passed; no alarm is scheduled.
     */
    data class Expired(
        override val effectiveDueDate: LocalDate,
    ) : ReminderSchedule
}

object DeadlineCalculator {
    private val REMINDER_HOUR = LocalTime(hour = 10, minute = 0)
    private const val REMINDER_DAYS_BEFORE = 2

    /**
     * Calculates the probable statutory deadline date from [serviceDate] (tebliğ tarihi).
     *
     * Rules:
     * - The service day itself is not counted.
     * - Months: same day of the next month; if that month has fewer days, its last day is used.
     * - If the resulting day falls on a weekend or Turkish public holiday, it rolls forward to
     *   the next business day.
     */
    fun calculateDeadline(
        serviceDate: LocalDate,
        rule: DeadlineRule,
        holidays: Set<LocalDate> = TurkishPublicHolidays.ALL,
    ): DeadlineCalculation {
        val rawDueDate = when (rule.unit) {
            DeadlineUnit.DAYS -> serviceDate.plus(DatePeriod(days = rule.amount))
            DeadlineUnit.WEEKS -> serviceDate.plus(DatePeriod(days = rule.amount * 7))
            DeadlineUnit.MONTHS -> serviceDate.plus(DatePeriod(months = rule.amount))
        }

        val effectiveDueDate = rollToNextBusinessDay(rawDueDate, holidays)
        return DeadlineCalculation(
            serviceDate = serviceDate,
            rule = rule,
            rawDueDate = rawDueDate,
            effectiveDueDate = effectiveDueDate,
            rolledOver = effectiveDueDate != rawDueDate,
        )
    }

    fun rollToNextBusinessDay(
        date: LocalDate,
        holidays: Set<LocalDate> = TurkishPublicHolidays.ALL,
    ): LocalDate {
        var current = date
        while (isNonBusinessDay(current, holidays)) {
            current = current.plus(DatePeriod(days = 1))
        }
        return current
    }

    fun isNonBusinessDay(
        date: LocalDate,
        holidays: Set<LocalDate> = TurkishPublicHolidays.ALL,
    ): Boolean = date.dayOfWeek == DayOfWeek.SATURDAY ||
        date.dayOfWeek == DayOfWeek.SUNDAY ||
        date in holidays

    /**
     * Computes when to schedule a reminder for [effectiveDueDate] relative to [now]
     * according to Decision 4b.
     */
    fun calculateReminderSchedule(
        effectiveDueDate: LocalDate,
        now: LocalDateTime,
    ): ReminderSchedule {
        if (now.date > effectiveDueDate) {
            return ReminderSchedule.Expired(effectiveDueDate)
        }

        val standardDate = effectiveDueDate.minus(DatePeriod(days = REMINDER_DAYS_BEFORE))
        val standardTrigger = LocalDateTime(standardDate, REMINDER_HOUR)

        if (standardTrigger > now) {
            return ReminderSchedule.Scheduled(
                triggerAt = standardTrigger,
                effectiveDueDate = effectiveDueDate,
                isUrgent = false,
            )
        }

        val dueDateCutoff = LocalDateTime(effectiveDueDate, REMINDER_HOUR)
        if (now >= dueDateCutoff) {
            return ReminderSchedule.DueTodayPastCutoff(effectiveDueDate)
        }

        val todayTen = LocalDateTime(now.date, REMINDER_HOUR)
        val candidate = if (now < todayTen) {
            todayTen
        } else {
            addOneHour(now)
        }

        val cappedTrigger = if (candidate > dueDateCutoff) dueDateCutoff else candidate
        return ReminderSchedule.Scheduled(
            triggerAt = cappedTrigger,
            effectiveDueDate = effectiveDueDate,
            isUrgent = true,
        )
    }

    private fun addOneHour(dateTime: LocalDateTime): LocalDateTime {
        // Pure arithmetic via UTC timezone avoids DST ambiguity for simple +1h local offset.
        val instant = dateTime.toInstant(TimeZone.UTC)
        return (instant + 1.hours).toLocalDateTime(TimeZone.UTC)
    }
}
