package org.yaziokuyucu.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.yaziokuyucu.app.capture.DocumentCaptureResult
import org.yaziokuyucu.app.share.ShareHelper
import org.yaziokuyucu.app.speech.TtsAvailability
import org.yaziokuyucu.app.ui.screens.FullTextScreen
import org.yaziokuyucu.app.ui.screens.HelpScreen
import org.yaziokuyucu.app.ui.screens.HomeScreen
import org.yaziokuyucu.app.ui.screens.ReadingScreen
import org.yaziokuyucu.app.ui.screens.ReminderPlanItem
import org.yaziokuyucu.app.ui.screens.ReminderScreen
import org.yaziokuyucu.app.ui.screens.ShareScreen
import org.yaziokuyucu.app.ui.screens.SummaryScreen
import org.yaziokuyucu.app.ui.screens.TtsSetupScreen
import org.yaziokuyucu.app.ui.theme.YaziOkuyucuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            YaziOkuyucuTheme {
                YaziOkuyucuAppRoot(activity = this)
            }
        }
    }
}

private object Routes {
    const val HOME = "home"
    const val HELP = "help"
    const val READING = "reading"
    const val SUMMARY = "summary"
    const val FULL_TEXT = "full_text"
    const val REMINDER = "reminder"
    const val SHARE = "share"
    const val TTS_SETUP = "tts_setup"
}

