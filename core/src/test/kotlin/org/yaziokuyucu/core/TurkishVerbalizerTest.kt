package org.yaziokuyucu.core

import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.yaziokuyucu.core.extract.MoneyAmount
import org.yaziokuyucu.core.speech.TurkishVerbalizer

class TurkishVerbalizerTest {
    private val verbalizer = TurkishVerbalizer()

    @Test
    fun convertsNumbersToTurkishWordsWithGrammarRules() {
        assertEquals("sıfır", verbalizer.numberToWords(0))
        assertEquals("bir", verbalizer.numberToWords(1))
        assertEquals("yüz", verbalizer.numberToWords(100))
        assertEquals("bin", verbalizer.numberToWords(1_000))
        assertEquals("bin iki yüz seksen dört", verbalizer.numberToWords(1_284))
        assertEquals("on sekiz bin dört yüz elli", verbalizer.numberToWords(18_450))
        assertEquals("bir milyon", verbalizer.numberToWords(1_000_000))
        assertEquals("iki bin yirmi altı", verbalizer.numberToWords(2026))
    }

    @Test
    fun verbalizesMoneyAmounts() {
        assertEquals("on sekiz bin dört yüz elli lira", verbalizer.verbalizeMoney(MoneyAmount(1_845_000L)))
        assertEquals(
            "bin iki yüz seksen dört lira altmış kuruş",
            verbalizer.verbalizeMoney(MoneyAmount(128_460L)),
        )
        assertEquals("elli kuruş", verbalizer.verbalizeMoney(MoneyAmount(50L)))
    }

    @Test
    fun verbalizesDates() {
        assertEquals("yirmi iki Aralık iki bin yirmi altı", verbalizer.verbalizeDate(LocalDate(2026, 12, 22)))
        assertEquals("bir Şubat iki bin yirmi yedi", verbalizer.verbalizeDate(LocalDate(2027, 2, 1)))
    }

    @Test
    fun readsCaseNumbersDigitByDigit() {
        assertEquals(
            "iki sıfır iki altı bölü bir sekiz üç dört iki Esas",
            verbalizer.verbalizeCaseNumber("2026/18342 Esas"),
        )
        assertEquals(
            "iki sıfır iki altı bölü dokuz dört iki bir Esas",
            verbalizer.verbalizeCaseNumber("2026/9421 E."),
        )
    }

    @Test
    fun expandsOfficialAbbreviationsAndPreparesFullSpeech() {
        assertEquals(
            "Türkiye Cumhuriyeti İcra ve İflas Kanunu madde 60 numara 7",
            verbalizer.expandAbbreviations("T.C. İİK Md. 60 No. 7"),
        )
        val spoken = verbalizer.prepareForSpeech(
            "T.C. Dosya No. 2026/18342 Esas, tutar 18.450,00 TL, tarih 22.12.2026.",
        )
        assertEquals(
            "Türkiye Cumhuriyeti Dosya numara iki sıfır iki altı bölü bir sekiz üç dört iki Esas, tutar on sekiz bin dört yüz elli lira, tarih yirmi iki Aralık iki bin yirmi altı.",
            spoken,
        )

        // Ensure abbreviations never match inside Turkish words containing diacritics
        val prose = "Görünce düşündü. Sınav bitti, piyano çaldı, çalışım 2 saat sürdü."
        assertEquals(prose, verbalizer.prepareForSpeech(prose))
    }
}
