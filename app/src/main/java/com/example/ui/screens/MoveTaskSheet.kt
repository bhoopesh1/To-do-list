package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockItem
import com.example.viewmodel.ReparentTarget
import com.example.viewmodel.TaskTreeCalculator

private enum class MoveDestinationMode(val label: String) {
  GENERAL("General"),
  AIM("Aim"),
  MILESTONE("Milestone"),
  CHILD_TASK("Child Task"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveTaskSheet(
  sourceTasks: List<TaskItem>,
  allTasks: List<TaskItem>,
  allAims: List<AimItem>,
  allJournalEntries: List<JournalEntryItem>,
  allBlocks: List<TimeBlockItem>,
  onDismiss: () -> Unit,
  onConfirmMove: (ReparentTarget) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val isBatch = sourceTasks.size > 1
  val primarySource = sourceTasks.firstOrNull() ?: return

  val childrenMap = remember(allTasks) { TaskTreeCalculator.buildChildrenMap(allTasks) }
  val forbiddenParentIds = remember(sourceTasks, childrenMap) {
    val set = HashSet<String>()
    sourceTasks.forEach { src ->
      set.add(src.id)
      set.addAll(TaskTreeCalculator.collectDescendantIds(src.id, childrenMap))
    }
    set
  }
  val candidateParents = remember(allTasks, forbiddenParentIds) {
    allTasks.filter { !it.isGeneral && it.id !in forbiddenParentIds }
      .sortedBy { it.title.lowercase() }
  }

  var mode by remember { mutableStateOf(MoveDestinationMode.GENERAL) }
  var selectedAimId by remember { mutableStateOf(allAims.firstOrNull()?.id) }
  var selectedMilestoneId by remember {
    mutableStateOf(allAims.firstOrNull()?.milestones?.firstOrNull()?.id)
  }
  var selectedParentId by remember { mutableStateOf(candidateParents.firstOrNull()?.id) }
  var aimOnlyToggle by remember { mutableStateOf(primarySource.aimOnly) }

  val target: ReparentTarget? = remember(mode, selectedAimId, selectedMilestoneId, selectedParentId, aimOnlyToggle, allTasks) {
    when (mode) {
      MoveDestinationMode.GENERAL -> ReparentTarget.General()
      MoveDestinationMode.AIM -> selectedAimId?.let {
        ReparentTarget.AimRoot(aimId = it, aimOnly = aimOnlyToggle)
      }
      MoveDestinationMode.MILESTONE -> {
        val aId = selectedAimId
        val mId = selectedMilestoneId
        if (aId != null && mId != null) {
          ReparentTarget.Milestone(aimId = aId, milestoneId = mId, aimOnly = aimOnlyToggle)
        } else null
      }
      MoveDestinationMode.CHILD_TASK -> selectedParentId?.let { pId ->
        val parent = allTasks.firstOrNull { it.id == pId }
        ReparentTarget.ChildTask(
          parentTaskId = pId,
          aimId = parent?.aimId,
          milestoneId = parent?.milestoneId,
          aimOnly = parent?.aimOnly,
        )
      }
    }
  }

  val singlePreview = remember(target, primarySource, allTasks, allJournalEntries, allBlocks, isBatch) {
    if (!isBatch && target != null) {
      TaskTreeCalculator.buildReparentPlan(
        sourceTask = primarySource,
        target = target,
        allTasks = allTasks,
        allJournalEntries = allJournalEntries,
        allBlocks = allBlocks,
      )
    } else null
  }

  val canConfirm = target != null && (isBatch || singlePreview?.valid == true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)
        .padding(bottom = 28.dp),
    ) {
      Text(
        text = if (isBatch) "Move ${sourceTasks.size} tasks" else "Move \"${primarySource.title}\"",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        MoveDestinationMode.entries.forEach { option ->
          FilterChip(
            selected = mode == option,
            onClick = { mode = option },
            label = { Text(option.label, maxLines = 1) },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("move_mode_${option.name.lowercase()}"),
          )
        }
      }

      when (mode) {
        MoveDestinationMode.GENERAL -> {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              Icon(Icons.Outlined.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(
                text = "Moves to top-level General Tasks and clears Aim, Milestone, and parent links.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        MoveDestinationMode.AIM -> {
          if (allAims.isEmpty()) {
            Text(
              text = "No aims created yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              allAims.forEach { aim ->
                val selected = selectedAimId == aim.id
                MoveOptionRow(
                  selected = selected,
                  icon = Icons.Outlined.TrackChanges,
                  title = aim.title,
                  subtitle = "${aim.horizonTier.label} · ${aim.milestones.size} milestones",
                  onClick = { selectedAimId = aim.id },
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Aim-only (hide from Tasks list)", style = MaterialTheme.typography.labelLarge)
                  Text(
                    text = "Keep scoped inside this Aim's detail screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(checked = aimOnlyToggle, onCheckedChange = { aimOnlyToggle = it })
              }
            }
          }
        }

        MoveDestinationMode.MILESTONE -> {
          if (allAims.isEmpty()) {
            Text("No aims created yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              allAims.forEach { aim ->
                if (aim.milestones.isEmpty()) return@forEach
                Text(
                  text = aim.title,
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
                aim.milestones.forEach { ms ->
                  MoveOptionRow(
                    selected = selectedAimId == aim.id && selectedMilestoneId == ms.id,
                    icon = Icons.Outlined.Flag,
                    title = ms.title,
                    subtitle = if (ms.completed) "Completed" else "Active milestone",
                    onClick = {
                      selectedAimId = aim.id
                      selectedMilestoneId = ms.id
                    },
                  )
                }
              }
            }
          }
        }

        MoveDestinationMode.CHILD_TASK -> {
          if (candidateParents.isEmpty()) {
            Text(
              text = "No eligible parent tasks available.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              candidateParents.take(40).forEach { parent ->
                MoveOptionRow(
                  selected = selectedParentId == parent.id,
                  icon = Icons.Outlined.SubdirectoryArrowRight,
                  title = parent.title,
                  subtitle = parent.category,
                  onClick = { selectedParentId = parent.id },
                )
              }
            }
          }
        }
      }

      if (singlePreview != null) {
        Surface(
          color = if (singlePreview.valid) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
          } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp),
          ) {
            if (!singlePreview.valid) {
              Text(
                text = singlePreview.errorMessage ?: "Choose a different destination.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            } else {
              val parts = buildList {
                if (singlePreview.descendantCount > 0) add("${singlePreview.descendantCount} nested task(s) move together")
                if (singlePreview.journalUpdates.isNotEmpty()) add("${singlePreview.journalUpdates.size} journal log(s) re-linked")
                if (singlePreview.blockUpdates.isNotEmpty()) add("${singlePreview.blockUpdates.size} time block(s) re-linked")
                if (singlePreview.reopenedAncestorCount > 0) add("${singlePreview.reopenedAncestorCount} parent task(s) reopened")
              }
              Text(
                text = target?.let { TaskTreeCalculator.describeLocation(it, allAims, allTasks) }.orEmpty(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              if (parts.isNotEmpty()) {
                Text(
                  text = parts.joinToString(" · "),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
        ) {
          Text("Cancel")
        }
        Button(
          onClick = { target?.let(onConfirmMove) },
          enabled = canConfirm,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("move_task_confirm_button"),
        ) {
          Text("Move")
        }
      }
    }
  }
}

@Composable
private fun MoveOptionRow(
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  Surface(
    color = if (selected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLowest
    },
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(
      width = if (selected) 1.5.dp else 1.dp,
      color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
