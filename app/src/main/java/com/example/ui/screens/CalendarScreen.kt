package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.model.AimItem
import com.example.data.model.CalendarRange
import com.example.data.model.LedgerCalendarEvent
import com.example.data.model.LedgerCalendarEventKind
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerItemKind
import com.example.data.model.LedgerMathCalculator
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.ImeAction
import com.example.data.model.JournalEntryItem
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.UiState
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialTaskCard
import com.example.ui.components.SubtaskReminderPickerDialog
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.priorityAccentColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.TaskMetricsCalculator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val REUSABLE_DAY_CALENDAR = object : ThreadLocal<Calendar>() {
  override fun initialValue(): Calendar = Calendar.getInstance()
}

private val FMT_MONTH_YEAR = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue() = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
}
private val FMT_SHORT_DATE = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue() = SimpleDateFormat("MMM d", Locale.getDefault())
}
private val FMT_SHORT_MONTH = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue() = SimpleDateFormat("MMM", Locale.getDefault())
}
private val FMT_SHORT_MONTH_YEAR = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue() = SimpleDateFormat("MMM yyyy", Locale.getDefault())
}
private val FMT_DAY_HEADER_SHORT = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue() = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
}
private val FMT_DAY_HEADER_FULL = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue() = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
}
private val FMT_DOW_SHORT = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue() = SimpleDateFormat("EEE", Locale.getDefault())
}
private val FMT_TIME = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue() = SimpleDateFormat("h:mm a", Locale.getDefault())
}

private val CalendarDayKeySaver: Saver<CalendarDayKey, IntArray> = Saver(
  save = { intArrayOf(it.year, it.month, it.dayOfMonth) },
  restore = { CalendarDayKey(it[0], it[1], it[2]) },
)

private val WEEKDAY_SHORT_LABELS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

private enum class CalendarLayerFilter(val label: String) {
  TASKS("Tasks"),
  DAILY("Daily"),
  SUBTASKS("Subtasks"),
  BLOCKS("Blocks"),
  JOURNAL("Journal"),
  LENDING("Lending"),
}

