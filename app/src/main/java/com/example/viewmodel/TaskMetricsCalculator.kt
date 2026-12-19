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

  fun isOverdue(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (task.completed) return false
    val due = task.dueAtMillis ?: return false
    return due < nowMillis
  }

  fun isTaskToday(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (task.completed) return false
    if (isOverdue(task, nowMillis)) return false
    if (task.dailyReminderEnabled || task.dailyReminderRandomEnabled) return true
    val due = task.dueAtMillis ?: return true
    return due <= endOfDayMillis(nowMillis)
  }

  fun isUpcoming(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (task.completed) return false
    if (isOverdue(task, nowMillis)) return false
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

    // Today pool separates overdue from active today (matches web commit 6094706)
    val overdueTasks = activeTasks.filter { isOverdue(it, nowMillis) }
    val activeTodayTasks = activeTasks.filter { isTaskToday(it, nowMillis) }
    val upcomingTasks = activeTasks.filter { !isOverdue(it, nowMillis) && !isTaskToday(it, nowMillis) && isUpcoming(it, nowMillis) }
    val completedToday = completedTasks.filter { task ->
      val doneAt = task.completedAtMillis ?: task.updatedAt?.seconds?.times(1000L)
      val wasDueToday = task.dueAtMillis != null && task.dueAtMillis in todayStart..todayEnd
      wasDueToday || (doneAt != null && doneAt in todayStart..todayEnd)
    }

    val todayPool = (activeTodayTasks + completedToday).distinctBy { it.id }
    val todayCompleted = completedToday.distinctBy { it.id }.size

    val overdueCount = overdueTasks.size
    val highActive = activeTasks.count { it.priorityTier == TaskPriority.HIGH }
    val medActive = activeTasks.count { it.priorityTier == TaskPriority.MEDIUM }
    val lowActive = activeTasks.count { it.priorityTier == TaskPriority.LOW }
    val highToday = activeTodayTasks.count { it.priorityTier == TaskPriority.HIGH }
    val medToday = activeTodayTasks.count { it.priorityTier == TaskPriority.MEDIUM }
    val lowToday = activeTodayTasks.count { it.priorityTier == TaskPriority.LOW }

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
      activeTodayCount = activeTodayTasks.size,
      upcomingCount = upcomingTasks.size,
      completedTotal = completedTasks.size,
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
  ): List<TaskItem> {
    val trimmedQuery = searchQuery.trim()
    val todayEnd = endOfDayMillis(nowMillis)
    val todayStart = startOfDayMillis(nowMillis)

    val scoped = tasks.filter { task ->
      val matchesScope = when (scope) {
        TaskFilterScope.TODAY -> isTaskToday(task, nowMillis)
        TaskFilterScope.UPCOMING -> isUpcoming(task, nowMillis)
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
}
