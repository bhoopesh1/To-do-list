package com.example.viewmodel

import androidx.compose.runtime.Immutable
import com.example.data.model.DailyTaskLogEntry
import com.example.data.model.JournalEntryItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class TaskJournalProgressMetrics(
  val taskId: String,
  val subtaskId: String? = null,
  val isCompleted: Boolean = false,
  val doneSteps: Int = 0,
  val totalSteps: Int = 0,
  val scheduledMinutes: Int = 0,
  val completedMinutes: Int = 0,
  val logCount: Int = 0,
  val childLogCount: Int = 0,
  val latestProgressPercent: Int? = null,
  val progressPercent: Int = 0,
)

enum class TaskJournalTimelineEventKind {
  JOURNAL,
  SUBTASK_JOURNAL,
  COMPLETED,
}

@Immutable
data class TaskJournalTimelineEvent(
  val id: String,
  val kind: TaskJournalTimelineEventKind,
  val dayKey: String,
  val timestampMillis: Long,
  val title: String,
  val subtitle: String? = null,
  val subtaskLabel: String? = null,
  val progressPercent: Int? = null,
  val journalEntry: JournalEntryItem? = null,
)

enum class TaskCalendarColorState {
  OVERDUE,
  ACTIVE,
  UPCOMING,
  DAILY,
  NEUTRAL,
}

@Immutable
data class TaskCalendarCell(
  val dayKey: String,
  val dayNumber: Int,
  val inCurrentMonth: Boolean,
  val isToday: Boolean,
  val isSelected: Boolean,
  val colorState: TaskCalendarColorState,
  val isCompleted: Boolean,
  val isCreationDay: Boolean,
  val isDueDay: Boolean,
  val logCount: Int,
  val hasNote: Boolean,
  val blockMinutes: Int,
  val accessibilityLabel: String,
)

@Immutable
data class TaskCalendarMonthData(
  val monthAnchorKey: String,
  val monthLabel: String,
  val year: Int,
  val monthIndex: Int,
  val isDaily: Boolean,
  val isOverdue: Boolean,
  val isCompleted: Boolean,
  val creationDayKey: String,
  val dueDayKey: String?,
  val completedDayKey: String?,
  val streak: Int,
  val monthCompletedCount: Int,
  val monthDaysElapsed: Int,
  val monthTotalDays: Int,
  val monthLoggedDaysCount: Int,
  val overdueDaysCount: Int,
  val daysUntilDue: Int?,
  val daysSinceCreation: Int,
  val cells: List<TaskCalendarCell>,
)

/**
 * Pure JVM calculators for Task & Subtask Progress Journals and the color-coded
 * per-task progress calendar (parity with desktop commits ca63e9a & 30a5e96).
 */
object TaskProgressJournalCalculator {

  fun getTaskJournalLogCount(
    journalEntries: List<JournalEntryItem>,
    taskId: String,
    subtaskId: String? = null,
  ): Int {
    var count = 0
    for (entry in journalEntries) {
      if (entry.taskId != taskId) continue
      if (!subtaskId.isNullOrBlank()) {
        if (entry.subtaskId == subtaskId) count += 1
      } else if (entry.subtaskId.isNullOrBlank()) {
        count += 1
      }
    }
    return count
  }

