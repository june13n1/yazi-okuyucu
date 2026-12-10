package org.yaziokuyucu.app.play

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.yaziokuyucu.app.ocr.TextRecognitionResult
import org.yaziokuyucu.app.ocr.TextRecognizer

/**
 * `play` flavor on-device OCR backed by bundled ML Kit Text Recognition v2 (Latin script,
 * which includes full Turkish alphabet support).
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
                TextRecognitionResult.Success(visionText.text)
            } catch (t: Throwable) {
                TextRecognitionResult.Error(t)
            }
        }
}
