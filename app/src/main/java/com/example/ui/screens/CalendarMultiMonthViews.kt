package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@Immutable
data class CalendarDayKey(
  val year: Int,
  val month: Int,
  val dayOfMonth: Int,
) {
  fun toMillis(hour: Int = 9, minute: Int = 0): Long {
    return Calendar.getInstance().apply {
      set(year, month, dayOfMonth, hour, minute, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  }

  fun shiftDays(delta: Int): CalendarDayKey {
    val cal = Calendar.getInstance().apply {
      set(year, month, dayOfMonth, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
      add(Calendar.DAY_OF_YEAR, delta)
    }
    return CalendarDayKey(
      year = cal.get(Calendar.YEAR),
      month = cal.get(Calendar.MONTH),
      dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
    )
  }

  fun shiftMonths(delta: Int): CalendarDayKey {
    val cal = Calendar.getInstance().apply {
      set(year, month, 1, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
      add(Calendar.MONTH, delta)
      val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
      set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceAtMost(maxDay))
    }
    return CalendarDayKey(
      year = cal.get(Calendar.YEAR),
      month = cal.get(Calendar.MONTH),
      dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
    )
  }
}

fun dayKeyFromMillis(millis: Long): CalendarDayKey {
  val cal = Calendar.getInstance().apply { timeInMillis = millis }
  return CalendarDayKey(
    year = cal.get(Calendar.YEAR),
    month = cal.get(Calendar.MONTH),
    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
  )
}

@Immutable
private data class MiniMonthSpec(
  val year: Int,
  val month: Int,
  val title: String,
  val leadingBlanks: Int,
  val daysInMonth: Int,
)

private val WEEKDAY_INITIALS = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
fun MultiMonthOverviewGrid(
  monthCount: Int,
  anchorDay: CalendarDayKey,
  selectedDay: CalendarDayKey,
  todayKey: CalendarDayKey,
  tasksByDay: Map<CalendarDayKey, List<TaskItem>>,
  onSelectDay: (CalendarDayKey) -> Unit,
  onOpenMonth: (CalendarDayKey) -> Unit,
  onOpenDayTimeline: (CalendarDayKey) -> Unit,
  onAddTaskForDay: (CalendarDayKey) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onEditTask: (TaskItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val monthSpecs = remember(anchorDay.year, anchorDay.month, monthCount) {
    val startYear: Int
    val startMonth: Int
    if (monthCount == 12) {
      startYear = anchorDay.year
      startMonth = Calendar.JANUARY
    } else {
      startYear = anchorDay.year
      startMonth = anchorDay.month
    }
    val monthNames = DateFormatSymbols.getInstance(Locale.getDefault()).shortMonths
    val fullMonthNames = DateFormatSymbols.getInstance(Locale.getDefault()).months
    val cal = Calendar.getInstance()
    (0 until monthCount).map { offset ->
      cal.set(startYear, startMonth, 1, 12, 0, 0)
      cal.set(Calendar.MILLISECOND, 0)
      cal.add(Calendar.MONTH, offset)
      val y = cal.get(Calendar.YEAR)
      val m = cal.get(Calendar.MONTH)
      val firstDow = cal.get(Calendar.DAY_OF_WEEK)
      // Convert Calendar.DAY_OF_WEEK (Sun=1..Sat=7) into Monday-first offset (Mon=0..Sun=6)
      val blanks = (firstDow - Calendar.MONDAY + 7) % 7
      val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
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

  val selectedDayTasks = remember(selectedDay, tasksByDay) {
    tasksByDay[selectedDay].orEmpty()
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
      item(span = { GridItemSpan(columns) }) {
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
      ) { spec ->
        MiniMonthCard(
          spec = spec,
          selectedDay = selectedDay,
          todayKey = todayKey,
          tasksByDay = tasksByDay,
          compactDensity = monthCount >= 6,
          onSelectDay = onSelectDay,
          onOpenMonth = { onOpenMonth(CalendarDayKey(spec.year, spec.month, 1)) },
        )
      }
    }
  }
}

@Composable
private fun MiniMonthCard(
  spec: MiniMonthSpec,
  selectedDay: CalendarDayKey,
  todayKey: CalendarDayKey,
  tasksByDay: Map<CalendarDayKey, List<TaskItem>>,
  compactDensity: Boolean,
  onSelectDay: (CalendarDayKey) -> Unit,
  onOpenMonth: () -> Unit,
) {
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
          .clip(MaterialTheme.shapes.small)
          .clickable(onClick = onOpenMonth)
          .padding(horizontal = 4.dp),
      ) {
        Text(
          text = spec.title,
          style = MaterialTheme.typography.titleSmall,
          color = if (spec.year == todayKey.year && spec.month == todayKey.month) {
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
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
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
                val dayTasks = tasksByDay[cellKey]
                val isToday = cellKey == todayKey
                val isSelected = cellKey == selectedDay
                val activeCount = dayTasks?.count { !it.completed } ?: 0
                val hasTasks = !dayTasks.isNullOrEmpty()
                val highestPriority = dayTasks
                  ?.filter { !it.completed }
                  ?.minByOrNull { it.priorityTier.sortRank }
                  ?.priorityTier

                val cellBg = when {
                  isSelected -> MaterialTheme.colorScheme.primary
                  isToday -> MaterialTheme.colorScheme.primaryContainer
                  activeCount >= 3 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                  activeCount in 1..2 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                  hasTasks -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                  else -> androidx.compose.ui.graphics.Color.Transparent
                }
                val textColor = when {
                  isSelected -> MaterialTheme.colorScheme.onPrimary
                  isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                  else -> MaterialTheme.colorScheme.onBackground
                }

                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .weight(1f)
                    .height(cellHeight)
                    .padding(1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(cellBg)
                    .then(
                      if (isToday && !isSelected) {
                        Modifier.border(
                          width = 1.dp,
                          color = MaterialTheme.colorScheme.primary,
                          shape = RoundedCornerShape(6.dp),
                        )
                      } else {
                        Modifier
                      },
                    )
                    .clickable { onSelectDay(cellKey) },
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                      text = dayNum.toString(),
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = if (compactDensity) 10.sp else 11.sp,
                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                      ),
                      color = textColor,
                      maxLines = 1,
                    )
                    if (!compactDensity && highestPriority != null && !isSelected) {
                      Box(
                        modifier = Modifier
                          .size(4.dp)
                          .clip(CircleShape)
                          .background(priorityAccentColor(highestPriority)),
                      )
                    } else if (!compactDensity && hasTasks && !isSelected) {
                      Box(
                        modifier = Modifier
                          .size(4.dp)
                          .clip(CircleShape)
                          .background(MaterialTheme.colorScheme.secondary),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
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
  val dayFormatter = remember { SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()) }
  val dateText = remember(selectedDay) {
    val label = dayFormatter.format(Date(selectedDay.toMillis()))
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
