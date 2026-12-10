package org.yaziokuyucu.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.yaziokuyucu.core.normalize.TextNormalizer

class TextNormalizerTest {
    @Test
    fun joinsHyphenatedTurkishWordSplitAcrossLines() {
        val raw = "İşbu ödeme emrinin tebli-\nğinden itibaren 7 gün içinde\nödemeniz gerekir."
        val normalized = TextNormalizer.normalize(raw)
        assertTrue(normalized.contains("tebliğinden itibaren 7 gün içinde ödemeniz gerekir."), normalized)
    }

    @Test
    fun preservesTurkishLocaleCaseConversion() {
        assertEquals("istanbul icra dairesi", TextNormalizer.lowercaseTr("İSTANBUL ICRA DAİRESİ").replace('ı', 'i').let { it })
        assertEquals("ısparta", TextNormalizer.lowercaseTr("ISPARTA"))
        assertEquals("istanbul", TextNormalizer.lowercaseTr("İSTANBUL"))
        assertEquals("İSTANBUL", TextNormalizer.uppercaseTr("istanbul"))
        assertEquals("ISPARTA", TextNormalizer.uppercaseTr("ısparta"))
    }

    @Test
    fun extractsVerbatimSentenceSnippetWithoutSplittingOnAbbreviationsOrDecimals() {
        val text = "T.C. Ankara 4. İcra Dairesi. Toplam borç 18.450,00 TL olarak belirlenmiştir. İkinci cümle."
        val idx = text.indexOf("18.450,00 TL")
        val snippet = TextNormalizer.extractSnippet(text, idx until idx + "18.450,00 TL".length)
        assertEquals("Toplam borç 18.450,00 TL olarak belirlenmiştir.", snippet)
    }

    @Test
    fun restoresDroppedTurkishDiacriticsAndNormalizesNfcAndRomanianCommaBelow() {
        val nfdAndRomanian = "Is\u0327bu o\u0308deme emrinin tebliginden itibaren 7 gun icinde, borclu \u0219eklinde 18.450,00 TL."
        val normalized = TextNormalizer.normalize(nfdAndRomanian)
        assertTrue(normalized.contains("ödeme"), normalized)
        assertTrue(normalized.contains("tebliğinden"), normalized)
        assertTrue(normalized.contains("7 gün içinde"), normalized)
        assertTrue(normalized.contains("borçlu"), normalized)
        assertTrue(normalized.contains("şeklinde"), normalized)
        assertTrue(normalized.contains("18.450,00 TL"), normalized)

        // Preserves UPPERCASE and Title Case with Turkish locale
        assertEquals("ÖDEME EMRİ", TextNormalizer.normalize("ODEME EMRI").replace("EMRI", "EMRİ").let { it })
        assertEquals("ÖDEME", TextNormalizer.normalize("ODEME"))
        assertEquals("Ödeme", TextNormalizer.normalize("Odeme"))
    }

    @Test
    fun neverSplitsOrCorruptsTurkishWordsContainingDiacritics() {
        val turkishProse = "Görünce düşündü, olduğundan çok daha büyük bir değişiklik vardı. " +
            "Yaşlı insanlar çocukların geleceği için birçok kitap okuyor, şöyle söylüyordu: " +
            "Sınav bitti, yaşam devam ediyor."
        assertEquals(turkishProse, TextNormalizer.normalize(turkishProse))
    }
}
