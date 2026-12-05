package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class TimeBlockDuration(
  val minutes: Int,
  val shortLabel: String,
  val label: String,
) {
  M5(5, "5m", "5 min"),
  M10(10, "10m", "10 min"),
  M15(15, "15m", "15 min"),
  M30(30, "30m", "30 min"),
  H1(60, "1h", "1 hour"),
  H2(120, "2h", "2 hours"),
  H3(180, "3h", "3 hours"),
  H6(360, "6h", "6 hours"),
  H12(720, "12h", "12 hours"),
  D1(1440, "1d", "1 day");

  companion object {
    fun formatMinutes(totalMinutes: Int): String {
      val clamped = totalMinutes.coerceAtLeast(1)
      val exact = entries.firstOrNull { it.minutes == clamped }
      if (exact != null) return exact.shortLabel
      val days = clamped / 1440
      val remAfterDays = clamped % 1440
      val hours = remAfterDays / 60
      val mins = remAfterDays % 60
      return buildString {
        if (days > 0) append("${days}d ")
        if (hours > 0) append("${hours}h ")
        if (mins > 0 || isEmpty()) append("${mins}m")
      }.trim()
    }
  }
}

@Keep
@IgnoreExtraProperties
data class TimeBlockItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val notes: String = "",
  val dayKey: String = "",
  val startMinuteOfDay: Int = 540,
  val durationMinutes: Int = 60,
  val priority: String = TaskPriority.MEDIUM.name,
  val category: String = TaskItem.DEFAULT_CATEGORIES.first(),
  val linkedTaskId: String? = null,
  val completed: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val priorityTier: TaskPriority
    get() = TaskPriority.fromRaw(priority)

  val endMinuteOfDay: Int
    get() = startMinuteOfDay + durationMinutes

  companion object {
    const val MIN_DURATION_MINUTES = 5
    const val MAX_DURATION_MINUTES = 2880
    const val MAX_TITLE_LENGTH = 140
    const val MAX_NOTES_LENGTH = 1000
    const val MAX_CATEGORY_LENGTH = 40
  }
}

object TimeBlockFormatters {
  private val dayKeyFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  }
  private val displayDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
  }
  private val timeFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
  }

  fun dayKeyForMillis(millis: Long = System.currentTimeMillis()): String {
    val fmt = dayKeyFormatter.get() ?: SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(java.util.Date(millis))
  }

  fun dayKeyFor(year: Int, month: Int, dayOfMonth: Int): String {
    return String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
  }

  fun parseDayKey(dayKey: String): Triple<Int, Int, Int>? {
    val parts = dayKey.split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull()?.minus(1) ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    return Triple(y, m, d)
  }

  fun shiftDayKey(dayKey: String, deltaDays: Int): String {
    val parsed = parseDayKey(dayKey) ?: return dayKeyForMillis()
    val cal = Calendar.getInstance().apply {
      set(parsed.first, parsed.second, parsed.third, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
      add(Calendar.DAY_OF_YEAR, deltaDays)
    }
    return dayKeyFor(
      cal.get(Calendar.YEAR),
      cal.get(Calendar.MONTH),
      cal.get(Calendar.DAY_OF_MONTH),
    )
  }

  fun formatDayTitle(dayKey: String, todayKey: String = dayKeyForMillis()): String {
    val parsed = parseDayKey(dayKey) ?: return dayKey
    val cal = Calendar.getInstance().apply {
      set(parsed.first, parsed.second, parsed.third, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val fmt = displayDateFormatter.get() ?: SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    val base = fmt.format(cal.time)
    return if (dayKey == todayKey) "Today · $base" else base
  }

  fun formatMinuteOfDay(minuteOfDay: Int): String {
    val normalized = ((minuteOfDay % 1440) + 1440) % 1440
    val cal = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, normalized / 60)
      set(Calendar.MINUTE, normalized % 60)
      set(Calendar.SECOND, 0)
    }
    val fmt = timeFormatter.get() ?: SimpleDateFormat("h:mm a", Locale.getDefault())
    return fmt.format(cal.time)
  }

  fun formatRange(startMinuteOfDay: Int, durationMinutes: Int): String {
    val startText = formatMinuteOfDay(startMinuteOfDay)
    val endTotal = startMinuteOfDay + durationMinutes
    val endText = formatMinuteOfDay(endTotal)
    val dayOverflow = endTotal / 1440
    return if (dayOverflow >= 1) {
      "$startText – $endText (+${dayOverflow}d)"
    } else {
      "$startText – $endText"
    }
  }
}
