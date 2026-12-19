package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt

enum class LedgerEntryType(
  val label: String,
  val shortLabel: String,
  val counterpartyLabel: String,
  val isOutflow: Boolean,
) {
  LEND("Lend", "Lent", "Lent to", true),
  BORROW("Borrow", "Borrowed", "Borrowed from", false),
  LEASE("Lease", "Leased", "Leased to", true),
  RENT("Rent", "Rented", "Rented with", false);

  companion object {
    fun fromRaw(raw: String?): LedgerEntryType = when (raw?.trim()?.uppercase(Locale.US)) {
      "BORROW" -> BORROW
      "LEASE" -> LEASE
      "RENT" -> RENT
      else -> LEND
    }
  }
}

enum class LedgerItemKind(val label: String) {
  MONEY("Money"),
  ITEM("Item");

  companion object {
    fun fromRaw(raw: String?): LedgerItemKind =
      if (raw?.trim()?.uppercase(Locale.US) == "ITEM") ITEM else MONEY
  }
}

enum class LedgerStatus(val label: String) {
  ACTIVE("Active"),
  RETURNED("Returned");

  companion object {
    fun fromRaw(raw: String?): LedgerStatus =
      if (raw?.trim()?.uppercase(Locale.US) == "RETURNED") RETURNED else ACTIVE
  }
}

enum class LedgerPaymentCycle(val label: String) {
  ONE_TIME("One-time"),
  MONTHLY("Monthly"),
  YEARLY("Yearly");

  companion object {
    fun fromRaw(raw: String?): LedgerPaymentCycle = when (raw?.trim()?.uppercase(Locale.US)) {
      "MONTHLY" -> MONTHLY
      "YEARLY" -> YEARLY
      else -> ONE_TIME
    }
  }
}

enum class LedgerInterestType(val label: String) {
  SIMPLE("Simple"),
  COMPOUND("Compound");

  companion object {
    fun fromRaw(raw: String?): LedgerInterestType =
      if (raw?.trim()?.uppercase(Locale.US) == "COMPOUND") COMPOUND else SIMPLE
  }
}

enum class LedgerInterestPeriod(val label: String) {
  MONTHLY("Monthly"),
  YEARLY("Yearly");

  companion object {
    fun fromRaw(raw: String?): LedgerInterestPeriod =
      if (raw?.trim()?.uppercase(Locale.US) == "YEARLY") YEARLY else MONTHLY
  }
}

enum class LedgerCalendarEventKind(val label: String) {
  START("Started"),
  DUE("Due"),
  PAYMENT("Payment"),
  RETURNED("Returned"),
}

enum class LedgerReminderStage(val label: String) {
  D7("7 days before"),
  D3("3 days before"),
  D1("1 day before"),
  H12("12 hours before"),
  DUE_DAY("On due day"),
}

@Keep
@IgnoreExtraProperties
@Immutable
data class LedgerEntryItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val type: String = LedgerEntryType.LEND.name,
  val itemKind: String = LedgerItemKind.MONEY.name,
  val title: String = "",
  val counterparty: String = "",
  val notes: String = "",
  val principalAmount: Double = 0.0,
  val currencySymbol: String? = null,
  val startDateKey: String = "",
  val dueDateKey: String = "",
  val dueTimeMinutes: Int? = null,
  val dueAtMillis: Long = 0L,
  val returnedDateKey: String? = null,
  val status: String = LedgerStatus.ACTIVE.name,
  val paymentCycle: String = LedgerPaymentCycle.ONE_TIME.name,
  val interestEnabled: Boolean = false,
  val interestType: String = LedgerInterestType.SIMPLE.name,
  val interestRatePercent: Double = 0.0,
  val interestRatePeriod: String = LedgerInterestPeriod.MONTHLY.name,
  val compoundFrequency: String = LedgerInterestPeriod.MONTHLY.name,
  val reminderEnabled: Boolean = true,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  val entryType: LedgerEntryType
    get() = LedgerEntryType.fromRaw(type)

  val kind: LedgerItemKind
    get() = LedgerItemKind.fromRaw(itemKind)

  val entryStatus: LedgerStatus
    get() = LedgerStatus.fromRaw(status)

  val cycle: LedgerPaymentCycle
    get() = LedgerPaymentCycle.fromRaw(paymentCycle)

  val interestCalcType: LedgerInterestType
    get() = LedgerInterestType.fromRaw(interestType)

  val ratePeriod: LedgerInterestPeriod
    get() = LedgerInterestPeriod.fromRaw(interestRatePeriod)

  val compoundPeriod: LedgerInterestPeriod
    get() = LedgerInterestPeriod.fromRaw(compoundFrequency)

  val isReturned: Boolean
    get() = entryStatus == LedgerStatus.RETURNED

  companion object {
    const val MAX_TITLE_LENGTH = 140
    const val MAX_COUNTERPARTY_LENGTH = 100
    const val MAX_NOTES_LENGTH = 1000
    const val MAX_CURRENCY_LENGTH = 8
    const val MAX_PRINCIPAL_AMOUNT = 1_000_000_000_000.0
    const val MAX_INTEREST_RATE = 1000.0
    const val DEFAULT_DEADLINE_MINUTE = 1439 // 11:59 PM

    val CURRENCY_PRESETS = listOf("", "$", "₹", "€", "£", "¥")
    val DAY_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
  }
}

