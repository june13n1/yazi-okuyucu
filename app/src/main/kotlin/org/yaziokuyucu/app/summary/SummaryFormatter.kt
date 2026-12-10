package org.yaziokuyucu.app.summary

import android.content.res.Resources
import androidx.annotation.StringRes
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.yaziokuyucu.app.R
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.extract.MoneyAmount
import org.yaziokuyucu.core.fraud.FraudReason
import org.yaziokuyucu.core.rules.DeadlineRule
import org.yaziokuyucu.core.rules.DeadlineUnit
import org.yaziokuyucu.core.rules.HelpContact
import org.yaziokuyucu.core.speech.TurkishVerbalizer
import org.yaziokuyucu.core.speech.Verbalizer
import org.yaziokuyucu.core.summary.DocumentSummary

interface StringLookup {
    fun getString(@StringRes resId: Int): String
    fun getString(@StringRes resId: Int, vararg formatArgs: Any): String
}

class AndroidStringLookup(private val resources: Resources) : StringLookup {
    override fun getString(@StringRes resId: Int): String = resources.getString(resId)
    override fun getString(@StringRes resId: Int, vararg formatArgs: Any): String =
        resources.getString(resId, *formatArgs)
}

data class FormattedSummary(
    val typeBadge: String,
    val senderLine: String,
    val isSuspicious: Boolean,
    val fraudAlertTitle: String?,
    val fraudReasons: List<String>,
    val fraudAlertFooter: String?,
    val whatIsThis: String,
    val whatIsRequested: String,
    val requestQuote: String?,
    val deadlineTitle: String,
    val deadlineValue: String?,
    val deadlineNote: String?,
    val deadlineLegalRef: String?,
    val canScheduleReminder: Boolean,
    val amountDisplay: String?,
    val amountQuote: String?,
    val whoToAsk: String,
    val disclaimer: String,
    val spokenScript: String,
)

/**
 * Converts `:core`'s structured [DocumentSummary] into localized Turkish UI strings (from
 * `strings.xml`) and an ordered Turkish TTS speech script.
 */
