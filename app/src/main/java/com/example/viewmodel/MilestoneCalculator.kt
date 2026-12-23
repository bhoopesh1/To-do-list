package com.example.viewmodel

import androidx.compose.runtime.Immutable
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.data.model.JournalEntryItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import kotlin.math.roundToInt

@Immutable
data class MilestoneProgressMetrics(
  val milestoneId: String,
  val totalTasks: Int = 0,
  val completedTasks: Int = 0,
  val activeTasks: Int = 0,
  val overdueTasks: Int = 0,
  val doneSubtasks: Int = 0,
  val totalSubtasks: Int = 0,
  val scheduledMinutes: Int = 0,
  val completedMinutes: Int = 0,
  val logCount: Int = 0,
  val latestProgressPercent: Int? = null,
  val progressPercent: Int = 0,
)

enum class MilestoneTimelineEventKind {
  JOURNAL,
  TASK_DONE,
  MILESTONE_DONE,
}

@Immutable
data class MilestoneTimelineEvent(
  val id: String,
  val kind: MilestoneTimelineEventKind,
  val dayKey: String,
  val timestampMillis: Long,
  val title: String,
  val subtitle: String? = null,
  val progressPercent: Int? = null,
  val journalEntry: JournalEntryItem? = null,
  val task: TaskItem? = null,
)

@Immutable
data class AimProgressMetrics(
  val aimId: String,
  val doneMilestones: Int = 0,
  val totalMilestones: Int = 0,
  val completedTasks: Int = 0,
  val activeTasks: Int = 0,
  val overdueTasks: Int = 0,
  val doneSubtasks: Int = 0,
  val totalSubtasks: Int = 0,
  val scheduledMinutes: Int = 0,
  val completedMinutes: Int = 0,
  val overallPercent: Int = 0,
)

/**
 * Pure JVM calculators for milestone and aim progress parity with desktop Cadence (87bc8a7).
 * Avoids Android-only JSON/framework APIs so unit tests run directly on the JVM.
 */
object MilestoneCalculator {

  private fun isTaskCompletedForDay(task: TaskItem, dayKey: String): Boolean {
    return if (task.isGeneral) {
      task.dailyLogs.any { it.dayKey == dayKey && it.completed }
    } else {
      task.completed
    }
  }

  private fun isTaskOverdue(task: TaskItem, nowMillis: Long): Boolean {
    if (task.isGeneral || task.completed) return false
    val due = task.dueAtMillis ?: return false
    return due < nowMillis
  }

  private fun subtaskProgress(task: TaskItem, todayKey: String): Pair<Int, Int> {
    return if (task.isGeneral) {
      TaskMetricsCalculator.getSubtaskProgressForDay(task, todayKey)
    } else {
      val list = task.subtasks
      list.count { it.completed } to list.size
    }
  }

