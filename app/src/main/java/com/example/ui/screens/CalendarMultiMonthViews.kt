package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.ui.components.EditorialTaskCard
import com.example.ui.components.priorityAccentColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val SUMMARY_DAY_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat =
    SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
}

private val REUSABLE_KEY_CALENDAR = object : ThreadLocal<Calendar>() {
  override fun initialValue(): Calendar = Calendar.getInstance()
}

@Immutable
data class CalendarDayKey(
  val year: Int,
  val month: Int, // 0-based (0 = January .. 11 = December)
  val dayOfMonth: Int,
) : Comparable<CalendarDayKey> {

  override fun compareTo(other: CalendarDayKey): Int {
    if (year != other.year) return year.compareTo(other.year)
    if (month != other.month) return month.compareTo(other.month)
    return dayOfMonth.compareTo(other.dayOfMonth)
  }

  /**
   * Days since 1970-01-01 using Howard Hinnant's O(1) proleptic Gregorian formula.
   * Zero object allocations.
   */
  fun epochDay(): Long {
    val m1 = month + 1
    val y = year - (if (m1 <= 2) 1 else 0)
    val era = if (y >= 0) y / 400 else (y - 399) / 400
    val yoe = y - era * 400
    val doy = (153 * (m1 + (if (m1 > 2) -3 else 9)) + 2) / 5 + dayOfMonth - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era.toLong() * 146097L + doe.toLong() - 719468L
  }

  /** Monday = 0 .. Sunday = 6. */
  fun weekdayMondayFirst(): Int {
    // 1970-01-01 (epochDay 0) was a Thursday (index 3 in Mon=0..Sun=6).
    val mod = (epochDay() + 3L) % 7L
    return if (mod < 0L) (mod + 7L).toInt() else mod.toInt()
  }

  /** Sunday = 0 .. Saturday = 6. */
  fun weekdaySundayFirst(): Int {
    // 1970-01-01 (epochDay 0) was a Thursday (index 4 in Sun=0..Sat=6).
    val mod = (epochDay() + 4L) % 7L
    return if (mod < 0L) (mod + 7L).toInt() else mod.toInt()
  }

  fun toMillis(hour: Int = 9, minute: Int = 0): Long {
    return (REUSABLE_KEY_CALENDAR.get() ?: Calendar.getInstance()).apply {
      set(year, month, dayOfMonth, hour, minute, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  }

  fun shiftDays(delta: Int): CalendarDayKey {
    if (delta == 0) return this
    return fromEpochDay(epochDay() + delta.toLong())
  }

  fun shiftMonths(delta: Int): CalendarDayKey {
    if (delta == 0) return this
    val totalMonths = year * 12 + month + delta
    val newYear = if (totalMonths >= 0) totalMonths / 12 else (totalMonths - 11) / 12
    val newMonth = ((totalMonths % 12) + 12) % 12
    val maxDay = daysInMonth(newYear, newMonth)
    return CalendarDayKey(
      year = newYear,
      month = newMonth,
      dayOfMonth = dayOfMonth.coerceAtMost(maxDay),
    )
  }

  companion object {
    fun fromEpochDay(epochDay: Long): CalendarDayKey {
      val z = epochDay + 719468L
      val era = if (z >= 0L) z / 146097L else (z - 146096L) / 146097L
      val doe = z - era * 146097L
      val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
      val y = (yoe + era * 400L).toInt()
      val doy = (doe - (365L * yoe + yoe / 4L - yoe / 100L)).toInt()
      val mp = (5 * doy + 2) / 153
      val d = doy - (153 * mp + 2) / 5 + 1
      val m1 = mp + (if (mp < 10) 3 else -9)
      val finalYear = y + (if (m1 <= 2) 1 else 0)
      return CalendarDayKey(year = finalYear, month = m1 - 1, dayOfMonth = d)
    }

    fun isLeapYear(year: Int): Boolean =
      (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInMonth(year: Int, month0: Int): Int = when (month0) {
      Calendar.FEBRUARY -> if (isLeapYear(year)) 29 else 28
      Calendar.APRIL, Calendar.JUNE, Calendar.SEPTEMBER, Calendar.NOVEMBER -> 30
      else -> 31
    }
  }
}

fun dayKeyFromMillis(millis: Long, reusableCalendar: Calendar? = null): CalendarDayKey {
  val cal = (reusableCalendar ?: Calendar.getInstance()).apply { timeInMillis = millis }
  return CalendarDayKey(
    year = cal.get(Calendar.YEAR),
    month = cal.get(Calendar.MONTH),
    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
  )
}

@Immutable
data class CalendarDaySummary(
  val tasks: List<TaskItem> = emptyList(),
  val activeCount: Int = 0,
  val highestActivePriority: TaskPriority? = null,
)

@Immutable
data class CalendarTasksIndex(
  val byDay: Map<CalendarDayKey, CalendarDaySummary> = emptyMap(),
) {
  fun tasksFor(day: CalendarDayKey): List<TaskItem> = byDay[day]?.tasks.orEmpty()
}

@Immutable
private data class MiniMonthSpec(
  val year: Int,
  val month: Int,
  val title: String,
  val leadingBlanks: Int,
  val daysInMonth: Int,
)

private val WEEKDAY_INITIALS = listOf("S", "M", "T", "W", "T", "F", "S")

@Composable
fun MultiMonthOverviewGrid(
  monthCount: Int,
  anchorDay: CalendarDayKey,
  selectedDay: CalendarDayKey,
  todayKey: CalendarDayKey,
  tasksIndex: CalendarTasksIndex,
  onSelectDay: (CalendarDayKey) -> Unit,
  onOpenMonth: (CalendarDayKey) -> Unit,
  onOpenDayTimeline: (CalendarDayKey) -> Unit,
  onAddTaskForDay: (CalendarDayKey) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onEditTask: (TaskItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val monthSpecs = remember(anchorDay.year, anchorDay.month, monthCount) {
    val startKey = if (monthCount == 12) {
      CalendarDayKey(anchorDay.year, Calendar.JANUARY, 1)
    } else {
      CalendarDayKey(anchorDay.year, anchorDay.month, 1)
    }
    val symbols = DateFormatSymbols.getInstance(Locale.getDefault())
    val monthNames = symbols.shortMonths
    val fullMonthNames = symbols.months
    (0 until monthCount).map { offset ->
      val firstOfMonth = startKey.shiftMonths(offset)
      val y = firstOfMonth.year
      val m = firstOfMonth.month
      val blanks = firstOfMonth.weekdaySundayFirst()
      val days = CalendarDayKey.daysInMonth(y, m)
      val title = if (monthCount <= 3) {
        "${fullMonthNames[m]} $y"
      } else {
        "${monthNames[m]} $y"
      }
      MiniMonthSpec(
        year = y,
        month = m,
        title = title,
        leadingBlanks = blanks,
        daysInMonth = days,
      )
    }
  }

  val selectedDayTasks = remember(selectedDay, tasksIndex) {
    tasksIndex.tasksFor(selectedDay)
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val columns = when {
      monthCount == 3 && maxWidth >= 760.dp -> 3
      monthCount == 3 && maxWidth >= 520.dp -> 2
      monthCount == 3 -> 1
      monthCount == 6 && maxWidth >= 760.dp -> 3
      monthCount == 6 -> 2
      maxWidth >= 960.dp -> 4
      maxWidth >= 600.dp -> 3
      else -> 2
    }

    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item(
        key = "selected_day_summary",
        span = { GridItemSpan(columns) },
        contentType = "selected_summary",
      ) {
        SelectedDayQuickSummaryCard(
          selectedDay = selectedDay,
          todayKey = todayKey,
          dayTasks = selectedDayTasks,
          onOpenDayTimeline = { onOpenDayTimeline(selectedDay) },
          onAddTask = { onAddTaskForDay(selectedDay) },
          onToggleTaskComplete = onToggleTaskComplete,
          onEditTask = onEditTask,
        )
      }

      items(
        items = monthSpecs,
        key = { "${it.year}_${it.month}" },
        contentType = { "mini_month" },
      ) { spec ->
        val todayDayInMonth = if (todayKey.year == spec.year && todayKey.month == spec.month) {
          todayKey.dayOfMonth
        } else -1
        val selectedDayInMonth = if (selectedDay.year == spec.year && selectedDay.month == spec.month) {
          selectedDay.dayOfMonth
        } else -1
        MiniMonthCard(
          spec = spec,
          selectedDayInMonth = selectedDayInMonth,
          todayDayInMonth = todayDayInMonth,
          isCurrentMonth = todayDayInMonth > 0,
          tasksIndex = tasksIndex,
          compactDensity = monthCount >= 6,
          onSelectDay = onSelectDay,
          onOpenMonth = onOpenMonth,
        )
      }
    }
  }
}

@Composable
private fun MiniMonthCard(
  spec: MiniMonthSpec,
  selectedDayInMonth: Int,
  todayDayInMonth: Int,
  isCurrentMonth: Boolean,
  tasksIndex: CalendarTasksIndex,
  compactDensity: Boolean,
  onSelectDay: (CalendarDayKey) -> Unit,
  onOpenMonth: (CalendarDayKey) -> Unit,
) {
  val baseLabelStyle = MaterialTheme.typography.labelSmall
  val cellTextNormal = remember(baseLabelStyle, compactDensity) {
    baseLabelStyle.copy(
      fontFamily = JetBrainsMonoFontFamily,
      fontSize = if (compactDensity) 10.sp else 11.sp,
      fontWeight = FontWeight.Medium,
    )
  }
  val cellTextBold = remember(baseLabelStyle, compactDensity) {
    baseLabelStyle.copy(
      fontFamily = JetBrainsMonoFontFamily,
      fontSize = if (compactDensity) 10.sp else 11.sp,
      fontWeight = FontWeight.Bold,
    )
  }

  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("mini_month_${spec.year}_${spec.month}"),
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clickable { onOpenMonth(CalendarDayKey(spec.year, spec.month, 1)) }
          .padding(horizontal = 4.dp),
      ) {
        Text(
          text = spec.title,
          style = MaterialTheme.typography.titleSmall,
          color = if (isCurrentMonth) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onBackground
          },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Month",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Row(modifier = Modifier.fillMaxWidth()) {
        WEEKDAY_INITIALS.forEach { initial ->
          Text(
            text = initial,
            style = baseLabelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      val totalCells = spec.leadingBlanks + spec.daysInMonth
      val rowCount = (totalCells + 6) / 7
      val cellHeight = if (compactDensity) 26.dp else 34.dp

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (row in 0 until rowCount) {
          Row(modifier = Modifier.fillMaxWidth()) {
            for (col in 0 until 7) {
              val index = row * 7 + col
              val dayNum = index - spec.leadingBlanks + 1
              if (dayNum < 1 || dayNum > spec.daysInMonth) {
                Spacer(modifier = Modifier.weight(1f).height(cellHeight))
              } else {
                val cellKey = CalendarDayKey(spec.year, spec.month, dayNum)
                val summary = tasksIndex.byDay[cellKey]
                val isToday = todayDayInMonth == dayNum
                val isSelected = selectedDayInMonth == dayNum
                MiniMonthDayCell(
                  cellKey = cellKey,
                  dayLabel = dayNum.toString(),
                  isToday = isToday,
                  isSelected = isSelected,
                  activeCount = summary?.activeCount ?: 0,
                  hasTasks = summary != null && summary.tasks.isNotEmpty(),
                  highestPriority = summary?.highestActivePriority,
                  compactDensity = compactDensity,
                  cellHeight = cellHeight,
                  textStyle = if (isToday || isSelected) cellTextBold else cellTextNormal,
                  onSelectDay = onSelectDay,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MiniMonthDayCell(
  cellKey: CalendarDayKey,
  dayLabel: String,
  isToday: Boolean,
  isSelected: Boolean,
  activeCount: Int,
  hasTasks: Boolean,
  highestPriority: TaskPriority?,
  compactDensity: Boolean,
  cellHeight: androidx.compose.ui.unit.Dp,
  textStyle: androidx.compose.ui.text.TextStyle,
  onSelectDay: (CalendarDayKey) -> Unit,
  modifier: Modifier = Modifier,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val cellBg = when {
    isSelected -> primaryColor
    isToday -> MaterialTheme.colorScheme.primaryContainer
    activeCount >= 3 -> primaryColor.copy(alpha = 0.22f)
    activeCount in 1..2 -> primaryColor.copy(alpha = 0.10f)
    hasTasks -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    else -> androidx.compose.ui.graphics.Color.Transparent
  }
  val textColor = when {
    isSelected -> MaterialTheme.colorScheme.onPrimary
    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
    else -> MaterialTheme.colorScheme.onBackground
  }
  val dotColor = when {
    compactDensity || isSelected -> androidx.compose.ui.graphics.Color.Transparent
    highestPriority != null -> priorityAccentColor(highestPriority)
    hasTasks -> MaterialTheme.colorScheme.secondary
    else -> androidx.compose.ui.graphics.Color.Transparent
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .height(cellHeight)
      .padding(1.dp)
      .drawBehind {
        val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        if (cellBg != androidx.compose.ui.graphics.Color.Transparent) {
          drawRoundRect(color = cellBg, cornerRadius = corner)
        }
        if (isToday && !isSelected) {
          drawRoundRect(
            color = primaryColor,
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx()),
          )
        }
        if (dotColor != androidx.compose.ui.graphics.Color.Transparent) {
          drawCircle(
            color = dotColor,
            radius = 2.dp.toPx(),
            center = Offset(size.width / 2f, size.height - 4.5.dp.toPx()),
          )
        }
      }
      .clickable { onSelectDay(cellKey) },
  ) {
    Text(
      text = dayLabel,
      style = textStyle,
      color = textColor,
      maxLines = 1,
      modifier = if (!compactDensity && dotColor != androidx.compose.ui.graphics.Color.Transparent) {
        Modifier.padding(bottom = 3.dp)
      } else {
        Modifier
      },
    )
  }
}

@Composable
private fun SelectedDayQuickSummaryCard(
  selectedDay: CalendarDayKey,
  todayKey: CalendarDayKey,
  dayTasks: List<TaskItem>,
  onOpenDayTimeline: () -> Unit,
  onAddTask: () -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onEditTask: (TaskItem) -> Unit,
) {
  val dateText = remember(selectedDay, todayKey) {
    val fmt = SUMMARY_DAY_FORMAT.get() ?: SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
    val label = fmt.format(Date(selectedDay.toMillis()))
    if (selectedDay == todayKey) "Today · $label" else label
  }

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (dayTasks.isEmpty()) {
              "No tasks scheduled on this date"
            } else {
              val active = dayTasks.count { !it.completed }
              "${dayTasks.size} scheduled · $active active"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TextButton(
            onClick = onOpenDayTimeline,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("1D", maxLines = 1)
          }
          OutlinedButton(
            onClick = onAddTask,
            modifier = Modifier.heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add", maxLines = 1)
          }
        }
      }

      if (dayTasks.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          dayTasks.take(3).forEach { task ->
            EditorialTaskCard(
              task = task,
              onToggleComplete = { onToggleTaskComplete(task) },
              onClick = { onEditTask(task) },
            )
          }
          if (dayTasks.size > 3) {
            Text(
              text = "+${dayTasks.size - 3} more — tap 1D to view full day schedule",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }
  }
}
