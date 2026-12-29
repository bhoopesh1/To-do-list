package com.example.viewmodel

import androidx.compose.runtime.Immutable
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.data.model.DailyTaskLogEntry
import com.example.data.model.JournalEntryItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockItem
import com.example.data.model.TimeBlockFormatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

enum class AimTimelineEventKind {
  JOURNAL,
  MILESTONE_JOURNAL,
  TASK_JOURNAL,
  MILESTONE_DONE,
  AIM_ACHIEVED,
}

@Immutable
data class AimTimelineEvent(
  val id: String,
  val kind: AimTimelineEventKind,
  val dayKey: String,
  val timestampMillis: Long,
  val title: String,
  val subtitle: String? = null,
  val contextLabel: String? = null,
  val progressPercent: Int? = null,
  val journalEntry: JournalEntryItem? = null,
)

@Immutable
data class JournalAllotmentCell(
  val dayKey: String,
  val dayNumber: Int,
  val inCurrentMonth: Boolean,
  val isToday: Boolean,
  val isSelected: Boolean,
  val reflectionsCount: Int,
  val taskLogsCount: Int,
  val dailyDoneCount: Int,
  val dailyTotalCount: Int,
  val dailyNotesCount: Int,
  val blocksCount: Int,
  val blocksDoneCount: Int,
  val blockMinutes: Int,
  val totalActivity: Int,
  val accessibilityLabel: String,
)

@Immutable
data class JournalAllotmentMonthData(
  val monthAnchorKey: String,
  val monthLabel: String,
  val monthReflectionsCount: Int,
  val monthDailyCheckInsCount: Int,
  val monthTaskLogsCount: Int,
  val monthBlocksCount: Int,
  val monthBlockMinutes: Int,
  val cells: List<JournalAllotmentCell>,
)

@Immutable
data class CompletedSubtaskForDay(
  val key: String,
  val parentTask: TaskItem,
  val subtask: SubtaskItem,
  val isDaily: Boolean,
  val completedAtMillis: Long? = null,
)

@Immutable
data class DailyCheckInForDay(
  val task: TaskItem,
  val note: String,
  val updatedAtMillis: Long? = null,
)

@Immutable
data class CompletedDayBreakdown(
  val dayKey: String,
  val completedTasks: List<TaskItem>,
  val dailyCheckIns: List<DailyCheckInForDay>,
  val completedSubtasks: List<CompletedSubtaskForDay>,
) {
  val totalCount: Int
    get() = completedTasks.size + dailyCheckIns.size + completedSubtasks.size
}

@Immutable
data class DayJournalAimLogItem(
  val entry: JournalEntryItem,
  val aim: AimItem?,
  val milestone: AimMilestoneItem?,
)

@Immutable
data class DayJournalTaskLogItem(
  val entry: JournalEntryItem,
  val task: TaskItem?,
  val aim: AimItem?,
)

@Immutable
data class DayJournalSubtaskLogItem(
  val entry: JournalEntryItem,
  val task: TaskItem?,
  val subtask: SubtaskItem?,
  val aim: AimItem?,
)

@Immutable
data class DayJournalDailyTaskItem(
  val task: TaskItem,
  val log: DailyTaskLogEntry?,
  val completed: Boolean,
  val note: String,
  val streak: Int,
  val subtaskDoneCount: Int,
  val subtaskTotalCount: Int,
)

@Immutable
data class DayJournalSnapshot(
  val dayKey: String,
  val mainReflections: List<JournalEntryItem>,
  val aimAndMilestoneLogs: List<DayJournalAimLogItem>,
  val taskLogs: List<DayJournalTaskLogItem>,
  val subtaskLogs: List<DayJournalSubtaskLogItem>,
  val dailyTasks: List<DayJournalDailyTaskItem>,
  val dailyDoneCount: Int,
  val dailyTotalCount: Int,
) {
  val totalEntriesCount: Int
    get() = mainReflections.size + aimAndMilestoneLogs.size + taskLogs.size + subtaskLogs.size
}

/**
 * Pure JVM calculators for Aim timelines, entity progress calendars, Journal
 * allotment heatmap, and completed-items-per-day breakdowns (desktop 9437f9d & d247e40).
 */
object AimAndCalendarCalculators {