  fun computeMilestoneProgress(
    milestone: AimMilestoneItem,
    tasks: List<TaskItem>,
    blocks: List<TimeBlockItem>,
    journalEntries: List<JournalEntryItem>,
    nowMillis: Long = System.currentTimeMillis(),
    todayKey: String = TimeBlockFormatters.dayKeyForMillis(nowMillis),
  ): MilestoneProgressMetrics {
    val linkedTasks = tasks.filter { it.milestoneId == milestone.id }
    val linkedTaskIds = linkedTasks.mapTo(HashSet()) { it.id }

    var completedTasks = 0
    var activeTasks = 0
    var overdueTasks = 0
    var doneSubtasks = 0
    var totalSubtasks = 0
    var taskFractionSum = 0.0

    for (task in linkedTasks) {
      val isDone = isTaskCompletedForDay(task, todayKey)
      val (done, total) = subtaskProgress(task, todayKey)
      doneSubtasks += done
      totalSubtasks += total
      if (isDone) {
        completedTasks += 1
        taskFractionSum += 1.0
      } else {
        activeTasks += 1
        if (isTaskOverdue(task, nowMillis)) overdueTasks += 1
        if (total > 0) {
          taskFractionSum += done.toDouble() / total.toDouble()
        }
      }
    }

    var scheduledMinutes = 0
    var completedMinutes = 0
    for (block in blocks) {
      if (block.linkedTaskId != null && block.linkedTaskId in linkedTaskIds) {
        val dur = block.durationMinutes.coerceAtLeast(TimeBlockItem.MIN_DURATION_MINUTES)
        scheduledMinutes += dur
        if (block.completed) completedMinutes += dur
      }
    }

    val logs = journalEntries
      .filter { it.milestoneId == milestone.id }
      .sortedWith(
        compareByDescending<JournalEntryItem> { it.dayKey }
          .thenByDescending { it.createdAt?.toDate()?.time ?: 0L },
      )
    val latestLoggedPct = logs.firstOrNull { it.progressPercent != null }?.progressPercent

    val progressPercent = when {
      milestone.completed -> 100
      linkedTasks.isNotEmpty() -> ((taskFractionSum / linkedTasks.size.toDouble()) * 100.0)
        .roundToInt()
        .coerceIn(0, 100)
      latestLoggedPct != null -> latestLoggedPct.coerceIn(0, 100)
      else -> 0
    }

    return MilestoneProgressMetrics(
      milestoneId = milestone.id,
      totalTasks = linkedTasks.size,
      completedTasks = completedTasks,
      activeTasks = activeTasks,
      overdueTasks = overdueTasks,
      doneSubtasks = doneSubtasks,
      totalSubtasks = totalSubtasks,
      scheduledMinutes = scheduledMinutes,
      completedMinutes = completedMinutes,
      logCount = logs.size,
      latestProgressPercent = latestLoggedPct,
      progressPercent = progressPercent,
    )
  }

  fun buildMilestoneTimeline(
    milestone: AimMilestoneItem,
    tasks: List<TaskItem>,
    journalEntries: List<JournalEntryItem>,
    todayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): List<MilestoneTimelineEvent> {
    val events = mutableListOf<MilestoneTimelineEvent>()

    for (entry in journalEntries) {
      if (entry.milestoneId != milestone.id) continue
      val ts = entry.createdAt?.toDate()?.time ?: 0L
      events += MilestoneTimelineEvent(
        id = "j_${entry.id}",
        kind = MilestoneTimelineEventKind.JOURNAL,
        dayKey = entry.dayKey,
        timestampMillis = ts,
        title = entry.title,
        subtitle = entry.content.trim().takeIf { it.isNotEmpty() },
        progressPercent = entry.progressPercent,
        journalEntry = entry,
      )
    }

    for (task in tasks) {
      if (task.milestoneId != milestone.id || !task.completed) continue
      val doneMs = task.completedAtMillis ?: task.updatedAt?.toDate()?.time ?: 0L
      val dk = if (doneMs > 0L) TimeBlockFormatters.dayKeyForMillis(doneMs) else todayKey
      events += MilestoneTimelineEvent(
        id = "t_${task.id}",
        kind = MilestoneTimelineEventKind.TASK_DONE,
        dayKey = dk,
        timestampMillis = doneMs,
        title = task.title,
        subtitle = task.category.takeIf { it.isNotBlank() },
        task = task,
      )
    }

    val msDoneAt = milestone.completedAtMillis
    if (milestone.completed && msDoneAt != null && msDoneAt > 0L) {
      events += MilestoneTimelineEvent(
        id = "ms_done_${milestone.id}",
        kind = MilestoneTimelineEventKind.MILESTONE_DONE,
        dayKey = TimeBlockFormatters.dayKeyForMillis(msDoneAt),
        timestampMillis = msDoneAt,
        title = "Completed milestone: ${milestone.title}",
        progressPercent = 100,
      )
    }

    return events.sortedWith(
      compareByDescending<MilestoneTimelineEvent> { it.dayKey }
        .thenByDescending { it.timestampMillis },
    )
  }

