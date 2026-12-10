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
}
