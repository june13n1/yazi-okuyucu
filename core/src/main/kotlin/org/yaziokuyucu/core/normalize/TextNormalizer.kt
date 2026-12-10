package org.yaziokuyucu.core.normalize

import java.util.Locale

object TextNormalizer {
    val TURKISH_LOCALE: Locale = Locale.forLanguageTag("tr")

    private val HYPHEN_LINE_BREAK_REGEX =
        Regex("([\\p{L}])-[ \\t]*\\n[ \\t]*([\\p{Ll}])")
    private val HORIZONTAL_WHITESPACE_REGEX = Regex("[ \\t\\u00A0]+")
    private val MULTIPLE_BLANK_LINES_REGEX = Regex("\\n{3,}")
    private val SENTENCE_END_CHARS = setOf('.', ':', ';', '!', '?')

    /**
     * Cleans raw OCR output while keeping paragraph structure and verbatim token forms
     * (numbers, dates, IBANs, case numbers) intact.
     */
    fun normalize(rawText: String): String {
        if (rawText.isBlank()) return ""

        var text = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00AD', '-') // soft hyphen

        // Re-join words broken across lines with a trailing hyphen (e.g. "tebli-\nğinden").
        text = HYPHEN_LINE_BREAK_REGEX.replace(text, "$1$2")

        val rawLines = text.split('\n').map { line ->
            HORIZONTAL_WHITESPACE_REGEX.replace(line, " ").trim()
        }

        val joinedLines = mutableListOf<String>()
        for (line in rawLines) {
            if (line.isEmpty()) {
                if (joinedLines.isNotEmpty() && joinedLines.last().isNotEmpty()) {
                    joinedLines.add("")
                }
                continue
            }

            if (joinedLines.isEmpty() || joinedLines.last().isEmpty()) {
                joinedLines.add(line)
                continue
            }

            val previous = joinedLines.last()
            if (shouldJoinLines(previous, line)) {
                joinedLines[joinedLines.lastIndex] = "$previous $line"
            } else {
                joinedLines.add(line)
            }
        }

        val result = joinedLines.joinToString("\n").trim()
        return TurkishOcrCorrector.correct(MULTIPLE_BLANK_LINES_REGEX.replace(result, "\n\n"))
    }

    private fun shouldJoinLines(previous: String, current: String): Boolean {
        if (previous.last() in SENTENCE_END_CHARS) return false
        if (current.startsWith("-") || current.startsWith("•") || current.startsWith("*")) return false
        if (isLikelyHeadingOrLabel(previous) || isLikelyHeadingOrLabel(current)) return false

        val firstChar = current.first()
        // Join when continuation starts with lowercase Turkish/Latin letter, or closing punctuation/digits
        // following a non-heading sentence line.
        return firstChar.isLowerCase() || firstChar == '(' || firstChar == ',' || firstChar == ')'
    }

    private fun isLikelyHeadingOrLabel(line: String): Boolean {
        if (line.contains(':') && line.indexOf(':') < 35) return true
        val letters = line.filter { it.isLetter() }
        if (letters.length >= 4 && letters.all { it.isUpperCase() }) return true
        return false
    }

    fun lowercaseTr(text: String): String = text.lowercase(TURKISH_LOCALE)

    fun uppercaseTr(text: String): String = text.uppercase(TURKISH_LOCALE)

    /**
     * ASCII-folds Turkish diacritics after Turkish lowercasing for tolerant OCR matching.
     */
    fun foldTurkishForMatching(text: String): String {
        val lower = lowercaseTr(text)
        val sb = StringBuilder(lower.length)
        for (ch in lower) {
            sb.append(
                when (ch) {
                    'ç' -> 'c'
                    'ğ' -> 'g'
                    'ı' -> 'i'
                    'ö' -> 'o'
                    'ş' -> 's'
                    'ü' -> 'u'
                    'â' -> 'a'
                    'î' -> 'i'
                    'û' -> 'u'
                    else -> ch
                },
            )
        }
        return sb.toString()
    }

    /**
     * Extracts the surrounding verbatim sentence or line snippet from [text] covering [span].
     */
    fun extractSnippet(text: String, span: IntRange, maxChars: Int = 180): String {
        if (text.isEmpty() || span.first < 0 || span.last >= text.length) return ""

        var start = span.first
        while (start > 0) {
            val ch = text[start - 1]
            if (ch == '\n' || ch == '!' || ch == '?') break
            if (ch == '.' && isSentenceBoundaryPeriod(text, start - 1)) break
            if (span.first - start >= maxChars / 2) break
            start--
        }

        var end = span.last + 1
        while (end < text.length) {
            val ch = text[end]
            if (ch == '\n') break
            if (ch == '!' || ch == '?') {
                end++
                break
            }
            if (ch == '.' && isSentenceBoundaryPeriod(text, end)) {
                end++
                break
            }
            if (end - span.last >= maxChars / 2) break
            end++
        }

        return text.substring(start, end).trim()
    }

    private fun isSentenceBoundaryPeriod(text: String, dotIndex: Int): Boolean {
        val prev = text.getOrNull(dotIndex - 1)
        val next = text.getOrNull(dotIndex + 1)
        // Do not split on numbers (18.450, 22.12.2026, 4. İcra) or abbreviations like T.C., Md., No., s.K.
        if (prev != null && prev.isDigit()) return false
        if (next != null && next != ' ' && next != '\n') return false
        val wordStart = (dotIndex - 1 downTo 0).takeWhile { text[it].isLetter() }.lastOrNull() ?: return true
        val token = lowercaseTr(text.substring(wordStart, dotIndex))
        return token !in ABBREVIATION_TOKENS
    }

    private val ABBREVIATION_TOKENS = setOf(
        "t", "c", "m", "md", "no", "s", "k", "av", "dr", "vb", "vs", "ör", "e", "d", "a", "ş", "ltd", "şti",
    )
}
