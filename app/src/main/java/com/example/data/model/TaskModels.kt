package com.example.data.model

import androidx.annotation.Keep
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
  DASHBOARD("Dashboard"),
  TASKS("Tasks"),
  SETTINGS("Settings"),
}

@Keep
@IgnoreExtraProperties
data class TaskItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val notes: String = "",
  val priority: String = TaskPriority.MEDIUM.name,
  val category: String = DEFAULT_CATEGORIES.first(),
  val dueAtMillis: Long? = null,
  val reminderEnabled: Boolean = false,
  val completed: Boolean = false,
  val completedAtMillis: Long? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val priorityTier: TaskPriority
    get() = TaskPriority.fromRaw(priority)

  companion object {
    val DEFAULT_CATEGORIES = listOf("Work", "Personal", "Health", "Errands", "Focus")
    const val MAX_TITLE_LENGTH = 140
    const val MAX_NOTES_LENGTH = 1000
    const val MAX_CATEGORY_LENGTH = 40
  }
}

data class DailyCompletionPoint(
  val dayLabel: String,
  val completedCount: Int,
  val isToday: Boolean,
)

data class DashboardMetrics(
  val todayTotal: Int = 0,
  val todayCompleted: Int = 0,
  val activeTotal: Int = 0,
  val completedTotal: Int = 0,
  val overdueCount: Int = 0,
  val highPriorityActive: Int = 0,
  val mediumPriorityActive: Int = 0,
  val lowPriorityActive: Int = 0,
  val weeklySeries: List<DailyCompletionPoint> = emptyList(),
  val focusTasks: List<TaskItem> = emptyList(),
) {
  val todayProgress: Float
    get() = if (todayTotal == 0) {
      if (completedTotal > 0 && activeTotal == 0) 1f else 0f
    } else {
      (todayCompleted.toFloat() / todayTotal.toFloat()).coerceIn(0f, 1f)
    }

  val todayPercentage: Int
    get() = (todayProgress * 100).toInt()
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}