@Composable
fun CalendarScreen(
  tasksState: UiState<List<TaskItem>>,
  todayKey: CalendarDayKey,
  tasksIndex: CalendarTasksIndex,
  unscheduledActiveTasks: List<TaskItem>,
  aimsById: Map<String, AimItem> = emptyMap(),
  ledgerEntries: List<LedgerEntryItem> = emptyList(),
  blocks: List<TimeBlockItem> = emptyList(),
  journalEntries: List<JournalEntryItem> = emptyList(),
  defaultCurrencySymbol: String = "",
  onOpenLedgerEntry: (String) -> Unit = {},
  onOpenBlock: (TimeBlockItem) -> Unit = {},
  onOpenJournalEntry: (String) -> Unit = {},
  onQuickAddTaskForDay: ((String, Long) -> Unit)? = null,
  onRefreshToday: () -> Unit,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onAddSubtask: ((TaskItem, String) -> Unit)? = null,
  onMoveSubtask: ((TaskItem, Int, Int) -> Unit)? = null,
  onUpdateSubtaskReminder: ((TaskItem, String, Long?, Boolean) -> Unit)? = null,
  onRequestNotificationPermission: (() -> Unit)? = null,
  onEditTask: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onNewTaskAt: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedRange by rememberSaveable { mutableStateOf(CalendarRange.ONE_MONTH) }
  var selectedDay by rememberSaveable(stateSaver = CalendarDayKeySaver) { mutableStateOf(todayKey) }
  var anchorDay by rememberSaveable(stateSaver = CalendarDayKeySaver) { mutableStateOf(todayKey) }
  var reminderDialogTarget by remember { mutableStateOf<Pair<TaskItem, SubtaskItem>?>(null) }
  var showTasksLayer by rememberSaveable { mutableStateOf(true) }
  var showDailyLayer by rememberSaveable { mutableStateOf(true) }
  var showSubtasksLayer by rememberSaveable { mutableStateOf(true) }
  var showBlocksLayer by rememberSaveable { mutableStateOf(true) }
  var showJournalLayer by rememberSaveable { mutableStateOf(true) }
  var showLendingLayer by rememberSaveable { mutableStateOf(true) }
  var showFutureDaily by rememberSaveable { mutableStateOf(false) }

  val effectiveTasksIndex = remember(tasksState, tasksIndex, todayKey, showFutureDaily, showTasksLayer, showDailyLayer, showSubtasksLayer) {
    val baseIndex = if (showFutureDaily && tasksState is UiState.Success) {
      buildCalendarTasksIndex(tasksState.data, todayKey, includeDailyFuture = true)
    } else {
      tasksIndex
    }
    if (showTasksLayer && showDailyLayer && showSubtasksLayer) {
      baseIndex
    } else {
      val filteredByDay = baseIndex.byDay.mapValues { (dayKey, summary) ->
        val dayIso = dayKey.toIsoKey()
        val kept = summary.tasks.filter { task ->
          when {
            task.isGeneral -> showDailyLayer
            task.subtasks.isNotEmpty() -> showTasksLayer || showSubtasksLayer
            else -> showTasksLayer
          }
        }
        val activeCount = kept.count { !TaskMetricsCalculator.isTaskCompletedForDay(it, dayIso) }
        val highestPriority = kept
          .filter { !TaskMetricsCalculator.isTaskCompletedForDay(it, dayIso) }
          .map { TaskMetricsCalculator.resolveEffectiveTaskPriority(it) }
          .minByOrNull { it.sortRank }
        CalendarDaySummary(tasks = kept, activeCount = activeCount, highestActivePriority = highestPriority)
      }.filterValues { it.tasks.isNotEmpty() }
      CalendarTasksIndex(byDay = filteredByDay)
    }
  }

  val blocksByDay = remember(blocks, showBlocksLayer) {
    if (!showBlocksLayer || blocks.isEmpty()) emptyMap()
    else blocks.groupBy { it.dayKey }.mapValues { (_, list) -> list.sortedBy { it.startMinuteOfDay } }
  }

  val journalsByDay = remember(journalEntries, showJournalLayer) {
    if (!showJournalLayer || journalEntries.isEmpty()) emptyMap()
    else journalEntries.groupBy { it.dayKey }
  }

  val ledgerEventsByDay = remember(ledgerEntries, anchorDay, showLendingLayer) {
    if (!showLendingLayer || ledgerEntries.isEmpty()) {
      emptyMap()
    } else {
      val start = anchorDay.shiftDays(-400)
      val end = anchorDay.shiftDays(400)
      LedgerMathCalculator.buildCalendarEventsByDay(
        entries = ledgerEntries,
        rangeStartKey = TimeBlockFormatters.dayKeyFor(start.year, start.month, start.dayOfMonth),
        rangeEndKey = TimeBlockFormatters.dayKeyFor(end.year, end.month, end.dayOfMonth),
      )
    }
  }

  LifecycleResumeEffect(Unit) {
    onRefreshToday()
    onPauseOrDispose {}
  }

  fun shiftPeriod(direction: Int) {
    when (selectedRange) {
      CalendarRange.ONE_DAY -> {
        anchorDay = anchorDay.shiftDays(direction)
        selectedDay = anchorDay
      }
      CalendarRange.THREE_DAYS -> {
        anchorDay = anchorDay.shiftDays(direction * 3)
        selectedDay = anchorDay
      }
      CalendarRange.ONE_WEEK -> {
        anchorDay = anchorDay.shiftDays(direction * 7)
        selectedDay = selectedDay.shiftDays(direction * 7)
      }
      CalendarRange.TWO_WEEKS -> {
        anchorDay = anchorDay.shiftDays(direction * 14)
        selectedDay = selectedDay.shiftDays(direction * 14)
      }
      CalendarRange.ONE_MONTH -> {
        anchorDay = anchorDay.shiftMonths(direction)
        selectedDay = anchorDay
      }
      CalendarRange.THREE_MONTHS -> {
        anchorDay = anchorDay.shiftMonths(direction * 3)
        selectedDay = if (anchorDay.year == todayKey.year && anchorDay.month == todayKey.month) {
          todayKey
        } else {
          CalendarDayKey(anchorDay.year, anchorDay.month, 1)
        }
      }
      CalendarRange.SIX_MONTHS -> {
        anchorDay = anchorDay.shiftMonths(direction * 6)
        selectedDay = if (anchorDay.year == todayKey.year && anchorDay.month == todayKey.month) {
          todayKey
        } else {
          CalendarDayKey(anchorDay.year, anchorDay.month, 1)
        }
      }
      CalendarRange.ONE_YEAR -> {
        anchorDay = anchorDay.copy(year = anchorDay.year + direction)
        selectedDay = if (anchorDay.year == todayKey.year) {
          todayKey
        } else {
          CalendarDayKey(anchorDay.year, Calendar.JANUARY, 1)
        }
      }
    }
  }

  val periodTitle = remember(selectedRange, anchorDay) {
    formatPeriodTitle(selectedRange, anchorDay)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .testTag("calendar_screen"),
  ) {
    // Top Header + Range Switcher
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Calendar",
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

      // Period Navigation Bar (< Today >)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = periodTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { shiftPeriod(-1) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("calendar_prev_period"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
              contentDescription = "Previous period",
            )
          }

          TextButton(
            onClick = {
              anchorDay = todayKey
              selectedDay = todayKey
            },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("calendar_today_button"),
          ) {
            Text(
              text = "Today",
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
            )
          }

          IconButton(
            onClick = { shiftPeriod(1) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("calendar_next_period"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = "Next period",
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // 8-Range Selector Strip: 1D, 3D, 1W, 2W, 1M, 3M, 6M, 1Y
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        CalendarRange.entries.forEach { range ->
          val isSelected = selectedRange == range
          val pillBg by animateColorAsState(
            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
            animationSpec = tween(durationMillis = 140),
            label = "rangeBg",
          )
          val pillContent by animateColorAsState(
            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = tween(durationMillis = 140),
            label = "rangeContent",
          )
          val pillBorder by animateColorAsState(
            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = tween(durationMillis = 140),
            label = "rangeBorder",
          )
          Surface(
            color = pillBg,
            contentColor = pillContent,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, pillBorder),
            modifier = Modifier
              .heightIn(min = 40.dp)
              .clip(MaterialTheme.shapes.small)
              .clickable(role = Role.Tab) {
                selectedRange = range
                anchorDay = selectedDay
              }
              .testTag("calendar_range_${range.name.lowercase()}"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
              Text(
                text = range.label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Layer Filter Strip + Future Daily Toggle
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        FilterChip(
          selected = showTasksLayer,
          onClick = { showTasksLayer = !showTasksLayer },
          label = { Text(CalendarLayerFilter.TASKS.label, maxLines = 1) },
          modifier = Modifier.testTag("calendar_filter_tasks"),
        )
        FilterChip(
          selected = showDailyLayer,
          onClick = { showDailyLayer = !showDailyLayer },
          label = { Text(CalendarLayerFilter.DAILY.label, maxLines = 1) },
          modifier = Modifier.testTag("calendar_filter_daily"),
        )
        FilterChip(
          selected = showSubtasksLayer,
          onClick = { showSubtasksLayer = !showSubtasksLayer },
          label = { Text(CalendarLayerFilter.SUBTASKS.label, maxLines = 1) },
          modifier = Modifier.testTag("calendar_filter_subtasks"),
        )
        FilterChip(
          selected = showBlocksLayer,
          onClick = { showBlocksLayer = !showBlocksLayer },
          label = { Text(CalendarLayerFilter.BLOCKS.label, maxLines = 1) },
          modifier = Modifier.testTag("calendar_filter_blocks"),
        )
        FilterChip(
          selected = showJournalLayer,
          onClick = { showJournalLayer = !showJournalLayer },
          label = { Text(CalendarLayerFilter.JOURNAL.label, maxLines = 1) },
          modifier = Modifier.testTag("calendar_filter_journal"),
        )
        FilterChip(
          selected = showLendingLayer,
          onClick = { showLendingLayer = !showLendingLayer },
          label = { Text(CalendarLayerFilter.LENDING.label, maxLines = 1) },
          modifier = Modifier.testTag("calendar_filter_lending"),
        )
        FilterChip(
          selected = showFutureDaily,
          onClick = { showFutureDaily = !showFutureDaily },
          label = { Text("Show future daily", maxLines = 1) },
          modifier = Modifier.testTag("calendar_filter_future_daily"),
        )
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    when (tasksState) {
      is UiState.Loading -> {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        ) {
          CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
      }

      is UiState.Error -> {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(24.dp),
        ) {
          Text(
            text = tasksState.message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }

      is UiState.Success -> {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        ) {
          when (selectedRange) {
            CalendarRange.ONE_DAY -> OneDayTimelineView(
              day = selectedDay,
              todayKey = todayKey,
              dayTasks = effectiveTasksIndex.tasksFor(selectedDay),
              dayLedgerEvents = ledgerEventsByDay[selectedDay.toIsoKey()].orEmpty(),
              defaultCurrencySymbol = defaultCurrencySymbol,
              onOpenLedgerEntry = onOpenLedgerEntry,
              unscheduledTodayTasks = if (selectedDay == todayKey) unscheduledActiveTasks else emptyList(),
              aimsById = aimsById,
              onToggleTaskComplete = onToggleTaskComplete,
              onToggleSubtask = onToggleSubtask,
              onAddSubtask = onAddSubtask,
              onMoveSubtask = onMoveSubtask,
              onEditSubtaskReminder = onUpdateSubtaskReminder?.let {
                { task, sub -> reminderDialogTarget = task to sub }
              },
              onEditTask = onEditTask,
              onDeleteTask = onDeleteTask,
              onAddTaskAtHour = { hour -> onNewTaskAt(selectedDay.toMillis(hour = hour, minute = 0)) },
            )

            CalendarRange.THREE_DAYS -> MultiDayColumnsView(
              days = remember(anchorDay) { listOf(anchorDay, anchorDay.shiftDays(1), anchorDay.shiftDays(2)) },
              todayKey = todayKey,
              selectedDay = selectedDay,
              tasksIndex = effectiveTasksIndex,
              ledgerEventsByDay = ledgerEventsByDay,
              defaultCurrencySymbol = defaultCurrencySymbol,
              onOpenLedgerEntry = onOpenLedgerEntry,
              onSelectDay = { selectedDay = it },
              onToggleTaskComplete = onToggleTaskComplete,
              onEditTask = onEditTask,
              onAddTaskForDay = { onNewTaskAt(it.toMillis(hour = 9, minute = 0)) },
            )

            CalendarRange.ONE_WEEK -> OneWeekCalendarView(
              anchorDay = anchorDay,
              selectedDay = selectedDay,
              todayKey = todayKey,
              tasksIndex = effectiveTasksIndex,
              ledgerEventsByDay = ledgerEventsByDay,
              blocksByDay = blocksByDay,
              journalsByDay = journalsByDay,
              defaultCurrencySymbol = defaultCurrencySymbol,
              onOpenLedgerEntry = onOpenLedgerEntry,
              onOpenBlock = onOpenBlock,
              onOpenJournalEntry = onOpenJournalEntry,
              onQuickAddTaskForDay = onQuickAddTaskForDay,
              aimsById = aimsById,
              onSelectDay = {
                selectedDay = it
                anchorDay = it
              },
              onToggleTaskComplete = onToggleTaskComplete,
              onToggleSubtask = onToggleSubtask,
              onAddSubtask = onAddSubtask,
              onMoveSubtask = onMoveSubtask,
              onEditSubtaskReminder = onUpdateSubtaskReminder?.let {
                { task, sub -> reminderDialogTarget = task to sub }
              },
              onEditTask = onEditTask,
              onDeleteTask = onDeleteTask,
              onAddTaskForDay = { onNewTaskAt(it.toMillis(hour = 9, minute = 0)) },
              onAddTaskAtHour = { day, hour -> onNewTaskAt(day.toMillis(hour = hour, minute = 0)) },
            )

            CalendarRange.TWO_WEEKS -> TwoWeeksOrMonthGridView(
              isTwoWeeks = true,
              anchorDay = anchorDay,
              selectedDay = selectedDay,
              todayKey = todayKey,
              tasksIndex = effectiveTasksIndex,
              ledgerEventsByDay = ledgerEventsByDay,
              blocksByDay = blocksByDay,
              journalsByDay = journalsByDay,
              defaultCurrencySymbol = defaultCurrencySymbol,
              onOpenLedgerEntry = onOpenLedgerEntry,
              onOpenBlock = onOpenBlock,
              onOpenJournalEntry = onOpenJournalEntry,
              onQuickAddTaskForDay = onQuickAddTaskForDay,
              aimsById = aimsById,
              onSelectDay = { selectedDay = it },
              onToggleTaskComplete = onToggleTaskComplete,
              onToggleSubtask = onToggleSubtask,
              onAddSubtask = onAddSubtask,
              onMoveSubtask = onMoveSubtask,
              onEditSubtaskReminder = onUpdateSubtaskReminder?.let {
                { task, sub -> reminderDialogTarget = task to sub }
              },
              onEditTask = onEditTask,
              onDeleteTask = onDeleteTask,
              onAddTaskForDay = { onNewTaskAt(it.toMillis(hour = 9, minute = 0)) },
            )

            CalendarRange.ONE_MONTH -> TwoWeeksOrMonthGridView(
              isTwoWeeks = false,
              anchorDay = anchorDay,
              selectedDay = selectedDay,
              todayKey = todayKey,
              tasksIndex = effectiveTasksIndex,
              ledgerEventsByDay = ledgerEventsByDay,
              blocksByDay = blocksByDay,
              journalsByDay = journalsByDay,
              defaultCurrencySymbol = defaultCurrencySymbol,
              onOpenLedgerEntry = onOpenLedgerEntry,
              onOpenBlock = onOpenBlock,
              onOpenJournalEntry = onOpenJournalEntry,
              onQuickAddTaskForDay = onQuickAddTaskForDay,
              aimsById = aimsById,
              onSelectDay = { selectedDay = it },
              onToggleTaskComplete = onToggleTaskComplete,
              onToggleSubtask = onToggleSubtask,
              onAddSubtask = onAddSubtask,
              onMoveSubtask = onMoveSubtask,
              onEditSubtaskReminder = onUpdateSubtaskReminder?.let {
                { task, sub -> reminderDialogTarget = task to sub }
              },
              onEditTask = onEditTask,
              onDeleteTask = onDeleteTask,
              onAddTaskForDay = { onNewTaskAt(it.toMillis(hour = 9, minute = 0)) },
            )

            CalendarRange.THREE_MONTHS -> MultiMonthOverviewGrid(
              monthCount = 3,
              anchorDay = anchorDay,
              selectedDay = selectedDay,
              todayKey = todayKey,
              tasksIndex = effectiveTasksIndex,
              onSelectDay = { selectedDay = it },
              onOpenMonth = { monthDay ->
                anchorDay = monthDay
                selectedDay = monthDay
                selectedRange = CalendarRange.ONE_MONTH
              },
              onOpenDayTimeline = { day ->
                anchorDay = day
                selectedDay = day
                selectedRange = CalendarRange.ONE_DAY
              },
              onAddTaskForDay = { onNewTaskAt(it.toMillis(hour = 9, minute = 0)) },
              onToggleTaskComplete = onToggleTaskComplete,
              onEditTask = onEditTask,
            )

            CalendarRange.SIX_MONTHS -> MultiMonthOverviewGrid(
              monthCount = 6,
              anchorDay = anchorDay,
              selectedDay = selectedDay,
              todayKey = todayKey,
              tasksIndex = effectiveTasksIndex,
              onSelectDay = { selectedDay = it },
              onOpenMonth = { monthDay ->
                anchorDay = monthDay
                selectedDay = monthDay
                selectedRange = CalendarRange.ONE_MONTH
              },
              onOpenDayTimeline = { day ->
                anchorDay = day
                selectedDay = day
                selectedRange = CalendarRange.ONE_DAY
              },
              onAddTaskForDay = { onNewTaskAt(it.toMillis(hour = 9, minute = 0)) },
              onToggleTaskComplete = onToggleTaskComplete,
              onEditTask = onEditTask,
            )

            CalendarRange.ONE_YEAR -> MultiMonthOverviewGrid(
              monthCount = 12,
              anchorDay = anchorDay,
              selectedDay = selectedDay,
              todayKey = todayKey,
              tasksIndex = effectiveTasksIndex,
              onSelectDay = { selectedDay = it },
              onOpenMonth = { monthDay ->
                anchorDay = monthDay
                selectedDay = monthDay
                selectedRange = CalendarRange.ONE_MONTH
              },
              onOpenDayTimeline = { day ->
                anchorDay = day
                selectedDay = day
                selectedRange = CalendarRange.ONE_DAY
              },
              onAddTaskForDay = { onNewTaskAt(it.toMillis(hour = 9, minute = 0)) },
              onToggleTaskComplete = onToggleTaskComplete,
              onEditTask = onEditTask,
            )
          }
        }
      }
    }

    reminderDialogTarget?.let { (targetTask, targetSubtask) ->
      SubtaskReminderPickerDialog(
        subtask = targetSubtask,
        onConfirm = { dueMillis, enabled ->
          onUpdateSubtaskReminder?.invoke(targetTask, targetSubtask.id, dueMillis, enabled)
          reminderDialogTarget = null
        },
        onRequestNotificationPermission = { onRequestNotificationPermission?.invoke() },
        onDismiss = { reminderDialogTarget = null },
      )
    }
  }
}

@Composable
private fun OneDayTimelineView(
  day: CalendarDayKey,
  todayKey: CalendarDayKey,
  dayTasks: List<TaskItem>,
  dayLedgerEvents: List<LedgerCalendarEvent> = emptyList(),
  defaultCurrencySymbol: String = "",
  onOpenLedgerEntry: (String) -> Unit = {},
  unscheduledTodayTasks: List<TaskItem>,
  aimsById: Map<String, AimItem>,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onAddSubtask: ((TaskItem, String) -> Unit)? = null,
  onMoveSubtask: ((TaskItem, Int, Int) -> Unit)? = null,
  onEditSubtaskReminder: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onEditTask: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onAddTaskAtHour: (Int) -> Unit,
) {
  val tasksByHour = remember(dayTasks, day) {
    val map = HashMap<Int, MutableList<TaskItem>>()
    val cal = REUSABLE_DAY_CALENDAR.get() ?: Calendar.getInstance()
    dayTasks.forEach { task ->
      val due = task.dueAtMillis
      val dueKey = due?.let { dayKeyFromMillis(it, cal) }
      val hour = if (due != null && dueKey == day) {
        cal.timeInMillis = due
        cal.get(Calendar.HOUR_OF_DAY)
      } else if (task.dailyReminderEnabled) {
        task.dailyReminderHour.coerceIn(0, 23)
      } else if (task.dailyReminderRandomEnabled) {
        val slots = TaskMetricsCalculator.computeDailyRandomReminderSlots(
          taskId = task.id,
          dayKey = TimeBlockFormatters.dayKeyFor(day.year, day.month, day.dayOfMonth),
          count = task.dailyReminderRandomCount,
          startHour = task.dailyReminderRandomStartHour,
          endHour = task.dailyReminderRandomEndHour,
        )
        (slots.firstOrNull()?.div(60) ?: task.dailyReminderRandomStartHour).coerceIn(0, 23)
      } else if (due != null) {
        cal.timeInMillis = due
        cal.get(Calendar.HOUR_OF_DAY)
      } else {
        9
      }
      map.getOrPut(hour) { mutableListOf() }.add(task)
    }
    map
  }

  val currentHour = remember(day, todayKey) {
    if (day == todayKey) {
      val cal = (REUSABLE_DAY_CALENDAR.get() ?: Calendar.getInstance()).apply {
        timeInMillis = System.currentTimeMillis()
      }
      cal.get(Calendar.HOUR_OF_DAY)
    } else null
  }

  val listState = key(day) {
    val firstScheduledHour = tasksByHour.keys.minOrNull() ?: currentHour ?: 8
    val initialIndex = (firstScheduledHour - 1).coerceIn(0, 18)
    rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
  }

  val dayHeaderText = remember(day, todayKey) {
    val fmt = FMT_DAY_HEADER_FULL.get() ?: SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
    val base = fmt.format(Date(day.toMillis()))
    if (day == todayKey) "Today · $base" else base
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
      Column {
        Text(
          text = dayHeaderText,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "${dayTasks.size} scheduled ${if (dayTasks.size == 1) "task" else "tasks"}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      OutlinedButton(
        onClick = { onAddTaskAtHour(9) },
        modifier = Modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Add task", maxLines = 1)
      }
    }

    if (dayLedgerEvents.isNotEmpty()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 4.dp),
      ) {
        dayLedgerEvents.forEach { evt ->
          LedgerCalendarEventRow(
            event = evt,
            defaultCurrencySymbol = defaultCurrencySymbol,
            onClick = { onOpenLedgerEntry(evt.entryId) },
          )
        }
      }
    }

    if (unscheduledTodayTasks.isNotEmpty()) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(10.dp)) {
          Text(
            text = "UNSCHEDULED BACKLOG (${unscheduledTodayTasks.size})",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
          ) {
            unscheduledTodayTasks.take(6).forEach { task ->
              CompactSchedulePill(
                task = task,
                showTime = false,
                onToggleComplete = { onToggleTaskComplete(task) },
                onClick = { onEditTask(task) },
              )
            }
          }
        }
      }
    }

    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
    ) {
      items(
        count = 24,
        key = { it },
        contentType = { hour -> if (tasksByHour[hour].isNullOrEmpty()) "empty_hour" else "filled_hour" },
      ) { hour ->
        val hourTasks = tasksByHour[hour].orEmpty()
        HourTimelineRow(
          hour = hour,
          isCurrentHour = currentHour == hour,
          tasks = hourTasks,
          aimsById = aimsById,
          onSlotClick = { onAddTaskAtHour(hour) },
          onToggleTaskComplete = onToggleTaskComplete,
          onToggleSubtask = onToggleSubtask,
          onAddSubtask = onAddSubtask,
          onMoveSubtask = onMoveSubtask,
          onEditSubtaskReminder = onEditSubtaskReminder,
          onEditTask = onEditTask,
          onDeleteTask = onDeleteTask,
        )
      }
    }
  }
}

