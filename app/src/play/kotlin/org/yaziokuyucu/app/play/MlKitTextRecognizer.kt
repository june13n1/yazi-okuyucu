package org.yaziokuyucu.app.play

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.yaziokuyucu.app.ocr.TextRecognitionResult
import org.yaziokuyucu.app.ocr.TextRecognizer

/**
 * `play` flavor on-device OCR backed by bundled ML Kit Text Recognition v2 (Latin script,
 * with Turkish support). Preserves ML Kit's paragraph/column `textBlocks` grouping so
 * multi-column layouts and dense pages never interleave or suffer strip-cut artifacts.
 */
class MlKitTextRecognizer(
    private val context: Context,
) : TextRecognizer {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun recognize(imageUri: Uri): TextRecognitionResult =
        withContext(Dispatchers.Default) {
            try {
                val image = InputImage.fromFilePath(context, imageUri)
                val visionText = recognizer.process(image).await()
                TextRecognitionResult.Success(extractBlocksText(visionText))
            } catch (t: Throwable) {
                TextRecognitionResult.Error(t)
            }
        }

    private fun extractBlocksText(visionText: Text): String {
        val blocks = visionText.textBlocks
        if (blocks.isEmpty()) return visionText.text
        return blocks
            .map { block ->
                block.lines
                    .map { it.text.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
    }
}
