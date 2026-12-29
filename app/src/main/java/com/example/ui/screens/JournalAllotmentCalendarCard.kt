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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.JournalEntryItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AimAndCalendarCalculators
import com.example.viewmodel.TaskProgressJournalCalculator

private val ALLOTMENT_WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalAllotmentCalendarCard(
  journalEntries: List<JournalEntryItem>,
  allTasks: List<TaskItem>,
  allBlocks: List<TimeBlockItem>,
  monthAnchorKey: String,
  selectedDayKey: String,
  onChangeMonth: (String) -> Unit,
  onSelectDay: (String) -> Unit,
  onNewEntryForDay: (String) -> Unit,
  onOpenDayJournal: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val data = remember(journalEntries, allTasks, allBlocks, monthAnchorKey, selectedDayKey) {
    AimAndCalendarCalculators.buildJournalAllotmentMonthData(
      entries = journalEntries,
      tasks = allTasks,
      blocks = allBlocks,
      monthAnchorKey = monthAnchorKey,
      selectedDayKey = selectedDayKey,
    )
  }
  val selectedCell = remember(data.cells, selectedDayKey) {
    data.cells.firstOrNull { it.dayKey == selectedDayKey }
  }

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("journal_allotment_calendar_card"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = data.monthLabel,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          TextButton(
            onClick = {
              val todayKey = com.example.data.model.TimeBlockFormatters.dayKeyForMillis()
              onChangeMonth(todayKey.take(7) + "-01")
              onSelectDay(todayKey)
            },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text("Today", maxLines = 1)
          }
          IconButton(
            onClick = { onChangeMonth(TaskProgressJournalCalculator.shiftMonthKey(data.monthAnchorKey, -1)) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("allotment_prev_month"),
          ) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
          }
          IconButton(
            onClick = { onChangeMonth(TaskProgressJournalCalculator.shiftMonthKey(data.monthAnchorKey, 1)) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("allotment_next_month"),
          ) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
          }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AllotmentStatPill(label = "${data.monthReflectionsCount} reflections")
        AllotmentStatPill(label = "${data.monthDailyCheckInsCount} daily check-ins")
        AllotmentStatPill(label = "${data.monthTaskLogsCount} task/ms logs")
        AllotmentStatPill(
          label = "${data.monthBlocksCount} blocks (${TimeBlockDuration.formatMinutes(data.monthBlockMinutes.coerceAtLeast(0))})",
        )
      }

      Row(modifier = Modifier.fillMaxWidth()) {
        ALLOTMENT_WEEKDAYS.forEach { label ->
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
          )
        }
      }

      val weeks = remember(data.cells) { data.cells.chunked(7) }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        weeks.forEach { week ->
          Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            week.forEach { cell ->
              val bgColor = when {
                cell.isSelected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                cell.totalActivity >= 4 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                cell.totalActivity >= 2 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                cell.totalActivity >= 1 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
              }
              val borderColor = when {
                cell.isSelected -> MaterialTheme.colorScheme.secondary
                cell.isToday -> MaterialTheme.colorScheme.primary
                else -> Color.Transparent
              }
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .weight(1f)
                  .aspectRatio(1f)
                  .alpha(if (cell.inCurrentMonth) 1f else 0.42f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(bgColor)
                  .border(
                    width = if (cell.isSelected || cell.isToday) 1.5.dp else 0.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(8.dp),
                  )
                  .clickable { onSelectDay(cell.dayKey) }
                  .semantics { contentDescription = cell.accessibilityLabel }
                  .testTag("allotment_day_${cell.dayKey}"),
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                ) {
                  Text(
                    text = cell.dayNumber.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = JetBrainsMonoFontFamily,
                      fontWeight = if (cell.isToday || cell.isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (cell.isSelected) {
                      MaterialTheme.colorScheme.onBackground
                    } else {
                      MaterialTheme.colorScheme.onSurface
                    },
                  )
                  if (cell.reflectionsCount > 0 || cell.dailyDoneCount > 0 || cell.blocksCount > 0 || cell.taskLogsCount > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                      if (cell.reflectionsCount > 0) {
                        Box(
                          modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        )
                      }
                      if (cell.dailyDoneCount > 0) {
                        Box(
                          modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary),
                        )
                      }
                      if (cell.taskLogsCount > 0) {
                        Box(
                          modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary),
                        )
                      }
                      if (cell.blocksCount > 0) {
                        Box(
                          modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline),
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

      if (selectedCell != null) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = selectedCell.dayKey,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "${selectedCell.reflectionsCount} reflections · ${selectedCell.dailyDoneCount}/${selectedCell.dailyTotalCount} daily · ${selectedCell.taskLogsCount} task/ms logs · ${selectedCell.blocksCount} blocks",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              if (onOpenDayJournal != null) {
                TextButton(
                  onClick = { onOpenDayJournal(selectedCell.dayKey) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("allotment_open_day_journal_button"),
                ) {
                  Text("Day View", maxLines = 1)
                }
              }
              OutlinedButton(
                onClick = { onNewEntryForDay(selectedCell.dayKey) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("allotment_add_reflection_button"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Log", maxLines = 1)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AllotmentStatPill(label: String) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    shape = RoundedCornerShape(8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}