@Immutable
data class LedgerInterestPeriodRow(
  val index: Int,
  val label: String,
  val startDateKey: String,
  val endDateKey: String,
  val openingBalance: Double,
  val interestAmount: Double,
  val closingBalance: Double,
  val isPartial: Boolean,
)

@Immutable
data class LedgerInterestSummary(
  val enabled: Boolean,
  val principal: Double,
  val accruedInterest: Double,
  val totalWithInterest: Double,
  val monthlyRatePercent: Double,
  val annualRatePercent: Double,
  val elapsedDays: Int,
  val elapsedMonths: Double,
  val elapsedYears: Double,
  val effectiveEndDateKey: String,
  val projectedDueInterest: Double,
  val projectedDueTotal: Double,
  val monthlySchedule: List<LedgerInterestPeriodRow>,
  val yearlySchedule: List<LedgerInterestPeriodRow>,
)

@Immutable
data class LedgerCalendarEvent(
  val key: String,
  val entryId: String,
  val dayKey: String,
  val kind: LedgerCalendarEventKind,
  val label: String,
  val entry: LedgerEntryItem,
)

@Immutable
data class LedgerReminderCheckpoint(
  val dedupKey: String,
  val entryId: String,
  val targetDateKey: String,
  val isPaymentCycle: Boolean,
  val stage: LedgerReminderStage,
  val stageLabel: String,
  val triggerAtMillis: Long,
  val windowEndMillis: Long,
  val targetDueMillis: Long,
)

object LedgerMathCalculator {
  private const val HOUR_MS = 3_600_000L
  private const val DAY_MS = 86_400_000L

  fun resolveCurrencySymbol(
    entryCurrency: String?,
    defaultCurrencySymbol: String = "",
  ): String {
    val custom = entryCurrency?.trim().orEmpty()
    if (custom.isNotEmpty()) return custom
    return defaultCurrencySymbol.trim()
  }

  fun formatAmount(amount: Double, currencySymbol: String = ""): String {
    val safe = if (amount.isFinite()) amount else 0.0
    val rounded = round2(safe)
    val isWhole = abs(rounded - round(rounded)) < 0.0001
    val pattern = if (isWhole) "#,##0" else "#,##0.00"
    val formatter = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
    val formatted = formatter.format(rounded)
    val sym = currencySymbol.trim()
    if (sym.isEmpty()) return formatted
    return if (sym.length > 2) "$sym $formatted" else "$sym$formatted"
  }

  fun minutesToTimeLabel(minuteOfDay: Int?): String {
    if (minuteOfDay == null) return ""
    val clamped = minuteOfDay.coerceIn(0, 1439)
    val h24 = clamped / 60
    val m = clamped % 60
    val suffix = if (h24 >= 12) "PM" else "AM"
    val h12 = when (h24 % 12) {
      0 -> 12
      else -> h24 % 12
    }
    return String.format(Locale.US, "%d:%02d %s", h12, m, suffix)
  }