  fun computeTaskJournalProgress(
    task: TaskItem,
    subtask: SubtaskItem?,
    blocks: List<TimeBlockItem>,
    journalEntries: List<JournalEntryItem>,
    nowMillis: Long = System.currentTimeMillis(),
    targetDayKey: String? = null,
  ): TaskJournalProgressMetrics {
    val todayKey = targetDayKey?.takeIf { it.isNotBlank() } ?: TimeBlockFormatters.dayKeyForMillis(nowMillis)
    val daily = task.isGeneral

    val isCompleted: Boolean
    val doneSteps: Int
    val totalSteps: Int
    var progressPercent = 0

    if (subtask != null) {
      isCompleted = if (daily) {
        TaskMetricsCalculator.isSubtaskCompletedForDay(task, subtask, todayKey)
      } else {
        subtask.completed
      }
      val (done, total) = TaskMetricsCalculator.getSubtaskChildProgress(
        subtask = subtask,
        parentTask = if (daily) task else null,
        dayKey = todayKey,
      )
      doneSteps = done
      totalSteps = total
      progressPercent = when {
        isCompleted -> 100
        totalSteps > 0 -> ((doneSteps.toDouble() / totalSteps.toDouble()) * 100.0).roundToInt()
        else -> 0
      }
    } else {
      isCompleted = TaskMetricsCalculator.isTaskCompletedForDay(task, todayKey)
      val subs = task.subtasks
      totalSteps = subs.size
      var doneCount = 0
      var fracSum = 0.0
      for (sub in subs) {
        val sDone = if (daily) {
          TaskMetricsCalculator.isSubtaskCompletedForDay(task, sub, todayKey)
        } else {
          sub.completed
        }
        if (sDone) {
          doneCount += 1
          fracSum += 1.0
        } else {
          val (cDone, cTotal) = TaskMetricsCalculator.getSubtaskChildProgress(
            subtask = sub,
            parentTask = if (daily) task else null,
            dayKey = todayKey,
          )
          if (cTotal > 0) {
            fracSum += cDone.toDouble() / cTotal.toDouble()
          }
        }
      }
      doneSteps = doneCount
      progressPercent = when {
        isCompleted -> 100
        totalSteps > 0 -> ((fracSum / totalSteps.toDouble()) * 100.0).roundToInt()
        else -> 0
      }
    }

    var scheduledMinutes = 0
    var completedMinutes = 0
    for (block in blocks) {
      if (block.linkedTaskId != task.id) continue
      if (subtask != null && block.linkedSubtaskId != subtask.id) continue
      val dur = max(TimeBlockItem.MIN_DURATION_MINUTES, block.durationMinutes)
      scheduledMinutes += dur
      if (block.completed) completedMinutes += dur
    }

    val matchingLogs = journalEntries
      .filter { entry ->
        if (entry.taskId != task.id) return@filter false
        if (subtask != null) entry.subtaskId == subtask.id else entry.subtaskId.isNullOrBlank()
      }
      .sortedWith(
        compareByDescending<JournalEntryItem> { it.dayKey }
          .thenByDescending { it.createdAt?.toDate()?.time ?: 0L },
      )

    val childLogCount = if (subtask != null) {
      0
    } else {
      journalEntries.count { it.taskId == task.id && !it.subtaskId.isNullOrBlank() }
    }

    val latestLoggedPct = matchingLogs.firstOrNull { it.progressPercent != null }?.progressPercent
    if (!isCompleted && totalSteps == 0 && latestLoggedPct != null) {
      progressPercent = latestLoggedPct.coerceIn(0, 100)
    }

    return TaskJournalProgressMetrics(
      taskId = task.id,
      subtaskId = subtask?.id,
      isCompleted = isCompleted,
      doneSteps = doneSteps,
      totalSteps = totalSteps,
      scheduledMinutes = scheduledMinutes,
      completedMinutes = completedMinutes,
      logCount = matchingLogs.size,
      childLogCount = childLogCount,
      latestProgressPercent = latestLoggedPct,
      progressPercent = progressPercent.coerceIn(0, 100),
    )
  }

