package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.TaskTreeRow

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NestedTaskRow(
  row: TaskTreeRow,
  isSelected: Boolean,
  selectionMode: Boolean,
  onToggleExpand: () -> Unit,
  onToggleComplete: () -> Unit,
  onClick: () -> Unit,
  onDoubleClick: () -> Unit,
  onToggleSelect: () -> Unit,
  onAddChildTask: () -> Unit,
  onMoveTask: () -> Unit,
  onMoveUp: (() -> Unit)?,
  onMoveDown: (() -> Unit)?,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val task = row.task
  val indentDp = (row.depth.coerceAtMost(5) * 18).dp
  val prioColor = when (task.priorityTier) {
    TaskPriority.HIGH -> MaterialTheme.colorScheme.error
    TaskPriority.MEDIUM -> MaterialTheme.colorScheme.primary
    TaskPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .fillMaxWidth()
      .padding(start = indentDp),
  ) {
    if (row.depth > 0) {
      Icon(
        imageVector = Icons.Outlined.SubdirectoryArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.outline,
        modifier = Modifier
          .padding(end = 4.dp)
          .size(16.dp),
      )
    }

    Surface(
      color = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        row.isAncestorMatchOnly -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
      },
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(
        width = if (isSelected) 1.5.dp else 1.dp,
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
      ),
      modifier = Modifier
        .weight(1f)
        .alpha(if (row.isAncestorMatchOnly) 0.85f else 1f)
        .combinedClickable(
          onClick = if (selectionMode) onToggleSelect else onClick,
          onDoubleClick = onDoubleClick,
          onLongClick = onToggleSelect,
        )
        .testTag("nested_task_row_${task.id}"),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (selectionMode) {
            Checkbox(
              checked = isSelected,
              onCheckedChange = { onToggleSelect() },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("nested_task_select_${task.id}"),
            )
          } else {
            IconButton(
              onClick = onToggleComplete,
              modifier = Modifier.testTag("nested_task_check_${task.id}"),
            ) {
              Icon(
                imageVector = if (task.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (task.completed) "Mark incomplete" else "Mark complete",
                tint = if (task.completed) MaterialTheme.colorScheme.primary else prioColor,
                modifier = Modifier.size(22.dp),
              )
            }
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = task.title,
              style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (row.depth == 0) FontWeight.SemiBold else FontWeight.Medium,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
              ),
              color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = task.priorityTier.label,
                style = MaterialTheme.typography.labelSmall,
                color = prioColor,
              )
              if (row.childCount > 0) {
                Text(
                  text = "${row.treeProgress.subtreeDone}/${row.treeProgress.subtreeTotal} nested",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else if (task.hasSubtasks) {
                Text(
                  text = "${task.completedSubtaskCount}/${task.subtasks.size} steps",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (row.isAncestorMatchOnly) {
                Text(
                  text = "Parent context",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          if (row.childCount > 0) {
            IconButton(
              onClick = onToggleExpand,
              modifier = Modifier.testTag("nested_task_expand_${task.id}"),
            ) {
              Icon(
                imageVector = if (row.isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (row.isExpanded) "Collapse subtasks" else "Expand subtasks",
              )
            }
          }
        }

        if (!selectionMode) {
          Row(
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp),
          ) {
            if (onMoveUp != null) {
              IconButton(
                onClick = onMoveUp,
                modifier = Modifier.testTag("nested_task_up_${task.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ArrowUpward,
                  contentDescription = "Move up",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            if (onMoveDown != null) {
              IconButton(
                onClick = onMoveDown,
                modifier = Modifier.testTag("nested_task_down_${task.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ArrowDownward,
                  contentDescription = "Move down",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            Spacer(modifier = Modifier.width(2.dp))
            IconButton(
              onClick = onAddChildTask,
              modifier = Modifier.testTag("nested_task_add_child_${task.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Add child task",
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = onMoveTask,
              modifier = Modifier.testTag("nested_task_move_${task.id}"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.DriveFileMove,
                contentDescription = "Move task",
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = onDelete,
              modifier = Modifier.testTag("nested_task_delete_${task.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete task",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

fun buildTaskSiblingOrder(
  rows: List<TaskTreeRow>,
  parentTaskId: String?,
): List<String> = rows
  .filter { (it.task.parentTaskId?.takeIf { p -> p.isNotBlank() }) == (parentTaskId?.takeIf { p -> p.isNotBlank() }) }
  .map { it.task.id }

fun findParentCandidateTasks(
  sourceTask: TaskItem,
  allTasks: List<TaskItem>,
  childrenMap: Map<String, List<TaskItem>>,
  descendantIds: Set<String>,
): List<TaskItem> = allTasks
  .filter { it.id != sourceTask.id && it.id !in descendantIds && !it.isGeneral }
  .sortedBy { it.title.lowercase() }
