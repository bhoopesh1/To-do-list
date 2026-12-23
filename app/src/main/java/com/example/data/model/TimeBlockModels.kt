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
  val linkedSubtaskId: String? = null,
  val aimId: String? = null,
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

  fun formatSlotRange(startMinuteOfDay: Int, endMinuteOfDay: Int): String {
    val startText = formatMinuteOfDay(startMinuteOfDay)
    val endText = formatMinuteOfDay(endMinuteOfDay)
    return "$startText - $endText"
  }
}

sealed interface TimeBlockTimelineRow {
  val rowKey: String
  val coveredSlotStarts: List<Int>

  data class EmptySlot(
    val slotStart: Int,
    val slotEnd: Int = slotStart + 60,
    val isRemainingGap: Boolean = false,
  ) : TimeBlockTimelineRow {
    val durationMinutes: Int get() = (slotEnd - slotStart).coerceAtLeast(1)
    override val rowKey: String get() = "empty_${slotStart}_${slotEnd}"
    override val coveredSlotStarts: List<Int> = listOf(slotStart)
  }

  data class OccupiedSpan(
    override val coveredSlotStarts: List<Int>,
    val primaryBlock: TimeBlockItem,
    val totalCoveredSlotCount: Int,
    val occupiedStartMinute: Int = primaryBlock.startMinuteOfDay,
    val occupiedEndMinute: Int = primaryBlock.startMinuteOfDay + primaryBlock.durationMinutes,
    val additionalOverlappingBlocks: List<TimeBlockItem> = emptyList(),
  ) : TimeBlockTimelineRow {
    override val rowKey: String get() = "block_${primaryBlock.id}_${occupiedStartMinute}"
  }
}

data class TimeBlockTimelinePlan(
  val rows: List<TimeBlockTimelineRow>,
  val rowIndexBySlotIndex: List<Int>,
)

data class JumpTargetResolution(
  val targetMinute: Int,
  val rowIndex: Int,
  val rowKey: String,
  val isOccupied: Boolean,
  val suggestedBlockStartMinute: Int,
  val suggestedBlockDurationMinutes: Int,
)

object TimeBlockTimelineLayout {

  fun blocksOverlap(
    startA: Int,
    durationA: Int,
    startB: Int,
    durationB: Int,
  ): Boolean {
    val endA = startA + durationA.coerceAtLeast(1)
    val endB = startB + durationB.coerceAtLeast(1)
    return startA < endB && startB < endA
  }

  fun findConflictingBlock(
    dayBlocks: List<TimeBlockItem>,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    excludingBlockId: String? = null,
  ): TimeBlockItem? {
    val safeDuration = durationMinutes.coerceAtLeast(1)
    return dayBlocks.firstOrNull { existing ->
      existing.id != excludingBlockId &&
        blocksOverlap(
          startA = startMinuteOfDay,
          durationA = safeDuration,
          startB = existing.startMinuteOfDay,
          durationB = existing.durationMinutes,
        )
    }
  }

  fun nextAvailableStartMinute(
    dayBlocks: List<TimeBlockItem>,
    preferredStartMinute: Int,
    durationMinutes: Int,
    dayEndMinute: Int = 1440,
    excludingBlockId: String? = null,
    dayStartMinute: Int = 0,
  ): Int? {
    val safeDuration = durationMinutes.coerceAtLeast(TimeBlockItem.MIN_DURATION_MINUTES)
    val safeWindowStart = dayStartMinute.coerceIn(0, 1439)
    val safeWindowEnd = dayEndMinute.coerceIn(safeWindowStart, 1440)
    val maxStart = (safeWindowEnd - safeDuration).coerceAtLeast(safeWindowStart)
    val ordered = dayBlocks
      .filter { it.id != excludingBlockId }
      .sortedBy { it.startMinuteOfDay }
    var candidate = preferredStartMinute.coerceIn(safeWindowStart, maxStart)
    for (block in ordered) {
      val blockStart = block.startMinuteOfDay
      val blockEnd = block.startMinuteOfDay + block.durationMinutes
      if (candidate + safeDuration <= blockStart) {
        break
      }
      if (candidate < blockEnd && candidate + safeDuration > blockStart) {
        candidate = blockEnd
      }
    }
    return if (candidate >= safeWindowStart && candidate + safeDuration <= safeWindowEnd && candidate < 1440) candidate else null
  }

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