  fun buildTaskJournalTimeline(
    task: TaskItem,
    subtask: SubtaskItem?,
    journalEntries: List<JournalEntryItem>,
  ): List<TaskJournalTimelineEvent> {
    val events = mutableListOf<TaskJournalTimelineEvent>()
    val subtaskById = task.subtasks.associateBy { it.id }

    for (entry in journalEntries) {
      if (entry.taskId != task.id) continue
      val isDirectSubtask = !entry.subtaskId.isNullOrBlank()
      if (subtask != null && entry.subtaskId != subtask.id) continue

      val ts = entry.createdAt?.toDate()?.time
        ?: entry.updatedAt?.toDate()?.time
        ?: dayKeyToEpochMillisUtc(entry.dayKey)
      val linkedSub = entry.subtaskId?.let { subtaskById[it] }
      events += TaskJournalTimelineEvent(
        id = "tj_${entry.id}",
        kind = if (subtask == null && isDirectSubtask) {
          TaskJournalTimelineEventKind.SUBTASK_JOURNAL
        } else {
          TaskJournalTimelineEventKind.JOURNAL
        },
        dayKey = entry.dayKey,
        timestampMillis = ts,
        title = entry.title,
        subtitle = entry.content.trim().takeIf { it.isNotEmpty() },
        subtaskLabel = if (subtask == null && isDirectSubtask) linkedSub?.title ?: "Subtask" else null,
        progressPercent = entry.progressPercent,
        journalEntry = entry,
      )
    }

    if (subtask != null && subtask.completed && subtask.completedAtMillis != null && subtask.completedAtMillis > 0L) {
      events += TaskJournalTimelineEvent(
        id = "tdone_sub_${subtask.id}",
        kind = TaskJournalTimelineEventKind.COMPLETED,
        dayKey = TimeBlockFormatters.dayKeyForMillis(subtask.completedAtMillis),
        timestampMillis = subtask.completedAtMillis,
        title = "Completed subtask: ${subtask.title}",
        progressPercent = 100,
      )
    } else if (subtask == null && task.completed && task.completedAtMillis != null && task.completedAtMillis > 0L) {
      events += TaskJournalTimelineEvent(
        id = "tdone_${task.id}",
        kind = TaskJournalTimelineEventKind.COMPLETED,
        dayKey = TimeBlockFormatters.dayKeyForMillis(task.completedAtMillis),
        timestampMillis = task.completedAtMillis,
        title = "Completed task: ${task.title}",
        progressPercent = 100,
      )
    }

    return events.sortedWith(
      compareByDescending<TaskJournalTimelineEvent> { it.dayKey }
        .thenByDescending { it.timestampMillis },
    )
  }

  fun diffDaysBetweenKeys(fromDayKey: String, toDayKey: String): Int {
    val from = TimeBlockFormatters.parseDayKey(fromDayKey) ?: return 0
    val to = TimeBlockFormatters.parseDayKey(toDayKey) ?: return 0
    val fromUtc = utcMidnightMillis(from.first, from.second, from.third)
    val toUtc = utcMidnightMillis(to.first, to.second, to.third)
    return ((toUtc - fromUtc) / 86_400_000L).toInt()
  }

  fun getTaskCreationDayKey(task: TaskItem, fallbackDayKey: String): String {
    val millis = task.createdAt?.toDate()?.time
    if (millis != null && millis > 0L) {
      return TimeBlockFormatters.dayKeyForMillis(millis)
    }
    return fallbackDayKey
  }

