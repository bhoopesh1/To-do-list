package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.model.AimItem
import com.example.data.model.AimStatus
import com.example.data.model.DailyTaskLogEntry
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TaskType
import com.example.data.model.TimeBlockFormatters
import com.example.ui.components.SubtaskReminderPickerDialog
import com.example.ui.components.TaskSubtaskProgressRow
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
  editingTask: TaskItem?,
  availableCategories: List<String>,
  availableAims: List<AimItem> = emptyList(),
  initialDueAtMillis: Long? = null,
  initialAimId: String? = null,
  initialMilestoneId: String? = null,
  initialParentTaskTitle: String? = null,
  initialTaskType: TaskType = TaskType.STANDARD,
  isScheduledInBlock: Boolean = false,
  onDismiss: () -> Unit,
  onSave: (
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean,
    dailyReminderHour: Int,
    dailyReminderMinute: Int,
    dailyReminderRandomEnabled: Boolean,
    dailyReminderRandomCount: Int,
    dailyReminderRandomStartHour: Int,
    dailyReminderRandomEndHour: Int,
    subtasks: List<SubtaskItem>,
    aimId: String?,
    milestoneId: String?,
    taskType: TaskType,
    priorityBySubtasks: Boolean,
    dailyLogs: List<DailyTaskLogEntry>?,
    scheduleInSeparateBlock: Boolean,
    manualActive: Boolean,
  ) -> Unit,
  onAddToTimeBlock: ((TaskItem) -> Unit)? = null,
  onRequestNotificationPermission: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }

  var title by remember(editingTask) { mutableStateOf(editingTask?.title.orEmpty()) }
  var notes by remember(editingTask) { mutableStateOf(editingTask?.notes.orEmpty()) }
  var taskType by remember(editingTask, initialTaskType) {
    mutableStateOf(editingTask?.taskTypeEnum ?: initialTaskType)
  }
  var priorityBySubtasks by remember(editingTask, initialTaskType) {
    mutableStateOf(editingTask?.priorityBySubtasks ?: (initialTaskType == TaskType.GENERAL))
  }
  var priority by remember(editingTask) { mutableStateOf(TaskPriority.fromRaw(editingTask?.priority)) }
  var category by remember(editingTask, initialTaskType) {
    mutableStateOf(
      editingTask?.category
        ?: if (initialTaskType == TaskType.GENERAL) "Daily" else TaskItem.DEFAULT_CATEGORIES.first(),
    )
  }
  var aimId by remember(editingTask, initialAimId) { mutableStateOf(editingTask?.aimId ?: initialAimId) }
  var milestoneId by remember(editingTask, initialMilestoneId) {
    mutableStateOf(
      if ((editingTask?.aimId ?: initialAimId) != null) {
        editingTask?.milestoneId ?: initialMilestoneId
      } else {
        null
      },
    )
  }
  var customCategoryDraft by remember { mutableStateOf("") }
  var showCustomCategoryField by remember { mutableStateOf(false) }

  var subtasks by remember(editingTask) { mutableStateOf(editingTask?.subtasks.orEmpty()) }
  var subtaskDraft by remember(editingTask) { mutableStateOf("") }
  var alsoScheduleAsBlock by remember(editingTask) { mutableStateOf(false) }
  var dailyLogs by remember(editingTask) { mutableStateOf(editingTask?.dailyLogs.orEmpty()) }
  var todayLogNote by remember(editingTask, todayKey) {
    mutableStateOf(editingTask?.dailyLogs?.firstOrNull { it.dayKey == todayKey }?.note.orEmpty())
  }
  var editingDetailSubtaskId by remember { mutableStateOf<String?>(null) }
  val isGeneral = taskType == TaskType.GENERAL
  val totalSubtaskSteps = remember(subtasks) { TaskMetricsCalculator.countTaskSubtaskSteps(subtasks).third }
  val effectivePriority = remember(priorityBySubtasks, totalSubtaskSteps, priority) {
    if (priorityBySubtasks) TaskMetricsCalculator.derivePriorityFromSubtaskCount(totalSubtaskSteps) else priority
  }

  var dueAtMillis by remember(editingTask, initialDueAtMillis) {
    mutableStateOf(editingTask?.dueAtMillis ?: initialDueAtMillis)
  }
  var manualActive by remember(editingTask) {
    mutableStateOf(editingTask?.manualActive ?: false)
  }
  var reminderEnabled by remember(editingTask, initialDueAtMillis) {
    mutableStateOf(editingTask?.reminderEnabled ?: (initialDueAtMillis != null))
  }
  var dailyReminderEnabled by remember(editingTask) {
    mutableStateOf(editingTask?.dailyReminderEnabled ?: false)
  }
  var dailyReminderHour by remember(editingTask) {
    mutableStateOf(editingTask?.dailyReminderHour ?: 9)
  }
  var dailyReminderMinute by remember(editingTask) {
    mutableStateOf(editingTask?.dailyReminderMinute ?: 0)
  }
  var dailyReminderRandomEnabled by remember(editingTask) {
    mutableStateOf(editingTask?.dailyReminderRandomEnabled ?: false)
  }
  var dailyReminderRandomCount by remember(editingTask) {
    mutableIntStateOf(
      (editingTask?.dailyReminderRandomCount ?: 2).coerceIn(
        TaskItem.MIN_RANDOM_DAILY_COUNT,
        TaskItem.MAX_RANDOM_DAILY_COUNT,
      ),
    )
  }
  var dailyReminderRandomStartHour by remember(editingTask) {
    mutableIntStateOf((editingTask?.dailyReminderRandomStartHour ?: 9).coerceIn(0, 23))
  }
  var dailyReminderRandomEndHour by remember(editingTask) {
    val startHr = (editingTask?.dailyReminderRandomStartHour ?: 9).coerceIn(0, 23)
    mutableIntStateOf((editingTask?.dailyReminderRandomEndHour ?: 21).coerceIn(startHr, 23))
  }

  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }
  var showDailyTimePicker by remember { mutableStateOf(false) }
  var showRandomStartHourMenu by remember { mutableStateOf(false) }
  var showRandomEndHourMenu by remember { mutableStateOf(false) }
  var editingReminderSubtaskId by remember { mutableStateOf<String?>(null) }
  var draggingSubtaskId by remember { mutableStateOf<String?>(null) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  var rowHeightPx by remember { mutableIntStateOf(160) }
  var validationError by remember { mutableStateOf<String?>(null) }
  val haptic = LocalHapticFeedback.current
  val currentSubtasksState by rememberUpdatedState(subtasks)

  fun addDraftSubtask() {
    val clean = subtaskDraft.trim().take(TaskItem.MAX_SUBTASK_TITLE_LENGTH)
    if (clean.isEmpty() || subtasks.size >= TaskItem.MAX_SUBTASKS) return
    subtasks = subtasks + SubtaskItem(
      id = UUID.randomUUID().toString().take(24),
      title = clean,
      completed = false,
    )
    subtaskDraft = ""
  }

  val categoryOptions = remember(availableCategories, category) {
    (availableCategories + category).filter { it.isNotBlank() }.distinct()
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
      Text(
        text = if (editingTask == null) {
          if (!initialParentTaskTitle.isNullOrBlank()) "New child task" else "New task"
        } else "Edit task",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )

      if (!initialParentTaskTitle.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_parent_task_banner"),
        ) {
          Text(
            text = "Nested under: $initialParentTaskTitle",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        TaskType.entries.forEachIndexed { index, typeOption ->
          SegmentedButton(
            selected = taskType == typeOption,
            onClick = {
              taskType = typeOption
              if (typeOption == TaskType.GENERAL && editingTask == null) {
                priorityBySubtasks = true
                if (category == TaskItem.DEFAULT_CATEGORIES.firstOrNull() || category == "Personal" || category == "General") {
                  category = "Daily"
                }
              }
            },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = TaskType.entries.size),
            modifier = Modifier.testTag("editor_task_type_${typeOption.name.lowercase()}"),
          ) {
            Text(
              text = if (typeOption == TaskType.GENERAL) "Daily Task" else "Standard",
              maxLines = 1,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      OutlinedTextField(
        value = title,
        onValueChange = {
          if (it.length <= TaskItem.MAX_TITLE_LENGTH) {
            title = it
            validationError = null
          }
        },
        label = { Text("Task title") },
        placeholder = { Text("What needs your focus?") },
        singleLine = true,
        isError = validationError != null,
        keyboardOptions = KeyboardOptions(
          capitalization = KeyboardCapitalization.Sentences,
          imeAction = ImeAction.Next,
        ),
        supportingText = {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(validationError ?: "Required")
            Text("${title.length}/${TaskItem.MAX_TITLE_LENGTH}")
          }
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("editor_title_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = notes,
        onValueChange = {
          if (it.length <= TaskItem.MAX_NOTES_LENGTH) notes = it
        },
        label = { Text("Notes (optional)") },
        placeholder = { Text("Add context, steps, or links") },
        minLines = 2,
        maxLines = 4,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("editor_notes_input"),
      )

      Spacer(modifier = Modifier.height(18.dp))

      // Subtasks Checklist Builder
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Outlined.Checklist,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Subtasks",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
        Text(
          text = if (subtasks.isEmpty()) {
            "Up to ${TaskItem.MAX_SUBTASKS}"
          } else {
            "${subtasks.count { it.completed }}/${subtasks.size} done"
          },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(8.dp))

      if (subtasks.isNotEmpty()) {
        val doneCount = subtasks.count { it.completed }
        val progress = (doneCount.toFloat() / subtasks.size.toFloat()).coerceIn(0f, 1f)
        val percent = (progress * 100f).roundToInt().coerceIn(0, 100)
        TaskSubtaskProgressRow(
          completedCount = doneCount,
          totalCount = subtasks.size,
          progress = progress,
          percent = percent,
          taskId = editingTask?.id ?: "editor",
          modifier = Modifier.padding(bottom = 8.dp),
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(10.dp)) {
          if (subtasks.isNotEmpty()) {
            subtasks.forEachIndexed { index, sub ->
              key(sub.id) {
                val isDragging = draggingSubtaskId == sub.id
                val subDueLabel = remember(sub.dueAtMillis) {
                  TaskMetricsCalculator.formatDueLabel(sub.dueAtMillis)
                }
                val hasSubReminder = sub.reminderEnabled && sub.dueAtMillis != null

                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                      translationY = if (isDragging) dragOffsetY else 0f
                      scaleX = if (isDragging) 1.015f else 1f
                      scaleY = if (isDragging) 1.015f else 1f
                    }
                    .onSizeChanged { size ->
                      if (size.height > 0) rowHeightPx = size.height
                    }
                    .background(
                      color = if (isDragging) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                      } else {
                        Color.Transparent
                      },
                      shape = RoundedCornerShape(10.dp),
                    )
                    .padding(vertical = 4.dp)
                    .testTag("editor_subtask_row_${sub.id}"),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    if (subtasks.size > 1) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                          .size(width = 34.dp, height = 48.dp)
                          .pointerInput(sub.id) {
                            detectDragGestures(
                              onDragStart = {
                                draggingSubtaskId = sub.id
                                dragOffsetY = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                              },
                              onDragEnd = {
                                draggingSubtaskId = null
                                dragOffsetY = 0f
                              },
                              onDragCancel = {
                                draggingSubtaskId = null
                                dragOffsetY = 0f
                              },
                              onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetY += dragAmount.y
                                val list = currentSubtasksState
                                val currentIdx = list.indexOfFirst { it.id == sub.id }
                                val threshold = (rowHeightPx * 0.65f).coerceAtLeast(48f)
                                if (currentIdx >= 0) {
                                  if (dragOffsetY > threshold && currentIdx < list.lastIndex) {
                                    subtasks = TaskItem.reorderSubtask(list, currentIdx, currentIdx + 1)
                                    dragOffsetY -= threshold
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                  } else if (dragOffsetY < -threshold && currentIdx > 0) {
                                    subtasks = TaskItem.reorderSubtask(list, currentIdx, currentIdx - 1)
                                    dragOffsetY += threshold
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                  }
                                }
                              },
                            )
                          }
                          .testTag("editor_subtask_drag_${sub.id}"),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.DragHandle,
                          contentDescription = "Drag to reorder ${sub.title}",
                          tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }

                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Checkbox) {
                          subtasks = subtasks.map { item ->
                            if (item.id == sub.id) item.copy(completed = !item.completed) else item
                          }
                        }
                        .testTag("editor_subtask_checkbox_${sub.id}"),
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                          .size(20.dp)
                          .clip(CircleShape)
                          .background(
                            if (sub.completed) MaterialTheme.colorScheme.primary else Color.Transparent,
                          )
                          .border(
                            width = 1.75.dp,
                            color = if (sub.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape,
                          ),
                      ) {
                        if (sub.completed) {
                          Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Subtask completed",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(12.dp),
                          )
                        }
                      }
                    }

                    Text(
                      text = sub.title,
                      style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = if (sub.completed) TextDecoration.LineThrough else TextDecoration.None,
                      ),
                      color = if (sub.completed) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                      } else {
                        MaterialTheme.colorScheme.onBackground
                      },
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )

                    IconButton(
                      onClick = { subtasks = subtasks.filterNot { it.id == sub.id } },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("editor_subtask_remove_${sub.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove subtask ${sub.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }

                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(start = if (subtasks.size > 1) 42.dp else 10.dp, end = 4.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Surface(
                        onClick = { editingDetailSubtaskId = sub.id },
                        color = if (sub.hasDetails) {
                          MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        } else {
                          MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        },
                        contentColor = if (sub.hasDetails) {
                          MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                          .heightIn(min = 36.dp)
                          .testTag("editor_subtask_details_${sub.id}"),
                      ) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                          )
                          Spacer(modifier = Modifier.width(5.dp))
                          Text(
                            text = if (sub.hasChildren) {
                              "Details · ${sub.children.size} nested"
                            } else {
                              "Details"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                          )
                        }
                      }

                      if (!isGeneral) {
                        Surface(
                          onClick = { editingReminderSubtaskId = sub.id },
                          color = if (hasSubReminder) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                          } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                          },
                          contentColor = if (hasSubReminder) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                          } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                          },
                          shape = RoundedCornerShape(8.dp),
                          modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("editor_subtask_reminder_${sub.id}"),
                        ) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                          ) {
                            Icon(
                              imageVector = if (hasSubReminder) {
                                Icons.Outlined.NotificationsActive
                              } else {
                                Icons.Outlined.NotificationsNone
                              },
                              contentDescription = null,
                              modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                              text = if (hasSubReminder && subDueLabel != null) {
                                subDueLabel
                              } else if (subDueLabel != null) {
                                "Off · $subDueLabel"
                              } else {
                                "Reminder"
                              },
                              style = MaterialTheme.typography.labelSmall,
                              maxLines = 1,
                            )
                          }
                        }
                      }
                    }

                    if (subtasks.size > 1) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                          enabled = index > 0,
                          onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subtasks = TaskItem.reorderSubtask(subtasks, index, index - 1)
                          },
                          modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("editor_subtask_up_${sub.id}"),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Move ${sub.title} up",
                            modifier = Modifier.size(16.dp),
                          )
                        }
                        IconButton(
                          enabled = index < subtasks.lastIndex,
                          onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subtasks = TaskItem.reorderSubtask(subtasks, index, index + 1)
                          },
                          modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("editor_subtask_down_${sub.id}"),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "Move ${sub.title} down",
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                    }
                  }
                }
                if (index < subtasks.lastIndex) {
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = subtaskDraft,
              onValueChange = { if (it.length <= TaskItem.MAX_SUBTASK_TITLE_LENGTH) subtaskDraft = it },
              placeholder = { Text("Add a subtask step...") },
              singleLine = true,
              enabled = subtasks.size < TaskItem.MAX_SUBTASKS,
              keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
              ),
              keyboardActions = KeyboardActions(onDone = { addDraftSubtask() }),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .weight(1f)
                .testTag("editor_subtask_input"),
            )
            FilledIconButton(
              onClick = { addDraftSubtask() },
              enabled = subtaskDraft.isNotBlank() && subtasks.size < TaskItem.MAX_SUBTASKS,
              colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier
                .size(48.dp)
                .testTag("editor_subtask_add_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add subtask",
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Priority tier",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = if (priorityBySubtasks) {
              "Auto from $totalSubtaskSteps step(s) → ${effectivePriority.label}"
            } else {
              "Manual priority tier"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "Auto",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.width(6.dp))
          Switch(
            checked = priorityBySubtasks,
            onCheckedChange = { priorityBySubtasks = it },
            modifier = Modifier.testTag("editor_priority_by_subtasks_switch"),
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        TaskPriority.entries.forEachIndexed { index, tier ->
          SegmentedButton(
            selected = effectivePriority == tier,
            enabled = !priorityBySubtasks,
            onClick = { priority = tier },
            shape = SegmentedButtonDefaults.itemShape(
              index = index,
              count = TaskPriority.entries.size,
            ),
            modifier = Modifier.testTag("editor_priority_${tier.name.lowercase()}"),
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
            onValueChange = { if (it.length <= TaskItem.MAX_CATEGORY_LENGTH) customCategoryDraft = it },
            label = { Text("Custom category") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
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
            onClick = {
              aimId = null
              milestoneId = null
            },
            label = { Text("No aim", maxLines = 1) },
          )
          selectableAims.forEach { aim ->
            FilterChip(
              selected = aimId == aim.id,
              onClick = {
                val nextAimId = if (aimId == aim.id) null else aim.id
                aimId = nextAimId
                if (nextAimId == null || aim.milestones.none { it.id == milestoneId }) {
                  milestoneId = null
                }
              },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.TrackChanges,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text(aim.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.testTag("editor_aim_chip_${aim.id}"),
            )
          }
        }
        val selectedAimForMilestones = remember(availableAims, aimId) {
          availableAims.firstOrNull { it.id == aimId }
        }
        if (selectedAimForMilestones != null && selectedAimForMilestones.milestones.isNotEmpty()) {
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Link to Milestone (optional)",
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
            FilterChip(
              selected = milestoneId.isNullOrBlank(),
              onClick = { milestoneId = null },
              label = { Text("No milestone", maxLines = 1) },
            )
            selectedAimForMilestones.milestones.forEach { ms ->
              FilterChip(
                selected = milestoneId == ms.id,
                onClick = {
                  milestoneId = if (milestoneId == ms.id) null else ms.id
                },
                label = { Text(ms.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("editor_milestone_chip_${ms.id}"),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      if (isGeneral) {
        Text(
          text = "Daily progress log ($todayKey)",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = todayLogNote,
          onValueChange = { if (it.length <= DailyTaskLogEntry.MAX_NOTE_LENGTH) todayLogNote = it },
          label = { Text("Today's note (optional)") },
          placeholder = { Text("Log progress, habits, or reflections for today...") },
          minLines = 2,
          maxLines = 4,
          supportingText = { Text("${todayLogNote.length}/${DailyTaskLogEntry.MAX_NOTE_LENGTH}") },
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_daily_log_note_input"),
        )
        val recentLogs = remember(dailyLogs, todayKey) {
          dailyLogs.filter { it.dayKey != todayKey && (it.note.isNotBlank() || it.completed) }.take(5)
        }
        if (recentLogs.isNotEmpty()) {
          Spacer(modifier = Modifier.height(8.dp))
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(12.dp),
            ) {
              Text(
                text = "Recent logs",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              recentLogs.forEach { log ->
                Text(
                  text = buildString {
                    append(log.dayKey)
                    if (log.completed) append(" · Completed")
                    if (log.note.isNotBlank()) append(" — ${log.note}")
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onBackground,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      } else {
        Text(
          text = "Deadline & daily reminders",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
      }

      if (!isGeneral) {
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
              Text(
                text = TaskMetricsCalculator.formatDueLabel(dueAtMillis)?.let { "Deadline: $it" }
                  ?: "No deadline set",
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
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Outlined.Clear, contentDescription = "Clear deadline")
              }
            }
          }

          if (dueAtMillis == null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_manual_active_row"),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Mark as Active (no due date)",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Show this undated task in your Active Today list",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = manualActive,
                onCheckedChange = { manualActive = it },
                modifier = Modifier.testTag("editor_manual_active_switch"),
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
            OutlinedButton(
              onClick = { showDatePicker = true },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Deadline date", maxLines = 1)
            }

            OutlinedButton(
              onClick = {
                if (dueAtMillis == null) {
                  dueAtMillis = defaultTodayAtHour(18, 0)
                }
                showTimePicker = true
              },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Deadline time", maxLines = 1)
            }

            FilterChip(
              selected = false,
              onClick = {
                dueAtMillis = defaultTodayAtHour(18, 0)
                reminderEnabled = true
                onRequestNotificationPermission()
              },
              label = { Text("Today 6 PM") },
            )

            FilterChip(
              selected = false,
              onClick = {
                dueAtMillis = defaultTomorrowAtHour(9, 0)
                reminderEnabled = true
                onRequestNotificationPermission()
              },
              label = { Text("Tomorrow 9 AM") },
            )

            FilterChip(
              selected = false,
              onClick = {
                dueAtMillis = defaultDaysFromNowAtHour(7, 18, 0)
                reminderEnabled = true
                dailyReminderEnabled = true
                onRequestNotificationPermission()
              },
              label = { Text("7-day daily + deadline") },
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Outlined.Repeat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "Remind daily until deadline",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = if (dailyReminderEnabled) {
                    if (dueAtMillis != null) {
                      "Daily push reminder until completed or deadline"
                    } else {
                      "Daily push reminder until completed"
                    }
                  } else {
                    "Send a daily push reminder every day"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = dailyReminderEnabled,
              onCheckedChange = { checked ->
                dailyReminderEnabled = checked
                if (checked) {
                  if (dueAtMillis == null) {
                    dueAtMillis = defaultDaysFromNowAtHour(7, 18, 0)
                    reminderEnabled = true
                  }
                  onRequestNotificationPermission()
                }
              },
              modifier = Modifier.testTag("editor_daily_reminder_switch"),
            )
          }

          if (dailyReminderEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 12.dp),
              ) {
                Text(
                  text = "Daily reminder time",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Repeats every day at this time",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(
                onClick = { showDailyTimePicker = true },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("editor_daily_time_button"),
                shape = MaterialTheme.shapes.medium,
              ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = TaskMetricsCalculator.formatTimeOfDay(dailyReminderHour, dailyReminderMinute),
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          Spacer(modifier = Modifier.height(10.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Outlined.Shuffle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "Random reminders at random times",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  if (dailyReminderRandomEnabled) {
                    Text(
                      text = "${dailyReminderRandomCount}×/day",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
                Text(
                  text = "Spread random nudges inside your chosen hours each day",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = dailyReminderRandomEnabled,
              onCheckedChange = { checked ->
                dailyReminderRandomEnabled = checked
                if (checked) {
                  onRequestNotificationPermission()
                }
              },
              modifier = Modifier.testTag("editor_random_daily_switch"),
            )
          }

          if (dailyReminderRandomEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              shape = MaterialTheme.shapes.medium,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp),
              ) {
                Text(
                  text = "Reminders per day",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                ) {
                  for (count in TaskItem.MIN_RANDOM_DAILY_COUNT..TaskItem.MAX_RANDOM_DAILY_COUNT) {
                    FilterChip(
                      selected = dailyReminderRandomCount == count,
                      onClick = { dailyReminderRandomCount = count },
                      label = { Text("${count}×", maxLines = 1) },
                      modifier = Modifier.testTag("editor_random_count_$count"),
                    )
                  }
                }

                Row(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                      onClick = { showRandomStartHourMenu = true },
                      shape = MaterialTheme.shapes.medium,
                      modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("editor_random_from_button"),
                    ) {
                      Text(
                        text = "From: ${TaskMetricsCalculator.formatHourChoice(dailyReminderRandomStartHour)}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    DropdownMenu(
                      expanded = showRandomStartHourMenu,
                      onDismissRequest = { showRandomStartHourMenu = false },
                    ) {
                      for (hr in 0..23) {
                        DropdownMenuItem(
                          text = { Text(TaskMetricsCalculator.formatHourChoice(hr)) },
                          onClick = {
                            dailyReminderRandomStartHour = hr
                            if (dailyReminderRandomEndHour < hr) {
                              dailyReminderRandomEndHour = hr
                            }
                            showRandomStartHourMenu = false
                          },
                        )
                      }
                    }
                  }

                  Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                      onClick = { showRandomEndHourMenu = true },
                      shape = MaterialTheme.shapes.medium,
                      modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("editor_random_until_button"),
                    ) {
                      Text(
                        text = "Until: ${TaskMetricsCalculator.formatHourChoice(dailyReminderRandomEndHour)}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    DropdownMenu(
                      expanded = showRandomEndHourMenu,
                      onDismissRequest = { showRandomEndHourMenu = false },
                    ) {
                      for (hr in dailyReminderRandomStartHour..23) {
                        DropdownMenuItem(
                          text = { Text(TaskMetricsCalculator.formatHourChoice(hr)) },
                          onClick = {
                            dailyReminderRandomEndHour = hr
                            showRandomEndHourMenu = false
                          },
                        )
                      }
                    }
                  }
                }

                val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
                val previewSlots = remember(
                  editingTask?.id,
                  todayKey,
                  dailyReminderRandomCount,
                  dailyReminderRandomStartHour,
                  dailyReminderRandomEndHour,
                ) {
                  TaskMetricsCalculator.computeDailyRandomReminderSlots(
                    taskId = editingTask?.id?.takeIf { it.isNotBlank() } ?: "draft_preview",
                    dayKey = todayKey,
                    count = dailyReminderRandomCount,
                    startHour = dailyReminderRandomStartHour,
                    endHour = dailyReminderRandomEndHour,
                  )
                }
                if (previewSlots.isNotEmpty()) {
                  val previewTimesText = previewSlots.joinToString(" · ") {
                    TaskMetricsCalculator.formatMinuteOfDay(it)
                  }
                  Text(
                    text = "Today's random times: $previewTimesText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("editor_random_preview_text"),
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "Notify at deadline",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = if (dueAtMillis == null) "Set a deadline to enable alert" else "Push reminder at final deadline",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = reminderEnabled && dueAtMillis != null,
              enabled = dueAtMillis != null,
              onCheckedChange = { checked ->
                reminderEnabled = checked
                if (checked) onRequestNotificationPermission()
              },
              modifier = Modifier.testTag("editor_reminder_switch"),
            )
          }
        }
      }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Time Blocking Link / Add to separate block
      if (editingTask == null) {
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
              .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Outlined.ViewDay,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "Add to separate time block",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Schedule this task & its subtasks on your daily timeline",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = alsoScheduleAsBlock,
              onCheckedChange = { alsoScheduleAsBlock = it },
              modifier = Modifier.testTag("editor_schedule_block_switch"),
            )
          }
        }
        Spacer(modifier = Modifier.height(18.dp))
      } else if (onAddToTimeBlock != null) {
        OutlinedButton(
          onClick = {
            val cleanTitle = title.trim().ifEmpty { editingTask.title }
            val pendingSubtask = subtaskDraft.trim().take(TaskItem.MAX_SUBTASK_TITLE_LENGTH)
            val finalSubtasks = if (pendingSubtask.isNotEmpty() && subtasks.size < TaskItem.MAX_SUBTASKS) {
              subtasks + SubtaskItem(
                id = UUID.randomUUID().toString().take(24),
                title = pendingSubtask,
                completed = false,
              )
            } else {
              subtasks
            }
            onAddToTimeBlock(
              editingTask.copy(
                title = cleanTitle,
                notes = notes.trim(),
                priority = priority.name,
                category = category,
                aimId = aimId,
                dueAtMillis = dueAtMillis,
                subtasks = finalSubtasks,
              ),
            )
          },
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("editor_add_to_block_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.ViewDay,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (isScheduledInBlock) {
              "Add another time block for this task"
            } else {
              "Add task to a separate time block"
            },
            maxLines = 1,
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
      }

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
              validationError = "Please enter a task title"
              return@Button
            }
            val pendingSubtask = subtaskDraft.trim().take(TaskItem.MAX_SUBTASK_TITLE_LENGTH)
            val finalSubtasks = if (pendingSubtask.isNotEmpty() && subtasks.size < TaskItem.MAX_SUBTASKS) {
              subtasks + SubtaskItem(
                id = UUID.randomUUID().toString().take(24),
                title = pendingSubtask,
                completed = false,
              )
            } else {
              subtasks
            }
            val nextLogs = if (isGeneral) {
              val existing = dailyLogs.firstOrNull { it.dayKey == todayKey }
              TaskMetricsCalculator.upsertDailyLogEntry(
                dailyLogs,
                DailyTaskLogEntry(
                  dayKey = todayKey,
                  note = todayLogNote.trim().take(DailyTaskLogEntry.MAX_NOTE_LENGTH),
                  completed = existing?.completed ?: false,
                  completedSubtaskIds = existing?.completedSubtaskIds.orEmpty(),
                  completedChildKeys = existing?.completedChildKeys.orEmpty(),
                ),
              )
            } else {
              dailyLogs
            }
            onSave(
              title,
              notes,
              effectivePriority,
              category,
              if (isGeneral) null else dueAtMillis,
              if (isGeneral) false else reminderEnabled,
              if (isGeneral) false else dailyReminderEnabled,
              dailyReminderHour,
              dailyReminderMinute,
              if (isGeneral) false else dailyReminderRandomEnabled,
              dailyReminderRandomCount,
              dailyReminderRandomStartHour,
              dailyReminderRandomEndHour,
              finalSubtasks,
              aimId,
              if (aimId.isNullOrBlank()) null else milestoneId,
              taskType,
              priorityBySubtasks,
              if (isGeneral) nextLogs else editingTask?.dailyLogs,
              alsoScheduleAsBlock,
              if (!isGeneral && dueAtMillis == null) manualActive else false,
            )
          },
          modifier = Modifier
            .weight(1.4f)
            .heightIn(min = 50.dp)
            .testTag("editor_save_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Text(if (editingTask == null) "Create task" else "Save changes", maxLines = 1)
        }
      }
    }
  }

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
                timeInMillis = dueAtMillis ?: defaultTodayAtHour(23, 59)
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
              val hadDeadline = dueAtMillis != null
              dueAtMillis = merged.timeInMillis
              if (!hadDeadline) {
                reminderEnabled = true
                onRequestNotificationPermission()
              }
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
      timeInMillis = dueAtMillis ?: defaultTodayAtHour(23, 59)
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
            val hadDeadline = dueAtMillis != null
            dueAtMillis = cal.timeInMillis
            if (!hadDeadline) {
              reminderEnabled = true
              onRequestNotificationPermission()
            }
            showTimePicker = false
          },
        ) {
          Text("Set time")
        }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
      },
      title = { Text("Select deadline time") },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = timePickerState)
        }
      },
    )
  }

  if (showDailyTimePicker) {
    val dailyTimeState = rememberTimePickerState(
      initialHour = dailyReminderHour,
      initialMinute = dailyReminderMinute,
    )
    AlertDialog(
      onDismissRequest = { showDailyTimePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            dailyReminderHour = dailyTimeState.hour
            dailyReminderMinute = dailyTimeState.minute
            showDailyTimePicker = false
          },
        ) {
          Text("Set time")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDailyTimePicker = false }) { Text("Cancel") }
      },
      title = { Text("Select daily reminder time") },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = dailyTimeState)
        }
      },
    )
  }

  val reminderSubtask = editingReminderSubtaskId?.let { id -> subtasks.firstOrNull { it.id == id } }
  if (reminderSubtask != null) {
    SubtaskReminderPickerDialog(
      subtask = reminderSubtask,
      onConfirm = { subDueMillis, subReminderOn ->
        subtasks = subtasks.map { item ->
          if (item.id == reminderSubtask.id) {
            item.copy(
              dueAtMillis = subDueMillis,
              reminderEnabled = subReminderOn && subDueMillis != null,
            )
          } else {
            item
          }
        }
        editingReminderSubtaskId = null
      },
      onRequestNotificationPermission = onRequestNotificationPermission,
      onDismiss = { editingReminderSubtaskId = null },
    )
  }

  val detailSubtask = editingDetailSubtaskId?.let { id -> subtasks.firstOrNull { it.id == id } }
  if (detailSubtask != null) {
    val draftParentTask = (editingTask ?: TaskItem(id = "draft")).copy(
      title = title.ifBlank { editingTask?.title ?: "Task" },
      category = category,
      priority = effectivePriority.name,
      taskType = taskType.name,
      priorityBySubtasks = priorityBySubtasks,
      subtasks = subtasks,
      dailyLogs = dailyLogs,
    )
    SubtaskEditorSheet(
      parentTask = draftParentTask,
      subtask = detailSubtask,
      availableCategories = categoryOptions,
      dayKey = todayKey,
      onDismiss = { editingDetailSubtaskId = null },
      onSave = { updated ->
        subtasks = subtasks.map { if (it.id == updated.id) updated else it }
        editingDetailSubtaskId = null
      },
      onToggleChildForGeneral = if (isGeneral) {
        { childId ->
          val childKey = TaskMetricsCalculator.makeSubtaskChildKey(detailSubtask.id, childId)
          val existing = dailyLogs.firstOrNull { it.dayKey == todayKey }
          val cur = existing?.completedChildKeys.orEmpty()
          val nextKeys = if (cur.contains(childKey)) cur - childKey else cur + childKey
          dailyLogs = TaskMetricsCalculator.upsertDailyLogEntry(
            dailyLogs,
            DailyTaskLogEntry(
              dayKey = todayKey,
              note = todayLogNote,
              completed = existing?.completed ?: false,
              completedSubtaskIds = existing?.completedSubtaskIds.orEmpty(),
              completedChildKeys = nextKeys,
            ),
          )
        }
      } else {
        null
      },
      onRequestNotificationPermission = onRequestNotificationPermission,
    )
  }
}

private fun defaultTodayAtHour(hour: Int, minute: Int): Long {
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

private fun defaultTomorrowAtHour(hour: Int, minute: Int): Long {
  return defaultDaysFromNowAtHour(1, hour, minute)
}

private fun defaultDaysFromNowAtHour(days: Int, hour: Int, minute: Int): Long {
  return Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, days)
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }.timeInMillis
}
