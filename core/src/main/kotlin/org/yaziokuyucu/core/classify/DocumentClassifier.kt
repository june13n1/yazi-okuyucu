package org.yaziokuyucu.core.classify

import org.yaziokuyucu.core.normalize.TextNormalizer

object DocumentClassifier {
    private data class Signal(val id: String, val pattern: Regex, val weight: Int)

    private val KAMBIYO_SIGNALS = listOf(
        Signal("kambiyo_mahsus", Regex("kambiyo\\s+senet(?:lerine|ine)\\s+mahsus"), 8),
        Signal("kambiyo_senedi", Regex("kambiyo\\s+senedi|kambiyo\\s+takib"), 6),
        Signal("ornek_10", Regex("ornek\\s*(?:no\\.?\\s*:?\\s*)?10\\b"), 6),
        Signal("iik_168", Regex("iik\\s*(?:m\\.?|md\\.?|madde)?\\s*168\\b|168\\s*(?:inci|\\.\\s*madde)"), 6),
        Signal("senet_bono_cek", Regex("\\b(?:bono|cek|police)\\b.*(?:odeme\\s+emri|icra\\s+mahkemesi)"), 4),
        Signal("icra_mahkemesi_5_gun", Regex("5\\s*(?:\\(bes\\)\\s*)?gun.*icra\\s+mahkemesi|icra\\s+mahkemesi.*5\\s*(?:\\(bes\\)\\s*)?gun"), 5),
        Signal("imza_itirazi", Regex("imzaya\\s+itiraz|borca\\s+ve\\s+imzaya"), 4),
    )

    private val AMME_SIGNALS = listOf(
        Signal("kanun_6183", Regex("\\b6183\\b"), 8),
        Signal("amme_alacaklari", Regex("amme\\s+alacak(?:lari|larinin)"), 8),
        Signal("mal_bildirimi_15", Regex("15\\s*(?:\\(on\\s*bes\\)\\s*)?gun.*mal\\s+bildirimi|mal\\s+bildirimi.*15\\s*gun"), 5),
        Signal("vergi_odeme_emri", Regex("vergi\\s+dairesi.*odeme\\s+emri|odeme\\s+emri.*vergi\\s+dairesi"), 6),
        Signal("sgk_odeme_emri", Regex("(?:sgk|sosyal\\s+guvenlik).*odeme\\s+emri|odeme\\s+emri.*(?:sgk|sosyal\\s+guvenlik)"), 6),
        Signal("belediye_odeme_emri", Regex("belediye.*odeme\\s+emri|odeme\\s+emri.*belediye"), 6),
        Signal("vergi_borcu", Regex("vergi\\s+borc|gelir\\s+idaresi|vergi\\s+ziyai|gecikme\\s+zammi"), 3),
        Signal("prim_borcu", Regex("prim\\s+borc|sosyal\\s+guvenlik\\s+merkezi|bag-?kur"), 3),
        Signal("emlak_vergisi", Regex("emlak\\s+vergisi|cevre\\s+temizlik\\s+vergisi"), 3),
        Signal("odeme_emri_generic", Regex("odeme\\s+emri"), 2),
    )

    private val ICRA_SIGNALS = listOf(
        Signal("ilamsiz_odeme_emri", Regex("ilamsiz\\s+takiplerde\\s+odeme\\s+emri"), 8),
        Signal("ornek_7", Regex("ornek\\s*(?:no\\.?\\s*:?\\s*)?7\\b"), 6),
        Signal("icra_dairesi", Regex("icra\\s+(?:dairesi|mudurlugu)"), 4),
        Signal("odeme_emri", Regex("odeme\\s+emri"), 4),
        Signal("icra_takibi", Regex("icra\\s+takib"), 3),
        Signal("iik_60_62", Regex("iik\\s*(?:m\\.?|md\\.?|madde)?\\s*(?:60|62)\\b"), 5),
        Signal("yedi_gun_itiraz", Regex("7\\s*(?:\\(yedi\\)\\s*)?gun\\s+icinde.*(?:ode|itiraz)"), 4),
        Signal("alacakli_borclu", Regex("alacakli[\\s\\S]{0,300}borclu"), 2),
        Signal("haciz_uyarisi", Regex("haciz|icra\\s+dosya"), 2),
    )

