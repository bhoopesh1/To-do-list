package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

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

@Immutable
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
  private val reusableCalendar = object : ThreadLocal<Calendar>() {
    override fun initialValue(): Calendar = Calendar.getInstance()
  }
  private val minuteLabelCache = ConcurrentHashMap<Long, String>(384)

  fun dayKeyForMillis(millis: Long = System.currentTimeMillis()): String {
    val fmt = dayKeyFormatter.get() ?: SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(Date(millis))
  }

  fun dayKeyFor(year: Int, month: Int, dayOfMonth: Int): String {
    return buildString(10) {
      append(year)
      append('-')
      val m = month + 1
      if (m < 10) append('0')
      append(m)
      append('-')
      if (dayOfMonth < 10) append('0')
      append(dayOfMonth)
    }
  }

  fun parseDayKey(dayKey: String): Triple<Int, Int, Int>? {
    if (dayKey.length < 8) return null
    val firstDash = dayKey.indexOf('-')
    val secondDash = if (firstDash >= 0) dayKey.indexOf('-', firstDash + 1) else -1
    if (firstDash <= 0 || secondDash <= firstDash + 1) return null
    val y = dayKey.substring(0, firstDash).toIntOrNull() ?: return null
    val m = dayKey.substring(firstDash + 1, secondDash).toIntOrNull()?.minus(1) ?: return null
    val d = dayKey.substring(secondDash + 1).toIntOrNull() ?: return null
    return Triple(y, m, d)
  }

  fun shiftDayKey(dayKey: String, deltaDays: Int): String {
    val parsed = parseDayKey(dayKey) ?: return dayKeyForMillis()
    val cal = (reusableCalendar.get() ?: Calendar.getInstance()).apply {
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
    val cal = (reusableCalendar.get() ?: Calendar.getInstance()).apply {
      set(parsed.first, parsed.second, parsed.third, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val fmt = displayDateFormatter.get() ?: SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    val base = fmt.format(cal.time)
    return if (dayKey == todayKey) "Today · $base" else base
  }

  fun formatMinuteOfDay(minuteOfDay: Int): String {
    val normalized = ((minuteOfDay % 1440) + 1440) % 1440
    val locale = Locale.getDefault()
    val cacheKey = (locale.toLanguageTag().hashCode().toLong() shl 16) or normalized.toLong()
    minuteLabelCache[cacheKey]?.let { return it }

    val formatted = if (locale.language == Locale.ENGLISH.language) {
      val h24 = normalized / 60
      val m = normalized % 60
      val amPm = if (h24 < 12) "AM" else "PM"
      val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
      }
      if (m < 10) "$h12:0$m $amPm" else "$h12:$m $amPm"
    } else {
      val cal = (reusableCalendar.get() ?: Calendar.getInstance()).apply {
        set(Calendar.HOUR_OF_DAY, normalized / 60)
        set(Calendar.MINUTE, normalized % 60)
        set(Calendar.SECOND, 0)
      }
      val fmt = timeFormatter.get() ?: SimpleDateFormat("h:mm a", locale)
      fmt.format(cal.time)
    }
    if (minuteLabelCache.size < 2880) {
      minuteLabelCache.putIfAbsent(cacheKey, formatted)
    }
    return formatted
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

sealed interface TimeBlockTimelineRow {
  val rowKey: String
  val coveredSlotStarts: List<Int>

  data class EmptySlot(
    val slotStart: Int,
  ) : TimeBlockTimelineRow {
    override val rowKey: String get() = "empty_$slotStart"
    override val coveredSlotStarts: List<Int> = listOf(slotStart)
  }

  data class OccupiedSpan(
    override val coveredSlotStarts: List<Int>,
    val primaryBlock: TimeBlockItem,
    val totalCoveredSlotCount: Int,
    val additionalOverlappingBlocks: List<TimeBlockItem> = emptyList(),
  ) : TimeBlockTimelineRow {
    override val rowKey: String get() = "block_${primaryBlock.id}_${coveredSlotStarts.first()}"
  }
}

data class TimeBlockTimelinePlan(
  val rows: List<TimeBlockTimelineRow>,
  val rowIndexBySlotIndex: List<Int>,
)

object TimeBlockTimelineLayout {

  fun countCoveredSlots(
    startMinuteOfDay: Int,
    durationMinutes: Int,
    slotMinutes: Int,
    dayStartMinute: Int = 0,
  ): Int {
    val safeSlot = slotMinutes.coerceIn(5, 1440)
    val safeDuration = durationMinutes.coerceAtLeast(1)
    val safeDayStart = dayStartMinute.coerceIn(0, 1439)
    val blockEnd = startMinuteOfDay + safeDuration
    val firstSlotStart = if (startMinuteOfDay >= safeDayStart) {
      safeDayStart + ((startMinuteOfDay - safeDayStart) / safeSlot) * safeSlot
    } else {
      safeDayStart - (((safeDayStart - startMinuteOfDay + safeSlot - 1) / safeSlot) * safeSlot)
    }
    var count = 0
    var cursor = firstSlotStart
    while (cursor < blockEnd) {
      count++
      cursor += safeSlot
    }
    return count.coerceAtLeast(1)
  }

  fun buildTimelinePlan(
    slotStarts: List<Int>,
    slotMinutes: Int,
    dayStartMinute: Int,
    dayEndMinute: Int,
    dayBlocks: List<TimeBlockItem>,
  ): TimeBlockTimelinePlan {
    if (slotStarts.isEmpty()) {
      return TimeBlockTimelinePlan(rows = emptyList(), rowIndexBySlotIndex = emptyList())
    }
    val safeSlot = slotMinutes.coerceIn(5, 1440)
    val safeDayStart = dayStartMinute.coerceIn(0, 1380)
    val safeDayEnd = dayEndMinute.coerceIn(safeDayStart + 60, 1440)

    val blocksByStartSlot = mutableMapOf<Int, MutableList<TimeBlockItem>>()
    dayBlocks.forEach { block ->
      if (block.startMinuteOfDay in safeDayStart until safeDayEnd) {
        val startIndex = ((block.startMinuteOfDay - safeDayStart) / safeSlot)
          .coerceIn(0, slotStarts.lastIndex)
        val slotStart = slotStarts[startIndex]
        blocksByStartSlot.getOrPut(slotStart) { mutableListOf() }.add(block)
      }
    }

    val rows = mutableListOf<TimeBlockTimelineRow>()
    val rowIndexBySlotIndex = MutableList(slotStarts.size) { 0 }

    var slotIndex = 0
    while (slotIndex < slotStarts.size) {
      val slotStart = slotStarts[slotIndex]
      val startingBlocks = blocksByStartSlot[slotStart].orEmpty()
      if (startingBlocks.isEmpty()) {
        val rowIdx = rows.size
        rowIndexBySlotIndex[slotIndex] = rowIdx
        rows.add(TimeBlockTimelineRow.EmptySlot(slotStart = slotStart))
        slotIndex++
      } else {
        val primaryBlock = startingBlocks.first()
        val additionalBlocks = startingBlocks.drop(1)
        val blockEnd = (primaryBlock.startMinuteOfDay + primaryBlock.durationMinutes)
          .coerceAtMost(safeDayEnd)

        var totalCovered = 1
        var lookahead = slotIndex + 1
        while (lookahead < slotStarts.size && slotStarts[lookahead] < blockEnd) {
          totalCovered++
          lookahead++
        }

        val visualSpan = if (additionalBlocks.isEmpty()) {
          var span = 1
          var nextIdx = slotIndex + 1
          while (nextIdx < slotStarts.size &&
            slotStarts[nextIdx] < blockEnd &&
            blocksByStartSlot[slotStarts[nextIdx]].isNullOrEmpty()
          ) {
            span++
            nextIdx++
          }
          span
        } else {
          1
        }

        val rowIdx = rows.size
        val coveredSlots = slotStarts.subList(slotIndex, slotIndex + visualSpan)
        for (offset in 0 until visualSpan) {
          rowIndexBySlotIndex[slotIndex + offset] = rowIdx
        }

        rows.add(
          TimeBlockTimelineRow.OccupiedSpan(
            coveredSlotStarts = coveredSlots,
            primaryBlock = primaryBlock,
            totalCoveredSlotCount = totalCovered,
            additionalOverlappingBlocks = additionalBlocks,
          ),
        )
        slotIndex += visualSpan
      }
    }

    return TimeBlockTimelinePlan(
      rows = rows,
      rowIndexBySlotIndex = rowIndexBySlotIndex,
    )
  }
}

