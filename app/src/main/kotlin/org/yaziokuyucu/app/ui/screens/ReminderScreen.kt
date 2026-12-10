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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.reminder.ReminderDateFormatter
import org.yaziokuyucu.app.summary.AndroidStringLookup
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.deadline.DeadlineCalculator
import org.yaziokuyucu.core.deadline.ReminderSchedule
import org.yaziokuyucu.core.rules.DeadlineKind
import org.yaziokuyucu.core.summary.DocumentSummary
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.InkText
import org.yaziokuyucu.app.ui.theme.MutedInk
import org.yaziokuyucu.app.ui.theme.PaperBackground
import org.yaziokuyucu.app.ui.theme.PrimaryActionBlue
import org.yaziokuyucu.app.ui.theme.WarningOrange
import org.yaziokuyucu.app.ui.theme.WarningSurface

private val InfoBlueBg = Color(0xFFEFF6FF)
private val InfoBlueBorder = Color(0xFF93C5FD)

data class ReminderPlanItem(
    val documentType: DocumentType,
    val deadlineKind: DeadlineKind,
    val label: String,
    val schedule: ReminderSchedule,
)

private enum class ServiceDateChoice {
    TODAY,
    YESTERDAY,
    OTHER,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderScreen(
    summary: DocumentSummary,
    today: LocalDate = remember { ReminderDateFormatter.todayLocalDate() },
    now: LocalDateTime = remember { ReminderDateFormatter.nowLocalDateTime() },
    notificationPermissionDenied: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onBackClick: () -> Unit,
    onSaveReminders: (List<ReminderPlanItem>) -> Unit,
) {
    val context = LocalContext.current
    val strings = remember(context) { AndroidStringLookup(context.resources) }
    val yesterday = remember(today) { today.minus(DatePeriod(days = 1)) }

    var choice by rememberSaveable { mutableStateOf(ServiceDateChoice.TODAY) }
    var customIso by rememberSaveable { mutableStateOf(today.toString()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    // Decision 4a: Traffic fine has two checkboxes, both checked by default.
    var includeTrafficObjection by rememberSaveable { mutableStateOf(true) }
    var includeTrafficDiscount by rememberSaveable { mutableStateOf(true) }

    val selectedServiceDate = when (choice) {
        ServiceDateChoice.TODAY -> today
        ServiceDateChoice.YESTERDAY -> yesterday
        ServiceDateChoice.OTHER -> runCatching { LocalDate.parse(customIso) }.getOrDefault(today)
    }

    val isInvoice = summary.documentType == DocumentType.FATURA && summary.invoiceDueDate != null
    val isTraffic = summary.documentType == DocumentType.TRAFIK_CEZASI

    val plans: List<ReminderPlanItem> = remember(
        summary,
        selectedServiceDate,
        now,
        includeTrafficObjection,
        includeTrafficDiscount,
    ) {
        if (isInvoice) {
            val dueDate = summary.invoiceDueDate!!.value
            listOf(
                ReminderPlanItem(
                    documentType = DocumentType.FATURA,
                    deadlineKind = DeadlineKind.INVOICE_DUE_DATE,
                    label = strings.getString(
                        R.string.reminder_invoice_due_header,
                        ReminderDateFormatter.formatDateWithWeekday(dueDate, strings),
                    ),
                    schedule = DeadlineCalculator.calculateReminderSchedule(dueDate, now),
                ),
            )
        } else {
            val rules = summary.deadlineRules.filter { rule ->
                if (!isTraffic) {
                    true
                } else {
                    (rule.kind == DeadlineKind.OBJECTION && includeTrafficObjection) ||
                        (rule.kind == DeadlineKind.DISCOUNTED_PAYMENT && includeTrafficDiscount)
                }
            }
            rules.map { rule ->
                val calc = DeadlineCalculator.calculateDeadline(selectedServiceDate, rule)
                val schedule = DeadlineCalculator.calculateReminderSchedule(calc.effectiveDueDate, now)
                val label = when {
                    isTraffic && rule.kind == DeadlineKind.OBJECTION ->
                        strings.getString(R.string.reminder_traffic_objection)
                    isTraffic && rule.kind == DeadlineKind.DISCOUNTED_PAYMENT ->
                        strings.getString(R.string.reminder_traffic_discount)
                    else ->
                        ReminderDateFormatter.documentTypeLabel(summary.documentType, strings)
                }
                ReminderPlanItem(
                    documentType = summary.documentType,
                    deadlineKind = rule.kind,
                    label = label,
                    schedule = schedule,
                )
            }
        }
    }

    val schedulablePlans = plans.filter { it.schedule is ReminderSchedule.Scheduled }

    val backCd = stringResource(R.string.cd_action_back_summary)
    val saveCd = stringResource(R.string.cd_action_save_reminder)
    val openSettingsCd = stringResource(R.string.cd_action_open_notification_settings)

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = ReminderDateFormatter.localDateFromUtcPickerMillis(millis)
                            customIso = picked.toString()
                            choice = ServiceDateChoice.OTHER
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.date_picker_confirm),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.date_picker_cancel),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        containerColor = PaperBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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

            Text(
                text = stringResource(R.string.reminder_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )

            if (notificationPermissionDenied) {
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
                            text = stringResource(R.string.reminder_notification_denied_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = WarningOrange,
                        )
                        Text(
                            text = stringResource(R.string.reminder_notification_denied_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = InkText,
                        )
                        OutlinedButton(
                            onClick = onOpenNotificationSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                                .semantics { contentDescription = openSettingsCd },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, WarningOrange),
                        ) {
                            Text(
                                text = stringResource(R.string.action_open_notification_settings),
                                style = MaterialTheme.typography.labelLarge,
                                color = InkText,
                            )
                        }
                    }
                }
            }

