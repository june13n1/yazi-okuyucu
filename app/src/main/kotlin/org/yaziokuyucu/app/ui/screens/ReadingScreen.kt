package org.yaziokuyucu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.yaziokuyucu.app.ProcessingStep
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.ConfirmationGreen
import org.yaziokuyucu.app.ui.theme.InkText
import org.yaziokuyucu.app.ui.theme.MutedInk
import org.yaziokuyucu.app.ui.theme.PaperBackground
import org.yaziokuyucu.app.ui.theme.PrimaryActionBlue

@Composable
fun ReadingScreen(
    currentStep: ProcessingStep,
) {
    Scaffold(
        containerColor = PaperBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(64.dp),
                    color = PrimaryActionBlue,
                    strokeWidth = 6.dp,
                )

                Text(
                    text = stringResource(R.string.reading_title),
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, CardBorderBeige),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ProgressStepRow(
                            label = stringResource(R.string.reading_step_image),
                            state = stepState(ProcessingStep.COPYING_IMAGE, currentStep),
                        )
                        ProgressStepRow(
                            label = stringResource(R.string.reading_step_ocr),
                            state = stepState(ProcessingStep.RUNNING_OCR, currentStep),
                        )
                        ProgressStepRow(
                            label = stringResource(R.string.reading_step_extract),
                            state = stepState(ProcessingStep.ANALYZING_TEXT, currentStep),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.privacy_offline_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private enum class StepVisualState {
    DONE,
    ACTIVE,
    WAITING,
}

private fun stepState(step: ProcessingStep, current: ProcessingStep): StepVisualState = when {
    step.ordinal < current.ordinal -> StepVisualState.DONE
    step.ordinal == current.ordinal -> StepVisualState.ACTIVE
    else -> StepVisualState.WAITING
}

@Composable
private fun ProgressStepRow(
    label: String,
    state: StepVisualState,
) {
    val prefix = when (state) {
        StepVisualState.DONE -> stringResource(R.string.reading_step_done_prefix)
        StepVisualState.ACTIVE -> stringResource(R.string.reading_step_active_prefix)
        StepVisualState.WAITING -> stringResource(R.string.reading_step_waiting_prefix)
    }
    val textColor = when (state) {
        StepVisualState.DONE -> ConfirmationGreen
        StepVisualState.ACTIVE -> PrimaryActionBlue
        StepVisualState.WAITING -> MutedInk
    }
    val fontWeight = if (state == StepVisualState.WAITING) FontWeight.Normal else FontWeight.Bold

    Text(
        text = "$prefix $label",
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = fontWeight),
        color = textColor,
    )
}
