package org.yaziokuyucu.app.capture

import android.net.Uri

sealed interface DocumentCaptureResult {
    data class Success(val imageUri: Uri) : DocumentCaptureResult
    data object Cancelled : DocumentCaptureResult
    data class Error(val cause: Throwable) : DocumentCaptureResult
}

/**
 * Platform/flavor-independent contract for capturing a single document page image.
 * The `play` flavor uses ML Kit Document Scanner; future `foss` flavors can swap in
 * a fully open-source camera/edge-detection pipeline.
 */
interface DocumentCapture {
    fun isSupported(): Boolean
}
