package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SubtaskChildItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TimeBlockFormatters
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtaskEditorSheet(
  parentTask: TaskItem,
  subtask: SubtaskItem,
  availableCategories: List<String>,
  dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  onDismiss: () -> Unit,
  onSave: (SubtaskItem) -> Unit,
  onToggleChildForGeneral: ((childId: String) -> Unit)? = null,
  onScheduleAsBlock: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onRequestNotificationPermission: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val isGeneralParent = parentTask.isGeneral

  var title by remember(subtask.id) { mutableStateOf(subtask.title) }
  var notes by remember(subtask.id) { mutableStateOf(subtask.notes) }
  var priorityOverride by remember(subtask.id) {
    mutableStateOf(subtask.priority?.let { TaskPriority.fromRaw(it) })
  }
  var categoryOverride by remember(subtask.id) {
    mutableStateOf(subtask.category?.trim()?.takeIf { it.isNotEmpty() })
  }
  var dueAtMillis by remember(subtask.id) { mutableStateOf(subtask.dueAtMillis) }
  var reminderEnabled by remember(subtask.id) {
    mutableStateOf(subtask.reminderEnabled && subtask.dueAtMillis != null)
  }
  var dailyReminderEnabled by remember(subtask.id) { mutableStateOf(subtask.dailyReminderEnabled) }
  var dailyReminderHour by remember(subtask.id) { mutableIntStateOf(subtask.dailyReminderHour.coerceIn(0, 23)) }
  var dailyReminderMinute by remember(subtask.id) { mutableIntStateOf(subtask.dailyReminderMinute.coerceIn(0, 59)) }
  var dailyReminderRandomEnabled by remember(subtask.id) { mutableStateOf(subtask.dailyReminderRandomEnabled) }
  var dailyReminderRandomCount by remember(subtask.id) {
    mutableIntStateOf(
      subtask.dailyReminderRandomCount.coerceIn(
        TaskItem.MIN_RANDOM_DAILY_COUNT,
        TaskItem.MAX_RANDOM_DAILY_COUNT,
      ),
    )
  }
  var dailyReminderRandomStartHour by remember(subtask.id) {
    mutableIntStateOf(subtask.dailyReminderRandomStartHour.coerceIn(0, 23))
  }
  var dailyReminderRandomEndHour by remember(subtask.id) {
    val startHr = subtask.dailyReminderRandomStartHour.coerceIn(0, 23)
    mutableIntStateOf(subtask.dailyReminderRandomEndHour.coerceIn(startHr, 23))
  }
  var children by remember(subtask.id) { mutableStateOf(subtask.children) }
  var childDraft by remember(subtask.id) { mutableStateOf("") }
  var editingChildId by remember { mutableStateOf<String?>(null) }

  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }
  var showDailyTimePicker by remember { mutableStateOf(false) }
  var showRandomStartMenu by remember { mutableStateOf(false) }
  var showRandomEndMenu by remember { mutableStateOf(false) }
  var validationError by remember { mutableStateOf<String?>(null) }

  val categoryOptions = remember(availableCategories, categoryOverride) {
    (availableCategories + listOfNotNull(categoryOverride)).filter { it.isNotBlank() }.distinct()
  }

  fun addChildStep() {
    val clean = childDraft.trim().take(SubtaskChildItem.MAX_TITLE_LENGTH)
    if (clean.isEmpty() || children.size >= SubtaskChildItem.MAX_CHILDREN) return
    children = children + SubtaskChildItem(
      id = UUID.randomUUID().toString().take(24),
      title = clean,
      completed = false,
    )
    childDraft = ""
  }

  fun buildUpdatedSubtask(): SubtaskItem {
    val pendingChild = childDraft.trim().take(SubtaskChildItem.MAX_TITLE_LENGTH)
    val finalChildren = if (pendingChild.isNotEmpty() && children.size < SubtaskChildItem.MAX_CHILDREN) {
      children + SubtaskChildItem(
        id = UUID.randomUUID().toString().take(24),
        title = pendingChild,
        completed = false,
      )
    } else {
      children
    }
    val safeDue = if (isGeneralParent) null else dueAtMillis
    val safeEndHour = dailyReminderRandomEndHour.coerceIn(dailyReminderRandomStartHour.coerceIn(0, 23), 23)
    return subtask.copy(
      title = title.trim().take(SubtaskItem.MAX_TITLE_LENGTH).ifEmpty { subtask.title },
      notes = notes.trim().take(SubtaskItem.MAX_NOTES_LENGTH),
      priority = priorityOverride?.name,
      category = categoryOverride?.trim()?.takeIf { it.isNotEmpty() }?.take(TaskItem.MAX_CATEGORY_LENGTH),
      dueAtMillis = safeDue,
      reminderEnabled = !isGeneralParent && reminderEnabled && safeDue != null,
      dailyReminderEnabled = !isGeneralParent && dailyReminderEnabled,
      dailyReminderHour = dailyReminderHour.coerceIn(0, 23),
      dailyReminderMinute = dailyReminderMinute.coerceIn(0, 59),
      dailyReminderRandomEnabled = !isGeneralParent && dailyReminderRandomEnabled,
      dailyReminderRandomCount = dailyReminderRandomCount.coerceIn(
        TaskItem.MIN_RANDOM_DAILY_COUNT,
        TaskItem.MAX_RANDOM_DAILY_COUNT,
      ),
      dailyReminderRandomStartHour = dailyReminderRandomStartHour.coerceIn(0, 23),
      dailyReminderRandomEndHour = safeEndHour,
      children = finalChildren,
    )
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
        text = "Edit subtask",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "Parent: ${parentTask.title}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(14.dp))

      OutlinedTextField(
        value = title,
        onValueChange = {
          if (it.length <= SubtaskItem.MAX_TITLE_LENGTH) {
            title = it
            validationError = null
          }
        },
        label = { Text("Subtask title") },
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
            Text("${title.length}/${SubtaskItem.MAX_TITLE_LENGTH}")
          }
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("subtask_editor_title_input"),
      )

      Spacer(modifier = Modifier.height(8.dp))

      OutlinedTextField(
        value = notes,
        onValueChange = {
          if (it.length <= SubtaskItem.MAX_NOTES_LENGTH) notes = it
        },
        label = { Text("Notes (optional)") },
        placeholder = { Text("Add details, instructions, or references") },
        minLines = 2,
        maxLines = 4,
        supportingText = {
          Text("${notes.length}/${SubtaskItem.MAX_NOTES_LENGTH}")
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("subtask_editor_notes_input"),
      )

      Spacer(modifier = Modifier.height(16.dp))

      // Nested sub-subtasks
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
            text = "Nested steps",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
        Text(
          text = if (children.isEmpty()) {
            "Up to ${SubtaskChildItem.MAX_CHILDREN}"
          } else {
            val done = children.count { ch ->
              if (isGeneralParent) {
                TaskMetricsCalculator.isChildCompletedForDay(parentTask, subtask.id, ch, dayKey)
              } else {
                ch.completed
              }
            }
            "$done/${children.size} done"
          },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(10.dp)) {
          children.forEachIndexed { idx, child ->
            key(child.id) {
              val isDone = if (isGeneralParent) {
                TaskMetricsCalculator.isChildCompletedForDay(parentTask, subtask.id, child, dayKey)
              } else {
                child.completed
              }
              val isEditingThis = editingChildId == child.id
              Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subtask_editor_child_row_${child.id}"),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(48.dp)
                      .clip(CircleShape)
                      .clickable(role = Role.Checkbox) {
                        if (isGeneralParent && onToggleChildForGeneral != null) {
                          onToggleChildForGeneral(child.id)
                        } else {
                          val now = System.currentTimeMillis()
                          children = children.map { item ->
                            if (item.id == child.id) {
                              val next = !item.completed
                              item.copy(completed = next, completedAtMillis = if (next) now else null)
                            } else item
                          }
                        }
                      }
                      .testTag("subtask_editor_child_check_${child.id}"),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                          if (isDone) MaterialTheme.colorScheme.primary else Color.Transparent,
                        )
                        .border(
                          width = 1.6.dp,
                          color = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                          shape = CircleShape,
                        ),
                    ) {
                      if (isDone) {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = "Nested step completed",
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(12.dp),
                        )
                      }
                    }
                  }

                  Column(
                    modifier = Modifier
                      .weight(1f)
                      .clickable { editingChildId = if (isEditingThis) null else child.id }
                      .padding(vertical = 6.dp),
                  ) {
                    Text(
                      text = child.title,
                      style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                      ),
                      color = if (isDone) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                      } else {
                        MaterialTheme.colorScheme.onBackground
                      },
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (child.notes.isNotBlank() && !isEditingThis) {
                      Text(
                        text = child.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }

                  IconButton(
                    onClick = { children = children.filterNot { it.id == child.id } },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("subtask_editor_child_remove_${child.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Close,
                      contentDescription = "Remove nested step ${child.title}",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }

                if (isEditingThis) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(start = 48.dp, end = 8.dp, bottom = 8.dp),
                  ) {
                    OutlinedTextField(
                      value = child.title,
                      onValueChange = { updatedTitle ->
                        if (updatedTitle.length <= SubtaskChildItem.MAX_TITLE_LENGTH) {
                          children = children.map { item ->
                            if (item.id == child.id) item.copy(title = updatedTitle) else item
                          }
                        }
                      },
                      label = { Text("Step title") },
                      singleLine = true,
                      shape = MaterialTheme.shapes.small,
                      modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                      value = child.notes,
                      onValueChange = { updatedNotes ->
                        if (updatedNotes.length <= SubtaskChildItem.MAX_NOTES_LENGTH) {
                          children = children.map { item ->
                            if (item.id == child.id) item.copy(notes = updatedNotes) else item
                          }
                        }
                      },
                      label = { Text("Step notes (optional)") },
                      minLines = 1,
                      maxLines = 3,
                      shape = MaterialTheme.shapes.small,
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                }

                if (idx < children.lastIndex) {
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
              }
            }
          }

          if (children.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = childDraft,
              onValueChange = { if (it.length <= SubtaskChildItem.MAX_TITLE_LENGTH) childDraft = it },
              placeholder = { Text("Add nested step...") },
              singleLine = true,
              enabled = children.size < SubtaskChildItem.MAX_CHILDREN,
              keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
              ),
              keyboardActions = KeyboardActions(onDone = { addChildStep() }),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .weight(1f)
                .testTag("subtask_editor_child_input"),
            )
            FilledIconButton(
              onClick = { addChildStep() },
              enabled = childDraft.isNotBlank() && children.size < SubtaskChildItem.MAX_CHILDREN,
              colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier
                .size(48.dp)
                .testTag("subtask_editor_child_add_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Add nested step")
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Priority override
      Text(
        text = "Priority (${priorityOverride?.label ?: "Inherit: ${TaskMetricsCalculator.resolveEffectiveTaskPriority(parentTask).label}"})",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        val options = listOf<TaskPriority?>(null) + TaskPriority.entries
        options.forEachIndexed { index, tier ->
          SegmentedButton(
            selected = priorityOverride == tier,
            onClick = { priorityOverride = tier },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
            modifier = Modifier.testTag("subtask_editor_priority_${tier?.name?.lowercase() ?: "inherit"}"),
          ) {
            Text(tier?.label ?: "Auto", maxLines = 1)
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Category override
      Text(
        text = "Category (${categoryOverride ?: "Inherit: ${parentTask.category}"})",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        FilterChip(
          selected = categoryOverride == null,
          onClick = { categoryOverride = null },
          label = { Text("Inherit") },
        )
        categoryOptions.forEach { cat ->
          FilterChip(
            selected = categoryOverride.equals(cat, ignoreCase = true),
            onClick = { categoryOverride = cat },
            label = { Text(cat) },
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Deadline & Reminders (hidden for General daily routine subtasks)
      if (isGeneralParent) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "This subtask belongs to a General daily routine. Its check-off state resets every day inside daily logs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        Text(
          text = "Deadline & reminders",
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
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = TaskMetricsCalculator.formatDueLabel(dueAtMillis)?.let { "Due: $it" }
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
                  Icon(Icons.Outlined.Clear, contentDescription = "Clear subtask deadline")
                }
              }
            }

            Spacer(modifier = Modifier.height(8.dp))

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
                Text("Date", maxLines = 1)
              }
              OutlinedButton(
                onClick = {
                  if (dueAtMillis == null) {
                    dueAtMillis = defaultSubtaskEditorTodayAt(23, 59)
                  }
                  showTimePicker = true
                },
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Time", maxLines = 1)
              }
              FilterChip(
                selected = false,
                onClick = {
                  dueAtMillis = defaultSubtaskEditorTodayAt(23, 59)
                  reminderEnabled = true
                  onRequestNotificationPermission()
                },
                label = { Text("Today 11:59 PM") },
              )
              FilterChip(
                selected = false,
                onClick = {
                  dueAtMillis = defaultSubtaskEditorTomorrowAt(9, 0)
                  reminderEnabled = true
                  onRequestNotificationPermission()
                },
                label = { Text("Tomorrow 9 AM") },
              )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Notify at deadline", style = MaterialTheme.typography.bodyMedium)
              }
              Switch(
                checked = reminderEnabled && dueAtMillis != null,
                enabled = dueAtMillis != null,
                onCheckedChange = { checked ->
                  reminderEnabled = checked
                  if (checked) onRequestNotificationPermission()
                },
                modifier = Modifier.testTag("subtask_editor_reminder_switch"),
              )
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
              modifier = Modifier.padding(vertical = 8.dp),
            )

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Daily fixed reminder", style = MaterialTheme.typography.bodyMedium)
              }
              Switch(
                checked = dailyReminderEnabled,
                onCheckedChange = { checked ->
                  dailyReminderEnabled = checked
                  if (checked) onRequestNotificationPermission()
                },
                modifier = Modifier.testTag("subtask_editor_daily_switch"),
              )
            }

            if (dailyReminderEnabled) {
              Spacer(modifier = Modifier.height(6.dp))
              OutlinedButton(
                onClick = { showDailyTimePicker = true },
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(TaskMetricsCalculator.formatTimeOfDay(dailyReminderHour, dailyReminderMinute))
              }
            }

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
              modifier = Modifier.padding(vertical = 8.dp),
            )

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Random daily nudges", style = MaterialTheme.typography.bodyMedium)
              }
              Switch(
                checked = dailyReminderRandomEnabled,
                onCheckedChange = { checked ->
                  dailyReminderRandomEnabled = checked
                  if (checked) onRequestNotificationPermission()
                },
                modifier = Modifier.testTag("subtask_editor_random_switch"),
              )
            }

            if (dailyReminderRandomEnabled) {
              Spacer(modifier = Modifier.height(6.dp))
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
                    label = { Text("${count}×") },
                  )
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Box(modifier = Modifier.weight(1f)) {
                  OutlinedButton(
                    onClick = { showRandomStartMenu = true },
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 48.dp),
                  ) {
                    Text("From: ${TaskMetricsCalculator.formatHourChoice(dailyReminderRandomStartHour)}", maxLines = 1)
                  }
                  DropdownMenu(
                    expanded = showRandomStartMenu,
                    onDismissRequest = { showRandomStartMenu = false },
                  ) {
                    for (hr in 0..23) {
                      DropdownMenuItem(
                        text = { Text(TaskMetricsCalculator.formatHourChoice(hr)) },
                        onClick = {
                          dailyReminderRandomStartHour = hr
                          if (dailyReminderRandomEndHour < hr) dailyReminderRandomEndHour = hr
                          showRandomStartMenu = false
                        },
                      )
                    }
                  }
                }
                Box(modifier = Modifier.weight(1f)) {
                  OutlinedButton(
                    onClick = { showRandomEndMenu = true },
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 48.dp),
                  ) {
                    Text("Until: ${TaskMetricsCalculator.formatHourChoice(dailyReminderRandomEndHour)}", maxLines = 1)
                  }
                  DropdownMenu(
                    expanded = showRandomEndMenu,
                    onDismissRequest = { showRandomEndMenu = false },
                  ) {
                    for (hr in dailyReminderRandomStartHour..23) {
                      DropdownMenuItem(
                        text = { Text(TaskMetricsCalculator.formatHourChoice(hr)) },
                        onClick = {
                          dailyReminderRandomEndHour = hr
                          showRandomEndMenu = false
                        },
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (onScheduleAsBlock != null) {
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(
          onClick = {
            onScheduleAsBlock(parentTask, buildUpdatedSubtask())
          },
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("subtask_editor_schedule_block_button"),
        ) {
          Icon(Icons.Outlined.ViewDay, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Schedule subtask as time block", maxLines = 1)
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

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
              validationError = "Please enter a subtask title"
              return@Button
            }
            onSave(buildUpdatedSubtask())
          },
          modifier = Modifier
            .weight(1.4f)
            .heightIn(min = 50.dp)
            .testTag("subtask_editor_save_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Text("Save subtask", maxLines = 1)
        }
      }
    }
  }

  if (showDatePicker) {
    val initialUtcMillis = remember(dueAtMillis) {
      val localMillis = dueAtMillis ?: System.currentTimeMillis()
      localMillis + TimeZone.getDefault().getOffset(localMillis)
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
                timeInMillis = dueAtMillis ?: defaultSubtaskEditorTodayAt(23, 59)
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
              val hadDue = dueAtMillis != null
              dueAtMillis = merged.timeInMillis
              if (!hadDue) {
                reminderEnabled = true
                onRequestNotificationPermission()
              }
            }
            showDatePicker = false
          },
        ) { Text("Apply") }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) { DatePicker(state = datePickerState) }
  }

  if (showTimePicker) {
    val baseCal = Calendar.getInstance().apply {
      timeInMillis = dueAtMillis ?: defaultSubtaskEditorTodayAt(23, 59)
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
            val hadDue = dueAtMillis != null
            dueAtMillis = cal.timeInMillis
            if (!hadDue) {
              reminderEnabled = true
              onRequestNotificationPermission()
            }
            showTimePicker = false
          },
        ) { Text("Set time") }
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
        ) { Text("Set time") }
      },
      dismissButton = {
        TextButton(onClick = { showDailyTimePicker = false }) { Text("Cancel") }
      },
      title = { Text("Daily reminder time") },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = dailyTimeState)
        }
      },
    )
  }
}

private fun defaultSubtaskEditorTodayAt(hour: Int, minute: Int): Long {
  return Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }.timeInMillis
}

private fun defaultSubtaskEditorTomorrowAt(hour: Int, minute: Int): Long {
  return Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, 1)
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }.timeInMillis
}
