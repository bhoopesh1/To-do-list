package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AimDashboardMetrics
import com.example.data.model.AimItem
import com.example.data.model.DailyCompletionPoint
import com.example.data.model.DashboardMetrics
import com.example.data.model.JournalMetrics
import com.example.data.model.MotivationItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.JournalEntryItem
import com.example.data.model.ThemeMode
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.UiState
import com.example.viewmodel.TaskProgressJournalCalculator
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialTaskCard
import com.example.ui.components.QuickThemeIconButton
import com.example.ui.components.SubtaskReminderPickerDialog
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.priorityAccentColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
  userDisplayName: String?,
  tasksState: UiState<List<TaskItem>>,
  metrics: DashboardMetrics,
  journalMetrics: JournalMetrics = JournalMetrics(),
  aimMetrics: AimDashboardMetrics = AimDashboardMetrics(),
  aimsById: Map<String, AimItem> = emptyMap(),
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean = false,
  themeMode: ThemeMode,
  scheduledBlockTaskIds: Set<String> = emptySet(),
  onCycleTheme: () -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onToggleSubtaskChild: ((TaskItem, String, String) -> Unit)? = null,
  onSaveDailyLogNote: ((TaskItem, String, String) -> Unit)? = null,
  onAddSubtask: ((TaskItem, String) -> Unit)? = null,
  onMoveSubtask: ((TaskItem, Int, Int) -> Unit)? = null,
  onUpdateSubtaskReminder: ((TaskItem, String, Long?, Boolean) -> Unit)? = null,
  onEditSubtaskDetail: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onScheduleSubtaskAsBlock: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onRequestNotificationPermission: (() -> Unit)? = null,
  onAddToTimeBlock: ((TaskItem) -> Unit)? = null,
  onTaskClick: (TaskItem) -> Unit,
  onNavigateToTasksWithPriority: (TaskPriority?) -> Unit,
  onNavigateToOverdue: () -> Unit,
  onNavigateToAims: () -> Unit = {},
  onNewAimClick: () -> Unit = {},
  onFilterTasksByAim: (String) -> Unit = {},
  onNavigateToJournal: () -> Unit = {},
  onNewJournalEntry: () -> Unit = {},
  onNavigateToTimeBlocks: () -> Unit = {},
  onOpenActiveSheet: () -> Unit = {},
  onOpenOverdueSheet: () -> Unit = {},
  journalEntries: List<JournalEntryItem> = emptyList(),
  onOpenTaskJournal: ((TaskItem, SubtaskItem?) -> Unit)? = null,
  onOpenCompletedDay: ((String) -> Unit)? = null,
  onNewTaskClick: () -> Unit,
  motivationLabel: String = MotivationItem.DEFAULT_LABEL,
  motivations: List<MotivationItem> = emptyList(),
  onOpenMotivations: () -> Unit = {},
  onSelectMotivation: (MotivationItem) -> Unit = {},
  onAddMotivation: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  var dateLabel by remember { mutableStateOf(formatDashboardDateLabel()) }
  var greeting by remember { mutableStateOf(computeGreeting()) }
  var todayKey by remember { mutableStateOf(TimeBlockFormatters.dayKeyForMillis()) }
  var reminderDialogTarget by remember { mutableStateOf<Pair<TaskItem, SubtaskItem>?>(null) }

  LifecycleResumeEffect(Unit) {
    dateLabel = formatDashboardDateLabel()
    greeting = computeGreeting()
    todayKey = TimeBlockFormatters.dayKeyForMillis()
    onPauseOrDispose {}
  }

  val firstName = userDisplayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotEmpty() }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isTwoColumn = maxWidth >= 660.dp

    LazyColumn(
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .fillMaxSize()
        .testTag("dashboard_list"),
    ) {
      // Editorial Greeting Header
      item(key = "header", contentType = "header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = dateLabel.uppercase(Locale.getDefault()),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = if (firstName != null) "$greeting, $firstName" else greeting,
              style = MaterialTheme.typography.headlineLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            SyncStatusPill(
              isOnline = isOnline,
              hasPendingWrites = hasPendingWrites,
              isGuest = isGuest,
            )
            Spacer(modifier = Modifier.width(4.dp))
            QuickThemeIconButton(themeMode = themeMode, onCycleTheme = onCycleTheme)
          }
        }
      }

      // Friendly 1-tap Quick Actions Bar
      item(key = "quick_actions_row", contentType = "quick_actions") {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          QuickActionChip(
            icon = Icons.Rounded.Add,
            label = "New task",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onNewTaskClick()
            },
            modifier = Modifier
              .weight(1f)
              .testTag("dashboard_quick_new_task"),
          )
          QuickActionChip(
            icon = Icons.Outlined.ViewDay,
            label = "Time block",
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onBackground,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onNavigateToTimeBlocks()
            },
            modifier = Modifier
              .weight(1f)
              .testTag("dashboard_quick_time_block"),
          )
          QuickActionChip(
            icon = Icons.Outlined.Edit,
            label = "Reflect",
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onNewJournalEntry()
            },
            modifier = Modifier
              .weight(1f)
              .testTag("dashboard_quick_reflect"),
          )
        }
      }

      item(key = "motivation_strip", contentType = "motivation_strip") {
        MotivationDashboardStrip(
          sectionLabel = motivationLabel,
          items = motivations,
          onOpenAll = onOpenMotivations,
          onSelectItem = onSelectMotivation,
          onAddFirst = onAddMotivation,
        )
      }

      when (tasksState) {
        is UiState.Loading -> {
          item(key = "loading", contentType = "loading") {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }
        }

        is UiState.Error -> {
          item(key = "error", contentType = "error") {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
              shape = MaterialTheme.shapes.large,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(20.dp)) {
                Text("Sync notice", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(tasksState.message, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }

        is UiState.Success -> {
          // Overdue nudge banner if needed
          if (metrics.overdueCount > 0) {
            item(key = "overdue_banner", contentType = "overdue_banner") {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable(onClick = onOpenOverdueSheet)
                  .testTag("overdue_nudge_banner"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = "${metrics.overdueCount} overdue ${if (metrics.overdueCount == 1) "task needs" else "tasks need"} attention",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                  )
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "View overdue tasks",
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }

          // Progress Ring + 7-Day Momentum Trend (side-by-side on medium/tablet, stacked on phone)
          item(key = "progress_and_momentum", contentType = "summary_cards") {
            if (isTwoColumn) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                TodayProgressCard(
                  metrics = metrics,
                  onActiveTodayClick = onOpenActiveSheet,
                  onOverdueClick = onOpenOverdueSheet,
                  modifier = Modifier.weight(1f),
                )
                WeeklyMomentumCard(
                  series = metrics.weeklySeries,
                  completedTotal = metrics.completedTotal,
                  onDayClick = onOpenCompletedDay,
                  modifier = Modifier.weight(1f),
                )
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TodayProgressCard(
                  metrics = metrics,
                  onActiveTodayClick = onOpenActiveSheet,
                  onOverdueClick = onOpenOverdueSheet,
                )
                WeeklyMomentumCard(
                  series = metrics.weeklySeries,
                  completedTotal = metrics.completedTotal,
                  onDayClick = onOpenCompletedDay,
                )
              }
            }
          }

          // Priority Tiers Breakdown Row
          item(key = "priority_breakdown", contentType = "priority_breakdown") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = "Today by priority",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                PrioritySummaryTile(
                  priority = TaskPriority.HIGH,
                  count = metrics.highPriorityToday,
                  onClick = { onNavigateToTasksWithPriority(TaskPriority.HIGH) },
                  modifier = Modifier.weight(1f),
                )
                PrioritySummaryTile(
                  priority = TaskPriority.MEDIUM,
                  count = metrics.mediumPriorityToday,
                  onClick = { onNavigateToTasksWithPriority(TaskPriority.MEDIUM) },
                  modifier = Modifier.weight(1f),
                )
                PrioritySummaryTile(
                  priority = TaskPriority.LOW,
                  count = metrics.lowPriorityToday,
                  onClick = { onNavigateToTasksWithPriority(TaskPriority.LOW) },
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }

          // Daily Journal Quick Check-In Card
          item(key = "daily_journal_callout", contentType = "journal_callout") {
            DashboardJournalCard(
              journalMetrics = journalMetrics,
              onOpenJournal = onNavigateToJournal,
              onWriteEntry = onNewJournalEntry,
            )
          }

          // Long-Term Aims Monitor Card
          item(key = "active_aims_monitor", contentType = "aims_monitor") {
            DashboardAimsCard(
              aimMetrics = aimMetrics,
              onOpenAims = onNavigateToAims,
              onNewAim = onNewAimClick,
              onFilterTasksByAim = onFilterTasksByAim,
            )
          }

          // Top Focus Tasks Section
          item(key = "focus_header", contentType = "section_header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            ) {
              Text(
                text = "Today's focus",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              TextButton(
                onClick = { onNavigateToTasksWithPriority(null) },
                modifier = Modifier.testTag("view_all_tasks_button"),
              ) {
                Text("See all tasks")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }

          if (metrics.focusTasks.isEmpty()) {
            item(key = "focus_empty", contentType = "focus_empty") {
              if (tasksState.data.isEmpty()) {
                EditorialEmptyState(
                  title = "Begin your daily cadence",
                  subtitle = "Add your first priority task with a due time to start tracking progress.",
                  actionLabel = "Add first task",
                  onAction = onNewTaskClick,
                )
              } else {
                Surface(
                  color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  shape = MaterialTheme.shapes.large,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(18.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.CheckCircle,
                      contentDescription = null,
                      modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "All active tasks cleared",
                        style = MaterialTheme.typography.titleMedium,
                      )
                      Text(
                        text = "Enjoy the calm, or queue up tomorrow's priorities.",
                        style = MaterialTheme.typography.bodySmall,
                      )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = onNewTaskClick, shape = MaterialTheme.shapes.small) {
                      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Add")
                    }
                  }
                }
              }
            }
          } else {
            items(
              items = metrics.focusTasks,
              key = { it.id },
              contentType = { "task_card" },
            ) { task ->
              val taskLogCount = remember(journalEntries, task.id) {
                TaskProgressJournalCalculator.getTaskJournalLogCount(journalEntries, task.id)
              }
              val subtaskLogCounts = remember(journalEntries, task.id, task.subtasks) {
                task.subtasks.associate { sub ->
                  sub.id to TaskProgressJournalCalculator.getTaskJournalLogCount(journalEntries, task.id, sub.id)
                }
              }
              EditorialTaskCard(
                task = task,
                dayKey = todayKey,
                isScheduledInBlock = task.id in scheduledBlockTaskIds,
                aimTitle = task.aimId?.let { aimsById[it]?.title },
                onAimClick = task.aimId?.takeIf { aimsById.containsKey(it) }?.let { aimId ->
                  { onFilterTasksByAim(aimId) }
                },
                onToggleComplete = { onToggleTaskComplete(task) },
                onToggleSubtask = onToggleSubtask?.let { handler -> { subId -> handler(task, subId) } },
                onToggleSubtaskChild = onToggleSubtaskChild?.let { handler -> { subId, childId -> handler(task, subId, childId) } },
                onSaveDailyLogNote = onSaveDailyLogNote?.let { handler -> { note -> handler(task, todayKey, note) } },
                onAddSubtask = onAddSubtask?.let { handler -> { title -> handler(task, title) } },
                onMoveSubtask = onMoveSubtask?.let { handler -> { from, to -> handler(task, from, to) } },
                onEditSubtaskReminder = onUpdateSubtaskReminder?.let {
                  { sub -> reminderDialogTarget = task to sub }
                },
                onEditSubtaskDetail = onEditSubtaskDetail?.let { handler -> { sub -> handler(task, sub) } },
                onScheduleSubtaskAsBlock = onScheduleSubtaskAsBlock?.let { handler -> { sub -> handler(task, sub) } },
                onAddToTimeBlock = onAddToTimeBlock?.let { handler -> { handler(task) } },
                onOpenTaskJournal = onOpenTaskJournal?.let { handler -> { sub -> handler(task, sub) } },
                journalLogCount = taskLogCount,
                subtaskLogCounts = subtaskLogCounts,
                onClick = { onTaskClick(task) },
                modifier = Modifier.animateItem(),
              )
            }
          }

          item(key = "bottom_spacer", contentType = "spacer") { Spacer(modifier = Modifier.height(72.dp)) }
        }
      }
    }

    reminderDialogTarget?.let { (targetTask, targetSubtask) ->
      SubtaskReminderPickerDialog(
        subtask = targetSubtask,
        onConfirm = { dueMillis, enabled ->
          onUpdateSubtaskReminder?.invoke(targetTask, targetSubtask.id, dueMillis, enabled)
          reminderDialogTarget = null
        },
        onRequestNotificationPermission = { onRequestNotificationPermission?.invoke() },
        onDismiss = { reminderDialogTarget = null },
      )
    }
  }
}

