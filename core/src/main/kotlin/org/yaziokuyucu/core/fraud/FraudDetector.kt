package org.yaziokuyucu.core.fraud

import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.extract.ExtractedDocument
import org.yaziokuyucu.core.normalize.TextNormalizer

sealed interface FraudReason {
    val weight: Int

    data class PersonalIbanOrRecipient(val matchedSnippet: String) : FraudReason {
        override val weight: Int = 40
    }

    data class UrgencyPressure(
        val matchedPhrase: String,
        val expectedStatutoryDays: Int?,
    ) : FraudReason {
        override val weight: Int = 30
    }

    data object MissingEnforcementOfficeOrCaseNo : FraudReason {
        override val weight: Int = 25
    }

    data class ThreatLanguage(val matchedPhrase: String) : FraudReason {
        override val weight: Int = 35
    }

    data class NonGovOrShortUrl(val url: String) : FraudReason {
        override val weight: Int = 30
    }

    data class MobilePhoneCallToAction(val phone: String) : FraudReason {
        override val weight: Int = 25
    }
}

data class FraudReport(
    val score: Int,
    val threshold: Int = DEFAULT_SUSPICIOUS_THRESHOLD,
    val reasons: List<FraudReason>,
) {
    val isSuspicious: Boolean get() = score >= threshold

    companion object {
        const val DEFAULT_SUSPICIOUS_THRESHOLD = 50
    }
}

object FraudDetector {
    private val PAYMENT_DEMAND_KEYWORDS = Regex(
        """odeme\s+emri|icra\s+takib|icra\s+dosya|haciz|borcunuz|odeme\s+talebi|takip\s+dosya""",
    )

    private val OFFICIAL_RECIPIENT_HINTS = listOf(
        "icra dairesi", "icra mudurlugu", "vergi dairesi", "malmudurlugu", "defterdarlik",
        "maliye", "hazine", "sgk", "sosyal guvenlik", "belediye", "mahkeme", "vezne",
        "bakanligi", "cumhuriyet bassavciligi", "gelir idaresi",
    )

    private val PERSONAL_RECIPIENT_REGEX = Regex(
        """(?i)(?:alıcı|hesap\s+sahibi|ödenecek\s+kişi|adına)\s*[:.]?\s*([^\n]{3,60})""",
    )

    private val URGENCY_REGEX = Regex(
        """(?i)\b(24\s*saat(?:\s+içinde)?|derhal|bugün\s+içinde|aynı\s+gün\s+içinde|hemen\s+öde(?:yin|yiniz|meniz)?)\b""",
    )

    private val THREAT_REGEX = Regex(
        """(?i)\b(hapis(?:\s+cezası)?|tutuklama|tutuklan\p{L}*|cezaevi|dosyanızı\s+kapatmak\s+için\s+indirimli(?:\s+ödeme)?|indirimli\s+kapatma|yakalama\s+kararı|evinize\s+polis)\b""",
    )

    private val URL_REGEX = Regex(
        """(?i)\b((?:https?://|www\.)[^\s,;<>()]+|\b(?:bit\.ly|tinyurl\.com|t\.co|goo\.gl|rb\.gy|cutt\.ly|is\.gd|shorturl\.at)/[^\s,;<>()]+)""",
    )

