package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
  editingTask: TaskItem?,
  availableCategories: List<String>,
  initialDueAtMillis: Long? = null,
  onDismiss: () -> Unit,
  onSave: (
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean,
    dailyReminderHour: Int,
    dailyReminderMinute: Int,
  ) -> Unit,
  onRequestNotificationPermission: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var title by remember(editingTask) { mutableStateOf(editingTask?.title.orEmpty()) }
  var notes by remember(editingTask) { mutableStateOf(editingTask?.notes.orEmpty()) }
  var priority by remember(editingTask) { mutableStateOf(editingTask?.priorityTier ?: TaskPriority.MEDIUM) }
  var category by remember(editingTask) { mutableStateOf(editingTask?.category ?: TaskItem.DEFAULT_CATEGORIES.first()) }
  var customCategoryDraft by remember { mutableStateOf("") }
  var showCustomCategoryField by remember { mutableStateOf(false) }

  var dueAtMillis by remember(editingTask, initialDueAtMillis) {
    mutableStateOf(editingTask?.dueAtMillis ?: initialDueAtMillis)
  }
  var reminderEnabled by remember(editingTask, initialDueAtMillis) {
    mutableStateOf(editingTask?.reminderEnabled ?: (initialDueAtMillis != null))
  }
  var dailyReminderEnabled by remember(editingTask) {
    mutableStateOf(editingTask?.dailyReminderEnabled ?: false)
  }
  var dailyReminderHour by remember(editingTask) {
    mutableStateOf(editingTask?.dailyReminderHour ?: 9)
  }
  var dailyReminderMinute by remember(editingTask) {
    mutableStateOf(editingTask?.dailyReminderMinute ?: 0)
  }

  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }
  var showDailyTimePicker by remember { mutableStateOf(false) }
  var validationError by remember { mutableStateOf<String?>(null) }

  val categoryOptions = remember(availableCategories, category) {
    (availableCategories + category).filter { it.isNotBlank() }.distinct()
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
      Text(
        text = if (editingTask == null) "New task" else "Edit task",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )

      Spacer(modifier = Modifier.height(16.dp))

      OutlinedTextField(
        value = title,
        onValueChange = {
          if (it.length <= TaskItem.MAX_TITLE_LENGTH) {
            title = it
            validationError = null
          }
        },
        label = { Text("Task title") },
        placeholder = { Text("What needs your focus?") },
        singleLine = true,
        isError = validationError != null,
        supportingText = {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(validationError ?: "Required")
            Text("${title.length}/${TaskItem.MAX_TITLE_LENGTH}")
          }
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("editor_title_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = notes,
        onValueChange = {
          if (it.length <= TaskItem.MAX_NOTES_LENGTH) notes = it
        },
        label = { Text("Notes (optional)") },
        placeholder = { Text("Add context, steps, or links") },
        minLines = 2,
        maxLines = 4,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("editor_notes_input"),
      )

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "Priority tier",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        TaskPriority.entries.forEachIndexed { index, tier ->
          SegmentedButton(
            selected = priority == tier,
            onClick = { priority = tier },
            shape = SegmentedButtonDefaults.itemShape(
              index = index,
              count = TaskPriority.entries.size,
            ),
            modifier = Modifier.testTag("editor_priority_${tier.name.lowercase()}"),
          ) {
            Text(tier.label)
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Category tag",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        TextButton(onClick = { showCustomCategoryField = !showCustomCategoryField }) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (showCustomCategoryField) "Close" else "Custom tag")
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        categoryOptions.forEach { cat ->
          FilterChip(
            selected = category.equals(cat, ignoreCase = true),
            onClick = { category = cat },
            label = { Text(cat) },
          )
        }
      }

      if (showCustomCategoryField) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedTextField(
            value = customCategoryDraft,
            onValueChange = { if (it.length <= TaskItem.MAX_CATEGORY_LENGTH) customCategoryDraft = it },
            label = { Text("Custom category") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = {
              val trimmed = customCategoryDraft.trim()
              if (trimmed.isNotEmpty()) {
                category = trimmed
                customCategoryDraft = ""
                showCustomCategoryField = false
              }
            },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Apply", maxLines = 1)
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "Deadline & daily reminders",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = TaskMetricsCalculator.formatDueLabel(dueAtMillis)?.let { "Deadline: $it" }
                  ?: "No deadline set",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
            if (dueAtMillis != null) {
              IconButton(
                onClick = {
                  dueAtMillis = null
                  reminderEnabled = false
                },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Outlined.Clear, contentDescription = "Clear deadline")
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            OutlinedButton(
              onClick = { showDatePicker = true },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Deadline date", maxLines = 1)
            }

            OutlinedButton(
              onClick = {
                if (dueAtMillis == null) {
                  dueAtMillis = defaultTodayAtHour(18, 0)
                }
                showTimePicker = true
              },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Deadline time", maxLines = 1)
            }

            FilterChip(
              selected = false,
              onClick = {
                dueAtMillis = defaultTodayAtHour(18, 0)
                reminderEnabled = true
                onRequestNotificationPermission()
              },
              label = { Text("Today 6 PM") },
            )

            FilterChip(
              selected = false,
              onClick = {
                dueAtMillis = defaultTomorrowAtHour(9, 0)
                reminderEnabled = true
                onRequestNotificationPermission()
              },
              label = { Text("Tomorrow 9 AM") },
            )

            FilterChip(
              selected = false,
              onClick = {
                dueAtMillis = defaultDaysFromNowAtHour(7, 18, 0)
                reminderEnabled = true
                dailyReminderEnabled = true
                onRequestNotificationPermission()
              },
              label = { Text("7-day daily + deadline") },
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Outlined.Repeat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "Remind daily until deadline",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = if (dailyReminderEnabled) {
                    if (dueAtMillis != null) {
                      "Daily push reminder until completed or deadline"
                    } else {
                      "Daily push reminder until completed"
                    }
                  } else {
                    "Send a daily push reminder every day"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = dailyReminderEnabled,
              onCheckedChange = { checked ->
                dailyReminderEnabled = checked
                if (checked) {
                  if (dueAtMillis == null) {
                    dueAtMillis = defaultDaysFromNowAtHour(7, 18, 0)
                    reminderEnabled = true
                  }
                  onRequestNotificationPermission()
                }
              },
              modifier = Modifier.testTag("editor_daily_reminder_switch"),
            )
          }

          if (dailyReminderEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 12.dp),
              ) {
                Text(
                  text = "Daily reminder time",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Repeats every day at this time",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(
                onClick = { showDailyTimePicker = true },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("editor_daily_time_button"),
                shape = MaterialTheme.shapes.medium,
              ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = TaskMetricsCalculator.formatTimeOfDay(dailyReminderHour, dailyReminderMinute),
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "Notify at deadline",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = if (dueAtMillis == null) "Set a deadline to enable alert" else "Push reminder at final deadline",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = reminderEnabled && dueAtMillis != null,
              enabled = dueAtMillis != null,
              onCheckedChange = { checked ->
                reminderEnabled = checked
                if (checked) onRequestNotificationPermission()
              },
              modifier = Modifier.testTag("editor_reminder_switch"),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 16.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 50.dp),
          shape = MaterialTheme.shapes.medium,
        ) {
          Text("Cancel", maxLines = 1)
        }
        Button(
          onClick = {
            if (title.trim().isEmpty()) {
              validationError = "Please enter a task title"
              return@Button
            }
            onSave(
              title,
              notes,
              priority,
              category,
              dueAtMillis,
              reminderEnabled,
              dailyReminderEnabled,
              dailyReminderHour,
              dailyReminderMinute,
            )
          },
          modifier = Modifier
            .weight(1.4f)
            .heightIn(min = 50.dp)
            .testTag("editor_save_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Text(if (editingTask == null) "Create task" else "Save changes", maxLines = 1)
        }
      }
    }
  }

  if (showDatePicker) {
    val initialUtcMillis = remember(dueAtMillis) {
      val localMillis = dueAtMillis ?: System.currentTimeMillis()
      val tz = TimeZone.getDefault()
      localMillis + tz.getOffset(localMillis)
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            val selectedUtc = datePickerState.selectedDateMillis
            if (selectedUtc != null) {
              val existingCal = Calendar.getInstance().apply {
                timeInMillis = dueAtMillis ?: defaultTodayAtHour(9, 0)
              }
              val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = selectedUtc
              }
              val merged = Calendar.getInstance().apply {
                set(
                  utcCal.get(Calendar.YEAR),
                  utcCal.get(Calendar.MONTH),
                  utcCal.get(Calendar.DAY_OF_MONTH),
                  existingCal.get(Calendar.HOUR_OF_DAY),
                  existingCal.get(Calendar.MINUTE),
                  0,
                )
                set(Calendar.MILLISECOND, 0)
              }
              val hadDeadline = dueAtMillis != null
              dueAtMillis = merged.timeInMillis
              if (!hadDeadline) {
                reminderEnabled = true
                onRequestNotificationPermission()
              }
            }
            showDatePicker = false
          },
        ) {
          Text("Apply")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }

  if (showTimePicker) {
    val baseCal = Calendar.getInstance().apply {
      timeInMillis = dueAtMillis ?: defaultTodayAtHour(9, 0)
    }
    val timePickerState = rememberTimePickerState(
      initialHour = baseCal.get(Calendar.HOUR_OF_DAY),
      initialMinute = baseCal.get(Calendar.MINUTE),
    )
    AlertDialog(
      onDismissRequest = { showTimePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            val cal = Calendar.getInstance().apply {
              timeInMillis = dueAtMillis ?: System.currentTimeMillis()
              set(Calendar.HOUR_OF_DAY, timePickerState.hour)
              set(Calendar.MINUTE, timePickerState.minute)
              set(Calendar.SECOND, 0)
              set(Calendar.MILLISECOND, 0)
            }
            val hadDeadline = dueAtMillis != null
            dueAtMillis = cal.timeInMillis
            if (!hadDeadline) {
              reminderEnabled = true
              onRequestNotificationPermission()
            }
            showTimePicker = false
          },
        ) {
          Text("Set time")
        }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
      },
      title = { Text("Select deadline time") },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = timePickerState)
        }
      },
    )
  }

  if (showDailyTimePicker) {
    val dailyTimeState = rememberTimePickerState(
      initialHour = dailyReminderHour,
      initialMinute = dailyReminderMinute,
    )
    AlertDialog(
      onDismissRequest = { showDailyTimePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            dailyReminderHour = dailyTimeState.hour
            dailyReminderMinute = dailyTimeState.minute
            showDailyTimePicker = false
          },
        ) {
          Text("Set time")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDailyTimePicker = false }) { Text("Cancel") }
      },
      title = { Text("Select daily reminder time") },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = dailyTimeState)
        }
      },
    )
  }
}

private fun defaultTodayAtHour(hour: Int, minute: Int): Long {
  val now = System.currentTimeMillis()
  val cal = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    if (timeInMillis <= now) {
      timeInMillis = now + 3_600_000L
    }
  }
  return cal.timeInMillis
}

private fun defaultTomorrowAtHour(hour: Int, minute: Int): Long {
  return defaultDaysFromNowAtHour(1, hour, minute)
}

private fun defaultDaysFromNowAtHour(days: Int, hour: Int, minute: Int): Long {
  return Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, days)
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }.timeInMillis
}
