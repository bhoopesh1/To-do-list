package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.model.AimItem
import com.example.data.model.JumpTargetResolution
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.TimeBlockTimelineLayout
import com.example.data.model.TimeBlockTimelineRow
import com.example.data.model.UiState
import com.example.ui.components.AimBadge
import com.example.ui.components.CategoryBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.TaskSubtaskProgressRow
import com.example.ui.components.priorityAccentColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TIMELINE_SLOT_HEIGHT = 60.dp
private val TIMELINE_SLOT_GAP = 8.dp
private val TIMELINE_RAIL_WIDTH = 82.dp

@Composable
fun TimeBlockingScreen(
  blocksState: UiState<List<TimeBlockItem>>,
  selectedDayKey: String,
  selectedDayBlocks: List<TimeBlockItem>,
  tasksById: Map<String, TaskItem> = emptyMap(),
  aimsById: Map<String, AimItem> = emptyMap(),
  slotMinutes: Int,
  dayStartMinute: Int,
  dayEndMinute: Int,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean,
  onSlotMinutesChange: (Int) -> Unit = {},
  onPreviousDay: () -> Unit,
  onNextDay: () -> Unit,
  onJumpToday: () -> Unit,
  onOpenSettings: () -> Unit,
  onToggleCompleted: (TimeBlockItem, TaskItem?) -> Unit,
  onEditBlock: (TimeBlockItem) -> Unit,
  onOpenLinkedTask: (TaskItem) -> Unit = {},
  onToggleLinkedSubtask: (TaskItem, String) -> Unit = { _, _ -> },
  onToggleLinkedSubtaskForDay: ((TaskItem, String, String) -> Unit)? = null,
  onToggleLinkedSubtaskChild: (TaskItem, String, String, String) -> Unit = { _, _, _, _ -> },
  onOpenSubtaskEditor: (TaskItem, SubtaskItem) -> Unit = { _, _ -> },
  onDeleteBlock: (TimeBlockItem) -> Unit,
  onNewBlockAt: (startMinuteOfDay: Int, durationMinutes: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var todayKey by remember { mutableStateOf(TimeBlockFormatters.dayKeyForMillis()) }
  var currentMinuteOfDay by remember { mutableIntStateOf(currentMinuteOfDayNow()) }

  LifecycleResumeEffect(Unit) {
    val current = TimeBlockFormatters.dayKeyForMillis()
    if (current != todayKey) {
      todayKey = current
    }
    currentMinuteOfDay = currentMinuteOfDayNow()
    onPauseOrDispose {}
  }

  val isViewingToday = selectedDayKey == todayKey
  LaunchedEffect(isViewingToday) {
    if (!isViewingToday) return@LaunchedEffect
    while (true) {
      delay(60_000L)
      currentMinuteOfDay = currentMinuteOfDayNow()
      val current = TimeBlockFormatters.dayKeyForMillis()
      if (current != todayKey) {
        todayKey = current
      }
    }
  }

  val safeSlotMinutes = slotMinutes.coerceIn(5, 1440)
  val safeDayStart = dayStartMinute.coerceIn(0, 1380)
  val safeDayEnd = dayEndMinute.coerceIn(safeDayStart + 60, 1440)
  val slotStarts = remember(safeSlotMinutes, safeDayStart, safeDayEnd) {
    generateSequence(safeDayStart) { it + safeSlotMinutes }
      .takeWhile { it < safeDayEnd }
      .toList()
  }
  val slotTimeByStart = remember(slotStarts, safeDayEnd) {
    buildMap(slotStarts.size + 1) {
      slotStarts.forEach { slot -> put(slot, TimeBlockFormatters.formatMinuteOfDay(slot)) }
      put(safeDayEnd, TimeBlockFormatters.formatMinuteOfDay(safeDayEnd))
    }
  }
  val currentSlotStart = if (isViewingToday && currentMinuteOfDay in safeDayStart until safeDayEnd) {
    safeDayStart + ((currentMinuteOfDay - safeDayStart) / safeSlotMinutes) * safeSlotMinutes
  } else {
    null
  }
  val currentSlotIndex = if (currentSlotStart != null && slotStarts.isNotEmpty()) {
    ((currentSlotStart - safeDayStart) / safeSlotMinutes).coerceIn(0, slotStarts.lastIndex)
  } else {
    null
  }
  val timelinePlan = remember(slotStarts, safeSlotMinutes, safeDayStart, safeDayEnd, selectedDayBlocks) {
    TimeBlockTimelineLayout.buildTimelinePlan(
      slotStarts = slotStarts,
      slotMinutes = safeSlotMinutes,
      dayStartMinute = safeDayStart,
      dayEndMinute = safeDayEnd,
      dayBlocks = selectedDayBlocks,
    )
  }
  val outsideWindowBlocks = remember(selectedDayBlocks, safeDayStart, safeDayEnd) {
    selectedDayBlocks.filter { block ->
      val end = block.startMinuteOfDay + block.durationMinutes.coerceAtLeast(1)
      end <= safeDayStart || block.startMinuteOfDay >= safeDayEnd
    }
  }
  val headerItemCount = if (outsideWindowBlocks.isNotEmpty()) 1 + outsideWindowBlocks.size else 0
  val daySummaryLabel = remember(selectedDayBlocks) {
    if (selectedDayBlocks.isEmpty()) {
      null
    } else {
      val totalMinutes = selectedDayBlocks.sumOf { it.durationMinutes }
      val doneCount = selectedDayBlocks.count { it.completed }
      val countLabel = if (selectedDayBlocks.size == 1) "1 block" else "${selectedDayBlocks.size} blocks"
      "$countLabel · ${TimeBlockDuration.formatMinutes(totalMinutes)} planned · $doneCount done"
    }
  }

  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current
  val blocksLoaded = blocksState is UiState.Success
  var selectedJumpTargetMinute by rememberSaveable(selectedDayKey) { mutableStateOf<Int?>(null) }

  val activeJumpResolution: JumpTargetResolution? = remember(
    selectedJumpTargetMinute,
    timelinePlan,
    selectedDayBlocks,
    safeSlotMinutes,
    safeDayStart,
    safeDayEnd,
  ) {
    selectedJumpTargetMinute?.let { targetMinute ->
      TimeBlockTimelineLayout.resolveJumpTarget(
        timelinePlan = timelinePlan,
        dayBlocks = selectedDayBlocks,
        slotMinutes = safeSlotMinutes,
        dayStartMinute = safeDayStart,
        dayEndMinute = safeDayEnd,
        targetMinute = targetMinute,
      )
    }
  }

  LaunchedEffect(selectedDayKey, safeSlotMinutes, blocksLoaded) {
    if (!blocksLoaded || slotStarts.size <= 6 || timelinePlan.rowIndexBySlotIndex.isEmpty()) return@LaunchedEffect
    val focusMinute = selectedJumpTargetMinute
      ?: selectedDayBlocks
        .firstOrNull { block ->
          val end = block.startMinuteOfDay + block.durationMinutes.coerceAtLeast(1)
          end > safeDayStart && block.startMinuteOfDay < safeDayEnd
        }
        ?.startMinuteOfDay
        ?.coerceIn(safeDayStart, safeDayEnd - 1)
      ?: currentSlotStart
      ?: 480.coerceIn(safeDayStart, (safeDayEnd - safeSlotMinutes).coerceAtLeast(safeDayStart))
    val focusIndex = ((focusMinute - safeDayStart) / safeSlotMinutes).coerceIn(0, slotStarts.lastIndex)
    val rowIndex = timelinePlan.rowIndexBySlotIndex.getOrElse(focusIndex) { focusIndex }
    val scrollTarget = (headerItemCount + rowIndex - 1).coerceAtLeast(0)
    listState.scrollToItem(scrollTarget)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(modifier = Modifier.height(12.dp))

    // Top Header
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 920.dp)
        .align(Alignment.CenterHorizontally),
    ) {
      Text(
        text = "Time Blocking",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .weight(1f)
          .padding(end = 8.dp),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        SyncStatusPill(
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
        )
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("time_block_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Tune,
            contentDescription = "Time block settings",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Day switcher (combine option removed for a clean timeline)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Start,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 920.dp)
        .align(Alignment.CenterHorizontally),
    ) {
      IconButton(
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPreviousDay()
        },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("blocks_prev_day_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
      }
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onJumpToday()
          }
          .testTag("blocks_day_label"),
      ) {
        Text(
          text = TimeBlockFormatters.formatDayTitle(selectedDayKey, todayKey),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
      }
      IconButton(
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onNextDay()
        },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("blocks_next_day_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    if (blocksState is UiState.Loading) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      return
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .widthIn(max = 920.dp)
        .align(Alignment.CenterHorizontally),
    ) {
      if (daySummaryLabel != null) {
        Text(
          text = daySummaryLabel,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(bottom = 6.dp),
        )
      }

      BlockSizeAndJumpCard(
        selectedSlotMinutes = safeSlotMinutes,
        isViewingToday = isViewingToday,
        currentMinuteOfDay = currentMinuteOfDay,
        selectedJumpMinute = selectedJumpTargetMinute,
        onSelectSlotMinutes = { newMinutes ->
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSlotMinutesChange(newMinutes)
        },
        onJumpToMinute = { targetMinute ->
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          selectedJumpTargetMinute = targetMinute
          val resolved = TimeBlockTimelineLayout.resolveJumpTarget(
            timelinePlan = timelinePlan,
            dayBlocks = selectedDayBlocks,
            slotMinutes = safeSlotMinutes,
            dayStartMinute = safeDayStart,
            dayEndMinute = safeDayEnd,
            targetMinute = targetMinute,
          )
          if (resolved != null) {
            scope.launch {
              listState.animateScrollToItem((headerItemCount + resolved.rowIndex).coerceAtLeast(0))
            }
          }
        },
      )

      AnimatedVisibility(visible = activeJumpResolution != null) {
        val jumpRes = activeJumpResolution
        if (jumpRes != null) {
          val selectedHourLabel = TimeBlockFormatters.formatMinuteOfDay(jumpRes.targetMinute)
          val quickStartLabel = TimeBlockFormatters.formatMinuteOfDay(jumpRes.suggestedBlockStartMinute)
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 8.dp)
              .testTag("jump_quick_block_banner"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = if (jumpRes.isOccupied) {
                    "$selectedHourLabel is busy"
                  } else {
                    "Selected: $selectedHourLabel"
                  },
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (jumpRes.isOccupied) {
                    "Next open time: $quickStartLabel (${TimeBlockDuration.formatMinutes(jumpRes.suggestedBlockDurationMinutes)})"
                  } else {
                    "Quick ${TimeBlockDuration.formatMinutes(jumpRes.suggestedBlockDurationMinutes)} block at $quickStartLabel"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Button(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onNewBlockAt(jumpRes.suggestedBlockStartMinute, jumpRes.suggestedBlockDurationMinutes)
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                  .heightIn(min = 40.dp)
                  .testTag("jump_quick_block_button"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Block $quickStartLabel", maxLines = 1)
              }
              IconButton(
                onClick = { selectedJumpTargetMinute = null },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = "Clear selected hour",
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      TimeBlockSlotsList(
        timelineRows = timelinePlan.rows,
        slotTimeByStart = slotTimeByStart,
        slotMinutes = safeSlotMinutes,
        dayEndMinute = safeDayEnd,
        currentMinuteOfDay = if (isViewingToday) currentMinuteOfDay else null,
        currentSlotStart = currentSlotStart,
        highlightedRowKey = activeJumpResolution?.rowKey,
        outsideWindowBlocks = outsideWindowBlocks,
        tasksById = tasksById,
        aimsById = aimsById,
        listState = listState,
        onNewBlockInWindow = onNewBlockAt,
        onToggleCompleted = onToggleCompleted,
        onEditBlock = onEditBlock,
        onOpenLinkedTask = onOpenLinkedTask,
        onToggleLinkedSubtask = onToggleLinkedSubtask,
        onToggleLinkedSubtaskForDay = onToggleLinkedSubtaskForDay,
        onToggleLinkedSubtaskChild = onToggleLinkedSubtaskChild,
        onOpenSubtaskEditor = onOpenSubtaskEditor,
        onDeleteBlock = onDeleteBlock,
      )
    }
  }
}

@Composable
private fun BlockSizeAndJumpCard(
  selectedSlotMinutes: Int,
  isViewingToday: Boolean,
  currentMinuteOfDay: Int,
  selectedJumpMinute: Int?,
  onSelectSlotMinutes: (Int) -> Unit,
  onJumpToMinute: (Int) -> Unit,
) {
  val jumpTargets = remember {
    listOf(
      "6 AM" to 360,
      "9 AM" to 540,
      "12 PM" to 720,
      "3 PM" to 900,
      "6 PM" to 1080,
      "9 PM" to 1260,
    )
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("time_block_controls_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        Text(
          text = "Block size:",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
        TimeBlockDuration.entries.forEach { duration ->
          val selected = selectedSlotMinutes == duration.minutes
          Surface(
            onClick = { onSelectSlotMinutes(duration.minutes) },
            color = if (selected) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
              1.dp,
              if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
              .heightIn(min = 36.dp)
              .testTag("block_size_${duration.shortLabel}"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            ) {
              Text(
                text = duration.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) {
                  MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(7.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
      Spacer(modifier = Modifier.height(7.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        Text(
          text = "Jump:",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
        if (isViewingToday) {
          val nowSelected = selectedJumpMinute == currentMinuteOfDay
          Surface(
            onClick = { onJumpToMinute(currentMinuteOfDay) },
            color = if (nowSelected) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.primaryContainer
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            modifier = Modifier
              .heightIn(min = 36.dp)
              .testTag("jump_now_chip"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = "Now",
                style = MaterialTheme.typography.labelMedium,
                color = if (nowSelected) {
                  MaterialTheme.colorScheme.onPrimary
                } else {
                  MaterialTheme.colorScheme.onPrimaryContainer
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
              )
            }
          }
        }
        jumpTargets.forEach { (label, minute) ->
          val selected = selectedJumpMinute == minute
          Surface(
            onClick = { onJumpToMinute(minute) },
            color = if (selected) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              MaterialTheme.colorScheme.surfaceContainerLow
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
              1.dp,
              if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
              .heightIn(min = 36.dp)
              .testTag("jump_hour_$minute"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                  MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TimeBlockSlotsList(
  timelineRows: List<TimeBlockTimelineRow>,
  slotTimeByStart: Map<Int, String>,
  slotMinutes: Int,
  dayEndMinute: Int,
  currentMinuteOfDay: Int?,
  currentSlotStart: Int?,
  highlightedRowKey: String?,
  outsideWindowBlocks: List<TimeBlockItem>,
  tasksById: Map<String, TaskItem>,
  aimsById: Map<String, AimItem>,
  listState: androidx.compose.foundation.lazy.LazyListState,
  onNewBlockInWindow: (startMinuteOfDay: Int, durationMinutes: Int) -> Unit,
  onToggleCompleted: (TimeBlockItem, TaskItem?) -> Unit,
  onEditBlock: (TimeBlockItem) -> Unit,
  onOpenLinkedTask: (TaskItem) -> Unit,
  onToggleLinkedSubtask: (TaskItem, String) -> Unit,
  onToggleLinkedSubtaskForDay: ((TaskItem, String, String) -> Unit)?,
  onToggleLinkedSubtaskChild: (TaskItem, String, String, String) -> Unit,
  onOpenSubtaskEditor: (TaskItem, SubtaskItem) -> Unit,
  onDeleteBlock: (TimeBlockItem) -> Unit,
) {
  val slotShape = MaterialTheme.shapes.medium
  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val remainingBg = secondaryColor.copy(alpha = 0.10f)
  val nowSlotBg = primaryColor.copy(alpha = 0.08f)
  val emptyBg = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)
  val remainingBorder = secondaryColor.copy(alpha = 0.45f)
  val nowSlotBorder = primaryColor.copy(alpha = 0.7f)
  val emptyBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)

  LazyColumn(
    state = listState,
    contentPadding = PaddingValues(bottom = 88.dp),
    verticalArrangement = Arrangement.spacedBy(TIMELINE_SLOT_GAP),
    modifier = Modifier.fillMaxSize(),
  ) {

    if (outsideWindowBlocks.isNotEmpty()) {
      item(key = "outside_window_header", contentType = "section_header") {
        Text(
          text = "Scheduled outside day window",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      items(
        items = outsideWindowBlocks,
        key = { "outside_${it.id}" },
        contentType = { "block_card" },
      ) { block ->
        val linkedTask = block.linkedTaskId?.let { tasksById[it] }
        val aimTitle = (block.aimId?.takeIf { it.isNotBlank() } ?: linkedTask?.aimId?.takeIf { it.isNotBlank() })?.let { aimsById[it]?.title }
        TimeBlockCard(
          block = block,
          linkedTask = linkedTask,
          aimTitle = aimTitle,
          slotMinutes = slotMinutes,
          coveredSlotCount = 1,
          onToggleCompleted = { onToggleCompleted(block, linkedTask) },
          onEditBlock = onEditBlock,
          onOpenLinkedTask = onOpenLinkedTask,
          onToggleLinkedSubtask = onToggleLinkedSubtask,
          onToggleLinkedSubtaskForDay = onToggleLinkedSubtaskForDay,
          onToggleLinkedSubtaskChild = onToggleLinkedSubtaskChild,
          onOpenSubtaskEditor = onOpenSubtaskEditor,
          onDeleteBlock = onDeleteBlock,
          modifier = Modifier.animateItem(),
        )
      }
    }

    items(
      items = timelineRows,
      key = { "${slotMinutes}_${it.rowKey}" },
      contentType = { row ->
        when (row) {
          is TimeBlockTimelineRow.EmptySlot -> "empty_slot"
          is TimeBlockTimelineRow.OccupiedSpan -> "occupied_span"
        }
      },
    ) { row ->
      when (row) {
        is TimeBlockTimelineRow.EmptySlot -> {
          val slotStart = row.slotStart
          val slotEnd = row.slotEnd
          val duration = row.durationMinutes
          val isCurrentSlot = currentMinuteOfDay != null && currentMinuteOfDay in slotStart until slotEnd
          val isJumpTarget = highlightedRowKey == row.rowKey
          val startText = slotTimeByStart[slotStart] ?: TimeBlockFormatters.formatMinuteOfDay(slotStart)
          val endText = slotTimeByStart[slotEnd] ?: TimeBlockFormatters.formatMinuteOfDay(slotEnd)
          val rangeDisplay = TimeBlockFormatters.formatSlotRange(slotStart, slotEnd)
          val slotLabel = when {
            row.isRemainingGap -> "Remaining ${TimeBlockDuration.formatMinutes(duration)} slot · Push work here"
            slotMinutes == 1440 -> "Full day block (1d)"
            else -> "Open ${TimeBlockDuration.formatMinutes(duration)} slot"
          }

          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth(),
          ) {
            SlotTimeMarkerColumn(
              startTimeText = startText,
              endTimeText = endText,
              isCurrentSlot = isCurrentSlot,
              isHighlighted = row.isRemainingGap || isJumpTarget,
              primaryColor = primaryColor,
              modifier = Modifier
                .width(TIMELINE_RAIL_WIDTH)
                .padding(top = 10.dp, end = 6.dp),
            )

            EmptyTimeSlotRow(
              slotStart = slotStart,
              rangeText = rangeDisplay,
              label = slotLabel,
              isRemainingGap = row.isRemainingGap,
              isJumpHighlighted = isJumpTarget,
              backgroundColor = when {
                isJumpTarget -> primaryColor.copy(alpha = 0.14f)
                isCurrentSlot -> nowSlotBg
                row.isRemainingGap -> remainingBg
                else -> emptyBg
              },
              borderColor = when {
                isJumpTarget -> primaryColor
                isCurrentSlot -> nowSlotBorder
                row.isRemainingGap -> remainingBorder
                else -> emptyBorder
              },
              shape = slotShape,
              onClick = { onNewBlockInWindow(slotStart, duration) },
              modifier = Modifier.weight(1f),
            )
          }
        }

        is TimeBlockTimelineRow.OccupiedSpan -> {
          val spanCount = row.coveredSlotStarts.size
          val visualSlotCount = spanCount.coerceAtMost(8)
          val spanHeight = if (spanCount > 1) {
            (TIMELINE_SLOT_HEIGHT * visualSlotCount) + (TIMELINE_SLOT_GAP * (visualSlotCount - 1))
          } else {
            0.dp
          }
          val blocksToRender = remember(row) {
            listOf(row.primaryBlock) + row.additionalOverlappingBlocks
          }

          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth(),
          ) {
            OccupiedTimeRail(
              coveredSlotStarts = row.coveredSlotStarts,
              slotMinutes = slotMinutes,
              dayEndMinute = dayEndMinute,
              occupiedStartMinute = row.occupiedStartMinute,
              occupiedEndMinute = row.occupiedEndMinute,
              totalCoveredSlotCount = row.totalCoveredSlotCount,
              slotTimeByStart = slotTimeByStart,
              currentSlotStart = currentSlotStart,
              currentMinuteOfDay = currentMinuteOfDay,
              spanHeight = spanHeight,
              primaryColor = primaryColor,
              modifier = Modifier.width(TIMELINE_RAIL_WIDTH),
            )

            Column(
              verticalArrangement = Arrangement.spacedBy(TIMELINE_SLOT_GAP),
              modifier = Modifier.weight(1f),
            ) {
              blocksToRender.forEachIndexed { idx, block ->
                val linkedTask = block.linkedTaskId?.let { tasksById[it] }
                val aimTitle = (block.aimId?.takeIf { it.isNotBlank() } ?: linkedTask?.aimId?.takeIf { it.isNotBlank() })?.let { aimsById[it]?.title }
                val cardCoveredSlots = if (idx == 0) {
                  row.totalCoveredSlotCount
                } else {
                  TimeBlockTimelineLayout.countCoveredSlots(
                    startMinuteOfDay = block.startMinuteOfDay,
                    durationMinutes = block.durationMinutes,
                    slotMinutes = slotMinutes,
                  )
                }
                val cardMinHeight = if (idx == 0 && row.additionalOverlappingBlocks.isEmpty()) {
                  spanHeight
                } else {
                  0.dp
                }
                TimeBlockCard(
                  block = block,
                  linkedTask = linkedTask,
                  aimTitle = aimTitle,
                  slotMinutes = slotMinutes,
                  coveredSlotCount = cardCoveredSlots,
                  minCardHeight = cardMinHeight,
                  isJumpHighlighted = highlightedRowKey == row.rowKey && idx == 0,
                  onToggleCompleted = { onToggleCompleted(block, linkedTask) },
                  onEditBlock = onEditBlock,
                  onOpenLinkedTask = onOpenLinkedTask,
                  onToggleLinkedSubtask = onToggleLinkedSubtask,
                  onToggleLinkedSubtaskForDay = onToggleLinkedSubtaskForDay,
                  onToggleLinkedSubtaskChild = onToggleLinkedSubtaskChild,
                  onOpenSubtaskEditor = onOpenSubtaskEditor,
                  onDeleteBlock = onDeleteBlock,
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
private fun SlotTimeMarkerColumn(
  startTimeText: String,
  endTimeText: String,
  isCurrentSlot: Boolean,
  isHighlighted: Boolean,
  primaryColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    Text(
      text = startTimeText,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
      color = when {
        isCurrentSlot || isHighlighted -> primaryColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
      },
      fontWeight = if (isCurrentSlot || isHighlighted) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
    )
    Text(
      text = "- $endTimeText",
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
      color = when {
        isCurrentSlot -> primaryColor.copy(alpha = 0.85f)
        isHighlighted -> primaryColor.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
      },
      maxLines = 1,
    )
    if (isCurrentSlot) {
      Spacer(modifier = Modifier.height(3.dp))
      Surface(
        color = primaryColor,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(6.dp),
      ) {
        Text(
          text = "NOW",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
private fun OccupiedTimeRail(
  coveredSlotStarts: List<Int>,
  slotMinutes: Int,
  dayEndMinute: Int,
  occupiedStartMinute: Int,
  occupiedEndMinute: Int,
  totalCoveredSlotCount: Int,
  slotTimeByStart: Map<Int, String>,
  currentSlotStart: Int?,
  currentMinuteOfDay: Int?,
  spanHeight: Dp,
  primaryColor: Color,
  modifier: Modifier = Modifier,
) {
  if (coveredSlotStarts.size <= 1) {
    val startLabel = slotTimeByStart[occupiedStartMinute]
      ?: TimeBlockFormatters.formatMinuteOfDay(occupiedStartMinute)
    val endLabel = slotTimeByStart[occupiedEndMinute]
      ?: TimeBlockFormatters.formatMinuteOfDay(occupiedEndMinute)
    val isCurrent = currentMinuteOfDay != null &&
      currentMinuteOfDay in occupiedStartMinute until occupiedEndMinute
    SlotTimeMarkerColumn(
      startTimeText = startLabel,
      endTimeText = endLabel,
      isCurrentSlot = isCurrent,
      isHighlighted = true,
      primaryColor = primaryColor,
      modifier = modifier.padding(top = 10.dp, end = 6.dp),
    )
  } else if (coveredSlotStarts.size <= 8) {
    Column(
      verticalArrangement = Arrangement.spacedBy(TIMELINE_SLOT_GAP),
      modifier = modifier,
    ) {
      coveredSlotStarts.forEachIndexed { idx, slotStart ->
        val slotStartDisplay = if (idx == 0) {
          occupiedStartMinute.coerceAtLeast(slotStart)
        } else {
          slotStart
        }
        val nominalEnd = (slotStart + slotMinutes).coerceAtMost(dayEndMinute)
        val slotEndDisplay = if (idx == coveredSlotStarts.lastIndex) {
          occupiedEndMinute.coerceAtMost(nominalEnd)
        } else {
          nominalEnd
        }
        val startText = slotTimeByStart[slotStartDisplay]
          ?: TimeBlockFormatters.formatMinuteOfDay(slotStartDisplay)
        val endText = slotTimeByStart[slotEndDisplay]
          ?: TimeBlockFormatters.formatMinuteOfDay(slotEndDisplay)
        val isCurrent = slotStart == currentSlotStart ||
          (currentMinuteOfDay != null && currentMinuteOfDay in slotStartDisplay until slotEndDisplay)
        Row(
          verticalAlignment = Alignment.Top,
          modifier = Modifier
            .fillMaxWidth()
            .height(TIMELINE_SLOT_HEIGHT)
            .padding(top = 8.dp, end = 4.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = startText,
              style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
              color = if (idx == 0 || isCurrent) primaryColor else primaryColor.copy(alpha = 0.72f),
              fontWeight = if (idx == 0 || isCurrent) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
            )
            Text(
              text = "- $endText",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
              color = primaryColor.copy(alpha = 0.70f),
              maxLines = 1,
            )
            if (isCurrent) {
              Spacer(modifier = Modifier.height(2.dp))
              Surface(
                color = primaryColor,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = "NOW",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
              }
            }
          }
          Box(
            modifier = Modifier
              .padding(top = 4.dp)
              .width(3.dp)
              .height(28.dp)
              .background(
                color = if (idx == 0) primaryColor else primaryColor.copy(alpha = 0.35f),
                shape = RoundedCornerShape(2.dp),
              ),
          )
        }
      }
    }
  } else {
    val firstLabel = slotTimeByStart[occupiedStartMinute]
      ?: TimeBlockFormatters.formatMinuteOfDay(occupiedStartMinute)
    val lastLabel = slotTimeByStart[occupiedEndMinute]
      ?: TimeBlockFormatters.formatMinuteOfDay(occupiedEndMinute)
    val hasNowInside = currentMinuteOfDay != null &&
      currentMinuteOfDay in occupiedStartMinute until occupiedEndMinute
    Column(
      verticalArrangement = Arrangement.SpaceBetween,
      modifier = modifier
        .height(spanHeight)
        .padding(top = 12.dp, bottom = 12.dp, end = 6.dp),
    ) {
      Text(
        text = firstLabel,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
        color = primaryColor,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "$totalCoveredSlotCount slots",
          style = MaterialTheme.typography.labelSmall,
          color = primaryColor.copy(alpha = 0.78f),
          maxLines = 1,
        )
        if (hasNowInside) {
          Surface(
            color = primaryColor,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = "NOW",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
          }
        }
      }
      Text(
        text = "- $lastLabel",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
        color = primaryColor.copy(alpha = 0.72f),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun EmptyTimeSlotRow(
  slotStart: Int,
  rangeText: String,
  label: String,
  isRemainingGap: Boolean,
  isJumpHighlighted: Boolean = false,
  backgroundColor: Color,
  borderColor: Color,
  shape: androidx.compose.ui.graphics.Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = modifier
      .heightIn(min = TIMELINE_SLOT_HEIGHT)
      .clip(shape)
      .background(backgroundColor, shape)
      .border(if (isJumpHighlighted) 1.75.dp else 1.dp, borderColor, shape)
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("empty_slot_$slotStart"),
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .padding(end = 8.dp),
    ) {
      Text(
        text = rangeText,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
        color = if (isRemainingGap) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Icon(
      imageVector = Icons.Rounded.Add,
      contentDescription = "Add block for $rangeText",
      tint = if (isRemainingGap) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(18.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun TimeBlockCard(
  block: TimeBlockItem,
  linkedTask: TaskItem?,
  aimTitle: String? = null,
  slotMinutes: Int,
  coveredSlotCount: Int,
  minCardHeight: Dp = 0.dp,
  isJumpHighlighted: Boolean = false,
  onToggleCompleted: () -> Unit,
  onEditBlock: (TimeBlockItem) -> Unit,
  onOpenLinkedTask: (TaskItem) -> Unit,
  onToggleLinkedSubtask: (TaskItem, String) -> Unit,
  onToggleLinkedSubtaskForDay: ((TaskItem, String, String) -> Unit)? = null,
  onToggleLinkedSubtaskChild: (TaskItem, String, String, String) -> Unit = { _, _, _, _ -> },
  onOpenSubtaskEditor: (TaskItem, SubtaskItem) -> Unit = { _, _ -> },
  onDeleteBlock: (TimeBlockItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  val accentColor = priorityAccentColor(block.priorityTier)
  val containerColor by animateColorAsState(
    targetValue = when {
      isJumpHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
      block.completed -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
      else -> MaterialTheme.colorScheme.surfaceContainerLowest
    },
    animationSpec = tween(durationMillis = 160),
    label = "blockContainerColor",
  )
  val primaryColor = MaterialTheme.colorScheme.primary
  val rangeText = remember(block.startMinuteOfDay, block.durationMinutes) {
    "${TimeBlockDuration.formatMinutes(block.durationMinutes)} · ${TimeBlockFormatters.formatSlotRange(block.startMinuteOfDay, block.endMinuteOfDay)}"
  }
  val hasLinkedSubtasks = linkedTask?.hasSubtasks == true
  val linkedSubtask = remember(linkedTask, block.linkedSubtaskId) {
    block.linkedSubtaskId?.takeIf { it.isNotBlank() }?.let { subId ->
      linkedTask?.subtasks?.firstOrNull { it.id == subId }
    }
  }
  var subtasksExpanded by rememberSaveable(block.id) { mutableStateOf(true) }

  val displayNotes = remember(block.notes, hasLinkedSubtasks) {
    if (!hasLinkedSubtasks) {
      block.notes
    } else {
      block.notes
        .lines()
        .filterNot { line ->
          val trimmed = line.trim()
          trimmed.startsWith("[ ] ") || trimmed.startsWith("[x] ") || trimmed.startsWith("[X] ")
        }
        .joinToString("\n")
        .trim()
    }
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(
      width = if (isJumpHighlighted) 1.75.dp else 1.dp,
      color = if (isJumpHighlighted) primaryColor else MaterialTheme.colorScheme.outlineVariant,
    ),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier
      .fillMaxWidth()
      .then(if (minCardHeight > 0.dp) Modifier.heightIn(min = minCardHeight) else Modifier)
      .clip(MaterialTheme.shapes.medium)
      .combinedClickable(
        onClick = {
          if (hasLinkedSubtasks) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            subtasksExpanded = !subtasksExpanded
          } else if (linkedTask == null) {
            onEditBlock(block)
          }
        },
        onDoubleClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          if (linkedTask != null && linkedSubtask != null) {
            onOpenSubtaskEditor(linkedTask, linkedSubtask)
          } else if (linkedTask != null) {
            onOpenLinkedTask(linkedTask)
          } else {
            onEditBlock(block)
          }
        },
      )
      .testTag("time_block_card_${block.id}"),
  ) {
    Column(
      verticalArrangement = if (minCardHeight > 0.dp) Arrangement.SpaceBetween else Arrangement.Top,
      modifier = Modifier
        .fillMaxWidth()
        .then(if (minCardHeight > 0.dp) Modifier.heightIn(min = minCardHeight) else Modifier)
        .padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier = Modifier
            .padding(top = 6.dp)
            .width(3.dp)
            .height(34.dp)
            .background(
              color = if (block.completed) MaterialTheme.colorScheme.outline else accentColor,
              shape = RoundedCornerShape(4.dp),
            ),
        )

        val checkProgress by animateFloatAsState(
          targetValue = if (block.completed) 1f else 0f,
          animationSpec = tween(durationMillis = 130),
          label = "blockCheckProgress",
        )
        val checkScale by animateFloatAsState(
          targetValue = if (block.completed) 1f else 0.94f,
          animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
          ),
          label = "blockCheckScale",
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
              role = Role.Checkbox,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleCompleted()
              },
            )
            .semantics { contentDescription = "Toggle completion for ${block.title}" }
            .testTag("time_block_checkbox_${block.id}"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(22.dp)
              .graphicsLayer {
                scaleX = checkScale
                scaleY = checkScale
              }
              .drawBehind {
                val corner = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                val border = lerp(accentColor, primaryColor, checkProgress)
                if (checkProgress > 0.01f) {
                  drawRoundRect(
                    color = primaryColor.copy(alpha = checkProgress),
                    cornerRadius = corner,
                  )
                }
                drawRoundRect(
                  color = border,
                  cornerRadius = corner,
                  style = Stroke(width = 2.dp.toPx()),
                )
              },
          ) {
            if (block.completed) {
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
            text = block.title,
            style = MaterialTheme.typography.titleMedium.copy(
              textDecoration = if (block.completed) TextDecoration.LineThrough else TextDecoration.None,
            ),
            color = if (block.completed) {
              MaterialTheme.colorScheme.onSurfaceVariant
            } else {
              MaterialTheme.colorScheme.onBackground
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          if (displayNotes.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = displayNotes,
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
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              shape = RoundedCornerShape(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = rangeText,
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                )
              }
            }
            if (coveredSlotCount > 1) {
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("block_slot_coverage_${block.id}"),
              ) {
                Text(
                  text = "Busy till ${TimeBlockFormatters.formatMinuteOfDay(block.endMinuteOfDay)} · $coveredSlotCount × ${TimeBlockDuration.formatMinutes(slotMinutes)}",
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
            if (linkedTask != null) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shape = RoundedCornerShape(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                  Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(12.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = if (linkedSubtask != null) {
                      "Subtask: ${linkedSubtask.title}"
                    } else {
                      "Double-tap task"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
            PriorityBadge(priority = block.priorityTier)
            CategoryBadge(category = block.category)
            if (!aimTitle.isNullOrBlank()) {
              AimBadge(aimTitle = aimTitle)
            }
          }
        }

        Column(horizontalAlignment = Alignment.End) {
          IconButton(
            onClick = { onEditBlock(block) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("time_block_edit_${block.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit ${block.title}",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { onDeleteBlock(block) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("time_block_delete_${block.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete ${block.title}",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (linkedTask != null && linkedTask.hasSubtasks) {
        val (doneSubtasks, totalSubtasks) = remember(linkedTask, block.dayKey) {
          TaskMetricsCalculator.getSubtaskProgressForDay(linkedTask, block.dayKey)
        }
        val dayProgress = if (totalSubtasks > 0) doneSubtasks.toFloat() / totalSubtasks.toFloat() else 0f
        val dayPercent = (dayProgress * 100f).toInt().coerceIn(0, 100)
        Spacer(modifier = Modifier.height(8.dp))
        TaskSubtaskProgressRow(
          completedCount = doneSubtasks,
          totalCount = totalSubtasks,
          progress = dayProgress,
          percent = dayPercent,
          taskId = "block_${block.id}",
          modifier = Modifier.padding(start = 10.dp),
        )
        AnimatedVisibility(visible = subtasksExpanded) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 10.dp, top = 6.dp),
          ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(4.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(bottom = 2.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Checklist,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (linkedTask.isGeneral) "Daily subtasks" else "Subtasks",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            linkedTask.subtasks.forEach { sub ->
              val isSubDone = TaskMetricsCalculator.isSubtaskCompletedForDay(linkedTask, sub, block.dayKey)
              val isFocusedSubtask = linkedSubtask?.id == sub.id
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(
                    if (isFocusedSubtask) {
                      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                      Color.Transparent
                    },
                  )
                  .clickable(role = Role.Checkbox) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (onToggleLinkedSubtaskForDay != null) {
                      onToggleLinkedSubtaskForDay(linkedTask, sub.id, block.dayKey)
                    } else {
                      onToggleLinkedSubtask(linkedTask, sub.id)
                    }
                  }
                  .padding(vertical = 4.dp, horizontal = 2.dp)
                  .testTag("block_subtask_checkbox_${block.id}_${sub.id}"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (isSubDone) primaryColor else Color.Transparent)
                    .border(
                      width = 1.6.dp,
                      color = if (isSubDone) primaryColor else MaterialTheme.colorScheme.outline,
                      shape = CircleShape,
                    ),
                ) {
                  if (isSubDone) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Subtask completed",
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(11.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = sub.title,
                  style = MaterialTheme.typography.bodySmall.copy(
                    textDecoration = if (isSubDone) TextDecoration.LineThrough else TextDecoration.None,
                    fontWeight = if (isFocusedSubtask) FontWeight.SemiBold else FontWeight.Normal,
                  ),
                  color = if (isSubDone) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  } else {
                    MaterialTheme.colorScheme.onBackground
                  },
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = { onOpenSubtaskEditor(linkedTask, sub) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("block_subtask_edit_${block.id}_${sub.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit subtask ${sub.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              if (sub.children.isNotEmpty()) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 26.dp, bottom = 4.dp),
                ) {
                  sub.children.forEach { child ->
                    val isChildDone = TaskMetricsCalculator.isChildCompletedForDay(
                      linkedTask,
                      sub.id,
                      child,
                      block.dayKey,
                    )
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Checkbox) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onToggleLinkedSubtaskChild(linkedTask, sub.id, child.id, block.dayKey)
                        }
                        .padding(vertical = 3.dp, horizontal = 4.dp)
                        .testTag("block_subtask_child_checkbox_${block.id}_${sub.id}_${child.id}"),
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                          .size(14.dp)
                          .clip(RoundedCornerShape(4.dp))
                          .background(if (isChildDone) primaryColor else Color.Transparent)
                          .border(
                            width = 1.4.dp,
                            color = if (isChildDone) primaryColor else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(4.dp),
                          ),
                      ) {
                        if (isChildDone) {
                          Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Step completed",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(10.dp),
                          )
                        }
                      }
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = child.title,
                        style = MaterialTheme.typography.labelSmall.copy(
                          textDecoration = if (isChildDone) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = if (isChildDone) {
                          MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                          MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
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

private val TIME_BLOCK_NOW_CALENDAR = object : ThreadLocal<Calendar>() {
  override fun initialValue(): Calendar = Calendar.getInstance()
}

private fun currentMinuteOfDayNow(): Int {
  val cal = (TIME_BLOCK_NOW_CALENDAR.get() ?: Calendar.getInstance()).apply {
    timeInMillis = System.currentTimeMillis()
  }
  return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
}
