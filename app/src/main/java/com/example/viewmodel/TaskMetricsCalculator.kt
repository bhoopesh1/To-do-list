package com.example.viewmodel

import com.example.data.model.DailyCompletionPoint
import com.example.data.model.DashboardMetrics
import com.example.data.model.TaskFilterScope
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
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

  fun isToday(millis: Long?, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (millis == null) return false
    val start = startOfDayMillis(nowMillis)
    val end = endOfDayMillis(nowMillis)
    return millis in start..end
  }

  fun isOverdue(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (task.completed) return false
    val due = task.dueAtMillis ?: return false
    return due < nowMillis
  }

  fun isUpcoming(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (task.completed) return false
    val due = task.dueAtMillis ?: return false
    return due > endOfDayMillis(nowMillis)
  }

  fun computeDashboardMetrics(
    tasks: List<TaskItem>,
    nowMillis: Long = System.currentTimeMillis(),
  ): DashboardMetrics {
    val todayStart = startOfDayMillis(nowMillis)
    val todayEnd = endOfDayMillis(nowMillis)

    val activeTasks = tasks.filter { !it.completed }
    val completedTasks = tasks.filter { it.completed }

    // Today scope includes tasks due today + active daily-reminder tasks + unscheduled active tasks + tasks completed today
    val dueToday = tasks.filter { it.dueAtMillis != null && it.dueAtMillis in todayStart..todayEnd }
    val activeDaily = activeTasks.filter { it.dailyReminderEnabled }
    val unscheduledActive = activeTasks.filter { it.dueAtMillis == null }
    val completedTodayWithoutDueToday = completedTasks.filter { task ->
      val doneAt = task.completedAtMillis ?: return@filter false
      val wasDueToday = task.dueAtMillis != null && task.dueAtMillis in todayStart..todayEnd
      !wasDueToday && doneAt in todayStart..todayEnd
    }

    val todayPool = (dueToday + activeDaily + unscheduledActive + completedTodayWithoutDueToday).distinctBy { it.id }
    val todayCompleted = todayPool.count { it.completed }

    val overdueCount = activeTasks.count { isOverdue(it, nowMillis) }
    val highActive = activeTasks.count { it.priorityTier == TaskPriority.HIGH }
    val medActive = activeTasks.count { it.priorityTier == TaskPriority.MEDIUM }
    val lowActive = activeTasks.count { it.priorityTier == TaskPriority.LOW }

    // Build 7-day completion trend ending today using reused ThreadLocal Calendar instances
    val dayFormat = dayShortFormat.get() ?: SimpleDateFormat("EEE", Locale.getDefault())
    val dayCal = reusableCalendar.get() ?: Calendar.getInstance()
    val endCal = secondaryCalendar.get() ?: Calendar.getInstance()
    val weeklySeries = (6 downTo 0).map { daysAgo ->
      dayCal.timeInMillis = todayStart
      dayCal.add(Calendar.DAY_OF_YEAR, -daysAgo)
      val dayStart = dayCal.timeInMillis
      endCal.timeInMillis = dayStart
      endCal.set(Calendar.HOUR_OF_DAY, 23)
      endCal.set(Calendar.MINUTE, 59)
      endCal.set(Calendar.SECOND, 59)
      endCal.set(Calendar.MILLISECOND, 999)
      val dayEnd = endCal.timeInMillis
      val count = completedTasks.count { task ->
        val completedAt = task.completedAtMillis ?: task.updatedAt?.seconds?.times(1000L)
        completedAt != null && completedAt in dayStart..dayEnd
      }
      DailyCompletionPoint(
        dayLabel = dayFormat.format(Date(dayStart)).take(2),
        completedCount = count,
        isToday = daysAgo == 0,
      )
    }

    // Top Focus tasks: overdue or due today or high priority, sorted in a single pass
    val focusTasks = activeTasks
      .sortedWith(
        compareBy<TaskItem>(
          { if (it.dueAtMillis != null && (it.dueAtMillis < nowMillis || it.dueAtMillis in todayStart..todayEnd)) 0 else 1 },
          { it.priorityTier.sortRank },
          { it.dueAtMillis ?: Long.MAX_VALUE },
          { -(it.createdAt?.seconds ?: 0L) },
        )
      )
      .take(4)

    return DashboardMetrics(
      todayTotal = todayPool.size,
      todayCompleted = todayCompleted,
      activeTotal = activeTasks.size,
      completedTotal = completedTasks.size,
      overdueCount = overdueCount,
      highPriorityActive = highActive,
      mediumPriorityActive = medActive,
      lowPriorityActive = lowActive,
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
  ): List<TaskItem> {
    val trimmedQuery = searchQuery.trim()
    val todayEnd = endOfDayMillis(nowMillis)
    val todayStart = startOfDayMillis(nowMillis)

    val scoped = tasks.filter { task ->
      val matchesScope = when (scope) {
        TaskFilterScope.TODAY -> !task.completed && (
          task.dailyReminderEnabled ||
            task.dueAtMillis == null ||
            task.dueAtMillis in todayStart..todayEnd ||
            task.dueAtMillis < nowMillis
          )
        TaskFilterScope.UPCOMING -> !task.completed && (task.dueAtMillis ?: 0L) > todayEnd
        TaskFilterScope.OVERDUE -> isOverdue(task, nowMillis)
        TaskFilterScope.COMPLETED -> task.completed
        TaskFilterScope.ALL -> true
      }

      val matchesPriority = selectedPriority == null || task.priorityTier == selectedPriority
      val matchesCategory = selectedCategory.isNullOrBlank() ||
        task.category.equals(selectedCategory, ignoreCase = true)
      val matchesAim = selectedAimId.isNullOrBlank() || task.aimId == selectedAimId
      val matchesSearch = trimmedQuery.isEmpty() ||
        task.title.contains(trimmedQuery, ignoreCase = true) ||
        task.notes.contains(trimmedQuery, ignoreCase = true) ||
        task.category.contains(trimmedQuery, ignoreCase = true) ||
        task.subtasks.any { it.title.contains(trimmedQuery, ignoreCase = true) }

      matchesScope && matchesPriority && matchesCategory && matchesAim && matchesSearch
    }

    return sortTasks(scoped)
  }

  fun computeScopeCounts(
    tasks: List<TaskItem>,
    nowMillis: Long = System.currentTimeMillis(),
  ): Map<TaskFilterScope, Int> {
    if (tasks.isEmpty()) return emptyMap()
    val todayEnd = endOfDayMillis(nowMillis)
    val todayStart = startOfDayMillis(nowMillis)

    var todayCount = 0
    var upcomingCount = 0
    var overdueCount = 0
    var completedCount = 0

    tasks.forEach { task ->
      if (task.completed) {
        completedCount++
      } else {
        val due = task.dueAtMillis
        if (task.dailyReminderEnabled || due == null || due in todayStart..todayEnd || due < nowMillis) {
          todayCount++
        }
        if (due != null && due > todayEnd) {
          upcomingCount++
        }
        if (due != null && due < nowMillis) {
          overdueCount++
        }
      }
    }

    return mapOf(
      TaskFilterScope.TODAY to todayCount,
      TaskFilterScope.UPCOMING to upcomingCount,
      TaskFilterScope.OVERDUE to overdueCount,
      TaskFilterScope.ALL to tasks.size,
      TaskFilterScope.COMPLETED to completedCount,
    )
  }

  fun sortTasks(tasks: List<TaskItem>): List<TaskItem> {
    if (tasks.size <= 1) return tasks
    return tasks.sortedWith(
      compareBy<TaskItem>(
        { if (it.completed) 1 else 0 },
        { it.priorityTier.sortRank },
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
}
