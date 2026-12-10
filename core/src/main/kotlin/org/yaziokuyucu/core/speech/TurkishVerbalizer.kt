package org.yaziokuyucu.core.speech

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.yaziokuyucu.core.extract.FieldExtractor
import org.yaziokuyucu.core.extract.MoneyAmount
import java.util.Locale

/**
 * Turkish spoken-text verbalizer for TextToSpeech output.
 * Accepts [locale] so additional languages/dialects can follow the same contract.
 */
class TurkishVerbalizer(
    override val locale: Locale = Locale.forLanguageTag("tr-TR"),
) : Verbalizer {

    override fun numberToWords(value: Long): String {
        if (value == 0L) return "sıfır"
        if (value < 0L) {
            if (value == Long.MIN_VALUE) return "eksi dokuz kentilyon"
            return "eksi ${numberToWords(-value)}"
        }

        val parts = mutableListOf<String>()
        var remaining = value
        var scaleIndex = 0

        while (remaining > 0L && scaleIndex < SCALES.size) {
            val group = (remaining % 1000L).toInt()
            if (group != 0) {
                val scaleWord = SCALES[scaleIndex]
                val groupText = when {
                    // Turkish grammar: 1.000 is "bin", NOT "bir bin".
                    scaleIndex == 1 && group == 1 -> scaleWord
                    scaleWord.isEmpty() -> threeDigitGroupToWords(group)
                    else -> "${threeDigitGroupToWords(group)} $scaleWord"
                }
                parts.add(groupText)
            }
            remaining /= 1000L
            scaleIndex++
        }

        return parts.asReversed().joinToString(" ")
    }

    private fun threeDigitGroupToWords(group: Int): String {
        val hundreds = group / 100
        val tens = (group % 100) / 10
        val ones = group % 10

        val parts = mutableListOf<String>()
        if (hundreds > 0) {
            // Turkish grammar: 100 is "yüz", NOT "bir yüz".
            if (hundreds == 1) {
                parts.add("yüz")
            } else {
                parts.add("${ONES[hundreds]} yüz")
            }
        }
        if (tens > 0) {
            parts.add(TENS[tens])
        }
        if (ones > 0) {
            parts.add(ONES[ones])
        }
        return parts.joinToString(" ")
    }

    override fun verbalizeMoney(amount: MoneyAmount): String {
        val lira = amount.liraPart
        val kurus = amount.kurusPart
        return when {
            lira == 0L && kurus == 0 -> "sıfır lira"
            lira == 0L -> "${numberToWords(kurus.toLong())} kuruş"
            kurus == 0 -> "${numberToWords(lira)} lira"
            else -> "${numberToWords(lira)} lira ${numberToWords(kurus.toLong())} kuruş"
        }
    }

    override fun verbalizeDate(date: LocalDate): String {
        val dayWords = numberToWords(date.day.toLong())
        val monthName = MONTHS_TR[date.month.number - 1]
        val yearWords = numberToWords(date.year.toLong())
        return "$dayWords $monthName $yearWords"
    }

    /**
     * Reads case numbers digit-by-digit for clarity (e.g. "2026/18342 Esas" ->
     * "iki sıfır iki altı bölü bir sekiz üç dört iki Esas").
     */
    override fun verbalizeCaseNumber(caseNumber: String): String {
        val tokens = caseNumber.trim().split(Regex("\\s+"))
        val spoken = mutableListOf<String>()

        for (token in tokens) {
            when {
                token.equals("E.", ignoreCase = true) -> spoken.add("Esas")
                token.equals("K.", ignoreCase = true) -> spoken.add("Karar")
                token.any { it.isDigit() } -> {
                    for (ch in token) {
                        when {
                            ch.isDigit() -> spoken.add(DIGITS[ch - '0'])
                            ch == '/' -> spoken.add("bölü")
                            ch == '-' -> spoken.add("tire")
                        }
                    }
                }
                else -> spoken.add(token)
            }
        }
        return spoken.joinToString(" ")
    }

    override fun expandAbbreviations(text: String): String {
        var result = text
        for ((pattern, replacement) in ABBREVIATION_REPLACEMENTS) {
            result = pattern.replace(result, replacement)
        }
        return result.replace(Regex("[ \\t]{2,}"), " ").trim()
    }

    override fun prepareForSpeech(text: String): String {
        var result = text

        // 1. Replace case numbers digit-by-digit first so years in case numbers aren't parsed as dates.
        result = CASE_NO_SPEECH_REGEX.replace(result) { match ->
            verbalizeCaseNumber(match.value)
        }

        // 2. Replace Turkish monetary amounts.
        result = MONEY_SPEECH_REGEX.replace(result) { match ->
            val kurus = FieldExtractor.parseTurkishAmountToKurus(match.groupValues[1])
            if (kurus != null) verbalizeMoney(MoneyAmount(kurus)) else match.value
        }

        // 3. Replace numeric dates (DD.MM.YYYY or DD/MM/YYYY).
        result = DATE_SPEECH_REGEX.replace(result) { match ->
            val day = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            val year = match.groupValues[3].toIntOrNull()
            if (day != null && month != null && year != null) {
                try {
                    verbalizeDate(LocalDate(year, month, day))
                } catch (_: IllegalArgumentException) {
                    match.value
                }
            } else {
                match.value
            }
        }

        // 4. Expand abbreviations.
        return expandAbbreviations(result)
    }

    companion object {
        private val DIGITS = arrayOf(
            "sıfır", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz",
        )
        private val ONES = arrayOf(
            "", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz",
        )
        private val TENS = arrayOf(
            "", "on", "yirmi", "otuz", "kırk", "elli", "altmış", "yetmiş", "seksen", "doksan",
        )
        private val SCALES = arrayOf(
            "", "bin", "milyon", "milyar", "trilyon", "katrilyon",
        )
        private val MONTHS_TR = arrayOf(
            "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
            "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık",
        )

        private val CASE_NO_SPEECH_REGEX = Regex(
            """\b(?:19|20)\d{2}/\d{1,7}\s*(?:Esas|E\.|Karar|K\.)\b""",
            RegexOption.IGNORE_CASE,
        )
        private val MONEY_SPEECH_REGEX = Regex(
            """(?<![\d.,/])(\d{1,3}(?:[.\s]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:TL|₺|TRY)(?!\p{L})""",
            RegexOption.IGNORE_CASE,
        )
        private val DATE_SPEECH_REGEX = Regex(
            """(?<!\d)(\d{1,2})[./](\d{1,2})[./]((?:19|20)\d{2})(?!\d)""",
        )

        private val ABBREVIATION_REPLACEMENTS = listOf(
            Regex("""(?<![\p{L}])T\.C\.""") to "Türkiye Cumhuriyeti",
            Regex("""(?<![\p{L}])s\.K\.""") to "sayılı Kanun",
            Regex("""(?<![\p{L}])İİK(?![\p{L}])""") to "İcra ve İflas Kanunu",
            Regex("""(?<![\p{L}])HMK(?![\p{L}])""") to "Hukuk Muhakemeleri Kanunu",
            Regex("""(?<![\p{L}])KTK(?![\p{L}])""") to "Karayolları Trafik Kanunu",
            Regex("""(?<![\p{L}])SGK(?![\p{L}])""") to "Sosyal Güvenlik Kurumu",
            Regex("""(?<![\p{L}])Md\.\s*""", RegexOption.IGNORE_CASE) to "madde ",
            Regex("""(?<![\p{L}])m\.\s*(?=\d)""") to "madde ",
            Regex("""(?<![\p{L}])No[.:]\s*""", RegexOption.IGNORE_CASE) to "numara ",
            Regex("""(?<![\p{L}])Av\.\s*""") to "Avukat ",
            Regex("""(?<![\p{L}])Dr\.\s*""") to "Doktor ",
            Regex("""(?<=[\s(])TL(?![\p{L}])""") to "lira",
            Regex("""₺""") to "lira",
        )
    }
}
