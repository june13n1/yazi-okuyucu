package org.yaziokuyucu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.speech.TtsUiState
import org.yaziokuyucu.app.ui.components.AudioControlBar
import org.yaziokuyucu.app.ui.theme.AccentYellow
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.InkText
import org.yaziokuyucu.app.ui.theme.MutedInk
import org.yaziokuyucu.app.ui.theme.PaperBackground

private val FONT_SIZE_STEPS_SP = listOf(19, 23, 27, 31)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullTextScreen(
    normalizedText: String,
    highlightedSpans: List<IntRange>,
    ttsState: TtsUiState,
    onBackClick: () -> Unit,
    onPauseOrResume: () -> Unit,
    onReplayFullText: () -> Unit,
    onToggleSpeed: () -> Unit,
) {
    var fontStepIndex by rememberSaveable { mutableIntStateOf(0) }
    val currentFontSizeSp = FONT_SIZE_STEPS_SP[fontStepIndex]
    val backCd = stringResource(R.string.cd_action_back_summary)
    val increaseFontCd = stringResource(R.string.cd_action_increase_font)

    val highlightedText = buildAnnotatedString {
        append(normalizedText)
        for (span in highlightedSpans) {
            val start = span.first.coerceIn(0, normalizedText.length)
            val endExclusive = (span.last + 1).coerceIn(start, normalizedText.length)
            if (start < endExclusive) {
                addStyle(
                    style = SpanStyle(
                        background = AccentYellow,
                        color = InkText,
                        fontWeight = FontWeight.Bold,
                    ),
                    start = start,
                    end = endExclusive,
                )
            }
        }
    }

    Scaffold(
        containerColor = PaperBackground,
        bottomBar = {
            AudioControlBar(
                ttsState = ttsState,
                onPauseOrResume = onPauseOrResume,
                onReplay = onReplayFullText,
                onToggleSpeed = onToggleSpeed,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                        .semantics { contentDescription = backCd },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardWhite,
                        contentColor = InkText,
                    ),
                    border = BorderStroke(1.dp, CardBorderBeige),
                ) {
                    Text(
                        text = stringResource(R.string.action_back_summary),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = {
                        fontStepIndex = (fontStepIndex + 1) % FONT_SIZE_STEPS_SP.size
                    },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                        .semantics { contentDescription = increaseFontCd },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardWhite,
                        contentColor = InkText,
                    ),
                    border = BorderStroke(1.dp, InkText),
                ) {
                    Text(
                        text = stringResource(R.string.action_increase_font),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Text(
                text = stringResource(R.string.full_text_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )

            Text(
                text = stringResource(R.string.full_text_highlight_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorderBeige),
            ) {
                Text(
                    text = highlightedText,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = currentFontSizeSp.sp,
                        lineHeight = (currentFontSizeSp + 10).sp,
                    ),
                    modifier = Modifier.padding(20.dp),
                )
            }
        }
    }
}
