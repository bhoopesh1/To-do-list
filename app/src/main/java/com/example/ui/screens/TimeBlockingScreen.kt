package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.priorityAccentColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun TimeBlockingScreen(
  blocksState: UiState<List<TimeBlockItem>>,
  selectedDayKey: String,
  selectedDayBlocks: List<TimeBlockItem>,
  gridBlockDuration: TimeBlockDuration,
  combineModeActive: Boolean,
  combineSelectedIds: List<String>,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean,
  onPreviousDay: () -> Unit,
  onNextDay: () -> Unit,
  onJumpToday: () -> Unit,
  onGridDurationChange: (TimeBlockDuration) -> Unit,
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

  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
  val selectedBlocksForCombine = remember(selectedDayBlocks, combineSelectedIds) {
    combineSelectedIds.mapNotNull { id -> selectedDayBlocks.firstOrNull { it.id == id } }
  }
  val totalPlannedMinutes = remember(selectedDayBlocks) {
    selectedDayBlocks.sumOf { it.durationMinutes }
  }
  val completedCount = remember(selectedDayBlocks) {
    selectedDayBlocks.count { it.completed }
  }
  val nextBlockMap = remember(selectedDayBlocks) {
    buildMap<String, TimeBlockItem> {
      for (i in 0 until selectedDayBlocks.lastIndex) {
        put(selectedDayBlocks[i].id, selectedDayBlocks[i + 1])
      }
    }
  }

  val slotMinutes = gridBlockDuration.minutes.coerceIn(5, 1440)
  val slotStarts = remember(slotMinutes) {
    (0 until 1440 step slotMinutes).toList()
  }
  val blocksBySlot = remember(selectedDayBlocks, slotMinutes) {
    selectedDayBlocks.groupBy { block ->
      (block.startMinuteOfDay.coerceIn(0, 1439) / slotMinutes) * slotMinutes
    }
  }

  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()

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
        .widthIn(max = 1040.dp)
        .align(Alignment.CenterHorizontally),
    ) {
      Text(
        text = "Time Blocking",
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
      SyncStatusPill(
        isOnline = isOnline,
        hasPendingWrites = hasPendingWrites,
        isGuest = isGuest,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Day switcher + Combine 2 toggle
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 1040.dp)
        .align(Alignment.CenterHorizontally),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        IconButton(
          onClick = onPreviousDay,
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
            .clickable(onClick = onJumpToday)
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
          onClick = onNextDay,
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
        onClick = onToggleCombineMode,
        leadingIcon = {
          Icon(Icons.Outlined.Merge, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        label = { Text(if (combineModeActive) "Exit combine" else "Combine 2", maxLines = 1) },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("toggle_combine_mode_button"),
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Customizable Block Duration Selector (5m to 1d)
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 1040.dp)
        .align(Alignment.CenterHorizontally)
        .horizontalScroll(rememberScrollState()),
    ) {
      Text(
        text = "Block size:",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      TimeBlockDuration.entries.forEach { preset ->
        FilterChip(
          selected = gridBlockDuration == preset,
          onClick = { onGridDurationChange(preset) },
          label = { Text(preset.shortLabel, maxLines = 1) },
          modifier = Modifier.testTag("block_size_${preset.shortLabel}"),
        )
      }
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
          .widthIn(max = 1040.dp)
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

    BoxWithConstraints(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .widthIn(max = 1040.dp)
        .align(Alignment.CenterHorizontally),
    ) {
      val isWide = maxWidth >= 840.dp

      if (isWide) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          Column(
            modifier = Modifier
              .weight(0.85f)
              .fillMaxHeight(),
          ) {
            DayPlanSummaryCard(
              dayBlocks = selectedDayBlocks,
              totalPlannedMinutes = totalPlannedMinutes,
              completedCount = completedCount,
              gridBlockDuration = gridBlockDuration,
              onNewBlock = { onNewBlockAt(540, gridBlockDuration.minutes) },
            )
          }

          Column(
            modifier = Modifier
              .weight(1.35f)
              .fillMaxHeight(),
          ) {
            if (slotMinutes <= 30) {
              QuickJumpHourRow(
                slotMinutes = slotMinutes,
                hasSummaryItem = false,
                onJumpToSlot = { targetIndex ->
                  scope.launch { listState.animateScrollToItem(targetIndex) }
                },
              )
              Spacer(modifier = Modifier.height(6.dp))
            }

            TimeBlockSlotsList(
              slotStarts = slotStarts,
              slotMinutes = slotMinutes,
              blocksBySlot = blocksBySlot,
              nextBlockMap = nextBlockMap,
              combineModeActive = combineModeActive,
              combineSelectedIds = combineSelectedIds,
              listState = listState,
              includeSummaryHeader = false,
              dayBlocks = selectedDayBlocks,
              totalPlannedMinutes = totalPlannedMinutes,
              completedCount = completedCount,
              gridBlockDuration = gridBlockDuration,
              onNewBlock = { onNewBlockAt(540, gridBlockDuration.minutes) },
              onNewBlockAtSlot = { slotStart -> onNewBlockAt(slotStart, slotMinutes) },
              onToggleCompleted = onToggleCompleted,
              onEditBlock = onEditBlock,
              onDeleteBlock = onDeleteBlock,
              onToggleSelectForCombine = onToggleSelectForCombine,
              onCombineNext = onCombineNext,
            )
          }
        }
      } else {
        Column(modifier = Modifier.fillMaxSize()) {
          if (slotMinutes <= 30) {
            QuickJumpHourRow(
              slotMinutes = slotMinutes,
              hasSummaryItem = true,
              onJumpToSlot = { targetIndex ->
                scope.launch { listState.animateScrollToItem(targetIndex) }
              },
            )
            Spacer(modifier = Modifier.height(6.dp))
          }

          TimeBlockSlotsList(
            slotStarts = slotStarts,
            slotMinutes = slotMinutes,
            blocksBySlot = blocksBySlot,
            nextBlockMap = nextBlockMap,
            combineModeActive = combineModeActive,
            combineSelectedIds = combineSelectedIds,
            listState = listState,
            includeSummaryHeader = true,
            dayBlocks = selectedDayBlocks,
            totalPlannedMinutes = totalPlannedMinutes,
            completedCount = completedCount,
            gridBlockDuration = gridBlockDuration,
            onNewBlock = { onNewBlockAt(540, gridBlockDuration.minutes) },
            onNewBlockAtSlot = { slotStart -> onNewBlockAt(slotStart, slotMinutes) },
            onToggleCompleted = onToggleCompleted,
            onEditBlock = onEditBlock,
            onDeleteBlock = onDeleteBlock,
            onToggleSelectForCombine = onToggleSelectForCombine,
            onCombineNext = onCombineNext,
          )
        }
      }
    }
  }
}

@Composable
private fun QuickJumpHourRow(
  slotMinutes: Int,
  hasSummaryItem: Boolean,
  onJumpToSlot: (Int) -> Unit,
) {
  val offset = if (hasSummaryItem) 1 else 0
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
    listOf(
      "6 AM" to 360,
      "9 AM" to 540,
      "12 PM" to 720,
      "3 PM" to 900,
      "6 PM" to 1080,
      "9 PM" to 1260,
    ).forEach { (label, minute) ->
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable { onJumpToSlot((minute / slotMinutes) + offset) },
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
private fun DayPlanSummaryCard(
  dayBlocks: List<TimeBlockItem>,
  totalPlannedMinutes: Int,
  completedCount: Int,
  gridBlockDuration: TimeBlockDuration,
  onNewBlock: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (dayBlocks.isEmpty()) {
              "No time blocks yet"
            } else {
              "${TimeBlockDuration.formatMinutes(totalPlannedMinutes)} planned · ${dayBlocks.size} ${if (dayBlocks.size == 1) "block" else "blocks"}"
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = if (dayBlocks.isEmpty()) {
              "Tap any ${gridBlockDuration.label} slot below to plan your day"
            } else {
              "$completedCount of ${dayBlocks.size} completed · Tap Combine next or Combine 2 to merge"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        OutlinedButton(
          onClick = onNewBlock,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("quick_add_block_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add", maxLines = 1)
        }
      }

      if (dayBlocks.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
          progress = { (completedCount.toFloat() / dayBlocks.size.toFloat()).coerceIn(0f, 1f) },
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(4.dp)),
        )
      }
    }
  }
}