  /**
   * Computes Aim overall progress without double-counting tasks that belong to a milestone.
   */
  fun computeAimProgressWithMilestones(
    aim: AimItem,
    tasks: List<TaskItem>,
    blocks: List<TimeBlockItem>,
    journalEntries: List<JournalEntryItem> = emptyList(),
    nowMillis: Long = System.currentTimeMillis(),
    todayKey: String = TimeBlockFormatters.dayKeyForMillis(nowMillis),
  ): AimProgressMetrics {
    val milestones = aim.milestones
    val doneMilestones = milestones.count { it.completed }
    val milestoneIds = milestones.mapTo(HashSet()) { it.id }

    val linkedTasks = tasks.filter { it.aimId == aim.id }
    val linkedTaskIds = linkedTasks.mapTo(HashSet()) { it.id }

    var completedTasks = 0
    var activeTasks = 0
    var overdueTasks = 0
    var doneSubtasks = 0
    var totalSubtasks = 0
    var unmilestonedTasksCount = 0
    var unmilestonedTasksFractionSum = 0.0

    for (task in linkedTasks) {
      val isDone = isTaskCompletedForDay(task, todayKey)
      val (done, total) = subtaskProgress(task, todayKey)
      doneSubtasks += done
      totalSubtasks += total
      if (isDone) {
        completedTasks += 1
      } else {
        activeTasks += 1
        if (isTaskOverdue(task, nowMillis)) overdueTasks += 1
      }
      if (task.milestoneId.isNullOrBlank() || task.milestoneId !in milestoneIds) {
        unmilestonedTasksCount += 1
        if (isDone) {
          unmilestonedTasksFractionSum += 1.0
        } else if (total > 0) {
          unmilestonedTasksFractionSum += done.toDouble() / total.toDouble()
        }
      }
    }

    var milestoneFractionSum = 0.0
    for (ms in milestones) {
      val mp = computeMilestoneProgress(
        milestone = ms,
        tasks = linkedTasks,
        blocks = blocks,
        journalEntries = journalEntries,
        nowMillis = nowMillis,
        todayKey = todayKey,
      )
      milestoneFractionSum += mp.progressPercent / 100.0
    }

    var scheduledMinutes = 0
    var completedMinutes = 0
    for (block in blocks) {
      if (block.aimId == aim.id || (block.linkedTaskId != null && block.linkedTaskId in linkedTaskIds)) {
        val dur = block.durationMinutes.coerceAtLeast(TimeBlockItem.MIN_DURATION_MINUTES)
        scheduledMinutes += dur
        if (block.completed) completedMinutes += dur
      }
    }

    val overallPercent = if (aim.statusTier == AimStatus.COMPLETED) {
      100
    } else {
      val totalUnits = milestones.size + unmilestonedTasksCount
      val doneUnits = milestoneFractionSum + unmilestonedTasksFractionSum
      when {
        totalUnits > 0 -> ((doneUnits / totalUnits.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        scheduledMinutes > 0 -> ((completedMinutes.toDouble() / scheduledMinutes.toDouble()) * 100.0)
          .roundToInt()
          .coerceIn(0, 100)
        else -> 0
      }
    }

    return AimProgressMetrics(
      aimId = aim.id,
      doneMilestones = doneMilestones,
      totalMilestones = milestones.size,
      completedTasks = completedTasks,
      activeTasks = activeTasks,
      overdueTasks = overdueTasks,
      doneSubtasks = doneSubtasks,
      totalSubtasks = totalSubtasks,
      scheduledMinutes = scheduledMinutes,
      completedMinutes = completedMinutes,
      overallPercent = overallPercent,
    )
  }

  fun formatMinutesShort(minutes: Int): String = TimeBlockDuration.formatMinutes(minutes.coerceAtLeast(0))
}
