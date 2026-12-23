package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.TimeBlockFormatters
import com.example.viewmodel.TaskCalendarCell
import com.example.viewmodel.TaskCalendarColorState
import com.example.viewmodel.TaskCalendarMonthData
import com.example.viewmodel.TaskProgressJournalCalculator

private val TASK_CAL_WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskProgressCalendarCard(
  data: TaskCalendarMonthData,
  selectedDayKey: String,
  todayKey: String,
  onSelectDay: (String) -> Unit,
  onChangeMonth: (String) -> Unit,
  onJumpToday: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cs = MaterialTheme.colorScheme
  val isViewingToday = selectedDayKey == todayKey

  val statusHeadline = when {
    data.isDaily -> "${data.streak}-day streak"
    data.isCompleted -> "Completed"
    data.isOverdue -> "Overdue by ${data.overdueDaysCount}d"
    data.daysUntilDue == 0 -> "Due today"
    data.daysUntilDue != null -> "Due in ${data.daysUntilDue}d"
    else -> "Active · Day ${data.daysSinceCreation}"
  }

  val statusColor = when {
    data.isDaily -> cs.primary
    data.isCompleted -> cs.secondary
    data.isOverdue -> cs.error
    data.daysUntilDue != null && data.daysUntilDue > 0 -> cs.tertiary
    else -> cs.primary
  }

  val subtitle = if (data.isDaily) {
    "${data.monthCompletedCount}/${data.monthTotalDays} done · ${data.monthLoggedDaysCount} logged this month"
  } else {
    val base = "${data.monthLoggedDaysCount} logged ${if (data.monthLoggedDaysCount == 1) "day" else "days"} this month"
    if (data.dueDayKey != null) "$base · Due ${data.dueDayKey}" else base
  }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = cs.surfaceContainerLowest,
    border = BorderStroke(1.dp, cs.outlineVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = data.monthLabel,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = cs.onSurface,
            )
            Text(
              text = "·",
              style = MaterialTheme.typography.labelMedium,
              color = cs.onSurfaceVariant,
            )
            if (data.isDaily) {
              Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(14.dp),
              )
            }
            Text(
              text = statusHeadline,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Medium,
              color = statusColor,
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          if (!isViewingToday) {
            OutlinedButton(
              onClick = onJumpToday,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("task_cal_today_btn"),
            ) {
              Text(
                text = "Today",
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
          IconButton(
            onClick = { onChangeMonth(TaskProgressJournalCalculator.shiftMonthKey(data.monthAnchorKey, -1)) },
            modifier = Modifier.testTag("task_cal_prev_month_btn"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
              contentDescription = "Previous month",
              tint = cs.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { onChangeMonth(TaskProgressJournalCalculator.shiftMonthKey(data.monthAnchorKey, 1)) },
            modifier = Modifier.testTag("task_cal_next_month_btn"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
              contentDescription = "Next month",
              tint = cs.onSurfaceVariant,
            )
          }
        }
      }

      // Weekday header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        TASK_CAL_WEEKDAYS.forEach { wd ->
          Text(
            text = wd,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // 5 or 6 rows of 7 cells
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        data.cells.chunked(7).forEach { week ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            week.forEach { cell ->
              TaskCalendarCellTile(
                cell = cell,
                onClick = { onSelectDay(cell.dayKey) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      HorizontalDivider(color = cs.outlineVariant)

      // Day stepper + Legend
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { onSelectDay(TimeBlockFormatters.shiftDayKey(selectedDayKey, -1)) },
            modifier = Modifier.testTag("task_cal_prev_day_btn"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
              contentDescription = "Go to previous day",
              tint = cs.onSurfaceVariant,
            )
          }
          Text(
            text = TaskProgressJournalCalculator.formatShortDayChipLabel(selectedDayKey),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = cs.secondary,
          )
          IconButton(
            onClick = { onSelectDay(TimeBlockFormatters.shiftDayKey(selectedDayKey, 1)) },
            modifier = Modifier.testTag("task_cal_next_day_btn"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
              contentDescription = "Go to next day",
              tint = cs.onSurfaceVariant,
            )
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        CalendarLegendSwatch(label = "Selected", color = cs.secondary)
        if (data.isDaily) {
          CalendarLegendSwatch(label = "Daily", color = cs.primaryContainer, borderColor = cs.primary.copy(alpha = 0.5f))
        } else {
          CalendarLegendSwatch(label = "Active", color = cs.primaryContainer, borderColor = cs.primary.copy(alpha = 0.5f))
          CalendarLegendSwatch(label = "Upcoming", color = cs.tertiaryContainer, borderColor = cs.tertiary.copy(alpha = 0.5f))
          CalendarLegendSwatch(label = "Overdue", color = cs.errorContainer, borderColor = cs.error.copy(alpha = 0.5f))
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            tint = cs.secondary,
            modifier = Modifier.size(12.dp),
          )
          Text(
            text = "Done",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Box(
            modifier = Modifier
              .size(6.dp)
              .clip(CircleShape)
              .background(cs.primary),
          )
          Text(
            text = "Log",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun TaskCalendarCellTile(
  cell: TaskCalendarCell,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cs = MaterialTheme.colorScheme
  val bgColor = when {
    cell.isSelected -> cs.secondary
    cell.colorState == TaskCalendarColorState.OVERDUE -> cs.errorContainer
    cell.colorState == TaskCalendarColorState.UPCOMING -> cs.tertiaryContainer
    cell.colorState == TaskCalendarColorState.ACTIVE ||
      cell.colorState == TaskCalendarColorState.DAILY -> cs.primaryContainer
    else -> cs.surfaceContainerLow
  }
  val textColor = when {
    cell.isSelected -> cs.onSecondary
    cell.colorState == TaskCalendarColorState.OVERDUE -> cs.onErrorContainer
    cell.colorState == TaskCalendarColorState.UPCOMING -> cs.onTertiaryContainer
    cell.colorState == TaskCalendarColorState.ACTIVE ||
      cell.colorState == TaskCalendarColorState.DAILY -> cs.onPrimaryContainer
    else -> cs.onSurfaceVariant
  }
  val dotColor = when {
    cell.isSelected -> cs.onSecondary
    cell.colorState == TaskCalendarColorState.OVERDUE -> cs.error
    cell.colorState == TaskCalendarColorState.UPCOMING -> cs.tertiary
    else -> cs.primary
  }
  val borderColor = when {
    cell.isSelected -> cs.secondary
    cell.isToday -> cs.secondary
    else -> bgColor
  }
  val borderWidth = if (cell.isSelected || cell.isToday) 1.5.dp else 0.dp
  val shape = RoundedCornerShape(10.dp)
  val hasActivity = cell.logCount > 0 || cell.hasNote

  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(44.dp)
      .alpha(if (cell.isSelected || cell.inCurrentMonth) 1f else 0.45f)
      .clip(shape)
      .background(bgColor)
      .then(
        if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, shape)
        else Modifier,
      )
      .clickable(onClick = onClick)
      .semantics {
        contentDescription = cell.accessibilityLabel
        selected = cell.isSelected
      }
      .testTag("task_cal_day_${cell.dayKey}"),
  ) {
    if (cell.isCompleted) {
      Icon(
        imageVector = Icons.Outlined.Check,
        contentDescription = null,
        tint = if (cell.isSelected) cs.onSecondary else cs.secondary,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 3.dp, end = 3.dp)
          .size(10.dp),
      )
    }
    Column(
      modifier = Modifier.align(Alignment.Center),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = cell.dayNumber.toString(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (cell.isSelected || cell.isToday) FontWeight.Bold else FontWeight.Medium,
        color = textColor,
      )
      if (hasActivity) {
        Spacer(modifier = Modifier.height(2.dp))
        Box(
          modifier = Modifier
            .size(5.dp)
            .clip(CircleShape)
            .background(dotColor),
        )
      }
    }
  }
}

@Composable
private fun CalendarLegendSwatch(
  label: String,
  color: androidx.compose.ui.graphics.Color,
  borderColor: androidx.compose.ui.graphics.Color? = null,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    val shape = RoundedCornerShape(3.dp)
    Box(
      modifier = Modifier
        .size(10.dp)
        .clip(shape)
        .background(color)
        .then(
          if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier,
        ),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
