package org.yaziokuyucu.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CoreSanityTest {
    @Test
    fun kotlinxDatetimeWorksInPureKotlinCore() {
        val date = LocalDate(year = 2026, month = 12, day = 10)
        assertEquals(2026, date.year)
        assertEquals(12, date.month.number)
        assertEquals(10, date.day)
    }
}
