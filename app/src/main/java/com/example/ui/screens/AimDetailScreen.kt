package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AimAndCalendarCalculators
import com.example.viewmodel.AimTimelineEvent
import com.example.viewmodel.AimTimelineEventKind
import com.example.viewmodel.TaskProgressJournalCalculator
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AimDetailScreen(
  aim: AimItem,
  allTasks: List<TaskItem>,
  allBlocks: List<TimeBlockItem>,
  allJournalEntries: List<JournalEntryItem>,
  onBack: () -> Unit,
  onEditAim: (AimItem) -> Unit,
  onCycleAimStatus: (AimItem, AimStatus) -> Unit,
  onToggleMilestone: (AimItem, String) -> Unit,
  onOpenMilestone: (AimItem, AimMilestoneItem) -> Unit,
  onNewTaskForAim: (AimItem) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: (TaskItem, String) -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onOpenTaskJournal: (TaskItem, SubtaskItem?) -> Unit,
  onPromoteTaskToTasks: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onDeleteSubtask: (TaskItem, String) -> Unit,
  onSaveAimJournalLog: (
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    energyLevel: Int,
    progressPercent: Int?,
  ) -> Unit,
  onOpenJournalEntry: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
  val linkedTasks = remember(allTasks, aim.id) {
    allTasks.filter { it.aimId == aim.id }
  }
  val aimTaskIds = remember(linkedTasks) { linkedTasks.mapTo(HashSet()) { it.id } }
  val timelineEvents = remember(aim, allTasks, allJournalEntries) {
    AimAndCalendarCalculators.buildAimTimeline(aim, allTasks, allJournalEntries)
  }

  val logsByDay = remember(allJournalEntries, aim.id, aimTaskIds) {
    val map = HashMap<String, Int>()
    for (entry in allJournalEntries) {
      if (entry.aimId == aim.id || (!entry.taskId.isNullOrBlank() && entry.taskId in aimTaskIds)) {
        map[entry.dayKey] = (map[entry.dayKey] ?: 0) + 1
      }
    }
    map
  }
  val blockMinsByDay = remember(allBlocks, aim.id, aimTaskIds) {
    val map = HashMap<String, Int>()
    for (block in allBlocks) {
      if (block.aimId == aim.id || (!block.linkedTaskId.isNullOrBlank() && block.linkedTaskId in aimTaskIds)) {
        map[block.dayKey] = (map[block.dayKey] ?: 0) + block.durationMinutes.coerceAtLeast(0)
      }
    }
    map
  }

  var monthAnchorKey by rememberSaveable(aim.id) { mutableStateOf(todayKey.take(7) + "-01") }
  var selectedDayKey by rememberSaveable(aim.id) { mutableStateOf(todayKey) }
  var composerExpanded by rememberSaveable(aim.id) { mutableStateOf(false) }
  var logTitle by remember(aim.id, selectedDayKey) { mutableStateOf("") }
  var logContent by remember(aim.id, selectedDayKey) { mutableStateOf("") }
  var logMood by remember(aim.id) { mutableStateOf(JournalMood.GOOD) }
  var logEnergy by remember(aim.id) { mutableIntStateOf(3) }
  var logProgress by remember(aim.id, aim.milestoneProgressPercent) {
    mutableFloatStateOf(aim.milestoneProgressPercent.toFloat())
  }
  var includeProgress by remember(aim.id) { mutableStateOf(true) }
  var pendingDeleteTask by remember { mutableStateOf<TaskItem?>(null) }
  var pendingDeleteSubtask by remember { mutableStateOf<Pair<TaskItem, SubtaskItem>?>(null) }

  val creationDayKey = remember(aim.createdAt, todayKey) {
    aim.createdAt?.toDate()?.time?.let { TimeBlockFormatters.dayKeyForMillis(it) } ?: todayKey
  }
  val targetDayKey = remember(aim.targetAtMillis) {
    aim.targetAtMillis?.let { TimeBlockFormatters.dayKeyForMillis(it) }
  }
  val completedDayKey = remember(aim.completedAtMillis, aim.statusTier) {
    if (aim.statusTier == AimStatus.COMPLETED) {
      aim.completedAtMillis?.let { TimeBlockFormatters.dayKeyForMillis(it) }
    } else null
  }
  val calendarData = remember(
    creationDayKey,
    targetDayKey,
    aim.statusTier,
    completedDayKey,
    logsByDay,
    blockMinsByDay,
    monthAnchorKey,
    selectedDayKey,
  ) {
    AimAndCalendarCalculators.buildEntityProgressCalendarMonthData(
      creationDayKey = creationDayKey,
      targetDayKey = targetDayKey,
      isCompleted = aim.statusTier == AimStatus.COMPLETED,
      completedDayKey = completedDayKey,
      logsByDay = logsByDay,
      blockMinsByDay = blockMinsByDay,
      monthAnchorKey = monthAnchorKey,
      selectedDayKey = selectedDayKey,
    )
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .testTag("aim_detail_screen"),
  ) {
    // Top Header
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("aim_detail_back_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to aims")
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = aim.category.ifBlank { "Aim" },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = aim.title,
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = { onEditAim(aim) },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("aim_detail_edit_button"),
      ) {
        Icon(Icons.Outlined.Edit, contentDescription = "Edit aim")
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    LazyColumn(
      contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      // Overview Card
      item(key = "aim_overview") {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
          ) {
            if (aim.description.isNotBlank()) {
              Text(
                text = aim.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              AimStatus.entries.forEach { status ->
                FilterChip(
                  selected = aim.statusTier == status,
                  onClick = { onCycleAimStatus(aim, status) },
                  label = { Text(status.label, maxLines = 1) },
                  modifier = Modifier.testTag("aim_detail_status_${status.name.lowercase()}"),
                )
              }
            }
            val msDone = aim.completedMilestoneCount
            val msTotal = aim.milestones.size
            val progressPct = if (msTotal > 0) aim.milestoneProgressPercent else 0
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = if (msTotal > 0) "$msDone/$msTotal milestones · ${linkedTasks.size} tasks" else "${linkedTasks.size} linked tasks",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (msTotal > 0) {
                Text(
                  text = "$progressPct%",
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            if (msTotal > 0) {
              LinearProgressIndicator(
                progress = { aim.milestoneProgress },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(CircleShape),
              )
            }
            if (targetDayKey != null) {
              Text(
                text = "Target date: $targetDayKey",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Entity Calendar Card
      item(key = "aim_calendar") {
        TaskProgressCalendarCard(
          data = calendarData,
          selectedDayKey = selectedDayKey,
          todayKey = todayKey,
          onSelectDay = { selectedDayKey = it },
          onChangeMonth = { monthAnchorKey = it },
          onJumpToday = {
            monthAnchorKey = todayKey
            selectedDayKey = todayKey
          },
        )
      }

      // Milestones Section
      item(key = "aim_milestones_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Milestones (${aim.milestones.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }
      if (aim.milestones.isEmpty()) {
        item(key = "aim_milestones_empty") {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No milestones yet. Edit this aim to add milestones.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      } else {
        items(items = aim.milestones, key = { "ams_${it.id}" }) { ms ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.medium)
              .clickable { onOpenMilestone(aim, ms) }
              .testTag("aim_detail_milestone_${ms.id}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(22.dp)
                  .clip(CircleShape)
                  .background(if (ms.completed) MaterialTheme.colorScheme.secondary else Color.Transparent)
                  .border(
                    1.6.dp,
                    if (ms.completed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                    CircleShape,
                  )
                  .clickable(role = Role.Checkbox) { onToggleMilestone(aim, ms.id) },
              ) {
                if (ms.completed) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Milestone completed",
                    tint = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(13.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = ms.title,
                  style = MaterialTheme.typography.bodyMedium.copy(
                    textDecoration = if (ms.completed) TextDecoration.LineThrough else TextDecoration.None,
                  ),
                  color = if (ms.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                val msTaskCount = linkedTasks.count { it.milestoneId == ms.id }
                val meta = listOfNotNull(
                  ms.targetDateKey?.let { "Due $it" },
                  if (msTaskCount > 0) "$msTaskCount tasks" else null,
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                  Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Icon(
                imageVector = Icons.Outlined.Flag,
                contentDescription = "Open milestone",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      // Linked Tasks Header
      item(key = "aim_tasks_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Linked Tasks (${linkedTasks.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          OutlinedButton(
            onClick = { onNewTaskForAim(aim) },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("aim_detail_new_task_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("New task", maxLines = 1)
          }
        }
      }

      if (linkedTasks.isEmpty()) {
        item(key = "aim_tasks_empty") {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No tasks linked to this aim yet. New tasks created here stay scoped to this aim until promoted.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      } else {
        items(items = linkedTasks, key = { "atask_${it.id}" }) { task ->
          val logCount = remember(allJournalEntries, task.id) {
            TaskProgressJournalCalculator.getTaskJournalLogCount(allJournalEntries, task.id)
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.medium)
              .combinedClickable(
                onClick = { onEditTask(task) },
                onDoubleClick = { onOpenTaskJournal(task, null) },
              )
              .testTag("aim_detail_task_row_${task.id}"),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (task.completed) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .border(
                      1.6.dp,
                      if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                      CircleShape,
                    )
                    .clickable(role = Role.Checkbox) { onToggleTaskComplete(task) },
                ) {
                  if (task.completed) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Task completed",
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(13.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val meta = listOfNotNull(
                    if (task.aimOnly) "Aim-only" else "In Tasks",
                    if (task.subtasks.isNotEmpty()) "${task.completedSubtaskCount}/${task.subtasks.size} steps" else null,
                    if (logCount > 0) "$logCount logs" else null,
                  ).joinToString(" · ")
                  Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (task.aimOnly) {
                  IconButton(
                    onClick = { onPromoteTaskToTasks(task) },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("aim_detail_promote_task_${task.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.OpenInNew,
                      contentDescription = "Show ${task.title} in Tasks",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                IconButton(
                  onClick = { onOpenTaskJournal(task, null) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("aim_detail_task_journal_${task.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = "Open journal for ${task.title}",
                    tint = if (logCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
                IconButton(
                  onClick = { pendingDeleteTask = task },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("aim_detail_delete_task_${task.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete task ${task.title}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              if (task.subtasks.isNotEmpty()) {
                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                  modifier = Modifier.padding(horizontal = 12.dp),
                )
                task.subtasks.forEach { sub ->
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .fillMaxWidth()
                      .combinedClickable(
                        onClick = { onToggleSubtask(task, sub.id) },
                        onDoubleClick = { onOpenTaskJournal(task, sub) },
                      )
                      .padding(start = 36.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)
                      .testTag("aim_detail_subtask_${sub.id}"),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (sub.completed) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(
                          1.4.dp,
                          if (sub.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                          CircleShape,
                        ),
                    ) {
                      if (sub.completed) {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = "Subtask completed",
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(10.dp),
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = sub.title,
                      style = MaterialTheme.typography.bodySmall.copy(
                        textDecoration = if (sub.completed) TextDecoration.LineThrough else TextDecoration.None,
                      ),
                      color = if (sub.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    IconButton(
                      onClick = { onOpenTaskJournal(task, sub) },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("aim_detail_subtask_journal_${sub.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = "Open journal for ${sub.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                    IconButton(
                      onClick = { pendingDeleteSubtask = task to sub },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("aim_detail_delete_subtask_${sub.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete subtask ${sub.title}",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Aim Progress Log Composer
      item(key = "aim_log_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Timeline (${timelineEvents.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          OutlinedButton(
            onClick = { composerExpanded = !composerExpanded },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("aim_detail_toggle_composer"),
          ) {
            Icon(
              imageVector = if (composerExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.Add,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(if (composerExpanded) "Hide" else "Log progress", maxLines = 1)
          }
        }
      }

      item(key = "aim_log_composer") {
        AnimatedVisibility(visible = composerExpanded) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              OutlinedTextField(
                value = logTitle,
                onValueChange = { if (it.length <= JournalEntryItem.MAX_TITLE_LENGTH) logTitle = it },
                label = { Text("Headline ($selectedDayKey)") },
                placeholder = { Text("Progress check-in on ${aim.title}") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = logContent,
                onValueChange = { if (it.length <= JournalEntryItem.MAX_CONTENT_LENGTH) logContent = it },
                label = { Text("Notes & reflection") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = if (includeProgress) "Progress: ${logProgress.roundToInt()}%" else "Progress omitted",
                  style = MaterialTheme.typography.labelLarge,
                )
                TextButton(onClick = { includeProgress = !includeProgress }) {
                  Text(if (includeProgress) "Omit" else "Attach")
                }
              }
              if (includeProgress) {
                Slider(
                  value = logProgress,
                  onValueChange = { logProgress = it },
                  valueRange = 0f..100f,
                )
              }
              Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Button(
                  enabled = logTitle.isNotBlank() || logContent.isNotBlank(),
                  onClick = {
                    val headline = logTitle.trim().ifBlank { "${aim.title} update" }
                    onSaveAimJournalLog(
                      selectedDayKey,
                      headline,
                      logContent.trim(),
                      logMood,
                      logEnergy,
                      if (includeProgress) logProgress.roundToInt() else null,
                    )
                    logTitle = ""
                    logContent = ""
                    composerExpanded = false
                  },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("aim_detail_save_log_button"),
                ) {
                  Text("Save log")
                }
              }
            }
          }
        }
      }

      if (timelineEvents.isEmpty()) {
        item(key = "aim_timeline_empty") {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No progress events logged for this aim yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      } else {
        items(items = timelineEvents, key = { it.id }) { event ->
          AimTimelineEventRow(
            event = event,
            onClick = event.journalEntry?.let { entry -> { onOpenJournalEntry(entry.id) } },
          )
        }
      }
    }
  }

  pendingDeleteTask?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDeleteTask = null },
      title = { Text("Delete task?") },
      text = { Text("Permanently remove \"${target.title}\" and its subtasks?") },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteTask(target)
            pendingDeleteTask = null
          },
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteTask = null }) { Text("Cancel") }
      },
    )
  }

  pendingDeleteSubtask?.let { (parent, sub) ->
    AlertDialog(
      onDismissRequest = { pendingDeleteSubtask = null },
      title = { Text("Delete subtask?") },
      text = { Text("Remove \"${sub.title}\" from \"${parent.title}\"?") },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteSubtask(parent, sub.id)
            pendingDeleteSubtask = null
          },
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteSubtask = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun AimTimelineEventRow(
  event: AimTimelineEvent,
  onClick: (() -> Unit)?,
) {
  val icon = when (event.kind) {
    AimTimelineEventKind.JOURNAL -> Icons.AutoMirrored.Outlined.MenuBook
    AimTimelineEventKind.MILESTONE_JOURNAL -> Icons.Outlined.Flag
    AimTimelineEventKind.TASK_JOURNAL -> Icons.Outlined.MenuBook
    AimTimelineEventKind.MILESTONE_DONE -> Icons.Outlined.CheckCircle
    AimTimelineEventKind.AIM_ACHIEVED -> Icons.Outlined.TrackChanges
  }
  val tint = when (event.kind) {
    AimTimelineEventKind.JOURNAL -> MaterialTheme.colorScheme.primary
    AimTimelineEventKind.MILESTONE_JOURNAL -> MaterialTheme.colorScheme.tertiary
    AimTimelineEventKind.TASK_JOURNAL -> MaterialTheme.colorScheme.secondary
    AimTimelineEventKind.MILESTONE_DONE -> MaterialTheme.colorScheme.secondary
    AimTimelineEventKind.AIM_ACHIEVED -> MaterialTheme.colorScheme.primary
  }
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(12.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(28.dp)
          .clip(CircleShape)
          .background(tint.copy(alpha = 0.14f)),
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = event.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = event.dayKey,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val meta = listOfNotNull(
          event.contextLabel,
          event.subtitle?.takeIf { it.isNotBlank() },
          event.progressPercent?.let { "$it%" },
        ).joinToString(" · ")
        if (meta.isNotEmpty()) {
          Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
