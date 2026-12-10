package org.yaziokuyucu.core

import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.rules.HelpContact
import org.yaziokuyucu.core.summary.TemplateSimplifier

class TemplateSimplifierTest {
    private val simplifier = TemplateSimplifier()

    private fun readFixture(name: String): String =
        requireNotNull(javaClass.getResourceAsStream("/fixtures/$name")) {
            "Missing fixture: $name"
        }.bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test
    fun producesGroundedSummaryForLegitimateIcraPaymentOrder() {
        val summary = simplifier.simplify(readFixture("icra_1.txt"))

        assertEquals(DocumentType.ICRA_ODEME_EMRI, summary.documentType)
        assertFalse(summary.fraudReport.isSuspicious)
        assertTrue(summary.canScheduleReminder)
        assertEquals(HelpContact.LEGAL_AID_AND_EDEVLET, summary.helpContact)
        assertEquals(1_845_000L, summary.primaryAmount?.value?.kurus)
        assertEquals("2026/18342 Esas", summary.caseNumber?.value)
        assertEquals(1, summary.deadlineRules.size)
        assertEquals(7, summary.deadlineRules.single().amount)

        // Grounding invariant: every highlight span must lie cleanly inside normalizedText
        assertTrue(summary.highlightedSpans.isNotEmpty())
        for (span in summary.highlightedSpans) {
            assertTrue(span.first >= 0 && span.last < summary.normalizedText.length)
        }
    }

    @Test
    fun disablesRemindersAndOverridesHelpContactForSuspectedFraud() {
        val summary = simplifier.simplify(readFixture("sahte_1.txt"))

        assertTrue(summary.fraudReport.isSuspicious)
        assertFalse(summary.canScheduleReminder)
        assertTrue(summary.deadlineRules.isEmpty())
        assertEquals(HelpContact.SUSPECTED_FRAUD_160_AND_155, summary.helpContact)
    }

    @Test
    fun mapsAmmeHelpContactsPerDecision3b() {
        assertEquals(HelpContact.TAX_189, simplifier.simplify(readFixture("amme_vergi_1.txt")).helpContact)
        assertEquals(HelpContact.SGK_170, simplifier.simplify(readFixture("amme_sgk_2.txt")).helpContact)
        assertEquals(HelpContact.MUNICIPALITY_OFFICIAL_SITE, simplifier.simplify(readFixture("amme_belediye_3.txt")).helpContact)
    }

    @Test
    fun distinguishesDavaDilekcesiFromOtherCourtLettersPerDecision3a() {
        val petition = simplifier.simplify(readFixture("dava_1.txt"))
        assertEquals(DocumentType.DAVA_DILEKCESI, petition.documentType)
        assertEquals(1, petition.deadlineRules.size)
        assertTrue(petition.canScheduleReminder)

        val hearing = simplifier.simplify(readFixture("mahkeme_diger_1.txt"))
        assertEquals(DocumentType.MAHKEME_YAZISI_DIGER, hearing.documentType)
        assertTrue(hearing.deadlineRules.isEmpty())
        assertFalse(hearing.canScheduleReminder)
        assertEquals(LocalDate(2027, 1, 18), hearing.dates.firstOrNull()?.value)
    }

    @Test
    fun usesInvoiceDueDateWithoutStatutoryDeadline() {
        val invoice = simplifier.simplify(readFixture("fatura_1.txt"))
        assertEquals(DocumentType.FATURA, invoice.documentType)
        assertTrue(invoice.deadlineRules.isEmpty())
        assertEquals(LocalDate(2026, 12, 22), invoice.invoiceDueDate?.value)
        assertTrue(invoice.canScheduleReminder)
        assertEquals(HelpContact.INVOICE_AND_ELECTRICITY_186, invoice.helpContact)
        assertNotNull(invoice.primaryAmount)
        assertEquals(128_460L, invoice.primaryAmount?.value?.kurus)
    }

    @Test
    fun handlesMedicineLeafletAndUnknownDocuments() {
        val medicine = simplifier.simplify(readFixture("ilac_1.txt"))
        assertEquals(DocumentType.ILAC_TALIMATI, medicine.documentType)
        assertFalse(medicine.canScheduleReminder)
        assertEquals(HelpContact.DOCTOR_OR_PHARMACIST, medicine.helpContact)
        assertNull(medicine.invoiceDueDate)

        val unknown = simplifier.simplify(readFixture("bilinmeyen_1.txt"))
        assertEquals(DocumentType.BILINMEYEN, unknown.documentType)
        assertFalse(unknown.canScheduleReminder)
        assertEquals(HelpContact.UNKNOWN_OFFICIAL_SITE_160, unknown.helpContact)
    }
}
