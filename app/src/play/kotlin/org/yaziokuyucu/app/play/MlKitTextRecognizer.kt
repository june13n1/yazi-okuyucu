package org.yaziokuyucu.app.play

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.yaziokuyucu.app.ocr.TextRecognitionResult
import org.yaziokuyucu.app.ocr.TextRecognizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * `play` flavor on-device OCR backed by bundled ML Kit Text Recognition v2 (Latin script).
 *
 * For dense, tall full-page scans, ML Kit's internal downscaling can blur small Turkish
 * diacritics (ğ, ş, ç, ı, İ, ö, ü) or drop tightly packed lines. To preserve full-page
 * accuracy on 2-4 GB RAM devices:
 * 1. Decodes the image with EXIF orientation applied and gentle grayscale contrast boost.
 * 2. Splits tall pages into overlapping horizontal strips so ML Kit sees ~2x effective
 *    pixel resolution per character, then merges and deduplicates lines in top-to-bottom order.
 */
class MlKitTextRecognizer(
    private val context: Context,
) : TextRecognizer {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private data class PositionedLine(
        val text: String,
        val top: Int,
        val bottom: Int,
        val left: Int,
    ) {
        val centerY: Int get() = (top + bottom) / 2
        val height: Int get() = max(1, bottom - top)
    }

    override suspend fun recognize(imageUri: Uri): TextRecognitionResult =
        withContext(Dispatchers.Default) {
            try {
                val oriented = loadOrientedBitmap(imageUri)
                if (oriented == null) {
                    val fallbackImage = InputImage.fromFilePath(context, imageUri)
                    val visionText = recognizer.process(fallbackImage).await()
                    return@withContext TextRecognitionResult.Success(extractOrderedText(visionText, 0))
                }

                val enhanced = enhanceForOcr(oriented)
                if (enhanced !== oriented) oriented.recycle()

                val text = try {
                    recognizeWithAdaptiveTiling(enhanced)
                } finally {
                    enhanced.recycle()
                }
                TextRecognitionResult.Success(text)
            } catch (t: Throwable) {
                TextRecognitionResult.Error(t)
            }
        }

    private suspend fun recognizeWithAdaptiveTiling(bitmap: Bitmap): String {
        val stripCount = when {
            bitmap.height >= 2600 && bitmap.height > bitmap.width * 1.15f -> 3
            bitmap.height >= 1400 && bitmap.height > bitmap.width * 1.10f -> 2
            else -> 1
        }

        if (stripCount == 1) {
            val visionText = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            return extractOrderedText(visionText, 0)
        }

        val overlapPx = (bitmap.height * OVERLAP_RATIO).toInt().coerceAtLeast(120)
        val baseSliceHeight = bitmap.height / stripCount
        val allLines = mutableListOf<PositionedLine>()

        for (i in 0 until stripCount) {
            val top = max(0, i * baseSliceHeight - if (i > 0) overlapPx / 2 else 0)
            val bottom = if (i == stripCount - 1) {
                bitmap.height
            } else {
                min(bitmap.height, (i + 1) * baseSliceHeight + overlapPx / 2)
            }
            val sliceHeight = bottom - top
            if (sliceHeight <= 0) continue

            val strip = Bitmap.createBitmap(bitmap, 0, top, bitmap.width, sliceHeight)
            try {
                val visionText = recognizer.process(InputImage.fromBitmap(strip, 0)).await()
                allLines.addAll(collectLines(visionText, offsetY = top))
            } finally {
                strip.recycle()
            }
        }

        if (allLines.isEmpty()) {
            val visionText = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            return extractOrderedText(visionText, 0)
        }

        val merged = deduplicateAndSortLines(allLines)
        return formatLinesWithParagraphs(merged)
    }

    private fun extractOrderedText(visionText: Text, offsetY: Int): String {
        val lines = collectLines(visionText, offsetY)
        if (lines.isEmpty()) return visionText.text
        return formatLinesWithParagraphs(deduplicateAndSortLines(lines))
    }

    private fun collectLines(visionText: Text, offsetY: Int): List<PositionedLine> {
        val out = mutableListOf<PositionedLine>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val cleaned = line.text.trim()
                if (cleaned.isEmpty()) continue
                val box = line.boundingBox
                val top = (box?.top ?: 0) + offsetY
                val bottom = (box?.bottom ?: (top + 24)) + offsetY
                val left = box?.left ?: 0
                out.add(PositionedLine(cleaned, top, bottom, left))
            }
        }
        return out
    }

    private fun deduplicateAndSortLines(lines: List<PositionedLine>): List<PositionedLine> {
        val sorted = lines.sortedWith(compareBy<PositionedLine> { it.top }.thenBy { it.left })
        val kept = mutableListOf<PositionedLine>()

        for (candidate in sorted) {
            val dupIndex = kept.indexOfLast { existing ->
                val maxH = max(existing.height, candidate.height)
                val closeVertically = abs(existing.centerY - candidate.centerY) <= (maxH * 0.7f)
                val closeHorizontally = abs(existing.left - candidate.left) <= max(120, maxH * 4)
                closeVertically && closeHorizontally && areLikelySameLine(existing.text, candidate.text)
            }

            if (dupIndex == -1) {
                kept.add(candidate)
            } else {
                // Keep the version with more characters / Turkish diacritics when overlap duplicates occur.
                val existing = kept[dupIndex]
                if (lineQualityScore(candidate.text) > lineQualityScore(existing.text)) {
                    kept[dupIndex] = candidate
                }
            }
        }
        return kept
    }

    private fun areLikelySameLine(a: String, b: String): Boolean {
        val na = normalizeForOverlap(a)
        val nb = normalizeForOverlap(b)
        if (na == nb) return true
        if (na.length >= 6 && nb.length >= 6 && (na.contains(nb) || nb.contains(na))) return true
        val shorter = min(na.length, nb.length)
        if (shorter < 4) return false
        val matches = na.zip(nb).count { (ca, cb) -> ca == cb }
        return matches.toFloat() / max(na.length, nb.length) >= 0.65f
    }

    private fun normalizeForOverlap(s: String): String =
        s.lowercase()
            .replace('ç', 'c')
            .replace('ğ', 'g')
            .replace('ı', 'i')
            .replace('ö', 'o')
            .replace('ş', 's')
            .replace('ü', 'u')
            .replace(Regex("[^a-z0-9]"), "")

    private fun lineQualityScore(s: String): Int {
        val turkishBonus = s.count { it in TURKISH_DIACRITIC_CHARS } * 3
        return s.length + turkishBonus
    }

    private fun formatLinesWithParagraphs(lines: List<PositionedLine>): String {
        if (lines.isEmpty()) return ""
        val avgHeight = lines.map { it.height }.average().coerceAtLeast(16.0)
        val sb = StringBuilder()
        var prev: PositionedLine? = null

        for (line in lines) {
            if (prev != null) {
                val verticalGap = line.top - prev.bottom
                val sameRow = abs(line.centerY - prev.centerY) <= (min(line.height, prev.height) * 0.45f)
                when {
                    sameRow -> sb.append(' ')
                    verticalGap > avgHeight * 1.45 -> sb.append("\n\n")
                    else -> sb.append('\n')
                }
            }
            sb.append(line.text)
            prev = line
        }
        return sb.toString()
    }

    private fun loadOrientedBitmap(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val maxDim = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxDim / (sampleSize * 2) >= MAX_DECODE_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> return decoded
        }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    /**
     * Gentle grayscale + contrast boost improves recognition of fine Turkish diacritics
     * (ç, ğ, ı, İ, ö, ş, ü) without blowing out light strokes.
     */
    private fun enhanceForOcr(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val contrast = 1.25f
        val translate = (-0.5f * contrast + 0.5f) * 255f

        val grayMatrix = ColorMatrix().apply { setSaturation(0f) }
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        grayMatrix.postConcat(contrastMatrix)

        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(grayMatrix)
            isFilterBitmap = true
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    companion object {
        private const val MAX_DECODE_DIMENSION = 3200
        private const val OVERLAP_RATIO = 0.14f
        private val TURKISH_DIACRITIC_CHARS = setOf('ç', 'Ç', 'ğ', 'Ğ', 'ı', 'İ', 'ö', 'Ö', 'ş', 'Ş', 'ü', 'Ü')
    }
}