@Composable
private fun TimeBlockSlotsList(
  slotStarts: List<Int>,
  slotMinutes: Int,
  blocksBySlot: Map<Int, List<TimeBlockItem>>,
  nextBlockMap: Map<String, TimeBlockItem>,
  combineModeActive: Boolean,
  combineSelectedIds: List<String>,
  listState: androidx.compose.foundation.lazy.LazyListState,
  includeSummaryHeader: Boolean,
  dayBlocks: List<TimeBlockItem>,
  totalPlannedMinutes: Int,
  completedCount: Int,
  gridBlockDuration: TimeBlockDuration,
  onNewBlock: () -> Unit,
  onNewBlockAtSlot: (Int) -> Unit,
  onToggleCompleted: (TimeBlockItem) -> Unit,
  onEditBlock: (TimeBlockItem) -> Unit,
  onDeleteBlock: (TimeBlockItem) -> Unit,
  onToggleSelectForCombine: (String) -> Unit,
  onCombineNext: (TimeBlockItem, TimeBlockItem) -> Unit,
) {
  LazyColumn(
    state = listState,
    contentPadding = PaddingValues(bottom = 88.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    if (includeSummaryHeader) {
      item(key = "day_plan_summary") {
        DayPlanSummaryCard(
          dayBlocks = dayBlocks,
          totalPlannedMinutes = totalPlannedMinutes,
          completedCount = completedCount,
          gridBlockDuration = gridBlockDuration,
          onNewBlock = onNewBlock,
        )
      }
    }

    itemsIndexed(
      items = slotStarts,
      key = { _, slotStart -> "slot_${slotMinutes}_$slotStart" },
    ) { _, slotStart ->
      val slotBlocks = blocksBySlot[slotStart].orEmpty()
      Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = TimeBlockFormatters.formatMinuteOfDay(slotStart),
          style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
          color = if (slotBlocks.isNotEmpty()) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          modifier = Modifier
            .width(74.dp)
            .padding(top = 14.dp, end = 6.dp),
          maxLines = 1,
        )

        if (slotBlocks.isEmpty()) {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 52.dp)
              .clip(MaterialTheme.shapes.medium)
              .clickable(enabled = !combineModeActive) { onNewBlockAtSlot(slotStart) }
              .testTag("empty_slot_$slotStart"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            ) {
              Text(
                text = if (slotMinutes == 1440) "Full day block (1d)" else "Open ${TimeBlockDuration.formatMinutes(slotMinutes)} slot",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (!combineModeActive) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = "Add block at ${TimeBlockFormatters.formatMinuteOfDay(slotStart)}",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        } else {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            slotBlocks.forEach { block ->
              val combineIndex = combineSelectedIds.indexOf(block.id)
              val nextBlock = nextBlockMap[block.id]
              TimeBlockCard(
                block = block,
                combineModeActive = combineModeActive,
                combineSelectionOrder = if (combineIndex >= 0) combineIndex + 1 else null,
                nextBlock = nextBlock,
                onToggleCompleted = { onToggleCompleted(block) },
                onClick = {
                  if (combineModeActive) {
                    onToggleSelectForCombine(block.id)
                  } else {
                    onEditBlock(block)
                  }
                },
                onDelete = { onDeleteBlock(block) },
                onCombineWithNext = {
                  if (nextBlock != null) onCombineNext(block, nextBlock)
                },
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeBlockCard(
  block: TimeBlockItem,
  combineModeActive: Boolean,
  combineSelectionOrder: Int?,
  nextBlock: TimeBlockItem?,
  onToggleCompleted: () -> Unit,
  onClick: () -> Unit,
  onDelete: () -> Unit,
  onCombineWithNext: () -> Unit,
) {
  val accentColor = priorityAccentColor(block.priorityTier)
  val isSelected = combineSelectionOrder != null
  val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

  Card(
    colors = CardDefaults.cardColors(
      containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        block.completed -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
      },
    ),
    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick)
      .testTag("time_block_card_${block.id}"),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier = Modifier
            .padding(top = 6.dp)
            .width(3.dp)
            .height(34.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (block.completed) MaterialTheme.colorScheme.outline else accentColor),
        )

        val checkBg by animateColorAsState(
          targetValue = if (block.completed) MaterialTheme.colorScheme.primary else Color.Transparent,
          label = "blockCheckBg",
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
              enabled = !combineModeActive,
              role = Role.Checkbox,
              onClick = onToggleCompleted,
            )
            .semantics { contentDescription = "Toggle completion for ${block.title}" }
            .testTag("time_block_checkbox_${block.id}"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(22.dp)
              .clip(RoundedCornerShape(7.dp))
              .background(checkBg)
              .border(
                width = 2.dp,
                color = if (block.completed) MaterialTheme.colorScheme.primary else accentColor,
                shape = RoundedCornerShape(7.dp),
              ),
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
                  text = "${TimeBlockDuration.formatMinutes(block.durationMinutes)} · ${TimeBlockFormatters.formatRange(block.startMinuteOfDay, block.durationMinutes)}",
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                )
              }
            }
            PriorityBadge(priority = block.priorityTier)
            CategoryBadge(category = block.category)
          }
        }

        if (!combineModeActive) {
          IconButton(
            onClick = onDelete,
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
          onClick = onCombineWithNext,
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
