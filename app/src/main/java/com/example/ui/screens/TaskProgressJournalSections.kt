package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood
import com.example.viewmodel.TaskJournalTimelineEvent
import com.example.viewmodel.TaskJournalTimelineEventKind
import kotlin.math.roundToInt

@Composable
internal fun TaskProgressTrendChart(
  points: List<Pair<String, Int>>,
  modifier: Modifier = Modifier,
) {
  val cs = MaterialTheme.colorScheme
  if (points.isEmpty()) return

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = cs.surfaceContainerLowest,
    border = BorderStroke(1.dp, cs.outlineVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Progress trend",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = cs.onSurface,
        )
        Text(
          text = "${points.last().second}%",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = cs.secondary,
        )
      }

      val lineColor = cs.primary
      val dotColor = cs.secondary
      val gridColor = cs.outlineVariant

      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(92.dp),
      ) {
        val w = size.width
        val h = size.height
        val pad = 10f
        val plotW = (w - pad * 2f).coerceAtLeast(1f)
        val plotH = (h - pad * 2f).coerceAtLeast(1f)

        listOf(0f, 0.5f, 1f).forEach { frac ->
          val y = pad + plotH * (1f - frac)
          drawLine(
            color = gridColor,
            start = Offset(pad, y),
            end = Offset(w - pad, y),
            strokeWidth = 1.5f,
          )
        }

        val coords = if (points.size == 1) {
          val y = pad + plotH * (1f - (points.first().second.coerceIn(0, 100) / 100f))
          listOf(Offset(w / 2f, y))
        } else {
          points.mapIndexed { idx, p ->
            val x = pad + plotW * (idx.toFloat() / (points.size - 1).toFloat())
            val y = pad + plotH * (1f - (p.second.coerceIn(0, 100) / 100f))
            Offset(x, y)
          }
        }

        if (coords.size >= 2) {
          val path = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            coords.drop(1).forEach { lineTo(it.x, it.y) }
          }
          drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round),
          )
        }
        coords.forEachIndexed { idx, pt ->
          drawCircle(
            color = if (idx == coords.lastIndex) dotColor else lineColor,
            radius = if (idx == coords.lastIndex) 7f else 5f,
            center = pt,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = points.first().first,
          style = MaterialTheme.typography.labelSmall,
          color = cs.onSurfaceVariant,
        )
        Text(
          text = points.last().first,
          style = MaterialTheme.typography.labelSmall,
          color = cs.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TaskJournalLogComposerCard(
  isEditing: Boolean,
  dayKey: String,
  title: String,
  onTitleChange: (String) -> Unit,
  content: String,
  onContentChange: (String) -> Unit,
  mood: JournalMood,
  onMoodChange: (JournalMood) -> Unit,
  energyLevel: Int,
  onEnergyChange: (Int) -> Unit,
  progressPercent: Int,
  onProgressPercentChange: (Int) -> Unit,
  includeProgress: Boolean,
  onToggleIncludeProgress: () -> Unit,
  gratitude: String,
  onGratitudeChange: (String) -> Unit,
  pinned: Boolean,
  onTogglePinned: () -> Unit,
  onSave: () -> Unit,
  onCancelEdit: () -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = cs.surfaceContainerLowest,
    border = BorderStroke(1.dp, cs.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (isEditing) "Edit progress log · $dayKey" else "Log progress · $dayKey",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = cs.onSurface,
        )
        IconButton(
          onClick = onTogglePinned,
          modifier = Modifier.testTag("task_journal_pin_draft_btn"),
        ) {
          Icon(
            imageVector = if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
            contentDescription = if (pinned) "Unpin log" else "Pin log",
            tint = if (pinned) cs.primary else cs.onSurfaceVariant,
          )
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { if (it.length <= JournalEntryItem.MAX_TITLE_LENGTH) onTitleChange(it) },
        label = { Text("Headline") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("task_journal_title_input"),
      )

      OutlinedTextField(
        value = content,
        onValueChange = { if (it.length <= JournalEntryItem.MAX_CONTENT_LENGTH) onContentChange(it) },
        label = { Text("What moved forward today?") },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("task_journal_content_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Mood",
          style = MaterialTheme.typography.labelMedium,
          color = cs.onSurfaceVariant,
        )
      }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        JournalMood.entries.forEach { m ->
          FilterChip(
            selected = mood == m,
            onClick = { onMoodChange(m) },
            label = { Text(m.label, style = MaterialTheme.typography.labelSmall) },
            modifier = Modifier.testTag("task_journal_mood_${m.name.lowercase()}"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Energy: $energyLevel/5",
          style = MaterialTheme.typography.labelMedium,
          color = cs.onSurfaceVariant,
        )
      }
      Slider(
        value = energyLevel.toFloat(),
        onValueChange = { onEnergyChange(it.roundToInt().coerceIn(1, 5)) },
        valueRange = 1f..5f,
        steps = 3,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (includeProgress) "Progress snapshot: $progressPercent%" else "Progress snapshot (optional)",
          style = MaterialTheme.typography.labelMedium,
          color = cs.onSurfaceVariant,
        )
        TextButton(
          onClick = onToggleIncludeProgress,
          modifier = Modifier.testTag("task_journal_toggle_progress_btn"),
        ) {
          Text(if (includeProgress) "Remove" else "Add %")
        }
      }
      if (includeProgress) {
        Slider(
          value = progressPercent.toFloat(),
          onValueChange = { onProgressPercentChange(it.roundToInt().coerceIn(0, 100)) },
          valueRange = 0f..100f,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      OutlinedTextField(
        value = gratitude,
        onValueChange = { if (it.length <= JournalEntryItem.MAX_GRATITUDE_LENGTH) onGratitudeChange(it) },
        label = { Text("Win or gratitude (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      ) {
        if (isEditing) {
          OutlinedButton(
            onClick = onCancelEdit,
            modifier = Modifier.testTag("task_journal_cancel_edit_btn"),
          ) {
            Text("Cancel")
          }
        }
        Button(
          onClick = onSave,
          enabled = title.trim().isNotEmpty(),
          modifier = Modifier.testTag("task_journal_save_log_btn"),
        ) {
          Text(if (isEditing) "Update log" else "Save log")
        }
      }
    }
  }
}

@Composable
internal fun TaskJournalTimelineRow(
  event: TaskJournalTimelineEvent,
  onTogglePin: (JournalEntryItem) -> Unit,
  onEdit: (JournalEntryItem) -> Unit,
  onOpenInJournal: (JournalEntryItem) -> Unit,
  onDelete: (JournalEntryItem) -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val entry = event.journalEntry
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = if (event.kind == TaskJournalTimelineEventKind.COMPLETED) {
            Icons.Outlined.CheckCircle
          } else {
            Icons.Outlined.MenuBook
          },
          contentDescription = null,
          tint = when (event.kind) {
            TaskJournalTimelineEventKind.COMPLETED -> cs.secondary
            TaskJournalTimelineEventKind.SUBTASK_JOURNAL -> cs.tertiary
            TaskJournalTimelineEventKind.JOURNAL -> cs.primary
          },
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = event.dayKey,
          style = MaterialTheme.typography.labelSmall,
          color = cs.onSurfaceVariant,
        )
        if (event.subtaskLabel != null) {
          Text(
            text = "· ${event.subtaskLabel}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = cs.tertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (event.progressPercent != null) {
          Text(
            text = "· ${event.progressPercent}%",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.secondary,
          )
        }
      }
      if (entry != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = { onTogglePin(entry) }) {
            Icon(
              imageVector = if (entry.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
              contentDescription = if (entry.pinned) "Unpin entry" else "Pin entry",
              tint = if (entry.pinned) cs.primary else cs.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
          IconButton(onClick = { onOpenInJournal(entry) }) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
              contentDescription = "Open in Journal",
              tint = cs.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
          IconButton(onClick = { onEdit(entry) }) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit log",
              tint = cs.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
          IconButton(onClick = { onDelete(entry) }) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete log",
              tint = cs.error,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    Text(
      text = event.title,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
      color = cs.onSurface,
    )
    if (!event.subtitle.isNullOrBlank()) {
      Text(
        text = event.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = cs.onSurfaceVariant,
      )
    }
    if (entry != null && entry.gratitude.isNotBlank()) {
      Box(modifier = Modifier.padding(top = 2.dp)) {
        Text(
          text = "Win: ${entry.gratitude}",
          style = MaterialTheme.typography.labelSmall,
          color = cs.secondary,
        )
      }
    }
    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(top = 6.dp))
  }
}
