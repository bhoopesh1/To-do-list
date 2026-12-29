package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.Battery3Bar
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMetrics
import com.example.data.model.JournalMood
import com.example.data.model.JournalPrompts
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerItemKind
import com.example.data.model.LedgerStatus
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.UiState
import com.example.data.model.WeeklyArchivedTask
import com.example.data.model.WeeklyProgressSnapshot
import com.example.ui.components.SyncStatusPill
import com.example.viewmodel.LedgerFilterState
import com.example.viewmodel.LedgerSummaryMetrics
import androidx.compose.material.icons.outlined.Flag

enum class JournalSubTab {
  REFLECTIONS,
  WEEKLY,
  LEDGER,
}

private enum class JournalEntryScope(val label: String) {
  ALL("All"),
  DAILY("Daily"),
  TASKS("Tasks"),
  MILESTONES("Milestones"),
}

@Composable
fun moodIcon(mood: JournalMood): ImageVector = when (mood) {
  JournalMood.RADIANT -> Icons.Outlined.WbSunny
  JournalMood.GOOD -> Icons.Outlined.SentimentSatisfied
  JournalMood.CALM -> Icons.Outlined.Spa
  JournalMood.REFLECTIVE -> Icons.Outlined.SelfImprovement
  JournalMood.TIRED -> Icons.Outlined.Bedtime
  JournalMood.STRESSED -> Icons.Outlined.Bolt
  JournalMood.OTHER -> Icons.Rounded.AutoAwesome
}

