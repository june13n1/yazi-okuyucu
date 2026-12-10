package org.yaziokuyucu.core.rules

import org.yaziokuyucu.core.classify.AmmeSubType
import org.yaziokuyucu.core.classify.DocumentType

enum class DeadlineUnit {
    DAYS,
    WEEKS,
    MONTHS,
}

enum class DeadlineKind {
    PAYMENT_OR_OBJECTION,
    SIGNATURE_OR_BILL_OBJECTION,
    PAYMENT_OR_ASSET_DECLARATION,
    OBJECTION,
    DISCOUNTED_PAYMENT,
    ANSWER_PETITION,
    INVOICE_DUE_DATE,
}

enum class ApplicationAuthority {
    ICRA_DAIRESI,
    ICRA_MAHKEMESI,
    DOCUMENT_AUTHORITY,
    SULH_CEZA_HAKIMLIGI,
    COURT,
    NONE,
}

enum class HelpContact {
    LEGAL_AID_AND_EDEVLET,
    TRAFFIC_EDEVLET_AND_LEGAL_AID,
    TAX_189,
    SGK_170,
    MUNICIPALITY_OFFICIAL_SITE,
    INVOICE_AND_ELECTRICITY_186,
    DOCTOR_OR_PHARMACIST,
    UNKNOWN_OFFICIAL_SITE_160,
    SUSPECTED_FRAUD_160_AND_155,
}

data class DeadlineRule(
    val kind: DeadlineKind,
    val amount: Int,
    val unit: DeadlineUnit,
    val authority: ApplicationAuthority,
    val legalRef: String,
    val discountPercent: Int? = null,
    val paymentDoesNotWaiveObjection: Boolean = false,
)

/**
 * Statutory deadline rules verified against Turkish law texts.
 * Do not modify without re-verifying the underlying statutes.
 */
object DeadlineRuleTable {
    const val NOTIFICATION_LAW_REF = "Tebligat K. m.21"

    fun rulesFor(type: DocumentType): List<DeadlineRule> = when (type) {
        DocumentType.ICRA_ODEME_EMRI -> listOf(
            DeadlineRule(
                kind = DeadlineKind.PAYMENT_OR_OBJECTION,
                amount = 7,
                unit = DeadlineUnit.DAYS,
                authority = ApplicationAuthority.ICRA_DAIRESI,
                legalRef = "İİK m.60, m.62",
            ),
        )

        DocumentType.KAMBIYO_ODEME_EMRI -> listOf(
            DeadlineRule(
                kind = DeadlineKind.SIGNATURE_OR_BILL_OBJECTION,
                amount = 5,
                unit = DeadlineUnit.DAYS,
                authority = ApplicationAuthority.ICRA_MAHKEMESI,
                legalRef = "İİK m.168",
            ),
        )

        DocumentType.AMME_ODEME_EMRI -> listOf(
            DeadlineRule(
                kind = DeadlineKind.PAYMENT_OR_ASSET_DECLARATION,
                amount = 15,
                unit = DeadlineUnit.DAYS,
                authority = ApplicationAuthority.DOCUMENT_AUTHORITY,
                legalRef = "6183 s.K. m.55, m.58",
            ),
        )

        DocumentType.TRAFIK_CEZASI -> listOf(
            DeadlineRule(
                kind = DeadlineKind.OBJECTION,
                amount = 15,
                unit = DeadlineUnit.DAYS,
                authority = ApplicationAuthority.SULH_CEZA_HAKIMLIGI,
                legalRef = "Kabahatler K. m.27",
                paymentDoesNotWaiveObjection = true,
            ),
            DeadlineRule(
                kind = DeadlineKind.DISCOUNTED_PAYMENT,
                amount = 1,
                unit = DeadlineUnit.MONTHS,
                authority = ApplicationAuthority.DOCUMENT_AUTHORITY,
                legalRef = "KTK m.115; Kabahatler K. m.17",
                discountPercent = 25,
                paymentDoesNotWaiveObjection = true,
            ),
        )

        DocumentType.DAVA_DILEKCESI -> listOf(
            DeadlineRule(
                kind = DeadlineKind.ANSWER_PETITION,
                amount = 2,
                unit = DeadlineUnit.WEEKS,
                authority = ApplicationAuthority.COURT,
                legalRef = "HMK m.127",
            ),
        )

        DocumentType.MAHKEME_YAZISI_DIGER,
        DocumentType.FATURA,
        DocumentType.ILAC_TALIMATI,
        DocumentType.BILINMEYEN,
        -> emptyList()
    }

    fun helpContactFor(
        type: DocumentType,
        ammeSubType: AmmeSubType?,
        isSuspicious: Boolean,
    ): HelpContact {
        if (isSuspicious) return HelpContact.SUSPECTED_FRAUD_160_AND_155

        return when (type) {
            DocumentType.ICRA_ODEME_EMRI,
            DocumentType.KAMBIYO_ODEME_EMRI,
            DocumentType.DAVA_DILEKCESI,
            DocumentType.MAHKEME_YAZISI_DIGER,
            -> HelpContact.LEGAL_AID_AND_EDEVLET

            DocumentType.TRAFIK_CEZASI -> HelpContact.TRAFFIC_EDEVLET_AND_LEGAL_AID

            DocumentType.AMME_ODEME_EMRI -> when (ammeSubType) {
                AmmeSubType.VERGI_DAIRESI -> HelpContact.TAX_189
                AmmeSubType.SGK -> HelpContact.SGK_170
                AmmeSubType.BELEDIYE -> HelpContact.MUNICIPALITY_OFFICIAL_SITE
                AmmeSubType.BILINMEYEN, null -> HelpContact.UNKNOWN_OFFICIAL_SITE_160
            }

            DocumentType.FATURA -> HelpContact.INVOICE_AND_ELECTRICITY_186
            DocumentType.ILAC_TALIMATI -> HelpContact.DOCTOR_OR_PHARMACIST
            DocumentType.BILINMEYEN -> HelpContact.UNKNOWN_OFFICIAL_SITE_160
        }
    }
}
