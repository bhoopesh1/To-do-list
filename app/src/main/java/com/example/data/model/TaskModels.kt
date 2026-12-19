package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TaskPriority(val label: String, val sortRank: Int) {
  HIGH("High", 0),
  MEDIUM("Medium", 1),
  LOW("Low", 2);

  companion object {
    fun fromRaw(raw: String?): TaskPriority =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
  }
}

enum class TaskFilterScope(val label: String) {
  TODAY("Today"),
  UPCOMING("Upcoming"),
  OVERDUE("Overdue"),
  ALL("All"),
  COMPLETED("Completed"),
}

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark");

  companion object {
    fun fromRaw(raw: String?): ThemeMode =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
  }
}

enum class AppDestination(val label: String) {
  DASHBOARD("Home"),
  AIMS("Aims"),
  TASKS("Tasks"),
  CALENDAR("Calendar"),
  TIME_BLOCKS("Blocks"),
  JOURNAL("Journal"),
  SETTINGS("Settings"),
}

enum class CalendarRange(val shortLabel: String, val label: String) {
  ONE_DAY("1D", "1 Day"),
  THREE_DAYS("3D", "3 Days"),
  ONE_WEEK("1W", "1 Week"),
  TWO_WEEKS("2W", "2 Weeks"),
  ONE_MONTH("1M", "1 Month"),
  THREE_MONTHS("3M", "3 Months"),
  SIX_MONTHS("6M", "6 Months"),
  ONE_YEAR("1Y", "1 Year"),
}

@Immutable
@Keep
@IgnoreExtraProperties
data class SubtaskItem(
  val id: String = "",
  val title: String = "",
  val completed: Boolean = false,
  val dueAtMillis: Long? = null,
  val reminderEnabled: Boolean = false,
) {
  companion object {
    const val MAX_ID_LENGTH = 64
    const val MAX_TITLE_LENGTH = 120
  }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class TaskItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val notes: String = "",
  val priority: String = TaskPriority.MEDIUM.name,
  val category: String = DEFAULT_CATEGORIES.first(),
  val aimId: String? = null,
  val dueAtMillis: Long? = null,
  val reminderEnabled: Boolean = false,
  val dailyReminderEnabled: Boolean = false,
  val dailyReminderHour: Int = 9,
  val dailyReminderMinute: Int = 0,
  val dailyReminderRandomEnabled: Boolean = false,
  val dailyReminderRandomCount: Int = 2,
  val dailyReminderRandomStartHour: Int = 9,
  val dailyReminderRandomEndHour: Int = 21,
  val completed: Boolean = false,
  val completedAtMillis: Long? = null,
  val subtasks: List<SubtaskItem> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val priorityTier: TaskPriority
    get() = TaskPriority.fromRaw(priority)

  val hasSubtasks: Boolean
    get() = subtasks.isNotEmpty()

  val canCompleteTask: Boolean
    get() = !hasSubtasks || subtasks.all { it.completed }

  val completedSubtaskCount: Int
    get() = subtasks.count { it.completed }

  val subtaskProgress: Float
    get() = if (subtasks.isEmpty()) 0f else (completedSubtaskCount.toFloat() / subtasks.size.toFloat()).coerceIn(0f, 1f)

  val subtaskProgressPercent: Int
    get() = if (subtasks.isEmpty()) 0 else kotlin.math.round(subtaskProgress * 100f).toInt().coerceIn(0, 100)

  fun formatNotesForTimeBlock(maxLength: Int = TimeBlockItem.MAX_NOTES_LENGTH): String {
    val cleanNotes = notes.trim()
    val checklistLines = subtasks.mapNotNull { sub ->
      val cleanTitle = sub.title.trim()
      if (cleanTitle.isEmpty()) null else if (sub.completed) "[x] $cleanTitle" else "[ ] $cleanTitle"
    }
    return buildString {
      if (cleanNotes.isNotEmpty()) {
        append(cleanNotes)
      }
      if (checklistLines.isNotEmpty()) {
        if (isNotEmpty()) append("\n\n")
        append(checklistLines.joinToString("\n"))
      }
    }.take(maxLength)
  }

  companion object {
    val DEFAULT_CATEGORIES = listOf("Work", "Personal", "Health", "Errands", "Focus")
    const val MAX_TITLE_LENGTH = 140
    const val MAX_NOTES_LENGTH = 1000
    const val MAX_CATEGORY_LENGTH = 40
    const val MAX_SUBTASKS = 30
    const val MAX_SUBTASK_TITLE_LENGTH = SubtaskItem.MAX_TITLE_LENGTH
    const val MIN_RANDOM_DAILY_COUNT = 1
    const val MAX_RANDOM_DAILY_COUNT = 6

    fun reorderSubtask(
      subtasks: List<SubtaskItem>,
      fromIndex: Int,
      toIndex: Int,
    ): List<SubtaskItem> {
      if (fromIndex == toIndex) return subtasks
      if (fromIndex !in subtasks.indices || toIndex !in subtasks.indices) return subtasks
      val mutable = subtasks.toMutableList()
      val moved = mutable.removeAt(fromIndex)
      mutable.add(toIndex, moved)
      return mutable
    }
  }
}

@Immutable
data class DailyCompletionPoint(
  val dayLabel: String,
  val completedCount: Int,
  val isToday: Boolean,
)

@Immutable
data class DashboardMetrics(
  val todayTotal: Int = 0,
  val todayCompleted: Int = 0,
  val activeTotal: Int = 0,
  val activeTodayCount: Int = 0,
  val upcomingCount: Int = 0,
  val completedTotal: Int = 0,
  val overdueCount: Int = 0,
  val highPriorityActive: Int = 0,
  val mediumPriorityActive: Int = 0,
  val lowPriorityActive: Int = 0,
  val highPriorityToday: Int = 0,
  val mediumPriorityToday: Int = 0,
  val lowPriorityToday: Int = 0,
  val weeklySeries: List<DailyCompletionPoint> = emptyList(),
  val focusTasks: List<TaskItem> = emptyList(),
) {
  val todayProgress: Float
    get() = if (todayTotal == 0) {
      if (completedTotal > 0 && activeTodayCount == 0 && overdueCount == 0) 1f else 0f
    } else {
      (todayCompleted.toFloat() / todayTotal.toFloat()).coerceIn(0f, 1f)
    }

  val todayPercentage: Int
    get() = kotlin.math.round(todayProgress * 100f).toInt().coerceIn(0, 100)
}

@Immutable
sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  @Immutable data class Success<T>(val data: T) : UiState<T>
  @Immutable data class Error(val message: String) : UiState<Nothing>
}
