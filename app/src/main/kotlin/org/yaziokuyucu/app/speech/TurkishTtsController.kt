package org.yaziokuyucu.app.speech

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class TtsAvailability {
    INITIALIZING,
    READY,
    MISSING_TURKISH_VOICE,
    ERROR,
}

enum class TtsPlaybackState {
    IDLE,
    SPEAKING,
    PAUSED,
}

data class TtsUiState(
    val availability: TtsAvailability = TtsAvailability.INITIALIZING,
    val playbackState: TtsPlaybackState = TtsPlaybackState.IDLE,
    val isSlowMode: Boolean = false,
)

/**
 * Manages Android [TextToSpeech] for `Locale("tr", "TR")`, including Turkish voice-pack detection,
 * newline/sentence/length-safe chunking so entire documents are read without truncation,
 * generation-tagged utterance callbacks, pause/resume, replay, and slow/normal speed toggling.
 */
class TurkishTtsController(
    private val context: Context,
) {
    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var chunks: List<String> = emptyList()
    private var currentIndex: Int = 0
    private var pendingAutoSpeakText: String? = null
    private var isReleased: Boolean = false
    private val speechGeneration = AtomicLong(0L)

    init {
        initializeEngine()
    }

    private fun initializeEngine() {
        tts?.shutdown()
        _state.update { it.copy(availability = TtsAvailability.INITIALIZING, playbackState = TtsPlaybackState.IDLE) }

        tts = TextToSpeech(context.applicationContext) { status ->
            if (isReleased) return@TextToSpeech
            if (status != TextToSpeech.SUCCESS) {
                _state.update { it.copy(availability = TtsAvailability.ERROR) }
                return@TextToSpeech
            }
            configureTurkishVoice()
        }
    }

    private fun configureTurkishVoice() {
        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    val parsed = parseUtteranceId(utteranceId) ?: return
                    if (parsed.first != speechGeneration.get()) return
                    currentIndex = parsed.second
                    _state.update { it.copy(playbackState = TtsPlaybackState.SPEAKING) }
                }

                override fun onDone(utteranceId: String?) {
                    val parsed = parseUtteranceId(utteranceId) ?: return
                    if (parsed.first != speechGeneration.get()) return
                    if (parsed.second >= chunks.lastIndex) {
                        currentIndex = 0
                        _state.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
                    }
                }

                @Deprecated("Deprecated in API 21")
                override fun onError(utteranceId: String?) {
                    val parsed = parseUtteranceId(utteranceId) ?: return
                    if (parsed.first != speechGeneration.get()) return
                    _state.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    val parsed = parseUtteranceId(utteranceId) ?: return
                    if (parsed.first != speechGeneration.get()) return
                    _state.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
                }
            },
        )

        val langStatus = engine.setLanguage(TURKISH_LOCALE)
        val hasTurkish = langStatus != TextToSpeech.LANG_MISSING_DATA &&
            langStatus != TextToSpeech.LANG_NOT_SUPPORTED

        if (!hasTurkish) {
            _state.update { it.copy(availability = TtsAvailability.MISSING_TURKISH_VOICE) }
            return
        }

        applySpeechRate()
        _state.update { it.copy(availability = TtsAvailability.READY) }

        pendingAutoSpeakText?.let { pending ->
            pendingAutoSpeakText = null
            speak(pending)
        }
    }

    fun recheckAvailability() {
        if (isReleased) return
        initializeEngine()
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        val availability = _state.value.availability
        if (availability == TtsAvailability.INITIALIZING) {
            pendingAutoSpeakText = text
            return
        }
        if (availability != TtsAvailability.READY) return

        chunks = splitIntoSpeakableChunks(text)
        if (chunks.isEmpty()) return
        currentIndex = 0
        enqueueFrom(0)
    }

    fun pauseOrResume() {
        when (_state.value.playbackState) {
            TtsPlaybackState.SPEAKING -> {
                speechGeneration.incrementAndGet()
                tts?.stop()
                _state.update { it.copy(playbackState = TtsPlaybackState.PAUSED) }
            }
            TtsPlaybackState.PAUSED -> {
                if (chunks.isNotEmpty()) {
                    enqueueFrom(currentIndex.coerceIn(0, chunks.lastIndex))
                }
            }
            TtsPlaybackState.IDLE -> {
                if (chunks.isNotEmpty()) {
                    currentIndex = 0
                    enqueueFrom(0)
                }
            }
        }
    }

    fun replay() {
        if (_state.value.availability != TtsAvailability.READY) return
        if (chunks.isEmpty()) return
        currentIndex = 0
        enqueueFrom(0)
    }

    fun toggleSpeed() {
        val nextSlow = !_state.value.isSlowMode
        _state.update { it.copy(isSlowMode = nextSlow) }
        applySpeechRate()
        if (_state.value.playbackState == TtsPlaybackState.SPEAKING && chunks.isNotEmpty()) {
            enqueueFrom(currentIndex.coerceIn(0, chunks.lastIndex))
        }
    }

    fun stop() {
        pendingAutoSpeakText = null
        speechGeneration.incrementAndGet()
        tts?.stop()
        _state.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
    }

    fun buildInstallTurkishVoiceIntent(): Intent {
        val installIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (installIntent.resolveActivity(context.packageManager) != null) {
            return installIntent
        }
        val ttsSettings = Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (ttsSettings.resolveActivity(context.packageManager) != null) {
            return ttsSettings
        }
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun release() {
        isReleased = true
        pendingAutoSpeakText = null
        speechGeneration.incrementAndGet()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun applySpeechRate() {
        val rate = if (_state.value.isSlowMode) SLOW_SPEECH_RATE else NORMAL_SPEECH_RATE
        tts?.setSpeechRate(rate)
    }

    private fun enqueueFrom(startIndex: Int) {
        val engine = tts ?: return
        val generation = speechGeneration.incrementAndGet()
        engine.stop()
        if (startIndex !in chunks.indices) {
            _state.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
            return
        }
        _state.update { it.copy(playbackState = TtsPlaybackState.SPEAKING) }
        for (i in startIndex until chunks.size) {
            val mode = if (i == startIndex) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunks[i], mode, null, "${UTTERANCE_PREFIX}${generation}_$i")
        }
    }

    companion object {
        val TURKISH_LOCALE: Locale = Locale.forLanguageTag("tr-TR")
        private const val NORMAL_SPEECH_RATE = 1.0f
        private const val SLOW_SPEECH_RATE = 0.78f
        private const val UTTERANCE_PREFIX = "yazi_utt_"
        private const val MAX_CHUNK_CHARS = 320

        private fun parseUtteranceId(utteranceId: String?): Pair<Long, Int>? {
            if (utteranceId == null || !utteranceId.startsWith(UTTERANCE_PREFIX)) return null
            val rest = utteranceId.removePrefix(UTTERANCE_PREFIX)
            val sep = rest.indexOf('_')
            if (sep <= 0) return null
            val gen = rest.substring(0, sep).toLongOrNull() ?: return null
            val idx = rest.substring(sep + 1).toIntOrNull() ?: return null
            return gen to idx
        }

        /**
         * Splits arbitrary multi-paragraph Turkish documents into safe TTS chunks by newlines,
         * sentence punctuation, and a conservative max character limit so Android TTS never
         * truncates or skips parts of a long document.
         */
        fun splitIntoSpeakableChunks(text: String): List<String> {
            val result = mutableListOf<String>()
            val paragraphs = text.split(Regex("\\n+"))
            for (paragraph in paragraphs) {
                val trimmed = paragraph.trim()
                if (trimmed.isEmpty()) continue
                val sentences = trimmed.split(Regex("(?<=[.!?;])\\s+"))
                for (sentence in sentences) {
                    val clean = sentence.trim()
                    if (clean.isEmpty()) continue
                    if (clean.length <= MAX_CHUNK_CHARS) {
                        result.add(clean)
                    } else {
                        result.addAll(chunkByWords(clean, MAX_CHUNK_CHARS))
                    }
                }
            }
            return result
        }

        private fun chunkByWords(text: String, maxChars: Int): List<String> {
            val words = text.split(Regex("\\s+"))
            val chunks = mutableListOf<String>()
            val current = StringBuilder()
            for (word in words) {
                if (current.isNotEmpty() && current.length + 1 + word.length > maxChars) {
                    chunks.add(current.toString())
                    current.clear()
                }
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            }
            if (current.isNotEmpty()) {
                chunks.add(current.toString())
            }
            return chunks
        }
    }
}
