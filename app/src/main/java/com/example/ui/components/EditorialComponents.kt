package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DailyTaskLogEntry
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.ThemeMode
import com.example.data.model.TimeBlockFormatters
import com.example.ui.theme.LocalPriorityPalette
import com.example.viewmodel.TaskMetricsCalculator

@Composable
fun priorityAccentColor(priority: TaskPriority): Color {
  val palette = LocalPriorityPalette.current
  return when (priority) {
    TaskPriority.HIGH -> palette.high
    TaskPriority.MEDIUM -> palette.medium
    TaskPriority.LOW -> palette.low
  }
}

@Composable
fun priorityContainerColor(priority: TaskPriority): Color {
  val palette = LocalPriorityPalette.current
  return when (priority) {
    TaskPriority.HIGH -> palette.highContainer
    TaskPriority.MEDIUM -> palette.mediumContainer
    TaskPriority.LOW -> palette.lowContainer
  }
}

@Composable
fun priorityOnContainerColor(priority: TaskPriority): Color {
  val palette = LocalPriorityPalette.current
  return when (priority) {
    TaskPriority.HIGH -> palette.onHighContainer
    TaskPriority.MEDIUM -> palette.onMediumContainer
    TaskPriority.LOW -> palette.onLowContainer
  }
}

@Composable
fun SyncStatusPill(
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val (icon, label, accessibilityLabel, containerColor, contentColor) = when {
    isGuest -> Quint(
      Icons.Outlined.PersonOutline,
      "Guest",
      "Guest mode · Saved on device",
      MaterialTheme.colorScheme.surfaceVariant,
      MaterialTheme.colorScheme.onSurfaceVariant,
    )
    !isOnline -> Quint(
      Icons.Outlined.CloudOff,
      "Offline",
      "Offline · Saved locally",
      MaterialTheme.colorScheme.tertiaryContainer,
      MaterialTheme.colorScheme.onTertiaryContainer,
    )
    hasPendingWrites -> Quint(
      Icons.Outlined.Sync,
      "Syncing",
      "Syncing changes",
      MaterialTheme.colorScheme.primaryContainer,
      MaterialTheme.colorScheme.onPrimaryContainer,
    )
    else -> Quint(
      Icons.Outlined.CloudDone,
      "Synced",
      "Cloud synced",
      MaterialTheme.colorScheme.secondaryContainer,
      MaterialTheme.colorScheme.onSecondaryContainer,
    )
  }

  Surface(
    color = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(50),
    modifier = modifier
      .semantics { contentDescription = accessibilityLabel }
      .testTag("sync_status_pill"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(13.dp),
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

private data class Quint<A, B, C, D, E>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
  val fifth: E,
)

@Composable
fun QuickThemeIconButton(
  themeMode: ThemeMode,
  onCycleTheme: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (icon, description) = when (themeMode) {
    ThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness to "Theme: System (tap to switch)"
    ThemeMode.LIGHT -> Icons.Outlined.LightMode to "Theme: Light (tap to switch)"
    ThemeMode.DARK -> Icons.Outlined.DarkMode to "Theme: Dark (tap to switch)"
  }
  IconButton(
    onClick = onCycleTheme,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .testTag("quick_theme_toggle"),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = description,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

private val BADGE_SHAPE = RoundedCornerShape(8.dp)

@Composable
fun PriorityBadge(
  priority: TaskPriority,
  modifier: Modifier = Modifier,
) {
  val contentColor = priorityOnContainerColor(priority)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .background(priorityContainerColor(priority), BADGE_SHAPE)
      .padding(horizontal = 8.dp, vertical = 3.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.Flag,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(12.dp),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = priority.label,
      style = MaterialTheme.typography.labelMedium,
      color = contentColor,
    )
  }
}

@Composable
fun CategoryBadge(
  category: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = category,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier
      .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), BADGE_SHAPE)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, BADGE_SHAPE)
      .padding(horizontal = 8.dp, vertical = 3.dp),
  )
}

