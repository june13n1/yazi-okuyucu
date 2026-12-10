package org.yaziokuyucu.app.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.YaziOkuyucuApp
import java.io.File
import java.io.IOException

/**
 * Prepares Android `Intent.ACTION_SEND` payloads for sharing document summaries and optional
 * EXIF/location-stripped photos via `FileProvider` (Decision 1).
 */
object ShareHelper {
    private const val SHARE_SUBDIR = "share"
    private const val CLEAN_SHARE_FILE = "belge.jpg"

    /**
     * Re-encodes [sourceImage] to a clean JPEG under `cacheDir/session/share/belge.jpg`,
     * applying orientation into pixels so all EXIF, GPS, device, and timestamp metadata are removed.
     */
    suspend fun createExifStrippedCopy(context: Context, sourceImage: File): Uri =
        withContext(Dispatchers.IO) {
            val orientation = runCatching {
                ExifInterface(sourceImage.absolutePath)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val decoded = BitmapFactory.decodeFile(sourceImage.absolutePath)
                ?: throw IOException("Could not decode session image")

            val oriented = applyOrientation(decoded, orientation)
            if (oriented !== decoded) {
                decoded.recycle()
            }

            val shareDir = File(File(context.cacheDir, YaziOkuyucuApp.SESSION_CACHE_DIR), SHARE_SUBDIR)
            if (!shareDir.exists() && !shareDir.mkdirs()) {
                oriented.recycle()
                throw IOException("Could not create share cache directory")
            }

            val outputFile = File(shareDir, CLEAN_SHARE_FILE)
            try {
                outputFile.outputStream().use { out ->
                    if (!oriented.compress(Bitmap.CompressFormat.JPEG, 90, out)) {
                        throw IOException("Failed to write stripped JPEG")
                    }
                }
            } finally {
                oriented.recycle()
            }

            // Defense-in-depth: ensure no residual GPS or sensitive EXIF tags exist.
            scrubExifTags(outputFile)

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outputFile,
            )
        }

    fun buildShareChooserIntent(
        context: Context,
        messageText: String,
        strippedImageUri: Uri?,
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, messageText)
            if (strippedImageUri != null) {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, strippedImageUri)
                clipData = ClipData.newRawUri(null, strippedImageUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
        }
        return Intent.createChooser(sendIntent, context.getString(R.string.share_chooser_title))
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scrubExifTags(file: File) {
        runCatching {
            val exif = ExifInterface(file.absolutePath)
            val tagsToClear = listOf(
                ExifInterface.TAG_GPS_LATITUDE,
                ExifInterface.TAG_GPS_LATITUDE_REF,
                ExifInterface.TAG_GPS_LONGITUDE,
                ExifInterface.TAG_GPS_LONGITUDE_REF,
                ExifInterface.TAG_GPS_ALTITUDE,
                ExifInterface.TAG_GPS_ALTITUDE_REF,
                ExifInterface.TAG_GPS_TIMESTAMP,
                ExifInterface.TAG_GPS_DATESTAMP,
                ExifInterface.TAG_DATETIME,
                ExifInterface.TAG_DATETIME_ORIGINAL,
                ExifInterface.TAG_DATETIME_DIGITIZED,
                ExifInterface.TAG_MAKE,
                ExifInterface.TAG_MODEL,
                ExifInterface.TAG_SOFTWARE,
                ExifInterface.TAG_USER_COMMENT,
            )
            for (tag in tagsToClear) {
                exif.setAttribute(tag, null)
            }
            exif.saveAttributes()
        }
    }
}