@Composable
private fun TodayProgressCard(
  metrics: DashboardMetrics,
  onActiveTodayClick: () -> Unit,
  onOverdueClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val animatedSweep by animateFloatAsState(
    targetValue = metrics.todayProgress * 360f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "progressSweep",
  )
  val animatedPercentage by animateIntAsState(
    targetValue = metrics.todayPercentage,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "progressPercentage",
  )

  val trackColor = MaterialTheme.colorScheme.surfaceVariant
  val progressColor = MaterialTheme.colorScheme.secondary

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(92.dp),
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val strokeWidth = 10.dp.toPx()
          val diameter = minOf(size.width, size.height) - strokeWidth
          val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
          val arcSize = Size(diameter, diameter)

          drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
          )
          if (animatedSweep > 0f) {
            drawArc(
              color = progressColor,
              startAngle = -90f,
              sweepAngle = animatedSweep,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
          }
        }

        Text(
          text = "$animatedPercentage%",
          style = MaterialTheme.typography.titleLarge.copy(
            fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
          ),
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      Spacer(modifier = Modifier.width(18.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Daily Progress",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = if (metrics.todayTotal == 0) {
            "No tasks scheduled for today yet."
          } else {
            "${metrics.todayCompleted} of ${metrics.todayTotal} daily tasks done"
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          MetricMiniStat(
            label = "Active today",
            value = metrics.activeTodayCount.toString(),
            onClick = onActiveTodayClick,
            modifier = Modifier.testTag("dashboard_stat_active_today"),
          )
          if (metrics.overdueCount > 0) {
            MetricMiniStat(
              label = "Overdue",
              value = metrics.overdueCount.toString(),
              valueColor = MaterialTheme.colorScheme.error,
              onClick = onOverdueClick,
              modifier = Modifier.testTag("dashboard_stat_overdue"),
            )
          }
          MetricMiniStat(
            label = "Upcoming",
            value = metrics.upcomingCount.toString(),
          )
        }
      }
    }
  }
}

