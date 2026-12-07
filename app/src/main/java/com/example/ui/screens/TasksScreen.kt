package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.model.TaskFilterScope
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialTaskCard
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SyncStatusPill
import com.example.viewmodel.TaskMetricsCalculator

@Composable
fun TasksScreen(
  tasksState: UiState<List<TaskItem>>,
  filteredTasks: List<TaskItem>,
  selectedTask: TaskItem?,
  filterScope: TaskFilterScope,
  selectedPriority: TaskPriority?,
  selectedCategory: String?,
  availableCategories: List<String>,
  searchQuery: String,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean = false,
  scopeCounts: Map<TaskFilterScope, Int> = emptyMap(),
  onQuickAddTask: ((String) -> Unit)? = null,
  onFilterScopeChange: (TaskFilterScope) -> Unit,
  onTogglePriority: (TaskPriority?) -> Unit,
  onToggleCategory: (String?) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onClearFilters: () -> Unit,
  onSelectTask: (TaskItem) -> Unit,
  onClearSelectedTask: () -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onNewTaskClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isExpandedListDetail = maxWidth >= 840.dp
    val haptic = LocalHapticFeedback.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    val hasSecondaryFilter = selectedPriority != null || selectedCategory != null
    val showSearchBar = searchExpanded || searchQuery.isNotBlank()
    val showSecondaryFilters = filtersExpanded || hasSecondaryFilter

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
            TaskFilterScope.entries.forEach { scope ->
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

          if (onQuickAddTask != null) {
            Spacer(modifier = Modifier.height(6.dp))
            QuickAddTaskBar(
              targetScope = filterScope,
              onSubmit = onQuickAddTask,
            )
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
                val hasActiveFilters = selectedPriority != null || selectedCategory != null || searchQuery.isNotBlank()
                EditorialEmptyState(
                  title = if (hasActiveFilters) "No matching tasks" else "No tasks in ${filterScope.label}",
                  subtitle = if (hasActiveFilters) {
                    "Try clearing your priority, category, or search filters."
                  } else {
                    "Create a new task with a priority tier and due time."
                  },
                  actionLabel = if (hasActiveFilters) "Clear filters" else "New task",
                  onAction = if (hasActiveFilters) onClearFilters else onNewTaskClick,
                )
              }
            } else {
              LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .testTag("tasks_lazy_column"),
              ) {
                items(
                  items = filteredTasks,
                  key = { it.id },
                  contentType = { "task_card" },
                ) { task ->
                  EditorialTaskCard(
                    task = task,
                    isSelected = isExpandedListDetail && selectedTask?.id == task.id,
                    onToggleComplete = { onToggleTaskComplete(task) },
                    onClick = {
                      if (isExpandedListDetail) {
                        onSelectTask(task)
                      } else {
                        onEditTask(task)
                      }
                    },
                    onDelete = { onDeleteTask(task) },
                    modifier = Modifier.animateItem(),
                  )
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
                  text = "View notes, due reminders, and quick actions side-by-side.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            TaskDetailPane(
              task = selectedTask,
              onToggleComplete = { onToggleTaskComplete(selectedTask) },
              onEdit = { onEditTask(selectedTask) },
              onDelete = { onDeleteTask(selectedTask) },
              onClose = onClearSelectedTask,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TaskDetailPane(
  task: TaskItem,
  onToggleComplete: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onClose: () -> Unit,
) {
  val dueLabel = remember(task.dueAtMillis) { TaskMetricsCalculator.formatDueLabel(task.dueAtMillis) }
  val isOverdue = remember(task.completed, task.dueAtMillis) { TaskMetricsCalculator.isOverdue(task) }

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
      IconButton(
        onClick = onClose,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(Icons.Outlined.Close, contentDescription = "Close detail pane")
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = task.title,
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )

    Spacer(modifier = Modifier.height(12.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      PriorityBadge(priority = task.priorityTier)
      CategoryBadge(category = task.category)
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

    Spacer(modifier = Modifier.height(24.dp))

    Button(
      onClick = onToggleComplete,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp),
      shape = MaterialTheme.shapes.medium,
    ) {
      Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text(if (task.completed) "Mark as active" else "Mark as completed", maxLines = 1)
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

  val hint = if (targetScope == TaskFilterScope.UPCOMING) {
    "Quick add for tomorrow..."
  } else {
    "Quick add a task..."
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
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { submit() }),
      shape = MaterialTheme.shapes.medium,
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
