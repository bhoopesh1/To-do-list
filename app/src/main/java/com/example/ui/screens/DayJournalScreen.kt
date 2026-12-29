package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockFormatters
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AimAndCalendarCalculators

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayJournalScreen(
  dayKey: String,
  tasks: List<TaskItem>,
  journalEntries: List<JournalEntryItem>,
  aims: List<AimItem>,
  onChangeDay: (String) -> Unit,
  onBack: () -> Unit,
  onNewReflection: (String) -> Unit,
  onOpenEntry: (JournalEntryItem) -> Unit,
  onOpenMilestone: (AimItem, AimMilestoneItem) -> Unit,
  onOpenTaskJournal: (TaskItem, SubtaskItem?) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
  val snapshot = remember(dayKey, tasks, journalEntries, aims) {
    AimAndCalendarCalculators.buildDayJournalData(
      dayKey = dayKey,
      tasks = tasks,
      journalEntries = journalEntries,
      aims = aims,
    )
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .testTag("day_journal_screen"),
  ) {
    // Top Header Bar
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("day_journal_back_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "DAY JOURNAL",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = TimeBlockFormatters.formatDayTitle(dayKey, todayKey),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Button(
        onClick = { onNewReflection(dayKey) },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("day_journal_add_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Write")
      }
    }

    // Day Navigator
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLowest,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        IconButton(
          onClick = { onChangeDay(TimeBlockFormatters.shiftDayKey(dayKey, -1)) },
          modifier = Modifier.testTag("day_journal_prev_day"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
        }
        Text(
          text = dayKey,
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (dayKey != todayKey) {
            TextButton(
              onClick = { onChangeDay(todayKey) },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("Today")
            }
          }
          IconButton(
            onClick = { onChangeDay(TimeBlockFormatters.shiftDayKey(dayKey, 1)) },
            modifier = Modifier.testTag("day_journal_next_day"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
          }
        }
      }
    }

    LazyColumn(
      contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
    ) {
      // Summary Chips
      item(key = "day_summary") {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DaySummaryChip("${snapshot.mainReflections.size} reflections")
          DaySummaryChip("${snapshot.aimAndMilestoneLogs.size} aim/ms logs")
          DaySummaryChip("${snapshot.taskLogs.size + snapshot.subtaskLogs.size} task logs")
          DaySummaryChip("${snapshot.dailyDoneCount}/${snapshot.dailyTotalCount} daily")
        }
      }

      if (snapshot.totalEntriesCount == 0 && snapshot.dailyTasks.isEmpty()) {
        item(key = "empty_day") {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(24.dp),
            ) {
              Text(
                text = "No journal activity for $dayKey yet.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "Capture a reflection, check in on daily habits, or log progress on an aim or task.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Main Reflections
      if (snapshot.mainReflections.isNotEmpty()) {
        item(key = "hdr_reflections") {
          DaySectionHeader("Main Reflections (${snapshot.mainReflections.size})")
        }
        items(snapshot.mainReflections, key = { "ref_${it.id}" }) { entry ->
          DayEntryCard(
            entry = entry,
            contextBadge = null,
            onClick = { onOpenEntry(entry) },
          )
        }
      }

      // Aim & Milestone Logs
      if (snapshot.aimAndMilestoneLogs.isNotEmpty()) {
        item(key = "hdr_aims") {
          DaySectionHeader("Aim & Milestone Logs (${snapshot.aimAndMilestoneLogs.size})")
        }
        items(snapshot.aimAndMilestoneLogs, key = { "aim_${it.entry.id}" }) { item ->
          val badge = buildString {
            append(item.aim?.title ?: "Aim")
            item.milestone?.let { append(" › ${it.title}") }
          }
          DayEntryCard(
            entry = item.entry,
            contextBadge = badge,
            onClick = {
              if (item.aim != null && item.milestone != null) {
                onOpenMilestone(item.aim, item.milestone)
              } else {
                onOpenEntry(item.entry)
              }
            },
          )
        }
      }

      // Task Logs
      if (snapshot.taskLogs.isNotEmpty()) {
        item(key = "hdr_tasks") {
          DaySectionHeader("Task Logs (${snapshot.taskLogs.size})")
        }
        items(snapshot.taskLogs, key = { "tsk_${it.entry.id}" }) { item ->
          val badge = item.task?.let { "Task: ${it.title}" } ?: "Task log"
          DayEntryCard(
            entry = item.entry,
            contextBadge = badge,
            onClick = {
              if (item.task != null) onOpenTaskJournal(item.task, null)
              else onOpenEntry(item.entry)
            },
          )
        }
      }

      // Subtask Logs
      if (snapshot.subtaskLogs.isNotEmpty()) {
        item(key = "hdr_subtasks") {
          DaySectionHeader("Subtask Logs (${snapshot.subtaskLogs.size})")
        }
        items(snapshot.subtaskLogs, key = { "sub_${it.entry.id}" }) { item ->
          val badge = buildString {
            append(item.subtask?.title ?: "Subtask")
            item.task?.let { append(" (${it.title})") }
          }
          DayEntryCard(
            entry = item.entry,
            contextBadge = badge,
            onClick = {
              if (item.task != null) onOpenTaskJournal(item.task, item.subtask)
              else onOpenEntry(item.entry)
            },
          )
        }
      }

      // Daily Routine Check-Ins & Notes
      if (snapshot.dailyTasks.isNotEmpty()) {
        item(key = "hdr_daily") {
          DaySectionHeader("Daily Check-Ins (${snapshot.dailyDoneCount}/${snapshot.dailyTotalCount})")
        }
        items(snapshot.dailyTasks, key = { "dly_${it.task.id}" }) { item ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onOpenTaskJournal(item.task, null) }
              .testTag("day_journal_daily_${item.task.id}"),
          ) {
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              Icon(
                imageVector = if (item.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (item.completed) "Completed" else "Pending",
                tint = if (item.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                  .padding(top = 2.dp)
                  .size(20.dp),
              )
              Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = item.task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                  )
                  if (item.streak > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(
                        imageVector = Icons.Outlined.LocalFireDepartment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                      )
                      Text(
                        text = "${item.streak}d",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
                if (item.subtaskTotalCount > 0) {
                  Text(
                    text = "${item.subtaskDoneCount}/${item.subtaskTotalCount} subtasks done",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (item.note.isNotBlank()) {
                  Text(
                    text = item.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      item(key = "bottom_pad") {
        Spacer(modifier = Modifier.height(72.dp))
      }
    }
  }
}

@Composable
private fun DaySectionHeader(title: String) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(top = 6.dp),
  )
}

@Composable
private fun DaySummaryChip(label: String) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    shape = RoundedCornerShape(8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
    )
  }
}

@Composable
private fun DayEntryCard(
  entry: JournalEntryItem,
  contextBadge: String?,
  onClick: () -> Unit,
) {
  val (moodBg, moodFg) = moodColors(entry.moodTier)
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("day_journal_entry_${entry.id}"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = entry.resolvedMoodLabel,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = moodFg,
          modifier = Modifier
            .background(moodBg, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        )
        Text(
          text = "Energy ${entry.energyLevel}/5",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        entry.progressPercent?.let { pct ->
          Text(
            text = "$pct%",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
      Text(
        text = entry.title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      if (!contextBadge.isNullOrBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val icon = when {
            contextBadge.startsWith("Task:") -> Icons.Outlined.TaskAlt
            contextBadge.contains("›") -> Icons.Outlined.Flag
            else -> Icons.Outlined.TrackChanges
          }
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = contextBadge,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (entry.content.isNotBlank()) {
        Text(
          text = entry.content,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 4,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
