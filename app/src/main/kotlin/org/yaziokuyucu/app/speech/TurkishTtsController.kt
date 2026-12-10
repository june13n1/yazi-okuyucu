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
 * sentence-level pause/resume, replay, and slow/normal speed toggling.
 */
class TurkishTtsController(
    private val context: Context,
) {
    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var sentences: List<String> = emptyList()
    private var currentIndex: Int = 0
    private var pendingAutoSpeakText: String? = null
    private var isReleased: Boolean = false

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
                    val idx = utteranceId?.removePrefix(UTTERANCE_PREFIX)?.toIntOrNull()
                    if (idx != null) {
                        currentIndex = idx
                    }
                    _state.update { it.copy(playbackState = TtsPlaybackState.SPEAKING) }
                }

                override fun onDone(utteranceId: String?) {
                    val idx = utteranceId?.removePrefix(UTTERANCE_PREFIX)?.toIntOrNull()
                    if (idx != null && idx >= sentences.lastIndex) {
                        currentIndex = 0
                        _state.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
                    }
                }

                @Deprecated("Deprecated in API 21")
                override fun onError(utteranceId: String?) {
                    _state.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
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

        sentences = splitIntoSentences(text)
        currentIndex = 0
        enqueueFrom(0)
    }

    fun pauseOrResume() {
        when (_state.value.playbackState) {
            TtsPlaybackState.SPEAKING -> {
                tts?.stop()
                _state.update { it.copy(playbackState = TtsPlaybackState.PAUSED) }
            }
            TtsPlaybackState.PAUSED -> {
                if (sentences.isNotEmpty()) {
                    enqueueFrom(currentIndex.coerceIn(0, sentences.lastIndex))
                }
            }
            TtsPlaybackState.IDLE -> {
                if (sentences.isNotEmpty()) {
                    currentIndex = 0
                    enqueueFrom(0)
                }
            }
        }
    }

    fun replay() {
        if (_state.value.availability != TtsAvailability.READY) return
        if (sentences.isEmpty()) return
        currentIndex = 0
        enqueueFrom(0)
    }

    fun toggleSpeed() {
        val nextSlow = !_state.value.isSlowMode
        _state.update { it.copy(isSlowMode = nextSlow) }
        applySpeechRate()
        if (_state.value.playbackState == TtsPlaybackState.SPEAKING && sentences.isNotEmpty()) {
            enqueueFrom(currentIndex.coerceIn(0, sentences.lastIndex))
        }
    }

    fun stop() {
        pendingAutoSpeakText = null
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
        engine.stop()
        if (startIndex !in sentences.indices) {
            _state.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
            return
        }
        _state.update { it.copy(playbackState = TtsPlaybackState.SPEAKING) }
        for (i in startIndex until sentences.size) {
            val mode = if (i == startIndex) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(sentences[i], mode, null, "$UTTERANCE_PREFIX$i")
        }
    }

    private fun splitIntoSentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    companion object {
        val TURKISH_LOCALE: Locale = Locale.forLanguageTag("tr-TR")
        private const val NORMAL_SPEECH_RATE = 1.0f
        private const val SLOW_SPEECH_RATE = 0.78f
        private const val UTTERANCE_PREFIX = "yazi_okuyucu_utt_"
    }
}