  fun buildAimTimeline(
    aim: AimItem,
    tasks: List<TaskItem>,
    journalEntries: List<JournalEntryItem>,
  ): List<AimTimelineEvent> {
    val events = mutableListOf<AimTimelineEvent>()
    val milestoneById = aim.milestones.associateBy { it.id }
    val aimTaskIds = tasks.filter { it.aimId == aim.id }.mapTo(HashSet()) { it.id }
    val taskById = tasks.associateBy { it.id }

    for (entry in journalEntries) {
      val matchesAim = entry.aimId == aim.id
      val matchesTask = !entry.taskId.isNullOrBlank() && entry.taskId in aimTaskIds
      if (!matchesAim && !matchesTask) continue

      val ts = entry.createdAt?.toDate()?.time
        ?: entry.updatedAt?.toDate()?.time
        ?: dayKeyUtcMidnight(entry.dayKey)

      when {
        !entry.taskId.isNullOrBlank() -> {
          val linkedTask = taskById[entry.taskId]
          events += AimTimelineEvent(
            id = "aj_${entry.id}",
            kind = AimTimelineEventKind.TASK_JOURNAL,
            dayKey = entry.dayKey,
            timestampMillis = ts,
            title = entry.title,
            subtitle = entry.content.trim().takeIf { it.isNotEmpty() },
            contextLabel = linkedTask?.let { "Task: ${it.title}" } ?: "Task log",
            progressPercent = entry.progressPercent,
            journalEntry = entry,
          )
        }
        !entry.milestoneId.isNullOrBlank() -> {
          val ms = milestoneById[entry.milestoneId]
          events += AimTimelineEvent(
            id = "aj_${entry.id}",
            kind = AimTimelineEventKind.MILESTONE_JOURNAL,
            dayKey = entry.dayKey,
            timestampMillis = ts,
            title = entry.title,
            subtitle = entry.content.trim().takeIf { it.isNotEmpty() },
            contextLabel = ms?.let { "Milestone: ${it.title}" } ?: "Milestone log",
            progressPercent = entry.progressPercent,
            journalEntry = entry,
          )
        }
        else -> {
          events += AimTimelineEvent(
            id = "aj_${entry.id}",
            kind = AimTimelineEventKind.JOURNAL,
            dayKey = entry.dayKey,
            timestampMillis = ts,
            title = entry.title,
            subtitle = entry.content.trim().takeIf { it.isNotEmpty() },
            progressPercent = entry.progressPercent,
            journalEntry = entry,
          )
        }
      }
    }

    for (ms in aim.milestones) {
      val msDoneAt = ms.completedAtMillis
      if (ms.completed && msDoneAt != null && msDoneAt > 0L) {
        events += AimTimelineEvent(
          id = "ams_done_${ms.id}",
          kind = AimTimelineEventKind.MILESTONE_DONE,
          dayKey = TimeBlockFormatters.dayKeyForMillis(msDoneAt),
          timestampMillis = msDoneAt,
          title = "Completed milestone: ${ms.title}",
          progressPercent = 100,
        )
      }
    }

    val achievedAt = aim.completedAtMillis
    if (aim.statusTier == AimStatus.COMPLETED && achievedAt != null && achievedAt > 0L) {
      events += AimTimelineEvent(
        id = "a_achieved_${aim.id}",
        kind = AimTimelineEventKind.AIM_ACHIEVED,
        dayKey = TimeBlockFormatters.dayKeyForMillis(achievedAt),
        timestampMillis = achievedAt,
        title = "Achieved aim: ${aim.title}",
        progressPercent = 100,
      )
    }

    return events.sortedWith(
      compareByDescending<AimTimelineEvent> { it.dayKey }
        .thenByDescending { it.timestampMillis },
    )
  }

