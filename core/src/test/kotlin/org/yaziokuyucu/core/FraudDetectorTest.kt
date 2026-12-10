package org.yaziokuyucu.core

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.yaziokuyucu.core.classify.DocumentClassifier
import org.yaziokuyucu.core.extract.FieldExtractor
import org.yaziokuyucu.core.fraud.FraudDetector
import org.yaziokuyucu.core.fraud.FraudReason

class FraudDetectorTest {
    private fun readFixture(name: String): String =
        requireNotNull(javaClass.getResourceAsStream("/fixtures/$name")) {
            "Missing fixture: $name"
        }.bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test
    fun flagsScamLetterWithPersonalIbanUrgencyAndPrisonThreat() {
        val text = readFixture("sahte_1.txt")
        val extracted = FieldExtractor.extract(text)
        val classification = DocumentClassifier.classify(extracted.normalizedText)
        val report = FraudDetector.evaluate(classification.type, extracted)

        assertTrue(report.isSuspicious, "Expected scam letter to exceed threshold, score=${report.score}")
        assertTrue(report.reasons.any { it is FraudReason.PersonalIbanOrRecipient })
        assertTrue(report.reasons.any { it is FraudReason.UrgencyPressure })
        assertTrue(report.reasons.any { it is FraudReason.MissingEnforcementOfficeOrCaseNo })
        assertTrue(report.reasons.any { it is FraudReason.ThreatLanguage })
        assertTrue(report.reasons.any { it is FraudReason.NonGovOrShortUrl })
        assertTrue(report.reasons.any { it is FraudReason.MobilePhoneCallToAction })
    }

    @Test
    fun flagsScamLetterWithNonGovUrlAndMobileCallToAction() {
        val text = readFixture("sahte_2.txt")
        val extracted = FieldExtractor.extract(text)
        val classification = DocumentClassifier.classify(extracted.normalizedText)
        val report = FraudDetector.evaluate(classification.type, extracted)

        assertTrue(report.isSuspicious, "Expected scam letter 2 to exceed threshold, score=${report.score}")
        assertTrue(report.reasons.any { it is FraudReason.UrgencyPressure })
        assertTrue(report.reasons.any { it is FraudReason.NonGovOrShortUrl })
        assertTrue(report.reasons.any { it is FraudReason.MobilePhoneCallToAction })
    }

    @Test
    fun doesNotFlagLegitimateOfficialLettersOrInvoices() {
        val legitimateFixtures = listOf(
            "icra_1.txt",
            "icra_2.txt",
            "kambiyo_1.txt",
            "amme_vergi_1.txt",
            "amme_sgk_2.txt",
            "amme_belediye_3.txt",
            "trafik_1.txt",
            "dava_1.txt",
            "fatura_1.txt",
            "ilac_1.txt",
        )
        for (fixture in legitimateFixtures) {
            val text = readFixture(fixture)
            val extracted = FieldExtractor.extract(text)
            val classification = DocumentClassifier.classify(extracted.normalizedText)
            val report = FraudDetector.evaluate(classification.type, extracted)
            assertFalse(
                report.isSuspicious,
                "Legitimate fixture $fixture falsely flagged with score=${report.score}, reasons=${report.reasons}",
            )
        }
    }
}