@Composable
fun AimBadge(
  aimTitle: String,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val shape = BADGE_SHAPE
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .clip(shape)
      .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f), shape)
      .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f), shape)
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .padding(horizontal = 7.dp, vertical = 2.dp),
  ) {
    Icon(
      imageVector = Icons.Outlined.Link,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onTertiaryContainer,
      modifier = Modifier.size(12.dp),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = aimTitle,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onTertiaryContainer,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.widthIn(max = 150.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun EditorialTaskCard(
  task: TaskItem,
  dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  isSelected: Boolean = false,
  isScheduledInBlock: Boolean = false,
  aimTitle: String? = null,
  onAimClick: (() -> Unit)? = null,
  onToggleComplete: () -> Unit,
  onToggleSubtask: ((String) -> Unit)? = null,
  onToggleSubtaskChild: ((subtaskId: String, childId: String) -> Unit)? = null,
  onSaveDailyLogNote: ((String) -> Unit)? = null,
  onAddSubtask: ((String) -> Unit)? = null,
  onMoveSubtask: ((Int, Int) -> Unit)? = null,
  onEditSubtaskReminder: ((SubtaskItem) -> Unit)? = null,
  onEditSubtaskDetail: ((SubtaskItem) -> Unit)? = null,
  onScheduleSubtaskAsBlock: ((SubtaskItem) -> Unit)? = null,
  onAddToTimeBlock: (() -> Unit)? = null,
  onOpenTaskJournal: ((SubtaskItem?) -> Unit)? = null,
  journalLogCount: Int = 0,
  subtaskLogCounts: Map<String, Int> = emptyMap(),
  onSingleTap: (() -> Unit)? = null,
  onClick: () -> Unit,
  onDelete: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val isGeneral = task.isGeneral
  val isCompletedToday = remember(task, dayKey) {
    TaskMetricsCalculator.isTaskCompletedForDay(task, dayKey)
  }
  val effectivePriority = remember(task) {
    TaskMetricsCalculator.resolveEffectiveTaskPriority(task)
  }
  val accentColor = priorityAccentColor(effectivePriority)
  val overdue = remember(task.completed, task.dueAtMillis, task.taskType) {
    TaskMetricsCalculator.isOverdue(task)
  }
  val dueLabel = remember(task.dueAtMillis, isGeneral) {
    if (isGeneral) null else TaskMetricsCalculator.formatDueLabel(task.dueAtMillis)
  }
  val dailyTimeLabel = remember(task.dailyReminderEnabled, task.dailyReminderHour, task.dailyReminderMinute, isGeneral) {
    if (!isGeneral && task.dailyReminderEnabled) {
      TaskMetricsCalculator.formatTimeOfDay(task.dailyReminderHour, task.dailyReminderMinute)
    } else null
  }
  val generalStreak = remember(task, dayKey) {
    if (isGeneral) TaskMetricsCalculator.computeGeneralTaskStreak(task, dayKey) else 0
  }
  val todayLogNote = remember(task, dayKey) {
    if (isGeneral) TaskMetricsCalculator.getDailyLogForDay(task, dayKey)?.note.orEmpty() else ""
  }
  val (doneSubtasks, totalSubtasks) = remember(task, dayKey) {
    TaskMetricsCalculator.getSubtaskProgressForDay(task, dayKey)
  }
  val subtaskProgress = if (totalSubtasks == 0) 0f else (doneSubtasks.toFloat() / totalSubtasks.toFloat()).coerceIn(0f, 1f)
  val subtaskPercent = if (totalSubtasks == 0) 0 else kotlin.math.round(subtaskProgress * 100f).toInt().coerceIn(0, 100)

  var subtasksExpanded by rememberSaveable(task.id) {
    mutableStateOf(task.hasSubtasks && !isCompletedToday)
  }
  var reorderMode by rememberSaveable(task.id) { mutableStateOf(false) }
  var inlineSubtaskDraft by remember(task.id) { mutableStateOf("") }
  var showDailyNoteEditor by rememberSaveable(task.id, dayKey) { mutableStateOf(false) }
  var dailyNoteDraft by remember(task.id, dayKey, todayLogNote) { mutableStateOf(todayLogNote) }

  val haptic = LocalHapticFeedback.current
  val targetBorderColor = if (isSelected) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.outlineVariant
  }
  val borderColor by animateColorAsState(
    targetValue = targetBorderColor,
    animationSpec = tween(durationMillis = 150),
    label = "taskBorderColor",
  )
  val targetContainerColor = if (isCompletedToday) {
    MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerLowest
  }
  val containerColor by animateColorAsState(
    targetValue = targetContainerColor,
    animationSpec = tween(durationMillis = 160),
    label = "taskContainerColor",
  )

  val cardShape = RoundedCornerShape(14.dp)
  Card(
    modifier = modifier
      .fillMaxWidth()
      .clip(cardShape)
      .combinedClickable(
        onClick = {
          if (onSingleTap != null) {
            onSingleTap()
          } else if (task.hasSubtasks || onAddSubtask != null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            subtasksExpanded = !subtasksExpanded
          }
        },
        onDoubleClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          if (onOpenTaskJournal != null) {
            onOpenTaskJournal(null)
          } else {
            onClick()
          }
        },
      )
      .testTag("task_card_${task.id}"),
    shape = cardShape,
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
      ) {
        // Classic Todoist / TickTick circular priority checkbox (48dp accessible hit target)
        val checkProgress by animateFloatAsState(
          targetValue = if (isCompletedToday) 1f else 0f,
          animationSpec = tween(durationMillis = 130),
          label = "checkProgress",
        )
        val checkScale by animateFloatAsState(
          targetValue = if (isCompletedToday) 1f else 0.94f,
          animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
          ),
          label = "checkScale",
        )
        val primaryColor = MaterialTheme.colorScheme.primary
        val ringTint = if (isCompletedToday) primaryColor else accentColor

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
              role = Role.Checkbox,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleComplete()
              },
            )
            .semantics {
              contentDescription = if (isCompletedToday) {
                "Mark ${task.title} incomplete"
              } else {
                "Mark ${task.title} complete"
              }
            }
            .testTag("task_checkbox_${task.id}"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(22.dp)
              .graphicsLayer {
                scaleX = checkScale
                scaleY = checkScale
              }
              .drawBehind {
                val border = lerp(ringTint, primaryColor, checkProgress)
                if (checkProgress > 0.01f) {
                  drawCircle(color = primaryColor.copy(alpha = checkProgress))
                } else {
                  drawCircle(color = ringTint.copy(alpha = 0.12f))
                }
                drawCircle(
                  color = border,
                  style = Stroke(width = 2.dp.toPx()),
                )
              },
          ) {
            if (isCompletedToday) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }

        Column(
          modifier = Modifier
            .weight(1f)
            .padding(top = 6.dp, bottom = 2.dp),
        ) {
          Text(
            text = task.title,
            style = MaterialTheme.typography.titleMedium.copy(
              textDecoration = if (isCompletedToday) TextDecoration.LineThrough else TextDecoration.None,
            ),
            color = if (isCompletedToday) {
              MaterialTheme.colorScheme.onSurfaceVariant
            } else {
              MaterialTheme.colorScheme.onBackground
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          if (task.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = task.notes,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (task.hasSubtasks) {
            Spacer(modifier = Modifier.height(6.dp))
            TaskSubtaskProgressRow(
              completedCount = doneSubtasks,
              totalCount = totalSubtasks,
              progress = subtaskProgress,
              percent = subtaskPercent,
              taskId = task.id,
            )
          }

          Spacer(modifier = Modifier.height(6.dp))

          // Clean, scannable metadata row (To-Do list style)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (isGeneral) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), BADGE_SHAPE)
                  .padding(horizontal = 7.dp, vertical = 2.dp)
                  .testTag("task_general_badge_${task.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Repeat,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = "Daily routine",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  maxLines = 1,
                )
              }
              if (generalStreak > 0) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f), BADGE_SHAPE)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
                    .testTag("task_streak_badge_${task.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.LocalFireDepartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(11.dp),
                  )
                  Spacer(modifier = Modifier.width(2.dp))
                  Text(
                    text = "${generalStreak}d streak",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 1,
                  )
                }
              }
            }

            if (task.priorityBySubtasks) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .background(priorityContainerColor(effectivePriority), BADGE_SHAPE)
                  .padding(horizontal = 7.dp, vertical = 2.dp),
              ) {
                Text(
                  text = "${effectivePriority.label} · Auto (${task.totalSubtaskSteps})",
                  style = MaterialTheme.typography.labelSmall,
                  color = priorityOnContainerColor(effectivePriority),
                  maxLines = 1,
                )
              }
            }

            if (dueLabel != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 2.dp),
              ) {
                Icon(
                  imageVector = if (task.reminderEnabled && !isCompletedToday) {
                    Icons.Outlined.NotificationsActive
                  } else {
                    Icons.Outlined.Schedule
                  },
                  contentDescription = null,
                  tint = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = if (task.dailyReminderEnabled || task.dailyReminderRandomEnabled) "Deadline: $dueLabel" else dueLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            if (isGeneral && onSaveDailyLogNote != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .clip(BADGE_SHAPE)
                  .background(
                    if (showDailyNoteEditor || todayLogNote.isNotBlank()) {
                      MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    } else {
                      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                  )
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showDailyNoteEditor = !showDailyNoteEditor
                  }
                  .padding(horizontal = 7.dp, vertical = 2.dp)
                  .testTag("task_daily_note_toggle_${task.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Edit,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = if (todayLogNote.isNotBlank()) "Today's note" else "Log note",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                )
              }
            }

            if (task.hasSubtasks || onAddSubtask != null) {
              val subtaskBg = if (subtasksExpanded) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
              } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
              }
              val subtaskFg = if (subtasksExpanded) {
                MaterialTheme.colorScheme.onPrimaryContainer
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .clip(BADGE_SHAPE)
                  .background(subtaskBg)
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    subtasksExpanded = !subtasksExpanded
                  }
                  .padding(horizontal = 7.dp, vertical = 2.dp)
                  .testTag("task_subtasks_toggle_${task.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Checklist,
                  contentDescription = null,
                  tint = subtaskFg,
                  modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = if (task.hasSubtasks) {
                    "$doneSubtasks/$totalSubtasks"
                  } else {
                    "Subtasks"
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = subtaskFg,
                  maxLines = 1,
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                  imageVector = if (subtasksExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = if (subtasksExpanded) "Collapse subtasks" else "Expand subtasks",
                  tint = subtaskFg,
                  modifier = Modifier.size(13.dp),
                )
              }
            }

            if (isScheduledInBlock) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .background(MaterialTheme.colorScheme.secondaryContainer, BADGE_SHAPE)
                  .padding(horizontal = 7.dp, vertical = 2.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ViewDay,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = "In blocks",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                )
              }
            }

            if (dailyTimeLabel != null) {
              val dailyContentColor = MaterialTheme.colorScheme.onPrimaryContainer
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .background(MaterialTheme.colorScheme.primaryContainer, BADGE_SHAPE)
                  .padding(horizontal = 7.dp, vertical = 2.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Repeat,
                  contentDescription = null,
                  tint = dailyContentColor,
                  modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = dailyTimeLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = dailyContentColor,
                  maxLines = 1,
                )
              }
            }

            if (task.dailyReminderRandomEnabled) {
              val randomContentColor = MaterialTheme.colorScheme.onSecondaryContainer
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .background(MaterialTheme.colorScheme.secondaryContainer, BADGE_SHAPE)
                  .padding(horizontal = 7.dp, vertical = 2.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Shuffle,
                  contentDescription = null,
                  tint = randomContentColor,
                  modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = "Random ${task.dailyReminderRandomCount}×/day",
                  style = MaterialTheme.typography.labelSmall,
                  color = randomContentColor,
                  maxLines = 1,
                )
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(vertical = 2.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(6.dp)
                  .background(accentColor, CircleShape),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = task.category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            if (!aimTitle.isNullOrBlank()) {
              AimBadge(
                aimTitle = aimTitle,
                onClick = onAimClick,
              )
            }

            if (journalLogCount > 0 && onOpenTaskJournal != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .clip(BADGE_SHAPE)
                  .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f))
                  .clickable { onOpenTaskJournal(null) }
                  .padding(horizontal = 7.dp, vertical = 2.dp)
                  .testTag("task_journal_badge_${task.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.MenuBook,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = "$journalLogCount ${if (journalLogCount == 1) "log" else "logs"}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                )
              }
            }
          }
        }

        if (onOpenTaskJournal != null) {
          IconButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onOpenTaskJournal(null)
            },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("task_open_journal_${task.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.MenuBook,
              contentDescription = "Open progress journal for ${task.title}",
              tint = if (journalLogCount > 0) {
                MaterialTheme.colorScheme.secondary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            )
          }
        }

        if (onAddToTimeBlock != null) {
          IconButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onAddToTimeBlock()
            },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("task_add_block_${task.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.ViewDay,
              contentDescription = if (isScheduledInBlock) {
                "Add another time block for ${task.title}"
              } else {
                "Add ${task.title} to time block"
              },
              tint = if (isScheduledInBlock) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            )
          }
        }

        if (onDelete != null) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("task_delete_${task.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete ${task.title}",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Inline Daily Log Note Editor for General tasks
      AnimatedVisibility(visible = isGeneral && showDailyNoteEditor && onSaveDailyLogNote != null) {
        Column(
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 52.dp, end = 14.dp, bottom = 8.dp),
        ) {
          OutlinedTextField(
            value = dailyNoteDraft,
            onValueChange = { if (it.length <= DailyTaskLogEntry.MAX_NOTE_LENGTH) dailyNoteDraft = it },
            label = { Text("Today's progress note ($dayKey)") },
            placeholder = { Text("Write a quick check-in for today...") },
            minLines = 1,
            maxLines = 3,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("task_daily_note_input_${task.id}"),
          )
          Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Button(
              onClick = {
                onSaveDailyLogNote?.invoke(dailyNoteDraft)
                showDailyNoteEditor = false
              },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("task_daily_note_save_${task.id}"),
            ) {
              Text("Save note", maxLines = 1)
            }
          }
        }
      }

      // Inline Expandable Subtask Checklist (TickTick / Todoist / Microsoft To Do style)
      AnimatedVisibility(visible = subtasksExpanded && (task.hasSubtasks || onAddSubtask != null)) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 52.dp, end = 14.dp, bottom = 10.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
          Spacer(modifier = Modifier.height(6.dp))

          if (task.subtasks.size > 1 && onMoveSubtask != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.End,
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            ) {
              Surface(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  reorderMode = !reorderMode
                },
                color = if (reorderMode) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                contentColor = if (reorderMode) {
                  MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
                shape = BADGE_SHAPE,
                modifier = Modifier.testTag("task_subtasks_reorder_toggle_${task.id}"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = if (reorderMode) "Done" else "Reorder",
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
              }
            }
          }

          task.subtasks.forEachIndexed { index, subtask ->
            val subCompleted = remember(task, subtask, dayKey) {
              TaskMetricsCalculator.isSubtaskCompletedForDay(task, subtask, dayKey)
            }
            val subDueLabel = remember(subtask.dueAtMillis, isGeneral) {
              if (isGeneral) null else TaskMetricsCalculator.formatDueLabel(subtask.dueAtMillis)
            }
            val subHasActiveReminder = !isGeneral && subtask.reminderEnabled && subtask.dueAtMillis != null && !subCompleted
            val subOverdue = !isGeneral && subtask.dueAtMillis != null &&
              subtask.dueAtMillis < System.currentTimeMillis() &&
              !subCompleted &&
              !isCompletedToday
            val (childDone, childTotal) = remember(task, subtask, dayKey) {
              TaskMetricsCalculator.getSubtaskChildProgress(subtask, task, dayKey)
            }

            val subLogCount = subtaskLogCounts[subtask.id] ?: 0
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .combinedClickable(
                    enabled = (onToggleSubtask != null || onOpenTaskJournal != null) && !reorderMode,
                    role = Role.Checkbox,
                    onClick = {
                      if (onToggleSubtask != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSubtask(subtask.id)
                      }
                    },
                    onDoubleClick = onOpenTaskJournal?.let { open ->
                      {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        open(subtask)
                      }
                    },
                  )
                  .padding(vertical = 4.dp, horizontal = 2.dp)
                  .testTag("task_subtask_checkbox_${subtask.id}"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(
                      if (subCompleted) MaterialTheme.colorScheme.primary else Color.Transparent,
                    )
                    .border(
                      width = 1.6.dp,
                      color = if (subCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                      shape = CircleShape,
                    ),
                ) {
                  if (subCompleted) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Subtask completed",
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(11.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = subtask.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                      textDecoration = if (subCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (subCompleted) {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                      MaterialTheme.colorScheme.onBackground
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (subDueLabel != null || childTotal > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      if (subDueLabel != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          Icon(
                            imageVector = if (subHasActiveReminder) {
                              Icons.Outlined.NotificationsActive
                            } else {
                              Icons.Outlined.Schedule
                            },
                            contentDescription = null,
                            tint = when {
                              subOverdue -> MaterialTheme.colorScheme.error
                              subHasActiveReminder -> MaterialTheme.colorScheme.primary
                              else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(11.dp),
                          )
                          Spacer(modifier = Modifier.width(3.dp))
                          Text(
                            text = subDueLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                              subOverdue -> MaterialTheme.colorScheme.error
                              subHasActiveReminder -> MaterialTheme.colorScheme.primary
                              else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                          )
                        }
                      }
                      if (childTotal > 0) {
                        Text(
                          text = "$childDone/$childTotal steps",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                          maxLines = 1,
                        )
                      }
                    }
                  }
                }

                if (reorderMode && onMoveSubtask != null && task.subtasks.size > 1) {
                  IconButton(
                    enabled = index > 0,
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onMoveSubtask(index, index - 1)
                    },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("task_subtask_up_${subtask.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ArrowUpward,
                      contentDescription = "Move ${subtask.title} up",
                      modifier = Modifier.size(16.dp),
                    )
                  }
                  IconButton(
                    enabled = index < task.subtasks.lastIndex,
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onMoveSubtask(index, index + 1)
                    },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("task_subtask_down_${subtask.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ArrowDownward,
                      contentDescription = "Move ${subtask.title} down",
                      modifier = Modifier.size(16.dp),
                    )
                  }
                } else {
                  if (onEditSubtaskDetail != null) {
                    IconButton(
                      onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onEditSubtaskDetail(subtask)
                      },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("task_subtask_edit_${subtask.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit subtask ${subtask.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  } else if (onEditSubtaskReminder != null && !isGeneral) {
                    IconButton(
                      onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onEditSubtaskReminder(subtask)
                      },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("task_subtask_reminder_${subtask.id}"),
                    ) {
                      Icon(
                        imageVector = if (subHasActiveReminder) {
                          Icons.Outlined.NotificationsActive
                        } else {
                          Icons.Outlined.NotificationsNone
                        },
                        contentDescription = "Set reminder for ${subtask.title}",
                        tint = if (subHasActiveReminder) {
                          MaterialTheme.colorScheme.primary
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        },
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                  if (onOpenTaskJournal != null) {
                    IconButton(
                      onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenTaskJournal(subtask)
                      },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("task_subtask_journal_${subtask.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = "Open journal for ${subtask.title}",
                        tint = if (subLogCount > 0) {
                          MaterialTheme.colorScheme.secondary
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        },
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                  if (onScheduleSubtaskAsBlock != null) {
                    IconButton(
                      onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onScheduleSubtaskAsBlock(subtask)
                      },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("task_subtask_block_${subtask.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.ViewDay,
                        contentDescription = "Schedule ${subtask.title} as time block",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
              }

              // Nested sub-subtasks
              if (subtask.hasChildren) {
                subtask.children.forEach { child ->
                  val childDoneToday = remember(task, subtask.id, child, dayKey) {
                    TaskMetricsCalculator.isChildCompletedForDay(task, subtask.id, child, dayKey)
                  }
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(start = 26.dp)
                      .clip(RoundedCornerShape(6.dp))
                      .clickable(
                        enabled = onToggleSubtaskChild != null,
                        role = Role.Checkbox,
                      ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSubtaskChild?.invoke(subtask.id, child.id)
                      }
                      .padding(vertical = 3.dp, horizontal = 2.dp)
                      .testTag("task_subtask_child_${subtask.id}_${child.id}"),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(
                          if (childDoneToday) MaterialTheme.colorScheme.secondary else Color.Transparent,
                        )
                        .border(
                          width = 1.4.dp,
                          color = if (childDoneToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                          shape = CircleShape,
                        ),
                    ) {
                      if (childDoneToday) {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = "Nested step completed",
                          tint = MaterialTheme.colorScheme.onSecondary,
                          modifier = Modifier.size(9.dp),
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = child.title,
                      style = MaterialTheme.typography.labelSmall.copy(
                        textDecoration = if (childDoneToday) TextDecoration.LineThrough else TextDecoration.None,
                      ),
                      color = if (childDoneToday) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                      } else {
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f)
                      },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
          }

          if (onAddSubtask != null && task.subtasks.size < TaskItem.MAX_SUBTASKS) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Box(modifier = Modifier.weight(1f)) {
                if (inlineSubtaskDraft.isEmpty()) {
                  Text(
                    text = "Add subtask step...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                  )
                }
                BasicTextField(
                  value = inlineSubtaskDraft,
                  onValueChange = {
                    if (it.length <= TaskItem.MAX_SUBTASK_TITLE_LENGTH) inlineSubtaskDraft = it
                  },
                  singleLine = true,
                  textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                  ),
                  cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                  keyboardActions = KeyboardActions(
                    onDone = {
                      val clean = inlineSubtaskDraft.trim()
                      if (clean.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddSubtask(clean)
                        inlineSubtaskDraft = ""
                      }
                    },
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .testTag("task_inline_subtask_input_${task.id}"),
                )
              }
              if (inlineSubtaskDraft.isNotBlank()) {
                Text(
                  text = "Add",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                      val clean = inlineSubtaskDraft.trim()
                      if (clean.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddSubtask(clean)
                        inlineSubtaskDraft = ""
                      }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("task_inline_subtask_add_${task.id}"),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun EditorialEmptyState(
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 28.dp),
  ) {
    AsyncImage(
      model = R.drawable.img_empty_tasks,
      contentDescription = "Calm editorial empty task illustration",
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .widthIn(max = 260.dp)
        .fillMaxWidth()
        .height(175.dp)
        .clip(MaterialTheme.shapes.large)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    )
    Spacer(modifier = Modifier.height(18.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (actionLabel != null && onAction != null) {
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = onAction,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("empty_state_action_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
        )
      }
    }
  }
}
