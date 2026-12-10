package org.yaziokuyucu.core.summary

import org.yaziokuyucu.core.classify.DocumentClassifier
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.extract.FieldExtractor
import org.yaziokuyucu.core.fraud.FraudDetector
import org.yaziokuyucu.core.rules.DeadlineRuleTable

/**
 * Deterministic rule-based implementation of [Simplifier].
 */
class TemplateSimplifier : Simplifier<String, DocumentSummary> {
    override fun simplify(input: String): DocumentSummary {
        val extracted = FieldExtractor.extract(input)
        val classification = DocumentClassifier.classify(extracted.normalizedText)
        val fraudReport = FraudDetector.evaluate(classification.type, extracted)
        val rules = if (fraudReport.isSuspicious) {
            emptyList()
        } else {
            DeadlineRuleTable.rulesFor(classification.type)
        }
        val helpContact = DeadlineRuleTable.helpContactFor(
            type = classification.type,
            ammeSubType = classification.ammeSubType,
            isSuspicious = fraudReport.isSuspicious,
        )

        val primaryCaseNumber = extracted.caseNumbers.firstOrNull()
        val primaryIban = extracted.ibans.firstOrNull()
        val primaryDuration = extracted.durations.firstOrNull()
        val invoiceDueDate = if (classification.type == DocumentType.FATURA) {
            extracted.dueDate
        } else {
            null
        }

        val spans = buildList {
            extracted.institution?.span?.let(::add)
            primaryCaseNumber?.span?.let(::add)
            extracted.primaryAmount?.span?.let(::add)
            primaryDuration?.span?.let(::add)
            invoiceDueDate?.span?.let(::add)
            if (classification.type == DocumentType.MAHKEME_YAZISI_DIGER) {
                extracted.dates.firstOrNull()?.span?.let(::add)
            }
            primaryIban?.span?.let(::add)
        }.sortedBy { it.first }.let(::mergeOverlappingSpans)

        return DocumentSummary(
            documentType = classification.type,
            ammeSubType = classification.ammeSubType,
            classificationConfidence = classification.confidence,
            sender = extracted.institution,
            caseNumber = primaryCaseNumber,
            primaryAmount = extracted.primaryAmount,
            allAmounts = extracted.amounts,
            dates = extracted.dates,
            invoiceDueDate = invoiceDueDate,
            iban = primaryIban,
            durationMention = primaryDuration,
            deadlineRules = rules,
            helpContact = helpContact,
            fraudReport = fraudReport,
            normalizedText = extracted.normalizedText,
            highlightedSpans = spans,
        )
    }

    private fun mergeOverlappingSpans(sortedSpans: List<IntRange>): List<IntRange> {
        if (sortedSpans.isEmpty()) return emptyList()
        val merged = mutableListOf(sortedSpans.first())
        for (i in 1 until sortedSpans.size) {
            val next = sortedSpans[i]
            val current = merged.last()
            if (next.first <= current.last + 1) {
                merged[merged.lastIndex] = current.first..maxOf(current.last, next.last)
            } else {
                merged.add(next)
            }
        }
        return merged
    }
}
