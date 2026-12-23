package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.AlertDialog
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.MilestoneCalculator
import com.example.viewmodel.MilestoneProgressMetrics
import com.example.viewmodel.MilestoneTimelineEvent
import com.example.viewmodel.MilestoneTimelineEventKind
import kotlin.math.roundToInt

private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun MilestoneDetailScreen(
  aim: AimItem,
  milestone: AimMilestoneItem,
  metrics: MilestoneProgressMetrics,
  allTasks: List<TaskItem>,
  allBlocks: List<TimeBlockItem>,
  allJournalEntries: List<JournalEntryItem>,
  onBack: () -> Unit,
  onToggleMilestoneCompleted: (AimItem, String) -> Unit,
  onUpdateMilestoneMeta: (AimItem, String, String, String, String?) -> Unit,
  onNewTaskForMilestone: (AimItem, AimMilestoneItem) -> Unit,
  onLinkTaskToMilestone: (TaskItem, String?, String?) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onSaveProgressLog: (
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    energyLevel: Int,
    progressPercent: Int?,
  ) -> Unit,
  onEditJournalEntry: (JournalEntryItem) -> Unit,
  onDeleteJournalEntry: (JournalEntryItem) -> Unit,
  onOpenJournalEntry: (String) -> Unit,
  onOpenTaskJournal: ((TaskItem, SubtaskItem?) -> Unit)? = null,
  onDeleteTask: ((TaskItem) -> Unit)? = null,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onDeleteSubtask: ((TaskItem, String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  var pendingDeleteTask by remember { mutableStateOf<TaskItem?>(null) }
  var pendingDeleteSubtask by remember { mutableStateOf<Pair<TaskItem, SubtaskItem>?>(null) }

  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
  val linkedTasks = remember(allTasks, milestone.id) {
    allTasks.filter { it.milestoneId == milestone.id }
  }
  val linkableTasks = remember(allTasks, aim.id, milestone.id) {
    allTasks.filter { it.aimId == aim.id && it.milestoneId != milestone.id }
  }
  val linkedJournals = remember(allJournalEntries, milestone.id) {
    allJournalEntries
      .filter { it.milestoneId == milestone.id }
      .sortedWith(
        compareByDescending<JournalEntryItem> { it.dayKey }
          .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L },
      )
  }
  val timelineEvents = remember(milestone, allTasks, allJournalEntries) {
    MilestoneCalculator.buildMilestoneTimeline(
      milestone = milestone,
      tasks = allTasks,
      journalEntries = allJournalEntries,
    )
  }

  var editTitle by remember(milestone.id, milestone.title) { mutableStateOf(milestone.title) }
  var editNotes by remember(milestone.id, milestone.notes) { mutableStateOf(milestone.notes) }
  var editTargetDate by remember(milestone.id, milestone.targetDateKey) {
    mutableStateOf(milestone.targetDateKey.orEmpty())
  }
  var showMetaEditor by rememberSaveable(milestone.id) { mutableStateOf(false) }
  var showLinkTaskDialog by remember { mutableStateOf(false) }

  // Inline progress log composer
  var composerExpanded by rememberSaveable(milestone.id) { mutableStateOf(false) }
  var logTitle by remember(milestone.id) { mutableStateOf("") }
  var logContent by remember(milestone.id) { mutableStateOf("") }
  var logMood by remember(milestone.id) { mutableStateOf(JournalMood.CALM) }
  var logEnergy by remember(milestone.id) { mutableIntStateOf(3) }
  var logIncludeProgress by remember(milestone.id) { mutableStateOf(true) }
  var logProgressSlider by remember(milestone.id, metrics.progressPercent) {
    mutableFloatStateOf(metrics.progressPercent.toFloat())
  }

  val metaDirty = editTitle.trim() != milestone.title ||
    editNotes.trim() != milestone.notes ||
    editTargetDate.trim() != milestone.targetDateKey.orEmpty()
  val targetInvalid = editTargetDate.isNotBlank() && !DATE_KEY_REGEX.matches(editTargetDate.trim())

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .testTag("milestone_detail_screen"),
  ) {
    // Top bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 1.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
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
              .testTag("milestone_detail_back"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back to Aims",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = aim.title,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = milestone.title,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = { showMetaEditor = !showMetaEditor },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("milestone_detail_edit_meta"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit milestone details",
              tint = if (showMetaEditor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      }
    }

    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
    ) {
      // Progress Summary Hero
      item(key = "hero") {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (milestone.completed) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .border(
                      2.dp,
                      if (milestone.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                      CircleShape,
                    )
                    .clickable(role = Role.Checkbox) { onToggleMilestoneCompleted(aim, milestone.id) }
                    .testTag("milestone_detail_toggle_complete"),
                ) {
                  if (milestone.completed) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Milestone reached",
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
                Column {
                  Text(
                    text = if (milestone.completed) "Completed" else "In progress",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  milestone.targetDateKey?.let { dateKey ->
                    Text(
                      text = "Target: $dateKey",
                      style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
              Text(
                text = "${metrics.progressPercent}%",
                style = MaterialTheme.typography.headlineMedium.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.primary,
              )
            }

            LinearProgressIndicator(
              progress = { (metrics.progressPercent.coerceIn(0, 100)) / 100f },
              modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            )

            if (milestone.notes.isNotBlank()) {
              Text(
                text = milestone.notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              MilestoneMetricChip("Tasks", "${metrics.completedTasks}/${metrics.totalTasks}")
              if (metrics.totalSubtasks > 0) {
                MilestoneMetricChip("Subtasks", "${metrics.doneSubtasks}/${metrics.totalSubtasks}")
              }
              MilestoneMetricChip("Logs", "${metrics.logCount}")
              if (metrics.scheduledMinutes > 0) {
                MilestoneMetricChip(
                  "Time",
                  "${MilestoneCalculator.formatMinutesShort(metrics.completedMinutes)}/${MilestoneCalculator.formatMinutesShort(metrics.scheduledMinutes)}",
                )
              }
              if (metrics.overdueTasks > 0) {
                MilestoneMetricChip("Overdue", "${metrics.overdueTasks}", isError = true)
              }
            }
          }
        }
      }

      // Collapsible Metadata Editor
      item(key = "meta_editor") {
        AnimatedVisibility(visible = showMetaEditor) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              Text(
                text = "Milestone Details",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              OutlinedTextField(
                value = editTitle,
                onValueChange = { if (it.length <= AimItem.MAX_MILESTONE_TITLE_LENGTH) editTitle = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("milestone_meta_title_input"),
              )
              OutlinedTextField(
                value = editTargetDate,
                onValueChange = { if (it.length <= 10) editTargetDate = it },
                label = { Text("Target date (YYYY-MM-DD, optional)") },
                placeholder = { Text("2026-12-31") },
                singleLine = true,
                isError = targetInvalid,
                supportingText = if (targetInvalid) {
                  { Text("Use YYYY-MM-DD format or leave blank") }
                } else null,
                leadingIcon = { Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("milestone_meta_target_input"),
              )
              OutlinedTextField(
                value = editNotes,
                onValueChange = { if (it.length <= AimMilestoneItem.MAX_NOTES_LENGTH) editNotes = it },
                label = { Text("Notes") },
                minLines = 2,
                maxLines = 5,
                supportingText = { Text("${editNotes.length}/${AimMilestoneItem.MAX_NOTES_LENGTH}") },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("milestone_meta_notes_input"),
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                OutlinedButton(
                  onClick = {
                    editTitle = milestone.title
                    editNotes = milestone.notes
                    editTargetDate = milestone.targetDateKey.orEmpty()
                    showMetaEditor = false
                  },
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                ) {
                  Text("Cancel")
                }
                Button(
                  onClick = {
                    onUpdateMilestoneMeta(
                      aim,
                      milestone.id,
                      editTitle,
                      editNotes,
                      editTargetDate.trim().takeIf { it.isNotEmpty() },
                    )
                    showMetaEditor = false
                  },
                  enabled = editTitle.trim().isNotEmpty() && !targetInvalid && metaDirty,
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("milestone_meta_save_button"),
                ) {
                  Text("Save")
                }
              }
            }
          }
        }
      }

      // Trend Chart
      item(key = "trend_chart") {
        val chartPoints = remember(linkedJournals) {
          linkedJournals
            .filter { it.progressPercent != null }
            .sortedWith(
              compareBy<JournalEntryItem> { it.dayKey }
                .thenBy { it.updatedAt?.toDate()?.time ?: 0L },
            )
            .map { it.dayKey.takeLast(5) to (it.progressPercent ?: 0) }
        }
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "Progress Trend",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              metrics.latestProgressPercent?.let { latest ->
                Text(
                  text = "Latest $latest%",
                  style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            if (chartPoints.isEmpty()) {
              Text(
                text = "Log a progress check-in below with a percentage to see your trend line.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              MilestoneTrendChart(
                points = chartPoints,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(140.dp),
              )
              Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = chartPoints.first().first,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (chartPoints.size > 1) {
                  Text(
                    text = chartPoints.last().first,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      // Linked Tasks Header & Actions
      item(key = "tasks_header") {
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
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (linkableTasks.isNotEmpty()) {
              OutlinedButton(
                onClick = { showLinkTaskDialog = true },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("milestone_link_existing_task"),
              ) {
                Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Link", maxLines = 1)
              }
            }
            Button(
              onClick = { onNewTaskForMilestone(aim, milestone) },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("milestone_new_task_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("New task", maxLines = 1)
            }
          }
        }
      }

      if (linkedTasks.isEmpty()) {
        item(key = "tasks_empty") {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No tasks linked to this milestone yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      } else {
        items(items = linkedTasks, key = { "mtask_${it.id}" }) { task ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.medium)
              .combinedClickable(
                onClick = { onEditTask(task) },
                onDoubleClick = onOpenTaskJournal?.let { open ->
                  { open(task, null) }
                },
              )
              .testTag("milestone_task_row_${task.id}"),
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
                  val subDone = task.subtasks.count { it.completed }
                  val subTotal = task.subtasks.size
                  if (subTotal > 0 || task.category.isNotBlank()) {
                    Text(
                      text = listOfNotNull(
                        task.category.takeIf { it.isNotBlank() },
                        if (subTotal > 0) "$subDone/$subTotal subtasks" else null,
                      ).joinToString(" · "),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                if (onOpenTaskJournal != null) {
                  IconButton(
                    onClick = { onOpenTaskJournal(task, null) },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("milestone_task_journal_${task.id}"),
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
                  onClick = { onLinkTaskToMilestone(task, task.aimId, null) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("milestone_unlink_task_${task.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.LinkOff,
                    contentDescription = "Unlink task from milestone",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
                if (onDeleteTask != null) {
                  IconButton(
                    onClick = { pendingDeleteTask = task },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("milestone_delete_task_${task.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = "Delete task ${task.title}",
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                  }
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
                        onClick = { onToggleSubtask?.invoke(task, sub.id) },
                        onDoubleClick = onOpenTaskJournal?.let { open ->
                          { open(task, sub) }
                        },
                      )
                      .padding(start = 36.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)
                      .testTag("milestone_subtask_row_${sub.id}"),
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
                    if (onOpenTaskJournal != null) {
                      IconButton(
                        onClick = { onOpenTaskJournal(task, sub) },
                        modifier = Modifier
                          .minimumInteractiveComponentSize()
                          .testTag("milestone_subtask_journal_${sub.id}"),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.MenuBook,
                          contentDescription = "Open journal for ${sub.title}",
                          tint = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(15.dp),
                        )
                      }
                    }
                    if (onDeleteSubtask != null) {
                      IconButton(
                        onClick = { pendingDeleteSubtask = task to sub },
                        modifier = Modifier
                          .minimumInteractiveComponentSize()
                          .testTag("milestone_delete_subtask_${sub.id}"),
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
      }

      // Progress Logs Header & Inline Composer
      item(key = "logs_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Progress Logs (${linkedJournals.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          OutlinedButton(
            onClick = { composerExpanded = !composerExpanded },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("milestone_toggle_log_composer"),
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

      item(key = "logs_composer") {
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
                label = { Text("Headline") },
                placeholder = { Text("Progress check-in on ${milestone.title}") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("milestone_log_title_input"),
              )
              OutlinedTextField(
                value = logContent,
                onValueChange = { if (it.length <= JournalEntryItem.MAX_CONTENT_LENGTH) logContent = it },
                label = { Text("Reflection / update") },
                minLines = 2,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {}),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("milestone_log_content_input"),
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
              ) {
                JournalMood.entries.forEach { mood ->
                  FilterChip(
                    selected = logMood == mood,
                    onClick = { logMood = mood },
                    label = { Text(mood.label, maxLines = 1) },
                  )
                }
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text("Energy: $logEnergy/5", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  for (lvl in 1..5) {
                    FilterChip(
                      selected = logEnergy == lvl,
                      onClick = { logEnergy = lvl },
                      label = { Text("$lvl") },
                    )
                  }
                }
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = if (logIncludeProgress) "Progress: ${logProgressSlider.roundToInt()}%" else "Attach progress %",
                  style = MaterialTheme.typography.labelLarge,
                )
                Switch(
                  checked = logIncludeProgress,
                  onCheckedChange = { logIncludeProgress = it },
                  modifier = Modifier.testTag("milestone_log_progress_switch"),
                )
              }
              if (logIncludeProgress) {
                Slider(
                  value = logProgressSlider,
                  onValueChange = { logProgressSlider = it },
                  valueRange = 0f..100f,
                  modifier = Modifier.testTag("milestone_log_progress_slider"),
                )
              }
              Button(
                onClick = {
                  val titleToSave = logTitle.trim().ifEmpty { "Progress: ${milestone.title}" }
                  onSaveProgressLog(
                    todayKey,
                    titleToSave,
                    logContent.trim(),
                    logMood,
                    logEnergy,
                    if (logIncludeProgress) logProgressSlider.roundToInt().coerceIn(0, 100) else null,
                  )
                  logTitle = ""
                  logContent = ""
                  composerExpanded = false
                },
                enabled = logTitle.isNotBlank() || logContent.isNotBlank() || logIncludeProgress,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("milestone_log_save_button"),
              ) {
                Text("Save progress log")
              }
            }
          }
        }
      }

      items(items = linkedJournals, key = { "mj_${it.id}" }) { entry ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onOpenJournalEntry(entry.id) }
            .testTag("milestone_journal_row_${entry.id}"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(14.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text = entry.dayKey,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                entry.progressPercent?.let { pct ->
                  Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(6.dp),
                  ) {
                    Text(
                      text = "$pct%",
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              Row {
                IconButton(
                  onClick = { onOpenJournalEntry(entry.id) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Outlined.OpenInNew, contentDescription = "Open in Journal", modifier = Modifier.size(16.dp))
                }
                IconButton(
                  onClick = { onEditJournalEntry(entry) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Outlined.Edit, contentDescription = "Edit log", modifier = Modifier.size(16.dp))
                }
                IconButton(
                  onClick = { onDeleteJournalEntry(entry) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete log",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
            Text(
              text = entry.title,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            if (entry.content.isNotBlank()) {
              Text(
                text = entry.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Unified Timeline
      if (timelineEvents.isNotEmpty()) {
        item(key = "timeline_header") {
          Text(
            text = "Timeline",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 6.dp),
          )
        }
        items(items = timelineEvents, key = { "tl_${it.id}" }) { event ->
          MilestoneTimelineRow(event = event)
        }
      }
    }
  }

  if (showLinkTaskDialog) {
    AlertDialog(
      onDismissRequest = { showLinkTaskDialog = false },
      title = { Text("Link existing task") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          linkableTasks.forEach { task ->
            Surface(
              onClick = {
                onLinkTaskToMilestone(task, aim.id, milestone.id)
                showLinkTaskDialog = false
              },
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = task.title,
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showLinkTaskDialog = false }) {
          Text("Close")
        }
      },
    )
  }

  pendingDeleteTask?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDeleteTask = null },
      title = { Text("Delete task?") },
      text = { Text("Permanently remove \"${target.title}\" and its subtasks from this milestone?") },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteTask?.invoke(target)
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
            onDeleteSubtask?.invoke(parent, sub.id)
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
private fun MilestoneMetricChip(
  label: String,
  value: String,
  isError: Boolean = false,
) {
  Surface(
    color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    shape = RoundedCornerShape(8.dp),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Text(text = label, style = MaterialTheme.typography.labelSmall)
      Text(
        text = value,
        style = MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.SemiBold,
        ),
      )
    }
  }
}

@Composable
private fun MilestoneTrendChart(
  points: List<Pair<String, Int>>,
  modifier: Modifier = Modifier,
) {
  val lineColor = MaterialTheme.colorScheme.primary
  val fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
  val gridColor = MaterialTheme.colorScheme.outlineVariant

  Canvas(modifier = modifier) {
    val padX = 12.dp.toPx()
    val padY = 12.dp.toPx()
    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
    val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

    // Horizontal reference lines (0%, 50%, 100%)
    listOf(0f, 0.5f, 1f).forEach { frac ->
      val y = padY + usableH * (1f - frac)
      drawLine(
        color = gridColor,
        start = Offset(padX, y),
        end = Offset(size.width - padX, y),
        strokeWidth = 1.dp.toPx(),
      )
    }

    val coords = points.mapIndexed { idx, pair ->
      val x = if (points.size == 1) {
        padX + usableW / 2f
      } else {
        padX + usableW * (idx.toFloat() / (points.size - 1).toFloat())
      }
      val pct = pair.second.coerceIn(0, 100) / 100f
      val y = padY + usableH * (1f - pct)
      Offset(x, y)
    }

    if (coords.size > 1) {
      val linePath = Path().apply {
        moveTo(coords.first().x, coords.first().y)
        for (i in 1 until coords.size) {
          lineTo(coords[i].x, coords[i].y)
        }
      }
      val fillPath = Path().apply {
        moveTo(coords.first().x, padY + usableH)
        coords.forEach { lineTo(it.x, it.y) }
        lineTo(coords.last().x, padY + usableH)
        close()
      }
      drawPath(path = fillPath, color = fillColor)
      drawPath(
        path = linePath,
        color = lineColor,
        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
    }

    coords.forEach { pt ->
      drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = pt)
    }
  }
}

@Composable
private fun MilestoneTimelineRow(event: MilestoneTimelineEvent) {
  val icon = when (event.kind) {
    MilestoneTimelineEventKind.JOURNAL -> Icons.AutoMirrored.Rounded.MenuBook
    MilestoneTimelineEventKind.TASK_DONE -> Icons.Outlined.CheckCircle
    MilestoneTimelineEventKind.MILESTONE_DONE -> Icons.Outlined.Flag
  }
  val tint = when (event.kind) {
    MilestoneTimelineEventKind.JOURNAL -> MaterialTheme.colorScheme.primary
    MilestoneTimelineEventKind.TASK_DONE -> MaterialTheme.colorScheme.secondary
    MilestoneTimelineEventKind.MILESTONE_DONE -> MaterialTheme.colorScheme.tertiary
  }
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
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
        event.subtitle?.takeIf { it.isNotBlank() },
        event.progressPercent?.let { "$it% logged" },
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
