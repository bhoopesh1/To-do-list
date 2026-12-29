package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DailyTaskLogEntry
import com.example.data.model.DashboardMetrics
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskFilterScope
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TaskType
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.UiState
import java.util.UUID
import com.example.data.preferences.ConnectivityObserver
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.ReparentBlockPatch
import com.example.data.repository.ReparentJournalPatch
import com.example.data.repository.ReparentTaskPatch
import com.example.data.repository.TaskDataSource
import com.example.data.model.JournalEntryItem
import com.example.data.model.TimeBlockItem
import com.example.notifications.ReminderScheduler
import com.example.sync.SyncTombstoneStore
import com.example.ui.screens.CalendarDayKey
import com.example.ui.screens.CalendarTasksIndex
import com.example.ui.screens.buildCalendarTasksIndex
import com.example.ui.screens.dayKeyFromMillis
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReminderSyncBridge(
  private val appContext: Context,
  private val preferencesRepository: PreferencesRepository,
) {
  suspend fun onTasksUpdated(tasks: List<TaskItem>, remindersEnabled: Boolean) {
    val previousIds = preferencesRepository.getScheduledTaskIds()
    val scheduledIds = ReminderScheduler.syncTaskReminders(
      context = appContext,
      tasks = tasks,
      remindersEnabled = remindersEnabled,
      previouslyScheduledIds = previousIds,
    )
    preferencesRepository.setScheduledTaskIds(scheduledIds)

    val now = System.currentTimeMillis()
    val todayEnd = TaskMetricsCalculator.endOfDayMillis(now)
    val pendingToday = tasks.filter {
      !it.completed && (
        it.dailyReminderEnabled ||
          it.dailyReminderRandomEnabled ||
          it.dueAtMillis == null ||
          it.dueAtMillis <= todayEnd
        )
    }
    val highCount = pendingToday.count { it.priorityTier == TaskPriority.HIGH }
    val topTitle = TaskMetricsCalculator.sortTasks(pendingToday).firstOrNull()?.title.orEmpty()
    preferencesRepository.updateCachedDigestSummary(
      pendingCount = pendingToday.size,
      highPriorityCount = highCount,
      topTaskTitle = topTitle,
    )
  }

  fun cancelTaskReminder(taskId: String, subtaskIds: List<String> = emptyList()) {
    ReminderScheduler.cancelTaskReminder(appContext, taskId, subtaskIds)
  }
}

sealed interface PlannerEvent {
  data class ShowMessage(val text: String) : PlannerEvent
  data class TaskDeleted(val task: TaskItem) : PlannerEvent
  data class ShowError(val text: String) : PlannerEvent
}

