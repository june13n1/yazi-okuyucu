package org.yaziokuyucu.core.speech

import kotlinx.datetime.LocalDate
import org.yaziokuyucu.core.extract.MoneyAmount
import java.util.Locale

/**
 * Language-specific verbalization rules for converting numbers, money, dates,
 * case numbers, and official abbreviations into natural spoken text.
 */
interface Verbalizer {
    val locale: Locale

    fun numberToWords(value: Long): String
    fun verbalizeMoney(amount: MoneyAmount): String
    fun verbalizeDate(date: LocalDate): String
    fun verbalizeCaseNumber(caseNumber: String): String
    fun expandAbbreviations(text: String): String
    fun prepareForSpeech(text: String): String
}
