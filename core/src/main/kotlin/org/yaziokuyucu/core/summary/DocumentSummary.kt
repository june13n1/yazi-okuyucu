package org.yaziokuyucu.core.summary

import kotlinx.datetime.LocalDate
import org.yaziokuyucu.core.classify.AmmeSubType
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.extract.ExtractedDuration
import org.yaziokuyucu.core.extract.Field
import org.yaziokuyucu.core.extract.MoneyAmount
import org.yaziokuyucu.core.fraud.FraudReport
import org.yaziokuyucu.core.rules.DeadlineRule
import org.yaziokuyucu.core.rules.HelpContact

/**
 * Pure structured summary produced by `:core`.
 * Contains zero user-facing UI prose; `:app` formats every visible sentence via `strings.xml`.
 */
data class DocumentSummary(
    val documentType: DocumentType,
    val ammeSubType: AmmeSubType?,
    val classificationConfidence: Float,
    val sender: Field<String>?,
    val caseNumber: Field<String>?,
    val primaryAmount: Field<MoneyAmount>?,
    val allAmounts: List<Field<MoneyAmount>>,
    val dates: List<Field<LocalDate>>,
    val invoiceDueDate: Field<LocalDate>?,
    val iban: Field<String>?,
    val durationMention: Field<ExtractedDuration>?,
    val deadlineRules: List<DeadlineRule>,
    val helpContact: HelpContact,
    val fraudReport: FraudReport,
    val normalizedText: String,
    val highlightedSpans: List<IntRange>,
) {
    /**
     * Per specification: when fraud threshold is exceeded, reminder button is never shown.
     */
    val canScheduleReminder: Boolean
        get() = !fraudReport.isSuspicious && (
            deadlineRules.isNotEmpty() ||
                (documentType == DocumentType.FATURA && invoiceDueDate != null)
            )
}