class TaskPlannerViewModel(
  private val dataSource: TaskDataSource,
  private val isGuest: Boolean,
  private val preferencesRepository: PreferencesRepository,
  private val connectivityObserver: ConnectivityObserver,
  private val reminderSyncBridge: ReminderSyncBridge,
  private val tombstoneStore: SyncTombstoneStore? = null,
  private val onGuestRelinkJournals: (suspend (List<ReparentJournalPatch>) -> Unit)? = null,
  private val onGuestRelinkBlocks: (suspend (List<ReparentBlockPatch>) -> Unit)? = null,
) : ViewModel() {

  private val _filterScope = MutableStateFlow(TaskFilterScope.TODAY)
  val filterScope: StateFlow<TaskFilterScope> = _filterScope.asStateFlow()

  private val _selectedPriority = MutableStateFlow<TaskPriority?>(null)
  val selectedPriority: StateFlow<TaskPriority?> = _selectedPriority.asStateFlow()

  private val _selectedCategory = MutableStateFlow<String?>(null)
  val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

  private val _selectedAimId = MutableStateFlow<String?>(null)
  val selectedAimId: StateFlow<String?> = _selectedAimId.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _selectedTaskId = MutableStateFlow<String?>(null)
  val selectedTaskId: StateFlow<String?> = _selectedTaskId.asStateFlow()

  private val _events = MutableSharedFlow<PlannerEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<PlannerEvent> = _events.asSharedFlow()

  val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = true,
    )

  private val _hasPendingWrites = MutableStateFlow(false)
  val hasPendingWrites: StateFlow<Boolean> = _hasPendingWrites.asStateFlow()

  val tasksUiState: StateFlow<UiState<List<TaskItem>>> = dataSource.observeTasks()
    .map { snapshot ->
      _hasPendingWrites.value = snapshot.hasPendingWrites
      UiState.Success(TaskMetricsCalculator.sortTasks(snapshot.tasks)) as UiState<List<TaskItem>>
    }
    .flowOn(Dispatchers.Default)
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      Log.w(TAG, "Error observing tasks", rootError)
      emit(UiState.Error(rootError.localizedMessage ?: "Unable to sync tasks right now."))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = UiState.Loading,
    )

  val allTasksList: StateFlow<List<TaskItem>> = tasksUiState
    .map { (it as? UiState.Success)?.data.orEmpty() }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  init {
    viewModelScope.launch(Dispatchers.Default) {
      combine(
        tasksUiState,
        preferencesRepository.preferences
          .map { it.taskRemindersEnabled }
          .distinctUntilChanged(),
      ) { state, remindersEnabled ->
        (state as? UiState.Success)?.data to remindersEnabled
      }.collectLatest { (tasks, remindersEnabled) ->
        if (tasks != null) {
          reminderSyncBridge.onTasksUpdated(tasks, remindersEnabled)
        }
      }
    }
  }

  val dashboardMetrics: StateFlow<DashboardMetrics> = tasksUiState
    .map { state ->
      when (state) {
        is UiState.Success -> {
          val generalTasks = state.data.filterNot { TaskMetricsCalculator.isAimInternalTask(it) }
          TaskMetricsCalculator.computeDashboardMetrics(generalTasks)
        }
        else -> DashboardMetrics()
      }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = DashboardMetrics(),
    )

  val availableCategories: StateFlow<List<String>> = tasksUiState
    .map { state ->
      val dynamicCategories = (state as? UiState.Success)?.data
        ?.filterNot { it.isGeneral }
        ?.map { it.category.trim() }
        ?.filter { it.isNotEmpty() }
        .orEmpty()
      val base = TaskItem.DEFAULT_CATEGORIES.filterNot { it.equals("Daily", ignoreCase = true) }
      (base + dynamicCategories).distinct()
    }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = TaskItem.DEFAULT_CATEGORIES.filterNot { it.equals("Daily", ignoreCase = true) },
    )

  val scopeCounts: StateFlow<Map<TaskFilterScope, Int>> = tasksUiState
    .map { state ->
      val generalTasks = (state as? UiState.Success)?.data
        ?.filterNot { TaskMetricsCalculator.isAimInternalTask(it) }
        .orEmpty()
      TaskMetricsCalculator.computeScopeCounts(generalTasks, excludeGeneral = false)
    }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyMap(),
    )

  private data class TaskFilterCriteria(
    val scope: TaskFilterScope,
    val priority: TaskPriority?,
    val category: String?,
    val aimId: String?,
    val query: String,
  )

  private val taskFilterCriteria = combine(
    _filterScope,
    _selectedPriority,
    _selectedCategory,
    _selectedAimId,
    _searchQuery,
  ) { scope, priority, category, aimId, query ->
    TaskFilterCriteria(
      scope = scope,
      priority = priority,
      category = category,
      aimId = aimId,
      query = query,
    )
  }

  val filteredTasks: StateFlow<List<TaskItem>> = combine(
    tasksUiState,
    taskFilterCriteria,
  ) { state, criteria ->
    val generalTasks = (state as? UiState.Success)?.data
      ?.filterNot { TaskMetricsCalculator.isAimInternalTask(it) }
      .orEmpty()
    TaskMetricsCalculator.filterAndSortTasks(
      tasks = generalTasks,
      scope = criteria.scope,
      selectedPriority = criteria.priority,
      selectedCategory = criteria.category,
      searchQuery = criteria.query,
      selectedAimId = criteria.aimId,
      excludeGeneral = false,
    )
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyList(),
    )

  private val _calendarTodayKey = MutableStateFlow(dayKeyFromMillis(System.currentTimeMillis()))
  val calendarTodayKey: StateFlow<CalendarDayKey> = _calendarTodayKey.asStateFlow()

  val calendarTasksIndex: StateFlow<CalendarTasksIndex> = combine(
    tasksUiState,
    _calendarTodayKey,
  ) { state, todayKey ->
    val generalTasks = (state as? UiState.Success)?.data
      ?.filterNot { TaskMetricsCalculator.isAimInternalTask(it) }
      .orEmpty()
    buildCalendarTasksIndex(generalTasks, todayKey)
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = CalendarTasksIndex(),
    )

  val unscheduledActiveTasks: StateFlow<List<TaskItem>> = tasksUiState
    .map { state ->
      val generalTasks = (state as? UiState.Success)?.data
        ?.filterNot { TaskMetricsCalculator.isAimInternalTask(it) }
        .orEmpty()
      TaskMetricsCalculator.sortTasks(
        generalTasks.filter {
          !it.isGeneral &&
            !it.completed &&
            it.dueAtMillis == null &&
            it.manualActive &&
            !it.dailyReminderEnabled &&
            !it.dailyReminderRandomEnabled
        },
      )
    }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyList(),
    )

  val selectedTask: StateFlow<TaskItem?> = combine(
    tasksUiState,
    _selectedTaskId,
  ) { state, id ->
    val tasks = (state as? UiState.Success)?.data.orEmpty()
    tasks.firstOrNull { it.id == id }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Lazily,
    initialValue = null,
  )

  fun refreshCalendarTodayKey() {
    val current = dayKeyFromMillis(System.currentTimeMillis())
    if (_calendarTodayKey.value != current) {
      _calendarTodayKey.value = current
    }
  }

  fun setFilterScope(scope: TaskFilterScope) {
    _filterScope.value = scope
  }

  fun togglePriorityFilter(priority: TaskPriority?) {
    _selectedPriority.value = if (_selectedPriority.value == priority) null else priority
  }

  fun toggleCategoryFilter(category: String?) {
    _selectedCategory.value = if (_selectedCategory.value == category) null else category
  }

  fun toggleAimFilter(aimId: String?) {
    _selectedAimId.value = if (_selectedAimId.value == aimId) null else aimId
  }

  fun setAimFilter(aimId: String?) {
    _selectedAimId.value = aimId
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun selectTask(taskId: String?) {
    _selectedTaskId.value = taskId
  }

  fun clearFilters() {
    _selectedPriority.value = null
    _selectedCategory.value = null
    _selectedAimId.value = null
    _searchQuery.value = ""
  }

  fun quickAddTask(rawTitle: String) {
    val cleanTitle = rawTitle.trim().take(TaskItem.MAX_TITLE_LENGTH)
    if (cleanTitle.isEmpty()) return

    val targetPriority = _selectedPriority.value ?: TaskPriority.MEDIUM
    val targetCategory = _selectedCategory.value ?: "Personal"
    val targetAimId = _selectedAimId.value
    val dueAtMillis = if (_filterScope.value == TaskFilterScope.UPCOMING) {
      TaskMetricsCalculator.endOfDayMillis() + 9L * 3_600_000L + 1L
    } else {
      null
    }

    if (_filterScope.value == TaskFilterScope.COMPLETED ||
      _filterScope.value == TaskFilterScope.OVERDUE ||
      _filterScope.value == TaskFilterScope.GENERAL
    ) {
      _filterScope.value = TaskFilterScope.TODAY
    }
    if (_searchQuery.value.isNotBlank()) {
      _searchQuery.value = ""
    }

    saveTask(
      editingTask = null,
      title = cleanTitle,
      notes = "",
      priority = targetPriority,
      category = targetCategory,
      dueAtMillis = dueAtMillis,
      reminderEnabled = false,
      dailyReminderEnabled = false,
      aimId = targetAimId,
      taskType = TaskType.STANDARD,
      priorityBySubtasks = false,
      dailyLogs = emptyList(),
    )
  }

  fun saveTask(
    editingTask: TaskItem?,
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean = false,
    dailyReminderHour: Int = 9,
    dailyReminderMinute: Int = 0,
    dailyReminderRandomEnabled: Boolean = false,
    dailyReminderRandomCount: Int = 2,
    dailyReminderRandomStartHour: Int = 9,
    dailyReminderRandomEndHour: Int = 21,
    subtasks: List<SubtaskItem> = emptyList(),
    aimId: String? = null,
    milestoneId: String? = editingTask?.milestoneId,
    parentTaskId: String? = editingTask?.parentTaskId,
    sortOrder: Int? = editingTask?.sortOrder,
    aimOnly: Boolean = editingTask?.aimOnly ?: false,
    manualActive: Boolean = editingTask?.manualActive ?: false,
    taskType: TaskType = editingTask?.taskTypeEnum ?: TaskType.STANDARD,
    priorityBySubtasks: Boolean = editingTask?.priorityBySubtasks ?: false,
    dailyLogs: List<DailyTaskLogEntry>? = null,
    onTaskCreated: ((TaskItem) -> Unit)? = null,
  ) {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) {
      _events.tryEmit(PlannerEvent.ShowError("Please enter a task title."))
      return
    }
    val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val cleanMilestoneId = if (cleanAimId != null) {
      milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
    } else null
    val safeRandomCount = dailyReminderRandomCount.coerceIn(
      TaskItem.MIN_RANDOM_DAILY_COUNT,
      TaskItem.MAX_RANDOM_DAILY_COUNT,
    )
    val safeRandomStartHour = dailyReminderRandomStartHour.coerceIn(0, 23)
    val safeRandomEndHour = dailyReminderRandomEndHour.coerceIn(safeRandomStartHour, 23)
    val effectivePriority = if (priorityBySubtasks) {
      TaskMetricsCalculator.derivePriorityFromSubtaskCount(
        TaskMetricsCalculator.countTaskSubtaskSteps(subtasks).third,
      )
    } else {
      priority
    }
    val resolvedDue = if (taskType == TaskType.GENERAL) null else dueAtMillis
    val resolvedReminder = if (taskType == TaskType.GENERAL) false else reminderEnabled
    val resolvedCompleted = if (taskType == TaskType.GENERAL) false else (editingTask?.completed ?: false)
    val resolvedManualActive = taskType == TaskType.STANDARD && resolvedDue == null && manualActive

    viewModelScope.launch {
      var createdTaskId: String? = null
      val result = if (editingTask == null) {
        dataSource.createTask(
          title = cleanTitle,
          notes = notes,
          priority = effectivePriority,
          category = category,
          dueAtMillis = resolvedDue,
          reminderEnabled = resolvedReminder,
          dailyReminderEnabled = dailyReminderEnabled,
          dailyReminderHour = dailyReminderHour,
          dailyReminderMinute = dailyReminderMinute,
          dailyReminderRandomEnabled = dailyReminderRandomEnabled,
          dailyReminderRandomCount = safeRandomCount,
          dailyReminderRandomStartHour = safeRandomStartHour,
          dailyReminderRandomEndHour = safeRandomEndHour,
          subtasks = subtasks,
          aimId = cleanAimId,
          milestoneId = cleanMilestoneId,
          parentTaskId = parentTaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
          sortOrder = sortOrder?.coerceIn(0, 1_000_000),
          aimOnly = aimOnly,
          manualActive = resolvedManualActive,
          taskType = taskType,
          priorityBySubtasks = priorityBySubtasks,
          dailyLogs = dailyLogs ?: emptyList(),
        ).map { newId ->
          createdTaskId = newId
          Unit
        }
      } else {
        dataSource.updateTask(
          taskId = editingTask.id,
          title = cleanTitle,
          notes = notes,
          priority = effectivePriority,
          category = category,
          dueAtMillis = resolvedDue,
          reminderEnabled = resolvedReminder,
          dailyReminderEnabled = dailyReminderEnabled,
          dailyReminderHour = dailyReminderHour,
          dailyReminderMinute = dailyReminderMinute,
          dailyReminderRandomEnabled = dailyReminderRandomEnabled,
          dailyReminderRandomCount = safeRandomCount,
          dailyReminderRandomStartHour = safeRandomStartHour,
          dailyReminderRandomEndHour = safeRandomEndHour,
          completed = resolvedCompleted,
          existingCompletedAtMillis = editingTask.completedAtMillis,
          subtasks = subtasks,
          aimId = cleanAimId,
          milestoneId = cleanMilestoneId,
          parentTaskId = parentTaskId?.trim()?.takeIf { it.isNotEmpty() && it != editingTask.id }?.take(128),
          sortOrder = sortOrder?.coerceIn(0, 1_000_000),
          aimOnly = aimOnly,
          manualActive = resolvedManualActive,
          taskType = taskType,
          priorityBySubtasks = priorityBySubtasks,
          dailyLogs = dailyLogs ?: editingTask.dailyLogs,
        )
      }

      result.onSuccess {
        val message = if (editingTask == null) {
          when {
            isGuest -> "Task saved on this device"
            isOnline.value -> "Task added & synced"
            else -> "Task saved offline · will sync"
          }
        } else {
          "Task updated"
        }
        _events.tryEmit(PlannerEvent.ShowMessage(message))
        val newId = createdTaskId
        if (editingTask == null && newId != null && onTaskCreated != null) {
          onTaskCreated(
            TaskItem(
              id = newId,
              title = cleanTitle,
              notes = notes.trim(),
              priority = effectivePriority.name,
              category = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
              aimId = cleanAimId,
              milestoneId = cleanMilestoneId,
              parentTaskId = parentTaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
              sortOrder = sortOrder?.coerceIn(0, 1_000_000),
              aimOnly = aimOnly,
              manualActive = resolvedManualActive,
              dueAtMillis = resolvedDue,
              reminderEnabled = resolvedReminder && resolvedDue != null,
              dailyReminderEnabled = dailyReminderEnabled,
              dailyReminderHour = dailyReminderHour.coerceIn(0, 23),
              dailyReminderMinute = dailyReminderMinute.coerceIn(0, 59),
              dailyReminderRandomEnabled = dailyReminderRandomEnabled,
              dailyReminderRandomCount = safeRandomCount,
              dailyReminderRandomStartHour = safeRandomStartHour,
              dailyReminderRandomEndHour = safeRandomEndHour,
              taskType = taskType.name,
              priorityBySubtasks = priorityBySubtasks,
              dailyLogs = dailyLogs ?: emptyList(),
              subtasks = subtasks,
            )
          )
        }
      }.onFailure { err ->
        _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Failed to save task."))
      }
    }
  }

  fun toggleSubtaskCompleted(
    task: TaskItem,
    subtaskId: String,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ) {
    viewModelScope.launch {
      if (task.isGeneral) {
        val existingLog = TaskMetricsCalculator.getDailyLogForDay(task, dayKey)
        val currentDone = existingLog?.completedSubtaskIds.orEmpty()
        val nextDone = if (currentDone.contains(subtaskId)) {
          currentDone - subtaskId
        } else {
          currentDone + subtaskId
        }
        val nextLogs = TaskMetricsCalculator.upsertDailyLogEntry(
          task.dailyLogs,
          DailyTaskLogEntry(
            dayKey = dayKey,
            note = existingLog?.note.orEmpty(),
            completed = existingLog?.completed ?: false,
            completedSubtaskIds = nextDone,
            completedChildKeys = existingLog?.completedChildKeys.orEmpty(),
          ),
        )
        dataSource.updateTaskDailyLogs(task.id, nextLogs)
          .onFailure { err ->
            _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not update subtask."))
          }
      } else {
        val now = System.currentTimeMillis()
        val updated = task.subtasks.map { sub ->
          if (sub.id == subtaskId) {
            val next = !sub.completed
            sub.copy(completed = next, completedAtMillis = if (next) now else null)
          } else sub
        }
        dataSource.updateTaskSubtasks(task.id, updated)
          .onFailure { err ->
            _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not update subtask."))
          }
      }
    }
  }

  fun toggleSubtaskChildCompleted(
    task: TaskItem,
    subtaskId: String,
    childId: String,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ) {
    viewModelScope.launch {
      if (task.isGeneral) {
        val childKey = TaskMetricsCalculator.makeSubtaskChildKey(subtaskId, childId)
        val existingLog = TaskMetricsCalculator.getDailyLogForDay(task, dayKey)
        val currentKeys = existingLog?.completedChildKeys.orEmpty()
        val nextKeys = if (currentKeys.contains(childKey)) {
          currentKeys - childKey
        } else {
          currentKeys + childKey
        }
        val nextLogs = TaskMetricsCalculator.upsertDailyLogEntry(
          task.dailyLogs,
          DailyTaskLogEntry(
            dayKey = dayKey,
            note = existingLog?.note.orEmpty(),
            completed = existingLog?.completed ?: false,
            completedSubtaskIds = existingLog?.completedSubtaskIds.orEmpty(),
            completedChildKeys = nextKeys,
          ),
        )
        dataSource.updateTaskDailyLogs(task.id, nextLogs)
          .onFailure { err ->
            _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not update step."))
          }
      } else {
        val now = System.currentTimeMillis()
        val updated = task.subtasks.map { sub ->
          if (sub.id == subtaskId) {
            val nextChildren = sub.children.map { ch ->
              if (ch.id == childId) {
                val next = !ch.completed
                ch.copy(completed = next, completedAtMillis = if (next) now else null)
              } else ch
            }
            sub.copy(children = nextChildren)
          } else sub
        }
        dataSource.updateTaskSubtasks(task.id, updated)
          .onFailure { err ->
            _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not update step."))
          }
      }
    }
  }

  fun saveDailyLogNote(
    task: TaskItem,
    dayKey: String,
    note: String,
  ) {
    val cleanNote = note.trim().take(DailyTaskLogEntry.MAX_NOTE_LENGTH)
    val existingLog = TaskMetricsCalculator.getDailyLogForDay(task, dayKey)
    val nextLogs = TaskMetricsCalculator.upsertDailyLogEntry(
      task.dailyLogs,
      DailyTaskLogEntry(
        dayKey = dayKey,
        note = cleanNote,
        completed = existingLog?.completed ?: false,
        completedSubtaskIds = existingLog?.completedSubtaskIds.orEmpty(),
        completedChildKeys = existingLog?.completedChildKeys.orEmpty(),
      ),
    )
    viewModelScope.launch {
      dataSource.updateTaskDailyLogs(task.id, nextLogs)
        .onSuccess {
          _events.tryEmit(PlannerEvent.ShowMessage("Daily note saved"))
        }
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not save daily note."))
        }
    }
  }

  fun updateSubtaskDetail(task: TaskItem, updatedSubtask: SubtaskItem) {
    val updatedList = task.subtasks.map { sub ->
      if (sub.id == updatedSubtask.id) updatedSubtask else sub
    }
    viewModelScope.launch {
      dataSource.updateTaskSubtasks(task.id, updatedList)
        .onSuccess {
          _events.tryEmit(PlannerEvent.ShowMessage("Subtask updated"))
        }
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not save subtask."))
        }
    }
  }

  fun addSubtask(task: TaskItem, rawTitle: String) {
    val cleanTitle = rawTitle.trim().take(TaskItem.MAX_SUBTASK_TITLE_LENGTH)
    if (cleanTitle.isEmpty()) return
    if (task.subtasks.size >= TaskItem.MAX_SUBTASKS) {
      _events.tryEmit(PlannerEvent.ShowError("Up to ${TaskItem.MAX_SUBTASKS} subtasks per task."))
      return
    }
    val updated = task.subtasks + SubtaskItem(
      id = UUID.randomUUID().toString().take(24),
      title = cleanTitle,
      completed = false,
      priority = TaskMetricsCalculator.resolveEffectiveTaskPriority(task).name,
      category = task.category.ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
    )
    viewModelScope.launch {
      dataSource.updateTaskSubtasks(task.id, updated)
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not add subtask."))
        }
    }
  }

  fun deleteSubtask(task: TaskItem, subtaskId: String) {
    val updated = task.subtasks.filterNot { it.id == subtaskId }
    viewModelScope.launch {
      dataSource.updateTaskSubtasks(task.id, updated)
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not remove subtask."))
        }
    }
  }

  fun reorderSubtasks(task: TaskItem, fromIndex: Int, toIndex: Int) {
    val reordered = TaskItem.reorderSubtask(task.subtasks, fromIndex, toIndex)
    if (reordered == task.subtasks) return
    viewModelScope.launch {
      dataSource.updateTaskSubtasks(task.id, reordered)
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not reorder subtasks."))
        }
    }
  }

  fun moveSubtask(task: TaskItem, subtaskId: String, delta: Int) {
    val idx = task.subtasks.indexOfFirst { it.id == subtaskId }
    if (idx < 0) return
    val target = (idx + delta).coerceIn(0, task.subtasks.lastIndex)
    reorderSubtasks(task, idx, target)
  }

  fun updateSubtaskReminder(
    task: TaskItem,
    subtaskId: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
  ) {
    val safeDue = dueAtMillis?.takeIf { it >= 0L }
    val updated = task.subtasks.map { sub ->
      if (sub.id == subtaskId) {
        sub.copy(
          dueAtMillis = safeDue,
          reminderEnabled = reminderEnabled && safeDue != null,
        )
      } else {
        sub
      }
    }
    viewModelScope.launch {
      dataSource.updateTaskSubtasks(task.id, updated)
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not update subtask reminder."))
        }
    }
  }

  fun toggleTaskCompleted(
    task: TaskItem,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ) {
    if (task.isGeneral) {
      val existingLog = TaskMetricsCalculator.getDailyLogForDay(task, dayKey)
      val nextCompleted = !(existingLog?.completed ?: false)
      if (nextCompleted && task.hasSubtasks && TaskMetricsCalculator.hasIncompleteSubtasksForDay(task, dayKey)) {
        val (done, total) = TaskMetricsCalculator.getSubtaskProgressForDay(task, dayKey)
        _events.tryEmit(
          PlannerEvent.ShowError("Complete all subtasks for today first ($done/$total done)."),
        )
        return
      }
      val nextLogs = TaskMetricsCalculator.upsertDailyLogEntry(
        task.dailyLogs,
        DailyTaskLogEntry(
          dayKey = dayKey,
          note = existingLog?.note.orEmpty(),
          completed = nextCompleted,
          completedSubtaskIds = existingLog?.completedSubtaskIds.orEmpty(),
          completedChildKeys = existingLog?.completedChildKeys.orEmpty(),
        ),
      )
      viewModelScope.launch {
        dataSource.updateTaskDailyLogs(task.id, nextLogs)
          .onFailure { err ->
            _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not update daily progress."))
          }
      }
      return
    }

    val nextCompleted = !task.completed
    if (nextCompleted && !task.canCompleteTask) {
      _events.tryEmit(
        PlannerEvent.ShowError(
          "Complete all subtasks first (${task.completedSubtaskCount}/${task.subtasks.size} done).",
        ),
      )
      return
    }
    if (nextCompleted) {
      reminderSyncBridge.cancelTaskReminder(task.id, task.subtasks.map { it.id })
    }
    viewModelScope.launch {
      dataSource.toggleTaskCompletion(task.id, nextCompleted)
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not update task."))
        }
    }
  }

  fun deleteTask(task: TaskItem) {
    reminderSyncBridge.cancelTaskReminder(task.id, task.subtasks.map { it.id })
    if (_selectedTaskId.value == task.id) {
      _selectedTaskId.value = null
    }
    viewModelScope.launch {
      dataSource.deleteTask(task.id)
        .onSuccess {
          tombstoneStore?.recordTaskDeletion(task.id)
          _events.tryEmit(PlannerEvent.TaskDeleted(task))
        }
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not delete task."))
        }
    }
  }

  suspend fun deleteTasksBatch(taskIds: List<String>, allTasks: List<TaskItem>): Result<Unit> {
    val removeSet = taskIds.filter { it.isNotBlank() }.toSet()
    if (removeSet.isEmpty()) return Result.success(Unit)
    allTasks.filter { it.id in removeSet }.forEach { t ->
      reminderSyncBridge.cancelTaskReminder(t.id, t.subtasks.map { it.id })
    }
    if (_selectedTaskId.value in removeSet) {
      _selectedTaskId.value = null
    }
    val res = dataSource.deleteTasksBatch(removeSet.toList())
    if (res.isSuccess) {
      tombstoneStore?.recordTaskDeletionsBatch(removeSet.toList())
    }
    return res
  }

  fun restoreArchivedTask(archived: com.example.data.model.WeeklyArchivedTask) {
    viewModelScope.launch {
      dataSource.createTask(
        title = archived.title,
        notes = archived.notes,
        priority = archived.priorityTier,
        category = archived.category.ifBlank { "Personal" },
        dueAtMillis = TaskMetricsCalculator.endOfDayMillis(),
        reminderEnabled = false,
        subtasks = archived.subtasks.map { it.copy(completed = false, completedAtMillis = null) },
        aimId = archived.aimId,
        taskType = TaskType.STANDARD,
        priorityBySubtasks = false,
        dailyLogs = emptyList(),
      ).onSuccess {
        _events.tryEmit(PlannerEvent.ShowMessage("Restored \"${archived.title}\" to Today"))
      }.onFailure { err ->
        _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Failed to restore task."))
      }
    }
  }

  fun restoreDeletedTask(task: TaskItem) {
    viewModelScope.launch {
      dataSource.createTask(
        title = task.title,
        notes = task.notes,
        priority = task.priorityTier,
        category = task.category,
        dueAtMillis = task.dueAtMillis,
        reminderEnabled = task.reminderEnabled,
        dailyReminderEnabled = task.dailyReminderEnabled,
        dailyReminderHour = task.dailyReminderHour,
        dailyReminderMinute = task.dailyReminderMinute,
        dailyReminderRandomEnabled = task.dailyReminderRandomEnabled,
        dailyReminderRandomCount = task.dailyReminderRandomCount,
        dailyReminderRandomStartHour = task.dailyReminderRandomStartHour,
        dailyReminderRandomEndHour = task.dailyReminderRandomEndHour,
        subtasks = task.subtasks,
        aimId = task.aimId,
        milestoneId = task.milestoneId,
        parentTaskId = task.parentTaskId,
        sortOrder = task.sortOrder,
        aimOnly = task.aimOnly,
        manualActive = task.manualActive,
        taskType = task.taskTypeEnum,
        priorityBySubtasks = task.priorityBySubtasks,
        dailyLogs = task.dailyLogs,
      ).onFailure { err ->
        _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Failed to restore task."))
      }
    }
  }

  fun reorderSiblingTasks(orderedSiblingIds: List<String>, taskId: String, moveUp: Boolean) {
    val updates = TaskTreeCalculator.computeSiblingReorderUpdates(orderedSiblingIds, taskId, moveUp)
    if (updates.isEmpty()) return
    viewModelScope.launch {
      dataSource.batchUpdateTaskSortOrders(updates)
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not reorder tasks."))
        }
    }
  }

  fun moveTask(
    sourceTask: TaskItem,
    target: ReparentTarget,
    allTasks: List<TaskItem>,
    allJournalEntries: List<JournalEntryItem>,
    allBlocks: List<TimeBlockItem>,
  ) {
    val plan = TaskTreeCalculator.buildReparentPlan(
      sourceTask = sourceTask,
      target = target,
      allTasks = allTasks,
      allJournalEntries = allJournalEntries,
      allBlocks = allBlocks,
    )
    if (!plan.valid) {
      plan.errorMessage?.let { _events.tryEmit(PlannerEvent.ShowError(it)) }
      return
    }
    viewModelScope.launch {
      dataSource.reparentTasksBatch(
        taskUpdates = plan.taskUpdates,
        journalUpdates = plan.journalUpdates,
        blockUpdates = plan.blockUpdates,
      ).onSuccess {
        if (isGuest) {
          if (plan.journalUpdates.isNotEmpty()) onGuestRelinkJournals?.invoke(plan.journalUpdates)
          if (plan.blockUpdates.isNotEmpty()) onGuestRelinkBlocks?.invoke(plan.blockUpdates)
        }
        val childNote = if (plan.descendantCount > 0) " (+${plan.descendantCount} nested)" else ""
        _events.tryEmit(PlannerEvent.ShowMessage("Moved \"${sourceTask.title}\"$childNote"))
      }.onFailure { err ->
        _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not move task."))
      }
    }
  }

  fun batchMoveTasks(
    sourceTasks: List<TaskItem>,
    target: ReparentTarget,
    allTasks: List<TaskItem>,
    allJournalEntries: List<JournalEntryItem>,
    allBlocks: List<TimeBlockItem>,
  ) {
    if (sourceTasks.isEmpty()) return
    val taskUpdatesById = LinkedHashMap<String, ReparentTaskPatch>()
    val journalUpdatesById = LinkedHashMap<String, ReparentJournalPatch>()
    val blockUpdatesById = LinkedHashMap<String, ReparentBlockPatch>()
    val childrenMap = TaskTreeCalculator.buildChildrenMap(allTasks)
    val selectedIds = sourceTasks.mapTo(HashSet()) { it.id }

    // Skip tasks whose ancestor is also selected; moving the ancestor brings its subtree along.
    val rootsToMove = sourceTasks.filter { candidate ->
      val taskById = TaskTreeCalculator.buildTaskByIdMap(allTasks)
      TaskTreeCalculator.getAncestorIds(candidate, taskById).none { it in selectedIds }
    }

    var movedCount = 0
    for (src in rootsToMove) {
      if (target is ReparentTarget.ChildTask) {
        val desc = TaskTreeCalculator.collectDescendantIds(src.id, childrenMap)
        if (target.parentTaskId == src.id || target.parentTaskId in desc) continue
      }
      val plan = TaskTreeCalculator.buildReparentPlan(src, target, allTasks, allJournalEntries, allBlocks)
      if (!plan.valid) continue
      plan.taskUpdates.forEach { taskUpdatesById[it.taskId] = it }
      plan.journalUpdates.forEach { journalUpdatesById[it.entryId] = it }
      plan.blockUpdates.forEach { blockUpdatesById[it.blockId] = it }
      movedCount += 1
    }

    if (taskUpdatesById.isEmpty()) {
      _events.tryEmit(PlannerEvent.ShowError("Selected tasks are already in that location."))
      return
    }

    val jList = journalUpdatesById.values.toList()
    val bList = blockUpdatesById.values.toList()
    viewModelScope.launch {
      dataSource.reparentTasksBatch(
        taskUpdates = taskUpdatesById.values.toList(),
        journalUpdates = jList,
        blockUpdates = bList,
      ).onSuccess {
        if (isGuest) {
          if (jList.isNotEmpty()) onGuestRelinkJournals?.invoke(jList)
          if (bList.isNotEmpty()) onGuestRelinkBlocks?.invoke(bList)
        }
        _events.tryEmit(PlannerEvent.ShowMessage("Moved $movedCount task${if (movedCount == 1) "" else "s"}"))
      }.onFailure { err ->
        _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not move selected tasks."))
      }
    }
  }

  fun deleteTaskWithSubtree(task: TaskItem, allTasks: List<TaskItem>) {
    val childrenMap = TaskTreeCalculator.buildChildrenMap(allTasks)
    val descendants = TaskTreeCalculator.collectDescendantIds(task.id, childrenMap)
    if (descendants.isEmpty()) {
      deleteTask(task)
      return
    }
    viewModelScope.launch {
      deleteTasksBatch(listOf(task.id) + descendants, allTasks)
        .onSuccess {
          _events.tryEmit(PlannerEvent.ShowMessage("Deleted \"${task.title}\" and ${descendants.size} nested task${if (descendants.size == 1) "" else "s"}"))
        }
        .onFailure { err ->
          _events.tryEmit(PlannerEvent.ShowError(err.localizedMessage ?: "Could not delete task subtree."))
        }
    }
  }

  fun batchToggleCompleted(tasks: List<TaskItem>, completed: Boolean) {
    if (tasks.isEmpty()) return
    viewModelScope.launch {
      tasks.forEach { t ->
        if (!t.isGeneral && t.completed != completed) {
          if (completed) reminderSyncBridge.cancelTaskReminder(t.id, t.subtasks.map { it.id })
          dataSource.toggleTaskCompletion(t.id, completed)
        }
      }
      _events.tryEmit(
        PlannerEvent.ShowMessage(
          "${if (completed) "Completed" else "Reopened"} ${tasks.size} task${if (tasks.size == 1) "" else "s"}"
        )
      )
    }
  }

  fun setTaskMilestone(task: TaskItem, aimId: String?, milestoneId: String?) {
    val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val cleanMilestoneId = if (cleanAimId != null) {
      milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
    } else null
    if (task.aimId == cleanAimId && task.milestoneId == cleanMilestoneId) return
    saveTask(
      editingTask = task,
      title = task.title,
      notes = task.notes,
      priority = task.priorityTier,
      category = task.category,
      dueAtMillis = task.dueAtMillis,
      reminderEnabled = task.reminderEnabled,
      dailyReminderEnabled = task.dailyReminderEnabled,
      dailyReminderHour = task.dailyReminderHour,
      dailyReminderMinute = task.dailyReminderMinute,
      dailyReminderRandomEnabled = task.dailyReminderRandomEnabled,
      dailyReminderRandomCount = task.dailyReminderRandomCount,
      dailyReminderRandomStartHour = task.dailyReminderRandomStartHour,
      dailyReminderRandomEndHour = task.dailyReminderRandomEndHour,
      subtasks = task.subtasks,
      aimId = cleanAimId,
      milestoneId = cleanMilestoneId,
      aimOnly = task.aimOnly,
      manualActive = task.manualActive,
      taskType = task.taskTypeEnum,
      priorityBySubtasks = task.priorityBySubtasks,
      dailyLogs = task.dailyLogs,
    )
  }

  fun setTaskAimOnly(task: TaskItem, aimOnly: Boolean) {
    if (task.aimOnly == aimOnly) return
    saveTask(
      editingTask = task,
      title = task.title,
      notes = task.notes,
      priority = task.priorityTier,
      category = task.category,
      dueAtMillis = task.dueAtMillis,
      reminderEnabled = task.reminderEnabled,
      dailyReminderEnabled = task.dailyReminderEnabled,
      dailyReminderHour = task.dailyReminderHour,
      dailyReminderMinute = task.dailyReminderMinute,
      dailyReminderRandomEnabled = task.dailyReminderRandomEnabled,
      dailyReminderRandomCount = task.dailyReminderRandomCount,
      dailyReminderRandomStartHour = task.dailyReminderRandomStartHour,
      dailyReminderRandomEndHour = task.dailyReminderRandomEndHour,
      subtasks = task.subtasks,
      aimId = task.aimId,
      milestoneId = task.milestoneId,
      aimOnly = aimOnly,
      manualActive = task.manualActive,
      taskType = task.taskTypeEnum,
      priorityBySubtasks = task.priorityBySubtasks,
      dailyLogs = task.dailyLogs,
    )
  }

  private companion object {
    const val TAG = "TaskPlannerVM"
  }
}
