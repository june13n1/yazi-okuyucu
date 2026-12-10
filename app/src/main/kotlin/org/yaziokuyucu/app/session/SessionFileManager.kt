package org.yaziokuyucu.app.session

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.yaziokuyucu.app.YaziOkuyucuApp
import java.io.File
import java.io.IOException

/**
 * Manages the ephemeral `cacheDir/session/` folder per Decision 1.
 * No document image is ever persisted outside this folder, and it is wiped on:
 * - Application launch (`YaziOkuyucuApp.onCreate`)
 * - Starting a new scan
 * - Returning to the Home screen
 */
class SessionFileManager(private val context: Context) {
    private val sessionDir: File
        get() = File(context.cacheDir, YaziOkuyucuApp.SESSION_CACHE_DIR)

    fun clearSession() {
        val dir = sessionDir
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    suspend fun copyToSession(sourceUri: Uri): Uri = withContext(Dispatchers.IO) {
        clearSession()
        val dir = sessionDir
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("Could not create session cache directory")
        }
        val destFile = File(dir, CURRENT_IMAGE_NAME)
        val input = context.contentResolver.openInputStream(sourceUri)
            ?: throw IOException("Unable to read scanned document URI")
        input.use { stream ->
            destFile.outputStream().use { out ->
                stream.copyTo(out)
            }
        }
        Uri.fromFile(destFile)
    }

    fun currentSessionImageFile(): File? {
        val file = File(sessionDir, CURRENT_IMAGE_NAME)
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    companion object {
        private const val CURRENT_IMAGE_NAME = "current_document.jpg"
    }
}
