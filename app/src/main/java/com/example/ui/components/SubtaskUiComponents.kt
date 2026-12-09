package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SubtaskItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar
import java.util.TimeZone

@Composable
fun TaskSubtaskProgressRow(
  completedCount: Int,
  totalCount: Int,
  progress: Float,
  percent: Int,
  taskId: String? = null,
  modifier: Modifier = Modifier,
) {
  if (totalCount <= 0) return

  val animatedProgress by animateFloatAsState(
    targetValue = progress.coerceIn(0f, 1f),
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "subtaskProgressFill",
  )
  val isAllDone = completedCount >= totalCount
  val fillColor by animateColorAsState(
    targetValue = if (isAllDone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
    animationSpec = tween(durationMillis = 180),
    label = "subtaskProgressColor",
  )

  val baseModifier = if (taskId != null) {
    modifier.testTag("task_progress_$taskId")
  } else {
    modifier
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = baseModifier.fillMaxWidth(),
  ) {
    Box(
      modifier = Modifier
        .weight(1f)
        .height(6.dp)
        .clip(RoundedCornerShape(50))
        .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
      if (animatedProgress > 0.005f) {
        Box(
          modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(animatedProgress)
            .clip(RoundedCornerShape(50))
            .background(fillColor),
        )
      }
    }

    Text(
      text = "$completedCount/$totalCount · $percent%",
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = if (isAllDone) FontWeight.SemiBold else FontWeight.Medium,
      ),
      color = if (isAllDone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      softWrap = false,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtaskReminderPickerDialog(
  subtask: SubtaskItem,
  onConfirm: (dueAtMillis: Long?, reminderEnabled: Boolean) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onDismiss: () -> Unit,
) {
  var dueAtMillis by remember(subtask.id) { mutableStateOf(subtask.dueAtMillis) }
  var reminderEnabled by remember(subtask.id) {
    mutableStateOf(subtask.reminderEnabled && subtask.dueAtMillis != null)
  }
  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Subtask reminder",
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      ) {
        Text(
          text = subtask.title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = if (reminderEnabled && dueAtMillis != null) {
                  Icons.Outlined.NotificationsActive
                } else {
                  Icons.Outlined.NotificationsOff
                },
                contentDescription = null,
                tint = if (reminderEnabled && dueAtMillis != null) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = TaskMetricsCalculator.formatDueLabel(dueAtMillis) ?: "No reminder time set",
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
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("subtask_reminder_clear"),
              ) {
                Icon(Icons.Outlined.Clear, contentDescription = "Clear subtask reminder")
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          FilterChip(
            selected = false,
            onClick = {
              dueAtMillis = System.currentTimeMillis() + 3_600_000L
              reminderEnabled = true
              onRequestNotificationPermission()
            },
            label = { Text("In 1 hour") },
          )
          FilterChip(
            selected = false,
            onClick = {
              dueAtMillis = defaultSubtaskTodayAt(18, 0)
              reminderEnabled = true
              onRequestNotificationPermission()
            },
            label = { Text("Today 6 PM") },
          )
          FilterChip(
            selected = false,
            onClick = {
              dueAtMillis = defaultSubtaskTomorrowAt(9, 0)
              reminderEnabled = true
              onRequestNotificationPermission()
            },
            label = { Text("Tomorrow 9 AM") },
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = { showDatePicker = true },
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("subtask_reminder_date_btn"),
          ) {
            Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Date", maxLines = 1)
          }
          OutlinedButton(
            onClick = {
              if (dueAtMillis == null) {
                dueAtMillis = defaultSubtaskTodayAt(18, 0)
              }
              showTimePicker = true
            },
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("subtask_reminder_time_btn"),
          ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Time", maxLines = 1)
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Push notification alert",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Switch(
            checked = reminderEnabled && dueAtMillis != null,
            enabled = dueAtMillis != null,
            onCheckedChange = { checked ->
              reminderEnabled = checked
              if (checked) onRequestNotificationPermission()
            },
            modifier = Modifier.testTag("subtask_reminder_enable_switch"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (reminderEnabled && dueAtMillis != null) {
            onRequestNotificationPermission()
          }
          onConfirm(dueAtMillis, reminderEnabled && dueAtMillis != null)
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("subtask_reminder_save_btn"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("Cancel")
      }
    },
  )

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
                timeInMillis = dueAtMillis ?: defaultSubtaskTodayAt(9, 0)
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
              dueAtMillis = merged.timeInMillis
              reminderEnabled = true
              onRequestNotificationPermission()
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
      timeInMillis = dueAtMillis ?: defaultSubtaskTodayAt(9, 0)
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
            dueAtMillis = cal.timeInMillis
            reminderEnabled = true
            onRequestNotificationPermission()
            showTimePicker = false
          },
        ) {
          Text("Set time")
        }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
      },
      title = { Text("Select reminder time") },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = timePickerState)
        }
      },
    )
  }
}

private fun defaultSubtaskTodayAt(hour: Int, minute: Int): Long {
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

private fun defaultSubtaskTomorrowAt(hour: Int, minute: Int): Long {
  return Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, 1)
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }.timeInMillis
}
