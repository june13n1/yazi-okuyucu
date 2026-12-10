package org.yaziokuyucu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.reminder.ReminderDateFormatter
import org.yaziokuyucu.app.reminder.StoredReminder
import org.yaziokuyucu.app.summary.AndroidStringLookup
import org.yaziokuyucu.app.ui.theme.AccentYellow
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.InkText
import org.yaziokuyucu.app.ui.theme.MutedInk
import org.yaziokuyucu.app.ui.theme.PaperBackground
import org.yaziokuyucu.app.ui.theme.WarningOrange
import org.yaziokuyucu.app.ui.theme.WarningSurface

@Composable
fun HomeScreen(
    errorMessage: String?,
    reminders: List<StoredReminder> = emptyList(),
    onReadClick: () -> Unit,
    onHelpClick: () -> Unit,
    onCancelReminder: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val strings = remember(context) { AndroidStringLookup(context.resources) }
    val readCd = stringResource(R.string.cd_action_read)
    val helpCd = stringResource(R.string.cd_action_help)

    Scaffold(
        containerColor = PaperBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                        .semantics { heading() },
                )
                OutlinedButton(
                    onClick = onHelpClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                        .semantics { contentDescription = helpCd },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardWhite,
                        contentColor = InkText,
                    ),
                    border = BorderStroke(1.dp, CardBorderBeige),
                ) {
                    Text(
                        text = stringResource(R.string.action_help),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = WarningSurface,
                    border = BorderStroke(2.dp, WarningOrange),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.error_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = WarningOrange,
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = InkText,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorderBeige),
            ) {
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onReadClick,
                    modifier = Modifier
                        .size(96.dp)
                        .semantics { contentDescription = readCd },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentYellow,
                        contentColor = InkText,
                    ),
                    border = BorderStroke(3.dp, InkText),
                ) {
                    Text(
                        text = stringResource(R.string.action_read),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                }

                Text(
                    text = stringResource(R.string.home_auto_capture_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                    textAlign = TextAlign.Center,
                )
            }

            // Decision 4c: compact "Hatırlatıcılarım" list on Home screen with >= 56 dp "İptal et" button.
            if (reminders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_reminders_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedInk,
                        modifier = Modifier.semantics { heading() },
                    )
                    reminders.forEach { reminder ->
                        HomeReminderRow(
                            reminder = reminder,
                            strings = strings,
                            onCancelClick = { onCancelReminder(reminder.id) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = stringResource(R.string.privacy_offline_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HomeReminderRow(
    reminder: StoredReminder,
    strings: AndroidStringLookup,
    onCancelClick: () -> Unit,
) {
    val typeLabel = ReminderDateFormatter.documentTypeLabel(reminder.documentType, strings)
    val dueFormatted = runCatching { LocalDate.parse(reminder.effectiveDueDateIso) }
        .map { ReminderDateFormatter.formatShortDate(it, strings) }
        .getOrDefault(reminder.effectiveDueDateIso)
    val alarmFormatted = ReminderDateFormatter.formatReminderDateTime(
        ReminderDateFormatter.fromEpochMillis(reminder.triggerEpochMillis),
        strings,
    )
    val cancelCd = stringResource(R.string.cd_action_cancel_reminder, typeLabel)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorderBeige),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.titleLarge,
                color = InkText,
            )
            Text(
                text = stringResource(R.string.home_reminder_due_line, dueFormatted),
                style = MaterialTheme.typography.bodyMedium,
                color = InkText,
            )
            Text(
                text = stringResource(R.string.home_reminder_alarm_line, alarmFormatted),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )
            OutlinedButton(
                onClick = onCancelClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                    .semantics { contentDescription = cancelCd },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = WarningSurface,
                    contentColor = WarningOrange,
                ),
                border = BorderStroke(1.dp, WarningOrange),
            ) {
                Text(
                    text = stringResource(R.string.action_cancel_reminder),
                    style = MaterialTheme.typography.labelLarge,
                    color = WarningOrange,
                )
            }
        }
    }
}
