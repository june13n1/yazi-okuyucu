package org.yaziokuyucu.app

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.yaziokuyucu.app.ocr.TextRecognitionResult
import org.yaziokuyucu.app.play.FlavorServices
import org.yaziokuyucu.app.reminder.ReminderScheduler
import org.yaziokuyucu.app.reminder.ReminderStore
import org.yaziokuyucu.app.reminder.StoredReminder
import org.yaziokuyucu.app.session.SessionFileManager
import org.yaziokuyucu.app.speech.TurkishTtsController
import org.yaziokuyucu.app.summary.AndroidStringLookup
import org.yaziokuyucu.app.summary.FormattedSummary
import org.yaziokuyucu.app.summary.SummaryFormatter
import org.yaziokuyucu.app.ui.screens.ReminderPlanItem
import org.yaziokuyucu.core.deadline.ReminderSchedule
import org.yaziokuyucu.core.speech.TurkishVerbalizer
import org.yaziokuyucu.core.summary.DocumentSummary
import org.yaziokuyucu.core.summary.Simplifier
import org.yaziokuyucu.core.summary.TemplateSimplifier

enum class ProcessingStep {
    COPYING_IMAGE,
    RUNNING_OCR,
    ANALYZING_TEXT,
}

sealed interface DocumentSessionState {
    data object Idle : DocumentSessionState
    data class Processing(val step: ProcessingStep) : DocumentSessionState
    data class Ready(
        val sessionId: Long,
        val summary: DocumentSummary,
        val formatted: FormattedSummary,
        val sharePreview: String,
    ) : DocumentSessionState
    data class Error(@param:StringRes val messageResId: Int) : DocumentSessionState
}

/**
 * Holds active-session OCR text and summary strictly in memory (never written to disk).
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {
    val documentCapture = FlavorServices.createDocumentCapture()
    private val textRecognizer = FlavorServices.createTextRecognizer(application)
    val sessionFileManager = SessionFileManager(application)
    val ttsController = TurkishTtsController(application)
    private val reminderStore = ReminderStore(application)
    private val reminderScheduler = ReminderScheduler(application, reminderStore)

    private val simplifier: Simplifier<String, DocumentSummary> = TemplateSimplifier()
    private val verbalizer = TurkishVerbalizer()
    private val formatter = SummaryFormatter(AndroidStringLookup(application.resources), verbalizer)

    private val _sessionState = MutableStateFlow<DocumentSessionState>(DocumentSessionState.Idle)
    val sessionState: StateFlow<DocumentSessionState> = _sessionState.asStateFlow()

    val reminders: StateFlow<List<StoredReminder>> = reminderStore.remindersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _silentModeAccepted = MutableStateFlow(false)
    val silentModeAccepted: StateFlow<Boolean> = _silentModeAccepted.asStateFlow()

    private var sessionCounter = 0L

    fun prepareForNewScan() {
        ttsController.stop()
        sessionFileManager.clearSession()
        _sessionState.value = DocumentSessionState.Idle
    }

    fun returnHomeAndClearSession() {
        ttsController.stop()
        sessionFileManager.clearSession()
        _sessionState.value = DocumentSessionState.Idle
    }

    fun onDocumentCaptured(scannedUri: Uri) {
        viewModelScope.launch {
            ttsController.stop()
            _sessionState.value = DocumentSessionState.Processing(ProcessingStep.COPYING_IMAGE)

            val localUri = try {
                sessionFileManager.copyToSession(scannedUri)
            } catch (_: Throwable) {
                _sessionState.value = DocumentSessionState.Error(R.string.error_generic)
                return@launch
            }

            _sessionState.value = DocumentSessionState.Processing(ProcessingStep.RUNNING_OCR)
            val ocrResult = textRecognizer.recognize(localUri)
            val rawText = when (ocrResult) {
                is TextRecognitionResult.Success -> ocrResult.rawText
                is TextRecognitionResult.Error -> {
                    _sessionState.value = DocumentSessionState.Error(R.string.error_generic)
                    return@launch
                }
            }

            if (rawText.isBlank()) {
                _sessionState.value = DocumentSessionState.Error(R.string.error_ocr_empty)
                return@launch
            }

            _sessionState.value = DocumentSessionState.Processing(ProcessingStep.ANALYZING_TEXT)
            val summary = simplifier.simplify(rawText)
            val formatted = formatter.format(summary)
            val sharePreview = formatter.formatShareMessage(summary)
            sessionCounter++
            _sessionState.value = DocumentSessionState.Ready(
                sessionId = sessionCounter,
                summary = summary,
                formatted = formatted,
                sharePreview = sharePreview,
            )
        }
    }

    fun speakFullDocumentText(normalizedText: String) {
        val prepared = verbalizer.prepareForSpeech(normalizedText)
        ttsController.speak(prepared)
    }

    fun saveReminders(items: List<ReminderPlanItem>, onSaved: () -> Unit) {
        viewModelScope.launch {
            for (item in items) {
                val scheduled = item.schedule as? ReminderSchedule.Scheduled ?: continue
                reminderScheduler.scheduleNew(
                    triggerAt = scheduled.triggerAt,
                    effectiveDueDate = scheduled.effectiveDueDate,
                    documentType = item.documentType,
                    deadlineKind = item.deadlineKind,
                )
            }
            onSaved()
        }
    }

    fun cancelReminder(reminderId: Int) {
        viewModelScope.launch {
            reminderScheduler.cancel(reminderId)
        }
    }

    fun onScannerError(@StringRes messageResId: Int) {
        ttsController.stop()
        _sessionState.value = DocumentSessionState.Error(messageResId)
    }

    fun acceptSilentMode() {
        _silentModeAccepted.update { true }
    }

    override fun onCleared() {
        super.onCleared()
        ttsController.release()
    }
}
