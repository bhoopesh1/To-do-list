package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskFilterScope
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.UiState
import com.example.ui.components.AimBadge
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialTaskCard
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SubtaskReminderPickerDialog
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.TaskSubtaskProgressRow
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.outlined.AccountTree
import com.example.ui.components.NestedTaskRow
import com.example.viewmodel.TaskMetricsCalculator
import com.example.viewmodel.TaskProgressJournalCalculator
import com.example.viewmodel.TaskTreeCalculator

@Composable
fun TasksScreen(
  tasksState: UiState<List<TaskItem>>,
  filteredTasks: List<TaskItem>,
  selectedTask: TaskItem?,
  filterScope: TaskFilterScope,
  selectedPriority: TaskPriority?,
  selectedCategory: String?,
  selectedAimId: String? = null,
  availableAims: List<AimItem> = emptyList(),
  aimsById: Map<String, AimItem> = emptyMap(),
  availableCategories: List<String>,
  searchQuery: String,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean = false,
  scopeCounts: Map<TaskFilterScope, Int> = emptyMap(),
  scheduledBlockTaskIds: Set<String> = emptySet(),
  onQuickAddTask: ((String) -> Unit)? = null,
  onFilterScopeChange: (TaskFilterScope) -> Unit,
  onTogglePriority: (TaskPriority?) -> Unit,
  onToggleCategory: (String?) -> Unit,
  onToggleAimFilter: (String?) -> Unit = {},
  onSearchQueryChange: (String) -> Unit,
  onClearFilters: () -> Unit,
  onSelectTask: (TaskItem) -> Unit,
  onClearSelectedTask: () -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onToggleSubtaskChild: ((TaskItem, String, String) -> Unit)? = null,
  onSaveDailyLogNote: ((TaskItem, String, String) -> Unit)? = null,
  onAddSubtask: ((TaskItem, String) -> Unit)? = null,
  onDeleteSubtask: ((TaskItem, String) -> Unit)? = null,
  onMoveSubtask: ((TaskItem, Int, Int) -> Unit)? = null,
  onUpdateSubtaskReminder: ((TaskItem, String, Long?, Boolean) -> Unit)? = null,
  onEditSubtaskDetail: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onScheduleSubtaskAsBlock: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onRequestNotificationPermission: (() -> Unit)? = null,
  onAddToTimeBlock: ((TaskItem) -> Unit)? = null,
  onMoveToActive: ((TaskItem, Long) -> Unit)? = null,
  journalEntries: List<JournalEntryItem> = emptyList(),
  onOpenTaskJournal: ((TaskItem, SubtaskItem?) -> Unit)? = null,
  onDeleteTask: (TaskItem) -> Unit,
  onNewTaskClick: () -> Unit,
  allTasks: List<TaskItem> = filteredTasks,
  onReorderSiblingTasks: ((List<String>, String, Boolean) -> Unit)? = null,
  onAddChildTask: ((TaskItem) -> Unit)? = null,
  onMoveTask: ((TaskItem) -> Unit)? = null,
  onBatchMoveTasks: ((List<TaskItem>) -> Unit)? = null,
  onBatchCompleteTasks: ((List<TaskItem>, Boolean) -> Unit)? = null,
  onBatchDeleteTasks: ((List<TaskItem>) -> Unit)? = null,
  onDeleteTaskWithSubtree: ((TaskItem) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isExpandedListDetail = maxWidth >= 840.dp
    val haptic = LocalHapticFeedback.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var reminderDialogTarget by remember { mutableStateOf<Pair<TaskItem, SubtaskItem>?>(null) }
    var rescheduleTarget by remember { mutableStateOf<TaskItem?>(null) }
    val hasAnyNestedTask = remember(allTasks) { allTasks.any { !it.parentTaskId.isNullOrBlank() } }
    var treeModeEnabled by rememberSaveable { mutableStateOf(false) }
    var collapsedParentIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTaskIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val effectiveTreeMode = treeModeEnabled || hasAnyNestedTask
    val selectionMode = selectedTaskIds.isNotEmpty()
    val hasSecondaryFilter = selectedPriority != null || selectedCategory != null || !selectedAimId.isNullOrBlank()
    val showSearchBar = searchExpanded || searchQuery.isNotBlank()
    val showSecondaryFilters = filtersExpanded || hasSecondaryFilter
    val activeAimFilter = selectedAimId?.let { aimsById[it] }
    val todayKey = remember { com.example.data.model.TimeBlockFormatters.dayKeyForMillis() }
    val expandedParentIds = remember(allTasks, collapsedParentIds) {
      allTasks.mapTo(HashSet()) { it.id }.apply { removeAll(collapsedParentIds) }
    }
    val matchingIds = remember(filteredTasks) { filteredTasks.mapTo(HashSet()) { it.id } }
    val treeRows = remember(allTasks, matchingIds, expandedParentIds, filterScope, hasSecondaryFilter, searchQuery) {
      val hasFilter = hasSecondaryFilter || searchQuery.isNotBlank() || filterScope != TaskFilterScope.ALL
      TaskTreeCalculator.flattenVisibleTree(
        scopeTasks = allTasks,
        matchedIds = if (hasFilter) matchingIds else null,
        expandedIds = expandedParentIds,
      )
    }
    val childrenMap = remember(allTasks) { TaskTreeCalculator.buildChildrenMap(allTasks) }

    if (isExpandedListDetail && selectedTask != null) {
      BackHandler(onBack = onClearSelectedTask)
    }

    Row(modifier = Modifier.fillMaxSize()) {
      // Master Task List Column
      Column(
        modifier = Modifier
          .weight(if (isExpandedListDetail) 1.15f else 1f)
          .fillMaxHeight(),
      ) {
        // Header + Search + Filters
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Tasks",
              style = MaterialTheme.typography.headlineLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              IconButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (showSearchBar && searchQuery.isNotBlank()) {
                    onSearchQueryChange("")
                    searchExpanded = false
                  } else {
                    searchExpanded = !searchExpanded
                  }
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("tasks_toggle_search_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Search,
                  contentDescription = "Toggle search",
                  tint = if (showSearchBar) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                )
              }
              IconButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  treeModeEnabled = !treeModeEnabled
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("tasks_toggle_tree_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.AccountTree,
                  contentDescription = "Toggle nested task tree view",
                  tint = if (effectiveTreeMode) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                )
              }
              IconButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  filtersExpanded = !filtersExpanded
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("tasks_toggle_filters_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Tune,
                  contentDescription = "Toggle priority and category filters",
                  tint = if (showSecondaryFilters) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                )
              }
              Spacer(modifier = Modifier.width(2.dp))
              SyncStatusPill(
                isOnline = isOnline,
                hasPendingWrites = hasPendingWrites,
                isGuest = isGuest,
              )
            }
          }

          AnimatedVisibility(visible = showSearchBar) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = onSearchQueryChange,
              placeholder = { Text("Search tasks, notes, or categories") },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
              trailingIcon = {
                IconButton(
                  onClick = {
                    onSearchQueryChange("")
                    searchExpanded = false
                  },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Outlined.Close, contentDescription = "Close search")
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .testTag("task_search_input"),
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Scope Tabs with live task counts
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            TaskFilterScope.entries
              .forEach { scope ->
              val selected = filterScope == scope
              val count = scopeCounts[scope] ?: 0
              val chipLabel = if (count > 0) "${scope.label} · $count" else scope.label
              FilterChip(
                selected = selected,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onFilterScopeChange(scope)
                },
                label = { Text(chipLabel, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.testTag("scope_chip_${scope.name.lowercase()}"),
              )
            }
          }

          // Collapsible Priority & Category Filter Row
          AnimatedVisibility(visible = showSecondaryFilters) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .horizontalScroll(rememberScrollState()),
            ) {
              TaskPriority.entries.forEach { prio ->
                val selected = selectedPriority == prio
                FilterChip(
                  selected = selected,
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePriority(prio)
                  },
                  label = { Text("${prio.label} priority") },
                  modifier = Modifier.testTag("priority_filter_${prio.name.lowercase()}"),
                )
              }

              availableCategories.forEach { cat ->
                val selected = selectedCategory.equals(cat, ignoreCase = true)
                FilterChip(
                  selected = selected,
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleCategory(cat)
                  },
                  label = { Text(cat) },
                  modifier = Modifier.testTag("category_filter_${cat.lowercase()}"),
                )
              }

              availableAims.forEach { aim ->
                val selected = selectedAimId == aim.id
                FilterChip(
                  selected = selected,
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleAimFilter(aim.id)
                  },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Outlined.TrackChanges,
                      contentDescription = null,
                      modifier = Modifier.size(14.dp),
                    )
                  },
                  label = { Text(aim.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                  modifier = Modifier.testTag("aim_filter_${aim.id}"),
                )
              }

              AnimatedVisibility(visible = hasSecondaryFilter || searchQuery.isNotBlank()) {
                TextButton(
                  onClick = {
                    onClearFilters()
                    filtersExpanded = false
                  },
                ) {
                  Text("Reset")
                }
              }
            }
          }

          if (activeAimFilter != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
              color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("tasks_active_aim_banner"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "Aim: ${activeAimFilter.title}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                TextButton(onClick = { onToggleAimFilter(null) }) {
                  Text("Clear")
                }
              }
            }
          }

          if (onQuickAddTask != null) {
            Spacer(modifier = Modifier.height(6.dp))
            QuickAddTaskBar(
              targetScope = filterScope,
              onSubmit = onQuickAddTask,
            )
          }
          if (selectionMode) {
            Spacer(modifier = Modifier.height(6.dp))
            val selectedItems = allTasks.filter { it.id in selectedTaskIds }
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("tasks_bulk_action_bar"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 10.dp, vertical = 4.dp)
                  .horizontalScroll(rememberScrollState()),
              ) {
                Text(
                  text = "${selectedItems.size} selected",
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.padding(end = 6.dp),
                )
                if (onBatchMoveTasks != null) {
                  TextButton(
                    onClick = {
                      onBatchMoveTasks(selectedItems)
                      selectedTaskIds = emptySet()
                    },
                    modifier = Modifier.testTag("tasks_bulk_move_button"),
                  ) {
                    Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Move")
                  }
                }
                if (onBatchCompleteTasks != null) {
                  TextButton(
                    onClick = {
                      onBatchCompleteTasks(selectedItems, true)
                      selectedTaskIds = emptySet()
                    },
                    modifier = Modifier.testTag("tasks_bulk_complete_button"),
                  ) {
                    Icon(Icons.Outlined.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Done")
                  }
                }
                if (onBatchDeleteTasks != null) {
                  TextButton(
                    onClick = {
                      onBatchDeleteTasks(selectedItems)
                      selectedTaskIds = emptySet()
                    },
                    modifier = Modifier.testTag("tasks_bulk_delete_button"),
                  ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                  }
                }
                TextButton(
                  onClick = { selectedTaskIds = emptySet() },
                  modifier = Modifier.testTag("tasks_bulk_clear_button"),
                ) {
                  Text("Clear")
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when (tasksState) {
          is UiState.Loading -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }

          is UiState.Error -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(24.dp),
            ) {
              Text(
                text = tasksState.message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }

          is UiState.Success -> {
            if (filteredTasks.isEmpty()) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .verticalScroll(rememberScrollState()),
              ) {
                val hasActiveFilters = selectedPriority != null || selectedCategory != null || !selectedAimId.isNullOrBlank() || searchQuery.isNotBlank()
                EditorialEmptyState(
                  title = if (hasActiveFilters) "No matching tasks" else "No tasks in ${filterScope.label}",
                  subtitle = if (hasActiveFilters) {
                    "Try clearing your aim, priority, category, or search filters."
                  } else {
                    "Create a new task with a priority tier and due time."
                  },
                  actionLabel = if (hasActiveFilters) "Clear filters" else "New task",
                  onAction = if (hasActiveFilters) onClearFilters else onNewTaskClick,
                )
              }
            } else {
              LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .testTag("tasks_lazy_column"),
              ) {
                if (effectiveTreeMode && treeRows.isNotEmpty()) {
                  items(
                    items = treeRows,
                    key = { "tree_${it.task.id}" },
                    contentType = { "nested_task_row" },
                  ) { treeRow ->
                    val task = treeRow.task
                    val siblings = remember(childrenMap, task.parentTaskId) {
                      childrenMap[task.parentTaskId].orEmpty()
                    }
                    val siblingIds = remember(siblings) { siblings.map { it.id } }
                    val siblingIndex = siblingIds.indexOf(task.id)
                    NestedTaskRow(
                      row = treeRow,
                      isSelected = task.id in selectedTaskIds,
                      selectionMode = selectionMode,
                      onToggleExpand = {
                        collapsedParentIds = if (task.id in collapsedParentIds) {
                          collapsedParentIds - task.id
                        } else {
                          collapsedParentIds + task.id
                        }
                      },
                      onToggleComplete = { onToggleTaskComplete(task) },
                      onClick = { onEditTask(task) },
                      onDoubleClick = { onOpenTaskJournal?.invoke(task, null) },
                      onToggleSelect = {
                        selectedTaskIds = if (task.id in selectedTaskIds) {
                          selectedTaskIds - task.id
                        } else {
                          selectedTaskIds + task.id
                        }
                      },
                      onAddChildTask = { onAddChildTask?.invoke(task) },
                      onMoveTask = { onMoveTask?.invoke(task) },
                      onMoveUp = if (onReorderSiblingTasks != null && siblingIndex > 0) {
                        { onReorderSiblingTasks(siblingIds, task.id, true) }
                      } else null,
                      onMoveDown = if (onReorderSiblingTasks != null && siblingIndex in 0 until siblingIds.lastIndex) {
                        { onReorderSiblingTasks(siblingIds, task.id, false) }
                      } else null,
                      onDelete = {
                        if (onDeleteTaskWithSubtree != null) onDeleteTaskWithSubtree(task) else onDeleteTask(task)
                      },
                      modifier = Modifier.animateItem(),
                    )
                  }
                } else {
                items(
                  items = filteredTasks,
                  key = { it.id },
                  contentType = { "task_card" },
                ) { task ->
                  val isTaskOverdue = remember(task.completed, task.dueAtMillis) {
                    TaskMetricsCalculator.isOverdue(task)
                  }
                  Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.animateItem(),
                  ) {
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
                      isSelected = isExpandedListDetail && selectedTask?.id == task.id,
                      isScheduledInBlock = task.id in scheduledBlockTaskIds,
                      aimTitle = task.aimId?.let { aimsById[it]?.title },
                      onAimClick = task.aimId?.takeIf { aimsById.containsKey(it) }?.let { aimId ->
                        { onToggleAimFilter(aimId) }
                      },
                      onToggleComplete = { onToggleTaskComplete(task) },
                      onToggleSubtask = onToggleSubtask?.let { cb -> { subtaskId -> cb(task, subtaskId) } },
                      onToggleSubtaskChild = onToggleSubtaskChild?.let { cb -> { subId, childId -> cb(task, subId, childId) } },
                      onSaveDailyLogNote = onSaveDailyLogNote?.let { cb -> { note -> cb(task, todayKey, note) } },
                      onAddSubtask = onAddSubtask?.let { cb -> { title -> cb(task, title) } },
                      onMoveSubtask = onMoveSubtask?.let { cb -> { from, to -> cb(task, from, to) } },
                      onEditSubtaskReminder = onUpdateSubtaskReminder?.let {
                        { sub -> reminderDialogTarget = task to sub }
                      },
                      onEditSubtaskDetail = onEditSubtaskDetail?.let { cb -> { sub -> cb(task, sub) } },
                      onScheduleSubtaskAsBlock = onScheduleSubtaskAsBlock?.let { cb -> { sub -> cb(task, sub) } },
                      onAddToTimeBlock = onAddToTimeBlock?.let { cb -> { cb(task) } },
                      onOpenTaskJournal = onOpenTaskJournal?.let { cb -> { sub -> cb(task, sub) } },
                      journalLogCount = taskLogCount,
                      subtaskLogCounts = subtaskLogCounts,
                      onSingleTap = if (isExpandedListDetail) { { onSelectTask(task) } } else null,
                      onClick = { onEditTask(task) },
                      onDelete = { onDeleteTask(task) },
                    )
                    if (isTaskOverdue && onMoveToActive != null) {
                      OutlinedButton(
                        onClick = { rescheduleTarget = task },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                          .heightIn(min = 48.dp)
                          .padding(start = 4.dp)
                          .testTag("task_move_to_active_${task.id}"),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Schedule,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Move to Active", maxLines = 1)
                      }
                    }
                  }
                }
                }
              }
            }
          }
        }
      }

      // Expanded Screen Inline Detail Pane
      if (isExpandedListDetail) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier
            .weight(0.85f)
            .fillMaxHeight()
            .padding(top = 14.dp, end = 20.dp, bottom = 20.dp),
          shape = MaterialTheme.shapes.large,
        ) {
          if (selectedTask == null) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = "Select a task to inspect",
                  style = MaterialTheme.typography.headlineSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "View subtasks, notes, due reminders, and schedule blocks side-by-side.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            TaskDetailPane(
              task = selectedTask,
              dayKey = todayKey,
              isScheduledInBlock = selectedTask.id in scheduledBlockTaskIds,
              aimTitle = selectedTask.aimId?.let { aimsById[it]?.title },
              onToggleComplete = { onToggleTaskComplete(selectedTask) },
              onToggleSubtask = onToggleSubtask?.let { cb -> { subId -> cb(selectedTask, subId) } },
              onToggleSubtaskChild = onToggleSubtaskChild?.let { cb -> { subId, childId -> cb(selectedTask, subId, childId) } },
              onAddSubtask = onAddSubtask?.let { cb -> { title -> cb(selectedTask, title) } },
              onDeleteSubtask = onDeleteSubtask?.let { cb -> { subId -> cb(selectedTask, subId) } },
              onMoveSubtask = onMoveSubtask?.let { cb -> { from, to -> cb(selectedTask, from, to) } },
              onEditSubtaskReminder = onUpdateSubtaskReminder?.let {
                { sub -> reminderDialogTarget = selectedTask to sub }
              },
              onEditSubtaskDetail = onEditSubtaskDetail?.let { cb -> { sub -> cb(selectedTask, sub) } },
              onAddToTimeBlock = onAddToTimeBlock?.let { cb -> { cb(selectedTask) } },
              onOpenTaskJournal = onOpenTaskJournal?.let { cb -> { sub -> cb(selectedTask, sub) } },
              onMoveToActive = onMoveToActive?.let { { rescheduleTarget = selectedTask } },
              onEdit = { onEditTask(selectedTask) },
              onDelete = { onDeleteTask(selectedTask) },
              onClose = onClearSelectedTask,
            )
          }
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

    rescheduleTarget?.let { target ->
      MoveToActiveDialog(
        taskTitle = target.title,
        onDismiss = { rescheduleTarget = null },
        onConfirm = { newDueAtMillis ->
          onMoveToActive?.invoke(target, newDueAtMillis)
          rescheduleTarget = null
        },
      )
    }
  }
}

