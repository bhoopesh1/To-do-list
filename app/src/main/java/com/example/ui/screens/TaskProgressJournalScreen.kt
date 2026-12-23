package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.viewmodel.TaskMetricsCalculator
import com.example.viewmodel.TaskProgressJournalCalculator

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun TaskProgressJournalScreen(
  task: TaskItem,
  subtask: SubtaskItem?,
  aims: List<AimItem>,
  blocks: List<TimeBlockItem>,
  journalEntries: List<JournalEntryItem>,
  backLabel: String,
  onBack: () -> Unit,
  onSwitchTarget: (TaskItem, SubtaskItem?) -> Unit,
  onToggleTask: (TaskItem, String) -> Unit,
  onToggleSubtask: (TaskItem, String, String) -> Unit,
  onToggleSubtaskChild: (TaskItem, String, String, String) -> Unit,
  onAddSubtask: (TaskItem, String) -> Unit,
  onOpenTaskEditor: (TaskItem) -> Unit,
  onOpenSubtaskEditor: (TaskItem, SubtaskItem) -> Unit,
  onScheduleTaskBlock: (TaskItem) -> Unit,
  onScheduleSubtaskBlock: (TaskItem, SubtaskItem) -> Unit,
  onSaveJournalLog: (
    editingEntry: JournalEntryItem?,
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    energyLevel: Int,
    gratitude: String,
    pinned: Boolean,
    progressPercent: Int?,
  ) -> Unit,
  onTogglePinJournal: (JournalEntryItem) -> Unit,
  onDeleteJournalLog: (JournalEntryItem) -> Unit,
  onOpenJournalEntry: (JournalEntryItem) -> Unit,
  onSaveDailyLogNote: (TaskItem, String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val cs = MaterialTheme.colorScheme
  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
  val isDaily = task.isGeneral
  val linkedAim = remember(aims, task.aimId) { task.aimId?.let { id -> aims.firstOrNull { it.id == id } } }
  val linkedMilestone = remember(linkedAim, task.milestoneId) {
    linkedAim?.milestones?.firstOrNull { it.id == task.milestoneId }
  }

  var selectedDayKey by remember(task.id, subtask?.id) { mutableStateOf(todayKey) }
  var calendarMonthKey by remember(task.id, subtask?.id) { mutableStateOf(todayKey) }
  var timelineScope by remember(task.id, subtask?.id) { mutableStateOf("all") }
  var newSubtaskDraft by remember(task.id) { mutableStateOf("") }

  var dailyNoteDraft by remember(task.id, selectedDayKey) {
    mutableStateOf(
      if (isDaily) TaskMetricsCalculator.getDailyLogForDay(task, selectedDayKey)?.note.orEmpty() else "",
    )
  }
  LaunchedEffect(task.dailyLogs, selectedDayKey, isDaily) {
    if (isDaily) {
      dailyNoteDraft = TaskMetricsCalculator.getDailyLogForDay(task, selectedDayKey)?.note.orEmpty()
    }
  }

  var editingEntry by remember(task.id, subtask?.id) { mutableStateOf<JournalEntryItem?>(null) }
  var logTitle by remember(task.id, subtask?.id) { mutableStateOf("") }
  var logContent by remember(task.id, subtask?.id) { mutableStateOf("") }
  var logMood by remember(task.id, subtask?.id) { mutableStateOf(JournalMood.GOOD) }
  var logEnergy by remember(task.id, subtask?.id) { mutableIntStateOf(4) }
  var logGratitude by remember(task.id, subtask?.id) { mutableStateOf("") }
  var logPinned by remember(task.id, subtask?.id) { mutableStateOf(false) }
  var includeProgress by remember(task.id, subtask?.id) { mutableStateOf(false) }
  var logProgressPercent by remember(task.id, subtask?.id) { mutableIntStateOf(0) }
  var pendingDeleteEntry by remember { mutableStateOf<JournalEntryItem?>(null) }

  val metrics = remember(task, subtask, blocks, journalEntries, selectedDayKey) {
    TaskProgressJournalCalculator.computeTaskJournalProgress(
      task = task,
      subtask = subtask,
      blocks = blocks,
      journalEntries = journalEntries,
      targetDayKey = selectedDayKey,
    )
  }

  LaunchedEffect(metrics.progressPercent, editingEntry) {
    if (editingEntry == null && !includeProgress) {
      logProgressPercent = metrics.progressPercent
    }
  }

  val calendarData = remember(task, subtask, blocks, journalEntries, calendarMonthKey, selectedDayKey) {
    TaskProgressJournalCalculator.buildTaskCalendarMonthData(
      task = task,
      subtask = subtask,
      blocks = blocks,
      journalEntries = journalEntries,
      monthAnchorKey = calendarMonthKey,
      selectedDayKey = selectedDayKey,
    )
  }

  val timeline = remember(task, subtask, journalEntries) {
    TaskProgressJournalCalculator.buildTaskJournalTimeline(task, subtask, journalEntries)
  }
  val filteredTimeline = remember(timeline, timelineScope, selectedDayKey) {
    if (timelineScope == "day") timeline.filter { it.dayKey == selectedDayKey } else timeline
  }
  val trendPoints = remember(journalEntries, task.id, subtask?.id, selectedDayKey, metrics.progressPercent) {
    val pts = journalEntries
      .filter { e ->
        e.taskId == task.id &&
          (if (subtask != null) e.subtaskId == subtask.id else e.subtaskId.isNullOrBlank()) &&
          e.progressPercent != null
      }
      .sortedBy { it.dayKey }
      .map { it.dayKey to (it.progressPercent ?: 0) }
      .toMutableList()
    if (pts.none { it.first == selectedDayKey && it.second == metrics.progressPercent }) {
      pts.add(selectedDayKey to metrics.progressPercent)
    }
    pts.sortedBy { it.first }
  }
  val selectedDayBlockMinutes = remember(blocks, task.id, subtask?.id, selectedDayKey) {
    blocks.filter {
      it.linkedTaskId == task.id &&
        (subtask == null || it.linkedSubtaskId == subtask.id) &&
        it.dayKey == selectedDayKey
    }.sumOf { it.durationMinutes.coerceAtLeast(TimeBlockItem.MIN_DURATION_MINUTES) }
  }

  val headerTitle = subtask?.title ?: task.title
  val isDone = metrics.isCompleted
  val hasIncompleteSubs = if (subtask == null) {
    if (isDaily) TaskMetricsCalculator.hasIncompleteSubtasksForDay(task, selectedDayKey)
    else task.subtasks.any { !it.completed }
  } else {
    val (d, t) = TaskMetricsCalculator.getSubtaskChildProgress(subtask, if (isDaily) task else null, selectedDayKey)
    d < t
  }

  val resetDraft = {
    editingEntry = null
    logTitle = ""
    logContent = ""
    logMood = JournalMood.GOOD
    logEnergy = 4
    logGratitude = ""
    logPinned = false
    includeProgress = false
    logProgressPercent = metrics.progressPercent
  }

  Surface(
    color = cs.background,
    modifier = modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 840.dp),
    ) {
      // Top header bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("task_journal_back_btn"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back to $backLabel",
            tint = cs.onSurface,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (subtask != null) "${task.title} · Subtask" else "Task Progress Journal",
            style = MaterialTheme.typography.labelSmall,
            color = cs.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = headerTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = { if (subtask != null) onScheduleSubtaskBlock(task, subtask) else onScheduleTaskBlock(task) },
          modifier = Modifier.testTag("task_journal_schedule_btn"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = "Schedule time block",
            tint = cs.secondary,
          )
        }
        IconButton(
          onClick = { if (subtask != null) onOpenSubtaskEditor(task, subtask) else onOpenTaskEditor(task) },
          modifier = Modifier.testTag("task_journal_edit_target_btn"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = "Edit ${if (subtask != null) "subtask" else "task"}",
            tint = cs.onSurfaceVariant,
          )
        }
      }
      HorizontalDivider(color = cs.outlineVariant)

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Overview & completion toggle
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.surfaceContainerLowest,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Checkbox(
                  checked = isDone,
                  enabled = isDone || !hasIncompleteSubs,
                  onCheckedChange = {
                    if (subtask != null) onToggleSubtask(task, subtask.id, selectedDayKey)
                    else onToggleTask(task, selectedDayKey)
                  },
                  modifier = Modifier.testTag("task_journal_complete_checkbox"),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (isDone) TextDecoration.LineThrough else null,
                    color = if (isDone) cs.onSurfaceVariant else cs.onSurface,
                  )
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = if (isDaily) "Daily task" else task.priorityTier.name,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.SemiBold,
                      color = if (isDaily) cs.primary else cs.onSurfaceVariant,
                    )
                    Text(
                      text = "· ${task.category}",
                      style = MaterialTheme.typography.labelSmall,
                      color = cs.onSurfaceVariant,
                    )
                    if (linkedAim != null) {
                      Text(
                        text = "· Aim: ${linkedAim.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                      )
                    }
                    if (linkedMilestone != null) {
                      Text(
                        text = "· ${linkedMilestone.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.secondary,
                      )
                    }
                  }
                }
                Text(
                  text = "${metrics.progressPercent}%",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = cs.secondary,
                )
              }

              LinearProgressIndicator(
                progress = { (metrics.progressPercent / 100f).coerceIn(0f, 1f) },
                color = cs.secondary,
                trackColor = cs.surfaceContainerHigh,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp),
              )

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (metrics.totalSteps > 0) {
                  Text(
                    text = "${metrics.doneSteps}/${metrics.totalSteps} steps",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                  )
                }
                Text(
                  text = "${metrics.logCount} ${if (metrics.logCount == 1) "log" else "logs"}",
                  style = MaterialTheme.typography.labelSmall,
                  color = cs.onSurfaceVariant,
                )
                if (metrics.childLogCount > 0) {
                  Text(
                    text = "${metrics.childLogCount} subtask logs",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.tertiary,
                  )
                }
                if (metrics.scheduledMinutes > 0) {
                  Text(
                    text = "${TimeBlockDuration.formatMinutes(metrics.completedMinutes)} / ${
                      TimeBlockDuration.formatMinutes(metrics.scheduledMinutes)
                    } blocked",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                  )
                }
                if (selectedDayBlockMinutes > 0) {
                  Text(
                    text = "${TimeBlockDuration.formatMinutes(selectedDayBlockMinutes)} on $selectedDayKey",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.primary,
                  )
                }
              }

              // Parent/subtask quick switcher
              if (subtask != null) {
                OutlinedButton(
                  onClick = { onSwitchTarget(task, null) },
                  modifier = Modifier.testTag("task_journal_switch_parent_btn"),
                ) {
                  Text("View parent task journal")
                }
              }
            }
          }
        }

        // Color-coded Task Progress Calendar
        item {
          TaskProgressCalendarCard(
            data = calendarData,
            selectedDayKey = selectedDayKey,
            todayKey = todayKey,
            onSelectDay = { dk ->
              selectedDayKey = dk
              calendarMonthKey = dk
              if (editingEntry == null) {
                // Keep log date aligned with tapped calendar day
              }
            },
            onChangeMonth = { mk -> calendarMonthKey = mk },
            onJumpToday = {
              selectedDayKey = todayKey
              calendarMonthKey = todayKey
            },
          )
        }

        // Daily note editor for daily/general tasks
        if (isDaily && subtask == null) {
          item {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = cs.surfaceContainerLowest,
              border = BorderStroke(1.dp, cs.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Daily note · $selectedDayKey",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = cs.onSurface,
                )
                OutlinedTextField(
                  value = dailyNoteDraft,
                  onValueChange = { dailyNoteDraft = it },
                  label = { Text("Quick note for this day") },
                  minLines = 2,
                  maxLines = 4,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_journal_daily_note_input"),
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                ) {
                  Button(
                    onClick = { onSaveDailyLogNote(task, selectedDayKey, dailyNoteDraft.trim()) },
                    modifier = Modifier.testTag("task_journal_save_daily_note_btn"),
                  ) {
                    Text("Save note")
                  }
                }
              }
            }
          }
        }

        // Steps / Subtasks section
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.surfaceContainerLowest,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = if (subtask != null) "Nested steps" else "Subtasks",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
              )
              if (subtask == null) {
                task.subtasks.forEach { sub ->
                  val sDone = if (isDaily) {
                    TaskMetricsCalculator.isSubtaskCompletedForDay(task, sub, selectedDayKey)
                  } else {
                    sub.completed
                  }
                  val subLogs = TaskProgressJournalCalculator.getTaskJournalLogCount(
                    journalEntries = journalEntries,
                    taskId = task.id,
                    subtaskId = sub.id,
                  )
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .combinedClickable(
                        onClick = {},
                        onDoubleClick = { onSwitchTarget(task, sub) },
                      )
                      .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Checkbox(
                      checked = sDone,
                      onCheckedChange = { onToggleSubtask(task, sub.id, selectedDayKey) },
                    )
                    Text(
                      text = sub.title,
                      style = MaterialTheme.typography.bodyMedium,
                      textDecoration = if (sDone) TextDecoration.LineThrough else null,
                      color = if (sDone) cs.onSurfaceVariant else cs.onSurface,
                      modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onSwitchTarget(task, sub) }) {
                      Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = "Open journal for ${sub.title}",
                        tint = if (subLogs > 0) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(onClick = { onOpenSubtaskEditor(task, sub) }) {
                      Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit subtask ${sub.title}",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedTextField(
                    value = newSubtaskDraft,
                    onValueChange = { newSubtaskDraft = it },
                    placeholder = { Text("Add subtask...") },
                    singleLine = true,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("task_journal_add_subtask_input"),
                  )
                  IconButton(
                    onClick = {
                      val clean = newSubtaskDraft.trim()
                      if (clean.isNotEmpty()) {
                        onAddSubtask(task, clean)
                        newSubtaskDraft = ""
                      }
                    },
                    modifier = Modifier.testTag("task_journal_add_subtask_btn"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Add,
                      contentDescription = "Add subtask",
                      tint = cs.primary,
                    )
                  }
                }
              } else {
                if (subtask.children.isEmpty()) {
                  Text(
                    text = "No nested steps yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                  )
                } else {
                  subtask.children.forEach { child ->
                    val cDone = if (isDaily) {
                      TaskMetricsCalculator.isChildCompletedForDay(task, subtask.id, child, selectedDayKey)
                    } else {
                      child.completed
                    }
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Checkbox(
                        checked = cDone,
                        onCheckedChange = {
                          onToggleSubtaskChild(task, subtask.id, child.id, selectedDayKey)
                        },
                      )
                      Text(
                        text = child.title,
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = if (cDone) TextDecoration.LineThrough else null,
                        color = if (cDone) cs.onSurfaceVariant else cs.onSurface,
                        modifier = Modifier.weight(1f),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Progress trend chart
        if (trendPoints.size >= 2 || trendPoints.any { it.second > 0 }) {
          item {
            TaskProgressTrendChart(points = trendPoints)
          }
        }

        // Inline log composer
        item {
          TaskJournalLogComposerCard(
            isEditing = editingEntry != null,
            dayKey = editingEntry?.dayKey ?: selectedDayKey,
            title = logTitle,
            onTitleChange = { logTitle = it },
            content = logContent,
            onContentChange = { logContent = it },
            mood = logMood,
            onMoodChange = { logMood = it },
            energyLevel = logEnergy,
            onEnergyChange = { logEnergy = it },
            progressPercent = logProgressPercent,
            onProgressPercentChange = { logProgressPercent = it },
            includeProgress = includeProgress,
            onToggleIncludeProgress = { includeProgress = !includeProgress },
            gratitude = logGratitude,
            onGratitudeChange = { logGratitude = it },
            pinned = logPinned,
            onTogglePinned = { logPinned = !logPinned },
            onSave = {
              val cleanTitle = logTitle.trim()
              if (cleanTitle.isNotEmpty()) {
                onSaveJournalLog(
                  editingEntry,
                  editingEntry?.dayKey ?: selectedDayKey,
                  cleanTitle,
                  logContent.trim(),
                  logMood,
                  logEnergy,
                  logGratitude.trim(),
                  logPinned,
                  if (includeProgress) logProgressPercent.coerceIn(0, 100) else null,
                )
                resetDraft()
              }
            },
            onCancelEdit = resetDraft,
          )
        }

        // Timeline section
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.surfaceContainerLowest,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Timeline (${filteredTimeline.size})",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = cs.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  FilterChip(
                    selected = timelineScope == "all",
                    onClick = { timelineScope = "all" },
                    label = { Text("All") },
                    modifier = Modifier.testTag("task_journal_scope_all"),
                  )
                  FilterChip(
                    selected = timelineScope == "day",
                    onClick = { timelineScope = "day" },
                    label = { Text("Day") },
                    modifier = Modifier.testTag("task_journal_scope_day"),
                  )
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              if (filteredTimeline.isEmpty()) {
                Text(
                  text = if (timelineScope == "day") {
                    "No progress logs for $selectedDayKey yet."
                  } else {
                    "No progress logs yet. Capture your first update above."
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = cs.onSurfaceVariant,
                  modifier = Modifier.padding(vertical = 8.dp),
                )
              } else {
                filteredTimeline.forEach { event ->
                  TaskJournalTimelineRow(
                    event = event,
                    onTogglePin = onTogglePinJournal,
                    onEdit = { entry ->
                      editingEntry = entry
                      logTitle = entry.title
                      logContent = entry.content
                      logMood = entry.moodTier
                      logEnergy = entry.energyLevel
                      logGratitude = entry.gratitude
                      logPinned = entry.pinned
                      includeProgress = entry.progressPercent != null
                      logProgressPercent = entry.progressPercent ?: metrics.progressPercent
                      selectedDayKey = entry.dayKey
                      calendarMonthKey = entry.dayKey
                    },
                    onOpenInJournal = onOpenJournalEntry,
                    onDelete = { pendingDeleteEntry = it },
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  pendingDeleteEntry?.let { entry ->
    AlertDialog(
      onDismissRequest = { pendingDeleteEntry = null },
      title = { Text("Delete progress log?") },
      text = { Text("\"${entry.title}\" will be removed from this task's journal.") },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteJournalLog(entry)
            if (editingEntry?.id == entry.id) resetDraft()
            pendingDeleteEntry = null
          },
        ) {
          Text("Delete", color = cs.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteEntry = null }) {
          Text("Cancel")
        }
      },
    )
  }
}