@Composable
private fun HourTimelineRow(
  hour: Int,
  isCurrentHour: Boolean,
  tasks: List<TaskItem>,
  aimsById: Map<String, AimItem>,
  onSlotClick: () -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onAddSubtask: ((TaskItem, String) -> Unit)? = null,
  onMoveSubtask: ((TaskItem, Int, Int) -> Unit)? = null,
  onEditSubtaskReminder: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onEditTask: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
) {
  val hourLabel = remember(hour) {
    when {
      hour == 0 -> "12 AM"
      hour < 12 -> "$hour AM"
      hour == 12 -> "12 PM"
      else -> "${hour - 12} PM"
    }
  }

  Row(
    verticalAlignment = Alignment.Top,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clickable(onClick = onSlotClick)
      .padding(vertical = 4.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.End,
      modifier = Modifier
        .width(52.dp)
        .padding(top = 6.dp, end = 10.dp),
    ) {
      Text(
        text = hourLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
        color = if (isCurrentHour) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = if (isCurrentHour) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.End,
      )
      if (isCurrentHour) {
        Text(
          text = "NOW",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      HorizontalDivider(
        color = if (isCurrentHour) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
      )
      if (tasks.isEmpty()) {
        Box(
          contentAlignment = Alignment.CenterStart,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        ) {
          Text(
            text = "Tap to schedule at $hourLabel",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
          )
        }
      } else {
        Spacer(modifier = Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          tasks.forEach { task ->
            EditorialTaskCard(
              task = task,
              aimTitle = task.aimId?.let { aimsById[it]?.title },
              onToggleComplete = { onToggleTaskComplete(task) },
              onToggleSubtask = onToggleSubtask?.let { cb -> { subId -> cb(task, subId) } },
              onAddSubtask = onAddSubtask?.let { cb -> { title -> cb(task, title) } },
              onMoveSubtask = onMoveSubtask?.let { cb -> { from, to -> cb(task, from, to) } },
              onEditSubtaskReminder = onEditSubtaskReminder?.let { cb -> { sub -> cb(task, sub) } },
              onClick = { onEditTask(task) },
              onDelete = { onDeleteTask(task) },
            )
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
      }
    }
  }
}

@Composable
private fun MultiDayColumnsView(
  days: List<CalendarDayKey>,
  todayKey: CalendarDayKey,
  selectedDay: CalendarDayKey,
  tasksIndex: CalendarTasksIndex,
  ledgerEventsByDay: Map<String, List<LedgerCalendarEvent>> = emptyMap(),
  defaultCurrencySymbol: String = "",
  onOpenLedgerEntry: (String) -> Unit = {},
  onSelectDay: (CalendarDayKey) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onAddTaskForDay: (CalendarDayKey) -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 12.dp, vertical = 10.dp),
  ) {
    days.forEach { day ->
      val isToday = day == todayKey
      val isSelected = day == selectedDay
      val dayTasks = tasksIndex.tasksFor(day)
      val dowLabel = remember(day) {
        val fmt = FMT_DOW_SHORT.get() ?: SimpleDateFormat("EEE", Locale.getDefault())
        fmt.format(Date(day.toMillis()))
      }

      Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(
          width = if (isSelected) 1.5.dp else 1.dp,
          color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight(),
      ) {
        Column(modifier = Modifier.fillMaxSize()) {
          // Day Column Header
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onSelectDay(day) }
              .padding(top = 10.dp, bottom = 8.dp, start = 6.dp, end = 6.dp),
          ) {
            Text(
              text = dowLabel.uppercase(Locale.getDefault()),
              style = MaterialTheme.typography.labelSmall,
              color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                  when {
                    isToday -> MaterialTheme.colorScheme.primary
                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                    else -> Color.Transparent
                  },
                ),
            ) {
              Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = when {
                  isToday -> MaterialTheme.colorScheme.onPrimary
                  isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                  else -> MaterialTheme.colorScheme.onBackground
                },
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(6.dp),
          ) {
            val dayLedgerEvents = ledgerEventsByDay[day.toIsoKey()].orEmpty()
            if (dayTasks.isEmpty() && dayLedgerEvents.isEmpty()) {
              Text(
                text = "Clear",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 16.dp),
              )
            } else {
              dayLedgerEvents.forEach { evt ->
                key(evt.key) {
                  LedgerCalendarEventPill(
                    event = evt,
                    onClick = { onOpenLedgerEntry(evt.entryId) },
                  )
                }
              }
              dayTasks.forEach { task ->
                key(task.id) {
                  CompactSchedulePill(
                    task = task,
                    showTime = true,
                    onToggleComplete = { onToggleTaskComplete(task) },
                    onClick = { onEditTask(task) },
                  )
                }
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          TextButton(
            onClick = { onAddTaskForDay(day) },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add task", modifier = Modifier.size(16.dp))
            if (days.size <= 3) {
              Spacer(modifier = Modifier.width(2.dp))
              Text("Add", maxLines = 1)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OneWeekCalendarView(
  anchorDay: CalendarDayKey,
  selectedDay: CalendarDayKey,
  todayKey: CalendarDayKey,
  tasksIndex: CalendarTasksIndex,
  ledgerEventsByDay: Map<String, List<LedgerCalendarEvent>> = emptyMap(),
  blocksByDay: Map<String, List<TimeBlockItem>> = emptyMap(),
  journalsByDay: Map<String, List<JournalEntryItem>> = emptyMap(),
  defaultCurrencySymbol: String = "",
  onOpenLedgerEntry: (String) -> Unit = {},
  onOpenBlock: (TimeBlockItem) -> Unit = {},
  onOpenJournalEntry: (String) -> Unit = {},
  onQuickAddTaskForDay: ((String, Long) -> Unit)? = null,
  aimsById: Map<String, AimItem>,
  onSelectDay: (CalendarDayKey) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onAddSubtask: ((TaskItem, String) -> Unit)? = null,
  onMoveSubtask: ((TaskItem, Int, Int) -> Unit)? = null,
  onEditSubtaskReminder: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onEditTask: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onAddTaskForDay: (CalendarDayKey) -> Unit,
  onAddTaskAtHour: (CalendarDayKey, Int) -> Unit,
) {
  val weekDays = remember(anchorDay) { buildWeekDays(anchorDay) }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    if (maxWidth >= 680.dp) {
      MultiDayColumnsView(
        days = weekDays,
        todayKey = todayKey,
        selectedDay = selectedDay,
        tasksIndex = tasksIndex,
        ledgerEventsByDay = ledgerEventsByDay,
        defaultCurrencySymbol = defaultCurrencySymbol,
        onOpenLedgerEntry = onOpenLedgerEntry,
        onSelectDay = onSelectDay,
        onToggleTaskComplete = onToggleTaskComplete,
        onEditTask = onEditTask,
        onAddTaskForDay = onAddTaskForDay,
      )
    } else {
      Column(modifier = Modifier.fillMaxSize()) {
        // Week Strip
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          weekDays.forEachIndexed { idx, day ->
            CalendarGridDayCell(
              day = day,
              weekdayLabel = WEEKDAY_SHORT_LABELS[idx],
              isCurrentMonth = true,
              isToday = day == todayKey,
              isSelected = day == selectedDay,
              daySummary = tasksIndex.byDay[day],
              hasLedgerEvents = !ledgerEventsByDay[day.toIsoKey()].isNullOrEmpty(),
              onClick = { onSelectDay(day) },
              modifier = Modifier.weight(1f),
            )
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SelectedDayAgendaPane(
          selectedDay = selectedDay,
          todayKey = todayKey,
          dayTasks = tasksIndex.tasksFor(selectedDay),
          dayLedgerEvents = ledgerEventsByDay[selectedDay.toIsoKey()].orEmpty(),
          dayBlocks = blocksByDay[selectedDay.toIsoKey()].orEmpty(),
          dayJournals = journalsByDay[selectedDay.toIsoKey()].orEmpty(),
          defaultCurrencySymbol = defaultCurrencySymbol,
          onOpenLedgerEntry = onOpenLedgerEntry,
          onOpenBlock = onOpenBlock,
          onOpenJournalEntry = onOpenJournalEntry,
          onQuickAddTaskForDay = onQuickAddTaskForDay,
          aimsById = aimsById,
          onToggleTaskComplete = onToggleTaskComplete,
          onToggleSubtask = onToggleSubtask,
          onAddSubtask = onAddSubtask,
          onMoveSubtask = onMoveSubtask,
          onEditSubtaskReminder = onEditSubtaskReminder,
          onEditTask = onEditTask,
          onDeleteTask = onDeleteTask,
          onAddTask = { onAddTaskAtHour(selectedDay, 9) },
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        )
      }
    }
  }
}

@Composable
private fun TwoWeeksOrMonthGridView(
  isTwoWeeks: Boolean,
  anchorDay: CalendarDayKey,
  selectedDay: CalendarDayKey,
  todayKey: CalendarDayKey,
  tasksIndex: CalendarTasksIndex,
  ledgerEventsByDay: Map<String, List<LedgerCalendarEvent>> = emptyMap(),
  blocksByDay: Map<String, List<TimeBlockItem>> = emptyMap(),
  journalsByDay: Map<String, List<JournalEntryItem>> = emptyMap(),
  defaultCurrencySymbol: String = "",
  onOpenLedgerEntry: (String) -> Unit = {},
  onOpenBlock: (TimeBlockItem) -> Unit = {},
  onOpenJournalEntry: (String) -> Unit = {},
  onQuickAddTaskForDay: ((String, Long) -> Unit)? = null,
  aimsById: Map<String, AimItem>,
  onSelectDay: (CalendarDayKey) -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onAddSubtask: ((TaskItem, String) -> Unit)? = null,
  onMoveSubtask: ((TaskItem, Int, Int) -> Unit)? = null,
  onEditSubtaskReminder: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onEditTask: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onAddTaskForDay: (CalendarDayKey) -> Unit,
) {
  val gridDays = remember(isTwoWeeks, anchorDay) {
    if (isTwoWeeks) {
      val firstWeek = buildWeekDays(anchorDay)
      val firstDay = firstWeek.first()
      (0 until 14).map { firstDay.shiftDays(it) }
    } else {
      buildMonthGridDays(anchorDay.year, anchorDay.month)
    }
  }
  val rows = remember(gridDays) { gridDays.chunked(7) }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val sideBySide = maxWidth >= 840.dp

    if (sideBySide) {
      Row(modifier = Modifier.fillMaxSize()) {
        Column(
          modifier = Modifier
            .weight(1.15f)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          CalendarWeekdayHeaderRow()
          Spacer(modifier = Modifier.height(6.dp))
          CalendarRowsBlock(
            rows = rows,
            currentMonth = if (isTwoWeeks) null else anchorDay.month,
            todayKey = todayKey,
            selectedDay = selectedDay,
            tasksIndex = tasksIndex,
            ledgerEventsByDay = ledgerEventsByDay,
            onSelectDay = onSelectDay,
          )
        }

        Surface(
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.large,
          modifier = Modifier
            .weight(0.85f)
            .fillMaxHeight()
            .padding(top = 12.dp, end = 16.dp, bottom = 16.dp),
        ) {
          SelectedDayAgendaPane(
            selectedDay = selectedDay,
            todayKey = todayKey,
            dayTasks = tasksIndex.tasksFor(selectedDay),
            dayLedgerEvents = ledgerEventsByDay[selectedDay.toIsoKey()].orEmpty(),
            dayBlocks = blocksByDay[selectedDay.toIsoKey()].orEmpty(),
            dayJournals = journalsByDay[selectedDay.toIsoKey()].orEmpty(),
            defaultCurrencySymbol = defaultCurrencySymbol,
            onOpenLedgerEntry = onOpenLedgerEntry,
            onOpenBlock = onOpenBlock,
            onOpenJournalEntry = onOpenJournalEntry,
            onQuickAddTaskForDay = onQuickAddTaskForDay,
            aimsById = aimsById,
            onToggleTaskComplete = onToggleTaskComplete,
            onToggleSubtask = onToggleSubtask,
            onAddSubtask = onAddSubtask,
            onMoveSubtask = onMoveSubtask,
            onEditSubtaskReminder = onEditSubtaskReminder,
            onEditTask = onEditTask,
            onDeleteTask = onDeleteTask,
            onAddTask = { onAddTaskForDay(selectedDay) },
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    } else {
      Column(modifier = Modifier.fillMaxSize()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          CalendarWeekdayHeaderRow()
          Spacer(modifier = Modifier.height(4.dp))
          CalendarRowsBlock(
            rows = rows,
            currentMonth = if (isTwoWeeks) null else anchorDay.month,
            todayKey = todayKey,
            selectedDay = selectedDay,
            tasksIndex = tasksIndex,
            ledgerEventsByDay = ledgerEventsByDay,
            onSelectDay = onSelectDay,
          )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SelectedDayAgendaPane(
          selectedDay = selectedDay,
          todayKey = todayKey,
          dayTasks = tasksIndex.tasksFor(selectedDay),
          dayLedgerEvents = ledgerEventsByDay[selectedDay.toIsoKey()].orEmpty(),
          dayBlocks = blocksByDay[selectedDay.toIsoKey()].orEmpty(),
          dayJournals = journalsByDay[selectedDay.toIsoKey()].orEmpty(),
          defaultCurrencySymbol = defaultCurrencySymbol,
          onOpenLedgerEntry = onOpenLedgerEntry,
          onOpenBlock = onOpenBlock,
          onOpenJournalEntry = onOpenJournalEntry,
          onQuickAddTaskForDay = onQuickAddTaskForDay,
          aimsById = aimsById,
          onToggleTaskComplete = onToggleTaskComplete,
          onToggleSubtask = onToggleSubtask,
          onAddSubtask = onAddSubtask,
          onMoveSubtask = onMoveSubtask,
          onEditSubtaskReminder = onEditSubtaskReminder,
          onEditTask = onEditTask,
          onDeleteTask = onDeleteTask,
          onAddTask = { onAddTaskForDay(selectedDay) },
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        )
      }
    }
  }
}

@Composable
private fun CalendarWeekdayHeaderRow() {
  Row(modifier = Modifier.fillMaxWidth()) {
    WEEKDAY_SHORT_LABELS.forEach { dayName ->
      Text(
        text = dayName,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun CalendarRowsBlock(
  rows: List<List<CalendarDayKey>>,
  currentMonth: Int?,
  todayKey: CalendarDayKey,
  selectedDay: CalendarDayKey,
  tasksIndex: CalendarTasksIndex,
  ledgerEventsByDay: Map<String, List<LedgerCalendarEvent>> = emptyMap(),
  onSelectDay: (CalendarDayKey) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    rows.forEach { week ->
      Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        week.forEach { day ->
          CalendarGridDayCell(
            day = day,
            weekdayLabel = null,
            isCurrentMonth = currentMonth == null || day.month == currentMonth,
            isToday = day == todayKey,
            isSelected = day == selectedDay,
            daySummary = tasksIndex.byDay[day],
            hasLedgerEvents = !ledgerEventsByDay[day.toIsoKey()].isNullOrEmpty(),
            onClick = { onSelectDay(day) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun CalendarGridDayCell(
  day: CalendarDayKey,
  weekdayLabel: String?,
  isCurrentMonth: Boolean,
  isToday: Boolean,
  isSelected: Boolean,
  daySummary: CalendarDaySummary?,
  hasLedgerEvents: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bg = when {
    isSelected -> MaterialTheme.colorScheme.primary
    isToday -> MaterialTheme.colorScheme.primaryContainer
    else -> Color.Transparent
  }
  val textColor = when {
    isSelected -> MaterialTheme.colorScheme.onPrimary
    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
    isCurrentMonth -> MaterialTheme.colorScheme.onBackground
    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
  }
  val dayTasks = daySummary?.tasks.orEmpty()

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier
      .heightIn(min = 48.dp)
      .background(bg, MaterialTheme.shapes.small)
      .then(
        if (isToday && !isSelected) {
          Modifier.border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
        } else {
          Modifier
        },
      )
      .clickable(onClick = onClick)
      .padding(vertical = 4.dp),
  ) {
    if (weekdayLabel != null) {
      Text(
        text = weekdayLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Text(
      text = day.dayOfMonth.toString(),
      style = MaterialTheme.typography.labelLarge.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
      ),
      color = textColor,
      maxLines = 1,
    )

    Spacer(modifier = Modifier.height(3.dp))

    if (dayTasks.isNotEmpty() || hasLedgerEvents) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        dayTasks.take(if (hasLedgerEvents) 2 else 3).forEach { task ->
          val dotColor = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
          } else if (task.completed) {
            MaterialTheme.colorScheme.outline
          } else {
            priorityAccentColor(task.priorityTier)
          }
          Box(
            modifier = Modifier
              .size(5.dp)
              .background(dotColor, CircleShape),
          )
        }
        if (hasLedgerEvents) {
          Box(
            modifier = Modifier
              .size(5.dp)
              .background(
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.tertiary,
                shape = CircleShape,
              ),
          )
        }
      }
    } else {
      Spacer(modifier = Modifier.height(5.dp))
    }
  }
}

@Composable
private fun SelectedDayAgendaPane(
  selectedDay: CalendarDayKey,
  todayKey: CalendarDayKey,
  dayTasks: List<TaskItem>,
  dayLedgerEvents: List<LedgerCalendarEvent> = emptyList(),
  dayBlocks: List<TimeBlockItem> = emptyList(),
  dayJournals: List<JournalEntryItem> = emptyList(),
  defaultCurrencySymbol: String = "",
  onOpenLedgerEntry: (String) -> Unit = {},
  onOpenBlock: (TimeBlockItem) -> Unit = {},
  onOpenJournalEntry: (String) -> Unit = {},
  onQuickAddTaskForDay: ((String, Long) -> Unit)? = null,
  aimsById: Map<String, AimItem>,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onToggleSubtask: ((TaskItem, String) -> Unit)? = null,
  onAddSubtask: ((TaskItem, String) -> Unit)? = null,
  onMoveSubtask: ((TaskItem, Int, Int) -> Unit)? = null,
  onEditSubtaskReminder: ((TaskItem, SubtaskItem) -> Unit)? = null,
  onEditTask: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onAddTask: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var quickAddText by remember(selectedDay) { mutableStateOf("") }
  val headerTitle = remember(selectedDay, todayKey) {
    val fmt = FMT_DAY_HEADER_FULL.get() ?: SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
    val base = fmt.format(Date(selectedDay.toMillis()))
    if (selectedDay == todayKey) "Today · $base" else base
  }
  val hasAnyItems = dayTasks.isNotEmpty() || dayLedgerEvents.isNotEmpty() || dayBlocks.isNotEmpty() || dayJournals.isNotEmpty()

  Column(modifier = modifier) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = headerTitle,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val summaryParts = buildList {
          if (dayTasks.isNotEmpty()) add("${dayTasks.size} tasks")
          if (dayBlocks.isNotEmpty()) add("${dayBlocks.size} blocks")
          if (dayJournals.isNotEmpty()) add("${dayJournals.size} notes")
          if (dayLedgerEvents.isNotEmpty()) add("${dayLedgerEvents.size} ledger")
        }
        Text(
          text = if (summaryParts.isEmpty()) "No items scheduled" else summaryParts.joinToString(" · "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Button(
        onClick = onAddTask,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("calendar_day_add_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Schedule", maxLines = 1)
      }
    }

    if (onQuickAddTaskForDay != null) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 4.dp),
      ) {
        OutlinedTextField(
          value = quickAddText,
          onValueChange = { quickAddText = it },
          placeholder = { Text("Quick add task for this day…") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(
            onDone = {
              val clean = quickAddText.trim()
              if (clean.isNotEmpty()) {
                onQuickAddTaskForDay(clean, selectedDay.toMillis(hour = 9, minute = 0))
                quickAddText = ""
              }
            },
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("calendar_quick_add_input"),
        )
        OutlinedButton(
          onClick = {
            val clean = quickAddText.trim()
            if (clean.isNotEmpty()) {
              onQuickAddTaskForDay(clean, selectedDay.toMillis(hour = 9, minute = 0))
              quickAddText = ""
            }
          },
          enabled = quickAddText.isNotBlank(),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("calendar_quick_add_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Add task", modifier = Modifier.size(18.dp))
        }
      }
    }

    if (!hasAnyItems) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .verticalScroll(rememberScrollState()),
      ) {
        EditorialEmptyState(
          title = "Free day ahead",
          subtitle = "Schedule a task with a priority tier and reminder for this date.",
          actionLabel = "Add task",
          onAction = onAddTask,
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
      ) {
        items(
          items = dayBlocks,
          key = { "blk_${it.id}" },
          contentType = { "time_block" },
        ) { block ->
          Surface(
            onClick = { onOpenBlock(block) },
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("calendar_block_${block.id}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Icon(Icons.Outlined.ViewDay, contentDescription = null, modifier = Modifier.size(18.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = block.title,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${TimeBlockFormatters.formatRange(block.startMinuteOfDay, block.durationMinutes)} · ${block.category}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
              }
            }
          }
        }
        items(
          items = dayJournals,
          key = { "jrn_${it.id}" },
          contentType = { "journal_entry" },
        ) { entry ->
          Surface(
            onClick = { onOpenJournalEntry(entry.id) },
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("calendar_journal_${entry.id}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = entry.title,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = listOfNotNull(
                    entry.resolvedMoodLabel,
                    entry.progressPercent?.let { "$it% progress" },
                  ).joinToString(" · "),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
              }
            }
          }
        }
        items(
          items = dayLedgerEvents,
          key = { it.key },
          contentType = { "ledger_event" },
        ) { evt ->
          LedgerCalendarEventRow(
            event = evt,
            defaultCurrencySymbol = defaultCurrencySymbol,
            onClick = { onOpenLedgerEntry(evt.entryId) },
            modifier = Modifier.animateItem(),
          )
        }
        items(
          items = dayTasks,
          key = { it.id },
          contentType = { "task_card" },
        ) { task ->
          EditorialTaskCard(
            task = task,
            aimTitle = task.aimId?.let { aimsById[it]?.title },
            onToggleComplete = { onToggleTaskComplete(task) },
            onToggleSubtask = onToggleSubtask?.let { cb -> { subId -> cb(task, subId) } },
            onAddSubtask = onAddSubtask?.let { cb -> { title -> cb(task, title) } },
            onMoveSubtask = onMoveSubtask?.let { cb -> { from, to -> cb(task, from, to) } },
            onEditSubtaskReminder = onEditSubtaskReminder?.let { cb -> { sub -> cb(task, sub) } },
            onClick = { onEditTask(task) },
            onDelete = { onDeleteTask(task) },
            modifier = Modifier.animateItem(),
          )
        }
      }
    }
  }
}

private fun CalendarDayKey.toIsoKey(): String =
  TimeBlockFormatters.dayKeyFor(year, month, dayOfMonth)

@Composable
private fun LedgerCalendarEventRow(
  event: LedgerCalendarEvent,
  defaultCurrencySymbol: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDue = event.kind == LedgerCalendarEventKind.DUE
  val containerColor = if (isDue) {
    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerLow
  }
  val contentColor = if (isDue) {
    MaterialTheme.colorScheme.onTertiaryContainer
  } else {
    MaterialTheme.colorScheme.onSurface
  }
  val amountText = if (event.entry.kind == LedgerItemKind.MONEY && event.entry.principalAmount > 0.0) {
    val sym = LedgerMathCalculator.resolveCurrencySymbol(event.entry.currencySymbol, defaultCurrencySymbol)
    LedgerMathCalculator.formatAmount(event.entry.principalAmount, sym)
  } else null

  Surface(
    onClick = onClick,
    color = containerColor,
    contentColor = contentColor,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = if (isDue) 0.5f else 0.25f)),
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .testTag("calendar_ledger_event_${event.key}"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.AccountBalanceWallet,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.size(18.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = event.entry.title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = buildString {
            append(event.label)
            if (event.entry.counterparty.isNotBlank()) {
              append(" · ")
              append(event.entry.counterparty)
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = contentColor.copy(alpha = 0.8f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (amountText != null) {
        Text(
          text = amountText,
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun LedgerCalendarEventPill(
  event: LedgerCalendarEvent,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .testTag("calendar_ledger_pill_${event.key}"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.AccountBalanceWallet,
        contentDescription = null,
        modifier = Modifier.size(13.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = event.entry.title,
          style = MaterialTheme.typography.labelMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = event.label,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun CompactSchedulePill(
  task: TaskItem,
  showTime: Boolean,
  onToggleComplete: () -> Unit,
  onClick: () -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val accent = priorityAccentColor(task.priorityTier)
  val timeText = remember(task.dueAtMillis, showTime) {
    if (!showTime || task.dueAtMillis == null) null
    else {
      val fmt = FMT_TIME.get() ?: SimpleDateFormat("h:mm a", Locale.getDefault())
      fmt.format(Date(task.dueAtMillis))
    }
  }

  Surface(
    onClick = onClick,
    color = if (task.completed) {
      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    } else {
      MaterialTheme.colorScheme.surface
    },
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = if (task.completed) 0.25f else 0.55f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(24.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(if (task.completed) MaterialTheme.colorScheme.primary else Color.Transparent)
          .border(
            1.5.dp,
            if (task.completed) MaterialTheme.colorScheme.primary else accent,
            RoundedCornerShape(6.dp),
          )
          .clickable(role = Role.Checkbox) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onToggleComplete()
          },
      ) {
        if (task.completed) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = "Completed",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(13.dp),
          )
        }
      }

      Spacer(modifier = Modifier.width(6.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = task.title,
          style = MaterialTheme.typography.labelMedium.copy(
            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
          ),
          color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (task.hasSubtasks) {
          Spacer(modifier = Modifier.height(4.dp))
          val pillFraction = task.subtaskProgress.coerceIn(0f, 1f)
          val pillDoneAll = task.completedSubtaskCount >= task.subtasks.size
          val pillFill = if (pillDoneAll) {
            MaterialTheme.colorScheme.secondary
          } else {
            MaterialTheme.colorScheme.primary
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("calendar_pill_progress_${task.id}"),
          ) {
            Box(
              modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
              if (pillFraction > 0.01f) {
                Box(
                  modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(pillFraction)
                    .clip(RoundedCornerShape(50))
                    .background(pillFill),
                )
              }
            }
            Text(
              text = "${task.completedSubtaskCount}/${task.subtasks.size} · ${task.subtaskProgressPercent}%",
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
              ),
              color = if (pillDoneAll) {
                MaterialTheme.colorScheme.secondary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
              maxLines = 1,
              softWrap = false,
            )
          }
        }
        if (timeText != null) {
          Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 10.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        } else if (showTime && task.dailyReminderRandomEnabled) {
          Text(
            text = "Rand ${task.dailyReminderRandomCount}×",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 10.sp,
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
          )
        }
      }
    }
  }
}

internal fun buildCalendarTasksIndex(
  allTasks: List<TaskItem>,
  todayKey: CalendarDayKey,
  includeDailyFuture: Boolean = false,
): CalendarTasksIndex {
  val grouped = HashMap<CalendarDayKey, MutableList<TaskItem>>()
  val cal = Calendar.getInstance()
  val dailyHorizonKey = todayKey.shiftDays(60)
  val repeatHorizonKey = todayKey.shiftDays(14)

  allTasks.forEach { task ->
    val due = task.dueAtMillis
    val deadlineKey = due?.let { dayKeyFromMillis(it, cal) }
    if (deadlineKey != null) {
      val list = grouped.getOrPut(deadlineKey) { mutableListOf() }
      if (list.none { it.id == task.id }) list.add(task)
    }

    if (task.isGeneral) {
      // Always include today and any day with recorded progress/notes.
      val todayList = grouped.getOrPut(todayKey) { mutableListOf() }
      if (todayList.none { it.id == task.id }) todayList.add(task)

      task.dailyLogs.forEach { log ->
        if (log.completed || log.note.isNotBlank()) {
          val parsed = TimeBlockFormatters.parseDayKey(log.dayKey)
          if (parsed != null) {
            val logKey = CalendarDayKey(parsed.first, parsed.second, parsed.third)
            val list = grouped.getOrPut(logKey) { mutableListOf() }
            if (list.none { it.id == task.id }) list.add(task)
          }
        }
      }

      if (includeDailyFuture) {
        var cursor = todayKey.shiftDays(1)
        var guard = 0
        while (guard < 60) {
          val list = grouped.getOrPut(cursor) { mutableListOf() }
          if (list.none { it.id == task.id }) list.add(task)
          if (cursor == dailyHorizonKey) break
          cursor = cursor.shiftDays(1)
          guard++
        }
      }
    } else if ((task.dailyReminderEnabled || task.dailyReminderRandomEnabled) && !task.completed) {
      val endKey = when {
        deadlineKey != null && deadlineKey < todayKey -> null
        deadlineKey != null && deadlineKey < repeatHorizonKey -> deadlineKey
        else -> repeatHorizonKey
      }

      if (endKey != null) {
        var cursor = todayKey
        var guard = 0
        while (guard <= 14) {
          val list = grouped.getOrPut(cursor) { mutableListOf() }
          if (list.none { it.id == task.id }) list.add(task)
          if (cursor == endKey) break
          cursor = cursor.shiftDays(1)
          guard++
        }
      }
    }
  }

  val summaries = HashMap<CalendarDayKey, CalendarDaySummary>(grouped.size)
  grouped.forEach { (key, list) ->
    val sorted = TaskMetricsCalculator.sortTasks(list)
    val dayKeyStr = com.example.data.model.TimeBlockFormatters.dayKeyFor(key.year, key.month, key.dayOfMonth)
    var activeCount = 0
    var highestPriority: TaskPriority? = null
    sorted.forEach { item ->
      if (!TaskMetricsCalculator.isTaskCompletedForDay(item, dayKeyStr)) {
        activeCount++
        val itemPriority = TaskMetricsCalculator.resolveEffectiveTaskPriority(item)
        val currentHighest = highestPriority
        if (currentHighest == null || itemPriority.sortRank < currentHighest.sortRank) {
          highestPriority = itemPriority
        }
      }
    }
    summaries[key] = CalendarDaySummary(
      tasks = sorted,
      activeCount = activeCount,
      highestActivePriority = highestPriority,
    )
  }
  return CalendarTasksIndex(byDay = summaries)
}

private fun buildWeekDays(anchor: CalendarDayKey): List<CalendarDayKey> {
  val offsetToSunday = anchor.weekdaySundayFirst()
  val sunday = anchor.shiftDays(-offsetToSunday)
  return (0 until 7).map { sunday.shiftDays(it) }
}

private fun buildMonthGridDays(year: Int, month: Int): List<CalendarDayKey> {
  val firstMonthDay = CalendarDayKey(year, month, 1)
  val leadingBlanks = firstMonthDay.weekdaySundayFirst()
  val daysInMonth = CalendarDayKey.daysInMonth(year, month)
  val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
  val gridStart = firstMonthDay.shiftDays(-leadingBlanks)
  return (0 until totalCells).map { gridStart.shiftDays(it) }
}

private fun formatPeriodTitle(range: CalendarRange, anchor: CalendarDayKey): String {
  val monthYearFmt = FMT_MONTH_YEAR.get() ?: SimpleDateFormat("MMMM yyyy", Locale.getDefault())
  val shortDateFmt = FMT_SHORT_DATE.get() ?: SimpleDateFormat("MMM d", Locale.getDefault())
  val shortMonthFmt = FMT_SHORT_MONTH.get() ?: SimpleDateFormat("MMM", Locale.getDefault())
  val shortMonthYearFmt = FMT_SHORT_MONTH_YEAR.get() ?: SimpleDateFormat("MMM yyyy", Locale.getDefault())
  val dayHeaderFmt = FMT_DAY_HEADER_SHORT.get() ?: SimpleDateFormat("EEE, MMM d", Locale.getDefault())

  return when (range) {
    CalendarRange.ONE_DAY -> dayHeaderFmt.format(Date(anchor.toMillis()))
    CalendarRange.THREE_DAYS -> {
      val end = anchor.shiftDays(2)
      "${shortDateFmt.format(Date(anchor.toMillis()))} – ${shortDateFmt.format(Date(end.toMillis()))}"
    }
    CalendarRange.ONE_WEEK -> {
      val week = buildWeekDays(anchor)
      "${shortDateFmt.format(Date(week.first().toMillis()))} – ${shortDateFmt.format(Date(week.last().toMillis()))}"
    }
    CalendarRange.TWO_WEEKS -> {
      val start = buildWeekDays(anchor).first()
      val end = start.shiftDays(13)
      "${shortDateFmt.format(Date(start.toMillis()))} – ${shortDateFmt.format(Date(end.toMillis()))}"
    }
    CalendarRange.ONE_MONTH -> monthYearFmt.format(Date(anchor.toMillis()))
    CalendarRange.THREE_MONTHS -> {
      val end = anchor.shiftMonths(2)
      "${shortMonthFmt.format(Date(anchor.toMillis()))} – ${shortMonthYearFmt.format(Date(end.toMillis()))}"
    }
    CalendarRange.SIX_MONTHS -> {
      val end = anchor.shiftMonths(5)
      "${shortMonthFmt.format(Date(anchor.toMillis()))} – ${shortMonthYearFmt.format(Date(end.toMillis()))}"
    }
    CalendarRange.ONE_YEAR -> anchor.year.toString()
  }
}
