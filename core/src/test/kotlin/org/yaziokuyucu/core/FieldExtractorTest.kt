package org.yaziokuyucu.core

import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.yaziokuyucu.core.extract.ExtractedDurationUnit
import org.yaziokuyucu.core.extract.FieldExtractor
import org.yaziokuyucu.core.extract.TurkishValidators

class FieldExtractorTest {

    // Algorithmic synthetic generators (no real personal IDs or accounts)
    private fun generateSyntheticTrIban(bban22: String): String {
        require(bban22.length == 22 && bban22.all { it.isDigit() })
        val rearranged = bban22 + "292700" // T=29, R=27, check=00
        var rem = 0
        for (ch in rearranged) {
            rem = (rem * 10 + (ch - '0')) % 97
        }
        val check = 98 - rem
        return "TR${check.toString().padStart(2, '0')}$bban22"
    }

    private fun generateSyntheticTckn(firstNine: String): String {
        require(firstNine.length == 9 && firstNine[0] != '0' && firstNine.all { it.isDigit() })
        val d = IntArray(9) { firstNine[it] - '0' }
        val odd = d[0] + d[2] + d[4] + d[6] + d[8]
        val even = d[1] + d[3] + d[5] + d[7]
        val d10 = (((odd * 7) - even) % 10 + 10) % 10
        val d11 = (d.sum() + d10) % 10
        return "$firstNine$d10$d11"
    }

    private fun generateSyntheticVkn(firstNine: String): String {
        require(firstNine.length == 9 && firstNine.all { it.isDigit() })
        val d = IntArray(9) { firstNine[it] - '0' }
        var sum = 0
        for (i in 0 until 9) {
            val weightPos = 9 - i
            val tmp = (d[i] + weightPos) % 10
            val term = if (tmp == 9) 9 else (tmp * (1 shl weightPos)) % 9
            sum += term
        }
        val d10 = (10 - (sum % 10)) % 10
        return "$firstNine$d10"
    }

    private fun mutateDigit(value: String, index: Int): String {
        val original = value[index]
        val replacement = if (original == '9') '0' else (original + 1)
        return value.substring(0, index) + replacement + value.substring(index + 1)
    }

    @Test
    fun parsesStandardAndOcrErrorTurkishAmountsInKurus() {
        assertEquals(1_845_000L, FieldExtractor.parseTurkishAmountToKurus("18.450,00"))
        assertEquals(128_460L, FieldExtractor.parseTurkishAmountToKurus("1.284,60"))
        assertEquals(990_000L, FieldExtractor.parseTurkishAmountToKurus("9.900"))
        assertEquals(1_845_000L, FieldExtractor.parseTurkishAmountToKurus("18.450.00"))
        assertEquals(45_050L, FieldExtractor.parseTurkishAmountToKurus("450,5"))
    }

    @Test
    fun extractsAmountsWithVerbatimTextAndSnippets() {
        val text = "Ana borç 9.900 TL, fatura 1.284,60 ₺, OCR hatalı 18.450.00 TL, toplam ödenecek 18.450,00 TL."
        val extracted = FieldExtractor.extract(text)
        assertEquals(listOf(990_000L, 128_460L, 1_845_000L, 1_845_000L), extracted.amounts.map { it.value.kurus })
        assertEquals(1_845_000L, extracted.primaryAmount?.value?.kurus)
        for (amount in extracted.amounts) {
            assertTrue(extracted.normalizedText.contains(amount.rawText))
            assertTrue(amount.snippet.contains(amount.rawText))
        }
    }

    @Test
    fun extractsNumericAndTurkishNamedDates() {
        val text = "Tarihler: 22.12.2026, 22/12/2026, 15 Ocak 2027 ve 1 Şubat 2027. Geçersiz: 31.02.2026."
        val dates = FieldExtractor.extract(text).dates
        assertEquals(
            listOf(
                LocalDate(2026, 12, 22),
                LocalDate(2026, 12, 22),
                LocalDate(2027, 1, 15),
                LocalDate(2027, 2, 1),
            ),
            dates.map { it.value },
        )
    }