    val windowBlocks = dayBlocks
      .filter { block ->
        val end = block.startMinuteOfDay + block.durationMinutes.coerceAtLeast(1)
        end > safeDayStart && block.startMinuteOfDay < safeDayEnd
      }
      .sortedWith(
        compareBy<TimeBlockItem>(
          { it.startMinuteOfDay },
          { it.priorityTier.sortRank },
          { it.id },
        ),
      )

    fun nextGridBoundaryAfter(minute: Int): Int {
      val offset = ((minute - safeDayStart) / safeSlot) + 1
      return (safeDayStart + offset * safeSlot).coerceAtMost(safeDayEnd)
    }

    val rows = mutableListOf<TimeBlockTimelineRow>()
    var cursor = safeDayStart
    var blockIndex = 0

    while (cursor < safeDayEnd) {
      while (blockIndex < windowBlocks.size) {
        val candidate = windowBlocks[blockIndex]
        val candidateEnd = (candidate.startMinuteOfDay + candidate.durationMinutes.coerceAtLeast(1))
          .coerceAtMost(safeDayEnd)
        if (candidateEnd <= cursor) {
          blockIndex++
        } else {
          break
        }
      }

      val nextBlock = windowBlocks.getOrNull(blockIndex)
      val nextBlockStart = nextBlock?.startMinuteOfDay?.coerceIn(safeDayStart, safeDayEnd) ?: safeDayEnd

      if (nextBlock == null || nextBlockStart > cursor) {
        val gridLimit = nextGridBoundaryAfter(cursor)
        val freeEnd = minOf(gridLimit, nextBlockStart).coerceAtMost(safeDayEnd)
        val freeDuration = freeEnd - cursor
        if (freeDuration >= TimeBlockItem.MIN_DURATION_MINUTES) {
          val startsOnGrid = (cursor - safeDayStart) % safeSlot == 0
          val endsOnGridOrWindow = freeEnd == gridLimit
          val isRemainingGap = !(startsOnGrid && endsOnGridOrWindow)
          rows.add(
            TimeBlockTimelineRow.EmptySlot(
              slotStart = cursor,
              slotEnd = freeEnd,
              isRemainingGap = isRemainingGap,
            ),
          )
        }
        cursor = freeEnd.coerceAtLeast(cursor + 1)
      } else {
        val primaryBlock = nextBlock
        blockIndex++
        val occupiedStart = cursor
        var occupiedEnd = (primaryBlock.startMinuteOfDay + primaryBlock.durationMinutes.coerceAtLeast(1))
          .coerceIn(occupiedStart + 1, safeDayEnd)

        val additionalBlocks = mutableListOf<TimeBlockItem>()
        while (blockIndex < windowBlocks.size) {
          val overlapping = windowBlocks[blockIndex]
          val overlapStart = overlapping.startMinuteOfDay.coerceIn(safeDayStart, safeDayEnd)
          if (overlapStart < occupiedEnd) {
            additionalBlocks.add(overlapping)
            val overlapEnd = (overlapping.startMinuteOfDay + overlapping.durationMinutes.coerceAtLeast(1))
              .coerceIn(occupiedStart + 1, safeDayEnd)
            if (overlapEnd > occupiedEnd) {
              occupiedEnd = overlapEnd
            }
            blockIndex++
          } else {
            break
          }
        }

        val coveredSlots = slotStarts.filter { slotStart ->
          val slotEnd = (slotStart + safeSlot).coerceAtMost(safeDayEnd)
          slotStart < occupiedEnd && slotEnd > occupiedStart
        }.ifEmpty {
          val fallbackIdx = ((occupiedStart - safeDayStart) / safeSlot).coerceIn(0, slotStarts.lastIndex)
          listOf(slotStarts[fallbackIdx])
        }

        val totalCoveredSlots = countCoveredSlots(
          startMinuteOfDay = primaryBlock.startMinuteOfDay.coerceAtLeast(safeDayStart),
          durationMinutes = (occupiedEnd - primaryBlock.startMinuteOfDay.coerceAtLeast(safeDayStart))
            .coerceAtLeast(1),
          slotMinutes = safeSlot,
          dayStartMinute = safeDayStart,
        ).coerceAtLeast(coveredSlots.size)

        rows.add(
          TimeBlockTimelineRow.OccupiedSpan(
            coveredSlotStarts = coveredSlots,
            primaryBlock = primaryBlock,
            totalCoveredSlotCount = totalCoveredSlots,
            occupiedStartMinute = occupiedStart,
            occupiedEndMinute = occupiedEnd,
            additionalOverlappingBlocks = additionalBlocks,
          ),
        )
        cursor = occupiedEnd
      }
    }

