package org.yaziokuyucu.app.capture

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri

sealed interface DocumentCaptureResult {
    data class Success(val imageUri: Uri) : DocumentCaptureResult
    data object Cancelled : DocumentCaptureResult
    data class Error(val cause: Throwable) : DocumentCaptureResult
}

/**
 * Flavor-independent contract for capturing a single document page image.
 * The `play` flavor uses ML Kit Document Scanner; future `foss` flavors can swap in
 * a fully open-source camera/edge-detection pipeline.
 */
interface DocumentCapture {
    suspend fun createCaptureIntentSender(activity: Activity): Result<IntentSender>
    fun parseActivityResult(resultCode: Int, data: Intent?): DocumentCaptureResult
}