  fun computeDueAtMillis(
    dueDateKey: String,
    dueTimeMinutes: Int?,
    fallbackDayKey: String = todayDayKey(),
  ): Long {
    val parsed = parseDayKey(dueDateKey) ?: parseDayKey(fallbackDayKey)
    val cal = Calendar.getInstance()
    if (parsed != null) {
      cal.set(parsed.first, parsed.second, parsed.third)
    }
    val clampedMin = (dueTimeMinutes ?: LedgerEntryItem.DEFAULT_DEADLINE_MINUTE).coerceIn(0, 1439)
    cal.set(Calendar.HOUR_OF_DAY, clampedMin / 60)
    cal.set(Calendar.MINUTE, clampedMin % 60)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
  }

  fun isOverdue(entry: LedgerEntryItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (entry.isReturned) return false
    return entry.dueAtMillis < nowMillis
  }

  fun todayDayKey(nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    return formatDayKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
  }

  fun formatDayKey(year: Int, zeroBasedMonth: Int, dayOfMonth: Int): String {
    return String.format(Locale.US, "%04d-%02d-%02d", year, zeroBasedMonth + 1, dayOfMonth)
  }

  fun parseDayKey(dayKey: String): Triple<Int, Int, Int>? {
    val clean = dayKey.trim()
    if (!LedgerEntryItem.DAY_KEY_REGEX.matches(clean)) return null
    val parts = clean.split('-')
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null
    return Triple(y, m - 1, d)
  }

  fun shiftDayKey(dayKey: String, deltaDays: Int): String {
    val parsed = parseDayKey(dayKey) ?: return dayKey
    val cal = calendarForDay(parsed.first, parsed.second, parsed.third)
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    return formatDayKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
  }

  private fun calendarForDay(year: Int, zeroBasedMonth: Int, dayOfMonth: Int): Calendar {
    return Calendar.getInstance().apply {
      clear()
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, zeroBasedMonth)
      set(Calendar.DAY_OF_MONTH, dayOfMonth)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
  }

  private fun dayKeyToCalendar(dayKey: String): Calendar? {
    val (y, m, d) = parseDayKey(dayKey) ?: return null
    return calendarForDay(y, m, d)
  }

  private fun addMonthsClamped(base: Calendar, months: Int): Calendar {
    val targetYear = base.get(Calendar.YEAR)
    val targetMonth = base.get(Calendar.MONTH) + months
    val origDay = base.get(Calendar.DAY_OF_MONTH)
    val firstOfTarget = calendarForDay(targetYear, targetMonth, 1)
    val lastDay = firstOfTarget.getActualMaximum(Calendar.DAY_OF_MONTH)
    firstOfTarget.set(Calendar.DAY_OF_MONTH, min(origDay, lastDay))
    return firstOfTarget
  }

