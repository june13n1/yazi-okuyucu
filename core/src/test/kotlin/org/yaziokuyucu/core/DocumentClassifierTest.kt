package org.yaziokuyucu.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.yaziokuyucu.core.classify.AmmeSubType
import org.yaziokuyucu.core.classify.DocumentClassifier
import org.yaziokuyucu.core.classify.DocumentType

class DocumentClassifierTest {
    private fun readFixture(name: String): String =
        requireNotNull(javaClass.getResourceAsStream("/fixtures/$name")) {
            "Missing fixture: $name"
        }.bufferedReader(Charsets.UTF_8).use { it.readText() }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "icra_1.txt, ICRA_ODEME_EMRI",
        "icra_2.txt, ICRA_ODEME_EMRI",
        "icra_3.txt, ICRA_ODEME_EMRI",
        "kambiyo_1.txt, KAMBIYO_ODEME_EMRI",
        "kambiyo_2.txt, KAMBIYO_ODEME_EMRI",
        "kambiyo_3.txt, KAMBIYO_ODEME_EMRI",
        "amme_vergi_1.txt, AMME_ODEME_EMRI",
        "amme_sgk_2.txt, AMME_ODEME_EMRI",
        "amme_belediye_3.txt, AMME_ODEME_EMRI",
        "trafik_1.txt, TRAFIK_CEZASI",
        "trafik_2.txt, TRAFIK_CEZASI",
        "trafik_3.txt, TRAFIK_CEZASI",
        "fatura_1.txt, FATURA",
        "fatura_2.txt, FATURA",
        "fatura_3.txt, FATURA",
        "dava_1.txt, DAVA_DILEKCESI",
        "dava_2.txt, DAVA_DILEKCESI",
        "dava_3.txt, DAVA_DILEKCESI",
        "mahkeme_diger_1.txt, MAHKEME_YAZISI_DIGER",
        "mahkeme_diger_2.txt, MAHKEME_YAZISI_DIGER",
        "mahkeme_diger_3.txt, MAHKEME_YAZISI_DIGER",
        "ilac_1.txt, ILAC_TALIMATI",
        "ilac_2.txt, ILAC_TALIMATI",
        "ilac_3.txt, ILAC_TALIMATI",
        "bilinmeyen_1.txt, BILINMEYEN",
        "bilinmeyen_2.txt, BILINMEYEN",
        "bilinmeyen_3.txt, BILINMEYEN",
    )
    fun classifiesAllSyntheticFixturesAccurately(fixtureName: String, expectedType: DocumentType) {
        val text = readFixture(fixtureName)
        val result = DocumentClassifier.classify(text)
        assertEquals(expectedType, result.type, "Fixture $fixtureName signals=${result.matchedSignals}")
    }

    @Test
    fun detectsAmmeSubAuthorities() {
        assertEquals(AmmeSubType.VERGI_DAIRESI, DocumentClassifier.classify(readFixture("amme_vergi_1.txt")).ammeSubType)
        assertEquals(AmmeSubType.SGK, DocumentClassifier.classify(readFixture("amme_sgk_2.txt")).ammeSubType)
        assertEquals(AmmeSubType.BELEDIYE, DocumentClassifier.classify(readFixture("amme_belediye_3.txt")).ammeSubType)
    }
}