@Composable
private fun TaskDetailPane(
  task: TaskItem,
  dayKey: String = com.example.data.model.TimeBlockFormatters.dayKeyForMillis(),
  isScheduledInBlock: Boolean = false,
  aimTitle: String? = null,
  onToggleComplete: () -> Unit,
  onToggleSubtask: ((String) -> Unit)? = null,
  onToggleSubtaskChild: ((String, String) -> Unit)? = null,
  onAddSubtask: ((String) -> Unit)? = null,
  onDeleteSubtask: ((String) -> Unit)? = null,
  onMoveSubtask: ((Int, Int) -> Unit)? = null,
  onEditSubtaskReminder: ((SubtaskItem) -> Unit)? = null,
  onEditSubtaskDetail: ((SubtaskItem) -> Unit)? = null,
  onAddToTimeBlock: (() -> Unit)? = null,
  onOpenTaskJournal: ((SubtaskItem?) -> Unit)? = null,
  onMoveToActive: (() -> Unit)? = null,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onClose: () -> Unit,
) {
  val isGeneral = task.isGeneral
  val isCompletedToday = remember(task, dayKey) {
    TaskMetricsCalculator.isTaskCompletedForDay(task, dayKey)
  }
  val effectivePriority = remember(task) {
    TaskMetricsCalculator.resolveEffectiveTaskPriority(task)
  }
  val (doneSubtasks, totalSubtasks) = remember(task, dayKey) {
    TaskMetricsCalculator.getSubtaskProgressForDay(task, dayKey)
  }
  val detailSubtaskProgress = if (totalSubtasks == 0) 0f else (doneSubtasks.toFloat() / totalSubtasks.toFloat()).coerceIn(0f, 1f)
  val detailSubtaskPercent = if (totalSubtasks == 0) 0 else kotlin.math.round(detailSubtaskProgress * 100f).toInt().coerceIn(0, 100)
  val dueLabel = remember(task.dueAtMillis, isGeneral) {
    if (isGeneral) null else TaskMetricsCalculator.formatDueLabel(task.dueAtMillis)
  }
  val isOverdue = remember(task.completed, task.dueAtMillis, task.taskType) {
    TaskMetricsCalculator.isOverdue(task)
  }
  var detailSubtaskDraft by remember(task.id) { mutableStateOf("") }
  var detailReorderMode by rememberSaveable(task.id) { mutableStateOf(false) }
  val haptic = LocalHapticFeedback.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(24.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = "TASK DETAILS",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (onOpenTaskJournal != null) {
          IconButton(
            onClick = { onOpenTaskJournal(null) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("detail_open_task_journal_button"),
          ) {
            Icon(
              Icons.Outlined.MenuBook,
              contentDescription = "Open progress journal",
              tint = MaterialTheme.colorScheme.secondary,
            )
          }
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Outlined.Close, contentDescription = "Close detail pane")
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = task.title,
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )

    Spacer(modifier = Modifier.height(12.dp))

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
      PriorityBadge(priority = effectivePriority)
      CategoryBadge(category = TaskMetricsCalculator.formatTaskCategoryDisplay(task.category, task.taskType))
      if (isGeneral) {
        val streak = TaskMetricsCalculator.computeGeneralTaskStreak(task, dayKey)
        CategoryBadge(category = if (streak > 0) "Daily · ${streak}d streak" else "Daily")
      }
      if (!aimTitle.isNullOrBlank()) {
        AimBadge(aimTitle = aimTitle)
      }
    }

    Spacer(modifier = Modifier.height(18.dp))

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(16.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = null,
            tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = dueLabel?.let { "Deadline: $it" } ?: "No deadline scheduled",
            style = MaterialTheme.typography.bodyMedium,
            color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
          )
        }

        if (task.dailyReminderEnabled) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Repeat,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            val timeText = TaskMetricsCalculator.formatTimeOfDay(
              task.dailyReminderHour,
              task.dailyReminderMinute,
            )
            Text(
              text = if (task.dueAtMillis != null) {
                "Daily reminder at $timeText until deadline"
              } else {
                "Daily reminder at $timeText"
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        if (task.dailyReminderRandomEnabled) {
          val startHr = task.dailyReminderRandomStartHour.coerceIn(0, 23)
          val endHr = task.dailyReminderRandomEndHour.coerceIn(startHr, 23)
          val todaySlots = remember(
            task.id,
            task.dailyReminderRandomCount,
            startHr,
            endHr,
          ) {
            TaskMetricsCalculator.computeDailyRandomReminderSlots(
              taskId = task.id,
              dayKey = com.example.data.model.TimeBlockFormatters.dayKeyForMillis(),
              count = task.dailyReminderRandomCount,
              startHour = startHr,
              endHour = endHr,
            )
          }
          val slotsText = todaySlots.joinToString(" · ") { TaskMetricsCalculator.formatMinuteOfDay(it) }
          Row(verticalAlignment = Alignment.Top) {
            Icon(
              imageVector = Icons.Outlined.Shuffle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "Random ${task.dailyReminderRandomCount}×/day (${TaskMetricsCalculator.formatHourChoice(startHr)} – ${TaskMetricsCalculator.formatHourChoice(endHr)})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              if (slotsText.isNotBlank()) {
                Text(
                  text = "Today: $slotsText",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = if (task.reminderEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = if (task.reminderEnabled && task.dueAtMillis != null) {
              "Deadline push alert active"
            } else {
              "No deadline push alert scheduled"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // Interactive Subtasks Section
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
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (task.subtasks.size > 1 && onMoveSubtask != null) {
        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            detailReorderMode = !detailReorderMode
          },
          color = if (detailReorderMode) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
          },
          contentColor = if (detailReorderMode) {
            MaterialTheme.colorScheme.onPrimaryContainer
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.testTag("detail_subtasks_reorder_toggle_${task.id}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.SwapVert,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (detailReorderMode) "Done" else "Reorder",
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
      }
    }

    if (task.hasSubtasks) {
      Spacer(modifier = Modifier.height(8.dp))
      TaskSubtaskProgressRow(
        completedCount = doneSubtasks,
        totalCount = totalSubtasks,
        progress = detailSubtaskProgress,
        percent = detailSubtaskPercent,
        taskId = "detail_${task.id}",
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        task.subtasks.forEachIndexed { idx, sub ->
          val subCompleted = remember(task, sub, dayKey) {
            TaskMetricsCalculator.isSubtaskCompletedForDay(task, sub, dayKey)
          }
          val subDueLabel = remember(sub.dueAtMillis, isGeneral) {
            if (isGeneral) null else TaskMetricsCalculator.formatDueLabel(sub.dueAtMillis)
          }
          val subHasReminder = !isGeneral && sub.reminderEnabled && sub.dueAtMillis != null && !subCompleted
          val subOverdue = !isGeneral && sub.dueAtMillis != null &&
            sub.dueAtMillis < System.currentTimeMillis() &&
            !subCompleted &&
            !isCompletedToday

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(enabled = onToggleSubtask != null, role = Role.Checkbox) {
                  onToggleSubtask?.invoke(sub.id)
                },
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(20.dp)
                  .clip(CircleShape)
                  .background(if (subCompleted) MaterialTheme.colorScheme.primary else Color.Transparent)
                  .border(
                    1.75.dp,
                    if (subCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    CircleShape,
                  ),
              ) {
                if (subCompleted) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Subtask completed",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(12.dp),
                  )
                }
              }
            }
            Column(
              modifier = Modifier
                .weight(1f)
                .clickable(enabled = onEditSubtaskDetail != null) { onEditSubtaskDetail?.invoke(sub) },
            ) {
              Text(
                text = sub.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                  textDecoration = if (subCompleted) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = if (subCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              if (subDueLabel != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = if (subHasReminder) {
                      Icons.Outlined.NotificationsActive
                    } else {
                      Icons.Outlined.Schedule
                    },
                    contentDescription = null,
                    tint = when {
                      subOverdue -> MaterialTheme.colorScheme.error
                      subHasReminder -> MaterialTheme.colorScheme.primary
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(12.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = subDueLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                      subOverdue -> MaterialTheme.colorScheme.error
                      subHasReminder -> MaterialTheme.colorScheme.primary
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                  )
                }
              }
            }
            if (detailReorderMode && onMoveSubtask != null && task.subtasks.size > 1) {
              IconButton(
                enabled = idx > 0,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onMoveSubtask(idx, idx - 1)
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("detail_subtask_up_${sub.id}"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ArrowUpward,
                  contentDescription = "Move ${sub.title} up",
                  modifier = Modifier.size(16.dp),
                )
              }
              IconButton(
                enabled = idx < task.subtasks.lastIndex,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onMoveSubtask(idx, idx + 1)
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("detail_subtask_down_${sub.id}"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ArrowDownward,
                  contentDescription = "Move ${sub.title} down",
                  modifier = Modifier.size(16.dp),
                )
              }
            } else {
              if (onEditSubtaskReminder != null) {
                IconButton(
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onEditSubtaskReminder(sub)
                  },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_subtask_reminder_${sub.id}"),
                ) {
                  Icon(
                    imageVector = if (subHasReminder) {
                      Icons.Outlined.NotificationsActive
                    } else {
                      Icons.Outlined.NotificationsNone
                    },
                    contentDescription = "Set reminder for ${sub.title}",
                    tint = if (subHasReminder) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              if (onOpenTaskJournal != null) {
                IconButton(
                  onClick = { onOpenTaskJournal(sub) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_subtask_journal_${sub.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = "Open journal for ${sub.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              if (onDeleteSubtask != null) {
                IconButton(
                  onClick = { onDeleteSubtask(sub.id) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Remove subtask ${sub.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
          if (idx < task.subtasks.lastIndex) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          }
        }

        if (onAddSubtask != null && task.subtasks.size < TaskItem.MAX_SUBTASKS) {
          if (task.hasSubtasks) Spacer(modifier = Modifier.height(6.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = detailSubtaskDraft,
              onValueChange = { if (it.length <= TaskItem.MAX_SUBTASK_TITLE_LENGTH) detailSubtaskDraft = it },
              placeholder = { Text("Add a subtask step...") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(
                onDone = {
                  val clean = detailSubtaskDraft.trim()
                  if (clean.isNotEmpty()) {
                    onAddSubtask(clean)
                    detailSubtaskDraft = ""
                  }
                },
              ),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.weight(1f),
            )
            FilledIconButton(
              onClick = {
                val clean = detailSubtaskDraft.trim()
                if (clean.isNotEmpty()) {
                  onAddSubtask(clean)
                  detailSubtaskDraft = ""
                }
              },
              enabled = detailSubtaskDraft.isNotBlank(),
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Add subtask")
            }
          }
        }
      }
    }

    if (task.notes.isNotBlank()) {
      Spacer(modifier = Modifier.height(18.dp))
      Text(
        text = "Notes",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = task.notes,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    Spacer(modifier = Modifier.height(22.dp))

    Button(
      onClick = onToggleComplete,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp),
      shape = MaterialTheme.shapes.medium,
    ) {
      Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text(if (isCompletedToday) "Mark as active" else "Mark as completed", maxLines = 1)
    }

    if (isOverdue && onMoveToActive != null) {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = onMoveToActive,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("detail_move_to_active_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Move to Active", maxLines = 1)
      }
    }

    if (onAddToTimeBlock != null) {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = onAddToTimeBlock,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("detail_add_to_block_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Outlined.ViewDay, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (isScheduledInBlock) "Add another time block" else "Add to separate time block",
          maxLines = 1,
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      OutlinedButton(
        onClick = onEdit,
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Edit", maxLines = 1)
      }
      OutlinedButton(
        onClick = onDelete,
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Delete", maxLines = 1)
      }
    }
  }
}

@Composable
private fun QuickAddTaskBar(
  targetScope: TaskFilterScope,
  onSubmit: (String) -> Unit,
) {
  var draft by remember { mutableStateOf("") }
  val haptic = LocalHapticFeedback.current
  val canSubmit = draft.isNotBlank()

  val submit = {
    val trimmed = draft.trim()
    if (trimmed.isNotEmpty()) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
      onSubmit(trimmed)
      draft = ""
    }
  }

  val hint = when (targetScope) {
    TaskFilterScope.GENERAL -> "Add a daily routine task..."
    TaskFilterScope.UPCOMING -> "Add a to-do for tomorrow..."
    else -> "Add a to-do..."
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    OutlinedTextField(
      value = draft,
      onValueChange = { if (it.length <= TaskItem.MAX_TITLE_LENGTH) draft = it },
      placeholder = { Text(hint) },
      leadingIcon = {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { submit() }),
      shape = RoundedCornerShape(14.dp),
      colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
      ),
      modifier = Modifier
        .weight(1f)
        .testTag("quick_add_task_input"),
    )
    FilledIconButton(
      onClick = submit,
      enabled = canSubmit,
      colors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
      modifier = Modifier
        .size(48.dp)
        .testTag("quick_add_submit_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = "Quick add task",
      )
    }
  }
}
