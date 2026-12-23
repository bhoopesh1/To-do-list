package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockFormatters
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AimAndCalendarCalculators
import com.example.viewmodel.TaskMetricsCalculator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyCompletedSheet(
  dayKey: String,
  tasks: List<TaskItem>,
  onDismiss: () -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onOpenTaskJournal: ((TaskItem, SubtaskItem?) -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val breakdown = remember(tasks, dayKey) {
    AimAndCalendarCalculators.buildCompletedItemsForDay(tasks, dayKey)
  }
  val titleLabel = remember(dayKey) {
    val parsed = TimeBlockFormatters.parseDayKey(dayKey)
    if (parsed != null) {
      val cal = Calendar.getInstance().apply {
        set(parsed.first, parsed.second, parsed.third, 12, 0, 0)
      }
      SimpleDateFormat("EEEE, MMM d, yyyy", Locale.US).format(cal.time)
    } else dayKey
  }
  val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.US) }
  val taskAndCheckInCount = breakdown.completedTasks.size + breakdown.dailyCheckIns.size
  val subtaskCount = breakdown.completedSubtasks.size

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
        .padding(horizontal = 20.dp, vertical = 8.dp)
        .testTag("weekly_completed_sheet"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = titleLabel,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$taskAndCheckInCount ${if (taskAndCheckInCount == 1) "task / check-in" else "tasks & check-ins"} · $subtaskCount ${if (subtaskCount == 1) "subtask" else "subtasks"}",
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("weekly_completed_close"),
        ) {
          Icon(Icons.Outlined.Close, contentDescription = "Close completed summary")
        }
      }

      if (breakdown.totalCount == 0) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(24.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(28.dp),
            )
            Text(
              text = "No completed items recorded",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Completed tasks, Daily check-ins, and finished subtasks for this day appear here.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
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
          if (breakdown.completedTasks.isNotEmpty()) {
            item(key = "header_tasks") {
              Text(
                text = "Completed Tasks (${breakdown.completedTasks.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            items(items = breakdown.completedTasks, key = { "ct_${it.id}" }) { task ->
              val effPrio = TaskMetricsCalculator.resolveEffectiveTaskPriority(task)
              val doneAt = task.completedAtMillis ?: task.updatedAt?.toDate()?.time
              val doneTime = doneAt?.let { timeFormat.format(Date(it)) }
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(20.dp)
                      .clip(RoundedCornerShape(6.dp))
                      .background(MaterialTheme.colorScheme.secondary),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Completed",
                      tint = MaterialTheme.colorScheme.onSecondary,
                      modifier = Modifier.size(13.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = task.title,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = listOfNotNull(
                        effPrio.label,
                        TaskMetricsCalculator.formatTaskCategoryDisplay(task.category, task.taskType),
                        doneTime,
                      ).joinToString(" · "),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (onOpenTaskJournal != null) {
                    IconButton(
                      onClick = { onOpenTaskJournal(task, null) },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(
                        Icons.Outlined.MenuBook,
                        contentDescription = "Open journal for ${task.title}",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  IconButton(
                    onClick = { onEditTask(task) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(
                      Icons.Outlined.Edit,
                      contentDescription = "Edit ${task.title}",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }

          if (breakdown.dailyCheckIns.isNotEmpty()) {
            item(key = "header_daily") {
              Text(
                text = "Daily Check-ins (${breakdown.dailyCheckIns.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            items(items = breakdown.dailyCheckIns, key = { "dc_${it.task.id}" }) { entry ->
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Repeat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = entry.task.title,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (entry.note.isNotBlank()) {
                      Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                  if (onOpenTaskJournal != null) {
                    IconButton(
                      onClick = { onOpenTaskJournal(entry.task, null) },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(
                        Icons.Outlined.MenuBook,
                        contentDescription = "Open journal for ${entry.task.title}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          if (breakdown.completedSubtasks.isNotEmpty()) {
            item(key = "header_subtasks") {
              Text(
                text = "Completed Subtasks (${breakdown.completedSubtasks.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            items(items = breakdown.completedSubtasks, key = { "cs_${it.key}" }) { item ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(18.dp)
                      .clip(RoundedCornerShape(5.dp))
                      .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Subtask completed",
                      tint = MaterialTheme.colorScheme.onSecondary,
                      modifier = Modifier.size(12.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = item.subtask.title,
                      style = MaterialTheme.typography.bodyMedium,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${item.parentTask.title}${if (item.isDaily) " · Daily" else ""}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (onOpenTaskJournal != null) {
                    IconButton(
                      onClick = { onOpenTaskJournal(item.parentTask, item.subtask) },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(
                        Icons.Outlined.MenuBook,
                        contentDescription = "Open journal for ${item.subtask.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}