  fun shiftMonthKey(dayKey: String, monthDelta: Int): String {
    val parsed = TimeBlockFormatters.parseDayKey(dayKey)
    val cal = Calendar.getInstance().apply {
      if (parsed != null) {
        set(parsed.first, parsed.second, 1, 12, 0, 0)
      } else {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 12)
      }
      set(Calendar.MILLISECOND, 0)
      add(Calendar.MONTH, monthDelta)
    }
    return TimeBlockFormatters.dayKeyForMillis(cal.timeInMillis)
  }

  fun formatShortDayChipLabel(dayKey: String): String {
    val parsed = TimeBlockFormatters.parseDayKey(dayKey) ?: return dayKey
    val cal = Calendar.getInstance().apply {
      set(parsed.first, parsed.second, parsed.third, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return SimpleDateFormat("EEE, MMM d", Locale.US).format(cal.time)
  }

  fun buildTaskCalendarMonthData(
    task: TaskItem,
    subtask: SubtaskItem?,
    blocks: List<TimeBlockItem>,
    journalEntries: List<JournalEntryItem>,
    monthAnchorKey: String,
    selectedDayKey: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): TaskCalendarMonthData {
    val todayKey = TimeBlockFormatters.dayKeyForMillis(nowMillis)
    val isDaily = task.isGeneral

    val anchorParsed = TimeBlockFormatters.parseDayKey(monthAnchorKey)
      ?: TimeBlockFormatters.parseDayKey(todayKey)
    val anchorCal = Calendar.getInstance().apply {
      if (anchorParsed != null) {
        set(anchorParsed.first, anchorParsed.second, 1, 12, 0, 0)
      } else {
        timeInMillis = nowMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 12)
      }
      set(Calendar.MILLISECOND, 0)
    }
    val year = anchorCal.get(Calendar.YEAR)
    val monthIndex = anchorCal.get(Calendar.MONTH)
    val monthTotalDays = anchorCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.US).format(anchorCal.time)
    val normalizedMonthAnchor = TimeBlockFormatters.dayKeyForMillis(anchorCal.timeInMillis)

    // Log counts per day for this exact task (or subtask)
    val logsByDay = HashMap<String, Int>()
    for (entry in journalEntries) {
      if (entry.taskId != task.id) continue
      if (subtask != null) {
        if (entry.subtaskId != subtask.id) continue
      } else if (!entry.subtaskId.isNullOrBlank()) {
        continue
      }
      logsByDay[entry.dayKey] = (logsByDay[entry.dayKey] ?: 0) + 1
    }

    // Time-block minutes per day for this task (or subtask)
    val blockMinsByDay = HashMap<String, Int>()
    for (block in blocks) {
      if (block.linkedTaskId != task.id) continue
      if (subtask != null && block.linkedSubtaskId != subtask.id) continue
      val dur = max(TimeBlockItem.MIN_DURATION_MINUTES, block.durationMinutes)
      blockMinsByDay[block.dayKey] = (blockMinsByDay[block.dayKey] ?: 0) + dur
    }

    val dailyLogByDay = HashMap<String, DailyTaskLogEntry>()
    for (lg in task.dailyLogs) {
      dailyLogByDay[lg.dayKey] = lg
    }

    val targetDueMillis = if (subtask != null) subtask.dueAtMillis else task.dueAtMillis
    val targetCompleted = if (subtask != null) subtask.completed else task.completed
    val targetCompletedMillis = if (subtask != null) subtask.completedAtMillis else task.completedAtMillis

    val creationDayKey = getTaskCreationDayKey(task, todayKey)
    val dueDayKey = targetDueMillis?.let { TimeBlockFormatters.dayKeyForMillis(it) }
    val completedDayKey = when {
      !isDaily && targetCompleted && targetCompletedMillis != null ->
        TimeBlockFormatters.dayKeyForMillis(targetCompletedMillis)
      !isDaily && targetCompleted -> dueDayKey ?: todayKey
      else -> null
    }

    val isOverdue = !isDaily && !targetCompleted && targetDueMillis != null && targetDueMillis < nowMillis
    val overdueDaysCount = if (isOverdue && dueDayKey != null) {
      max(1, diffDaysBetweenKeys(dueDayKey, todayKey).coerceAtLeast(1))
    } else 0
    val daysUntilDue = if (!isDaily && dueDayKey != null && !targetCompleted) {
      diffDaysBetweenKeys(todayKey, dueDayKey)
    } else null
    val daysSinceCreation = max(1, diffDaysBetweenKeys(creationDayKey, todayKey) + 1)
    val streak = if (isDaily) TaskMetricsCalculator.computeGeneralTaskStreak(task, todayKey) else 0

    // Sunday-start grid (Calendar.SUNDAY == 1 -> 0)
    val startDow = anchorCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val totalGridCells = if (startDow + monthTotalDays > 35) 42 else 35

    val overdueRangeStart = if (isOverdue && dueDayKey != null) {
      if (creationDayKey <= dueDayKey) creationDayKey else dueDayKey
    } else null

    var monthCompletedCount = 0
    var monthDaysElapsed = 0
    var monthLoggedDaysCount = 0

    val readableFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US)
    val cells = ArrayList<TaskCalendarCell>(totalGridCells)

    for (i in 0 until totalGridCells) {
      val cellCal = Calendar.getInstance().apply {
        set(year, monthIndex, 1, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_MONTH, i - startDow)
      }
      val dayKey = TimeBlockFormatters.dayKeyForMillis(cellCal.timeInMillis)
      val inCurrentMonth = cellCal.get(Calendar.MONTH) == monthIndex
      val isToday = dayKey == todayKey
      val isSelected = dayKey == selectedDayKey
      val dailyLog = dailyLogByDay[dayKey]
      val logCount = logsByDay[dayKey] ?: 0
      val hasNote = isDaily && !dailyLog?.note.isNullOrBlank()
      val blockMinutes = blockMinsByDay[dayKey] ?: 0

      val isCompleted = if (isDaily) {
        if (subtask != null) {
          TaskMetricsCalculator.isSubtaskCompletedForDay(task, subtask, dayKey)
        } else {
          dailyLog?.completed == true
        }
      } else {
        targetCompleted && completedDayKey == dayKey
      }

      if (inCurrentMonth) {
        if (isCompleted) monthCompletedCount += 1
        if (dayKey <= todayKey) monthDaysElapsed += 1
        if (logCount > 0 || hasNote) monthLoggedDaysCount += 1
      }

      val colorState = when {
        isDaily -> TaskCalendarColorState.DAILY
        isOverdue && dueDayKey != null && overdueRangeStart != null &&
          dayKey >= overdueRangeStart && dayKey <= dueDayKey -> TaskCalendarColorState.OVERDUE
        !targetCompleted && dueDayKey != null -> {
          val rangeStart = if (creationDayKey <= dueDayKey) creationDayKey else dueDayKey
          when {
            dayKey > todayKey && dayKey <= dueDayKey -> TaskCalendarColorState.UPCOMING
            creationDayKey > todayKey && dayKey >= rangeStart && dayKey <= dueDayKey ->
              TaskCalendarColorState.UPCOMING
            dayKey >= creationDayKey && dayKey <= todayKey -> TaskCalendarColorState.ACTIVE
            else -> TaskCalendarColorState.NEUTRAL
          }
        }
        !targetCompleted -> when {
          dayKey >= creationDayKey && dayKey <= todayKey -> TaskCalendarColorState.ACTIVE
          creationDayKey > todayKey && dayKey == creationDayKey -> TaskCalendarColorState.UPCOMING
          else -> TaskCalendarColorState.NEUTRAL
        }
        completedDayKey != null -> {
          val doneStart = if (creationDayKey <= completedDayKey) creationDayKey else completedDayKey
          if (dayKey >= doneStart && dayKey <= completedDayKey) TaskCalendarColorState.ACTIVE
          else TaskCalendarColorState.NEUTRAL
        }
        else -> TaskCalendarColorState.NEUTRAL
      }

      val parts = mutableListOf<String>()
      if (isSelected) parts += "Selected day"
      if (isToday) parts += "Today"
      when (colorState) {
        TaskCalendarColorState.OVERDUE -> parts += "Overdue window"
        TaskCalendarColorState.UPCOMING -> parts += "Upcoming"
        TaskCalendarColorState.ACTIVE -> parts += "Active"
        TaskCalendarColorState.DAILY -> parts += "Daily"
        TaskCalendarColorState.NEUTRAL -> Unit
      }
      if (isCompleted) parts += "Completed"
      if (logCount > 0) parts += "$logCount journal ${if (logCount == 1) "log" else "logs"}"
      if (hasNote) parts += "Has note"
      if (blockMinutes > 0) parts += "${blockMinutes}m focused"

      val readable = readableFmt.format(cellCal.time)
      val a11y = if (parts.isEmpty()) readable else "$readable — ${parts.joinToString(", ")}"

      cells += TaskCalendarCell(
        dayKey = dayKey,
        dayNumber = cellCal.get(Calendar.DAY_OF_MONTH),
        inCurrentMonth = inCurrentMonth,
        isToday = isToday,
        isSelected = isSelected,
        colorState = colorState,
        isCompleted = isCompleted,
        isCreationDay = dayKey == creationDayKey,
        isDueDay = dueDayKey == dayKey,
        logCount = logCount,
        hasNote = hasNote,
        blockMinutes = blockMinutes,
        accessibilityLabel = a11y,
      )
    }

    return TaskCalendarMonthData(
      monthAnchorKey = normalizedMonthAnchor,
      monthLabel = monthLabel,
      year = year,
      monthIndex = monthIndex,
      isDaily = isDaily,
      isOverdue = isOverdue,
      isCompleted = targetCompleted,
      creationDayKey = creationDayKey,
      dueDayKey = dueDayKey,
      completedDayKey = completedDayKey,
      streak = streak,
      monthCompletedCount = monthCompletedCount,
      monthDaysElapsed = monthDaysElapsed,
      monthTotalDays = monthTotalDays,
      monthLoggedDaysCount = monthLoggedDaysCount,
      overdueDaysCount = overdueDaysCount,
      daysUntilDue = daysUntilDue,
      daysSinceCreation = daysSinceCreation,
      cells = cells,
    )
  }

  private fun utcMidnightMillis(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      set(year, monthZeroBased, dayOfMonth, 0, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  private fun dayKeyToEpochMillisUtc(dayKey: String): Long {
    val p = TimeBlockFormatters.parseDayKey(dayKey) ?: return 0L
    return utcMidnightMillis(p.first, p.second, p.third)
  }
}