  private fun dayKeyToEpochDays(dayKey: String): Long {
    val (y, m, d) = parseDayKey(dayKey) ?: return 0L
    // Pure integer civil-day calculation (Howard Hinnant's algorithm) — DST-safe
    val yearAdj = y - if (m + 1 <= 2) 1 else 0
    val era = if (yearAdj >= 0) yearAdj / 400 else (yearAdj - 399) / 400
    val yoe = yearAdj - era * 400
    val mp = (m + 1) + if (m + 1 > 2) -3 else 9
    val doy = (153 * mp + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era.toLong() * 146097L + doe.toLong() - 719468L
  }

  fun daysBetweenDayKeys(startKey: String, endKey: String): Int {
    val diff = dayKeyToEpochDays(endKey) - dayKeyToEpochDays(startKey)
    return max(0L, diff).toInt()
  }

  fun computeExactMonthsElapsed(startKey: String, endKey: String): Double {
    val start = dayKeyToCalendar(startKey) ?: return 0.0
    val end = dayKeyToCalendar(endKey) ?: return 0.0
    if (end.timeInMillis <= start.timeInMillis) return 0.0

    var fullMonths =
      (end.get(Calendar.YEAR) - start.get(Calendar.YEAR)) * 12 +
        (end.get(Calendar.MONTH) - start.get(Calendar.MONTH))
    var anchor = addMonthsClamped(start, fullMonths)
    if (anchor.timeInMillis > end.timeInMillis) {
      fullMonths -= 1
      anchor = addMonthsClamped(start, fullMonths)
    }
    val nextAnchor = addMonthsClamped(start, fullMonths + 1)
    val spanMs = max(DAY_MS, nextAnchor.timeInMillis - anchor.timeInMillis).toDouble()
    val frac = ((end.timeInMillis - anchor.timeInMillis).toDouble() / spanMs).coerceIn(0.0, 1.0)
    return max(0.0, fullMonths + frac)
  }

  fun computeInterestForDates(
    principal: Double,
    ratePercent: Double,
    ratePeriod: LedgerInterestPeriod,
    interestType: LedgerInterestType,
    compoundFrequency: LedgerInterestPeriod,
    startDateKey: String,
    endDateKey: String,
  ): Double {
    if (principal <= 0.0 || ratePercent <= 0.0) return 0.0
    val elapsedMonths = computeExactMonthsElapsed(startDateKey, endDateKey)
    if (elapsedMonths <= 0.0) return 0.0
    val elapsedYears = elapsedMonths / 12.0
    val monthlyRate = if (ratePeriod == LedgerInterestPeriod.MONTHLY) ratePercent / 100.0 else ratePercent / 1200.0
    val annualRate = if (ratePeriod == LedgerInterestPeriod.YEARLY) ratePercent / 100.0 else (ratePercent * 12.0) / 100.0

    val rawInterest = if (interestType == LedgerInterestType.SIMPLE) {
      if (ratePeriod == LedgerInterestPeriod.MONTHLY) {
        principal * monthlyRate * elapsedMonths
      } else {
        principal * annualRate * elapsedYears
      }
    } else {
      if (compoundFrequency == LedgerInterestPeriod.MONTHLY) {
        principal * ((1.0 + monthlyRate).pow(elapsedMonths) - 1.0)
      } else {
        principal * ((1.0 + annualRate).pow(elapsedYears) - 1.0)
      }
    }
    return max(0.0, round2(rawInterest))
  }

  fun computeInterestSchedule(
    entry: LedgerEntryItem,
    asOfDateKey: String = todayDayKey(),
  ): LedgerInterestSummary {
    val principal = if (entry.principalAmount.isFinite()) max(0.0, entry.principalAmount) else 0.0
    val rate = if (entry.interestRatePercent.isFinite()) max(0.0, entry.interestRatePercent) else 0.0
    val effectiveEndDateKey = if (entry.isReturned && !entry.returnedDateKey.isNullOrBlank()) {
      entry.returnedDateKey
    } else {
      asOfDateKey
    }

    val monthlyRatePercent = if (entry.ratePeriod == LedgerInterestPeriod.MONTHLY) {
      rate
    } else {
      round4(rate / 12.0)
    }
    val annualRatePercent = if (entry.ratePeriod == LedgerInterestPeriod.YEARLY) {
      rate
    } else {
      round4(rate * 12.0)
    }

    val elapsedDays = daysBetweenDayKeys(entry.startDateKey, effectiveEndDateKey)
    val elapsedMonths = round2(computeExactMonthsElapsed(entry.startDateKey, effectiveEndDateKey))
    val elapsedYears = round2(computeExactMonthsElapsed(entry.startDateKey, effectiveEndDateKey) / 12.0)

    if (!entry.interestEnabled || principal <= 0.0 || rate <= 0.0) {
      return LedgerInterestSummary(
        enabled = entry.interestEnabled,
        principal = principal,
        accruedInterest = 0.0,
        totalWithInterest = principal,
        monthlyRatePercent = monthlyRatePercent,
        annualRatePercent = annualRatePercent,
        elapsedDays = elapsedDays,
        elapsedMonths = elapsedMonths,
        elapsedYears = elapsedYears,
        effectiveEndDateKey = effectiveEndDateKey,
        projectedDueInterest = 0.0,
        projectedDueTotal = principal,
        monthlySchedule = emptyList(),
        yearlySchedule = emptyList(),
      )
    }

    val accruedInterest = computeInterestForDates(
      principal = principal,
      ratePercent = rate,
      ratePeriod = entry.ratePeriod,
      interestType = entry.interestCalcType,
      compoundFrequency = entry.compoundPeriod,
      startDateKey = entry.startDateKey,
      endDateKey = effectiveEndDateKey,
    )
    val totalWithInterest = round2(principal + accruedInterest)

    val projectedDueInterest = computeInterestForDates(
      principal = principal,
      ratePercent = rate,
      ratePeriod = entry.ratePeriod,
      interestType = entry.interestCalcType,
      compoundFrequency = entry.compoundPeriod,
      startDateKey = entry.startDateKey,
      endDateKey = entry.dueDateKey,
    )
    val projectedDueTotal = round2(principal + projectedDueInterest)

    val scheduleEndKey = if (entry.isReturned && !entry.returnedDateKey.isNullOrBlank()) {
      entry.returnedDateKey
    } else if (entry.dueDateKey > effectiveEndDateKey) {
      entry.dueDateKey
    } else {
      effectiveEndDateKey
    }

    val startCal = dayKeyToCalendar(entry.startDateKey) ?: Calendar.getInstance()
    val scheduleEndCal = dayKeyToCalendar(scheduleEndKey) ?: startCal
    val monthLabelFormat = SimpleDateFormat("MMM yyyy", Locale.US)

    // Monthly breakdown (max 60)
    val monthlySchedule = mutableListOf<LedgerInterestPeriodRow>()
    var prevInterest = 0.0
    var prevBalance = principal
    var cursorCal = startCal
    for (m in 1..60) {
      if (cursorCal.timeInMillis >= scheduleEndCal.timeInMillis) break
      val nextMonthCal = addMonthsClamped(startCal, m)
      val isPartial = nextMonthCal.timeInMillis > scheduleEndCal.timeInMillis
      val rowEndCal = if (isPartial) scheduleEndCal else nextMonthCal
      val rowStartKey = formatDayKey(cursorCal.get(Calendar.YEAR), cursorCal.get(Calendar.MONTH), cursorCal.get(Calendar.DAY_OF_MONTH))
      val rowEndKey = formatDayKey(rowEndCal.get(Calendar.YEAR), rowEndCal.get(Calendar.MONTH), rowEndCal.get(Calendar.DAY_OF_MONTH))
      val cumulativeInterest = computeInterestForDates(
        principal = principal,
        ratePercent = rate,
        ratePeriod = entry.ratePeriod,
        interestType = entry.interestCalcType,
        compoundFrequency = entry.compoundPeriod,
        startDateKey = entry.startDateKey,
        endDateKey = rowEndKey,
      )
      val periodInterest = max(0.0, round2(cumulativeInterest - prevInterest))
      val closingBalance = round2(principal + cumulativeInterest)
      val label = "Month $m · ${monthLabelFormat.format(cursorCal.time)}"
      monthlySchedule += LedgerInterestPeriodRow(
        index = m,
        label = label,
        startDateKey = rowStartKey,
        endDateKey = rowEndKey,
        openingBalance = prevBalance,
        interestAmount = periodInterest,
        closingBalance = closingBalance,
        isPartial = isPartial,
      )
      prevInterest = cumulativeInterest
      prevBalance = closingBalance
      cursorCal = rowEndCal
    }

    // Yearly breakdown (max 25)
    val yearlySchedule = mutableListOf<LedgerInterestPeriodRow>()
    var prevYrInterest = 0.0
    var prevYrBalance = principal
    var yrCursorCal = startCal
    for (y in 1..25) {
      if (yrCursorCal.timeInMillis >= scheduleEndCal.timeInMillis) break
      val nextYearCal = addMonthsClamped(startCal, y * 12)
      val isPartial = nextYearCal.timeInMillis > scheduleEndCal.timeInMillis
      val rowEndCal = if (isPartial) scheduleEndCal else nextYearCal
      val rowStartKey = formatDayKey(yrCursorCal.get(Calendar.YEAR), yrCursorCal.get(Calendar.MONTH), yrCursorCal.get(Calendar.DAY_OF_MONTH))
      val rowEndKey = formatDayKey(rowEndCal.get(Calendar.YEAR), rowEndCal.get(Calendar.MONTH), rowEndCal.get(Calendar.DAY_OF_MONTH))
      val cumulativeInterest = computeInterestForDates(
        principal = principal,
        ratePercent = rate,
        ratePeriod = entry.ratePeriod,
        interestType = entry.interestCalcType,
        compoundFrequency = entry.compoundPeriod,
        startDateKey = entry.startDateKey,
        endDateKey = rowEndKey,
      )
      val periodInterest = max(0.0, round2(cumulativeInterest - prevYrInterest))
      val closingBalance = round2(principal + cumulativeInterest)
      val label = "Year $y · ${yrCursorCal.get(Calendar.YEAR)}"
      yearlySchedule += LedgerInterestPeriodRow(
        index = y,
        label = label,
        startDateKey = rowStartKey,
        endDateKey = rowEndKey,
        openingBalance = prevYrBalance,
        interestAmount = periodInterest,
        closingBalance = closingBalance,
        isPartial = isPartial,
      )
      prevYrInterest = cumulativeInterest
      prevYrBalance = closingBalance
      yrCursorCal = rowEndCal
    }

    return LedgerInterestSummary(
      enabled = true,
      principal = principal,
      accruedInterest = accruedInterest,
      totalWithInterest = totalWithInterest,
      monthlyRatePercent = monthlyRatePercent,
      annualRatePercent = annualRatePercent,
      elapsedDays = elapsedDays,
      elapsedMonths = elapsedMonths,
      elapsedYears = elapsedYears,
      effectiveEndDateKey = effectiveEndDateKey,
      projectedDueInterest = projectedDueInterest,
      projectedDueTotal = projectedDueTotal,
      monthlySchedule = monthlySchedule,
      yearlySchedule = yearlySchedule,
    )
  }

  fun getPaymentCycleDates(
    entry: LedgerEntryItem,
    rangeStartKey: String,
    rangeEndKey: String,
  ): List<String> {
    if (entry.cycle == LedgerPaymentCycle.ONE_TIME) return emptyList()
    val startCal = dayKeyToCalendar(entry.startDateKey) ?: return emptyList()
    val stepMonths = if (entry.cycle == LedgerPaymentCycle.MONTHLY) 1 else 12
    val maxDateKey = if (entry.isReturned && !entry.returnedDateKey.isNullOrBlank()) {
      if (entry.returnedDateKey < rangeEndKey) entry.returnedDateKey else rangeEndKey
    } else {
      if (entry.dueDateKey < rangeEndKey) entry.dueDateKey else rangeEndKey
    }

    val dates = mutableListOf<String>()
    for (i in 1..240) {
      val nextCal = addMonthsClamped(startCal, i * stepMonths)
      val dk = formatDayKey(nextCal.get(Calendar.YEAR), nextCal.get(Calendar.MONTH), nextCal.get(Calendar.DAY_OF_MONTH))
      if (dk > maxDateKey) break
      if (dk >= rangeStartKey && dk != entry.dueDateKey) {
        dates += dk
      }
    }
    return dates
  }

  fun buildCalendarEventsByDay(
    entries: List<LedgerEntryItem>,
    rangeStartKey: String,
    rangeEndKey: String,
  ): Map<String, List<LedgerCalendarEvent>> {
    val byDay = linkedMapOf<String, MutableList<LedgerCalendarEvent>>()
    fun pushEvent(evt: LedgerCalendarEvent) {
      byDay.getOrPut(evt.dayKey) { mutableListOf() }.add(evt)
    }

    for (entry in entries) {
      val typeLabel = entry.entryType.shortLabel
      if (entry.startDateKey in rangeStartKey..rangeEndKey) {
        pushEvent(
          LedgerCalendarEvent(
            key = "${entry.id}_start_${entry.startDateKey}",
            entryId = entry.id,
            dayKey = entry.startDateKey,
            kind = LedgerCalendarEventKind.START,
            label = "$typeLabel started",
            entry = entry,
          ),
        )
      }
      if (entry.dueDateKey in rangeStartKey..rangeEndKey) {
        pushEvent(
          LedgerCalendarEvent(
            key = "${entry.id}_due_${entry.dueDateKey}",
            entryId = entry.id,
            dayKey = entry.dueDateKey,
            kind = LedgerCalendarEventKind.DUE,
            label = "$typeLabel due",
            entry = entry,
          ),
        )
      }
      for (dk in getPaymentCycleDates(entry, rangeStartKey, rangeEndKey)) {
        val label = if (entry.cycle == LedgerPaymentCycle.MONTHLY) "Monthly payment" else "Yearly payment"
        pushEvent(
          LedgerCalendarEvent(
            key = "${entry.id}_pay_$dk",
            entryId = entry.id,
            dayKey = dk,
            kind = LedgerCalendarEventKind.PAYMENT,
            label = label,
            entry = entry,
          ),
        )
      }
      val returnedKey = entry.returnedDateKey
      if (entry.isReturned && !returnedKey.isNullOrBlank() && returnedKey in rangeStartKey..rangeEndKey) {
        pushEvent(
          LedgerCalendarEvent(
            key = "${entry.id}_ret_$returnedKey",
            entryId = entry.id,
            dayKey = returnedKey,
            kind = LedgerCalendarEventKind.RETURNED,
            label = "Returned",
            entry = entry,
          ),
        )
      }
    }
    return byDay
  }

  fun computeReminderCheckpoints(
    entry: LedgerEntryItem,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<LedgerReminderCheckpoint> {
    if (entry.isReturned || !entry.reminderEnabled) return emptyList()
    val todayKey = todayDayKey(nowMillis)
    val rangeStart = shiftDayKey(todayKey, -1)
    val rangeEnd = shiftDayKey(todayKey, 8)

    val targets = mutableListOf<Pair<String, Boolean>>()
    if (entry.dueDateKey in rangeStart..rangeEnd) {
      targets += entry.dueDateKey to false
    }
    for (dk in getPaymentCycleDates(entry, rangeStart, rangeEnd)) {
      if (targets.none { it.first == dk }) {
        targets += dk to true
      }
    }

    val checkpoints = mutableListOf<LedgerReminderCheckpoint>()
    for ((dateKey, isPaymentCycle) in targets) {
      val dueMillis = computeDueAtMillis(dateKey, entry.dueTimeMinutes, fallbackDayKey = todayKey)
      val dueCal = Calendar.getInstance().apply { timeInMillis = dueMillis }
      val dueDayStart = Calendar.getInstance().apply {
        timeInMillis = dueMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }.timeInMillis
      val dueDayEnd = Calendar.getInstance().apply {
        timeInMillis = dueCal.timeInMillis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
      }.timeInMillis

      val stages = listOf(
        Triple(LedgerReminderStage.D7, LedgerReminderStage.D7.label, dueMillis - 7L * DAY_MS),
        Triple(LedgerReminderStage.D3, LedgerReminderStage.D3.label, dueMillis - 3L * DAY_MS),
        Triple(LedgerReminderStage.D1, LedgerReminderStage.D1.label, dueMillis - 1L * DAY_MS),
        Triple(LedgerReminderStage.H12, LedgerReminderStage.H12.label, dueMillis - 12L * HOUR_MS),
        Triple(LedgerReminderStage.DUE_DAY, LedgerReminderStage.DUE_DAY.label, dueDayStart),
      ).sortedBy { it.third }

      for (i in stages.indices) {
        val (stage, label, triggerAt) = stages[i]
        val windowEnd = if (i + 1 < stages.size) stages[i + 1].third else dueDayEnd
        checkpoints += LedgerReminderCheckpoint(
          dedupKey = "ledger_${entry.id}_${dateKey}_${stage.name}",
          entryId = entry.id,
          targetDateKey = dateKey,
          isPaymentCycle = isPaymentCycle,
          stage = stage,
          stageLabel = label,
          triggerAtMillis = triggerAt,
          windowEndMillis = windowEnd,
          targetDueMillis = dueMillis,
        )
      }
    }
    return checkpoints
  }

  private fun round2(value: Double): Double = round(value * 100.0) / 100.0
  private fun round4(value: Double): Double = round(value * 10_000.0) / 10_000.0
}
