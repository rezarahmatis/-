package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ReminderSchedule
import com.example.data.ReminderType
import com.example.reminders.ReminderNotificationHelper
import com.example.util.PersianFormatters

@Composable
fun RemindersScreen(
    reminders: List<ReminderSchedule>,
    onSaveReminder: (
        existingId: String?,
        title: String,
        type: ReminderType,
        hour: Long,
        minute: Long,
        repeatIntervalHours: Long,
        activeDays: List<Long>,
        enabled: Boolean,
    ) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onAddStarterReminders: () -> Unit,
    onSendTestNotification: (String, ReminderType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasNotificationPermission by remember {
        mutableStateOf(ReminderNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
    }

    var editingReminder by remember { mutableStateOf<ReminderSchedule?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "reminders_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.reminders_title),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = stringResource(R.string.reminders_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            editingReminder = null
                            showEditor = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_reminder_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.reminders_add))
                    }
                }
            }

            // Runtime Notification Permission Banner on Android 13+
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item(key = "permission_banner") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.reminders_permission_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Text(
                                text = stringResource(R.string.reminders_permission_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Button(
                                onClick = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("request_notification_permission_button"),
                            ) {
                                Text(stringResource(R.string.reminders_permission_button))
                            }
                        }
                    }
                }
            }

            if (reminders.isEmpty()) {
                item(key = "empty_reminders") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.reminders_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.reminders_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = onAddStarterReminders,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("add_starter_reminders_button"),
                            ) {
                                Text(stringResource(R.string.reminders_preset_button))
                            }
                        }
                    }
                }
            } else {
                items(reminders, key = { it.id }) { reminder ->
                    ReminderScheduleCard(
                        reminder = reminder,
                        onToggle = { enabled -> onToggleReminder(reminder.id, enabled) },
                        onEdit = {
                            editingReminder = reminder
                            showEditor = true
                        },
                        onDelete = { onDeleteReminder(reminder.id) },
                        onTest = {
                            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendTestNotification(
                                    reminder.title,
                                    ReminderType.fromRaw(reminder.reminderType),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    if (showEditor) {
        ReminderEditorDialog(
            initial = editingReminder,
            onDismiss = { showEditor = false },
            onSave = { title, type, hour, minute, interval, days ->
                onSaveReminder(
                    editingReminder?.id,
                    title,
                    type,
                    hour,
                    minute,
                    interval,
                    days,
                    editingReminder?.enabled ?: true,
                )
                showEditor = false
            },
        )
    }
}

@Composable
private fun ReminderScheduleCard(
    reminder: ReminderSchedule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
) {
    val type = ReminderType.fromRaw(reminder.reminderType)
    val accent = if (type == ReminderType.HYDRATION) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val intervalText = when (reminder.repeatIntervalHours) {
        2L -> stringResource(R.string.reminder_interval_every_2h)
        3L -> stringResource(R.string.reminder_interval_every_3h)
        else -> stringResource(R.string.reminder_interval_once)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (reminder.enabled) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        tonalElevation = if (reminder.enabled) 1.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reminder_card_${reminder.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (reminder.enabled) 0.15f else 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (type == ReminderType.HYDRATION) {
                                Icons.Rounded.WaterDrop
                            } else {
                                Icons.Rounded.CheckCircle
                            },
                            contentDescription = type.persianLabel,
                            tint = if (reminder.enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = PersianFormatters.formatTime(
                                reminder.hour.toInt(),
                                reminder.minute.toInt(),
                            ),
                            style = MaterialTheme.typography.displaySmall,
                            color = if (reminder.enabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = reminder.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Switch(
                    checked = reminder.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("reminder_switch_${reminder.id}"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = PersianFormatters.formatActiveDaysSummary(reminder.activeDays),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = intervalText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTest) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = stringResource(R.string.reminder_test_button),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderEditorDialog(
    initial: ReminderSchedule?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        type: ReminderType,
        hour: Long,
        minute: Long,
        repeatIntervalHours: Long,
        activeDays: List<Long>,
    ) -> Unit,
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var type by remember(initial) {
        mutableStateOf(ReminderType.fromRaw(initial?.reminderType.orEmpty()))
    }
    var hour by remember(initial) { mutableLongStateOf(initial?.hour ?: 9L) }
    var minute by remember(initial) { mutableLongStateOf(initial?.minute ?: 0L) }
    var intervalHours by remember(initial) { mutableLongStateOf(initial?.repeatIntervalHours ?: 0L) }
    var selectedDays by remember(initial) {
        mutableStateOf(
            initial?.activeDays?.toSet()?.ifEmpty { setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L) }
                ?: setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initial == null) R.string.reminder_dialog_new_title
                    else R.string.reminder_dialog_edit_title
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text(stringResource(R.string.reminder_title_label)) },
                    placeholder = { Text(stringResource(R.string.reminder_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_title_input"),
                )

                Text(
                    text = stringResource(R.string.reminder_type_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderType.entries.forEach { item ->
                        FilterChip(
                            selected = type == item,
                            onClick = { type = item },
                            label = { Text(item.persianLabel) },
                        )
                    }
                }

                // Ergonomic Time Stepper
                Text(
                    text = stringResource(R.string.reminder_time_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Hour stepper
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("ساعت", style = MaterialTheme.typography.labelSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { hour = (hour + 23L) % 24L }) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "کاهش ساعت")
                                }
                                Text(
                                    text = PersianFormatters.formatTime(hour.toInt(), 0).substringBefore(':'),
                                    style = MaterialTheme.typography.headlineMedium,
                                )
                                IconButton(onClick = { hour = (hour + 1L) % 24L }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "افزایش ساعت")
                                }
                            }
                        }

                        Text(":", style = MaterialTheme.typography.headlineLarge)

                        // Minute stepper (5-min increments)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("دقیقه", style = MaterialTheme.typography.labelSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { minute = (minute + 55L) % 60L }) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "کاهش دقیقه")
                                }
                                Text(
                                    text = PersianFormatters.formatTime(0, minute.toInt()).substringAfter(':'),
                                    style = MaterialTheme.typography.headlineMedium,
                                )
                                IconButton(onClick = { minute = (minute + 5L) % 60L }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "افزایش دقیقه")
                                }
                            }
                        }
                    }
                }

                // Repeat Interval
                Text(
                    text = stringResource(R.string.reminder_interval_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val options = listOf(
                        0L to stringResource(R.string.reminder_interval_once),
                        2L to stringResource(R.string.reminder_interval_every_2h),
                        3L to stringResource(R.string.reminder_interval_every_3h),
                    )
                    options.forEach { (hrs, label) ->
                        FilterChip(
                            selected = intervalHours == hrs,
                            onClick = { intervalHours = hrs },
                            label = { Text(label) },
                        )
                    }
                }

                // Persian Weekday Chips (Sat=1..Fri=7)
                Text(
                    text = stringResource(R.string.reminder_days_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    (1L..7L).forEach { dayIndex ->
                        val active = dayIndex in selectedDays
                        val label = PersianFormatters.persianWeekdaysShort[(dayIndex - 1).toInt()]
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    width = if (active) 0.dp else 1.dp,
                                    color = if (active) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    selectedDays = if (active && selectedDays.size > 1) {
                                        selectedDays - dayIndex
                                    } else {
                                        selectedDays + dayIndex
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title,
                        type,
                        hour,
                        minute,
                        intervalHours,
                        selectedDays.sorted(),
                    )
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_reminder_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
