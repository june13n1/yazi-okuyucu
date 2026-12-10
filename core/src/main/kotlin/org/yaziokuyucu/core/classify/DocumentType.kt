package org.yaziokuyucu.core.classify

enum class DocumentType {
    ICRA_ODEME_EMRI,
    KAMBIYO_ODEME_EMRI,
    AMME_ODEME_EMRI,
    TRAFIK_CEZASI,
    FATURA,
    DAVA_DILEKCESI,
    MAHKEME_YAZISI_DIGER,
    ILAC_TALIMATI,
    BILINMEYEN,
}

enum class AmmeSubType {
    VERGI_DAIRESI,
    SGK,
    BELEDIYE,
    BILINMEYEN,
}

data class ClassificationResult(
    val type: DocumentType,
    val ammeSubType: AmmeSubType? = null,
    val score: Int,
    val confidence: Float,
    val matchedSignals: List<String>,
)