  fun buildEntityProgressCalendarMonthData(
    creationDayKey: String,
    targetDayKey: String?,
    isCompleted: Boolean,
    completedDayKey: String?,
    logsByDay: Map<String, Int>,
    blockMinsByDay: Map<String, Int>,
    monthAnchorKey: String,
    selectedDayKey: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): TaskCalendarMonthData {
    val todayKey = TimeBlockFormatters.dayKeyForMillis(nowMillis)
    val anchorParsed = TimeBlockFormatters.parseDayKey(monthAnchorKey)
      ?: TimeBlockFormatters.parseDayKey(todayKey)
    val anchorCal = Calendar.getInstance().apply {
      if (anchorParsed != null) set(anchorParsed.first, anchorParsed.second, 1, 12, 0, 0)
      else {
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
    val normalizedAnchor = TimeBlockFormatters.dayKeyForMillis(anchorCal.timeInMillis)

    val isOverdue = !isCompleted && targetDayKey != null && targetDayKey < todayKey
    val overdueDaysCount = if (isOverdue && targetDayKey != null) {
      max(1, TaskProgressJournalCalculator.diffDaysBetweenKeys(targetDayKey, todayKey).coerceAtLeast(1))
    } else 0
    val daysUntilDue = if (!isCompleted && targetDayKey != null) {
      TaskProgressJournalCalculator.diffDaysBetweenKeys(todayKey, targetDayKey)
    } else null
    val daysSinceCreation = max(1, TaskProgressJournalCalculator.diffDaysBetweenKeys(creationDayKey, todayKey) + 1)

    val startDow = anchorCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val totalCells = if (startDow + monthTotalDays > 35) 42 else 35
    val overdueRangeStart = if (isOverdue && targetDayKey != null) {
      if (creationDayKey <= targetDayKey) creationDayKey else targetDayKey
    } else null

    var monthLoggedDaysCount = 0
    val readableFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US)
    val cells = ArrayList<TaskCalendarCell>(totalCells)

    for (i in 0 until totalCells) {
      val cellCal = Calendar.getInstance().apply {
        set(year, monthIndex, 1, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_MONTH, i - startDow)
      }
      val dayKey = TimeBlockFormatters.dayKeyForMillis(cellCal.timeInMillis)
      val inCurrentMonth = cellCal.get(Calendar.MONTH) == monthIndex
      val isToday = dayKey == todayKey
      val isSelected = dayKey == selectedDayKey
      val logCount = logsByDay[dayKey] ?: 0
      val blockMinutes = blockMinsByDay[dayKey] ?: 0
      val isDoneCell = isCompleted && completedDayKey == dayKey
      if (inCurrentMonth && logCount > 0) monthLoggedDaysCount += 1

      val colorState = when {
        isOverdue && targetDayKey != null && overdueRangeStart != null &&
          dayKey >= overdueRangeStart && dayKey <= targetDayKey -> TaskCalendarColorState.OVERDUE
        !isCompleted && targetDayKey != null -> {
          val start = if (creationDayKey <= targetDayKey) creationDayKey else targetDayKey
          when {
            dayKey > todayKey && dayKey <= targetDayKey -> TaskCalendarColorState.UPCOMING
            creationDayKey > todayKey && dayKey >= start && dayKey <= targetDayKey -> TaskCalendarColorState.UPCOMING
            dayKey >= creationDayKey && dayKey <= todayKey -> TaskCalendarColorState.ACTIVE
            else -> TaskCalendarColorState.NEUTRAL
          }
        }
        !isCompleted -> when {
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
      if (logCount > 0) parts += "$logCount log${if (logCount == 1) "" else "s"}"
      if (blockMinutes > 0) parts += "${blockMinutes}m focused"
      val readable = readableFmt.format(cellCal.time)
      cells += TaskCalendarCell(
        dayKey = dayKey,
        dayNumber = cellCal.get(Calendar.DAY_OF_MONTH),
        inCurrentMonth = inCurrentMonth,
        isToday = isToday,
        isSelected = isSelected,
        colorState = colorState,
        isCompleted = isDoneCell,
        isCreationDay = dayKey == creationDayKey,
        isDueDay = dayKey == targetDayKey,
        logCount = logCount,
        hasNote = false,
        blockMinutes = blockMinutes,
        accessibilityLabel = if (parts.isEmpty()) readable else "$readable — ${parts.joinToString(", ")}",
      )
    }

    return TaskCalendarMonthData(
      monthAnchorKey = normalizedAnchor,
      monthLabel = monthLabel,
      year = year,
      monthIndex = monthIndex,
      isDaily = false,
      isOverdue = isOverdue,
      isCompleted = isCompleted,
      creationDayKey = creationDayKey,
      dueDayKey = targetDayKey,
      completedDayKey = completedDayKey,
      streak = 0,
      monthCompletedCount = if (isCompleted) 1 else 0,
      monthDaysElapsed = 0,
      monthTotalDays = monthTotalDays,
      monthLoggedDaysCount = monthLoggedDaysCount,
      overdueDaysCount = overdueDaysCount,
      daysUntilDue = daysUntilDue,
      daysSinceCreation = daysSinceCreation,
      cells = cells,
    )
  }

  fun buildJournalAllotmentMonthData(
    entries: List<JournalEntryItem>,
    tasks: List<TaskItem>,
    blocks: List<TimeBlockItem>,
    monthAnchorKey: String,
    selectedDayKey: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): JournalAllotmentMonthData {
    val todayKey = TimeBlockFormatters.dayKeyForMillis(nowMillis)
    val anchorParsed = TimeBlockFormatters.parseDayKey(monthAnchorKey)
      ?: TimeBlockFormatters.parseDayKey(todayKey)
    val anchorCal = Calendar.getInstance().apply {
      if (anchorParsed != null) set(anchorParsed.first, anchorParsed.second, 1, 12, 0, 0)
      else {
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
    val normalizedAnchor = TimeBlockFormatters.dayKeyForMillis(anchorCal.timeInMillis)

    val reflectionsByDay = HashMap<String, Int>()
    val taskLogsByDay = HashMap<String, Int>()
    for (entry in entries) {
      if (!entry.taskId.isNullOrBlank() || !entry.milestoneId.isNullOrBlank() || !entry.aimId.isNullOrBlank()) {
        taskLogsByDay[entry.dayKey] = (taskLogsByDay[entry.dayKey] ?: 0) + 1
      } else {
        reflectionsByDay[entry.dayKey] = (reflectionsByDay[entry.dayKey] ?: 0) + 1
      }
    }

    val dailyTasks = tasks.filter { it.isGeneral }
    val dailyDoneByDay = HashMap<String, Int>()
    val dailyNotesByDay = HashMap<String, Int>()
    for (task in dailyTasks) {
      for (lg in task.dailyLogs) {
        if (lg.completed) dailyDoneByDay[lg.dayKey] = (dailyDoneByDay[lg.dayKey] ?: 0) + 1
        if (lg.note.isNotBlank()) dailyNotesByDay[lg.dayKey] = (dailyNotesByDay[lg.dayKey] ?: 0) + 1
      }
    }

    data class BlockStat(var total: Int = 0, var done: Int = 0, var minutes: Int = 0)
    val blocksByDay = HashMap<String, BlockStat>()
    for (block in blocks) {
      val st = blocksByDay.getOrPut(block.dayKey) { BlockStat() }
      st.total += 1
      if (block.completed) st.done += 1
      st.minutes += max(TimeBlockItem.MIN_DURATION_MINUTES, block.durationMinutes)
    }

    val startDow = anchorCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val totalCells = if (startDow + monthTotalDays > 35) 42 else 35

    var monthReflections = 0
    var monthDailyCheckIns = 0
    var monthTaskLogs = 0
    var monthBlocks = 0
    var monthBlockMinutes = 0

    val readableFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US)
    val cells = ArrayList<JournalAllotmentCell>(totalCells)

    for (i in 0 until totalCells) {
      val cellCal = Calendar.getInstance().apply {
        set(year, monthIndex, 1, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_MONTH, i - startDow)
      }
      val dayKey = TimeBlockFormatters.dayKeyForMillis(cellCal.timeInMillis)
      val inCurrentMonth = cellCal.get(Calendar.MONTH) == monthIndex
      val refCount = reflectionsByDay[dayKey] ?: 0
      val logCount = taskLogsByDay[dayKey] ?: 0
      val dailyDone = dailyDoneByDay[dayKey] ?: 0
      val dailyNotes = dailyNotesByDay[dayKey] ?: 0
      val bStat = blocksByDay[dayKey] ?: BlockStat()

      if (inCurrentMonth) {
        monthReflections += refCount
        monthDailyCheckIns += dailyDone
        monthTaskLogs += logCount
        monthBlocks += bStat.total
        monthBlockMinutes += bStat.minutes
      }

      val totalActivity = refCount + logCount + dailyDone + dailyNotes + bStat.total
      val parts = mutableListOf<String>()
      if (dayKey == selectedDayKey) parts += "Selected day"
      if (dayKey == todayKey) parts += "Today"
      if (refCount > 0) parts += "$refCount reflection${if (refCount == 1) "" else "s"}"
      if (dailyDone > 0) parts += "$dailyDone/${dailyTasks.size} daily done"
      if (bStat.total > 0) parts += "${bStat.total} time block${if (bStat.total == 1) "" else "s"}"
      if (logCount > 0) parts += "$logCount task/milestone log${if (logCount == 1) "" else "s"}"
      val readable = readableFmt.format(cellCal.time)
      val a11y = if (parts.isEmpty()) "$readable — No entries" else "$readable — ${parts.joinToString(", ")}"

      cells += JournalAllotmentCell(
        dayKey = dayKey,
        dayNumber = cellCal.get(Calendar.DAY_OF_MONTH),
        inCurrentMonth = inCurrentMonth,
        isToday = dayKey == todayKey,
        isSelected = dayKey == selectedDayKey,
        reflectionsCount = refCount,
        taskLogsCount = logCount,
        dailyDoneCount = dailyDone,
        dailyTotalCount = dailyTasks.size,
        dailyNotesCount = dailyNotes,
        blocksCount = bStat.total,
        blocksDoneCount = bStat.done,
        blockMinutes = bStat.minutes,
        totalActivity = totalActivity,
        accessibilityLabel = a11y,
      )
    }

    return JournalAllotmentMonthData(
      monthAnchorKey = normalizedAnchor,
      monthLabel = monthLabel,
      monthReflectionsCount = monthReflections,
      monthDailyCheckInsCount = monthDailyCheckIns,
      monthTaskLogsCount = monthTaskLogs,
      monthBlocksCount = monthBlocks,
      monthBlockMinutes = monthBlockMinutes,
      cells = cells,
    )
  }

  fun buildCompletedItemsForDay(
    tasks: List<TaskItem>,
    dayKey: String,
  ): CompletedDayBreakdown {
    val completedTasks = mutableListOf<TaskItem>()
    val dailyCheckIns = mutableListOf<DailyCheckInForDay>()
    val completedSubtasks = mutableListOf<CompletedSubtaskForDay>()
    val seenSubKeys = HashSet<String>()

    for (task in tasks) {
      if (task.isGeneral) {
        val log = task.dailyLogs.firstOrNull { it.dayKey == dayKey }
        if (log?.completed == true) {
          dailyCheckIns += DailyCheckInForDay(
            task = task,
            note = log.note.trim(),
            updatedAtMillis = log.updatedAtMillis,
          )
        }
        val completedSubIds = log?.completedSubtaskIds.orEmpty()
        if (completedSubIds.isNotEmpty()) {
          val subById = task.subtasks.associateBy { it.id }
          for (subId in completedSubIds) {
            val sub = subById[subId] ?: continue
            val key = "${task.id}::$subId"
            if (seenSubKeys.add(key)) {
              completedSubtasks += CompletedSubtaskForDay(
                key = key,
                parentTask = task,
                subtask = sub,
                isDaily = true,
                completedAtMillis = log?.updatedAtMillis,
              )
            }
          }
        }
        continue
      }

      if (task.completed) {
        val doneAt = task.completedAtMillis ?: task.updatedAt?.toDate()?.time
        if (doneAt != null && TimeBlockFormatters.dayKeyForMillis(doneAt) == dayKey) {
          completedTasks += task
        }
      }

      for (sub in task.subtasks) {
        val subDoneAt = sub.completedAtMillis
        if (sub.completed && subDoneAt != null && TimeBlockFormatters.dayKeyForMillis(subDoneAt) == dayKey) {
          val key = "${task.id}::${sub.id}"
          if (seenSubKeys.add(key)) {
            completedSubtasks += CompletedSubtaskForDay(
              key = key,
              parentTask = task,
              subtask = sub,
              isDaily = false,
              completedAtMillis = subDoneAt,
            )
          }
        }
      }
    }

    completedTasks.sortByDescending { it.completedAtMillis ?: it.updatedAt?.toDate()?.time ?: 0L }
    dailyCheckIns.sortByDescending { it.updatedAtMillis ?: 0L }
    completedSubtasks.sortByDescending { it.completedAtMillis ?: 0L }

    return CompletedDayBreakdown(
      dayKey = dayKey,
      completedTasks = completedTasks,
      dailyCheckIns = dailyCheckIns,
      completedSubtasks = completedSubtasks,
    )
  }

  fun buildDayJournalData(
    dayKey: String,
    tasks: List<TaskItem>,
    journalEntries: List<JournalEntryItem>,
    aims: List<AimItem>,
  ): DayJournalSnapshot {
    val aimMap = aims.associateBy { it.id }
    val taskMap = tasks.associateBy { it.id }
    val mainReflections = mutableListOf<JournalEntryItem>()
    val aimAndMilestoneLogs = mutableListOf<DayJournalAimLogItem>()
    val taskLogs = mutableListOf<DayJournalTaskLogItem>()
    val subtaskLogs = mutableListOf<DayJournalSubtaskLogItem>()

    for (entry in journalEntries) {
      if (entry.dayKey != dayKey) continue
      val taskId = entry.taskId?.takeIf { it.isNotBlank() }
      val subtaskId = entry.subtaskId?.takeIf { it.isNotBlank() }
      val aimId = entry.aimId?.takeIf { it.isNotBlank() }
      val milestoneId = entry.milestoneId?.takeIf { it.isNotBlank() }
      when {
        taskId != null && subtaskId != null -> {
          val task = taskMap[taskId]
          val subtask = task?.subtasks?.firstOrNull { it.id == subtaskId }
          val aim = aimId?.let { aimMap[it] } ?: task?.aimId?.let { aimMap[it] }
          subtaskLogs += DayJournalSubtaskLogItem(entry = entry, task = task, subtask = subtask, aim = aim)
        }
        taskId != null -> {
          val task = taskMap[taskId]
          val aim = aimId?.let { aimMap[it] } ?: task?.aimId?.let { aimMap[it] }
          taskLogs += DayJournalTaskLogItem(entry = entry, task = task, aim = aim)
        }
        aimId != null || milestoneId != null -> {
          val aim = aimId?.let { aimMap[it] }
          val milestone = if (aim != null && milestoneId != null) {
            aim.milestones.firstOrNull { it.id == milestoneId }
          } else null
          aimAndMilestoneLogs += DayJournalAimLogItem(entry = entry, aim = aim, milestone = milestone)
        }
        else -> mainReflections += entry
      }
    }

    fun entryTimestamp(e: JournalEntryItem): Long =
      maxOf(e.updatedAt?.toDate()?.time ?: 0L, e.createdAt?.toDate()?.time ?: 0L)

    mainReflections.sortWith(
      compareByDescending<JournalEntryItem> { it.pinned }
        .thenByDescending { entryTimestamp(it) }
    )
    aimAndMilestoneLogs.sortByDescending { entryTimestamp(it.entry) }
    taskLogs.sortByDescending { entryTimestamp(it.entry) }
    subtaskLogs.sortByDescending { entryTimestamp(it.entry) }

    val dailyTasks = mutableListOf<DayJournalDailyTaskItem>()
    var dailyDoneCount = 0
    for (task in tasks) {
      if (!TaskMetricsCalculator.isGeneralTask(task)) continue
      val log = TaskMetricsCalculator.getDailyLogForDay(task, dayKey)
      val completed = TaskMetricsCalculator.isTaskCompletedForDay(task, dayKey)
      if (completed) dailyDoneCount += 1
      val (subDone, subTotal) = TaskMetricsCalculator.getSubtaskProgressForDay(task, dayKey)
      dailyTasks += DayJournalDailyTaskItem(
        task = task,
        log = log,
        completed = completed,
        note = log?.note?.trim().orEmpty(),
        streak = TaskMetricsCalculator.computeGeneralTaskStreak(task, dayKey),
        subtaskDoneCount = subDone,
        subtaskTotalCount = subTotal,
      )
    }
    dailyTasks.sortWith(
      compareBy<DayJournalDailyTaskItem>(
        { TaskMetricsCalculator.resolveEffectiveTaskPriority(it.task).sortRank },
        { it.task.title.lowercase(Locale.ROOT) },
      )
    )

    return DayJournalSnapshot(
      dayKey = dayKey,
      mainReflections = mainReflections,
      aimAndMilestoneLogs = aimAndMilestoneLogs,
      taskLogs = taskLogs,
      subtaskLogs = subtaskLogs,
      dailyTasks = dailyTasks,
      dailyDoneCount = dailyDoneCount,
      dailyTotalCount = dailyTasks.size,
    )
  }

  private fun dayKeyUtcMidnight(dayKey: String): Long {
    val p = TimeBlockFormatters.parseDayKey(dayKey) ?: return 0L
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      set(p.first, p.second, p.third, 0, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }
}
