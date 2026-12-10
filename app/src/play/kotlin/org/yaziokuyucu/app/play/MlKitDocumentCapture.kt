package org.yaziokuyucu.app.play

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.SCANNER_MODE_FULL
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.tasks.await
import org.yaziokuyucu.app.capture.DocumentCapture
import org.yaziokuyucu.app.capture.DocumentCaptureResult

/**
 * `play` flavor document capture backed by ML Kit Document Scanner:
 * - Full-screen scanner mode (automatic capture enabled by default)
 * - Single page limit
 * - JPEG output format
 */
class MlKitDocumentCapture : DocumentCapture {
    private val options: GmsDocumentScannerOptions = GmsDocumentScannerOptions.Builder()
        .setScannerMode(SCANNER_MODE_FULL)
        .setPageLimit(1)
        .setGalleryImportAllowed(false)
        .setResultFormats(RESULT_FORMAT_JPEG)
        .build()

    private val client = GmsDocumentScanning.getClient(options)

    override suspend fun createCaptureIntentSender(activity: Activity): Result<IntentSender> =
        runCatching {
            client.getStartScanIntent(activity).await()
        }

    override fun parseActivityResult(resultCode: Int, data: Intent?): DocumentCaptureResult {
        if (resultCode == Activity.RESULT_CANCELED) {
            return DocumentCaptureResult.Cancelled
        }
        if (resultCode != Activity.RESULT_OK) {
            return DocumentCaptureResult.Error(IllegalStateException("Scanner exited with code $resultCode"))
        }
        val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(data)
            ?: return DocumentCaptureResult.Error(IllegalStateException("Missing scan result payload"))
        val imageUri = scanResult.pages?.firstOrNull()?.imageUri
            ?: return DocumentCaptureResult.Error(IllegalStateException("No scanned page returned"))
        return DocumentCaptureResult.Success(imageUri)
    }
}