    private val TRAFIK_SIGNALS = listOf(
        Signal("trafik_idari_para_cezasi", Regex("trafik\\s+idari\\s+para\\s+cezasi"), 9),
        Signal("ktk_2918", Regex("karayollari\\s+trafik\\s+kanunu|\\b2918\\s*sayili|\\bktk\\b"), 7),
        Signal("trafik_cezasi", Regex("trafik\\s+cezasi|trafik\\s+tutanagi|ceza\\s+karar\\s+tutanagi"), 6),
        Signal("indirim_25", Regex("%\\s*25\\s+indirim|yuzde\\s+25\\s+indirim|dortte\\s+uc"), 4),
        Signal("plaka_ihlal", Regex("\\bplaka\\b.*(?:ihlal|hiz|kirmizi\\s+isik|eds|radar|park|emniyet\\s+kemeri)|(?:hiz\\s+ihlali|kirmizi\\s+isik|eds|radar)"), 4),
        Signal("sulh_ceza", Regex("sulh\\s+ceza\\s+hakimligi"), 3),
        Signal("egm_trafik", Regex("trafik\\s+denetleme|emniyet\\s+genel\\s+mudurlugu"), 3),
    )

    private val DAVA_DILEKCESI_SIGNALS = listOf(
        Signal("dava_dilekcesi", Regex("dava\\s+dilekcesi"), 7),
        Signal("cevap_dilekcesi", Regex("cevap\\s+dilekcesi"), 7),
        Signal("iki_hafta_cevap", Regex("(?:iki|2)\\s+hafta\\s+icinde\\s+cevap|cevap\\s+suresi(?:nin)?\\s*(?:iki|2)\\s+hafta"), 7),
        Signal("hmk_127", Regex("hmk\\s*(?:m\\.?|md\\.?|madde)?\\s*127\\b|6100\\s*sayili.*127"), 7),
        Signal("davaci_davali", Regex("davaci[\\s\\S]{0,300}davali"), 3),
        Signal("mahkemesi", Regex("mahkemesi"), 2),
    )

    private val MAHKEME_DIGER_SIGNALS = listOf(
        Signal("mahkeme_adi", Regex("(?:asliye|sulh|aile|is|idare|tuketici|ticaret|agir\\s+ceza)\\s+(?:hukuk|ceza)?\\s*mahkemesi"), 5),
        Signal("durusma_davetiye", Regex("durusma\\s+(?:gunu|davetiyesi|tarihi|saati)|tensip\\s+zapti"), 5),
        Signal("gerekceli_karar", Regex("gerekceli\\s+karar|hukum\\s+kurulmustur|karar\\s+no"), 5),
        Signal("tebligat_mahkeme", Regex("mahkeme(?:si|miz).*teblig|esas\\s+no.*karar\\s+no"), 4),
        Signal("davaci_davali", Regex("davaci[\\s\\S]{0,300}davali|sanik|musteki"), 2),
    )

    private val FATURA_SIGNALS = listOf(
        Signal("son_odeme_tarihi", Regex("son\\s+odeme\\s+tarihi"), 6),
        Signal("fatura_baslik", Regex("(?:elektrik|su|dogal\\s*gaz|internet|telefon|gsm|e-?arsiv)?\\s*fatura(?:si)?\\b"), 5),
        Signal("abone_sozlesme", Regex("abone\\s+no|sozlesme\\s+hesap\\s+no|tesisat\\s+no|musteri\\s+no"), 4),
        Signal("tuketim_birimi", Regex("\\bkwh\\b|\\bm3\\b|tuketim\\s+bedeli|ilk\\s+endeks|son\\s+endeks|sayac\\s+no"), 5),
        Signal("odenecek_tutar", Regex("odenecek\\s+tutar|fatura\\s+tutari|donem\\s+borcu"), 3),
        Signal("kdv_dagitim", Regex("\\bkdv\\b|dagitim\\s+bedeli|enerji\\s+fonu"), 2),
    )

    private val ILAC_SIGNALS = listOf(
        Signal("kullanma_talimati", Regex("kullanma\\s+talimati|prospektus"), 8),
        Signal("etkin_madde", Regex("etkin\\s+madde|yardimci\\s+maddeler"), 6),
        Signal("yan_etkiler", Regex("olasi\\s+yan\\s+etkiler|yan\\s+etkiler"), 5),
        Signal("kullanim_sekli", Regex("agiz\\s+yoluyla|gunde\\s+(?:bir|iki|uc|1|2|3)\\s*(?:kez|defa|tablet|olcek)|tok\\s+karnina|ac\\s+karnina"), 5),
        Signal("ilac_formu", Regex("\\b(?:film\\s+kapli\\s+)?tablet\\b|\\bkapsul\\b|\\bsurup\\b|\\bmerhem\\b|\\bdamla\\b"), 3),
        Signal("eczaci_hekim", Regex("doktorunuza\\s+veya\\s+eczaciniza|cocuklarin\\s+goremeyecegi|oda\\s+sicakliginda"), 4),
        Signal("doz_birimi", Regex("\\b\\d+\\s*(?:mg|mcg|ml)\\b"), 2),
    )