            if (!isInvoice) {
                Text(
                    text = stringResource(R.string.reminder_question_received),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )

                val todayLabel = stringResource(
                    R.string.reminder_option_today,
                    ReminderDateFormatter.formatShortDate(today, strings),
                )
                val yesterdayLabel = stringResource(
                    R.string.reminder_option_yesterday,
                    ReminderDateFormatter.formatShortDate(yesterday, strings),
                )
                val otherLabel = if (choice == ServiceDateChoice.OTHER) {
                    stringResource(
                        R.string.reminder_option_other_day_selected,
                        ReminderDateFormatter.formatShortDate(selectedServiceDate, strings),
                    )
                } else {
                    stringResource(R.string.reminder_option_other_day)
                }

                DateChoiceButton(
                    label = todayLabel,
                    selected = choice == ServiceDateChoice.TODAY,
                    onClick = { choice = ServiceDateChoice.TODAY },
                )
                DateChoiceButton(
                    label = yesterdayLabel,
                    selected = choice == ServiceDateChoice.YESTERDAY,
                    onClick = { choice = ServiceDateChoice.YESTERDAY },
                )
                DateChoiceButton(
                    label = otherLabel,
                    selected = choice == ServiceDateChoice.OTHER,
                    onClick = { showDatePicker = true },
                )

                // Tebligat K. m.21 door notice info box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = InfoBlueBg,
                    border = BorderStroke(1.dp, InfoBlueBorder),
                ) {
                    Text(
                        text = stringResource(R.string.reminder_door_notice_info),
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkText,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (isTraffic) {
                Text(
                    text = stringResource(R.string.reminder_traffic_heading),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )

                AccessibleCheckboxCard(
                    label = stringResource(R.string.reminder_traffic_objection),
                    checked = includeTrafficObjection,
                    onCheckedChange = { includeTrafficObjection = it },
                )
                AccessibleCheckboxCard(
                    label = stringResource(R.string.reminder_traffic_discount),
                    checked = includeTrafficDiscount,
                    onCheckedChange = { includeTrafficDiscount = it },
                )
            }

            if (plans.isEmpty() && isTraffic) {
                Text(
                    text = stringResource(R.string.reminder_select_at_least_one),
                    style = MaterialTheme.typography.bodyLarge,
                    color = WarningOrange,
                )
            }

            plans.forEach { plan ->
                ReminderResultCard(plan = plan, strings = strings)
            }

            if (schedulablePlans.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { onSaveReminders(schedulablePlans) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                        .semantics { contentDescription = saveCd },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryActionBlue,
                        contentColor = CardWhite,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.action_save_reminder),
                        style = MaterialTheme.typography.labelLarge,
                        color = CardWhite,
                    )
                }
            }
        }
    }
}

@Composable
private fun DateChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                .semantics { contentDescription = label },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryActionBlue,
                contentColor = CardWhite,
            ),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = CardWhite,
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                .semantics { contentDescription = label },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CardWhite,
                contentColor = InkText,
            ),
            border = BorderStroke(1.dp, CardBorderBeige),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = InkText,
            )
        }
    }
}

@Composable
private fun AccessibleCheckboxCard(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .semantics { contentDescription = label },
        shape = RoundedCornerShape(14.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, if (checked) PrimaryActionBlue else CardBorderBeige),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = InkText,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ReminderResultCard(
    plan: ReminderPlanItem,
    strings: AndroidStringLookup,
) {
    val dueFormatted = ReminderDateFormatter.formatDateWithWeekday(plan.schedule.effectiveDueDate, strings)
    val isWarning = plan.schedule is ReminderSchedule.Expired ||
        plan.schedule is ReminderSchedule.DueTodayPastCutoff ||
        (plan.schedule as? ReminderSchedule.Scheduled)?.isUrgent == true

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isWarning) WarningSurface else CardWhite,
        border = BorderStroke(2.dp, if (isWarning) WarningOrange else PrimaryActionBlue),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = plan.label,
                style = MaterialTheme.typography.labelMedium,
                color = MutedInk,
            )

            when (val schedule = plan.schedule) {
                is ReminderSchedule.Scheduled -> {
                    if (schedule.isUrgent) {
                        Text(
                            text = stringResource(R.string.reminder_urgent_notice, dueFormatted),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = WarningOrange,
                        )
                    }
                    Text(
                        text = stringResource(R.string.reminder_result_will_remind_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk,
                    )
                    Text(
                        text = ReminderDateFormatter.formatReminderDateTime(schedule.triggerAt, strings),
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkText,
                    )
                    if (!schedule.isUrgent) {
                        Text(
                            text = stringResource(R.string.reminder_result_due_explain, dueFormatted),
                            style = MaterialTheme.typography.bodyLarge,
                            color = InkText,
                        )
                    }
                }

                is ReminderSchedule.DueTodayPastCutoff -> {
                    Text(
                        text = stringResource(R.string.reminder_urgent_notice, dueFormatted),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = WarningOrange,
                    )
                }

                is ReminderSchedule.Expired -> {
                    Text(
                        text = stringResource(R.string.reminder_expired_notice),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = WarningOrange,
                    )
                }
            }
        }
    }
}
