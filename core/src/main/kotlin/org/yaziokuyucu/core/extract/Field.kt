package org.yaziokuyucu.core.extract

import kotlinx.datetime.LocalDate

/**
 * Grounded extracted field. Every value shown to the user must come verbatim from the OCR text
 * with its enclosing [snippet] and character [span] in the normalized text.
 */
data class Field<T>(
    val value: T,
    val rawText: String,
    val snippet: String,
    val span: IntRange,
    val confidence: Float,
)

enum class Currency {
    TRY,
}

/**
 * Monetary amount stored as integer kuruş to avoid floating-point rounding bugs.
 * Example: "18.450,00 TL" -> kurus = 1_845_000L.
 */
data class MoneyAmount(
    val kurus: Long,
    val currency: Currency = Currency.TRY,
) {
    val liraPart: Long get() = kurus / 100L
    val kurusPart: Int get() = (kotlin.math.abs(kurus) % 100L).toInt()
}

enum class ExtractedDurationUnit {
    HOURS,
    DAYS,
    WEEKS,
    MONTHS,
}

data class ExtractedDuration(
    val amount: Int,
    val unit: ExtractedDurationUnit,
)

data class ExtractedDocument(
    val normalizedText: String,
    val amounts: List<Field<MoneyAmount>>,
    val primaryAmount: Field<MoneyAmount>?,
    val dates: List<Field<LocalDate>>,
    val dueDate: Field<LocalDate>?,
    val ibans: List<Field<String>>,
    val tckns: List<Field<String>>,
    val vkns: List<Field<String>>,
    val caseNumbers: List<Field<String>>,
    val institution: Field<String>?,
    val durations: List<Field<ExtractedDuration>>,
)
