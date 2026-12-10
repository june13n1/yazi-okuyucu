package org.yaziokuyucu.app.play

import android.content.Context
import org.yaziokuyucu.app.capture.DocumentCapture
import org.yaziokuyucu.app.ocr.TextRecognizer

/**
 * Flavor-specific service factory for `play`.
 * Future `foss` builds provide their own implementation of this factory without touching `:app` UI.
 */
object FlavorServices {
    fun createDocumentCapture(): DocumentCapture = MlKitDocumentCapture()
    fun createTextRecognizer(context: Context): TextRecognizer = MlKitTextRecognizer(context)
}
