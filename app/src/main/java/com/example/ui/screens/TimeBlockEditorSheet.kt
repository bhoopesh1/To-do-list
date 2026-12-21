package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AimItem
import com.example.data.model.AimStatus
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.TimeBlockTimelineLayout
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimeBlockEditorSheet(
  editingBlock: TimeBlockItem?,
  prefillTask: TaskItem? = null,
  prefillSubtask: SubtaskItem? = null,
  dayKey: String,
  initialStartMinuteOfDay: Int,
  initialDurationMinutes: Int,
  slotMinutes: Int = 60,
  dayStartMinute: Int = 0,
  existingDayBlocks: List<TimeBlockItem> = emptyList(),
  availableCategories: List<String>,
  availableAims: List<AimItem> = emptyList(),
  activeTasks: List<TaskItem>,
  onDismiss: () -> Unit,
  onSave: (
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
    aimId: String?,
    linkedSubtaskId: String?,
  ) -> Unit,
  onDelete: ((TimeBlockItem) -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var title by remember(editingBlock, prefillTask, prefillSubtask) {
    mutableStateOf(
      editingBlock?.title
        ?: prefillSubtask?.title?.take(TimeBlockItem.MAX_TITLE_LENGTH)
        ?: prefillTask?.title?.take(TimeBlockItem.MAX_TITLE_LENGTH).orEmpty(),
    )
  }
  var notes by remember(editingBlock, prefillTask, prefillSubtask) {
    mutableStateOf(
      editingBlock?.notes
        ?: if (prefillTask != null && prefillSubtask != null) {
          TaskMetricsCalculator.formatNotesForSubtaskBlock(prefillTask, prefillSubtask)
        } else {
          prefillTask?.formatNotesForTimeBlock().orEmpty()
        },
    )
  }
  var startMinuteOfDay by remember(editingBlock, initialStartMinuteOfDay) {
    mutableIntStateOf((editingBlock?.startMinuteOfDay ?: initialStartMinuteOfDay).coerceIn(0, 1439))
  }
  var durationMinutes by remember(editingBlock, initialDurationMinutes) {
    mutableIntStateOf(
      (editingBlock?.durationMinutes ?: initialDurationMinutes).coerceIn(
        TimeBlockItem.MIN_DURATION_MINUTES,
        TimeBlockItem.MAX_DURATION_MINUTES,
      ),
    )
  }
  var priority by remember(editingBlock, prefillTask, prefillSubtask) {
    mutableStateOf(
      editingBlock?.priorityTier
        ?: if (prefillTask != null && prefillSubtask != null) {
          TaskMetricsCalculator.resolveSubtaskPriority(prefillSubtask, prefillTask)
        } else {
          prefillTask?.priorityTier ?: TaskPriority.MEDIUM
        },
    )
  }
  var category by remember(editingBlock, prefillTask, prefillSubtask) {
    mutableStateOf(
      editingBlock?.category
        ?: if (prefillTask != null && prefillSubtask != null) {
          TaskMetricsCalculator.resolveSubtaskCategory(prefillSubtask, prefillTask)
        } else {
          prefillTask?.category ?: TaskItem.DEFAULT_CATEGORIES.first()
        },
    )
  }
  var linkedTaskId by remember(editingBlock, prefillTask) {
    mutableStateOf(editingBlock?.linkedTaskId ?: prefillTask?.id)
  }
  var linkedSubtaskId by remember(editingBlock, prefillSubtask) {
    mutableStateOf(editingBlock?.linkedSubtaskId ?: prefillSubtask?.id)
  }
  var aimId by remember(editingBlock, prefillTask) {
    mutableStateOf(editingBlock?.aimId ?: prefillTask?.aimId)
  }

  var customCategoryDraft by remember { mutableStateOf("") }
  var showCustomCategoryField by remember { mutableStateOf(false) }
  var showStartTimePicker by remember { mutableStateOf(false) }
  var showCustomDurationDialog by remember { mutableStateOf(false) }
  var validationError by remember { mutableStateOf<String?>(null) }
  val nowRoundedMinute = remember { currentRoundedMinuteOfDay() }

  val categoryOptions = remember(availableCategories, category) {
    (availableCategories + category).filter { it.isNotBlank() }.distinct()
  }
  val isPresetDuration = remember(durationMinutes) {
    TimeBlockDuration.entries.any { it.minutes == durationMinutes }
  }
  val quickTasks = remember(activeTasks) {
    activeTasks.filter { !it.completed }.take(12)
  }
  val conflictingBlock = remember(existingDayBlocks, startMinuteOfDay, durationMinutes, editingBlock?.id) {
    TimeBlockTimelineLayout.findConflictingBlock(
      dayBlocks = existingDayBlocks,
      startMinuteOfDay = startMinuteOfDay,
      durationMinutes = durationMinutes,
      excludingBlockId = editingBlock?.id,
    )
  }
  val suggestedFreeStart = remember(conflictingBlock, existingDayBlocks, startMinuteOfDay, durationMinutes, editingBlock?.id) {
    if (conflictingBlock == null) {
      null
    } else {
      TimeBlockTimelineLayout.nextAvailableStartMinute(
        dayBlocks = existingDayBlocks,
        preferredStartMinute = startMinuteOfDay,
        durationMinutes = durationMinutes,
        excludingBlockId = editingBlock?.id,
      )
    }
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
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (editingBlock == null) "New time block" else "Edit time block",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = TimeBlockFormatters.formatDayTitle(editingBlock?.dayKey ?: dayKey),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (editingBlock != null && onDelete != null) {
          IconButton(
            onClick = {
              onDelete(editingBlock)
              onDismiss()
            },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("block_editor_delete_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete time block",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      if (editingBlock == null && prefillTask != null) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.TaskAlt,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = when {
                prefillSubtask != null -> "Linked to subtask \"${prefillSubtask.title}\" of \"${prefillTask.title}\""
                prefillTask.hasSubtasks -> "Linked to task · ${prefillTask.subtasks.size} subtask${if (prefillTask.subtasks.size == 1) "" else "s"} added to block notes"
                else -> "Linked to task \"${prefillTask.title}\""
              },
              style = MaterialTheme.typography.bodySmall,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
      }

      if (quickTasks.isNotEmpty()) {
        Text(
          text = "Link an active task (optional)",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          quickTasks.forEach { task ->
            val selected = linkedTaskId == task.id
            FilterChip(
              selected = selected,
              onClick = {
                if (selected) {
                  linkedTaskId = null
                  linkedSubtaskId = null
                } else {
                  linkedTaskId = task.id
                  linkedSubtaskId = null
                  title = task.title.take(TimeBlockItem.MAX_TITLE_LENGTH)
                  val taskFormattedNotes = task.formatNotesForTimeBlock()
                  if (taskFormattedNotes.isNotBlank()) {
                    notes = taskFormattedNotes
                  }
                  priority = task.priorityTier
                  category = task.category
                  aimId = task.aimId ?: aimId
                  validationError = null
                }
              },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.TaskAlt,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = {
                Text(
                  text = task.title,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
      }

      OutlinedTextField(
        value = title,
        onValueChange = {
          if (it.length <= TimeBlockItem.MAX_TITLE_LENGTH) {
            title = it
            validationError = null
          }
        },
        label = { Text("Block title") },
        placeholder = { Text("Deep work, design review, workout...") },
        singleLine = true,
        isError = validationError != null,
        supportingText = {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(validationError ?: "Required")
            Text("${title.length}/${TimeBlockItem.MAX_TITLE_LENGTH}")
          }
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("block_editor_title_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = notes,
        onValueChange = {
          if (it.length <= TimeBlockItem.MAX_NOTES_LENGTH) notes = it
        },
        label = { Text("Notes (optional)") },
        placeholder = { Text("Goal or checklist for this block") },
        minLines = 2,
        maxLines = 3,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("block_editor_notes_input"),
      )

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "Start time & duration",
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
              Column {
                Text(
                  text = TimeBlockFormatters.formatRange(startMinuteOfDay, durationMinutes),
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                val coveredSlotsPreview = remember(startMinuteOfDay, durationMinutes, slotMinutes, dayStartMinute) {
                  TimeBlockTimelineLayout.countCoveredSlots(
                    startMinuteOfDay = startMinuteOfDay,
                    durationMinutes = durationMinutes,
                    slotMinutes = slotMinutes,
                    dayStartMinute = dayStartMinute,
                  )
                }
                val durationLabel = TimeBlockDuration.formatMinutes(durationMinutes)
                val slotLabel = TimeBlockDuration.formatMinutes(slotMinutes)
                Text(
                  text = if (coveredSlotsPreview > 1) {
                    "Duration: $durationLabel · Covers $coveredSlotsPreview × $slotLabel slots"
                  } else {
                    "Duration: $durationLabel · 1 × $slotLabel slot"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = if (coveredSlotsPreview > 1) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                )
              }
            }
            OutlinedButton(
              onClick = { showStartTimePicker = true },
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("block_editor_start_time_button"),
            ) {
              Text(
                text = TimeBlockFormatters.formatMinuteOfDay(startMinuteOfDay),
                maxLines = 1,
                softWrap = false,
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            listOf(
              "Now" to nowRoundedMinute,
              "9:00 AM" to 540,
              "12:00 PM" to 720,
              "3:00 PM" to 900,
              "6:00 PM" to 1080,
            ).forEach { (label, minuteValue) ->
              FilterChip(
                selected = startMinuteOfDay == minuteValue,
                onClick = { startMinuteOfDay = minuteValue },
                label = { Text(label, maxLines = 1) },
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          Text(
            text = "Block size",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            TimeBlockDuration.entries.forEach { preset ->
              FilterChip(
                selected = durationMinutes == preset.minutes,
                onClick = { durationMinutes = preset.minutes },
                label = { Text(preset.shortLabel, maxLines = 1) },
                modifier = Modifier.testTag("block_editor_duration_${preset.shortLabel}"),
              )
            }
            FilterChip(
              selected = !isPresetDuration,
              onClick = { showCustomDurationDialog = true },
              label = {
                Text(
                  text = if (!isPresetDuration) {
                    "Custom · ${TimeBlockDuration.formatMinutes(durationMinutes)}"
                  } else {
                    "Custom"
                  },
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("block_editor_duration_custom"),
            )
          }

          if (conflictingBlock != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
              shape = MaterialTheme.shapes.small,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("block_editor_conflict_banner"),
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  val conflictRange = TimeBlockFormatters.formatRange(
                    conflictingBlock.startMinuteOfDay,
                    conflictingBlock.durationMinutes,
                  )
                  Text(
                    text = "Busy time ($conflictRange · \"${conflictingBlock.title}\") cannot be assigned to different work.",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
                if (suggestedFreeStart != null) {
                  Spacer(modifier = Modifier.height(6.dp))
                  OutlinedButton(
                    onClick = { startMinuteOfDay = suggestedFreeStart },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                      .heightIn(min = 40.dp)
                      .testTag("block_editor_use_free_time_button"),
                  ) {
                    Text(
                      text = "Use free time (${TimeBlockFormatters.formatRange(suggestedFreeStart, durationMinutes)})",
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }
      }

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
            modifier = Modifier.testTag("block_editor_priority_${tier.name.lowercase()}"),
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
            onValueChange = { if (it.length <= TimeBlockItem.MAX_CATEGORY_LENGTH) customCategoryDraft = it },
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

      val selectableAims = remember(availableAims, aimId) {
        availableAims.filter {
          it.id == aimId || it.statusTier == AimStatus.ACTIVE || it.statusTier == AimStatus.PAUSED
        }
      }
      if (selectableAims.isNotEmpty()) {
        Spacer(modifier = Modifier.height(18.dp))
        Text(
          text = "Link to Aim (optional)",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          FilterChip(
            selected = aimId.isNullOrBlank(),
            onClick = { aimId = null },
            label = { Text("No aim", maxLines = 1) },
          )
          selectableAims.forEach { aim ->
            FilterChip(
              selected = aimId == aim.id,
              onClick = { aimId = if (aimId == aim.id) null else aim.id },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.TrackChanges,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text(aim.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.testTag("block_editor_aim_chip_${aim.id}"),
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
              validationError = "Please enter a block title"
              return@Button
            }
            if (conflictingBlock != null) {
              return@Button
            }
            onSave(
              title,
              notes,
              editingBlock?.dayKey ?: dayKey,
              startMinuteOfDay,
              durationMinutes,
              priority,
              category,
              linkedTaskId,
              aimId,
              linkedSubtaskId,
            )
          },
          enabled = conflictingBlock == null,
          modifier = Modifier
            .weight(1.4f)
            .heightIn(min = 50.dp)
            .testTag("block_editor_save_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Text(if (editingBlock == null) "Create block" else "Save changes", maxLines = 1)
        }
      }
    }
  }

  if (showStartTimePicker) {
    val timePickerState = rememberTimePickerState(
      initialHour = startMinuteOfDay / 60,
      initialMinute = startMinuteOfDay % 60,
    )
    AlertDialog(
      onDismissRequest = { showStartTimePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            startMinuteOfDay = (timePickerState.hour * 60 + timePickerState.minute).coerceIn(0, 1439)
            showStartTimePicker = false
          },
        ) {
          Text("Set time")
        }
      },
      dismissButton = {
        TextButton(onClick = { showStartTimePicker = false }) { Text("Cancel") }
      },
      title = { Text("Block start time") },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = timePickerState)
        }
      },
    )
  }

  if (showCustomDurationDialog) {
    var hoursText by remember(durationMinutes) { mutableStateOf((durationMinutes / 60).toString()) }
    var minutesText by remember(durationMinutes) { mutableStateOf((durationMinutes % 60).toString()) }
    var customError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { showCustomDurationDialog = false },
      title = { Text("Custom block duration") },
      text = {
        Column {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = hoursText,
              onValueChange = {
                hoursText = it.filter { ch -> ch.isDigit() }.take(2)
                customError = null
              },
              label = { Text("Hours") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = minutesText,
              onValueChange = {
                minutesText = it.filter { ch -> ch.isDigit() }.take(3)
                customError = null
              },
              label = { Text("Minutes") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }
          if (customError != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = customError.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            val h = hoursText.toIntOrNull() ?: 0
            val m = minutesText.toIntOrNull() ?: 0
            val total = h * 60 + m
            if (total < TimeBlockItem.MIN_DURATION_MINUTES || total > TimeBlockItem.MAX_DURATION_MINUTES) {
              customError = "Enter between 5m and 24h (1440m)"
            } else {
              durationMinutes = total
              showCustomDurationDialog = false
            }
          },
        ) {
          Text("Apply")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCustomDurationDialog = false }) { Text("Cancel") }
      },
    )
  }
}

private val REUSABLE_EDITOR_CALENDAR = object : ThreadLocal<Calendar>() {
  override fun initialValue(): Calendar = Calendar.getInstance()
}

private fun currentRoundedMinuteOfDay(): Int {
  val cal = (REUSABLE_EDITOR_CALENDAR.get() ?: Calendar.getInstance()).apply {
    timeInMillis = System.currentTimeMillis()
  }
  val minutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
  return ((minutes / 5) * 5).coerceIn(0, 1435)
}