    @Test
    fun validatesSyntheticTrIbansAndRejectsMutatedOnes() {
        val iban1 = generateSyntheticTrIban("0000100000000000000000")
        val iban2 = generateSyntheticTrIban("0006200012300004567890")
        val iban3 = generateSyntheticTrIban("0001500158007299999999")

        assertTrue(TurkishValidators.isValidTurkishIban(iban1))
        assertTrue(TurkishValidators.isValidTurkishIban(iban2))
        assertTrue(TurkishValidators.isValidTurkishIban(iban3))
        // Spaced formatting accepted
        assertTrue(TurkishValidators.isValidTurkishIban(iban2.chunked(4).joinToString(" ")))

        // Single-digit mutation fails mod-97
        assertFalse(TurkishValidators.isValidTurkishIban(mutateDigit(iban1, 10)))
        assertFalse(TurkishValidators.isValidTurkishIban(mutateDigit(iban2, 2)))
        assertFalse(TurkishValidators.isValidTurkishIban(mutateDigit(iban3, 25)))
        assertFalse(TurkishValidators.isValidTurkishIban("DE89370400440532013000"))

        val text = "Geçerli IBAN: ${iban2.chunked(4).joinToString(" ")} | Hatalı: ${mutateDigit(iban2, 12)}"
        val extractedIbans = FieldExtractor.extract(text).ibans
        assertEquals(1, extractedIbans.size)
        assertEquals(iban2, extractedIbans.first().value)
    }

    @Test
    fun validatesSyntheticTcknAndVknAndRejectsInvalidOnes() {
        val validTckn1 = generateSyntheticTckn("100000001")
        val validTckn2 = generateSyntheticTckn("246813579")
        assertTrue(TurkishValidators.isValidTckn(validTckn1))
        assertTrue(TurkishValidators.isValidTckn(validTckn2))
        assertFalse(TurkishValidators.isValidTckn(mutateDigit(validTckn1, 10)))
        assertFalse(TurkishValidators.isValidTckn(mutateDigit(validTckn2, 9)))
        assertFalse(TurkishValidators.isValidTckn("0" + validTckn1.drop(1)))
        assertFalse(TurkishValidators.isValidTckn("1234567890"))

        val validVkn1 = generateSyntheticVkn("100000001")
        val validVkn2 = generateSyntheticVkn("384920175")
        assertTrue(TurkishValidators.isValidVkn(validVkn1))
        assertTrue(TurkishValidators.isValidVkn(validVkn2))
        assertFalse(TurkishValidators.isValidVkn(mutateDigit(validVkn1, 9)))
        assertFalse(TurkishValidators.isValidVkn(mutateDigit(validVkn2, 4)))
        assertFalse(TurkishValidators.isValidVkn("123456789"))

        val text = "T.C. Kimlik No: $validTckn1 | Vergi No: $validVkn2"
        val extracted = FieldExtractor.extract(text)
        assertEquals(listOf(validTckn1), extracted.tckns.map { it.value })
        assertEquals(listOf(validVkn2), extracted.vkns.map { it.value })
    }

    @Test
    fun extractsCaseNumberInstitutionAndDuration() {
        val text = """
            T.C. ANKARA 4. İCRA DAİRESİ
            Dosya No: 2026/18342 Esas
            Tebliğden itibaren 7 (yedi) gün içinde ödemeniz gerekir.
        """.trimIndent()
        val extracted = FieldExtractor.extract(text)
        assertNotNull(extracted.institution)
        assertTrue(extracted.institution!!.value.contains("ANKARA 4. İCRA DAİRESİ", ignoreCase = true))
        assertEquals("2026/18342 Esas", extracted.caseNumbers.firstOrNull()?.value)
        assertEquals(7, extracted.durations.firstOrNull()?.value?.amount)
        assertEquals(ExtractedDurationUnit.DAYS, extracted.durations.firstOrNull()?.value?.unit)
    }
}