@Composable
fun moodColors(mood: JournalMood): Pair<Color, Color> = when (mood) {
  JournalMood.RADIANT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
  JournalMood.GOOD -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
  JournalMood.CALM -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
  JournalMood.REFLECTIVE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
  JournalMood.TIRED -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
  JournalMood.STRESSED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
  JournalMood.OTHER -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) to MaterialTheme.colorScheme.onPrimaryContainer
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
  entriesState: UiState<List<JournalEntryItem>>,
  filteredEntries: List<JournalEntryItem>,
  selectedEntry: JournalEntryItem?,
  metrics: JournalMetrics,
  selectedMoodFilter: JournalMood?,
  pinnedOnly: Boolean,
  searchQuery: String,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean,
  onToggleMoodFilter: (JournalMood) -> Unit,
  onTogglePinnedOnly: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onClearFilters: () -> Unit,
  onSelectEntry: (JournalEntryItem) -> Unit,
  onClearSelectedEntry: () -> Unit,
  onTogglePinned: (JournalEntryItem) -> Unit,
  onEditEntry: (JournalEntryItem) -> Unit,
  onDeleteEntry: (JournalEntryItem) -> Unit,
  onNewEntry: (String?, String?) -> Unit,
  ledgerState: UiState<List<LedgerEntryItem>> = UiState.Success(emptyList()),
  filteredLedgerEntries: List<LedgerEntryItem> = emptyList(),
  ledgerSummary: LedgerSummaryMetrics = LedgerSummaryMetrics(),
  ledgerFilterState: LedgerFilterState = LedgerFilterState(),
  activeLedgerCount: Int = 0,
  defaultCurrencySymbol: String = "",
  initialLedgerTab: Boolean = false,
  initialSubTab: JournalSubTab? = null,
  onConsumeInitialLedgerTab: () -> Unit = {},
  onSubTabChange: (Boolean) -> Unit = {},
  onSubTabChanged: (JournalSubTab) -> Unit = {},
  externalOpenLedgerEntryId: String? = null,
  onConsumeExternalOpenLedgerEntry: () -> Unit = {},
  externalSelectEntryId: String? = null,
  onConsumeExternalSelectEntry: () -> Unit = {},
  weeklySnapshots: List<WeeklyProgressSnapshot> = emptyList(),
  allTasks: List<TaskItem> = emptyList(),
  allBlocks: List<TimeBlockItem> = emptyList(),
  allJournalEntries: List<JournalEntryItem> = emptyList(),
  currentUserId: String = "",
  onRestoreArchivedTask: (WeeklyArchivedTask) -> Unit = {},
  onDeleteWeeklySnapshot: (String) -> Unit = {},
  onShowWeeklyMessage: (String) -> Unit = {},
  onToggleDailyTaskComplete: (TaskItem, String) -> Unit = { _, _ -> },
  onToggleDailySubtaskComplete: (TaskItem, String, String) -> Unit = { _, _, _ -> },
  onToggleDailyChildComplete: (TaskItem, String, String, String) -> Unit = { _, _, _, _ -> },
  onSaveDailyTaskNote: (TaskItem, String, String) -> Unit = { _, _, _ -> },
  onEditDailyTask: (TaskItem) -> Unit = {},
  onNewDailyTask: () -> Unit = {},
  aims: List<AimItem> = emptyList(),
  onOpenMilestone: (AimItem, AimMilestoneItem) -> Unit = { _, _ -> },
  onOpenTaskJournal: ((TaskItem, com.example.data.model.SubtaskItem?) -> Unit)? = null,
  onOpenDayJournal: ((String) -> Unit)? = null,
  onLedgerToggleTypeFilter: (LedgerEntryType?) -> Unit = {},
  onLedgerToggleStatusFilter: (LedgerStatus?) -> Unit = {},
  onLedgerToggleKindFilter: (LedgerItemKind?) -> Unit = {},
  onLedgerSearchQueryChange: (String) -> Unit = {},
  onLedgerClearFilters: () -> Unit = {},
  onNewLedgerEntry: () -> Unit = {},
  onEditLedgerEntry: (LedgerEntryItem) -> Unit = {},
  onMarkLedgerReturned: (LedgerEntryItem, String) -> Unit = { _, _ -> },
  onReopenLedgerEntry: (LedgerEntryItem) -> Unit = {},
  onDeleteLedgerEntry: (LedgerEntryItem) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
  var activeSubTabName by rememberSaveable { mutableStateOf(JournalSubTab.REFLECTIONS.name) }
  val activeSubTab = remember(activeSubTabName) {
    JournalSubTab.entries.firstOrNull { it.name == activeSubTabName } ?: JournalSubTab.REFLECTIONS
  }
  var entryScopeName by rememberSaveable { mutableStateOf(JournalEntryScope.ALL.name) }
  val entryScope = remember(entryScopeName) {
    JournalEntryScope.entries.firstOrNull { it.name == entryScopeName } ?: JournalEntryScope.ALL
  }

  LaunchedEffect(initialSubTab, initialLedgerTab, externalOpenLedgerEntryId, externalSelectEntryId) {
    when {
      !externalSelectEntryId.isNullOrBlank() -> {
        activeSubTabName = JournalSubTab.REFLECTIONS.name
        entryScopeName = JournalEntryScope.ALL.name
        val match = allJournalEntries.firstOrNull { it.id == externalSelectEntryId }
          ?: filteredEntries.firstOrNull { it.id == externalSelectEntryId }
        if (match != null) onSelectEntry(match)
        onConsumeExternalSelectEntry()
      }
      initialSubTab != null -> {
        activeSubTabName = initialSubTab.name
        onConsumeInitialLedgerTab()
      }
      initialLedgerTab || !externalOpenLedgerEntryId.isNullOrBlank() -> {
        activeSubTabName = JournalSubTab.LEDGER.name
        onConsumeInitialLedgerTab()
      }
    }
  }
  LaunchedEffect(activeSubTab) {
    onSubTabChange(activeSubTab == JournalSubTab.LEDGER)
    onSubTabChanged(activeSubTab)
  }

  val dailyTasks = remember(allTasks) {
    allTasks.filter { it.isGeneral }
  }
  val aimsById = remember(aims) { aims.associateBy { it.id } }

  val tasksById = remember(allTasks) { allTasks.associateBy { it.id } }
  var allotmentMonthAnchor by rememberSaveable { mutableStateOf(todayKey.take(7) + "-01") }
  var allotmentSelectedDay by rememberSaveable { mutableStateOf(todayKey) }
  var showAllotmentCalendar by rememberSaveable { mutableStateOf(false) }

  val scopedEntries = remember(filteredEntries, entryScope) {
    when (entryScope) {
      JournalEntryScope.ALL -> filteredEntries
      JournalEntryScope.DAILY -> filteredEntries.filter {
        it.milestoneId.isNullOrBlank() && it.taskId.isNullOrBlank()
      }
      JournalEntryScope.TASKS -> filteredEntries.filter { !it.taskId.isNullOrBlank() }
      JournalEntryScope.MILESTONES -> filteredEntries.filter {
        !it.milestoneId.isNullOrBlank() && it.taskId.isNullOrBlank()
      }
    }
  }

  var promptOffset by rememberSaveable { mutableIntStateOf(0) }
  var showCompactPageIndex by rememberSaveable { mutableStateOf(false) }
  var showCompactTools by rememberSaveable { mutableStateOf(false) }
  val activePrompt = remember(todayKey, promptOffset) {
    JournalPrompts.promptForDay(todayKey, promptOffset)
  }
  val haptic = LocalHapticFeedback.current

  val activeIndex = remember(scopedEntries, selectedEntry?.id) {
    if (scopedEntries.isEmpty()) {
      -1
    } else {
      val idx = scopedEntries.indexOfFirst { it.id == selectedEntry?.id }
      if (idx >= 0) idx else 0
    }
  }
  val activeEntry = scopedEntries.getOrNull(activeIndex)
  val hasActiveFilters = searchQuery.isNotBlank() ||
    selectedMoodFilter != null ||
    pinnedOnly ||
    entryScope != JournalEntryScope.ALL

  val deleteAndAdvance: (JournalEntryItem) -> Unit = { entry ->
    if (entry.id == selectedEntry?.id) {
      val nextTarget = scopedEntries.firstOrNull { it.id != entry.id }
      if (nextTarget != null) {
        onSelectEntry(nextTarget)
      } else {
        onClearSelectedEntry()
      }
    }
    onDeleteEntry(entry)
  }

  Column(modifier = modifier.fillMaxSize()) {
    SingleChoiceSegmentedButtonRow(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 8.dp)
        .testTag("journal_subtab_row"),
    ) {
      SegmentedButton(
        selected = activeSubTab == JournalSubTab.REFLECTIONS,
        onClick = { activeSubTabName = JournalSubTab.REFLECTIONS.name },
        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
        label = { Text("Reflections", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("journal_tab_reflections"),
      )
      SegmentedButton(
        selected = activeSubTab == JournalSubTab.WEEKLY,
        onClick = { activeSubTabName = JournalSubTab.WEEKLY.name },
        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
        label = {
          val label = if (weeklySnapshots.isNotEmpty()) "Weekly (${weeklySnapshots.size})" else "Weekly"
          Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("journal_tab_weekly"),
      )
      SegmentedButton(
        selected = activeSubTab == JournalSubTab.LEDGER,
        onClick = { activeSubTabName = JournalSubTab.LEDGER.name },
        shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
        label = {
          val label = if (activeLedgerCount > 0) "Lending ($activeLedgerCount)" else "Lending"
          Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("journal_tab_ledger"),
      )
    }

    when (activeSubTab) {
      JournalSubTab.LEDGER -> {
        LedgerSection(
          ledgerState = ledgerState,
          filteredEntries = filteredLedgerEntries,
          summary = ledgerSummary,
          filterState = ledgerFilterState,
          defaultCurrencySymbol = defaultCurrencySymbol,
          externalOpenEntryId = externalOpenLedgerEntryId,
          onConsumeExternalOpenEntry = onConsumeExternalOpenLedgerEntry,
          onToggleTypeFilter = onLedgerToggleTypeFilter,
          onToggleStatusFilter = onLedgerToggleStatusFilter,
          onToggleKindFilter = onLedgerToggleKindFilter,
          onSearchQueryChange = onLedgerSearchQueryChange,
          onClearFilters = onLedgerClearFilters,
          onNewEntry = onNewLedgerEntry,
          onEditEntry = onEditLedgerEntry,
          onMarkReturned = onMarkLedgerReturned,
          onReopenEntry = onReopenLedgerEntry,
          onDeleteEntry = onDeleteLedgerEntry,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        )
      }

      JournalSubTab.WEEKLY -> {
        WeeklyProgressSection(
          snapshots = weeklySnapshots,
          allTasks = allTasks,
          allBlocks = allBlocks,
          allJournalEntries = allJournalEntries,
          currentUserId = currentUserId,
          onRestoreArchivedTask = onRestoreArchivedTask,
          onDeleteSnapshot = onDeleteWeeklySnapshot,
          onShowMessage = onShowWeeklyMessage,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        )
      }

      JournalSubTab.REFLECTIONS -> {
  BoxWithConstraints(
    modifier = Modifier
      .fillMaxWidth()
      .weight(1f),
  ) {
    val isExpanded = maxWidth >= 840.dp

    if (isExpanded) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 20.dp, vertical = 16.dp),
      ) {
        // Left Page Index Sidebar
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .weight(0.37f)
            .fillMaxHeight()
            .testTag("journal_page_index_sidebar"),
        ) {
          item(key = "journal_header", contentType = "header") {
            JournalHeaderRow(
              isOnline = isOnline,
              hasPendingWrites = hasPendingWrites,
              isGuest = isGuest,
            )
          }

          item(key = "journal_insights", contentType = "insights") {
            JournalInsightsCard(
              metrics = metrics,
              onWriteToday = { onNewEntry(todayKey, activePrompt) },
            )
          }

          item(key = "daily_prompt", contentType = "prompt_card") {
            DailyPromptCard(
              prompt = activePrompt,
              onCyclePrompt = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                promptOffset++
              },
              onReflectWithPrompt = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onNewEntry(todayKey, activePrompt)
              },
            )
          }

          item(key = "journal_search", contentType = "search") {
            JournalSearchBar(
              searchQuery = searchQuery,
              onSearchQueryChange = onSearchQueryChange,
            )
          }

          item(key = "daily_tasks_card", contentType = "daily_tasks") {
            JournalDailyTasksCard(
              dailyTasks = dailyTasks,
              dayKey = todayKey,
              onToggleTaskComplete = onToggleDailyTaskComplete,
              onToggleSubtaskComplete = onToggleDailySubtaskComplete,
              onToggleChildComplete = onToggleDailyChildComplete,
              onSaveDailyNote = onSaveDailyTaskNote,
              onEditTask = onEditDailyTask,
              onNewDailyTask = onNewDailyTask,
              onOpenTaskJournal = onOpenTaskJournal,
            )
          }

          item(key = "allotment_calendar_card", contentType = "allotment_calendar") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { showAllotmentCalendar = !showAllotmentCalendar },
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("journal_toggle_allotment_wide"),
              ) {
                Text(if (showAllotmentCalendar) "Hide Activity Calendar" else "Show Activity Calendar")
              }
              AnimatedVisibility(visible = showAllotmentCalendar) {
                JournalAllotmentCalendarCard(
                  journalEntries = allJournalEntries,
                  allTasks = allTasks,
                  allBlocks = allBlocks,
                  monthAnchorKey = allotmentMonthAnchor,
                  selectedDayKey = allotmentSelectedDay,
                  onChangeMonth = { allotmentMonthAnchor = it },
                  onSelectDay = { allotmentSelectedDay = it },
                  onNewEntryForDay = { dayKey -> onNewEntry(null, dayKey) },
                  onOpenDayJournal = onOpenDayJournal,
                )
              }
            }
          }

          item(key = "journal_scope_filters", contentType = "scope_filters") {
            JournalScopeFilterRow(
              selectedScope = entryScope,
              onSelectScope = { entryScopeName = it.name },
            )
          }

          item(key = "journal_filters", contentType = "filters") {
            JournalFilterStrip(
              metrics = metrics,
              selectedMoodFilter = selectedMoodFilter,
              pinnedOnly = pinnedOnly,
              onTogglePinnedOnly = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTogglePinnedOnly()
              },
              onToggleMoodFilter = { mood ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleMoodFilter(mood)
              },
            )
          }

          item(key = "journal_index_heading", contentType = "index_header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            ) {
              Text(
                text = "PAGE INDEX (${scopedEntries.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (hasActiveFilters) {
                TextButton(
                  onClick = {
                    entryScopeName = JournalEntryScope.ALL.name
                    onClearFilters()
                  },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                  Text("Clear filters")
                }
              }
            }
          }

          if (entriesState is UiState.Success && scopedEntries.isNotEmpty()) {
            itemsIndexed(
              items = scopedEntries,
              key = { _, entry -> entry.id },
              contentType = { _, _ -> "journal_page_index_row" },
            ) { index, entry ->
              JournalPageIndexRow(
                pageNumber = index + 1,
                entry = entry,
                todayKey = todayKey,
                isSelected = activeEntry?.id == entry.id,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onSelectEntry(entry)
                },
                modifier = Modifier.animateItem(),
              )
            }
          }

          item(key = "journal_sidebar_bottom") {
            Spacer(modifier = Modifier.height(80.dp))
          }
        }

        // Right Active Page View Pane
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .weight(0.63f)
            .fillMaxHeight()
            .testTag("journal_page_view_pane"),
        ) {
          when (entriesState) {
            is UiState.Loading -> {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
              ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
              }
            }

            is UiState.Error -> {
              JournalErrorCard(message = entriesState.message)
            }

            is UiState.Success -> {
              if (entriesState.data.isEmpty()) {
                JournalEmptyCard(
                  onStartWriting = { onNewEntry(todayKey, activePrompt) },
                )
              } else if (activeEntry == null) {
                JournalNoMatchesCard(onClearFilters = {
                  entryScopeName = JournalEntryScope.ALL.name
                  onClearFilters()
                })
              } else {
                JournalPageNavigationBar(
                  activeIndex = activeIndex,
                  totalPages = scopedEntries.size,
                  activeDayLabel = TimeBlockFormatters.formatDayTitle(activeEntry.dayKey, todayKey),
                  canNavigatePrev = activeIndex > 0,
                  canNavigateNext = activeIndex < scopedEntries.lastIndex,
                  onPrevPage = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scopedEntries.getOrNull(activeIndex - 1)?.let(onSelectEntry)
                  },
                  onNextPage = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scopedEntries.getOrNull(activeIndex + 1)?.let(onSelectEntry)
                  },
                  onIndicatorClick = null,
                )

                val linkedAim = activeEntry.aimId?.let { aimsById[it] }
                val linkedMilestone = activeEntry.milestoneId?.let { msId ->
                  linkedAim?.milestones?.firstOrNull { it.id == msId }
                }
                val linkedTask = activeEntry.taskId?.let { tasksById[it] }
                val linkedSubtask = activeEntry.subtaskId?.let { subId ->
                  linkedTask?.subtasks?.firstOrNull { it.id == subId }
                }
                ActiveJournalPageCard(
                  entry = activeEntry,
                  pageNumber = activeIndex + 1,
                  totalPages = scopedEntries.size,
                  todayKey = todayKey,
                  linkedAim = linkedAim,
                  linkedMilestone = linkedMilestone,
                  linkedTask = linkedTask,
                  linkedSubtask = linkedSubtask,
                  onOpenMilestone = onOpenMilestone,
                  onOpenTaskJournal = onOpenTaskJournal,
                  onTogglePinned = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePinned(activeEntry)
                  },
                  onEdit = { onEditEntry(activeEntry) },
                  onDelete = { deleteAndAdvance(activeEntry) },
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                )
              }
            }
          }
        }
      }
    } else {
      // Compact Page View with toggleable Page Index & Insights/Filter Drawer
      val compactPageScroll = rememberScrollState()
      LaunchedEffect(activeEntry?.id) {
        compactPageScroll.scrollTo(0)
      }

      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(compactPageScroll)
          .padding(horizontal = 18.dp, vertical = 14.dp)
          .padding(bottom = 84.dp)
          .testTag("journal_page_view_compact"),
      ) {
        JournalHeaderRow(
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
        )

        JournalDailyTasksCard(
          dailyTasks = dailyTasks,
          dayKey = todayKey,
          onToggleTaskComplete = onToggleDailyTaskComplete,
          onToggleSubtaskComplete = onToggleDailySubtaskComplete,
          onToggleChildComplete = onToggleDailyChildComplete,
          onSaveDailyNote = onSaveDailyTaskNote,
          onEditTask = onEditDailyTask,
          onNewDailyTask = onNewDailyTask,
          onOpenTaskJournal = onOpenTaskJournal,
        )

        OutlinedButton(
          onClick = { showAllotmentCalendar = !showAllotmentCalendar },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("journal_toggle_allotment_compact"),
        ) {
          Text(if (showAllotmentCalendar) "Hide Activity Calendar" else "Show Activity Calendar")
        }
        AnimatedVisibility(visible = showAllotmentCalendar) {
          JournalAllotmentCalendarCard(
            journalEntries = allJournalEntries,
            allTasks = allTasks,
            allBlocks = allBlocks,
            monthAnchorKey = allotmentMonthAnchor,
            selectedDayKey = allotmentSelectedDay,
            onChangeMonth = { allotmentMonthAnchor = it },
            onSelectDay = { allotmentSelectedDay = it },
            onNewEntryForDay = { dayKey -> onNewEntry(null, dayKey) },
            onOpenDayJournal = onOpenDayJournal,
          )
        }

        JournalScopeFilterRow(
          selectedScope = entryScope,
          onSelectScope = { entryScopeName = it.name },
        )

        // Compact Utility Action Bar
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          FilterChip(
            selected = showCompactPageIndex,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showCompactPageIndex = !showCompactPageIndex
            },
            label = {
              Text(
                if (scopedEntries.isNotEmpty()) "Page Index (${scopedEntries.size})" else "Page Index",
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.List,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            modifier = Modifier.testTag("journal_index_toggle_button"),
          )

          FilterChip(
            selected = showCompactTools || hasActiveFilters,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showCompactTools = !showCompactTools
            },
            label = {
              val filterCount = (if (selectedMoodFilter != null) 1 else 0) +
                (if (pinnedOnly) 1 else 0) +
                (if (searchQuery.isNotBlank()) 1 else 0)
              Text(if (filterCount > 0) "Filters & Streak ($filterCount)" else "Filters & Streak")
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            modifier = Modifier.testTag("journal_tools_toggle_button"),
          )

          Surface(
            color = if (metrics.currentStreak > 0) {
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
              MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            },
            shape = RoundedCornerShape(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .clickable { showCompactTools = !showCompactTools }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = if (metrics.currentStreak > 0) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(15.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "${metrics.currentStreak}d",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          if (!metrics.hasTodayEntry) {
            Button(
              onClick = { onNewEntry(todayKey, activePrompt) },
              shape = MaterialTheme.shapes.small,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier
                .heightIn(min = 36.dp)
                .testTag("journal_write_today_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Write")
            }
          }
        }

        // Collapsible Page Index Sidebar Drawer (Compact)
        AnimatedVisibility(visible = showCompactPageIndex && scopedEntries.isNotEmpty()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("journal_compact_index_panel"),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "PAGE INDEX (${scopedEntries.size})",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                TextButton(
                  onClick = { showCompactPageIndex = false },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                  Text("Hide")
                }
              }

              LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = 260.dp),
              ) {
                itemsIndexed(
                  items = scopedEntries,
                  key = { _, entry -> entry.id },
                ) { index, entry ->
                  JournalPageIndexRow(
                    pageNumber = index + 1,
                    entry = entry,
                    todayKey = todayKey,
                    isSelected = activeEntry?.id == entry.id,
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onSelectEntry(entry)
                      showCompactPageIndex = false
                    },
                  )
                }
              }
            }
          }
        }

        // Collapsible Insights, Prompt & Filters Drawer
        AnimatedVisibility(visible = showCompactTools) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            JournalInsightsCard(
              metrics = metrics,
              onWriteToday = { onNewEntry(todayKey, activePrompt) },
            )
            DailyPromptCard(
              prompt = activePrompt,
              onCyclePrompt = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                promptOffset++
              },
              onReflectWithPrompt = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onNewEntry(todayKey, activePrompt)
              },
            )
            JournalSearchBar(
              searchQuery = searchQuery,
              onSearchQueryChange = onSearchQueryChange,
            )
            JournalFilterStrip(
              metrics = metrics,
              selectedMoodFilter = selectedMoodFilter,
              pinnedOnly = pinnedOnly,
              onTogglePinnedOnly = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTogglePinnedOnly()
              },
              onToggleMoodFilter = { mood ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleMoodFilter(mood)
              },
            )
          }
        }

        when (entriesState) {
          is UiState.Loading -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }

          is UiState.Error -> {
            JournalErrorCard(message = entriesState.message)
          }

          is UiState.Success -> {
            if (entriesState.data.isEmpty()) {
              JournalInsightsCard(
                metrics = metrics,
                onWriteToday = { onNewEntry(todayKey, activePrompt) },
              )
              DailyPromptCard(
                prompt = activePrompt,
                onCyclePrompt = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  promptOffset++
                },
                onReflectWithPrompt = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onNewEntry(todayKey, activePrompt)
                },
              )
              JournalEmptyCard(
                onStartWriting = { onNewEntry(todayKey, activePrompt) },
              )
            } else if (activeEntry == null) {
              JournalNoMatchesCard(onClearFilters = {
                entryScopeName = JournalEntryScope.ALL.name
                onClearFilters()
              })
            } else {
              JournalPageNavigationBar(
                activeIndex = activeIndex,
                totalPages = scopedEntries.size,
                activeDayLabel = TimeBlockFormatters.formatDayTitle(activeEntry.dayKey, todayKey),
                canNavigatePrev = activeIndex > 0,
                canNavigateNext = activeIndex < scopedEntries.lastIndex,
                onPrevPage = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  scopedEntries.getOrNull(activeIndex - 1)?.let(onSelectEntry)
                },
                onNextPage = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  scopedEntries.getOrNull(activeIndex + 1)?.let(onSelectEntry)
                },
                onIndicatorClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  showCompactPageIndex = !showCompactPageIndex
                },
              )

              val linkedAim = activeEntry.aimId?.let { aimsById[it] }
              val linkedMilestone = activeEntry.milestoneId?.let { msId ->
                linkedAim?.milestones?.firstOrNull { it.id == msId }
              }
              val linkedTask = activeEntry.taskId?.let { tasksById[it] }
              val linkedSubtask = activeEntry.subtaskId?.let { subId ->
                linkedTask?.subtasks?.firstOrNull { it.id == subId }
              }
              ActiveJournalPageCard(
                entry = activeEntry,
                pageNumber = activeIndex + 1,
                totalPages = scopedEntries.size,
                todayKey = todayKey,
                linkedAim = linkedAim,
                linkedMilestone = linkedMilestone,
                linkedTask = linkedTask,
                linkedSubtask = linkedSubtask,
                onOpenMilestone = onOpenMilestone,
                onOpenTaskJournal = onOpenTaskJournal,
                onTogglePinned = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onTogglePinned(activeEntry)
                },
                onEdit = { onEditEntry(activeEntry) },
                onDelete = { deleteAndAdvance(activeEntry) },
                scrollableInternally = false,
                modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun JournalScopeFilterRow(
  selectedScope: JournalEntryScope,
  onSelectScope: (JournalEntryScope) -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .testTag("journal_scope_filter_row"),
  ) {
    JournalEntryScope.entries.forEach { scope ->
      FilterChip(
        selected = selectedScope == scope,
        onClick = { onSelectScope(scope) },
        label = { Text(scope.label) },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("journal_scope_${scope.name.lowercase()}"),
      )
    }
  }
}

