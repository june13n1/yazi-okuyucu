package org.yaziokuyucu.app

import android.app.Activity
import android.os.Bundle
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.yaziokuyucu.app.capture.DocumentCaptureResult
import org.yaziokuyucu.app.speech.TtsAvailability
import org.yaziokuyucu.app.ui.screens.HelpScreen
import org.yaziokuyucu.app.ui.screens.HomeScreen
import org.yaziokuyucu.app.ui.screens.ReadingScreen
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
    val ttsState by vm.ttsController.state.collectAsStateWithLifecycle()
    val silentModeAccepted by vm.silentModeAccepted.collectAsStateWithLifecycle()

    var lastAutoSpokenSessionId by remember { mutableLongStateOf(-1L) }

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

    // Drive screen transitions cleanly from sessionState
    LaunchedEffect(sessionState, ttsState.availability, silentModeAccepted) {
        when (sessionState) {
            is DocumentSessionState.Ready -> {
                val target = if (
                    ttsState.availability == TtsAvailability.MISSING_TURKISH_VOICE &&
                    !silentModeAccepted
                ) {
                    Routes.TTS_SETUP
                } else {
                    Routes.SUMMARY
                }
                if (navController.currentDestination?.route != target) {
                    navController.navigate(target) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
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

    val stage4Note = stringResource(R.string.stage4_coming_soon_note)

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
                onReadClick = { launchDocumentScanner() },
                onHelpClick = { navController.navigate(Routes.HELP) },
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
                        Toast.makeText(context, stage4Note, Toast.LENGTH_SHORT).show()
                    },
                    onReadFullTextClick = {
                        Toast.makeText(context, stage4Note, Toast.LENGTH_SHORT).show()
                    },
                    onSendFamilyClick = {
                        Toast.makeText(context, stage4Note, Toast.LENGTH_SHORT).show()
                    },
                    onPauseOrResume = { vm.ttsController.pauseOrResume() },
                    onReplay = { vm.ttsController.replay() },
                    onToggleSpeed = { vm.ttsController.toggleSpeed() },
                )
            }
        }
    }
}
