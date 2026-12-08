package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.TimeBlockTimelineLayout
import com.example.data.model.TimeBlockTimelineRow
import com.example.data.model.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.priorityAccentColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TIMELINE_SLOT_HEIGHT = 54.dp
private val TIMELINE_SLOT_GAP = 8.dp

@Composable
fun TimeBlockingScreen(
  blocksState: UiState<List<TimeBlockItem>>,
  selectedDayKey: String,
  selectedDayBlocks: List<TimeBlockItem>,
  slotMinutes: Int,
  dayStartMinute: Int,
  dayEndMinute: Int,
  combineModeActive: Boolean,
  combineSelectedIds: List<String>,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean,
  onPreviousDay: () -> Unit,
  onNextDay: () -> Unit,
  onJumpToday: () -> Unit,
  onOpenSettings: () -> Unit,
  onToggleCombineMode: () -> Unit,
  onClearCombineMode: () -> Unit,
  onToggleSelectForCombine: (String) -> Unit,
  onCombineSelected: (TimeBlockItem, TimeBlockItem) -> Unit,
  onCombineNext: (TimeBlockItem, TimeBlockItem) -> Unit,
  onToggleCompleted: (TimeBlockItem) -> Unit,
  onEditBlock: (TimeBlockItem) -> Unit,
  onDeleteBlock: (TimeBlockItem) -> Unit,
  onNewBlockAt: (startMinuteOfDay: Int, durationMinutes: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (combineModeActive) {
    BackHandler(onBack = onClearCombineMode)
  }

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

  val selectedBlocksForCombine = remember(selectedDayBlocks, combineSelectedIds) {
    combineSelectedIds.mapNotNull { id -> selectedDayBlocks.firstOrNull { it.id == id } }
  }
  val nextBlockMap = remember(selectedDayBlocks) {
    buildMap<String, TimeBlockItem> {
      for (i in 0 until selectedDayBlocks.lastIndex) {
        put(selectedDayBlocks[i].id, selectedDayBlocks[i + 1])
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
  val slotTimeByStart = remember(slotStarts) {
    buildMap(slotStarts.size) {
      slotStarts.forEach { slot -> put(slot, TimeBlockFormatters.formatMinuteOfDay(slot)) }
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
  val combineOrderById = remember(combineSelectedIds) {
    if (combineSelectedIds.isEmpty()) emptyMap()
    else buildMap(combineSelectedIds.size) {
      combineSelectedIds.forEachIndexed { idx, id -> put(id, idx + 1) }
    }
  }
  val coveringBlockBySlot = remember(selectedDayBlocks, safeSlotMinutes, safeDayStart, safeDayEnd) {
    if (selectedDayBlocks.isEmpty()) {
      emptyMap()
    } else {
      buildMap<Int, TimeBlockItem> {
        selectedDayBlocks.forEach { block ->
          val blockEnd = (block.startMinuteOfDay + block.durationMinutes).coerceAtMost(safeDayEnd)
          if (blockEnd <= safeDayStart || block.startMinuteOfDay >= safeDayEnd) return@forEach
          val firstCoveredOffset = ((block.startMinuteOfDay - safeDayStart).coerceAtLeast(0) / safeSlotMinutes + 1) * safeSlotMinutes
          var slot = safeDayStart + firstCoveredOffset
          while (slot < blockEnd) {
            if (slot > block.startMinuteOfDay && slot !in this) {
              put(slot, block)
            }
            slot += safeSlotMinutes
          }
        }
      }
    }
  }
  val outsideWindowBlocks = remember(selectedDayBlocks, safeDayStart, safeDayEnd) {
    selectedDayBlocks.filter { it.startMinuteOfDay !in safeDayStart until safeDayEnd }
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
  LaunchedEffect(selectedDayKey, safeSlotMinutes, blocksLoaded) {
    if (!blocksLoaded || slotStarts.size <= 6 || timelinePlan.rowIndexBySlotIndex.isEmpty()) return@LaunchedEffect
    val focusMinute = selectedDayBlocks
      .firstOrNull { it.startMinuteOfDay in safeDayStart until safeDayEnd }
      ?.startMinuteOfDay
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

    // Day switcher + Combine 2 toggle
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 920.dp)
        .align(Alignment.CenterHorizontally),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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

      Spacer(modifier = Modifier.width(8.dp))

      FilterChip(
        selected = combineModeActive,
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggleCombineMode()
        },
        leadingIcon = {
          Icon(Icons.Outlined.Merge, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        label = { Text(if (combineModeActive) "Exit combine" else "Combine 2", maxLines = 1) },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("toggle_combine_mode_button"),
      )
    }

    // Combine 2 Action Banner
    AnimatedVisibility(visible = combineModeActive) {
      CombineBlocksBanner(
        selectedBlocks = selectedBlocksForCombine,
        totalDayBlocks = selectedDayBlocks.size,
        onConfirmCombine = {
          if (selectedBlocksForCombine.size == 2) {
            onCombineSelected(selectedBlocksForCombine[0], selectedBlocksForCombine[1])
          }
        },
        onCancel = onClearCombineMode,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 920.dp)
          .align(Alignment.CenterHorizontally)
          .padding(top = 6.dp),
      )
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

      if (slotStarts.size > 12) {
        QuickJumpHourRow(
          slotStarts = slotStarts,
          currentSlotIndex = currentSlotIndex,
          onJumpToSlot = { targetSlotIndex ->
            val rowIndex = timelinePlan.rowIndexBySlotIndex.getOrElse(targetSlotIndex) { targetSlotIndex }
            scope.launch { listState.animateScrollToItem(headerItemCount + rowIndex) }
          },
        )
        Spacer(modifier = Modifier.height(8.dp))
      }

      TimeBlockSlotsList(
        timelineRows = timelinePlan.rows,
        slotTimeByStart = slotTimeByStart,
        slotMinutes = safeSlotMinutes,
        currentSlotStart = currentSlotStart,
        coveringBlockBySlot = coveringBlockBySlot,
        outsideWindowBlocks = outsideWindowBlocks,
        nextBlockMap = nextBlockMap,
        combineModeActive = combineModeActive,
        combineOrderById = combineOrderById,
        listState = listState,
        onNewBlockAtSlot = { slotStart -> onNewBlockAt(slotStart, safeSlotMinutes) },
        onToggleCompleted = onToggleCompleted,
        onEditBlock = onEditBlock,
        onDeleteBlock = onDeleteBlock,
        onToggleSelectForCombine = onToggleSelectForCombine,
        onCombineNext = onCombineNext,
      )
    }
  }
}

@Composable
private fun QuickJumpHourRow(
  slotStarts: List<Int>,
  currentSlotIndex: Int?,
  onJumpToSlot: (Int) -> Unit,
) {
  val targets = remember(slotStarts) {
    listOf(
      "6 AM" to 360,
      "9 AM" to 540,
      "12 PM" to 720,
      "3 PM" to 900,
      "6 PM" to 1080,
      "9 PM" to 1260,
    ).mapNotNull { (label, minute) ->
      val index = slotStarts.indexOfLast { it <= minute }
      if (index >= 0 && slotStarts.first() <= minute && slotStarts.last() >= minute - 180) {
        label to index
      } else null
    }
  }
  if (targets.isEmpty() && currentSlotIndex == null) return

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
    )
    if (currentSlotIndex != null) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable { onJumpToSlot(currentSlotIndex) }
          .testTag("jump_now_chip"),
      ) {
        Text(
          text = "Now",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
    }
    targets.forEach { (label, slotIndex) ->
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable { onJumpToSlot(slotIndex) },
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
    }
  }
}

@Composable
private fun CombineBlocksBanner(
  selectedBlocks: List<TimeBlockItem>,
  totalDayBlocks: Int,
  onConfirmCombine: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    modifier = modifier.testTag("combine_blocks_banner"),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      val headline = when {
        totalDayBlocks < 2 -> "Add at least 2 blocks on this day to combine them."
        selectedBlocks.size < 2 -> "Select 2 blocks on the timeline to combine (${selectedBlocks.size}/2)"
        else -> {
          val ordered = selectedBlocks.sortedBy { it.startMinuteOfDay }
          val mergedMinutes = (ordered[0].durationMinutes + ordered[1].durationMinutes)
            .coerceAtMost(TimeBlockItem.MAX_DURATION_MINUTES)
          "Combine \"${ordered[0].title}\" + \"${ordered[1].title}\" → ${TimeBlockDuration.formatMinutes(mergedMinutes)}"
        }
      }
      Text(
        text = headline,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onConfirmCombine,
          enabled = selectedBlocks.size == 2,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("confirm_combine_blocks_button"),
        ) {
          Icon(Icons.Outlined.Merge, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Combine 2", maxLines = 1)
        }
        TextButton(
          onClick = onCancel,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("Cancel", maxLines = 1)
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
  currentSlotStart: Int?,
  coveringBlockBySlot: Map<Int, TimeBlockItem>,
  outsideWindowBlocks: List<TimeBlockItem>,
  nextBlockMap: Map<String, TimeBlockItem>,
  combineModeActive: Boolean,
  combineOrderById: Map<String, Int>,
  listState: androidx.compose.foundation.lazy.LazyListState,
  onNewBlockAtSlot: (Int) -> Unit,
  onToggleCompleted: (TimeBlockItem) -> Unit,
  onEditBlock: (TimeBlockItem) -> Unit,
  onDeleteBlock: (TimeBlockItem) -> Unit,
  onToggleSelectForCombine: (String) -> Unit,
  onCombineNext: (TimeBlockItem, TimeBlockItem) -> Unit,
) {
  val emptySlotLabel = remember(slotMinutes) {
    if (slotMinutes == 1440) "Full day block (1d)" else "Open ${TimeBlockDuration.formatMinutes(slotMinutes)} slot"
  }

  val slotShape = MaterialTheme.shapes.medium
  val primaryColor = MaterialTheme.colorScheme.primary
  val coveringBg = primaryColor.copy(alpha = 0.22f)
  val nowSlotBg = primaryColor.copy(alpha = 0.08f)
  val emptyBg = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)
  val coveringBorder = primaryColor.copy(alpha = 0.35f)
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
        val nextBlock = nextBlockMap[block.id]
        TimeBlockCard(
          block = block,
          slotMinutes = slotMinutes,
          coveredSlotCount = 1,
          combineModeActive = combineModeActive,
          combineSelectionOrder = combineOrderById[block.id],
          nextBlock = nextBlock,
          onToggleCompleted = onToggleCompleted,
          onEditBlock = onEditBlock,
          onToggleSelectForCombine = onToggleSelectForCombine,
          onDeleteBlock = onDeleteBlock,
          onCombineWithNext = onCombineNext,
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
          val coveringBlock = coveringBlockBySlot[slotStart]
          val isCurrentSlot = slotStart == currentSlotStart
          val slotTimeText = slotTimeByStart[slotStart] ?: TimeBlockFormatters.formatMinuteOfDay(slotStart)

          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth(),
          ) {
            SlotTimeMarkerColumn(
              slotTimeText = slotTimeText,
              isCurrentSlot = isCurrentSlot,
              isHighlighted = coveringBlock != null,
              primaryColor = primaryColor,
              modifier = Modifier
                .width(74.dp)
                .padding(top = 14.dp, end = 6.dp),
            )

            EmptyTimeSlotRow(
              slotStart = slotStart,
              slotTimeText = slotTimeText,
              label = if (coveringBlock != null) {
                "During \"${coveringBlock.title}\" · tap to overlap"
              } else {
                emptySlotLabel
              },
              backgroundColor = when {
                coveringBlock != null -> coveringBg
                isCurrentSlot -> nowSlotBg
                else -> emptyBg
              },
              borderColor = when {
                isCurrentSlot -> nowSlotBorder
                coveringBlock != null -> coveringBorder
                else -> emptyBorder
              },
              shape = slotShape,
              combineModeActive = combineModeActive,
              onClick = { onNewBlockAtSlot(slotStart) },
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
              totalCoveredSlotCount = row.totalCoveredSlotCount,
              slotTimeByStart = slotTimeByStart,
              currentSlotStart = currentSlotStart,
              spanHeight = spanHeight,
              primaryColor = primaryColor,
              modifier = Modifier.width(74.dp),
            )

            Column(
              verticalArrangement = Arrangement.spacedBy(TIMELINE_SLOT_GAP),
              modifier = Modifier.weight(1f),
            ) {
              blocksToRender.forEachIndexed { idx, block ->
                val nextBlock = nextBlockMap[block.id]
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
                  slotMinutes = slotMinutes,
                  coveredSlotCount = cardCoveredSlots,
                  minCardHeight = cardMinHeight,
                  combineModeActive = combineModeActive,
                  combineSelectionOrder = combineOrderById[block.id],
                  nextBlock = nextBlock,
                  onToggleCompleted = onToggleCompleted,
                  onEditBlock = onEditBlock,
                  onToggleSelectForCombine = onToggleSelectForCombine,
                  onDeleteBlock = onDeleteBlock,
                  onCombineWithNext = onCombineNext,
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
  slotTimeText: String,
  isCurrentSlot: Boolean,
  isHighlighted: Boolean,
  primaryColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    Text(
      text = slotTimeText,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
      color = when {
        isCurrentSlot || isHighlighted -> primaryColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
      },
      fontWeight = if (isCurrentSlot) FontWeight.Bold else FontWeight.Medium,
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
  totalCoveredSlotCount: Int,
  slotTimeByStart: Map<Int, String>,
  currentSlotStart: Int?,
  spanHeight: androidx.compose.ui.unit.Dp,
  primaryColor: Color,
  modifier: Modifier = Modifier,
) {
  if (coveredSlotStarts.size <= 1) {
    val slotStart = coveredSlotStarts.first()
    val slotTimeText = slotTimeByStart[slotStart] ?: TimeBlockFormatters.formatMinuteOfDay(slotStart)
    SlotTimeMarkerColumn(
      slotTimeText = slotTimeText,
      isCurrentSlot = slotStart == currentSlotStart,
      isHighlighted = true,
      primaryColor = primaryColor,
      modifier = modifier.padding(top = 14.dp, end = 6.dp),
    )
  } else if (coveredSlotStarts.size <= 8) {
    Column(
      verticalArrangement = Arrangement.spacedBy(TIMELINE_SLOT_GAP),
      modifier = modifier,
    ) {
      coveredSlotStarts.forEachIndexed { idx, slotStart ->
        val slotTimeText = slotTimeByStart[slotStart] ?: TimeBlockFormatters.formatMinuteOfDay(slotStart)
        val isCurrent = slotStart == currentSlotStart
        Row(
          verticalAlignment = Alignment.Top,
          modifier = Modifier
            .fillMaxWidth()
            .height(TIMELINE_SLOT_HEIGHT)
            .padding(top = 12.dp, end = 4.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = slotTimeText,
              style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
              color = if (idx == 0 || isCurrent) primaryColor else primaryColor.copy(alpha = 0.72f),
              fontWeight = if (idx == 0 || isCurrent) FontWeight.Bold else FontWeight.Medium,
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
              .padding(top = 5.dp)
              .width(3.dp)
              .height(24.dp)
              .background(
                color = if (idx == 0) primaryColor else primaryColor.copy(alpha = 0.35f),
                shape = RoundedCornerShape(2.dp),
              ),
          )
        }
      }
    }
  } else {
    val firstStart = coveredSlotStarts.first()
    val lastStart = coveredSlotStarts.last()
    val firstLabel = slotTimeByStart[firstStart] ?: TimeBlockFormatters.formatMinuteOfDay(firstStart)
    val lastLabel = slotTimeByStart[lastStart] ?: TimeBlockFormatters.formatMinuteOfDay(lastStart)
    val hasNowInside = currentSlotStart != null && currentSlotStart in coveredSlotStarts
    Column(
      verticalArrangement = Arrangement.SpaceBetween,
      modifier = modifier
        .height(spanHeight)
        .padding(top = 14.dp, bottom = 14.dp, end = 6.dp),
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
        text = lastLabel,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
        color = primaryColor.copy(alpha = 0.72f),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun EmptyTimeSlotRow(
  slotStart: Int,
  slotTimeText: String,
  label: String,
  backgroundColor: Color,
  borderColor: Color,
  shape: androidx.compose.ui.graphics.Shape,
  combineModeActive: Boolean,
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
      .border(1.dp, borderColor, shape)
      .clickable(enabled = !combineModeActive, onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 14.dp)
      .testTag("empty_slot_$slotStart"),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .weight(1f)
        .padding(end = 8.dp),
    )
    if (!combineModeActive) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = "Add block at $slotTimeText",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeBlockCard(
  block: TimeBlockItem,
  slotMinutes: Int,
  coveredSlotCount: Int,
  minCardHeight: androidx.compose.ui.unit.Dp = 0.dp,
  combineModeActive: Boolean,
  combineSelectionOrder: Int?,
  nextBlock: TimeBlockItem?,
  onToggleCompleted: (TimeBlockItem) -> Unit,
  onEditBlock: (TimeBlockItem) -> Unit,
  onToggleSelectForCombine: (String) -> Unit,
  onDeleteBlock: (TimeBlockItem) -> Unit,
  onCombineWithNext: (TimeBlockItem, TimeBlockItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  val accentColor = priorityAccentColor(block.priorityTier)
  val isSelected = combineSelectionOrder != null
  val borderColor by animateColorAsState(
    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    animationSpec = tween(durationMillis = 150),
    label = "blockBorderColor",
  )
  val containerColor by animateColorAsState(
    targetValue = when {
      isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
      block.completed -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
      else -> MaterialTheme.colorScheme.surfaceContainerLowest
    },
    animationSpec = tween(durationMillis = 160),
    label = "blockContainerColor",
  )
  val primaryColor = MaterialTheme.colorScheme.primary
  val rangeText = remember(block.startMinuteOfDay, block.durationMinutes) {
    "${TimeBlockDuration.formatMinutes(block.durationMinutes)} · ${TimeBlockFormatters.formatRange(block.startMinuteOfDay, block.durationMinutes)}"
  }

  Card(
    onClick = {
      if (combineModeActive) onToggleSelectForCombine(block.id) else onEditBlock(block)
    },
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier
      .fillMaxWidth()
      .then(if (minCardHeight > 0.dp) Modifier.heightIn(min = minCardHeight) else Modifier)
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
              enabled = !combineModeActive,
              role = Role.Checkbox,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleCompleted(block)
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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
              modifier = Modifier.weight(1f),
            )
            if (combineSelectionOrder != null) {
              Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = "#$combineSelectionOrder",
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }

          if (block.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = block.notes,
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
                  text = "Covers $coveredSlotCount × ${TimeBlockDuration.formatMinutes(slotMinutes)}",
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
            PriorityBadge(priority = block.priorityTier)
            CategoryBadge(category = block.category)
          }
        }

        if (!combineModeActive) {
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

      if (!combineModeActive && nextBlock != null) {
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
          onClick = { onCombineWithNext(block, nextBlock) },
          shape = MaterialTheme.shapes.small,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("combine_next_${block.id}"),
        ) {
          Icon(Icons.Outlined.Merge, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Combine with \"${nextBlock.title}\"",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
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
