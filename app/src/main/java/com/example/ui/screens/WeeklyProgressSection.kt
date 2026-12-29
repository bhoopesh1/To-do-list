package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.JournalEntryItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.WeeklyArchivedTask
import com.example.data.model.WeeklyProgressSnapshot
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar
import java.util.Locale

@Composable
fun WeeklyProgressSection(
  snapshots: List<WeeklyProgressSnapshot>,
  allTasks: List<TaskItem>,
  allBlocks: List<TimeBlockItem>,
  allJournalEntries: List<JournalEntryItem>,
  currentUserId: String,
  onRestoreArchivedTask: (WeeklyArchivedTask) -> Unit,
  onDeleteSnapshot: (String) -> Unit,
  onShowMessage: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val now = remember { System.currentTimeMillis() }
  val todayKey = remember(now) { TimeBlockFormatters.dayKeyForMillis(now) }
  val currentWeekStart = remember(todayKey) { TaskMetricsCalculator.getWeekStartSundayKey(todayKey) }
  val currentWeekEnd = remember(todayKey) { TaskMetricsCalculator.getWeekEndSaturdayKey(todayKey) }

  val liveSnapshotResult = remember(allTasks, allBlocks, allJournalEntries, currentWeekStart, currentWeekEnd, currentUserId) {
    TaskMetricsCalculator.buildWeeklyProgressSnapshot(
      tasks = allTasks,
      blocks = allBlocks,
      journalEntries = allJournalEntries,
      weekStartKey = currentWeekStart,
      weekEndKey = currentWeekEnd,
      userId = currentUserId,
      nowMillis = System.currentTimeMillis(),
    )
  }

  val countdownLabel = remember(currentWeekEnd) {
    computeSaturdayCountdownLabel(currentWeekEnd)
  }

  var searchQuery by rememberSaveable { mutableStateOf("") }
  var pendingDeleteSnapshot by remember { mutableStateOf<WeeklyProgressSnapshot?>(null) }

  val filteredSnapshots = remember(snapshots, searchQuery) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val ordered = snapshots.sortedByDescending { it.weekEndKey }
    if (q.isEmpty()) ordered
    else ordered.filter { snap ->
      snap.weekStartKey.contains(q) ||
        snap.weekEndKey.contains(q) ||
        TaskMetricsCalculator.formatWeekRangeLabel(snap.weekStartKey, snap.weekEndKey).lowercase(Locale.getDefault()).contains(q) ||
        snap.completedTasks.any { it.title.lowercase(Locale.getDefault()).contains(q) } ||
        snap.overdueTasks.any { it.title.lowercase(Locale.getDefault()).contains(q) } ||
        snap.dailySummary.any {
          it.title.lowercase(Locale.getDefault()).contains(q) ||
            it.notes.any { n -> n.note.lowercase(Locale.getDefault()).contains(q) }
        } ||
        snap.reflections.any { it.title.lowercase(Locale.getDefault()).contains(q) }
    }
  }

  val copyMarkdown: (WeeklyProgressSnapshot) -> Unit = { snap ->
    val md = TaskMetricsCalculator.formatWeeklySnapshotMarkdown(snap)
    clipboard.setText(AnnotatedString(md))
    onShowMessage("Weekly report copied as Markdown")
  }

  val shareMarkdown: (WeeklyProgressSnapshot) -> Unit = { snap ->
    val md = TaskMetricsCalculator.formatWeeklySnapshotMarkdown(snap)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "Cadence Weekly Report (${snap.weekStartKey} – ${snap.weekEndKey})")
      putExtra(Intent.EXTRA_TEXT, md)
    }
    runCatching {
      context.startActivity(Intent.createChooser(intent, "Share weekly report"))
    }
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier
      .fillMaxSize()
      .testTag("weekly_progress_list"),
  ) {
    item(key = "weekly_live_card") {
      WeeklySnapshotCard(
        snapshot = liveSnapshotResult.snapshot,
        isLiveCurrentWeek = true,
        countdownLabel = countdownLabel,
        initiallyExpanded = true,
        onRestoreArchivedTask = null,
        onCopyMarkdown = { copyMarkdown(liveSnapshotResult.snapshot) },
        onShareMarkdown = { shareMarkdown(liveSnapshotResult.snapshot) },
        onDelete = null,
      )
    }

    item(key = "weekly_archive_header") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.History,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "ARCHIVED WEEKS (${snapshots.size})",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "Auto-archives Sunday",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (snapshots.isNotEmpty()) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            placeholder = { Text("Search weeks, tasks, notes...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                }
              }
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("weekly_search_input"),
          )
        }
      }
    }

    if (snapshots.isEmpty()) {
      item(key = "weekly_empty_archive") {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "No archived weeks yet",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Each Sunday morning, Cadence silently snapshots your completed Sun–Sat week, clears finished and overdue one-off tasks, and preserves your daily habits here.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else if (filteredSnapshots.isEmpty()) {
      item(key = "weekly_no_matches") {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
          ) {
            Text(
              text = "No archived weeks match \"$searchQuery\".",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(
        items = filteredSnapshots,
        key = { it.id.ifBlank { "${it.weekStartKey}_${it.weekEndKey}" } },
      ) { snap ->
        WeeklySnapshotCard(
          snapshot = snap,
          isLiveCurrentWeek = false,
          countdownLabel = null,
          initiallyExpanded = false,
          onRestoreArchivedTask = onRestoreArchivedTask,
          onCopyMarkdown = { copyMarkdown(snap) },
          onShareMarkdown = { shareMarkdown(snap) },
          onDelete = { pendingDeleteSnapshot = snap },
        )
      }
    }

    item(key = "weekly_bottom_spacer") {
      Spacer(modifier = Modifier.height(84.dp))
    }
  }

  pendingDeleteSnapshot?.let { snap ->
    val label = TaskMetricsCalculator.formatWeekRangeLabel(snap.weekStartKey, snap.weekEndKey)
    AlertDialog(
      onDismissRequest = { pendingDeleteSnapshot = null },
      title = { Text("Delete weekly snapshot?") },
      text = { Text("Remove the archived report for $label. This cannot be undone.") },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteSnapshot(snap.id)
            pendingDeleteSnapshot = null
          },
          modifier = Modifier.testTag("confirm_delete_weekly_snapshot"),
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteSnapshot = null }) {
          Text("Cancel")
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklySnapshotCard(
  snapshot: WeeklyProgressSnapshot,
  isLiveCurrentWeek: Boolean,
  countdownLabel: String?,
  initiallyExpanded: Boolean,
  onRestoreArchivedTask: ((WeeklyArchivedTask) -> Unit)?,
  onCopyMarkdown: () -> Unit,
  onShareMarkdown: () -> Unit,
  onDelete: (() -> Unit)?,
) {
  var expanded by rememberSaveable(snapshot.id, isLiveCurrentWeek) { mutableStateOf(initiallyExpanded) }
  val rangeLabel = remember(snapshot.weekStartKey, snapshot.weekEndKey) {
    TaskMetricsCalculator.formatWeekRangeLabel(snapshot.weekStartKey, snapshot.weekEndKey)
  }
  val containerColor = if (isLiveCurrentWeek) {
    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerLowest
  }
  val borderColor = if (isLiveCurrentWeek) {
    MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
  } else {
    MaterialTheme.colorScheme.outlineVariant
  }

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(1.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag(if (isLiveCurrentWeek) "weekly_live_card" else "weekly_snapshot_${snapshot.id}"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              color = if (isLiveCurrentWeek) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
              contentColor = if (isLiveCurrentWeek) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = if (isLiveCurrentWeek) "THIS WEEK" else "ARCHIVED",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
            if (countdownLabel != null) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Outlined.AccessTime,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = countdownLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(4.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.DateRange,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = rangeLabel,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          shape = RoundedCornerShape(10.dp),
        ) {
          Text(
            text = "${snapshot.completionRate}%",
            style = MaterialTheme.typography.titleMedium.copy(
              fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
              fontWeight = FontWeight.Bold,
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      LinearProgressIndicator(
        progress = { (snapshot.completionRate / 100f).coerceIn(0f, 1f) },
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        WeeklyStatChip(label = "Done", value = snapshot.stats.completedTasksCount.toString())
        WeeklyStatChip(label = "Overdue", value = snapshot.stats.overdueTasksCount.toString())
        WeeklyStatChip(label = "Daily check-ins", value = snapshot.stats.dailyCheckInsCount.toString())
        WeeklyStatChip(label = "Focus", value = TimeBlockDuration.formatMinutes(snapshot.stats.focusedMinutes))
        WeeklyStatChip(label = "Reflections", value = snapshot.stats.reflectionsCount.toString())
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = { expanded = !expanded },
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(if (isLiveCurrentWeek) "weekly_live_expand_button" else "weekly_expand_${snapshot.id}"),
        ) {
          Icon(
            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (expanded) "Hide details" else "View details")
        }

        Spacer(modifier = Modifier.weight(1f))

        IconButton(
          onClick = onCopyMarkdown,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(if (isLiveCurrentWeek) "weekly_live_copy_button" else "weekly_copy_${snapshot.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.ContentCopy,
            contentDescription = "Copy report as Markdown",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
          )
        }
        IconButton(
          onClick = onShareMarkdown,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(if (isLiveCurrentWeek) "weekly_live_share_button" else "weekly_share_${snapshot.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Share,
            contentDescription = "Share weekly report",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
          )
        }
        if (onDelete != null) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("weekly_delete_${snapshot.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete weekly snapshot",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

          if (snapshot.completedTasks.isNotEmpty()) {
            WeeklySubHeading("Completed Tasks (${snapshot.completedTasks.size})")
            snapshot.completedTasks.forEach { task ->
              WeeklyArchivedTaskRow(
                task = task,
                isOverdue = false,
                onRestore = onRestoreArchivedTask?.let { cb -> { cb(task) } },
              )
            }
          }

          if (snapshot.overdueTasks.isNotEmpty()) {
            WeeklySubHeading("Overdue Tasks (${snapshot.overdueTasks.size})")
            snapshot.overdueTasks.forEach { task ->
              WeeklyArchivedTaskRow(
                task = task,
                isOverdue = true,
                onRestore = onRestoreArchivedTask?.let { cb -> { cb(task) } },
              )
            }
          }

          if (snapshot.dailySummary.isNotEmpty()) {
            WeeklySubHeading("Daily Habits (${snapshot.dailySummary.size})")
            snapshot.dailySummary.forEach { d ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = d.title,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                      color = MaterialTheme.colorScheme.onBackground,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = "${d.daysCompleted}/7d · ${d.streak}d streak",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
                      ),
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  d.notes.forEach { n ->
                    Text(
                      text = "${n.dayKey}: ${n.note}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }

          if (snapshot.timeBlocks.isNotEmpty()) {
            WeeklySubHeading("Time Blocks (${snapshot.timeBlocks.size})")
            snapshot.timeBlocks.forEach { b ->
              val startLabel = TaskMetricsCalculator.formatMinuteOfDay(b.startMinuteOfDay)
              val endLabel = TaskMetricsCalculator.formatMinuteOfDay((b.startMinuteOfDay + b.durationMinutes).coerceAtMost(1440))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "${b.dayKey} · $startLabel–$endLabel · ${b.title}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onBackground,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = if (b.completed) "Done" else TimeBlockDuration.formatMinutes(b.durationMinutes),
                  style = MaterialTheme.typography.labelSmall,
                  color = if (b.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          if (snapshot.reflections.isNotEmpty()) {
            WeeklySubHeading("Reflections (${snapshot.reflections.size})")
            snapshot.reflections.forEach { r ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "${r.dayKey} · ${r.title}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onBackground,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = "${r.resolvedMoodLabel} · ${r.energyLevel}/5",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          if (snapshot.completedTasks.isEmpty() &&
            snapshot.overdueTasks.isEmpty() &&
            snapshot.dailySummary.isEmpty() &&
            snapshot.timeBlocks.isEmpty() &&
            snapshot.reflections.isEmpty()
          ) {
            Text(
              text = "No activity recorded for this week yet.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WeeklyStatChip(label: String, value: String) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    shape = RoundedCornerShape(8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.labelMedium.copy(
          fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
          fontWeight = FontWeight.SemiBold,
        ),
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun WeeklySubHeading(text: String) {
  Text(
    text = text.uppercase(Locale.getDefault()),
    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(top = 4.dp),
  )
}

@Composable
private fun WeeklyArchivedTaskRow(
  task: WeeklyArchivedTask,
  isOverdue: Boolean,
  onRestore: (() -> Unit)?,
) {
  Surface(
    color = if (isOverdue) {
      MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
      Icon(
        imageVector = if (isOverdue) Icons.Outlined.WarningAmber else Icons.Outlined.CheckCircle,
        contentDescription = null,
        tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(16.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = task.title,
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val meta = buildString {
          append(task.category)
          if (task.subtaskTotal > 0) append(" · ${task.subtaskDone}/${task.subtaskTotal} steps")
        }
        Text(
          text = meta,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (onRestore != null) {
        TextButton(
          onClick = onRestore,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("restore_archived_task_${task.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Restore,
            contentDescription = "Restore ${task.title} to Today",
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text("Restore")
        }
      }
    }
  }
}

private fun computeSaturdayCountdownLabel(weekEndKey: String): String {
  val parsed = TimeBlockFormatters.parseDayKey(weekEndKey) ?: return "Ends Saturday"
  val endCal = Calendar.getInstance().apply {
    set(parsed.first, parsed.second, parsed.third, 23, 59, 59)
    set(Calendar.MILLISECOND, 999)
  }
  val diffMs = (endCal.timeInMillis - System.currentTimeMillis()).coerceAtLeast(0L)
  val days = diffMs / 86_400_000L
  val hours = (diffMs % 86_400_000L) / 3_600_000L
  return when {
    days > 0L -> "${days}d ${hours}h left"
    hours > 0L -> "${hours}h left"
    else -> "Ends tonight"
  }
}