    private const val MIN_CLASSIFICATION_SCORE = 4

    fun classify(rawText: String): ClassificationResult {
        val normalized = TextNormalizer.normalize(rawText)
        if (normalized.isBlank()) {
            return ClassificationResult(DocumentType.BILINMEYEN, null, 0, 0f, emptyList())
        }

        val folded = TextNormalizer.foldTurkishForMatching(normalized)

        val candidates = listOf(
            score(DocumentType.KAMBIYO_ODEME_EMRI, folded, KAMBIYO_SIGNALS),
            score(DocumentType.AMME_ODEME_EMRI, folded, AMME_SIGNALS),
            score(DocumentType.ICRA_ODEME_EMRI, folded, ICRA_SIGNALS),
            score(DocumentType.TRAFIK_CEZASI, folded, TRAFIK_SIGNALS),
            score(DocumentType.DAVA_DILEKCESI, folded, DAVA_DILEKCESI_SIGNALS),
            score(DocumentType.MAHKEME_YAZISI_DIGER, folded, MAHKEME_DIGER_SIGNALS),
            score(DocumentType.FATURA, folded, FATURA_SIGNALS),
            score(DocumentType.ILAC_TALIMATI, folded, ILAC_SIGNALS),
        )

        // Priority adjustments for closely related subtypes:
        // 1. Kambiyo signals explicitly override generic İcra Ödeme Emri.
        val kambiyo = candidates.first { it.type == DocumentType.KAMBIYO_ODEME_EMRI }
        val icra = candidates.first { it.type == DocumentType.ICRA_ODEME_EMRI }
        val amme = candidates.first { it.type == DocumentType.AMME_ODEME_EMRI }
        val dava = candidates.first { it.type == DocumentType.DAVA_DILEKCESI }
        val mahkeme = candidates.first { it.type == DocumentType.MAHKEME_YAZISI_DIGER }

        val winner = when {
            kambiyo.score >= 6 && kambiyo.score >= icra.score - 2 && kambiyo.score >= amme.score -> kambiyo
            amme.score >= 8 && amme.score >= icra.score -> amme
            dava.score >= 7 && dava.score >= mahkeme.score - 2 &&
                dava.score >= icra.score && dava.score >= amme.score -> dava
            else -> candidates.maxBy { it.score }
        }

        if (winner.score < MIN_CLASSIFICATION_SCORE) {
            return ClassificationResult(
                type = DocumentType.BILINMEYEN,
                ammeSubType = null,
                score = winner.score,
                confidence = 0f,
                matchedSignals = winner.matchedSignals,
            )
        }

        val ammeSubType = if (winner.type == DocumentType.AMME_ODEME_EMRI) {
            detectAmmeSubType(folded)
        } else {
            null
        }

        val confidence = (winner.score.toFloat() / 12f).coerceIn(0.35f, 1.0f)
        return winner.copy(ammeSubType = ammeSubType, confidence = confidence)
    }

    private fun score(
        type: DocumentType,
        foldedText: String,
        signals: List<Signal>,
    ): ClassificationResult {
        var total = 0
        val matched = mutableListOf<String>()
        for (signal in signals) {
            if (signal.pattern.containsMatchIn(foldedText)) {
                total += signal.weight
                matched.add(signal.id)
            }
        }
        return ClassificationResult(
            type = type,
            ammeSubType = null,
            score = total,
            confidence = 0f,
            matchedSignals = matched,
        )
    }

    fun detectAmmeSubType(foldedText: String): AmmeSubType {
        val vergiScore = countMatches(
            foldedText,
            listOf("vergi dairesi", "gelir idaresi", "defterdarlik", "malmudurlugu", "vergi borc", "vergi ziyai"),
        )
        val sgkScore = countMatches(
            foldedText,
            listOf("sosyal guvenlik kurumu", "sosyal guvenlik merkezi", "sgk", "prim borc", "bag-kur", "bagkur", "gss"),
        )
        val belediyeScore = countMatches(
            foldedText,
            listOf("belediyesi", "belediye baskanligi", "emlak vergisi", "cevre temizlik", "ilan ve reklam vergisi"),
        )

        val maxScore = maxOf(vergiScore, sgkScore, belediyeScore)
        if (maxScore == 0) return AmmeSubType.BILINMEYEN
        return when (maxScore) {
            sgkScore -> AmmeSubType.SGK
            belediyeScore -> AmmeSubType.BELEDIYE
            else -> AmmeSubType.VERGI_DAIRESI
        }
    }

    private fun countMatches(text: String, keywords: List<String>): Int =
        keywords.count { text.contains(it) }
}
