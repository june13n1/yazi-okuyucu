package org.yaziokuyucu.core.extract

import kotlinx.datetime.LocalDate
import org.yaziokuyucu.core.normalize.TextNormalizer

object FieldExtractor {
    // Currency-after-number: "18.450,00 TL", "1.284,60 ₺", "9.900 TL", OCR "18.450.00 TL"
    private val AMOUNT_SUFFIX_REGEX = Regex(
        """(?<![\d.,/])(\d{1,3}(?:[.\s]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:TL|₺|TRY|Türk\s+Lirası)(?!\p{L})""",
        RegexOption.IGNORE_CASE,
    )

    // Currency-before-number: "₺ 1.284,60", "TL 9.900"
    private val AMOUNT_PREFIX_REGEX = Regex(
        """(?:₺|TL|TRY)\s*(\d{1,3}(?:[.\s]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)(?![\d.,/])""",
        RegexOption.IGNORE_CASE,
    )

    // Numeric dates: 22.12.2026, 22/12/2026, 22-12-2026
    private val NUMERIC_DATE_REGEX = Regex("""(?<!\d)(\d{1,2})[./-](\d{1,2})[./-]((?:19|20)\d{2})(?!\d)""")

    // Turkish month name dates: "15 Ocak 2027", "1 Şubat 2027"
    private val NAMED_DATE_REGEX = Regex(
        """(?<!\d)(\d{1,2})\s+([A-Za-zÇĞİÖŞÜçğıöşü]{3,10})\s+((?:19|20)\d{2})(?!\d)""",
    )

    // Turkish IBAN: TR + 24 digits with optional spaces or hyphens
    private val IBAN_REGEX = Regex("""\bTR(?:\s*-?\s*\d){24}\b""", RegexOption.IGNORE_CASE)