class SummaryFormatter(
    private val strings: StringLookup,
    private val verbalizer: Verbalizer = TurkishVerbalizer(),
) {
    fun format(summary: DocumentSummary): FormattedSummary {
        val isSuspicious = summary.fraudReport.isSuspicious

        val typeBadge = if (isSuspicious) {
            strings.getString(R.string.doc_type_suspicious_payment)
        } else {
            strings.getString(typeBadgeRes(summary.documentType))
        }

        val senderLine = buildSenderLine(summary, isSuspicious)
        val fraudReasons = if (isSuspicious) {
            summary.fraudReport.reasons.map(::formatFraudReason)
        } else {
            emptyList()
        }

        val whatIsThis = strings.getString(whatIsThisRes(summary.documentType))
        val whatIsRequested = strings.getString(whatIsRequestedRes(summary.documentType))

        val requestSnippet = summary.durationMention?.snippet
            ?: summary.sender?.snippet
        val requestQuote = requestSnippet?.takeIf { it.isNotBlank() }?.let {
            strings.getString(R.string.summary_quote_format, it)
        }

        val deadlineSection = formatDeadlineSection(summary, isSuspicious)

        val amountField = summary.primaryAmount
        val amountDisplay = amountField?.value?.let(::formatMoneyDisplay)
        val amountQuote = amountField?.snippet?.takeIf { it.isNotBlank() }?.let {
            strings.getString(R.string.summary_quote_format, it)
        }

        val whoToAsk = strings.getString(helpContactRes(summary.helpContact))
        val disclaimer = strings.getString(R.string.disclaimer_not_advice)

        val spokenScript = buildSpokenScript(
            summary = summary,
            isSuspicious = isSuspicious,
            fraudReasons = fraudReasons,
            whatIsRequested = whatIsRequested,
            deadlineValue = deadlineSection.value,
        )

        return FormattedSummary(
            typeBadge = typeBadge,
            senderLine = senderLine,
            isSuspicious = isSuspicious,
            fraudAlertTitle = if (isSuspicious) strings.getString(R.string.fraud_alert_title) else null,
            fraudReasons = fraudReasons,
            fraudAlertFooter = if (isSuspicious) strings.getString(R.string.fraud_alert_footer) else null,
            whatIsThis = whatIsThis,
            whatIsRequested = whatIsRequested,
            requestQuote = requestQuote,
            deadlineTitle = deadlineSection.title,
            deadlineValue = deadlineSection.value,
            deadlineNote = deadlineSection.note,
            deadlineLegalRef = deadlineSection.legalRef,
            canScheduleReminder = summary.canScheduleReminder,
            amountDisplay = amountDisplay,
            amountQuote = amountQuote,
            whoToAsk = whoToAsk,
            disclaimer = disclaimer,
            spokenScript = spokenScript,
        )
    }

    fun formatShareMessage(summary: DocumentSummary): String {
        val formatted = format(summary)
        val lines = mutableListOf<String>()
        if (formatted.isSuspicious) {
            lines.add(strings.getString(R.string.fraud_alert_title))
        } else {
            lines.add(strings.getString(spokenTypeRes(summary.documentType)))
        }
        lines.add(formatted.senderLine)
        formatted.amountDisplay?.let { amount ->
            lines.add(strings.getString(R.string.share_message_amount_line, amount))
        }
        formatted.deadlineValue?.let { deadline ->
            lines.add(strings.getString(R.string.share_message_deadline_line, deadline))
        }
        lines.add(strings.getString(R.string.share_message_closing))
        return lines.joinToString("\n")
    }

    private fun buildSenderLine(summary: DocumentSummary, isSuspicious: Boolean): String {
        val sender = summary.sender?.value
        val caseNo = summary.caseNumber?.value
        return when {
            sender != null && caseNo != null ->
                strings.getString(R.string.summary_sender_with_case, sender, caseNo)
            sender != null ->
                strings.getString(R.string.summary_sender_line, sender)
            isSuspicious ->
                strings.getString(
                    R.string.summary_sender_line,
                    strings.getString(R.string.summary_sender_suspicious_missing),
                )
            else ->
                strings.getString(
                    R.string.summary_sender_line,
                    strings.getString(R.string.summary_sender_unknown),
                )
        }
    }

    private data class DeadlineSection(
        val title: String,
        val value: String?,
        val note: String?,
        val legalRef: String?,
    )

    private fun formatDeadlineSection(
        summary: DocumentSummary,
        isSuspicious: Boolean,
    ): DeadlineSection {
        val defaultTitle = strings.getString(R.string.summary_card_deadline)
        if (isSuspicious) {
            return DeadlineSection(defaultTitle, null, null, null)
        }

        return when (summary.documentType) {
            DocumentType.TRAFIK_CEZASI -> DeadlineSection(
                title = defaultTitle,
                value = strings.getString(R.string.deadline_traffic_combined),
                note = strings.getString(R.string.summary_deadline_service_note),
                legalRef = strings.getString(
                    R.string.deadline_legal_ref_format,
                    summary.deadlineRules.joinToString("; ") { it.legalRef },
                ),
            )

            DocumentType.FATURA -> {
                val dueDate = summary.invoiceDueDate?.value
                if (dueDate != null) {
                    DeadlineSection(
                        title = defaultTitle,
                        value = strings.getString(R.string.deadline_invoice_due_format, formatDateDisplay(dueDate)),
                        note = null,
                        legalRef = null,
                    )
                } else {
                    DeadlineSection(defaultTitle, null, null, null)
                }
            }

            DocumentType.MAHKEME_YAZISI_DIGER -> {
                val docDate = summary.dates.firstOrNull()?.value
                if (docDate != null) {
                    DeadlineSection(
                        title = strings.getString(R.string.summary_card_document_date),
                        value = formatDateDisplay(docDate),
                        note = strings.getString(R.string.deadline_document_date_note),
                        legalRef = null,
                    )
                } else {
                    DeadlineSection(strings.getString(R.string.summary_card_document_date), null, null, null)
                }
            }

            else -> {
                val rule = summary.deadlineRules.firstOrNull()
                if (rule != null) {
                    DeadlineSection(
                        title = defaultTitle,
                        value = formatSingleRuleValue(rule),
                        note = strings.getString(R.string.summary_deadline_service_note),
                        legalRef = strings.getString(R.string.deadline_legal_ref_format, rule.legalRef),
                    )
                } else {
                    DeadlineSection(defaultTitle, null, null, null)
                }
            }
        }
    }

    private fun formatSingleRuleValue(rule: DeadlineRule): String = when (rule.unit) {
        DeadlineUnit.DAYS -> strings.getString(R.string.deadline_days_format, rule.amount)
        DeadlineUnit.WEEKS -> strings.getString(R.string.deadline_weeks_format, rule.amount)
        DeadlineUnit.MONTHS -> strings.getString(R.string.deadline_months_format, rule.amount)
    }

    private fun formatFraudReason(reason: FraudReason): String = when (reason) {
        is FraudReason.PersonalIbanOrRecipient ->
            strings.getString(R.string.fraud_reason_personal_iban)
        is FraudReason.UrgencyPressure ->
            strings.getString(
                R.string.fraud_reason_urgency,
                reason.matchedPhrase,
                reason.expectedStatutoryDays ?: 7,
            )
        FraudReason.MissingEnforcementOfficeOrCaseNo ->
            strings.getString(R.string.fraud_reason_missing_office_case)
        is FraudReason.ThreatLanguage ->
            strings.getString(R.string.fraud_reason_threat, reason.matchedPhrase)
        is FraudReason.NonGovOrShortUrl ->
            strings.getString(R.string.fraud_reason_non_gov_url, reason.url)
        is FraudReason.MobilePhoneCallToAction ->
            strings.getString(R.string.fraud_reason_mobile_phone, reason.phone)
    }

    /**
     * Exact required TTS playback order:
     * 1. Document type (plus fraud alert warning first if suspicious)
     * 2. Sender (Kimden)
     * 3. What is requested (Ne isteniyor)
     * 4. Deadline (Süre)
     * 5. Amount (Tutar)
     */
    private fun buildSpokenScript(
        summary: DocumentSummary,
        isSuspicious: Boolean,
        fraudReasons: List<String>,
        whatIsRequested: String,
        deadlineValue: String?,
    ): String {
        val parts = mutableListOf<String>()

        if (isSuspicious) {
            parts.add(strings.getString(R.string.fraud_alert_title) + ".")
            fraudReasons.forEach { parts.add(it) }
            parts.add(strings.getString(R.string.fraud_alert_footer))
        } else {
            parts.add(strings.getString(spokenTypeRes(summary.documentType)) + ".")
        }

        summary.sender?.value?.let { sender ->
            parts.add(strings.getString(R.string.speech_part_sender, verbalizer.expandAbbreviations(sender)))
        }
        summary.caseNumber?.value?.let { caseNo ->
            parts.add(strings.getString(R.string.speech_part_case, verbalizer.verbalizeCaseNumber(caseNo)))
        }

        if (!isSuspicious) {
            parts.add(verbalizer.prepareForSpeech(whatIsRequested))

            when {
                summary.documentType == DocumentType.FATURA && summary.invoiceDueDate != null -> {
                    val spokenDate = verbalizer.verbalizeDate(summary.invoiceDueDate!!.value)
                    parts.add(strings.getString(R.string.speech_part_deadline, spokenDate))
                }
                summary.documentType == DocumentType.MAHKEME_YAZISI_DIGER && summary.dates.isNotEmpty() -> {
                    val spokenDate = verbalizer.verbalizeDate(summary.dates.first().value)
                    parts.add(strings.getString(R.string.speech_part_deadline, spokenDate))
                }
                deadlineValue != null -> {
                    parts.add(
                        strings.getString(
                            R.string.speech_part_deadline,
                            verbalizer.prepareForSpeech(deadlineValue),
                        ),
                    )
                }
            }
        }

        summary.primaryAmount?.value?.let { amount ->
            parts.add(strings.getString(R.string.speech_part_amount, verbalizer.verbalizeMoney(amount)))
        }

        return parts.joinToString(" ")
    }

    companion object {
        fun formatMoneyDisplay(amount: MoneyAmount): String {
            val liraStr = amount.liraPart.toString()
            val grouped = StringBuilder()
            for (i in liraStr.indices) {
                if (i > 0 && (liraStr.length - i) % 3 == 0) {
                    grouped.append('.')
                }
                grouped.append(liraStr[i])
            }
            val kurusStr = amount.kurusPart.toString().padStart(2, '0')
            return "$grouped,$kurusStr TL"
        }

        fun formatDateDisplay(date: LocalDate): String {
            val d = date.day.toString().padStart(2, '0')
            val m = date.month.number.toString().padStart(2, '0')
            return "$d.$m.${date.year}"
        }

        @StringRes
        private fun typeBadgeRes(type: DocumentType): Int = when (type) {
            DocumentType.ICRA_ODEME_EMRI -> R.string.doc_type_icra
            DocumentType.KAMBIYO_ODEME_EMRI -> R.string.doc_type_kambiyo
            DocumentType.AMME_ODEME_EMRI -> R.string.doc_type_amme
            DocumentType.TRAFIK_CEZASI -> R.string.doc_type_trafik
            DocumentType.FATURA -> R.string.doc_type_fatura
            DocumentType.DAVA_DILEKCESI -> R.string.doc_type_dava
            DocumentType.MAHKEME_YAZISI_DIGER -> R.string.doc_type_mahkeme_diger
            DocumentType.ILAC_TALIMATI -> R.string.doc_type_ilac
            DocumentType.BILINMEYEN -> R.string.doc_type_bilinmeyen
        }

        @StringRes
        private fun spokenTypeRes(type: DocumentType): Int = when (type) {
            DocumentType.ICRA_ODEME_EMRI -> R.string.doc_type_spoken_icra
            DocumentType.KAMBIYO_ODEME_EMRI -> R.string.doc_type_spoken_kambiyo
            DocumentType.AMME_ODEME_EMRI -> R.string.doc_type_spoken_amme
            DocumentType.TRAFIK_CEZASI -> R.string.doc_type_spoken_trafik
            DocumentType.FATURA -> R.string.doc_type_spoken_fatura
            DocumentType.DAVA_DILEKCESI -> R.string.doc_type_spoken_dava
            DocumentType.MAHKEME_YAZISI_DIGER -> R.string.doc_type_spoken_mahkeme_diger
            DocumentType.ILAC_TALIMATI -> R.string.doc_type_spoken_ilac
            DocumentType.BILINMEYEN -> R.string.doc_type_spoken_bilinmeyen
        }

        @StringRes
        private fun whatIsThisRes(type: DocumentType): Int = when (type) {
            DocumentType.ICRA_ODEME_EMRI -> R.string.what_is_icra
            DocumentType.KAMBIYO_ODEME_EMRI -> R.string.what_is_kambiyo
            DocumentType.AMME_ODEME_EMRI -> R.string.what_is_amme
            DocumentType.TRAFIK_CEZASI -> R.string.what_is_trafik
            DocumentType.FATURA -> R.string.what_is_fatura
            DocumentType.DAVA_DILEKCESI -> R.string.what_is_dava
            DocumentType.MAHKEME_YAZISI_DIGER -> R.string.what_is_mahkeme_diger
            DocumentType.ILAC_TALIMATI -> R.string.what_is_ilac
            DocumentType.BILINMEYEN -> R.string.what_is_bilinmeyen
        }

        @StringRes
        private fun whatIsRequestedRes(type: DocumentType): Int = when (type) {
            DocumentType.ICRA_ODEME_EMRI -> R.string.requested_icra
            DocumentType.KAMBIYO_ODEME_EMRI -> R.string.requested_kambiyo
            DocumentType.AMME_ODEME_EMRI -> R.string.requested_amme
            DocumentType.TRAFIK_CEZASI -> R.string.requested_trafik
            DocumentType.FATURA -> R.string.requested_fatura
            DocumentType.DAVA_DILEKCESI -> R.string.requested_dava
            DocumentType.MAHKEME_YAZISI_DIGER -> R.string.requested_mahkeme_diger
            DocumentType.ILAC_TALIMATI -> R.string.requested_ilac
            DocumentType.BILINMEYEN -> R.string.requested_bilinmeyen
        }

        @StringRes
        private fun helpContactRes(contact: HelpContact): Int = when (contact) {
            HelpContact.LEGAL_AID_AND_EDEVLET -> R.string.help_contact_legal_aid_edevlet
            HelpContact.TRAFFIC_EDEVLET_AND_LEGAL_AID -> R.string.help_contact_traffic
            HelpContact.TAX_189 -> R.string.help_contact_tax
            HelpContact.SGK_170 -> R.string.help_contact_sgk
            HelpContact.MUNICIPALITY_OFFICIAL_SITE -> R.string.help_contact_municipality
            HelpContact.INVOICE_AND_ELECTRICITY_186 -> R.string.help_contact_invoice
            HelpContact.DOCTOR_OR_PHARMACIST -> R.string.help_contact_medicine
            HelpContact.UNKNOWN_OFFICIAL_SITE_160 -> R.string.help_contact_unknown
            HelpContact.SUSPECTED_FRAUD_160_AND_155 -> R.string.help_contact_fraud
        }
    }
}
