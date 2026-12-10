package org.yaziokuyucu.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.speech.TtsAvailability
import org.yaziokuyucu.app.speech.TtsPlaybackState
import org.yaziokuyucu.app.speech.TtsUiState
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.PrimaryActionBlue

private val SoftBlueSurface = Color(0xFFDBEAFE)
private val DeepBlueInk = Color(0xFF1E3A8A)

/**
 * Fixed bottom audio control bar shared by the Summary and Full-Text screens.
 * Every button maintains a >= 56 dp touch target and explicit text + TalkBack label.
 */
@Composable
fun AudioControlBar(
    ttsState: TtsUiState,
    onPauseOrResume: () -> Unit,
    onReplay: () -> Unit,
    onToggleSpeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isReady = ttsState.availability == TtsAvailability.READY
    val isSpeaking = ttsState.playbackState == TtsPlaybackState.SPEAKING

    val pauseResumeLabel = stringResource(if (isSpeaking) R.string.audio_pause else R.string.audio_resume)
    val pauseResumeCd = stringResource(if (isSpeaking) R.string.cd_audio_pause else R.string.cd_audio_resume)
    val replayLabel = stringResource(R.string.audio_replay)
    val replayCd = stringResource(R.string.cd_audio_replay)
    val speedLabel = stringResource(if (ttsState.isSlowMode) R.string.audio_normal else R.string.audio_slow)
    val speedCd = stringResource(
        if (ttsState.isSlowMode) R.string.cd_audio_speed_normal else R.string.cd_audio_speed_slow,
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorderBeige),
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AudioActionButton(
                label = pauseResumeLabel,
                contentDesc = pauseResumeCd,
                enabled = isReady,
                onClick = onPauseOrResume,
                modifier = Modifier.weight(1f),
            )
            AudioActionButton(
                label = replayLabel,
                contentDesc = replayCd,
                enabled = isReady,
                onClick = onReplay,
                modifier = Modifier.weight(1f),
            )
            AudioActionButton(
                label = speedLabel,
                contentDesc = speedCd,
                enabled = isReady,
                onClick = onToggleSpeed,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AudioActionButton(
    label: String,
    contentDesc: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
            .semantics { contentDescription = contentDesc },
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SoftBlueSurface,
            contentColor = DeepBlueInk,
        ),
        border = BorderStroke(1.dp, PrimaryActionBlue),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) DeepBlueInk else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