    val rowIndexBySlotIndex = slotStarts.map { slotStart ->
      val slotEnd = (slotStart + safeSlot).coerceAtMost(safeDayEnd)
      val matchedIdx = rows.indexOfFirst { row ->
        when (row) {
          is TimeBlockTimelineRow.EmptySlot -> row.slotStart < slotEnd && row.slotEnd > slotStart
          is TimeBlockTimelineRow.OccupiedSpan -> row.occupiedStartMinute < slotEnd && row.occupiedEndMinute > slotStart
        }
      }
      if (matchedIdx >= 0) matchedIdx else 0
    }

    return TimeBlockTimelinePlan(
      rows = rows,
      rowIndexBySlotIndex = rowIndexBySlotIndex,
    )
  }

  fun resolveJumpTarget(
    timelinePlan: TimeBlockTimelinePlan,
    dayBlocks: List<TimeBlockItem>,
    slotMinutes: Int,
    dayStartMinute: Int,
    dayEndMinute: Int,
    targetMinute: Int,
  ): JumpTargetResolution? {
    val rows = timelinePlan.rows
    if (rows.isEmpty()) return null

    val safeDayStart = dayStartMinute.coerceIn(0, 1380)
    val safeDayEnd = dayEndMinute.coerceIn(safeDayStart + 60, 1440)
    val safeSlot = slotMinutes.coerceIn(5, 1440)
    val clampedMinute = targetMinute.coerceIn(safeDayStart, (safeDayEnd - 1).coerceAtLeast(safeDayStart))

    var matchedIndex = rows.indexOfFirst { row ->
      when (row) {
        is TimeBlockTimelineRow.EmptySlot -> clampedMinute in row.slotStart until row.slotEnd
        is TimeBlockTimelineRow.OccupiedSpan ->
          clampedMinute in row.occupiedStartMinute until row.occupiedEndMinute
      }
    }

    if (matchedIndex < 0) {
      matchedIndex = rows.indices.minByOrNull { idx ->
        when (val row = rows[idx]) {
          is TimeBlockTimelineRow.EmptySlot -> when {
            clampedMinute < row.slotStart -> row.slotStart - clampedMinute
            clampedMinute >= row.slotEnd -> clampedMinute - row.slotEnd + 1
            else -> 0
          }
          is TimeBlockTimelineRow.OccupiedSpan -> when {
            clampedMinute < row.occupiedStartMinute -> row.occupiedStartMinute - clampedMinute
            clampedMinute >= row.occupiedEndMinute -> clampedMinute - row.occupiedEndMinute + 1
            else -> 0
          }
        }
      } ?: 0
    }

    val matchedRow = rows[matchedIndex]
    val preferredDuration = if (safeSlot <= 180) safeSlot else 60
    val (isOccupied, suggestedStart, suggestedDuration) = when (matchedRow) {
      is TimeBlockTimelineRow.EmptySlot -> {
        val start = if (
          clampedMinute in matchedRow.slotStart until matchedRow.slotEnd &&
          matchedRow.slotEnd - clampedMinute >= TimeBlockItem.MIN_DURATION_MINUTES
        ) {
          clampedMinute
        } else {
          matchedRow.slotStart
        }
        val room = (matchedRow.slotEnd - start).coerceAtLeast(TimeBlockItem.MIN_DURATION_MINUTES)
        Triple(false, start, preferredDuration.coerceAtMost(room))
      }
      is TimeBlockTimelineRow.OccupiedSpan -> {
        val nextFree = nextAvailableStartMinute(
          dayBlocks = dayBlocks,
          preferredStartMinute = clampedMinute,
          durationMinutes = preferredDuration.coerceAtMost(60),
          dayEndMinute = safeDayEnd,
        ) ?: clampedMinute.coerceIn(0, 1435)
        Triple(true, nextFree, preferredDuration.coerceAtMost(60))
      }
    }

    return JumpTargetResolution(
      targetMinute = clampedMinute,
      rowIndex = matchedIndex,
      rowKey = matchedRow.rowKey,
      isOccupied = isOccupied,
      suggestedBlockStartMinute = suggestedStart,
      suggestedBlockDurationMinutes = suggestedDuration,
    )
  }
}