    private val SHORTENER_DOMAINS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "rb.gy", "cutt.ly", "is.gd", "shorturl.at", "ow.ly",
    )

    private val MOBILE_PHONE_REGEX = Regex("""(?<!\d)(0?5\d{2}[\s.-]?\d{3}[\s.-]?\d{2}[\s.-]?\d{2})(?!\d)""")

    private val CALL_CTA_HINTS = listOf(
        "bilgi icin", "arayin", "arayiniz", "ulasin", "ulasiniz", "iletisim", "whatsapp", "detay", "odeme icin", "hatti",
    )

    private val ENFORCEMENT_OFFICE_REGEX = Regex(
        """icra\s+(?:dairesi|mudurlugu)|vergi\s+dairesi|sosyal\s+guvenlik|belediye""",
    )

    fun evaluate(
        documentType: DocumentType,
        extracted: ExtractedDocument,
    ): FraudReport {
        val text = extracted.normalizedText
        if (text.isBlank()) {
            return FraudReport(score = 0, reasons = emptyList())
        }

        val folded = TextNormalizer.foldTurkishForMatching(text)
        val reasons = mutableListOf<FraudReason>()

        val isPaymentOrderLike = documentType in setOf(
            DocumentType.ICRA_ODEME_EMRI,
            DocumentType.KAMBIYO_ODEME_EMRI,
            DocumentType.AMME_ODEME_EMRI,
        ) || PAYMENT_DEMAND_KEYWORDS.containsMatchIn(folded)

        // 1. Personal IBAN or personal recipient ("alıcı: [kişi adı]") in payment order context
        if (isPaymentOrderLike) {
            detectPersonalIbanOrRecipient(text, extracted)?.let { reasons.add(it) }
        }

        // 2. Urgency pressure ("24 saat", "derhal", "bugün içinde")
        URGENCY_REGEX.find(text)?.let { match ->
            val expectedDays = when (documentType) {
                DocumentType.KAMBIYO_ODEME_EMRI -> 5
                DocumentType.AMME_ODEME_EMRI -> 15
                else -> 7
            }
            reasons.add(
                FraudReason.UrgencyPressure(
                    matchedPhrase = match.value.trim(),
                    expectedStatutoryDays = expectedDays,
                ),
            )
        }

        // 3. Missing enforcement office name or Esas case number on enforcement/payment demand letters
        if (isPaymentOrderLike && documentType != DocumentType.FATURA && documentType != DocumentType.ILAC_TALIMATI) {
            val hasOffice = ENFORCEMENT_OFFICE_REGEX.containsMatchIn(folded)
            val hasCaseNo = extracted.caseNumbers.isNotEmpty()
            if (!hasOffice || !hasCaseNo) {
                reasons.add(FraudReason.MissingEnforcementOfficeOrCaseNo)
            }
        }

        // 4. Threat language ("hapis", "tutuklama", "dosyanızı kapatmak için indirimli ödeme")
        THREAT_REGEX.find(text)?.let { match ->
            reasons.add(FraudReason.ThreatLanguage(matchedPhrase = match.value.trim()))
        }

        // 5. Non-.gov.tr URL or shortened link
        detectSuspiciousUrl(text, documentType)?.let { reasons.add(it) }

        // 6. Mobile phone number with call-to-action ("bilgi için arayın")
        if (documentType != DocumentType.FATURA && documentType != DocumentType.ILAC_TALIMATI) {
            detectMobilePhoneCta(text)?.let { reasons.add(it) }
        }

        val totalScore = reasons.sumOf { it.weight }
        return FraudReport(
            score = totalScore,
            reasons = reasons,
        )
    }

    private fun detectPersonalIbanOrRecipient(
        text: String,
        extracted: ExtractedDocument,
    ): FraudReason.PersonalIbanOrRecipient? {
        val recipientMatch = PERSONAL_RECIPIENT_REGEX.find(text)
        if (recipientMatch != null) {
            val recipientFolded = TextNormalizer.foldTurkishForMatching(recipientMatch.groupValues[1])
            val isOfficial = OFFICIAL_RECIPIENT_HINTS.any { recipientFolded.contains(it) }
            if (!isOfficial) {
                return FraudReason.PersonalIbanOrRecipient(
                    matchedSnippet = TextNormalizer.extractSnippet(text, recipientMatch.range),
                )
            }
        }

        for (ibanField in extracted.ibans) {
            val windowStart = (ibanField.span.first - 80).coerceAtLeast(0)
            val windowEnd = (ibanField.span.last + 80).coerceAtMost(text.length)
            val windowFolded = TextNormalizer.foldTurkishForMatching(text.substring(windowStart, windowEnd))
            val mentionsOfficialAccount = OFFICIAL_RECIPIENT_HINTS.any { windowFolded.contains(it) }
            if (!mentionsOfficialAccount) {
                return FraudReason.PersonalIbanOrRecipient(matchedSnippet = ibanField.snippet)
            }
        }

        return null
    }

    private fun detectSuspiciousUrl(
        text: String,
        documentType: DocumentType,
    ): FraudReason.NonGovOrShortUrl? {
        for (match in URL_REGEX.findAll(text)) {
            val url = match.value.trimEnd('.', ',', ';', ')', ']')
            val host = extractHost(url) ?: continue
            val isShortener = SHORTENER_DOMAINS.any { host == it || host.endsWith(".$it") }
            if (isShortener) {
                return FraudReason.NonGovOrShortUrl(url = url)
            }
            // Commercial invoices and medicine leaflets legitimately contain non-.gov.tr domains.
            if (documentType == DocumentType.FATURA || documentType == DocumentType.ILAC_TALIMATI) {
                continue
            }
            val isGovTr = host == "gov.tr" || host.endsWith(".gov.tr")
            if (!isGovTr) {
                return FraudReason.NonGovOrShortUrl(url = url)
            }
        }
        return null
    }

    private fun extractHost(url: String): String? {
        val stripped = url
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore(':')
        return stripped.ifBlank { null }
    }

    private fun detectMobilePhoneCta(text: String): FraudReason.MobilePhoneCallToAction? {
        for (match in MOBILE_PHONE_REGEX.findAll(text)) {
            val windowStart = (match.range.first - 60).coerceAtLeast(0)
            val windowEnd = (match.range.last + 60).coerceAtMost(text.length)
            val windowFolded = TextNormalizer.foldTurkishForMatching(text.substring(windowStart, windowEnd))
            if (CALL_CTA_HINTS.any { windowFolded.contains(it) }) {
                return FraudReason.MobilePhoneCallToAction(phone = match.value.trim())
            }
        }
        return null
    }
}
