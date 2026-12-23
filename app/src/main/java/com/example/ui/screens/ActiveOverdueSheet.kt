package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockFormatters
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar
import java.util.TimeZone

enum class ActiveOverdueSheetTab(val label: String) {
  ACTIVE("Active Today"),
  OVERDUE("Overdue"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ActiveOverdueSheet(
  initialTab: ActiveOverdueSheetTab,
  allTasks: List<TaskItem>,
  onDismiss: () -> Unit,
  onToggleComplete: (TaskItem) -> Unit,
  onToggleSubtask: (TaskItem, String) -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onMoveToActive: (TaskItem, Long) -> Unit,
  onOpenTaskJournal: ((TaskItem, SubtaskItem?) -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
  var rescheduleTarget by remember { mutableStateOf<TaskItem?>(null) }
  val now = System.currentTimeMillis()
  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis(now) }

  val activeTodayTasks = remember(allTasks, now) {
    TaskMetricsCalculator.sortTasks(allTasks.filter { TaskMetricsCalculator.isTaskToday(it, now) })
  }
  val overdueTasks = remember(allTasks, now) {
    TaskMetricsCalculator.sortTasks(allTasks.filter { TaskMetricsCalculator.isOverdue(it, now) })
  }
  val shownTasks = if (selectedTab == ActiveOverdueSheetTab.ACTIVE) activeTodayTasks else overdueTasks

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Task Overview",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        TextButton(onClick = onDismiss) { Text("Done") }
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        ActiveOverdueSheetTab.entries.forEachIndexed { index, tab ->
          val count = if (tab == ActiveOverdueSheetTab.ACTIVE) activeTodayTasks.size else overdueTasks.size
          SegmentedButton(
            selected = selectedTab == tab,
            onClick = { selectedTab = tab },
            shape = SegmentedButtonDefaults.itemShape(index, ActiveOverdueSheetTab.entries.size),
            modifier = Modifier.testTag("active_overdue_tab_${tab.name.lowercase()}"),
          ) {
            Text("${tab.label} ($count)", maxLines = 1)
          }
        }
      }

      if (shownTasks.isEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(24.dp),
          ) {
            Icon(
              imageVector = if (selectedTab == ActiveOverdueSheetTab.OVERDUE) Icons.Outlined.CheckCircle else Icons.Outlined.CalendarToday,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(32.dp),
            )
            Text(
              text = if (selectedTab == ActiveOverdueSheetTab.OVERDUE) "No overdue tasks!" else "Nothing active for today.",
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp),
        ) {
          items(shownTasks, key = { it.id }) { task ->
            val isOverdue = selectedTab == ActiveOverdueSheetTab.OVERDUE
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(
                1.dp,
                if (isOverdue) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
              ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                      onClick = { onEditTask(task) },
                      onDoubleClick = onOpenTaskJournal?.let { open ->
                        { open(task, null) }
                      },
                    ),
                ) {
                  val isCompletedToday = TaskMetricsCalculator.isTaskCompletedForDay(task, todayKey)
                  val canCompleteToday = !task.hasSubtasks || !TaskMetricsCalculator.hasIncompleteSubtasksForDay(task, todayKey)
                  Checkbox(
                    checked = isCompletedToday,
                    enabled = canCompleteToday,
                    onCheckedChange = { onToggleComplete(task) },
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = task.title,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val dueLabel = if (task.isGeneral) {
                      val streak = TaskMetricsCalculator.computeGeneralTaskStreak(task, todayKey)
                      if (streak > 0) "Daily · ${streak}d streak" else "Daily"
                    } else {
                      TaskMetricsCalculator.formatDueLabel(task.dueAtMillis)
                    }
                    if (dueLabel != null) {
                      Text(
                        text = dueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                          isOverdue -> MaterialTheme.colorScheme.error
                          task.isGeneral -> MaterialTheme.colorScheme.primary
                          else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                      )
                    }
                  }
                  if (onOpenTaskJournal != null) {
                    IconButton(onClick = { onOpenTaskJournal(task, null) }) {
                      Icon(
                        Icons.Outlined.MenuBook,
                        contentDescription = "Open progress journal for ${task.title}",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  IconButton(onClick = { onEditTask(task) }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit task", modifier = Modifier.size(18.dp))
                  }
                  IconButton(onClick = { onDeleteTask(task) }) {
                    Icon(
                      Icons.Outlined.DeleteOutline,
                      contentDescription = "Delete task",
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }

                if (task.hasSubtasks) {
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                  task.subtasks.forEach { sub ->
                    val subDone = TaskMetricsCalculator.isSubtaskCompletedForDay(task, sub, todayKey)
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                          onClick = { onToggleSubtask(task, sub.id) },
                          onDoubleClick = onOpenTaskJournal?.let { open ->
                            { open(task, sub) }
                          },
                        )
                        .padding(start = 12.dp),
                    ) {
                      Checkbox(
                        checked = subDone,
                        onCheckedChange = { onToggleSubtask(task, sub.id) },
                      )
                      Text(
                        text = sub.title,
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = if (subDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (subDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      if (onOpenTaskJournal != null) {
                        IconButton(onClick = { onOpenTaskJournal(task, sub) }) {
                          Icon(
                            Icons.Outlined.MenuBook,
                            contentDescription = "Open journal for ${sub.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                    }
                  }
                }

                if (isOverdue) {
                  Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    OutlinedButton(
                      onClick = { rescheduleTarget = task },
                      modifier = Modifier.testTag("move_to_active_button_${task.id}"),
                    ) {
                      Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Move to Active")
                    }
                  }
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }

  rescheduleTarget?.let { target ->
    MoveToActiveDialog(
      taskTitle = target.title,
      onDismiss = { rescheduleTarget = null },
      onConfirm = { newDueMillis ->
        onMoveToActive(target, newDueMillis)
        rescheduleTarget = null
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToActiveDialog(
  taskTitle: String,
  onDismiss: () -> Unit,
  onConfirm: (Long) -> Unit,
) {
  val todayCal = remember {
    Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, 23)
      set(Calendar.MINUTE, 59)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
  }
  var selectedYear by remember { mutableStateOf(todayCal.get(Calendar.YEAR)) }
  var selectedMonth by remember { mutableStateOf(todayCal.get(Calendar.MONTH)) }
  var selectedDay by remember { mutableStateOf(todayCal.get(Calendar.DAY_OF_MONTH)) }
  var selectedHour by remember { mutableStateOf(23) }
  var selectedMinute by remember { mutableStateOf(59) }
  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }

  val dateLabel = remember(selectedYear, selectedMonth, selectedDay) {
    "%04d-%02d-%02d".format(selectedYear, selectedMonth + 1, selectedDay)
  }
  val timeLabel = remember(selectedHour, selectedMinute) {
    TaskMetricsCalculator.formatTimeOfDay(selectedHour, selectedMinute)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("Move to Active")
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Reschedule \"$taskTitle\" to today or a future date (defaults to 11:59 PM).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
          onClick = { showDatePicker = true },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Date: $dateLabel")
        }
        OutlinedButton(
          onClick = { showTimePicker = true },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Time: $timeLabel")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val newMillis = TaskMetricsCalculator.combineDateTimeDefaultEndOfDay(
            year = selectedYear,
            zeroBasedMonth = selectedMonth,
            dayOfMonth = selectedDay,
            hour = selectedHour,
            minute = selectedMinute,
          )
          onConfirm(newMillis)
        },
        modifier = Modifier.testTag("confirm_move_to_active_button"),
      ) {
        Text("Move")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )

  if (showDatePicker) {
    val initUtc = remember(selectedYear, selectedMonth, selectedDay) {
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(selectedYear, selectedMonth, selectedDay)
      }.timeInMillis
    }
    val dpState = rememberDatePickerState(initialSelectedDateMillis = initUtc)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            dpState.selectedDateMillis?.let { millis ->
              val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
              selectedYear = cal.get(Calendar.YEAR)
              selectedMonth = cal.get(Calendar.MONTH)
              selectedDay = cal.get(Calendar.DAY_OF_MONTH)
            }
            showDatePicker = false
          },
        ) { Text("OK") }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = dpState)
    }
  }

  if (showTimePicker) {
    val tpState = rememberTimePickerState(
      initialHour = selectedHour,
      initialMinute = selectedMinute,
      is24Hour = false,
    )
    AlertDialog(
      onDismissRequest = { showTimePicker = false },
      title = { Text("Select deadline time") },
      text = { TimePicker(state = tpState) },
      confirmButton = {
        TextButton(
          onClick = {
            selectedHour = tpState.hour
            selectedMinute = tpState.minute
            showTimePicker = false
          },
        ) { Text("Set time") }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
      },
    )
  }
}