@Composable
private fun MetricMiniStat(
  label: String,
  value: String,
  valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onBackground,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .then(
        if (onClick != null) {
          Modifier
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(end = 4.dp)
        } else {
          Modifier
        },
      ),
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(
        fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
      ),
      color = valueColor,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
  }
}

@Composable
private fun WeeklyMomentumCard(
  series: List<DailyCompletionPoint>,
  completedTotal: Int,
  onDayClick: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val maxCount = (series.maxOfOrNull { it.completedCount } ?: 0).coerceAtLeast(3)
  val todayColor = MaterialTheme.colorScheme.primary
  val priorColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
  val emptyTrackColor = MaterialTheme.colorScheme.surfaceVariant
  var chartRevealed by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { chartRevealed = true }
  val barRevealProgress by animateFloatAsState(
    targetValue = if (chartRevealed) 1f else 0f,
    animationSpec = spring(stiffness = Spring.StiffnessLow),
    label = "momentumBarReveal",
  )

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "This Week (Sun–Sat)",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "$completedTotal total done",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      if (series.isNotEmpty()) {
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(74.dp),
        ) {
          val count = series.size
          val slotWidth = size.width / count
          val barWidth = (slotWidth * 0.42f).coerceAtMost(22.dp.toPx())
          val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

          series.forEachIndexed { index, point ->
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            // Subtle background track
            drawRoundRect(
              color = emptyTrackColor,
              topLeft = Offset(left, 0f),
              size = Size(barWidth, size.height),
              cornerRadius = corner,
            )

            val fraction = (point.completedCount.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
            val targetBarHeight = if (point.completedCount > 0) {
              (size.height * fraction).coerceAtLeast(10.dp.toPx())
            } else {
              0f
            }
            val barHeight = targetBarHeight * barRevealProgress.coerceIn(0f, 1f)

            if (barHeight > 0f) {
              drawRoundRect(
                color = if (point.isToday) todayColor else priorColor,
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = corner,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
          series.forEach { point ->
            val canTapDay = onDayClick != null && point.dayKey.isNotBlank()
            Text(
              text = point.dayLabel,
              style = MaterialTheme.typography.labelSmall,
              color = if (point.isToday) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
              modifier = Modifier
                .weight(1f)
                .then(
                  if (canTapDay) {
                    Modifier
                      .heightIn(min = 48.dp)
                      .clickable { onDayClick?.invoke(point.dayKey) }
                      .padding(top = 8.dp)
                      .testTag("weekly_bar_day_${point.dayKey}")
                  } else {
                    Modifier
                  },
                ),
              textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PrioritySummaryTile(
  priority: TaskPriority,
  count: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = priorityAccentColor(priority)
  val animatedCount by animateIntAsState(
    targetValue = count,
    animationSpec = tween(durationMillis = 180),
    label = "priorityCount",
  )
  Card(
    modifier = modifier
      .clickable(onClick = onClick)
      .testTag("priority_tile_${priority.name.lowercase()}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Surface(
        color = accent,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.size(width = 22.dp, height = 4.dp),
      ) {}
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = animatedCount.toString(),
        style = MaterialTheme.typography.headlineMedium.copy(
          fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
        ),
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = priority.label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun DashboardJournalCard(
  journalMetrics: JournalMetrics,
  onOpenJournal: () -> Unit,
  onWriteEntry: () -> Unit,
) {
  Card(
    onClick = onOpenJournal,
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("dashboard_journal_card"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = if (journalMetrics.currentStreak > 0) {
              Icons.Outlined.LocalFireDepartment
            } else {
              Icons.AutoMirrored.Outlined.MenuBook
            },
            contentDescription = null,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Daily Journal",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = when {
            journalMetrics.hasTodayEntry -> {
              "${journalMetrics.currentStreak}d streak · Today logged"
            }
            journalMetrics.currentStreak > 0 -> {
              "${journalMetrics.currentStreak}d streak · Capture today's reflection"
            }
            else -> {
              "Mood, gratitude & quiet daily reflections"
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      OutlinedButton(
        onClick = onWriteEntry,
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.testTag("dashboard_write_journal_button"),
      ) {
        Text(if (journalMetrics.hasTodayEntry) "Add" else "Reflect")
      }
    }
  }
}

@Composable
private fun DashboardAimsCard(
  aimMetrics: AimDashboardMetrics,
  onOpenAims: () -> Unit,
  onNewAim: () -> Unit,
  onFilterTasksByAim: (String) -> Unit,
) {
  Card(
    onClick = onOpenAims,
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("dashboard_aims_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.TrackChanges,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Long-Term Aims",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(2.dp))
          val avgPct = (aimMetrics.averageMilestoneProgress * 100f).roundToInt().coerceIn(0, 100)
          Text(
            text = if (aimMetrics.activeCount == 0 && aimMetrics.totalCount == 0) {
              "Define goals by category & link daily execution"
            } else {
              "${aimMetrics.activeCount} active · $avgPct% milestone avg · ${aimMetrics.linkedActiveTasksCount} linked tasks"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(
          onClick = if (aimMetrics.totalCount == 0) onNewAim else onOpenAims,
          shape = MaterialTheme.shapes.small,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.testTag("dashboard_aims_action_button"),
        ) {
          Text(if (aimMetrics.totalCount == 0) "New aim" else "Open")
        }
      }

      if (aimMetrics.spotlightAims.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          aimMetrics.spotlightAims.take(3).forEach { aim ->
            Surface(
              onClick = { onFilterTasksByAim(aim.id) },
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("dashboard_spotlight_aim_${aim.id}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = aim.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${aim.category} · ${aim.horizonDisplayLabel()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                  )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = if (aim.hasMilestones) "${aim.milestoneProgressPercent}%" else aim.horizonShortDisplayLabel(),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
                  ),
                  color = MaterialTheme.colorScheme.primary,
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
private fun QuickActionChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  containerColor: androidx.compose.ui.graphics.Color,
  contentColor: androidx.compose.ui.graphics.Color,
  borderColor: androidx.compose.ui.graphics.Color? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    color = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(14.dp),
    border = borderColor?.let { BorderStroke(1.dp, it) },
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(17.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private val DASHBOARD_DATE_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
}

private fun formatDashboardDateLabel(): String =
  (DASHBOARD_DATE_FORMAT.get() ?: SimpleDateFormat("EEEE, MMM d", Locale.getDefault())).format(Date())

private fun computeGreeting(): String {
  val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
  return when {
    hour < 12 -> "Good morning"
    hour < 17 -> "Good afternoon"
    else -> "Good evening"
  }
}
