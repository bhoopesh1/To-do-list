package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyTaskLogEntry
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.viewmodel.TaskMetricsCalculator

@Composable
fun JournalDailyTasksCard(
  dailyTasks: List<TaskItem>,
  dayKey: String,
  onToggleTaskComplete: (TaskItem, String) -> Unit,
  onToggleSubtaskComplete: (TaskItem, String, String) -> Unit,
  onToggleChildComplete: (TaskItem, String, String, String) -> Unit,
  onSaveDailyNote: (TaskItem, String, String) -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onNewDailyTask: () -> Unit,
  onOpenTaskJournal: ((TaskItem, SubtaskItem?) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var expanded by rememberSaveable { mutableStateOf(true) }
  val completedTodayCount = remember(dailyTasks, dayKey) {
    dailyTasks.count { TaskMetricsCalculator.isTaskCompletedForDay(it, dayKey) }
  }

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("journal_daily_tasks_card"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .clickable { expanded = !expanded },
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "TODAY'S DAILY TASKS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = if (dailyTasks.isEmpty()) {
              "No daily habits yet"
            } else {
              "$completedTodayCount of ${dailyTasks.size} done today"
            },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
        IconButton(
          onClick = { expanded = !expanded },
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = if (expanded) "Collapse daily tasks" else "Expand daily tasks",
          )
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (dailyTasks.isEmpty()) {
            Text(
              text = "Daily tasks repeat every day with streaks and daily notes, and stay here instead of cluttering your one-off task list.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            dailyTasks.forEach { task ->
              DailyTaskRowItem(
                task = task,
                dayKey = dayKey,
                onToggleTaskComplete = { onToggleTaskComplete(task, dayKey) },
                onToggleSubtaskComplete = { subId -> onToggleSubtaskComplete(task, subId, dayKey) },
                onToggleChildComplete = { subId, chId -> onToggleChildComplete(task, subId, chId, dayKey) },
                onSaveNote = { note -> onSaveDailyNote(task, dayKey, note) },
                onEditTask = { onEditTask(task) },
                onOpenTaskJournal = onOpenTaskJournal?.let { open -> { sub -> open(task, sub) } },
              )
            }
          }

          OutlinedButton(
            onClick = onNewDailyTask,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("journal_new_daily_task_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("New Daily Task")
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DailyTaskRowItem(
  task: TaskItem,
  dayKey: String,
  onToggleTaskComplete: () -> Unit,
  onToggleSubtaskComplete: (String) -> Unit,
  onToggleChildComplete: (String, String) -> Unit,
  onSaveNote: (String) -> Unit,
  onEditTask: () -> Unit,
  onOpenTaskJournal: ((SubtaskItem?) -> Unit)? = null,
) {
  val doneToday = TaskMetricsCalculator.isTaskCompletedForDay(task, dayKey)
  val streak = remember(task.dailyLogs, dayKey) {
    TaskMetricsCalculator.computeGeneralTaskStreak(task, dayKey)
  }
  val existingLog = remember(task.dailyLogs, dayKey) {
    TaskMetricsCalculator.getDailyLogForDay(task, dayKey)
  }
  var noteOpen by rememberSaveable(task.id, dayKey) { mutableStateOf(false) }
  var draftNote by rememberSaveable(task.id, dayKey, existingLog?.note) {
    mutableStateOf(existingLog?.note.orEmpty())
  }

  Surface(
    color = if (doneToday) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("daily_task_row_${task.id}"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .combinedClickable(
            onClick = {},
            onDoubleClick = onOpenTaskJournal?.let { open -> { open(null) } },
          ),
      ) {
        Checkbox(
          checked = doneToday,
          onCheckedChange = { onToggleTaskComplete() },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("daily_task_check_${task.id}"),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = task.title,
            style = MaterialTheme.typography.bodyMedium.copy(
              fontWeight = FontWeight.Medium,
              textDecoration = if (doneToday) TextDecoration.LineThrough else TextDecoration.None,
            ),
            color = if (doneToday) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (streak > 0) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Outlined.LocalFireDepartment,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                  text = "${streak}d",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            if (task.hasSubtasks) {
              val (d, tot) = TaskMetricsCalculator.getSubtaskProgressForDay(task, dayKey)
              Text(
                text = "$d/$tot steps",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        TextButton(
          onClick = { noteOpen = !noteOpen },
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Text(if (existingLog?.note.isNullOrBlank()) "Note" else "Edit note")
        }
        if (onOpenTaskJournal != null) {
          IconButton(
            onClick = { onOpenTaskJournal(null) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("daily_task_journal_${task.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.MenuBook,
              contentDescription = "Open journal for ${task.title}",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        IconButton(
          onClick = onEditTask,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("daily_task_edit_${task.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = "Edit ${task.title}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      if (task.subtasks.isNotEmpty()) {
        Column(
          modifier = Modifier.padding(start = 18.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          task.subtasks.forEach { sub ->
            val subDone = TaskMetricsCalculator.isSubtaskCompletedForDay(task, sub, dayKey)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                  onClick = { onToggleSubtaskComplete(sub.id) },
                  onDoubleClick = onOpenTaskJournal?.let { open -> { open(sub) } },
                ),
            ) {
              Checkbox(
                checked = subDone,
                onCheckedChange = { onToggleSubtaskComplete(sub.id) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              )
              Text(
                text = sub.title,
                style = MaterialTheme.typography.bodySmall.copy(
                  textDecoration = if (subDone) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = if (subDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
              )
              if (onOpenTaskJournal != null) {
                IconButton(
                  onClick = { onOpenTaskJournal(sub) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("daily_subtask_journal_${sub.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = "Open journal for ${sub.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                  )
                }
              }
            }
            if (sub.children.isNotEmpty()) {
              sub.children.forEach { ch ->
                val chDone = TaskMetricsCalculator.isChildCompletedForDay(task, sub.id, ch, dayKey)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp),
                ) {
                  Checkbox(
                    checked = chDone,
                    onCheckedChange = { onToggleChildComplete(sub.id, ch.id) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  )
                  Text(
                    text = ch.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                      textDecoration = if (chDone) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (chDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }
      }

      AnimatedVisibility(visible = noteOpen) {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          OutlinedTextField(
            value = draftNote,
            onValueChange = { if (it.length <= DailyTaskLogEntry.MAX_NOTE_LENGTH) draftNote = it },
            label = { Text("Today's note for ${task.title}") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            modifier = Modifier.fillMaxWidth(),
          ) {
            TextButton(
              onClick = { draftNote = existingLog?.note.orEmpty() },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Text("Reset")
            }
            Button(
              onClick = {
                onSaveNote(draftNote)
                noteOpen = false
              },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Text("Save note")
            }
          }
        }
      }
    }
  }
}