@Composable
private fun YaziOkuyucuAppRoot(
    activity: Activity,
    vm: MainViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val sessionState by vm.sessionState.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val ttsState by vm.ttsController.state.collectAsStateWithLifecycle()
    val silentModeAccepted by vm.silentModeAccepted.collectAsStateWithLifecycle()

    var lastAutoSpokenSessionId by remember { mutableLongStateOf(-1L) }
    var pendingReminderItems by remember { mutableStateOf<List<ReminderPlanItem>?>(null) }
    var notificationPermissionDenied by remember { mutableStateOf(false) }

    val reminderSavedMsg = stringResource(R.string.reminder_saved_feedback)
    val sharePhotoErrorMsg = stringResource(R.string.share_photo_error)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val items = pendingReminderItems
        pendingReminderItems = null
        if (granted) {
            notificationPermissionDenied = false
            if (!items.isNullOrEmpty()) {
                vm.saveReminders(items) {
                    Toast.makeText(context, reminderSavedMsg, Toast.LENGTH_SHORT).show()
                    navController.popBackStack()
                }
            }
        } else {
            notificationPermissionDenied = true
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        when (
            val parsed = vm.documentCapture.parseActivityResult(
                resultCode = activityResult.resultCode,
                data = activityResult.data,
            )
        ) {
            is DocumentCaptureResult.Success -> {
                navController.navigate(Routes.READING) {
                    launchSingleTop = true
                }
                vm.onDocumentCaptured(parsed.imageUri)
            }
            DocumentCaptureResult.Cancelled -> {
                vm.returnHomeAndClearSession()
            }
            is DocumentCaptureResult.Error -> {
                vm.onScannerError(R.string.error_scanner_unavailable)
            }
        }
    }

    fun launchDocumentScanner() {
        vm.prepareForNewScan()
        scope.launch {
            vm.documentCapture.createCaptureIntentSender(activity)
                .onSuccess { sender ->
                    scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }
                .onFailure {
                    vm.onScannerError(R.string.error_scanner_unavailable)
                }
        }
    }

    fun handleSaveReminders(items: List<ReminderPlanItem>) {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED

        if (needsPermission) {
            pendingReminderItems = items
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationPermissionDenied = false
            vm.saveReminders(items) {
                Toast.makeText(context, reminderSavedMsg, Toast.LENGTH_SHORT).show()
                navController.popBackStack()
            }
        }
    }

    LaunchedEffect(sessionState, ttsState.availability, silentModeAccepted) {
        when (sessionState) {
            is DocumentSessionState.Ready -> {
                val current = navController.currentDestination?.route
                if (current == Routes.READING || current == Routes.TTS_SETUP) {
                    val target = if (
                        ttsState.availability == TtsAvailability.MISSING_TURKISH_VOICE &&
                        !silentModeAccepted
                    ) {
                        Routes.TTS_SETUP
                    } else {
                        Routes.SUMMARY
                    }
                    if (current != target) {
                        navController.navigate(target) {
                            popUpTo(Routes.HOME) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
            }
            is DocumentSessionState.Error -> {
                if (navController.currentDestination?.route == Routes.READING) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
            else -> Unit
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            val errorMsg = (sessionState as? DocumentSessionState.Error)?.let {
                stringResource(it.messageResId)
            }
            HomeScreen(
                errorMessage = errorMsg,
                reminders = reminders,
                onReadClick = { launchDocumentScanner() },
                onHelpClick = { navController.navigate(Routes.HELP) },
                onCancelReminder = { vm.cancelReminder(it) },
            )
        }

        composable(Routes.HELP) {
            HelpScreen(
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.READING) {
            val step = (sessionState as? DocumentSessionState.Processing)?.step
                ?: ProcessingStep.COPYING_IMAGE
            ReadingScreen(currentStep = step)
        }

        composable(Routes.TTS_SETUP) {
            TtsSetupScreen(
                onOpenSettingsClick = {
                    val intent = vm.ttsController.buildInstallTurkishVoiceIntent()
                    runCatching { context.startActivity(intent) }
                },
                onRecheckClick = {
                    vm.ttsController.recheckAvailability()
                },
                onContinueSilentClick = {
                    vm.acceptSilentMode()
                    navController.navigate(Routes.SUMMARY) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.SUMMARY) {
            val ready = sessionState as? DocumentSessionState.Ready
            if (ready != null) {
                LaunchedEffect(ready.sessionId, ttsState.availability) {
                    if (
                        ttsState.availability == TtsAvailability.READY &&
                        lastAutoSpokenSessionId != ready.sessionId
                    ) {
                        lastAutoSpokenSessionId = ready.sessionId
                        vm.ttsController.speak(ready.formatted.spokenScript)
                    }
                }

                SummaryScreen(
                    summary = ready.formatted,
                    ttsState = ttsState,
                    onNewDocumentClick = {
                        vm.returnHomeAndClearSession()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                    onSetReminderClick = {
                        notificationPermissionDenied = false
                        navController.navigate(Routes.REMINDER)
                    },
                    onReadFullTextClick = {
                        navController.navigate(Routes.FULL_TEXT)
                    },
                    onSendFamilyClick = {
                        navController.navigate(Routes.SHARE)
                    },
                    onPauseOrResume = { vm.ttsController.pauseOrResume() },
                    onReplay = { vm.ttsController.speak(ready.formatted.spokenScript) },
                    onToggleSpeed = { vm.ttsController.toggleSpeed() },
                )
            }
        }

        composable(Routes.FULL_TEXT) {
            val ready = sessionState as? DocumentSessionState.Ready
            if (ready != null) {
                LaunchedEffect(ready.sessionId, ttsState.availability) {
                    if (ttsState.availability == TtsAvailability.READY) {
                        vm.speakFullDocumentText(ready.summary.normalizedText)
                    }
                }

                FullTextScreen(
                    normalizedText = ready.summary.normalizedText,
                    highlightedSpans = ready.summary.highlightedSpans,
                    ttsState = ttsState,
                    onBackClick = {
                        vm.ttsController.stop()
                        navController.popBackStack()
                    },
                    onPauseOrResume = { vm.ttsController.pauseOrResume() },
                    onReplayFullText = { vm.speakFullDocumentText(ready.summary.normalizedText) },
                    onToggleSpeed = { vm.ttsController.toggleSpeed() },
                )
            }
        }

        composable(Routes.REMINDER) {
            val ready = sessionState as? DocumentSessionState.Ready
            if (ready != null) {
                ReminderScreen(
                    summary = ready.summary,
                    notificationPermissionDenied = notificationPermissionDenied,
                    onOpenNotificationSettings = {
                        val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(settingsIntent) }
                    },
                    onBackClick = { navController.popBackStack() },
                    onSaveReminders = ::handleSaveReminders,
                )
            }
        }

        composable(Routes.SHARE) {
            val ready = sessionState as? DocumentSessionState.Ready
            if (ready != null) {
                val imageFile = vm.sessionFileManager.currentSessionImageFile()
                ShareScreen(
                    previewMessage = ready.sharePreview,
                    hasSessionPhoto = imageFile != null,
                    onBackClick = { navController.popBackStack() },
                    onSendClick = { includePhoto ->
                        scope.launch {
                            val strippedUri = if (includePhoto && imageFile != null) {
                                runCatching {
                                    ShareHelper.createExifStrippedCopy(context, imageFile)
                                }.onFailure {
                                    Toast.makeText(context, sharePhotoErrorMsg, Toast.LENGTH_LONG).show()
                                }.getOrNull()
                            } else {
                                null
                            }
                            if (includePhoto && imageFile != null && strippedUri == null) {
                                return@launch
                            }
                            val chooser = ShareHelper.buildShareChooserIntent(
                                context = context,
                                messageText = ready.sharePreview,
                                strippedImageUri = strippedUri,
                            )
                            runCatching { context.startActivity(chooser) }
                        }
                    },
                )
            }
        }
    }
}