    // Case numbers: "2026/18342 Esas", "2026/18342 E.", "Esas No: 2026/18342", "Dosya No: 2026/18342"
    private val CASE_NO_AFTER_REGEX = Regex(
        """\b((?:19|20)\d{2}\s*/\s*\d{1,7})\s*(?:Esas|E\.|Karar|K\.)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val CASE_NO_BEFORE_REGEX = Regex(
        """(?:Esas|Dosya|Takip)\s*(?:No|Numarası)?\s*[:.]?\s*((?:19|20)\d{2}\s*/\s*\d{1,7})(?:\s*(?:Esas|E\.))?""",
        RegexOption.IGNORE_CASE,
    )

    // TCKN (11 digits) and VKN (10 digits)
    private val TCKN_REGEX = Regex("""(?<!\d)([1-9]\d{10})(?!\d)""")
    private val VKN_CONTEXT_REGEX = Regex(
        """(?:VKN|Vergi\s*(?:Kimlik\s*)?No\.?|VN)\s*[:.]?\s*(\d{10})(?!\d)""",
        RegexOption.IGNORE_CASE,
    )
    private val STANDALONE_TEN_DIGITS_REGEX = Regex("""(?<!\d)(\d{10})(?!\d)""")

    // Duration phrases: "7 gün içinde", "7 (yedi) gün içinde", "2 hafta içinde", "1 ay içinde", "24 saat içinde"
    private val DURATION_REGEX = Regex(
        """(?i)\b(\d{1,2}|bir|iki|üç|dört|beş|yedi|on\s*beş|otuz)\s*(?:\([^)]+\)\s*)?(saat|gün|hafta|ay)\s+(?:içinde|içerisinde|zarfında)\b""",
    )

    private val INSTITUTION_PATTERNS = listOf(
        Regex("""(?:T\.?C\.?\s+)?[A-ZÇĞİÖŞÜ][A-Za-zÇĞİÖŞÜçğıöşü\s.-]{1,50}?\b\d+\.\s*(?:İcra\s+(?:Dairesi|Müdürlüğü)|(?:Asliye|Sulh|Aile|İş|İdare|Tüketici|Ticaret|Ağır\s+Ceza)(?:\s+(?:Hukuk|Ceza))?\s+Mahkemesi)""", RegexOption.IGNORE_CASE),
        Regex("""(?:T\.?C\.?\s+)?[A-ZÇĞİÖŞÜ][A-Za-zÇĞİÖŞÜçğıöşü\s.-]{1,50}?\b(?:İcra\s+(?:Dairesi|Müdürlüğü)|Vergi\s+Dairesi(?:\s+Müdürlüğü)?|Sosyal\s+Güvenlik\s+(?:Kurumu|Merkezi|İl\s+Müdürlüğü)|Belediyesi(?:\s+Başkanlığı)?|Belediye\s+Başkanlığı|Emniyet\s+Genel\s+Müdürlüğü|Trafik\s+Denetleme\s+Şube\s+Müdürlüğü)""", RegexOption.IGNORE_CASE),
        Regex("""[A-ZÇĞİÖŞÜ][A-Za-zÇĞİÖŞÜçğıöşü\s.&-]{2,45}?(?:Elektrik|Doğalgaz|Doğal\s+Gaz|Su\s+ve\s+Kanalizasyon|Telekomünikasyon|İletişim|Enerji|İGDAŞ|İSKİ|ASKİ|BEDAŞ|AYEDAŞ|ENERJİSA|CK\s+Boğaziçi|Başkent\s+Elektrik|Türk\s+Telekom|Turkcell|Vodafone)[A-Za-zÇĞİÖŞÜçğıöşü\s.&-]{0,30}?(?:A\.Ş\.|Ltd\.|Şti\.)?""", RegexOption.IGNORE_CASE),
    )

    private val MONTH_MAP = mapOf(
        "ocak" to 1,
        "subat" to 2,
        "mart" to 3,
        "nisan" to 4,
        "mayis" to 5,
        "haziran" to 6,
        "temmuz" to 7,
        "agustos" to 8,
        "eylul" to 9,
        "ekim" to 10,
        "kasim" to 11,
        "aralik" to 12,
    )

    private val WORD_NUMBER_MAP = mapOf(
        "bir" to 1,
        "iki" to 2,
        "uc" to 3,
        "dort" to 4,
        "bes" to 5,
        "yedi" to 7,
        "onbes" to 15,
        "on bes" to 15,
        "otuz" to 30,
    )

    private val PRIMARY_AMOUNT_HINTS = listOf(
        "toplam", "odenecek", "borc tutari", "takip tutari", "ceza tutari", "fatura tutari", "genel toplam",
    )

    private val DUE_DATE_HINTS = listOf(
        "son odeme tarihi", "son odeme", "vade tarihi",
    )

    fun extract(rawText: String): ExtractedDocument {
        val text = TextNormalizer.normalize(rawText)
        val amounts = extractAmounts(text)
        val dates = extractDates(text)
        val ibans = extractIbans(text)
        val ibanSpans = ibans.map { it.span }
        val tckns = extractTckns(text, ibanSpans)
        val vkns = extractVkns(text, ibanSpans, tckns.map { it.span })
        val caseNumbers = extractCaseNumbers(text)
        val institution = extractInstitution(text)
        val durations = extractDurations(text)

        return ExtractedDocument(
            normalizedText = text,
            amounts = amounts,
            primaryAmount = selectPrimaryAmount(text, amounts),
            dates = dates,
            dueDate = selectDueDate(text, dates),
            ibans = ibans,
            tckns = tckns,
            vkns = vkns,
            caseNumbers = caseNumbers,
            institution = institution,
            durations = durations,
        )
    }

    fun extractAmounts(text: String): List<Field<MoneyAmount>> {
        val results = mutableListOf<Field<MoneyAmount>>()
        val occupiedSpans = mutableListOf<IntRange>()

        fun processMatches(regex: Regex) {
            for (match in regex.findAll(text)) {
                val span = match.range
                if (occupiedSpans.any { spansOverlap(it, span) }) continue
                val numberPart = match.groupValues[1]
                val kurus = parseTurkishAmountToKurus(numberPart) ?: continue
                if (kurus <= 0L) continue
                occupiedSpans.add(span)
                results.add(
                    Field(
                        value = MoneyAmount(kurus = kurus),
                        rawText = match.value.trim(),
                        snippet = TextNormalizer.extractSnippet(text, span),
                        span = span,
                        confidence = if (numberPart.contains(',')) 0.98f else 0.90f,
                    ),
                )
            }
        }

        processMatches(AMOUNT_SUFFIX_REGEX)
        processMatches(AMOUNT_PREFIX_REGEX)
        return results.sortedBy { it.span.first }
    }

    /**
     * Parses Turkish monetary strings into integer kuruş.
     * Supports:
     * - "18.450,00" -> 1_845_000L
     * - "1.284,60"  -> 128_460L
     * - "9.900"     -> 990_000L
     * - OCR dot-instead-of-comma: "18.450.00" -> 1_845_000L
     * - OCR comma-thousands/dot-decimal: "18,450.00" -> 1_845_000L
     */
    fun parseTurkishAmountToKurus(rawNumber: String): Long? {
        val compact = rawNumber.replace(" ", "").trim()
        if (compact.isEmpty()) return null

        val lastComma = compact.lastIndexOf(',')
        val lastDot = compact.lastIndexOf('.')

        return when {
            // Standard Turkish format with comma decimal: "18.450,00" or "450,5"
            lastComma > lastDot -> {
                val fracPart = compact.substring(lastComma + 1)
                if (fracPart.length in 1..2 && fracPart.all { it.isDigit() }) {
                    val intStr = compact.substring(0, lastComma).replace(".", "").replace(",", "")
                    combineLiraAndKurus(intStr, fracPart)
                } else {
                    // Comma was used as thousands separator (e.g. "9,900")
                    val intStr = compact.replace(".", "").replace(",", "")
                    combineLiraAndKurus(intStr, "00")
                }
            }
            // Dot appears after comma (or only dots exist):
            // Could be "9.900" (thousands), "18.450.00" (OCR error), or "18,450.00"
            lastDot != -1 -> {
                val afterLastDot = compact.substring(lastDot + 1)
                if (afterLastDot.length in 1..2 && afterLastDot.all { it.isDigit() }) {
                    // Last dot has 1 or 2 digits after it -> treat as decimal separator (OCR error fix)
                    val intStr = compact.substring(0, lastDot).replace(".", "").replace(",", "")
                    combineLiraAndKurus(intStr, afterLastDot)
                } else {
                    // Thousands separator(s) like "9.900" or "1.250.000"
                    val intStr = compact.replace(".", "").replace(",", "")
                    combineLiraAndKurus(intStr, "00")
                }
            }
            // Pure integer like "9900"
            else -> combineLiraAndKurus(compact, "00")
        }
    }

    private fun combineLiraAndKurus(intStr: String, fracStr: String): Long? {
        if (intStr.isEmpty() || !intStr.all { it.isDigit() }) return null
        val lira = intStr.toLongOrNull() ?: return null
        val kurus = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: return null) * 10L
            2 -> fracStr.toLongOrNull() ?: return null
            else -> return null
        }
        return try {
            Math.addExact(Math.multiplyExact(lira, 100L), kurus)
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun extractDates(text: String): List<Field<LocalDate>> {
        val results = mutableListOf<Field<LocalDate>>()
        val occupied = mutableListOf<IntRange>()

        for (match in NUMERIC_DATE_REGEX.findAll(text)) {
            val day = match.groupValues[1].toIntOrNull() ?: continue
            val month = match.groupValues[2].toIntOrNull() ?: continue
            val year = match.groupValues[3].toIntOrNull() ?: continue
            val date = safeLocalDate(year, month, day) ?: continue
            occupied.add(match.range)
            results.add(
                Field(
                    value = date,
                    rawText = match.value,
                    snippet = TextNormalizer.extractSnippet(text, match.range),
                    span = match.range,
                    confidence = 0.96f,
                ),
            )
        }

        for (match in NAMED_DATE_REGEX.findAll(text)) {
            if (occupied.any { spansOverlap(it, match.range) }) continue
            val day = match.groupValues[1].toIntOrNull() ?: continue
            val monthKey = TextNormalizer.foldTurkishForMatching(match.groupValues[2])
            val month = MONTH_MAP[monthKey] ?: continue
            val year = match.groupValues[3].toIntOrNull() ?: continue
            val date = safeLocalDate(year, month, day) ?: continue
            occupied.add(match.range)
            results.add(
                Field(
                    value = date,
                    rawText = match.value,
                    snippet = TextNormalizer.extractSnippet(text, match.range),
                    span = match.range,
                    confidence = 0.98f,
                ),
            )
        }

        return results.sortedBy { it.span.first }
    }

    fun extractIbans(text: String): List<Field<String>> {
        val results = mutableListOf<Field<String>>()
        for (match in IBAN_REGEX.findAll(text)) {
            val compact = match.value.replace(Regex("[\\s-]+"), "").uppercase()
            if (!TurkishValidators.isValidTurkishIban(compact)) continue
            results.add(
                Field(
                    value = compact,
                    rawText = match.value.trim(),
                    snippet = TextNormalizer.extractSnippet(text, match.range),
                    span = match.range,
                    confidence = 1.0f,
                ),
            )
        }
        return results
    }

    fun extractTckns(text: String, excludeSpans: List<IntRange> = emptyList()): List<Field<String>> {
        val results = mutableListOf<Field<String>>()
        for (match in TCKN_REGEX.findAll(text)) {
            if (excludeSpans.any { spansOverlap(it, match.range) }) continue
            val candidate = match.groupValues[1]
            // Avoid 05xx mobile numbers (already excluded by first digit != '0', but double check)
            if (!TurkishValidators.isValidTckn(candidate)) continue
            results.add(
                Field(
                    value = candidate,
                    rawText = match.value,
                    snippet = TextNormalizer.extractSnippet(text, match.range),
                    span = match.range,
                    confidence = 0.95f,
                ),
            )
        }
        return results
    }

    fun extractVkns(
        text: String,
        ibanSpans: List<IntRange> = emptyList(),
        tcknSpans: List<IntRange> = emptyList(),
    ): List<Field<String>> {
        val results = mutableListOf<Field<String>>()
        val occupied = mutableListOf<IntRange>()

        for (match in VKN_CONTEXT_REGEX.findAll(text)) {
            val numSpan = match.groups[1]?.range ?: match.range
            if (ibanSpans.any { spansOverlap(it, numSpan) } || tcknSpans.any { spansOverlap(it, numSpan) }) continue
            val candidate = match.groupValues[1]
            if (!TurkishValidators.isValidVkn(candidate)) continue
            occupied.add(numSpan)
            results.add(
                Field(
                    value = candidate,
                    rawText = candidate,
                    snippet = TextNormalizer.extractSnippet(text, match.range),
                    span = numSpan,
                    confidence = 0.98f,
                ),
            )
        }

        // Also capture standalone valid VKNs only if they don't look like Turkish phone numbers (5xx...)
        for (match in STANDALONE_TEN_DIGITS_REGEX.findAll(text)) {
            val span = match.range
            if (occupied.any { spansOverlap(it, span) } ||
                ibanSpans.any { spansOverlap(it, span) } ||
                tcknSpans.any { spansOverlap(it, span) }
            ) continue
            val candidate = match.groupValues[1]
            if (candidate.startsWith("5")) continue // likely mobile phone without leading 0
            if (!TurkishValidators.isValidVkn(candidate)) continue
            val ctxWindow = TextNormalizer.foldTurkishForMatching(
                text.substring((span.first - 25).coerceAtLeast(0), (span.last + 15).coerceAtMost(text.length)),
            )
            if (ctxWindow.contains("tel") || ctxWindow.contains("faks") || ctxWindow.contains("abone") || ctxWindow.contains("sayac")) {
                continue
            }
            occupied.add(span)
            results.add(
                Field(
                    value = candidate,
                    rawText = candidate,
                    snippet = TextNormalizer.extractSnippet(text, span),
                    span = span,
                    confidence = 0.75f,
                ),
            )
        }

        return results.sortedBy { it.span.first }
    }

    fun extractCaseNumbers(text: String): List<Field<String>> {
        val results = mutableListOf<Field<String>>()
        val occupied = mutableListOf<IntRange>()

        fun addMatch(match: MatchResult, displayValue: String, confidence: Float) {
            if (occupied.any { spansOverlap(it, match.range) }) return
            occupied.add(match.range)
            results.add(
                Field(
                    value = displayValue.replace(Regex("\\s+"), " ").trim(),
                    rawText = match.value.trim(),
                    snippet = TextNormalizer.extractSnippet(text, match.range),
                    span = match.range,
                    confidence = confidence,
                ),
            )
        }

        for (match in CASE_NO_AFTER_REGEX.findAll(text)) {
            addMatch(match, match.value, 0.98f)
        }
        for (match in CASE_NO_BEFORE_REGEX.findAll(text)) {
            val num = match.groupValues[1].replace(" ", "")
            addMatch(match, "$num Esas", 0.92f)
        }

        return results.sortedBy { it.span.first }
    }

    fun extractInstitution(text: String): Field<String>? {
        for (pattern in INSTITUTION_PATTERNS) {
            val match = pattern.find(text) ?: continue
            val cleaned = match.value
                .replace(Regex("^T\\.?C\\.?\\s*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s+"), " ")
                .trim()
                .trimEnd(',', '.', ':', ';')
            if (cleaned.length < 4) continue
            return Field(
                value = cleaned,
                rawText = match.value.trim(),
                snippet = TextNormalizer.extractSnippet(text, match.range),
                span = match.range,
                confidence = 0.90f,
            )
        }
        return null
    }

    fun extractDurations(text: String): List<Field<ExtractedDuration>> {
        val results = mutableListOf<Field<ExtractedDuration>>()
        for (match in DURATION_REGEX.findAll(text)) {
            val amountRaw = TextNormalizer.foldTurkishForMatching(match.groupValues[1]).replace(Regex("\\s+"), " ")
            val amount = amountRaw.toIntOrNull() ?: WORD_NUMBER_MAP[amountRaw] ?: continue
            val unitKey = TextNormalizer.foldTurkishForMatching(match.groupValues[2])
            val unit = when (unitKey) {
                "saat" -> ExtractedDurationUnit.HOURS
                "gun" -> ExtractedDurationUnit.DAYS
                "hafta" -> ExtractedDurationUnit.WEEKS
                "ay" -> ExtractedDurationUnit.MONTHS
                else -> continue
            }
            results.add(
                Field(
                    value = ExtractedDuration(amount = amount, unit = unit),
                    rawText = match.value.trim(),
                    snippet = TextNormalizer.extractSnippet(text, match.range),
                    span = match.range,
                    confidence = 0.95f,
                ),
            )
        }
        return results
    }

    private fun selectPrimaryAmount(text: String, amounts: List<Field<MoneyAmount>>): Field<MoneyAmount>? {
        if (amounts.isEmpty()) return null
        if (amounts.size == 1) return amounts.first()

        val prioritized = amounts.filter { field ->
            val windowStart = (field.span.first - 45).coerceAtLeast(0)
            val context = TextNormalizer.foldTurkishForMatching(text.substring(windowStart, field.span.first))
            PRIMARY_AMOUNT_HINTS.any { context.contains(it) }
        }
        return (prioritized.ifEmpty { amounts }).maxByOrNull { it.value.kurus }
    }

    private fun selectDueDate(text: String, dates: List<Field<LocalDate>>): Field<LocalDate>? {
        if (dates.isEmpty()) return null
        return dates.firstOrNull { field ->
            val windowStart = (field.span.first - 35).coerceAtLeast(0)
            val context = TextNormalizer.foldTurkishForMatching(text.substring(windowStart, field.span.first))
            DUE_DATE_HINTS.any { context.contains(it) }
        }
    }

    private fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate? {
        if (year !in 1990..2100 || month !in 1..12 || day !in 1..31) return null
        return try {
            LocalDate(year = year, month = month, day = day)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun spansOverlap(a: IntRange, b: IntRange): Boolean =
        a.first <= b.last && b.first <= a.last
}