@Composable
private fun JournalHeaderRow(
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "DAILY JOURNAL",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Reflections",
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    SyncStatusPill(
      isOnline = isOnline,
      hasPendingWrites = hasPendingWrites,
      isGuest = isGuest,
    )
  }
}

@Composable
private fun JournalSearchBar(
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
) {
  OutlinedTextField(
    value = searchQuery,
    onValueChange = onSearchQueryChange,
    singleLine = true,
    placeholder = { Text("Search reflections, gratitude, or tags...") },
    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
    trailingIcon = {
      if (searchQuery.isNotEmpty()) {
        IconButton(onClick = { onSearchQueryChange("") }) {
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
      .testTag("journal_search_input"),
  )
}

@Composable
private fun JournalFilterStrip(
  metrics: JournalMetrics,
  selectedMoodFilter: JournalMood?,
  pinnedOnly: Boolean,
  onTogglePinnedOnly: () -> Unit,
  onToggleMoodFilter: (JournalMood) -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
  ) {
    FilterChip(
      selected = pinnedOnly,
      onClick = onTogglePinnedOnly,
      label = {
        Text(if (metrics.pinnedCount > 0) "Pinned (${metrics.pinnedCount})" else "Pinned")
      },
      leadingIcon = {
        Icon(
          imageVector = if (pinnedOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
      },
      modifier = Modifier.testTag("journal_filter_pinned"),
    )

    JournalMood.entries.forEach { mood ->
      val selected = selectedMoodFilter == mood
      val count = metrics.moodCounts[mood] ?: 0
      val (containerTint, contentTint) = moodColors(mood)
      FilterChip(
        selected = selected,
        onClick = { onToggleMoodFilter(mood) },
        label = {
          Text(if (count > 0) "${mood.label} ($count)" else mood.label)
        },
        leadingIcon = {
          Icon(
            imageVector = moodIcon(mood),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        colors = FilterChipDefaults.filterChipColors(
          selectedContainerColor = containerTint,
          selectedLabelColor = contentTint,
          selectedLeadingIconColor = contentTint,
        ),
        modifier = Modifier.testTag("journal_filter_${mood.name.lowercase()}"),
      )
    }
  }
}

@Composable
private fun JournalPageNavigationBar(
  activeIndex: Int,
  totalPages: Int,
  activeDayLabel: String,
  canNavigatePrev: Boolean,
  canNavigateNext: Boolean,
  onPrevPage: () -> Unit,
  onNextPage: () -> Unit,
  onIndicatorClick: (() -> Unit)?,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      OutlinedButton(
        onClick = onPrevPage,
        enabled = canNavigatePrev,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("journal_prev_page_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
          contentDescription = "Previous page",
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(2.dp))
        Text("Prev")
      }

      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .weight(1f, fill = false)
          .padding(horizontal = 8.dp)
          .clip(RoundedCornerShape(12.dp))
          .then(
            if (onIndicatorClick != null) {
              Modifier.clickable(onClick = onIndicatorClick)
            } else {
              Modifier
            },
          )
          .testTag("journal_page_indicator"),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
          Text(
            text = "Page ${activeIndex + 1} of $totalPages",
            style = MaterialTheme.typography.labelLarge.copy(
              fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
              fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
          )
          Text(
            text = activeDayLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      OutlinedButton(
        onClick = onNextPage,
        enabled = canNavigateNext,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("journal_next_page_button"),
      ) {
        Text("Next")
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = "Next page",
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun JournalPageIndexRow(
  pageNumber: Int,
  entry: JournalEntryItem,
  todayKey: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mood = entry.moodTier
  val (moodBg, moodFg) = moodColors(mood)
  val borderColor by animateColorAsState(
    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    animationSpec = tween(150),
    label = "journalIndexBorder",
  )
  val containerColor by animateColorAsState(
    targetValue = if (isSelected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLowest
    },
    animationSpec = tween(150),
    label = "journalIndexBg",
  )

  Card(
    onClick = onClick,
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("journal_page_index_${entry.id}"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Surface(
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.size(width = 32.dp, height = 28.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = pageNumber.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
            ),
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = TimeBlockFormatters.formatDayTitle(entry.dayKey, todayKey),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
          MoodBadge(
            mood = mood,
            customMood = entry.customMood,
            background = moodBg,
            foreground = moodFg,
          )
          if (entry.pinned) {
            Icon(
              imageVector = Icons.Filled.Bookmark,
              contentDescription = "Pinned",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(13.dp),
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = entry.title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Text(
        text = "${entry.wordCount}w",
        style = MaterialTheme.typography.labelSmall.copy(
          fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ActiveJournalPageCard(
  entry: JournalEntryItem,
  pageNumber: Int,
  totalPages: Int,
  todayKey: String,
  linkedAim: AimItem? = null,
  linkedMilestone: AimMilestoneItem? = null,
  linkedTask: TaskItem? = null,
  linkedSubtask: com.example.data.model.SubtaskItem? = null,
  onOpenMilestone: (AimItem, AimMilestoneItem) -> Unit = { _, _ -> },
  onOpenTaskJournal: ((TaskItem, com.example.data.model.SubtaskItem?) -> Unit)? = null,
  onTogglePinned: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
  scrollableInternally: Boolean = true,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.testTag("journal_page_card"),
  ) {
    val bodyModifier = if (scrollableInternally) {
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(22.dp)
        .padding(bottom = 72.dp)
    } else {
      Modifier
        .fillMaxWidth()
        .padding(18.dp)
    }

    JournalFullEntryBody(
      entry = entry,
      pageNumber = pageNumber,
      totalPages = totalPages,
      todayKey = todayKey,
      linkedAim = linkedAim,
      linkedMilestone = linkedMilestone,
      linkedTask = linkedTask,
      linkedSubtask = linkedSubtask,
      onOpenMilestone = onOpenMilestone,
      onOpenTaskJournal = onOpenTaskJournal,
      onTogglePinned = onTogglePinned,
      onEdit = onEdit,
      onDelete = onDelete,
      modifier = bodyModifier,
    )
  }
}

@Composable
private fun JournalInsightsCard(
  metrics: JournalMetrics,
  onWriteToday: () -> Unit,
) {
  val animatedStreak by animateIntAsState(
    targetValue = metrics.currentStreak,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "streakCount",
  )
  val animatedTotal by animateIntAsState(
    targetValue = metrics.totalEntries,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "entryCount",
  )

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            color = if (metrics.currentStreak > 0) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = if (metrics.currentStreak > 0) {
              MaterialTheme.colorScheme.onPrimaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            shape = CircleShape,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = if (animatedStreak == 1) "1 day streak" else "$animatedStreak day streak",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = if (metrics.hasTodayEntry) {
                "Today's reflection is logged"
              } else {
                "Log an entry today to keep your rhythm"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (!metrics.hasTodayEntry) {
          Button(
            onClick = onWriteToday,
            shape = MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Write")
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
      Spacer(modifier = Modifier.height(12.dp))

      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        InsightStat(label = "Entries", value = animatedTotal.toString())
        InsightStat(label = "This week", value = metrics.entriesThisWeek.toString())
        InsightStat(label = "Best streak", value = "${metrics.longestStreak}d")
        InsightStat(
          label = "Avg energy",
          value = if (metrics.totalEntries == 0) "—" else String.format(java.util.Locale.getDefault(), "%.1f/5", metrics.averageEnergy),
        )
      }
    }
  }
}

@Composable
private fun InsightStat(label: String, value: String) {
  Column {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(
        fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
      ),
      color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun DailyPromptCard(
  prompt: String,
  onCyclePrompt: () -> Unit,
  onReflectWithPrompt: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    contentColor = MaterialTheme.colorScheme.onBackground,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "PROMPT OF THE DAY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(
          onClick = onCyclePrompt,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("cycle_journal_prompt_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = "New prompt",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = prompt,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Row(
        horizontalArrangement = Arrangement.End,
        modifier = Modifier.fillMaxWidth(),
      ) {
        TextButton(
          onClick = onReflectWithPrompt,
          modifier = Modifier.testTag("reflect_on_prompt_button"),
        ) {
          Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Answer prompt")
        }
      }
    }
  }
}

@Composable
private fun MoodBadge(
  mood: JournalMood,
  customMood: String? = null,
  background: Color,
  foreground: Color,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .background(background, RoundedCornerShape(8.dp))
      .padding(horizontal = 8.dp, vertical = 3.dp),
  ) {
    Icon(
      imageVector = moodIcon(mood),
      contentDescription = null,
      tint = foreground,
      modifier = Modifier.size(12.dp),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = JournalMood.resolveLabel(mood, customMood),
      style = MaterialTheme.typography.labelSmall,
      color = foreground,
    )
  }
}

@Composable
private fun JournalErrorCard(message: String) {
  Surface(
    color = MaterialTheme.colorScheme.errorContainer,
    contentColor = MaterialTheme.colorScheme.onErrorContainer,
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Text("Journal sync issue", style = MaterialTheme.typography.titleMedium)
      Spacer(modifier = Modifier.height(4.dp))
      Text(message, style = MaterialTheme.typography.bodyMedium)
    }
  }
}

@Composable
private fun JournalNoMatchesCard(onClearFilters: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
    ) {
      Text(
        text = "No matching pages",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Try clearing your mood filter or search query.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(12.dp))
      OutlinedButton(
        onClick = onClearFilters,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Text("Reset filters")
      }
    }
  }
}

@Composable
private fun JournalEmptyCard(onStartWriting: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(56.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(28.dp))
        }
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = "Your quiet notebook awaits",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Capture mood check-ins, daily gratitude, guided reflections, and honest notes in one calm place.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = onStartWriting,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("journal_empty_start_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Write first page")
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalFullEntryBody(
  entry: JournalEntryItem,
  pageNumber: Int,
  totalPages: Int,
  todayKey: String,
  linkedAim: AimItem? = null,
  linkedMilestone: AimMilestoneItem? = null,
  linkedTask: TaskItem? = null,
  linkedSubtask: com.example.data.model.SubtaskItem? = null,
  onOpenMilestone: (AimItem, AimMilestoneItem) -> Unit = { _, _ -> },
  onOpenTaskJournal: ((TaskItem, com.example.data.model.SubtaskItem?) -> Unit)? = null,
  onTogglePinned: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mood = entry.moodTier
  val (moodBg, moodFg) = moodColors(mood)

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = TimeBlockFormatters.formatDayTitle(entry.dayKey, todayKey).uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "PAGE $pageNumber OF $totalPages",
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
          ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onTogglePinned,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("journal_pin_${entry.id}"),
        ) {
          Icon(
            imageVector = if (entry.pinned) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (entry.pinned) "Unpin page" else "Pin page",
            tint = if (entry.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onEdit,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("journal_edit_${entry.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = "Edit page",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("journal_delete_${entry.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = "Delete page",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }

    Text(
      text = entry.title,
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(modifier = Modifier.align(Alignment.CenterVertically)) {
        MoodBadge(
          mood = mood,
          customMood = entry.customMood,
          background = moodBg,
          foreground = moodFg,
        )
      }
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.align(Alignment.CenterVertically),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Battery3Bar,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Energy ${entry.energyLevel}/5",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Text(
        text = "${entry.wordCount} words",
        style = MaterialTheme.typography.labelSmall.copy(
          fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.align(Alignment.CenterVertically),
      )
      if (entry.progressPercent != null) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.align(Alignment.CenterVertically),
        ) {
          Text(
            text = "${entry.progressPercent}% progress",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }
    }

    if (linkedAim != null && linkedMilestone != null) {
      Surface(
        onClick = { onOpenMilestone(linkedAim, linkedMilestone) },
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("journal_entry_milestone_badge"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Flag,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "${linkedAim.title} · ${linkedMilestone.title}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    if (linkedTask != null) {
      Surface(
        onClick = { onOpenTaskJournal?.invoke(linkedTask, linkedSubtask) },
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("journal_entry_task_badge"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (linkedSubtask != null) {
              "Subtask: ${linkedSubtask.title} (${linkedTask.title})"
            } else {
              "Task: ${linkedTask.title}"
            },
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

    if (entry.content.isNotBlank()) {
      Text(
        text = entry.content,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    if (entry.gratitude.isNotBlank()) {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.FavoriteBorder,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Gratitude & highlights",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = entry.gratitude,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      }
    }

    if (entry.promptQuestion.isNotBlank() && entry.promptAnswer.isNotBlank()) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Psychology,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = entry.promptQuestion,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = entry.promptAnswer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }
    }

    if (entry.tags.isNotEmpty()) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        entry.tags.forEach { tag ->
          Text(
            text = "#$tag",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
              .background(
                MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(8.dp),
              )
              .padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Button(
      onClick = onEdit,
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .testTag("journal_reader_edit_button"),
    ) {
      Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text("Edit page")
    }
  }
}
