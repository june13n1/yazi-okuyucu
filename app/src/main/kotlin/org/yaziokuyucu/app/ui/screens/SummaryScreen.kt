package org.yaziokuyucu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.speech.TtsAvailability
import org.yaziokuyucu.app.speech.TtsPlaybackState
import org.yaziokuyucu.app.speech.TtsUiState
import org.yaziokuyucu.app.summary.FormattedSummary
import org.yaziokuyucu.app.ui.components.AudioControlBar
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.InkText
import org.yaziokuyucu.app.ui.theme.MutedInk
import org.yaziokuyucu.app.ui.theme.PaperBackground
import org.yaziokuyucu.app.ui.theme.PrimaryActionBlue
import org.yaziokuyucu.app.ui.theme.WarningOrange
import org.yaziokuyucu.app.ui.theme.WarningSurface

private val SoftBlueBadgeBg = Color(0xFFDBEAFE)
private val SoftBlueBadgeInk = Color(0xFF1E3A8A)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummaryScreen(
    summary: FormattedSummary,
    ttsState: TtsUiState,
    onNewDocumentClick: () -> Unit,
    onSetReminderClick: () -> Unit,
    onReadFullTextClick: () -> Unit,
    onSendFamilyClick: () -> Unit,
    onPauseOrResume: () -> Unit,
    onReplay: () -> Unit,
    onToggleSpeed: () -> Unit,
) {
    val newDocCd = stringResource(R.string.cd_action_new_document)
    val reminderCd = stringResource(R.string.cd_action_set_reminder)
    val fullTextCd = stringResource(R.string.cd_action_read_full_text)
    val sendFamilyCd = stringResource(R.string.cd_action_send_family)

    val audioStatusText = when {
        ttsState.availability == TtsAvailability.MISSING_TURKISH_VOICE ||
            ttsState.availability == TtsAvailability.ERROR ->
            stringResource(R.string.audio_status_unavailable)
        ttsState.playbackState == TtsPlaybackState.SPEAKING ->
            stringResource(R.string.audio_status_speaking)
        ttsState.playbackState == TtsPlaybackState.PAUSED ->
            stringResource(R.string.audio_status_paused)
        else ->
            stringResource(R.string.audio_status_idle)
    }

    Scaffold(
        containerColor = PaperBackground,
        bottomBar = {
            AudioControlBar(
                ttsState = ttsState,
                onPauseOrResume = onPauseOrResume,
                onReplay = onReplay,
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
            // Top bar: wraps cleanly at 200% font scale
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onNewDocumentClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                        .semantics { contentDescription = newDocCd },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardWhite,
                        contentColor = InkText,
                    ),
                    border = BorderStroke(1.dp, CardBorderBeige),
                ) {
                    Text(
                        text = stringResource(R.string.action_new_document),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SoftBlueBadgeBg,
                ) {
                    Text(
                        text = audioStatusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftBlueBadgeInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            // Document type badge
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (summary.isSuspicious) WarningSurface else SoftBlueBadgeBg,
                border = if (summary.isSuspicious) BorderStroke(1.dp, WarningOrange) else null,
            ) {
                Text(
                    text = summary.typeBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (summary.isSuspicious) WarningOrange else SoftBlueBadgeInk,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .semantics { heading() },
                )
            }

            // Sender line
            Text(
                text = summary.senderLine,
                style = MaterialTheme.typography.titleLarge,
                color = InkText,
            )

            // Fraud warning box at the very top if suspicious
            if (summary.isSuspicious && summary.fraudAlertTitle != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = WarningSurface,
                    border = BorderStroke(2.dp, WarningOrange),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = summary.fraudAlertTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = WarningOrange,
                            modifier = Modifier.semantics { heading() },
                        )
                        summary.fraudReasons.forEach { reason ->
                            Text(
                                text = "• $reason",
                                style = MaterialTheme.typography.bodyLarge,
                                color = InkText,
                            )
                        }
                        summary.fraudAlertFooter?.let { footer ->
                            Text(
                                text = footer,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = InkText,
                            )
                        }
                    }
                }
            }

            // Card: BU NE?
            SummaryInfoCard(label = stringResource(R.string.summary_card_what_is_this)) {
                Text(
                    text = summary.whatIsThis,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            // Card: NE İSTENİYOR? + "Yazıda: “… ”"
            SummaryInfoCard(label = stringResource(R.string.summary_card_what_is_requested)) {
                Text(
                    text = summary.whatIsRequested,
                    style = MaterialTheme.typography.bodyLarge,
                )
                summary.requestQuote?.let { quote ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = quote,
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MutedInk,
                    )
                }
            }

            // Card: SÜRE / BELGEDE YAZAN TARİH (hidden on suspected fraud)
            if (summary.deadlineValue != null) {
                SummaryInfoCard(label = summary.deadlineTitle) {
                    Text(
                        text = summary.deadlineValue,
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkText,
                    )
                    summary.deadlineNote?.let { note ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedInk,
                        )
                    }
                    summary.deadlineLegalRef?.let { ref ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = ref,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedInk,
                        )
                    }
                    if (summary.canScheduleReminder) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onSetReminderClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                                .semantics { contentDescription = reminderCd },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryActionBlue,
                                contentColor = CardWhite,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.action_set_reminder),
                                style = MaterialTheme.typography.labelLarge,
                                color = CardWhite,
                            )
                        }
                    }
                }
            }

            // Card: TUTAR (shown only when extracted verbatim from OCR)
            if (summary.amountDisplay != null) {
                SummaryInfoCard(label = stringResource(R.string.summary_card_amount)) {
                    Text(
                        text = summary.amountDisplay,
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkText,
                    )
                    summary.amountQuote?.let { quote ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = quote,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = MutedInk,
                        )
                    }
                }
            }

            // Card: KİME SORABİLİRİM?
            SummaryInfoCard(label = stringResource(R.string.summary_card_who_to_ask)) {
                Text(
                    text = summary.whoToAsk,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            // Secondary actions: wrap cleanly at 200% font scale
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onReadFullTextClick,
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .defaultMinSize(minWidth = 140.dp, minHeight = 56.dp)
                        .semantics { contentDescription = fullTextCd },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardWhite,
                        contentColor = InkText,
                    ),
                    border = BorderStroke(1.dp, InkText),
                ) {
                    Text(
                        text = stringResource(R.string.action_read_full_text),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onSendFamilyClick,
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .defaultMinSize(minWidth = 140.dp, minHeight = 56.dp)
                        .semantics { contentDescription = sendFamilyCd },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = InkText,
                        contentColor = CardWhite,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.action_send_family),
                        style = MaterialTheme.typography.labelLarge,
                        color = CardWhite,
                    )
                }
            }

            // Mandatory legal/medical boundary disclaimer
            Text(
                text = summary.disclaimer,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun SummaryInfoCard(
    label: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorderBeige),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MutedInk,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}
