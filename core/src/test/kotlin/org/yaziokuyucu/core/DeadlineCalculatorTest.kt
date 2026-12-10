package org.yaziokuyucu.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.deadline.DeadlineCalculator
import org.yaziokuyucu.core.deadline.ReminderSchedule
import org.yaziokuyucu.core.rules.DeadlineKind
import org.yaziokuyucu.core.rules.DeadlineRuleTable

class DeadlineCalculatorTest {

    @Test
    fun calculatesStandardSevenDayEnforcementDeadline() {
        val rule = DeadlineRuleTable.rulesFor(DocumentType.ICRA_ODEME_EMRI).single()
        // 10.12.2026 Thursday + 7 days = 17.12.2026 Thursday
        val calc = DeadlineCalculator.calculateDeadline(LocalDate(2026, 12, 10), rule)
        assertEquals(LocalDate(2026, 12, 17), calc.rawDueDate)
        assertEquals(LocalDate(2026, 12, 17), calc.effectiveDueDate)
        assertFalse(calc.rolledOver)
    }

    @Test
    fun rollsSaturdayDeadlineForwardToMonday() {
        val rule = DeadlineRuleTable.rulesFor(DocumentType.ICRA_ODEME_EMRI).single()
        // 05.12.2026 Saturday + 7 days = 12.12.2026 Saturday -> 14.12.2026 Monday
        val calc = DeadlineCalculator.calculateDeadline(LocalDate(2026, 12, 5), rule)
        assertEquals(LocalDate(2026, 12, 12), calc.rawDueDate)
        assertEquals(LocalDate(2026, 12, 14), calc.effectiveDueDate)
        assertTrue(calc.rolledOver)
    }

    @Test
    fun rollsPublicHolidayAndAdjacentWeekendForwardToNextBusinessDay() {
        val rule = DeadlineRuleTable.rulesFor(DocumentType.ICRA_ODEME_EMRI).single()

        // 22.10.2026 + 7 days = 29.10.2026 (Cumhuriyet Bayramı, Thursday) -> 30.10.2026 (Friday)
        val republicDayCalc = DeadlineCalculator.calculateDeadline(LocalDate(2026, 10, 22), rule)
        assertEquals(LocalDate(2026, 10, 29), republicDayCalc.rawDueDate)
        assertEquals(LocalDate(2026, 10, 30), republicDayCalc.effectiveDueDate)
        assertTrue(republicDayCalc.rolledOver)

        // 25.12.2026 + 7 days = 01.01.2027 (Yılbaşı, Friday) -> Sat/Sun -> 04.01.2027 (Monday)
        val newYearCalc = DeadlineCalculator.calculateDeadline(LocalDate(2026, 12, 25), rule)
        assertEquals(LocalDate(2027, 1, 1), newYearCalc.rawDueDate)
        assertEquals(LocalDate(2027, 1, 4), newYearCalc.effectiveDueDate)
        assertTrue(newYearCalc.rolledOver)
    }

    @Test
    fun calculatesTrafficOneMonthClampingAndTwoRules() {
        val rules = DeadlineRuleTable.rulesFor(DocumentType.TRAFIK_CEZASI)
        assertEquals(2, rules.size)
        val objectionRule = rules.first { it.kind == DeadlineKind.OBJECTION }
        val discountRule = rules.first { it.kind == DeadlineKind.DISCOUNTED_PAYMENT }

        assertEquals(15, objectionRule.amount)
        assertEquals(25, discountRule.discountPercent)

        // 31.01.2026 + 1 month -> 28.02.2026 (Saturday) -> 02.03.2026 (Monday)
        val clampedCalc = DeadlineCalculator.calculateDeadline(LocalDate(2026, 1, 31), discountRule)
        assertEquals(LocalDate(2026, 2, 28), clampedCalc.rawDueDate)
        assertEquals(LocalDate(2026, 3, 2), clampedCalc.effectiveDueDate)
        assertTrue(clampedCalc.rolledOver)
    }

    @Test
    fun schedulesStandardUrgentCutoffAndExpiredRemindersPerDecision4b() {
        val dueDate = LocalDate(2026, 12, 17)

        // Standard: 2 days before at 10:00
        val standard = DeadlineCalculator.calculateReminderSchedule(
            effectiveDueDate = dueDate,
            now = LocalDateTime(2026, 12, 10, 15, 0),
        )
        assertEquals(
            ReminderSchedule.Scheduled(
                triggerAt = LocalDateTime(2026, 12, 15, 10, 0),
                effectiveDueDate = dueDate,
                isUrgent = false,
            ),
            standard,
        )

        // Urgent before 10:00 today -> today 10:00
        val urgentMorning = DeadlineCalculator.calculateReminderSchedule(
            effectiveDueDate = dueDate,
            now = LocalDateTime(2026, 12, 16, 8, 30),
        )
        assertEquals(
            ReminderSchedule.Scheduled(
                triggerAt = LocalDateTime(2026, 12, 16, 10, 0),
                effectiveDueDate = dueDate,
                isUrgent = true,
            ),
            urgentMorning,
        )

        // Urgent after 10:00 today (day before due date) -> now + 1 hour
        val urgentAfternoon = DeadlineCalculator.calculateReminderSchedule(
            effectiveDueDate = dueDate,
            now = LocalDateTime(2026, 12, 16, 14, 15),
        )
        assertEquals(
            ReminderSchedule.Scheduled(
                triggerAt = LocalDateTime(2026, 12, 16, 15, 15),
                effectiveDueDate = dueDate,
                isUrgent = true,
            ),
            urgentAfternoon,
        )

        // Final day past 10:00 -> never scheduled after dueDate 10:00
        val pastCutoff = DeadlineCalculator.calculateReminderSchedule(
            effectiveDueDate = dueDate,
            now = LocalDateTime(2026, 12, 17, 11, 0),
        )
        assertEquals(ReminderSchedule.DueTodayPastCutoff(dueDate), pastCutoff)

        // Past due date -> expired, no alarm
        val expired = DeadlineCalculator.calculateReminderSchedule(
            effectiveDueDate = dueDate,
            now = LocalDateTime(2026, 12, 18, 9, 0),
        )
        assertEquals(ReminderSchedule.Expired(dueDate), expired)
    }

    @Test
    fun verifiesStatutoryRuleTableIntegrity() {
        assertEquals("İİK m.60, m.62", DeadlineRuleTable.rulesFor(DocumentType.ICRA_ODEME_EMRI).single().legalRef)
        assertEquals("İİK m.168", DeadlineRuleTable.rulesFor(DocumentType.KAMBIYO_ODEME_EMRI).single().legalRef)
        assertEquals("6183 s.K. m.55, m.58", DeadlineRuleTable.rulesFor(DocumentType.AMME_ODEME_EMRI).single().legalRef)
        assertEquals("HMK m.127", DeadlineRuleTable.rulesFor(DocumentType.DAVA_DILEKCESI).single().legalRef)
        assertTrue(DeadlineRuleTable.rulesFor(DocumentType.MAHKEME_YAZISI_DIGER).isEmpty())
        assertTrue(DeadlineRuleTable.rulesFor(DocumentType.FATURA).isEmpty())
        assertTrue(DeadlineRuleTable.rulesFor(DocumentType.ILAC_TALIMATI).isEmpty())
    }
}
