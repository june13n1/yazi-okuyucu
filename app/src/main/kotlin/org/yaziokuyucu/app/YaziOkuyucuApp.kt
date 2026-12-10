package org.yaziokuyucu.app

import android.app.Application
import java.io.File

class YaziOkuyucuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        clearSessionCache()
    }

    fun clearSessionCache() {
        val sessionDir = File(cacheDir, SESSION_CACHE_DIR)
        if (sessionDir.exists()) {
            sessionDir.deleteRecursively()
        }
    }

    companion object {
        const val SESSION_CACHE_DIR = "session"
    }
}
