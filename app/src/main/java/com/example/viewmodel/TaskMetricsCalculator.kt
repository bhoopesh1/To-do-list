package com.example.viewmodel

import com.example.data.model.BuildWeeklySnapshotResult
import com.example.data.model.CompletedWeekRange
import com.example.data.model.DailyCompletionPoint
import com.example.data.model.DailyTaskLogEntry
import com.example.data.model.DashboardMetrics
import com.example.data.model.JournalEntryItem
import com.example.data.model.ProjectedSubtaskEntry
import com.example.data.model.SubtaskChildItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskFilterScope
import com.example.data.model.TaskItem
import com.example.data.model.TaskOrSubtaskEntry
import com.example.data.model.TaskPriority
import com.example.data.model.TaskType
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.WeeklyArchivedTask
import com.example.data.model.WeeklyDailyNoteEntry
import com.example.data.model.WeeklyDailySummary
import com.example.data.model.WeeklyProgressSnapshot
import com.example.data.model.WeeklyReflectionSummary
import com.example.data.model.WeeklySnapshotStats
import com.example.data.model.WeeklyTimeBlockSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TaskMetricsCalculator {

  private val dayShortFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE", Locale.getDefault())
  }
  private val timeFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
  }
  private val dateTimeFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d · h:mm a", Locale.getDefault())
  }
  private val reusableCalendar = object : ThreadLocal<Calendar>() {
    override fun initialValue(): Calendar = Calendar.getInstance()
  }
  private val secondaryCalendar = object : ThreadLocal<Calendar>() {
    override fun initialValue(): Calendar = Calendar.getInstance()
  }

  fun startOfDayMillis(timeMillis: Long = System.currentTimeMillis()): Long {
    val cal = (reusableCalendar.get() ?: Calendar.getInstance()).apply {
      this.timeInMillis = timeMillis
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  fun endOfDayMillis(timeMillis: Long = System.currentTimeMillis()): Long {
    val cal = (reusableCalendar.get() ?: Calendar.getInstance()).apply {
      this.timeInMillis = timeMillis
      set(Calendar.HOUR_OF_DAY, 23)
      set(Calendar.MINUTE, 59)
      set(Calendar.SECOND, 59)
      set(Calendar.MILLISECOND, 999)
    }
    return cal.timeInMillis
  }

  const val DEFAULT_DEADLINE_MINUTE = 1439 // 11:59 PM

  fun combineDateTimeDefaultEndOfDay(
    year: Int,
    zeroBasedMonth: Int,
    dayOfMonth: Int,
    hour: Int? = null,
    minute: Int? = null,
  ): Long {
    val cal = (reusableCalendar.get() ?: Calendar.getInstance()).apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, zeroBasedMonth)
      set(Calendar.DAY_OF_MONTH, dayOfMonth)
      set(Calendar.HOUR_OF_DAY, (hour ?: 23).coerceIn(0, 23))
      set(Calendar.MINUTE, (minute ?: 59).coerceIn(0, 59))
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  fun isToday(millis: Long?, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (millis == null) return false
    val start = startOfDayMillis(nowMillis)
    val end = endOfDayMillis(nowMillis)
    return millis in start..end
  }

  // ---- General tasks, daily logs, derived priority & nested subtasks ----

  fun isGeneralTask(task: TaskItem): Boolean = task.isGeneral

  fun formatTaskCategoryDisplay(
    category: String,
    taskType: String = TaskType.STANDARD.name,
  ): String {
    val clean = category.trim()
    val isGeneral = TaskType.fromRaw(taskType) == TaskType.GENERAL
    if (isGeneral && (clean.isEmpty() || clean.equals("General", ignoreCase = true))) {
      return "Daily"
    }
    return clean.ifBlank { if (isGeneral) "Daily" else "Personal" }
  }

  fun usesPriorityBySubtasks(task: TaskItem): Boolean = task.priorityBySubtasks

  fun countTaskSubtaskSteps(subtasks: List<SubtaskItem>): Triple<Int, Int, Int> {
    val top = subtasks.size
    val nested = subtasks.sumOf { it.children.size }
    return Triple(top, nested, top + nested)
  }

  fun derivePriorityFromSubtaskCount(totalSteps: Int): TaskPriority = when {
    totalSteps >= 5 -> TaskPriority.HIGH
    totalSteps >= 2 -> TaskPriority.MEDIUM
    else -> TaskPriority.LOW
  }

  fun resolveEffectiveTaskPriority(task: TaskItem): TaskPriority =
    if (task.priorityBySubtasks) {
      derivePriorityFromSubtaskCount(countTaskSubtaskSteps(task.subtasks).third)
    } else {
      TaskPriority.fromRaw(task.priority)
    }

  fun getDailyLogForDay(
    task: TaskItem,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): DailyTaskLogEntry? = task.dailyLogs.firstOrNull { it.dayKey == dayKey }

  fun upsertDailyLogEntry(
    logs: List<DailyTaskLogEntry>,
    nextEntry: DailyTaskLogEntry,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<DailyTaskLogEntry> {
    val normalized = nextEntry.copy(
      note = nextEntry.note.take(DailyTaskLogEntry.MAX_NOTE_LENGTH),
      completedSubtaskIds = nextEntry.completedSubtaskIds.distinct().take(DailyTaskLogEntry.MAX_COMPLETED_SUBTASK_IDS),
      completedChildKeys = nextEntry.completedChildKeys.distinct().take(DailyTaskLogEntry.MAX_COMPLETED_CHILD_KEYS),
      updatedAtMillis = nextEntry.updatedAtMillis ?: nowMillis,
    )
    return (listOf(normalized) + logs.filterNot { it.dayKey == nextEntry.dayKey })
      .sortedByDescending { it.dayKey }
      .take(DailyTaskLogEntry.MAX_LOGS)
  }

  fun makeSubtaskChildKey(subtaskId: String, childId: String): String = "$subtaskId:$childId"

  fun isTaskCompletedForDay(
    task: TaskItem,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): Boolean {
    return if (isGeneralTask(task)) {
      getDailyLogForDay(task, dayKey)?.completed == true
    } else {
      task.completed
    }
  }

  fun isSubtaskCompletedForDay(
    task: TaskItem,
    subtask: SubtaskItem,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): Boolean {
    return if (isGeneralTask(task)) {
      getDailyLogForDay(task, dayKey)?.completedSubtaskIds?.contains(subtask.id) == true
    } else {
      subtask.completed
    }
  }

  fun isChildCompletedForDay(
    task: TaskItem,
    subtaskId: String,
    child: SubtaskChildItem,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): Boolean {
    return if (isGeneralTask(task)) {
      getDailyLogForDay(task, dayKey)?.completedChildKeys?.contains(makeSubtaskChildKey(subtaskId, child.id)) == true
    } else {
      child.completed
    }
  }

  fun getSubtaskProgressForDay(
    task: TaskItem,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): Pair<Int, Int> {
    val total = task.subtasks.size
    val done = task.subtasks.count { isSubtaskCompletedForDay(task, it, dayKey) }
    return done to total
  }

  fun hasIncompleteSubtasksForDay(
    task: TaskItem,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): Boolean = task.subtasks.any { !isSubtaskCompletedForDay(task, it, dayKey) }

  fun getSubtaskChildProgress(
    subtask: SubtaskItem,
    parentTask: TaskItem? = null,
    dayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): Pair<Int, Int> {
    val total = subtask.children.size
    if (total == 0) return 0 to 0
    val done = if (parentTask != null) {
      subtask.children.count { isChildCompletedForDay(parentTask, subtask.id, it, dayKey) }
    } else {
      subtask.children.count { it.completed }
    }
    return done to total
  }

  fun computeGeneralTaskStreak(
    task: TaskItem,
    todayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): Int {
    val completedDays = task.dailyLogs.asSequence()
      .filter { it.completed }
      .map { it.dayKey }
      .toSet()
    if (completedDays.isEmpty()) return 0
    var streak = 0
    var cursor = if (completedDays.contains(todayKey)) {
      todayKey
    } else {
      TimeBlockFormatters.shiftDayKey(todayKey, -1)
    }
    var guard = 0
    while (guard < 400 && completedDays.contains(cursor)) {
      streak += 1
      cursor = TimeBlockFormatters.shiftDayKey(cursor, -1)
      guard += 1
    }
    return streak
  }

  fun isAimInternalTask(task: TaskItem): Boolean =
    task.aimOnly || !task.milestoneId.isNullOrBlank()

  fun isOverdue(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (isGeneralTask(task)) return false
    if (task.completed) return false
    val due = task.dueAtMillis ?: return false
    return due < nowMillis
  }

  fun isTaskToday(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    val todayKey = TimeBlockFormatters.dayKeyForMillis(nowMillis)
    if (isGeneralTask(task)) return !isTaskCompletedForDay(task, todayKey)
    if (task.completed) return false
    if (isOverdue(task, nowMillis)) return false
    if (task.dailyReminderEnabled || task.dailyReminderRandomEnabled) return true
    val due = task.dueAtMillis ?: return task.manualActive
    return due <= endOfDayMillis(nowMillis)
  }

  fun isUpcoming(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (isGeneralTask(task)) return false
    if (task.completed) return false
    if (isOverdue(task, nowMillis)) return false
    val due = task.dueAtMillis ?: return false
    return due > endOfDayMillis(nowMillis)
  }

  // ---- Subtask projection helpers ----

  fun resolveSubtaskPriority(subtask: SubtaskItem, parentTask: TaskItem): TaskPriority =
    subtask.priority?.let { TaskPriority.fromRaw(it) } ?: resolveEffectiveTaskPriority(parentTask)

  fun resolveSubtaskCategory(subtask: SubtaskItem, parentTask: TaskItem): String {
    val clean = subtask.category?.trim().orEmpty()
    return clean.ifBlank { parentTask.category.ifBlank { "Personal" } }
  }

  fun hasSubtaskScheduling(subtask: SubtaskItem): Boolean =
    subtask.dueAtMillis != null ||
      subtask.reminderEnabled ||
      subtask.dailyReminderEnabled ||
      subtask.dailyReminderRandomEnabled

  fun formatNotesForSubtaskBlock(
    parentTask: TaskItem,
    subtask: SubtaskItem,
    maxLength: Int = TimeBlockItem.MAX_NOTES_LENGTH,
  ): String {
    val subNotes = subtask.notes.trim()
    val header = "Subtask of: ${parentTask.title.trim()}"
    val combined = if (subNotes.isNotEmpty()) "$subNotes\n\n$header" else header
    return combined.take(maxLength)
  }

  fun projectSubtaskEntries(
    tasks: List<TaskItem>,
    includeRecurringWithoutDue: Boolean = true,
    includeUnscheduled: Boolean = false,
  ): List<ProjectedSubtaskEntry> {
    val out = mutableListOf<ProjectedSubtaskEntry>()
    for (parent in tasks) {
      for (sub in parent.subtasks) {
        val hasDue = sub.dueAtMillis != null
        val hasRecurring = sub.dailyReminderEnabled || sub.dailyReminderRandomEnabled
        if (!includeUnscheduled && !hasDue && !(includeRecurringWithoutDue && hasRecurring)) {
          continue
        }
        val startHr = sub.dailyReminderRandomStartHour.coerceIn(0, 23)
        val endHr = sub.dailyReminderRandomEndHour.coerceIn(startHr, 23)
        out.add(
          ProjectedSubtaskEntry(
            key = "sub_${parent.id}_${sub.id}",
            parentTask = parent,
            subtask = sub,
            title = sub.title,
            notes = sub.notes,
            priority = resolveSubtaskPriority(sub, parent),
            category = resolveSubtaskCategory(sub, parent),
            aimId = parent.aimId,
            dueAtMillis = sub.dueAtMillis,
            reminderEnabled = sub.reminderEnabled,
            dailyReminderEnabled = sub.dailyReminderEnabled,
            dailyReminderHour = sub.dailyReminderHour.coerceIn(0, 23),
            dailyReminderMinute = sub.dailyReminderMinute.coerceIn(0, 59),
            dailyReminderRandomEnabled = sub.dailyReminderRandomEnabled,
            dailyReminderRandomCount = sub.dailyReminderRandomCount.coerceIn(
              TaskItem.MIN_RANDOM_DAILY_COUNT,
              TaskItem.MAX_RANDOM_DAILY_COUNT,
            ),
            dailyReminderRandomStartHour = startHr,
            dailyReminderRandomEndHour = endHr,
            completed = sub.completed,
            completedAtMillis = sub.completedAtMillis,
          )
        )
      }
    }
    return out
  }

  fun isProjectedSubtaskOverdue(
    entry: ProjectedSubtaskEntry,
    nowMillis: Long = System.currentTimeMillis(),
  ): Boolean = !entry.completed &&
    !entry.parentTask.completed &&
    entry.dueAtMillis != null &&
    entry.dueAtMillis < nowMillis

  fun isProjectedSubtaskToday(
    entry: ProjectedSubtaskEntry,
    nowMillis: Long = System.currentTimeMillis(),
  ): Boolean {
    if (entry.completed || entry.parentTask.completed) return false
    if (isProjectedSubtaskOverdue(entry, nowMillis)) return false
    if (entry.dailyReminderEnabled || entry.dailyReminderRandomEnabled) return true
    val due = entry.dueAtMillis ?: return false
    return due <= endOfDayMillis(nowMillis)
  }

  fun isProjectedSubtaskUpcoming(
    entry: ProjectedSubtaskEntry,
    nowMillis: Long = System.currentTimeMillis(),
  ): Boolean {
    if (entry.completed || entry.parentTask.completed) return false
    if (isProjectedSubtaskOverdue(entry, nowMillis)) return false
    val due = entry.dueAtMillis ?: return false
    return due > endOfDayMillis(nowMillis)
  }

  fun buildCalendarSubtasksByDay(
    tasks: List<TaskItem>,
    todayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): Map<String, List<ProjectedSubtaskEntry>> {
    val grouped = linkedMapOf<String, MutableList<ProjectedSubtaskEntry>>()
    val horizonKey = TimeBlockFormatters.shiftDayKey(todayKey, 60)
    val projected = projectSubtaskEntries(tasks, includeRecurringWithoutDue = true)
    for (entry in projected) {
      val deadlineKey = entry.dueAtMillis?.let { TimeBlockFormatters.dayKeyForMillis(it) }
      if (deadlineKey != null) {
        val list = grouped.getOrPut(deadlineKey) { mutableListOf() }
        if (list.none { it.key == entry.key }) list.add(entry)
      }
      if (
        (entry.dailyReminderEnabled || entry.dailyReminderRandomEnabled) &&
        !entry.completed &&
        !entry.parentTask.completed
      ) {
        val endKey = when {
          deadlineKey != null && deadlineKey < todayKey -> null
          deadlineKey != null && deadlineKey < horizonKey -> deadlineKey
          else -> horizonKey
        }
        if (endKey != null) {
          var cursor = todayKey
          var guard = 0
          while (guard <= 60) {
            val list = grouped.getOrPut(cursor) { mutableListOf() }
            if (list.none { it.key == entry.key }) list.add(entry)
            if (cursor == endKey) break
            cursor = TimeBlockFormatters.shiftDayKey(cursor, 1)
            guard += 1
          }
        }
      }
    }
    return grouped
  }

  fun computeDashboardMetrics(
    tasks: List<TaskItem>,
    nowMillis: Long = System.currentTimeMillis(),
  ): DashboardMetrics {
    val todayStart = startOfDayMillis(nowMillis)
    val todayEnd = endOfDayMillis(nowMillis)
    val todayKey = TimeBlockFormatters.dayKeyForMillis(nowMillis)

    var activeTotal = 0
    var activeTodayCount = 0
    var upcomingCount = 0
    var completedTotal = 0
    var todayCompleted = 0
    var overdueCount = 0
    var highActive = 0
    var medActive = 0
    var lowActive = 0
    var highToday = 0
    var medToday = 0
    var lowToday = 0
    val todayPoolIds = HashSet<String>()

    val dayFormat = dayShortFormat.get() ?: SimpleDateFormat("EEE", Locale.getDefault())
    val dayCal = reusableCalendar.get() ?: Calendar.getInstance()
    val endCal = secondaryCalendar.get() ?: Calendar.getInstance()

    val currentWeekStart = getWeekStartSundayKey(todayKey)
    val weekDays = (0..6).map { offset ->
      val key = TimeBlockFormatters.shiftDayKey(currentWeekStart, offset)
      val parsed = TimeBlockFormatters.parseDayKey(key)
      val dayStart = if (parsed != null) {
        dayCal.set(parsed.first, parsed.second, parsed.third, 0, 0, 0)
        dayCal.set(Calendar.MILLISECOND, 0)
        dayCal.timeInMillis
      } else todayStart
      endCal.timeInMillis = dayStart
      endCal.set(Calendar.HOUR_OF_DAY, 23)
      endCal.set(Calendar.MINUTE, 59)
      endCal.set(Calendar.SECOND, 59)
      endCal.set(Calendar.MILLISECOND, 999)
      Triple(dayStart, endCal.timeInMillis, key)
    }
    val countsByDay = LinkedHashMap<String, Int>()
    weekDays.forEach { countsByDay[it.third] = 0 }

    for (task in tasks) {
      val effPrio = resolveEffectiveTaskPriority(task)
      if (isGeneralTask(task)) {
        for (lg in task.dailyLogs) {
          if (lg.completed && countsByDay.containsKey(lg.dayKey)) {
            countsByDay[lg.dayKey] = (countsByDay[lg.dayKey] ?: 0) + 1
          }
        }
        todayPoolIds.add(task.id)
        if (isTaskCompletedForDay(task, todayKey)) {
          todayCompleted += 1
        } else {
          activeTodayCount += 1
          when (effPrio) {
            TaskPriority.HIGH -> highToday += 1
            TaskPriority.MEDIUM -> medToday += 1
            TaskPriority.LOW -> lowToday += 1
          }
        }
        continue
      }

      if (task.completed) {
        completedTotal += 1
        val doneAt = task.completedAtMillis ?: task.updatedAt?.seconds?.times(1000L)
        val wasDueToday = task.dueAtMillis != null && task.dueAtMillis in todayStart..todayEnd
        if (wasDueToday || (doneAt != null && doneAt in todayStart..todayEnd)) {
          todayPoolIds.add(task.id)
          todayCompleted += 1
        }
        if (doneAt != null) {
          val doneKey = TimeBlockFormatters.dayKeyForMillis(doneAt)
          if (countsByDay.containsKey(doneKey)) {
            countsByDay[doneKey] = (countsByDay[doneKey] ?: 0) + 1
          }
        }
      } else {
        activeTotal += 1
        if (isOverdue(task, nowMillis)) {
          overdueCount += 1
        } else if (isTaskToday(task, nowMillis)) {
          activeTodayCount += 1
          todayPoolIds.add(task.id)
          when (effPrio) {
            TaskPriority.HIGH -> highToday += 1
            TaskPriority.MEDIUM -> medToday += 1
            TaskPriority.LOW -> lowToday += 1
          }
        } else if (isUpcoming(task, nowMillis)) {
          upcomingCount += 1
        }
        when (effPrio) {
          TaskPriority.HIGH -> highActive += 1
          TaskPriority.MEDIUM -> medActive += 1
          TaskPriority.LOW -> lowActive += 1
        }
      }
    }

    val weeklySeries = weekDays.map { (dayStart, _, key) ->
      DailyCompletionPoint(
        dayLabel = dayFormat.format(Date(dayStart)).take(3),
        completedCount = countsByDay[key] ?: 0,
        isToday = key == todayKey,
        dayKey = key,
      )
    }

    val focusTasks = tasks
      .filter { !isTaskCompletedForDay(it, todayKey) }
      .sortedWith(
        compareBy<TaskItem>(
          {
            when {
              isOverdue(it, nowMillis) -> 0
              isGeneralTask(it) -> 1
              it.dueAtMillis != null && it.dueAtMillis in todayStart..todayEnd -> 0
              else -> 1
            }
          },
          { resolveEffectiveTaskPriority(it).sortRank },
          { it.dueAtMillis ?: Long.MAX_VALUE },
          { -(it.createdAt?.seconds ?: 0L) },
        )
      )
      .take(5)

    return DashboardMetrics(
      todayTotal = todayPoolIds.size,
      todayCompleted = todayCompleted,
      activeTotal = activeTotal,
      activeTodayCount = activeTodayCount,
      upcomingCount = upcomingCount,
      completedTotal = completedTotal,
      overdueCount = overdueCount,
      highPriorityActive = highActive,
      mediumPriorityActive = medActive,
      lowPriorityActive = lowActive,
      highPriorityToday = highToday,
      mediumPriorityToday = medToday,
      lowPriorityToday = lowToday,
      weeklySeries = weeklySeries,
      focusTasks = focusTasks,
    )
  }

  fun filterAndSortTasks(
    tasks: List<TaskItem>,
    scope: TaskFilterScope,
    selectedPriority: TaskPriority?,
    selectedCategory: String?,
    searchQuery: String,
    nowMillis: Long = System.currentTimeMillis(),
    selectedAimId: String? = null,
    excludeGeneral: Boolean = false,
  ): List<TaskItem> {
    val trimmedQuery = searchQuery.trim()
    val todayKey = TimeBlockFormatters.dayKeyForMillis(nowMillis)
    val pool = if (excludeGeneral) tasks.filterNot { isGeneralTask(it) } else tasks

    val scoped = pool.filter { task ->
      val doneForToday = isTaskCompletedForDay(task, todayKey)
      val matchesScope = when (scope) {
        TaskFilterScope.TODAY -> isTaskToday(task, nowMillis)
        TaskFilterScope.GENERAL -> isGeneralTask(task)
        TaskFilterScope.UPCOMING -> isUpcoming(task, nowMillis)
        TaskFilterScope.OVERDUE -> isOverdue(task, nowMillis)
        TaskFilterScope.COMPLETED -> doneForToday
        TaskFilterScope.ALL -> true
      }

      val effPrio = resolveEffectiveTaskPriority(task)
      val matchesPriority = selectedPriority == null || effPrio == selectedPriority
      val matchesCategory = selectedCategory.isNullOrBlank() ||
        task.category.equals(selectedCategory, ignoreCase = true)
      val matchesAim = selectedAimId.isNullOrBlank() || task.aimId == selectedAimId
      val matchesSearch = trimmedQuery.isEmpty() ||
        task.title.contains(trimmedQuery, ignoreCase = true) ||
        task.notes.contains(trimmedQuery, ignoreCase = true) ||
        task.category.contains(trimmedQuery, ignoreCase = true) ||
        task.dailyLogs.any { it.note.contains(trimmedQuery, ignoreCase = true) } ||
        task.subtasks.any { sub ->
          sub.title.contains(trimmedQuery, ignoreCase = true) ||
            sub.notes.contains(trimmedQuery, ignoreCase = true) ||
            sub.children.any { ch ->
              ch.title.contains(trimmedQuery, ignoreCase = true) ||
                ch.notes.contains(trimmedQuery, ignoreCase = true)
            }
        }

      matchesScope && matchesPriority && matchesCategory && matchesAim && matchesSearch
    }

    return sortTasks(scoped, todayKey, nowMillis)
  }

  fun filterAndSortTaskEntries(
    tasks: List<TaskItem>,
    scope: TaskFilterScope,
    selectedPriority: TaskPriority?,
    selectedCategory: String?,
    searchQuery: String,
    nowMillis: Long = System.currentTimeMillis(),
    selectedAimId: String? = null,
    excludeGeneral: Boolean = false,
  ): List<TaskOrSubtaskEntry> {
    val pool = if (excludeGeneral) tasks.filterNot { isGeneralTask(it) } else tasks
    val taskEntries = filterAndSortTasks(
      tasks = pool,
      scope = scope,
      selectedPriority = selectedPriority,
      selectedCategory = selectedCategory,
      searchQuery = searchQuery,
      nowMillis = nowMillis,
      selectedAimId = selectedAimId,
      excludeGeneral = excludeGeneral,
    ).map { TaskOrSubtaskEntry.TaskEntry(it) }

    if (scope == TaskFilterScope.GENERAL) {
      return taskEntries
    }

    val q = searchQuery.trim()
    val projectedEntries = projectSubtaskEntries(pool, includeRecurringWithoutDue = true)
      .filter { entry ->
        val matchesScope = when (scope) {
          TaskFilterScope.TODAY -> isProjectedSubtaskToday(entry, nowMillis)
          TaskFilterScope.UPCOMING -> isProjectedSubtaskUpcoming(entry, nowMillis)
          TaskFilterScope.OVERDUE -> isProjectedSubtaskOverdue(entry, nowMillis)
          TaskFilterScope.COMPLETED -> entry.completed
          TaskFilterScope.ALL -> true
          TaskFilterScope.GENERAL -> false
        }
        val matchesPriority = selectedPriority == null || entry.priority == selectedPriority
        val matchesCategory = selectedCategory.isNullOrBlank() ||
          entry.category.equals(selectedCategory, ignoreCase = true)
        val matchesAim = selectedAimId.isNullOrBlank() || entry.aimId == selectedAimId
        val matchesSearch = q.isEmpty() ||
          entry.title.contains(q, ignoreCase = true) ||
          entry.notes.contains(q, ignoreCase = true) ||
          entry.category.contains(q, ignoreCase = true) ||
          entry.parentTask.title.contains(q, ignoreCase = true)
        matchesScope && matchesPriority && matchesCategory && matchesAim && matchesSearch
      }
      .map { TaskOrSubtaskEntry.SubtaskEntry(it) }

    return (taskEntries + projectedEntries).sortedWith(
      compareBy<TaskOrSubtaskEntry>(
        { entry ->
          when (entry) {
            is TaskOrSubtaskEntry.TaskEntry -> if (isTaskCompletedForDay(entry.task, TimeBlockFormatters.dayKeyForMillis(nowMillis))) 1 else 0
            is TaskOrSubtaskEntry.SubtaskEntry -> if (entry.entry.completed) 1 else 0
          }
        },
        { entry ->
          when (entry) {
            is TaskOrSubtaskEntry.TaskEntry -> if (isOverdue(entry.task, nowMillis)) 0 else 1
            is TaskOrSubtaskEntry.SubtaskEntry -> if (isProjectedSubtaskOverdue(entry.entry, nowMillis)) 0 else 1
          }
        },
        { entry ->
          when (entry) {
            is TaskOrSubtaskEntry.TaskEntry -> resolveEffectiveTaskPriority(entry.task).sortRank
            is TaskOrSubtaskEntry.SubtaskEntry -> entry.entry.priority.sortRank
          }
        },
        { entry ->
          when (entry) {
            is TaskOrSubtaskEntry.TaskEntry -> entry.task.dueAtMillis ?: Long.MAX_VALUE
            is TaskOrSubtaskEntry.SubtaskEntry -> entry.entry.dueAtMillis ?: Long.MAX_VALUE
          }
        },
      )
    )
  }

  fun computeScopeCounts(
    tasks: List<TaskItem>,
    nowMillis: Long = System.currentTimeMillis(),
    excludeGeneral: Boolean = false,
  ): Map<TaskFilterScope, Int> {
    val pool = if (excludeGeneral) tasks.filterNot { isGeneralTask(it) } else tasks
    if (pool.isEmpty()) return emptyMap()
    val todayKey = TimeBlockFormatters.dayKeyForMillis(nowMillis)

    var todayCount = 0
    var generalCount = 0
    var upcomingCount = 0
    var overdueCount = 0
    var completedCount = 0

    pool.forEach { task ->
      if (isGeneralTask(task)) {
        generalCount++
        if (isTaskCompletedForDay(task, todayKey)) {
          completedCount++
        } else {
          todayCount++
        }
      } else if (task.completed) {
        completedCount++
      } else {
        if (isOverdue(task, nowMillis)) {
          overdueCount++
        } else if (isTaskToday(task, nowMillis)) {
          todayCount++
        } else if (isUpcoming(task, nowMillis)) {
          upcomingCount++
        }
      }
    }

    return mapOf(
      TaskFilterScope.TODAY to todayCount,
      TaskFilterScope.GENERAL to generalCount,
      TaskFilterScope.UPCOMING to upcomingCount,
      TaskFilterScope.OVERDUE to overdueCount,
      TaskFilterScope.ALL to pool.size,
      TaskFilterScope.COMPLETED to completedCount,
    )
  }

  fun computeScopeCountsWithSubtasks(
    tasks: List<TaskItem>,
    nowMillis: Long = System.currentTimeMillis(),
    excludeGeneral: Boolean = false,
  ): Map<TaskFilterScope, Int> {
    val pool = if (excludeGeneral) tasks.filterNot { isGeneralTask(it) } else tasks
    val base = computeScopeCounts(pool, nowMillis, excludeGeneral = false)
    val projected = projectSubtaskEntries(pool, includeRecurringWithoutDue = true)
    if (projected.isEmpty()) return base
    var today = base[TaskFilterScope.TODAY] ?: 0
    var upcoming = base[TaskFilterScope.UPCOMING] ?: 0
    var overdue = base[TaskFilterScope.OVERDUE] ?: 0
    var completed = base[TaskFilterScope.COMPLETED] ?: 0
    for (entry in projected) {
      if (entry.completed) {
        completed += 1
      } else if (isProjectedSubtaskOverdue(entry, nowMillis)) {
        overdue += 1
      } else if (isProjectedSubtaskToday(entry, nowMillis)) {
        today += 1
      } else if (isProjectedSubtaskUpcoming(entry, nowMillis)) {
        upcoming += 1
      }
    }
    return mapOf(
      TaskFilterScope.TODAY to today,
      TaskFilterScope.GENERAL to (base[TaskFilterScope.GENERAL] ?: 0),
      TaskFilterScope.UPCOMING to upcoming,
      TaskFilterScope.OVERDUE to overdue,
      TaskFilterScope.ALL to (base[TaskFilterScope.ALL] ?: 0) + projected.size,
      TaskFilterScope.COMPLETED to completed,
    )
  }

  fun sortTasks(
    tasks: List<TaskItem>,
    todayKey: String = TimeBlockFormatters.dayKeyForMillis(),
    nowMillis: Long = System.currentTimeMillis(),
  ): List<TaskItem> {
    if (tasks.size <= 1) return tasks
    return tasks.sortedWith(
      compareBy<TaskItem>(
        { if (isTaskCompletedForDay(it, todayKey)) 1 else 0 },
        { it.sortOrder ?: Int.MAX_VALUE },
        { if (isOverdue(it, nowMillis)) 0 else 1 },
        { resolveEffectiveTaskPriority(it).sortRank },
        { if (it.priorityBySubtasks) -countTaskSubtaskSteps(it.subtasks).third else 0 },
        { it.dueAtMillis ?: Long.MAX_VALUE },
        { -(it.createdAt?.seconds ?: 0L) },
      )
    )
  }

  fun formatDueLabel(dueAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String? {
    if (dueAtMillis == null) return null
    val todayStart = startOfDayMillis(nowMillis)
    val todayEnd = endOfDayMillis(nowMillis)
    val tomorrowEnd = todayEnd + 86_400_000L

    val tf = timeFormat.get() ?: SimpleDateFormat("h:mm a", Locale.getDefault())
    val dtf = dateTimeFormat.get() ?: SimpleDateFormat("MMM d · h:mm a", Locale.getDefault())

    return when {
      dueAtMillis in todayStart..todayEnd -> "Today · ${tf.format(Date(dueAtMillis))}"
      dueAtMillis in (todayEnd + 1)..tomorrowEnd -> "Tomorrow · ${tf.format(Date(dueAtMillis))}"
      else -> dtf.format(Date(dueAtMillis))
    }
  }

  fun formatTimeOfDay(hour: Int, minute: Int): String {
    val cal = (reusableCalendar.get() ?: Calendar.getInstance()).apply {
      set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
      set(Calendar.MINUTE, minute.coerceIn(0, 59))
    }
    val tf = timeFormat.get() ?: SimpleDateFormat("h:mm a", Locale.getDefault())
    return tf.format(cal.time)
  }

  fun formatMinuteOfDay(minuteOfDay: Int): String {
    val clamped = minuteOfDay.coerceIn(0, 1439)
    return formatTimeOfDay(clamped / 60, clamped % 60)
  }

  fun formatHourChoice(hour: Int): String = formatTimeOfDay(hour.coerceIn(0, 23), 0)

  fun computeDailyRandomReminderSlots(
    taskId: String,
    dayKey: String,
    count: Int = 2,
    startHour: Int = 9,
    endHour: Int = 21,
  ): List<Int> {
    val safeCount = count.coerceIn(TaskItem.MIN_RANDOM_DAILY_COUNT, TaskItem.MAX_RANDOM_DAILY_COUNT)
    val safeStartHr = startHour.coerceIn(0, 23)
    val safeEndHr = endHour.coerceIn(safeStartHr, 23)

    val startMin = safeStartHr * 60
    val endMin = if (safeEndHr > safeStartHr) {
      minOf(1439, safeEndHr * 60)
    } else {
      minOf(1439, safeStartHr * 60 + 59)
    }
    val totalSpan = maxOf(1, endMin - startMin + 1)

    val seedStr = "$taskId|$dayKey|$safeCount|$safeStartHr|$safeEndHr"
    var h = 0x811c9dc5.toInt()
    for (i in seedStr.indices) {
      h = h xor seedStr[i].code
      h *= 16777619
    }

    fun nextRand(): Double {
      h += 0x6d2b79f5
      var t = (h xor (h ushr 15)) * (1 or h)
      t = t xor (t + (t xor (t ushr 7)) * (61 or t))
      val unsigned = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
      return unsigned.toDouble() / 4294967296.0
    }

    val slots = mutableListOf<Int>()
    val used = HashSet<Int>(safeCount)

    for (i in 0 until safeCount) {
      val bucketStart = startMin + (i * totalSpan) / safeCount
      val bucketEnd = maxOf(bucketStart, startMin + ((i + 1) * totalSpan) / safeCount - 1)
      val bucketLen = maxOf(1, bucketEnd - bucketStart + 1)
      var candidate = minOf(endMin, bucketStart + (nextRand() * bucketLen).toInt())
      while (used.contains(candidate) && candidate < endMin) {
        candidate += 1
      }
      while (used.contains(candidate) && candidate > startMin) {
        candidate -= 1
      }
      if (!used.contains(candidate)) {
        used.add(candidate)
        slots.add(candidate)
      }
    }

    slots.sort()
    return slots
  }

  // ---- Sunday–Saturday week & Weekly Progress Snapshot helpers ----

  fun getWeekStartSundayKey(dayKey: String = TimeBlockFormatters.dayKeyForMillis()): String {
    val parsed = TimeBlockFormatters.parseDayKey(dayKey) ?: return dayKey
    val cal = Calendar.getInstance().apply {
      set(parsed.first, parsed.second, parsed.third, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val offset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0=Sun..6=Sat
    return TimeBlockFormatters.shiftDayKey(dayKey, -offset)
  }

  fun getWeekEndSaturdayKey(dayKey: String = TimeBlockFormatters.dayKeyForMillis()): String {
    val sundayKey = getWeekStartSundayKey(dayKey)
    return TimeBlockFormatters.shiftDayKey(sundayKey, 6)
  }

  fun getLastCompletedWeekRange(nowMillis: Long = System.currentTimeMillis()): CompletedWeekRange {
    val todayKey = TimeBlockFormatters.dayKeyForMillis(nowMillis)
    val thisSundayKey = getWeekStartSundayKey(todayKey)
    val lastSundayKey = TimeBlockFormatters.shiftDayKey(thisSundayKey, -7)
    val lastSaturdayKey = TimeBlockFormatters.shiftDayKey(lastSundayKey, 6)
    val startParsed = TimeBlockFormatters.parseDayKey(lastSundayKey)
    val endParsed = TimeBlockFormatters.parseDayKey(lastSaturdayKey)
    val startMillis = if (startParsed != null) {
      Calendar.getInstance().apply {
        set(startParsed.first, startParsed.second, startParsed.third, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
      }.timeInMillis
    } else startOfDayMillis(nowMillis)
    val endMillis = if (endParsed != null) {
      Calendar.getInstance().apply {
        set(endParsed.first, endParsed.second, endParsed.third, 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
      }.timeInMillis
    } else endOfDayMillis(nowMillis)
    return CompletedWeekRange(
      weekStartKey = lastSundayKey,
      weekEndKey = lastSaturdayKey,
      weekStartMillis = startMillis,
      weekEndMillis = endMillis,
    )
  }

  fun formatWeekRangeLabel(weekStartKey: String, weekEndKey: String): String {
    val sParsed = TimeBlockFormatters.parseDayKey(weekStartKey)
    val eParsed = TimeBlockFormatters.parseDayKey(weekEndKey)
    if (sParsed == null || eParsed == null) return "$weekStartKey – $weekEndKey"
    val sCal = Calendar.getInstance().apply {
      set(sParsed.first, sParsed.second, sParsed.third, 12, 0, 0)
    }
    val eCal = Calendar.getInstance().apply {
      set(eParsed.first, eParsed.second, eParsed.third, 12, 0, 0)
    }
    val sameYear = sParsed.first == eParsed.first
    val startFmt = SimpleDateFormat(if (sameYear) "MMM d" else "MMM d, yyyy", Locale.US)
    val endFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
    return "${startFmt.format(sCal.time)} – ${endFmt.format(eCal.time)}"
  }

  private fun toWeeklyArchivedTask(task: TaskItem): WeeklyArchivedTask {
    val done = task.subtasks.count { it.completed }
    val total = task.subtasks.size
    return WeeklyArchivedTask(
      id = task.id,
      title = task.title,
      notes = task.notes,
      priority = resolveEffectiveTaskPriority(task).name,
      category = formatTaskCategoryDisplay(task.category, task.taskType),
      aimId = task.aimId,
      dueAtMillis = task.dueAtMillis,
      completedAtMillis = task.completedAtMillis,
      subtaskDone = done,
      subtaskTotal = total,
      subtasks = task.subtasks,
    )
  }

  fun buildWeeklyProgressSnapshot(
    tasks: List<TaskItem>,
    blocks: List<TimeBlockItem>,
    journalEntries: List<JournalEntryItem>,
    weekStartKey: String,
    weekEndKey: String,
    userId: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): BuildWeeklySnapshotResult {
    val endParsed = TimeBlockFormatters.parseDayKey(weekEndKey)
    val weekEndMillis = if (endParsed != null) {
      Calendar.getInstance().apply {
        set(endParsed.first, endParsed.second, endParsed.third, 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
      }.timeInMillis
    } else endOfDayMillis(nowMillis)

    val completedTasks = mutableListOf<WeeklyArchivedTask>()
    val overdueTasks = mutableListOf<WeeklyArchivedTask>()
    val archivedTaskIds = mutableListOf<String>()
    val dailySummary = mutableListOf<WeeklyDailySummary>()
    var dailyCheckInsCount = 0

    for (t in tasks) {
      if (isGeneralTask(t)) {
        val weekLogs = t.dailyLogs.filter { it.dayKey >= weekStartKey && it.dayKey <= weekEndKey }
        val completedDayKeys = weekLogs
          .filter { it.completed }
          .map { it.dayKey }
          .sorted()
        val notes = weekLogs
          .filter { it.note.trim().isNotEmpty() }
          .map { WeeklyDailyNoteEntry(dayKey = it.dayKey, note = it.note.trim()) }
          .sortedBy { it.dayKey }
        dailyCheckInsCount += completedDayKeys.size
        dailySummary.add(
          WeeklyDailySummary(
            taskId = t.id,
            title = t.title,
            category = formatTaskCategoryDisplay(t.category, t.taskType),
            daysCompleted = completedDayKeys.size,
            streak = computeGeneralTaskStreak(t, weekEndKey),
            completedDayKeys = completedDayKeys,
            notes = notes,
          )
        )
        continue
      }

      if (t.completed) {
        val doneAt = t.completedAtMillis
          ?: t.updatedAt?.toDate()?.time
          ?: weekEndMillis
        if (doneAt <= weekEndMillis) {
          completedTasks.add(toWeeklyArchivedTask(t))
          archivedTaskIds.add(t.id)
        }
        continue
      }

      val due = t.dueAtMillis
      if (due != null && due <= weekEndMillis) {
        overdueTasks.add(toWeeklyArchivedTask(t))
        archivedTaskIds.add(t.id)
      }
    }

    val weekBlocks = blocks
      .filter { it.dayKey >= weekStartKey && it.dayKey <= weekEndKey }
      .sortedWith(compareBy<TimeBlockItem>({ it.dayKey }, { it.startMinuteOfDay }))
      .map { b ->
        WeeklyTimeBlockSummary(
          id = b.id,
          title = b.title,
          dayKey = b.dayKey,
          startMinuteOfDay = b.startMinuteOfDay,
          durationMinutes = b.durationMinutes,
          category = b.category,
          completed = b.completed,
        )
      }

    val blocksCompletedCount = weekBlocks.count { it.completed }
    val focusedMinutes = weekBlocks.sumOf { maxOf(0, it.durationMinutes) }

    val weekReflections = journalEntries
      .filter { it.dayKey >= weekStartKey && it.dayKey <= weekEndKey }
      .sortedByDescending { it.dayKey }
      .map { e ->
        WeeklyReflectionSummary(
          id = e.id,
          dayKey = e.dayKey,
          title = e.title,
          mood = e.moodTier.name,
          customMood = e.customMood,
          energyLevel = e.energyLevel,
        )
      }

    val taskDenom = completedTasks.size + overdueTasks.size
    val dailyPossible = dailySummary.size * 7
    val completionRate = when {
      taskDenom > 0 -> kotlin.math.round((completedTasks.size.toDouble() / taskDenom.toDouble()) * 100.0).toInt()
      dailyPossible > 0 -> kotlin.math.round((dailyCheckInsCount.toDouble() / dailyPossible.toDouble()) * 100.0).toInt()
      else -> 0
    }.coerceIn(0, 100)

    val hasMeaningfulData =
      completedTasks.isNotEmpty() ||
        overdueTasks.isNotEmpty() ||
        dailyCheckInsCount > 0 ||
        dailySummary.any { it.notes.isNotEmpty() } ||
        weekBlocks.isNotEmpty() ||
        weekReflections.isNotEmpty()

    val snapshot = WeeklyProgressSnapshot(
      id = "week_${weekStartKey}_${weekEndKey}",
      userId = userId,
      weekStartKey = weekStartKey,
      weekEndKey = weekEndKey,
      createdAtMillis = nowMillis,
      completionRate = completionRate,
      stats = WeeklySnapshotStats(
        completedTasksCount = completedTasks.size,
        overdueTasksCount = overdueTasks.size,
        dailyTasksCount = dailySummary.size,
        dailyCheckInsCount = dailyCheckInsCount,
        blocksTotalCount = weekBlocks.size,
        blocksCompletedCount = blocksCompletedCount,
        focusedMinutes = focusedMinutes,
        reflectionsCount = weekReflections.size,
      ),
      completedTasks = completedTasks,
      overdueTasks = overdueTasks,
      dailySummary = dailySummary,
      timeBlocks = weekBlocks,
      reflections = weekReflections,
    )

    return BuildWeeklySnapshotResult(
      snapshot = snapshot,
      archivedTaskIds = archivedTaskIds,
      hasMeaningfulData = hasMeaningfulData,
    )
  }

  fun formatWeeklySnapshotMarkdown(snapshot: WeeklyProgressSnapshot): String {
    val lines = mutableListOf(
      "# Weekly Progress (${formatWeekRangeLabel(snapshot.weekStartKey, snapshot.weekEndKey)})",
      "",
      "- Completion Rate: ${snapshot.completionRate}%",
      "- Completed Tasks: ${snapshot.stats.completedTasksCount}",
      "- Overdue Tasks Archived: ${snapshot.stats.overdueTasksCount}",
      "- Daily Check-ins: ${snapshot.stats.dailyCheckInsCount} (${snapshot.stats.dailyTasksCount} routines)",
      "- Time Blocks: ${snapshot.stats.blocksCompletedCount}/${snapshot.stats.blocksTotalCount} (${com.example.data.model.TimeBlockDuration.formatMinutes(snapshot.stats.focusedMinutes.coerceAtLeast(0))})",
      "- Reflections: ${snapshot.stats.reflectionsCount}",
      "",
    )

    if (snapshot.completedTasks.isNotEmpty()) {
      lines.add("## Completed Tasks")
      for (t in snapshot.completedTasks) {
        lines.add("- [x] ${t.title} (${t.priority} · ${t.category})")
      }
      lines.add("")
    }

    if (snapshot.overdueTasks.isNotEmpty()) {
      lines.add("## Overdue Tasks")
      for (t in snapshot.overdueTasks) {
        lines.add("- [ ] ${t.title} (${t.priority} · ${t.category})")
      }
      lines.add("")
    }

    if (snapshot.dailySummary.isNotEmpty()) {
      lines.add("## Daily Habits")
      for (d in snapshot.dailySummary) {
        lines.add("- ${d.title}: ${d.daysCompleted}/7 days (streak: ${d.streak}d)")
        for (n in d.notes) {
          lines.add("  - ${n.dayKey}: ${n.note}")
        }
      }
      lines.add("")
    }

    if (snapshot.timeBlocks.isNotEmpty()) {
      lines.add("## Time Blocks")
      for (b in snapshot.timeBlocks) {
        val box = if (b.completed) "[x]" else "[ ]"
        val range = TimeBlockFormatters.formatRange(b.startMinuteOfDay, b.durationMinutes)
        lines.add("- $box ${b.dayKey} $range — ${b.title}")
      }
      lines.add("")
    }

    if (snapshot.reflections.isNotEmpty()) {
      lines.add("## Reflections")
      for (r in snapshot.reflections) {
        lines.add("- ${r.dayKey}: ${r.title} (${r.resolvedMoodLabel}, Energy ${r.energyLevel}/5)")
      }
      lines.add("")
    }

    return lines.joinToString("\n").trim()
  }
}
