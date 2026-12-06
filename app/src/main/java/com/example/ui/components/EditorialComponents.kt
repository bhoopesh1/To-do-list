package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import coil.compose.AsyncImage
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.ThemeMode
import com.example.viewmodel.TaskMetricsCalculator

import com.example.ui.theme.LocalPriorityPalette

@Composable
fun priorityAccentColor(priority: TaskPriority): Color {
  val palette = LocalPriorityPalette.current
  return when (priority) {
    TaskPriority.HIGH -> palette.high
    TaskPriority.MEDIUM -> palette.medium
    TaskPriority.LOW -> palette.low
  }
}

@Composable
fun priorityContainerColor(priority: TaskPriority): Color {
  val palette = LocalPriorityPalette.current
  return when (priority) {
    TaskPriority.HIGH -> palette.highContainer
    TaskPriority.MEDIUM -> palette.mediumContainer
    TaskPriority.LOW -> palette.lowContainer
  }
}

@Composable
fun priorityOnContainerColor(priority: TaskPriority): Color {
  val palette = LocalPriorityPalette.current
  return when (priority) {
    TaskPriority.HIGH -> palette.onHighContainer
    TaskPriority.MEDIUM -> palette.onMediumContainer
    TaskPriority.LOW -> palette.onLowContainer
  }
}

@Composable
fun SyncStatusPill(
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val (icon, label, containerColor, contentColor) = when {
    isGuest -> Quad(
      Icons.Outlined.PersonOutline,
      "Guest · On device",
      MaterialTheme.colorScheme.surfaceVariant,
      MaterialTheme.colorScheme.onSurfaceVariant,
    )
    !isOnline -> Quad(
      Icons.Outlined.CloudOff,
      "Offline · Local cache",
      MaterialTheme.colorScheme.tertiaryContainer,
      MaterialTheme.colorScheme.onTertiaryContainer,
    )
    hasPendingWrites -> Quad(
      Icons.Outlined.Sync,
      "Syncing changes",
      MaterialTheme.colorScheme.primaryContainer,
      MaterialTheme.colorScheme.onPrimaryContainer,
    )
    else -> Quad(
      Icons.Outlined.CloudDone,
      "Synced",
      MaterialTheme.colorScheme.secondaryContainer,
      MaterialTheme.colorScheme.onSecondaryContainer,
    )
  }

  Surface(
    color = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(50),
    modifier = modifier.testTag("sync_status_pill"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        modifier = Modifier.size(14.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
      )
    }
  }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun QuickThemeIconButton(
  themeMode: ThemeMode,
  onCycleTheme: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (icon, description) = when (themeMode) {
    ThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness to "Theme: System (tap to switch)"
    ThemeMode.LIGHT -> Icons.Outlined.LightMode to "Theme: Light (tap to switch)"
    ThemeMode.DARK -> Icons.Outlined.DarkMode to "Theme: Dark (tap to switch)"
  }
  IconButton(
    onClick = onCycleTheme,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .testTag("quick_theme_toggle"),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = description,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
fun PriorityBadge(
  priority: TaskPriority,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = priorityContainerColor(priority),
    contentColor = priorityOnContainerColor(priority),
    shape = RoundedCornerShape(8.dp),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Flag,
        contentDescription = null,
        modifier = Modifier.size(12.dp),
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = priority.label,
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}

@Composable
fun CategoryBadge(
  category: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Text(
      text = category,
      style = MaterialTheme.typography.labelMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorialTaskCard(
  task: TaskItem,
  isSelected: Boolean = false,
  onToggleComplete: () -> Unit,
  onClick: () -> Unit,
  onDelete: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val accentColor = priorityAccentColor(task.priorityTier)
  val overdue = remember(task.completed, task.dueAtMillis) { TaskMetricsCalculator.isOverdue(task) }
  val dueLabel = remember(task.dueAtMillis) { TaskMetricsCalculator.formatDueLabel(task.dueAtMillis) }
  val dailyTimeLabel = remember(task.dailyReminderEnabled, task.dailyReminderHour, task.dailyReminderMinute) {
    if (task.dailyReminderEnabled) {
      TaskMetricsCalculator.formatTimeOfDay(task.dailyReminderHour, task.dailyReminderMinute)
    } else null
  }

  val borderColor = if (isSelected) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.outlineVariant
  }

  Card(
    modifier = modifier
      .fillMaxWidth()
      .testTag("task_card_${task.id}")
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(
      containerColor = if (task.completed) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
      } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
      },
    ),
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 12.dp, horizontal = 12.dp),
    ) {
      // Priority accent bar
      Box(
        modifier = Modifier
          .padding(top = 6.dp)
          .width(3.dp)
          .height(34.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(if (task.completed) MaterialTheme.colorScheme.outline else accentColor),
      )

      // Accessible >= 48dp checkbox target
      val checkScale by animateFloatAsState(
        targetValue = if (task.completed) 1f else 0.92f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium,
        ),
        label = "checkScale",
      )
      val checkBg by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 120),
        label = "checkBg",
      )
      val checkBorder by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.primary else accentColor,
        animationSpec = tween(durationMillis = 120),
        label = "checkBorder",
      )

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .clickable(
            role = Role.Checkbox,
            onClick = onToggleComplete,
          )
          .semantics {
            contentDescription = if (task.completed) {
              "Mark ${task.title} incomplete"
            } else {
              "Mark ${task.title} complete"
            }
          }
          .testTag("task_checkbox_${task.id}"),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(22.dp)
            .scale(checkScale)
            .clip(RoundedCornerShape(7.dp))
            .background(checkBg)
            .border(width = 2.dp, color = checkBorder, shape = RoundedCornerShape(7.dp)),
        ) {
          if (task.completed) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(top = 4.dp),
      ) {
        Text(
          text = task.title,
          style = MaterialTheme.typography.titleMedium.copy(
            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
          ),
          color = if (task.completed) {
            MaterialTheme.colorScheme.onSurfaceVariant
          } else {
            MaterialTheme.colorScheme.onBackground
          },
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        if (task.notes.isNotBlank()) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = task.notes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PriorityBadge(priority = task.priorityTier)
          CategoryBadge(category = task.category)

          if (dailyTimeLabel != null) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Repeat,
                  contentDescription = null,
                  modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Daily · $dailyTimeLabel",
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                )
              }
            }
          }

          if (dueLabel != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(start = 2.dp, top = 3.dp),
            ) {
              Icon(
                imageVector = if (task.reminderEnabled && !task.completed) {
                  Icons.Outlined.NotificationsActive
                } else {
                  Icons.Outlined.Schedule
                },
                contentDescription = null,
                tint = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(3.dp))
              Text(
                text = if (task.dailyReminderEnabled) "Deadline: $dueLabel" else dueLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      if (onDelete != null) {
        IconButton(
          onClick = onDelete,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("task_delete_${task.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = "Delete ${task.title}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun EditorialEmptyState(
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 28.dp),
  ) {
    AsyncImage(
      model = R.drawable.img_empty_tasks,
      contentDescription = "Calm editorial empty task illustration",
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .widthIn(max = 260.dp)
        .fillMaxWidth()
        .height(175.dp)
        .clip(MaterialTheme.shapes.large)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    )
    Spacer(modifier = Modifier.height(18.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (actionLabel != null && onAction != null) {
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = onAction,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("empty_state_action_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
        )
      }
    }
  }
}
