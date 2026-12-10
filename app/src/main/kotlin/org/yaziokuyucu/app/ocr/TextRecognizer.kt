package org.yaziokuyucu.app.ocr

import android.net.Uri

sealed interface TextRecognitionResult {
    data class Success(val rawText: String) : TextRecognitionResult
    data class Error(val cause: Throwable) : TextRecognitionResult
}

/**
 * Flavor-independent contract for on-device OCR.
 * The `play` flavor uses bundled ML Kit Text Recognition v2 (Latin);
 * future `foss` flavors can swap in Tesseract or PaddleOCR.
 */
interface TextRecognizer {
    suspend fun recognize(imageUri: Uri): TextRecognitionResult
}
