package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Immutable
@Keep
@IgnoreExtraProperties
data class WeeklyArchivedTask(
  val id: String = "",
  val title: String = "",
  val notes: String = "",
  val priority: String = TaskPriority.MEDIUM.name,
  val category: String = "Personal",
  val aimId: String? = null,
  val dueAtMillis: Long? = null,
  val completedAtMillis: Long? = null,
  val subtaskDone: Int = 0,
  val subtaskTotal: Int = 0,
  val subtasks: List<SubtaskItem> = emptyList(),
) {
  val priorityTier: TaskPriority
    get() = TaskPriority.fromRaw(priority)
}

@Immutable
@Keep
@IgnoreExtraProperties
data class WeeklyDailyNoteEntry(
  val dayKey: String = "",
  val note: String = "",
)

@Immutable
@Keep
@IgnoreExtraProperties
data class WeeklyDailySummary(
  val taskId: String = "",
  val title: String = "",
  val category: String = "Daily",
  val daysCompleted: Int = 0,
  val streak: Int = 0,
  val completedDayKeys: List<String> = emptyList(),
  val notes: List<WeeklyDailyNoteEntry> = emptyList(),
)

@Immutable
@Keep
@IgnoreExtraProperties
data class WeeklyTimeBlockSummary(
  val id: String = "",
  val title: String = "",
  val dayKey: String = "",
  val startMinuteOfDay: Int = 540,
  val durationMinutes: Int = 60,
  val category: String = "Work",
  val completed: Boolean = false,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class WeeklyReflectionSummary(
  val id: String = "",
  val dayKey: String = "",
  val title: String = "",
  val mood: String = JournalMood.CALM.name,
  val customMood: String? = null,
  val energyLevel: Int = 3,
) {
  val moodTier: JournalMood
    get() = JournalMood.fromRaw(mood)

  val resolvedMoodLabel: String
    get() = JournalMood.resolveLabel(moodTier, customMood)
}

@Immutable
@Keep
@IgnoreExtraProperties
data class WeeklySnapshotStats(
  val completedTasksCount: Int = 0,
  val overdueTasksCount: Int = 0,
  val dailyTasksCount: Int = 0,
  val dailyCheckInsCount: Int = 0,
  val blocksTotalCount: Int = 0,
  val blocksCompletedCount: Int = 0,
  val focusedMinutes: Int = 0,
  val reflectionsCount: Int = 0,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class WeeklyProgressSnapshot(
  @DocumentId val id: String = "",
  val userId: String = "",
  val weekStartKey: String = "",
  val weekEndKey: String = "",
  val createdAtMillis: Long = 0L,
  val completionRate: Int = 0,
  val stats: WeeklySnapshotStats = WeeklySnapshotStats(),
  val completedTasks: List<WeeklyArchivedTask> = emptyList(),
  val overdueTasks: List<WeeklyArchivedTask> = emptyList(),
  val dailySummary: List<WeeklyDailySummary> = emptyList(),
  val timeBlocks: List<WeeklyTimeBlockSummary> = emptyList(),
  val reflections: List<WeeklyReflectionSummary> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  companion object {
    const val MAX_ARCHIVED_TASKS = 200
    const val MAX_DAILY_SUMMARIES = 100
    const val MAX_TIME_BLOCKS = 200
    const val MAX_REFLECTIONS = 50
    const val MAX_SNAPSHOTS_OBSERVED = 52
  }
}

data class CompletedWeekRange(
  val weekStartKey: String,
  val weekEndKey: String,
  val weekStartMillis: Long,
  val weekEndMillis: Long,
)

data class BuildWeeklySnapshotResult(
  val snapshot: WeeklyProgressSnapshot,
  val archivedTaskIds: List<String>,
  val hasMeaningfulData: Boolean,
)
