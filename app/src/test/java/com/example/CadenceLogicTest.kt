package com.example

import com.example.data.model.TaskFilterScope
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.IntervalNotificationMode
import com.example.notifications.ReminderScheduler
import com.example.ui.screens.CalendarDayKey
import com.example.viewmodel.TaskMetricsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class CadenceLogicTest {

  @Test
  fun calendarDayKey_matchesGregorianCalendarAcrossLeapYearsAndRollovers() {
    val utc = TimeZone.getTimeZone("UTC")
    val cal = Calendar.getInstance(utc).apply {
      set(1999, Calendar.DECEMBER, 28, 0, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val anchor = CalendarDayKey(1999, Calendar.DECEMBER, 28)

    // Verify 2000 leap year (divisible by 400), 2024 leap year, 2100 non-leap year, and daily steps
    for (delta in -400..800) {
      val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, delta) }
      val expectedYear = c.get(Calendar.YEAR)
      val expectedMonth = c.get(Calendar.MONTH)
      val expectedDay = c.get(Calendar.DAY_OF_MONTH)
      val expectedDowMonFirst = when (c.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        Calendar.SUNDAY -> 6
        else -> error("Invalid day of week")
      }

      val actual = anchor.shiftDays(delta)
      assertEquals("Year mismatch at delta=$delta", expectedYear, actual.year)
      assertEquals("Month mismatch at delta=$delta", expectedMonth, actual.month)
      assertEquals("Day mismatch at delta=$delta", expectedDay, actual.dayOfMonth)
      assertEquals("Weekday mismatch at delta=$delta", expectedDowMonFirst, actual.weekdayMondayFirst())
      assertEquals("Round-trip epochDay mismatch", actual, CalendarDayKey.fromEpochDay(actual.epochDay()))
    }

    assertEquals(29, CalendarDayKey.daysInMonth(2000, Calendar.FEBRUARY))
    assertEquals(29, CalendarDayKey.daysInMonth(2024, Calendar.FEBRUARY))
    assertEquals(28, CalendarDayKey.daysInMonth(2100, Calendar.FEBRUARY))
    assertEquals(30, CalendarDayKey.daysInMonth(2025, Calendar.APRIL))
  }

  @Test
  fun calendarDayKey_shiftMonthsClampsEndOfMonth() {
    val jan31 = CalendarDayKey(2024, Calendar.JANUARY, 31)
    assertEquals(CalendarDayKey(2024, Calendar.FEBRUARY, 29), jan31.shiftMonths(1))
    assertEquals(CalendarDayKey(2025, Calendar.FEBRUARY, 28), jan31.shiftMonths(13))
    assertEquals(CalendarDayKey(2023, Calendar.DECEMBER, 31), jan31.shiftMonths(-1))
  }

  @Test
  fun reminderScheduler_requestCodesNeverCollideBetweenDeadlineAndDaily() {
    val sampleIds = listOf("", "a", "task-123", "guest_abc_999", "0", "Aa", "BB", "very_long_firestore_doc_id_xyz")
    sampleIds.forEach { id ->
      val deadlineCode = ReminderScheduler.taskRequestCode(id)
      val dailyCode = ReminderScheduler.dailyTaskRequestCode(id)
      assertNotEquals("Collision for taskId=$id", deadlineCode, dailyCode)
      assertTrue("Deadline code must stay outside daily namespace", deadlineCode in 10_000 until 0x40000000)
      assertTrue("Daily code must stay inside 0x40000000 namespace", (dailyCode and 0x40000000) == 0x40000000)
    }
  }

  @Test
  fun reminderScheduler_computeNextIntervalTriggerMillisRespectsModesAndQuietHours() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 5, 14, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val afternoonMillis = cal.timeInMillis

    val specifiedPrefs = AppPreferences(
      intervalNotificationsEnabled = true,
      intervalNotificationMode = IntervalNotificationMode.SPECIFIED,
      specifiedIntervalMinutes = 45,
      intervalPauseOvernight = false,
    )
    assertEquals(
      afternoonMillis + 45 * 60_000L,
      ReminderScheduler.computeNextIntervalTriggerMillis(specifiedPrefs, afternoonMillis),
    )

    val randomPrefs = AppPreferences(
      intervalNotificationsEnabled = true,
      intervalNotificationMode = IntervalNotificationMode.RANDOM,
      randomMinIntervalMinutes = 20,
      randomMaxIntervalMinutes = 40,
      intervalPauseOvernight = false,
    )
    repeat(20) {
      val trigger = ReminderScheduler.computeNextIntervalTriggerMillis(randomPrefs, afternoonMillis)
      assertTrue(trigger in (afternoonMillis + 20 * 60_000L)..(afternoonMillis + 40 * 60_000L))
    }

    val lateNightMillis = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 5, 22, 30, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val overnightPausedPrefs = specifiedPrefs.copy(intervalPauseOvernight = true, specifiedIntervalMinutes = 30)
    val morningTrigger = ReminderScheduler.computeNextIntervalTriggerMillis(overnightPausedPrefs, lateNightMillis)
    val morningCal = Calendar.getInstance().apply { timeInMillis = morningTrigger }
    assertEquals(6, morningCal.get(Calendar.DAY_OF_MONTH))
    assertEquals(8, morningCal.get(Calendar.HOUR_OF_DAY))
    assertEquals(0, morningCal.get(Calendar.MINUTE))
  }

  @Test
  fun taskMetricsCalculator_computesDashboardMetricsAndFiltersProperly() {
    val baseCal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 5, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val now = baseCal.timeInMillis
    val twoHoursAgo = now - 2 * 3_600_000L
    val twoHoursLater = now + 2 * 3_600_000L
    val tomorrow = now + 24 * 3_600_000L

    val tasks = listOf(
      TaskItem(
        id = "overdue-high",
        title = "Overdue Report",
        priority = TaskPriority.HIGH.name,
        category = "Work",
        dueAtMillis = twoHoursAgo,
        completed = false,
      ),
      TaskItem(
        id = "today-med",
        title = "Afternoon Review",
        priority = TaskPriority.MEDIUM.name,
        category = "Work",
        dueAtMillis = twoHoursLater,
        completed = false,
      ),
      TaskItem(
        id = "upcoming-low",
        title = "Plan Weekend",
        priority = TaskPriority.LOW.name,
        category = "Personal",
        dueAtMillis = tomorrow,
        completed = false,
      ),
      TaskItem(
        id = "done-today",
        title = "Morning Run",
        priority = TaskPriority.MEDIUM.name,
        category = "Health",
        dueAtMillis = twoHoursAgo,
        completed = true,
        completedAtMillis = now - 30 * 60_000L,
      ),
    )

    val metrics = TaskMetricsCalculator.computeDashboardMetrics(tasks, now)
    assertEquals(3, metrics.activeTotal)
    assertEquals(1, metrics.completedTotal)
    assertEquals(1, metrics.overdueCount)
    assertEquals(1, metrics.highPriorityActive)
    assertEquals(1, metrics.mediumPriorityActive)
    assertEquals(1, metrics.lowPriorityActive)
    assertEquals(7, metrics.weeklySeries.size)
    assertEquals(1, metrics.weeklySeries.last().completedCount)
    assertEquals("overdue-high", metrics.focusTasks.first().id)

    val overdueFiltered = TaskMetricsCalculator.filterAndSortTasks(
      tasks = tasks,
      scope = TaskFilterScope.OVERDUE,
      selectedPriority = null,
      selectedCategory = null,
      searchQuery = "",
      nowMillis = now,
    )
    assertEquals(listOf("overdue-high"), overdueFiltered.map { it.id })

    val workSearch = TaskMetricsCalculator.filterAndSortTasks(
      tasks = tasks,
      scope = TaskFilterScope.ALL,
      selectedPriority = null,
      selectedCategory = "Work",
      searchQuery = "review",
      nowMillis = now,
    )
    assertEquals(listOf("today-med"), workSearch.map { it.id })

    val counts = TaskMetricsCalculator.computeScopeCounts(tasks, now)
    assertEquals(1, counts[TaskFilterScope.TODAY])
    assertEquals(1, counts[TaskFilterScope.UPCOMING])
    assertEquals(1, counts[TaskFilterScope.OVERDUE])
    assertEquals(4, counts[TaskFilterScope.ALL])
    assertEquals(1, counts[TaskFilterScope.COMPLETED])
  }

  @Test
  fun timeBlockFormatters_formatsAndParsesAccurately() {
    val previousLocale = java.util.Locale.getDefault()
    try {
      java.util.Locale.setDefault(java.util.Locale.US)
      val key = com.example.data.model.TimeBlockFormatters.dayKeyFor(2026, Calendar.DECEMBER, 5)
      assertEquals("2026-12-05", key)
      assertEquals(
        Triple(2026, Calendar.DECEMBER, 5),
        com.example.data.model.TimeBlockFormatters.parseDayKey(key),
      )
      assertEquals(
        "2026-12-06",
        com.example.data.model.TimeBlockFormatters.shiftDayKey(key, 1),
      )
      assertEquals(
        "2026-11-30",
        com.example.data.model.TimeBlockFormatters.shiftDayKey(key, -5),
      )
      assertEquals(null, com.example.data.model.TimeBlockFormatters.parseDayKey("bad"))

      assertEquals("12:00 AM", com.example.data.model.TimeBlockFormatters.formatMinuteOfDay(0))
      assertEquals("9:00 AM", com.example.data.model.TimeBlockFormatters.formatMinuteOfDay(540))
      assertEquals("12:00 PM", com.example.data.model.TimeBlockFormatters.formatMinuteOfDay(720))
      assertEquals("11:55 PM", com.example.data.model.TimeBlockFormatters.formatMinuteOfDay(1435))
      assertEquals("9:00 AM – 10:00 AM", com.example.data.model.TimeBlockFormatters.formatRange(540, 60))
      assertEquals("11:00 PM – 12:00 AM (+1d)", com.example.data.model.TimeBlockFormatters.formatRange(23 * 60, 60))
    } finally {
      java.util.Locale.setDefault(previousLocale)
    }
  }

  @Test
  fun journalMetricsCalculator_computesStreaksAndFiltersProperly() {
    val entries = listOf(
      com.example.data.model.JournalEntryItem(
        id = "j-today",
        dayKey = "2026-12-05",
        title = "Clear evening",
        content = "Deep focus and quiet walk",
        mood = com.example.data.model.JournalMood.CALM.name,
        energyLevel = 4,
        gratitude = "Warm tea",
        tags = listOf("Focus", "Evening"),
        pinned = false,
      ),
      com.example.data.model.JournalEntryItem(
        id = "j-yesterday",
        dayKey = "2026-12-04",
        title = "Shipped milestone",
        content = "Smooth launch day",
        mood = com.example.data.model.JournalMood.RADIANT.name,
        energyLevel = 5,
        tags = listOf("Wins"),
        pinned = true,
      ),
      com.example.data.model.JournalEntryItem(
        id = "j-older",
        dayKey = "2026-12-01",
        title = "Reset mindset",
        content = "Slow start but recovered",
        mood = com.example.data.model.JournalMood.TIRED.name,
        energyLevel = 2,
      ),
    )

    val metrics = com.example.data.model.JournalMetricsCalculator.computeMetrics(
      entries = entries,
      todayKey = "2026-12-05",
    )
    assertEquals(3, metrics.totalEntries)
    assertEquals(2, metrics.currentStreak)
    assertEquals(2, metrics.longestStreak)
    assertEquals(3, metrics.entriesThisWeek)
    assertEquals(true, metrics.hasTodayEntry)
    assertEquals(1, metrics.pinnedCount)
    assertEquals(1, metrics.moodCounts[com.example.data.model.JournalMood.RADIANT])

    val sortedAll = com.example.data.model.JournalMetricsCalculator.filterAndSortEntries(entries)
    assertEquals("j-yesterday", sortedAll.first().id)

    val searchCalm = com.example.data.model.JournalMetricsCalculator.filterAndSortEntries(
      entries = entries,
      selectedMood = com.example.data.model.JournalMood.CALM,
      searchQuery = "tea",
    )
    assertEquals(listOf("j-today"), searchCalm.map { it.id })
  }

  @Test
  fun timeBlockTimelineLayout_coversFourSlotsForTwoHourBlockOnThirtyMinuteGrid() {
    val slotMinutes = 30
    val dayStart = 360 // 6:00 AM
    val dayEnd = 1320 // 10:00 PM
    val slotStarts = generateSequence(dayStart) { it + slotMinutes }
      .takeWhile { it < dayEnd }
      .toList()

    val twoHourBlock = com.example.data.model.TimeBlockItem(
      id = "b-deep-work",
      title = "Deep Work",
      dayKey = "2026-12-07",
      startMinuteOfDay = 540, // 9:00 AM
      durationMinutes = 120, // 2 hours
    )

    assertEquals(
      4,
      com.example.data.model.TimeBlockTimelineLayout.countCoveredSlots(
        startMinuteOfDay = 540,
        durationMinutes = 120,
        slotMinutes = 30,
        dayStartMinute = dayStart,
      ),
    )

    val plan = com.example.data.model.TimeBlockTimelineLayout.buildTimelinePlan(
      slotStarts = slotStarts,
      slotMinutes = slotMinutes,
      dayStartMinute = dayStart,
      dayEndMinute = dayEnd,
      dayBlocks = listOf(twoHourBlock),
    )

    val occupiedRows = plan.rows.filterIsInstance<com.example.data.model.TimeBlockTimelineRow.OccupiedSpan>()
    assertEquals(1, occupiedRows.size)
    val span = occupiedRows.first()
    assertEquals(listOf(540, 570, 600, 630), span.coveredSlotStarts)
    assertEquals(4, span.totalCoveredSlotCount)

    // Verify slot indices for 9:00, 9:30, 10:00, 10:30 all map to the single spanned row, and 11:00 is next EmptySlot
    val nineAmIndex = slotStarts.indexOf(540)
    val rowIdx = plan.rowIndexBySlotIndex[nineAmIndex]
    assertEquals(rowIdx, plan.rowIndexBySlotIndex[nineAmIndex + 1])
    assertEquals(rowIdx, plan.rowIndexBySlotIndex[nineAmIndex + 2])
    assertEquals(rowIdx, plan.rowIndexBySlotIndex[nineAmIndex + 3])
    assertEquals(rowIdx + 1, plan.rowIndexBySlotIndex[nineAmIndex + 4])
    assertTrue(plan.rows[rowIdx + 1] is com.example.data.model.TimeBlockTimelineRow.EmptySlot)
    assertEquals(660, (plan.rows[rowIdx + 1] as com.example.data.model.TimeBlockTimelineRow.EmptySlot).slotStart)

    // Legacy overlapping block at 10:00 AM stays grouped inside the busy 9:00–11:00 span so 10:30 AM is never open
    val overlapBlock = com.example.data.model.TimeBlockItem(
      id = "b-sync",
      title = "Quick Sync",
      dayKey = "2026-12-07",
      startMinuteOfDay = 600, // 10:00 AM
      durationMinutes = 30,
    )
    val overlapPlan = com.example.data.model.TimeBlockTimelineLayout.buildTimelinePlan(
      slotStarts = slotStarts,
      slotMinutes = slotMinutes,
      dayStartMinute = dayStart,
      dayEndMinute = dayEnd,
      dayBlocks = listOf(twoHourBlock, overlapBlock),
    )
    val overlapOccupied = overlapPlan.rows.filterIsInstance<com.example.data.model.TimeBlockTimelineRow.OccupiedSpan>()
    assertEquals(1, overlapOccupied.size)
    assertEquals(listOf(540, 570, 600, 630), overlapOccupied[0].coveredSlotStarts)
    assertEquals(4, overlapOccupied[0].totalCoveredSlotCount)
    assertEquals(listOf("b-sync"), overlapOccupied[0].additionalOverlappingBlocks.map { it.id })
    val emptyStartsAfterOverlap = overlapPlan.rows
      .filterIsInstance<com.example.data.model.TimeBlockTimelineRow.EmptySlot>()
      .map { it.slotStart }
    assertTrue(600 !in emptyStartsAfterOverlap)
    assertTrue(630 !in emptyStartsAfterOverlap)
  }

  @Test
  fun taskSubtasks_computesProgressFormatsTimeBlockNotesAndMatchesSearch() {
    val taskWithSubtasks = TaskItem(
      id = "t-launch",
      title = "Launch Checklist",
      notes = "Confirm release tag before deploy.",
      subtasks = listOf(
        com.example.data.model.SubtaskItem(id = "s1", title = "Run unit tests", completed = true),
        com.example.data.model.SubtaskItem(id = "s2", title = "Verify migration rules", completed = false),
        com.example.data.model.SubtaskItem(id = "s3", title = "Publish release notes", completed = false),
      ),
    )
    assertTrue(taskWithSubtasks.hasSubtasks)
    assertEquals(1, taskWithSubtasks.completedSubtaskCount)
    assertEquals(1f / 3f, taskWithSubtasks.subtaskProgress, 0.001f)
    assertEquals(
      "Confirm release tag before deploy.\n\n[x] Run unit tests\n[ ] Verify migration rules\n[ ] Publish release notes",
      taskWithSubtasks.formatNotesForTimeBlock(),
    )

    val checklistOnly = TaskItem(
      id = "t-errands",
      title = "Groceries",
      subtasks = listOf(
        com.example.data.model.SubtaskItem(id = "e1", title = "Oat milk", completed = false),
      ),
    )
    assertEquals("[ ] Oat milk", checklistOnly.formatNotesForTimeBlock())

    val matched = TaskMetricsCalculator.filterAndSortTasks(
      tasks = listOf(taskWithSubtasks, checklistOnly),
      scope = TaskFilterScope.ALL,
      selectedPriority = null,
      selectedCategory = null,
      searchQuery = "migration",
    )
    assertEquals(listOf("t-launch"), matched.map { it.id })
  }

  @Test
  fun syncProtocolCodec_validatesLocalHotspotAndLanUrlsOnly() {
    val hotspot = com.example.sync.SyncProtocolCodec.validateLocalPeerUrl("192.168.137.1:8765")
    assertTrue(hotspot.isSuccess)
    assertEquals("http://192.168.137.1:8765", hotspot.getOrThrow().baseUrl)

    val lan = com.example.sync.SyncProtocolCodec.validateLocalPeerUrl("http://10.0.0.15:9000")
    assertTrue(lan.isSuccess)
    assertEquals("http://10.0.0.15:9000", lan.getOrThrow().baseUrl)

    val publicIp = com.example.sync.SyncProtocolCodec.validateLocalPeerUrl("http://8.8.8.8:8765")
    assertTrue(publicIp.isFailure)

    val metadataIp = com.example.sync.SyncProtocolCodec.validateLocalPeerUrl("http://169.254.169.254:8765")
    assertTrue(metadataIp.isFailure)

    val withQuery = com.example.sync.SyncProtocolCodec.validateLocalPeerUrl("http://192.168.137.1:8765?foo=bar")
    assertTrue(withQuery.isFailure)
  }

  @Test
  fun syncMergeEngine_resolvesConflictsByTimestampAndPropagatesTombstones() {
    val ts100 = com.google.firebase.Timestamp(java.util.Date(1_000_000L))
    val ts200 = com.google.firebase.Timestamp(java.util.Date(2_000_000L))
    val ts300 = com.google.firebase.Timestamp(java.util.Date(3_000_000L))

    val localTasks = listOf(
      TaskItem(id = "t-local-newer", title = "Local New", updatedAt = ts200),
      TaskItem(id = "t-remote-newer", title = "Old Title", updatedAt = ts100),
      TaskItem(id = "t-deleted-remote", title = "To Delete", updatedAt = ts100),
    )
    val remoteTasks = listOf(
      TaskItem(id = "t-local-newer", title = "Stale Remote", updatedAt = ts100),
      TaskItem(id = "t-remote-newer", title = "Fresh Windows Title", updatedAt = ts300),
      TaskItem(id = "t-created-win", title = "Created on PC", updatedAt = ts200),
    )

    val localBlocks = listOf(
      com.example.data.model.TimeBlockItem(
        id = "b-1",
        title = "Focus",
        dayKey = "2026-12-08",
        startMinuteOfDay = 540,
        durationMinutes = 120,
        updatedAt = ts100,
      ),
    )
    val remoteBlocks = listOf(
      com.example.data.model.TimeBlockItem(
        id = "b-1",
        title = "Focus Extended",
        dayKey = "2026-12-08",
        startMinuteOfDay = 540,
        durationMinutes = 180,
        updatedAt = ts200,
      ),
    )

    val localJournal = listOf(
      com.example.data.model.JournalEntryItem(
        id = "j-local-del",
        dayKey = "2026-12-08",
        title = "Deleted Locally",
        updatedAt = ts100,
      ),
    )
    val remoteJournal = listOf(
      com.example.data.model.JournalEntryItem(
        id = "j-local-del",
        dayKey = "2026-12-08",
        title = "Deleted Locally",
        updatedAt = ts100,
      ),
      com.example.data.model.JournalEntryItem(
        id = "j-win",
        dayKey = "2026-12-08",
        title = "Written on Windows",
        updatedAt = ts200,
      ),
    )

    val plan = com.example.sync.SyncMergeEngine.computeMergePlan(
      localTasks = localTasks,
      localBlocks = localBlocks,
      localJournalEntries = localJournal,
      localTombstones = com.example.sync.TombstoneSnapshot(
        deletedJournalEntries = mapOf("j-local-del" to 2_500_000L),
      ),
      remotePayload = com.example.sync.SyncPayloadDto(
        tasks = remoteTasks,
        timeBlocks = remoteBlocks,
        journalEntries = remoteJournal,
        deletedTaskIds = mapOf("t-deleted-remote" to 2_500_000L),
      ),
    )

    assertEquals(
      setOf("t-remote-newer", "t-created-win"),
      plan.tasks.upsertsFromRemote.map { it.item.id }.toSet(),
    )
    assertEquals(listOf("t-deleted-remote"), plan.tasks.deletesLocally)
    assertEquals(
      "Fresh Windows Title",
      plan.tasks.mergedItems.first { it.id == "t-remote-newer" }.title,
    )
    assertEquals(
      "Local New",
      plan.tasks.mergedItems.first { it.id == "t-local-newer" }.title,
    )
    assertEquals(180, plan.blocks.upsertsFromRemote.single().item.durationMinutes)
    assertEquals(listOf("j-win"), plan.journalEntries.upsertsFromRemote.map { it.item.id })
    assertEquals(listOf("j-local-del"), plan.journalEntries.deletesLocally)
  }

  @Test
  fun wifiHotspotMonitor_identifiesWindowsHotspotSubnet() {
    val hotspotState = com.example.sync.WifiHotspotMonitor.buildWifiState(
      isWifiConnected = true,
      androidIp = "192.168.137.48",
      gatewayIp = "192.168.137.1",
    )
    assertTrue(hotspotState.isWifiConnected)
    assertTrue(hotspotState.isWindowsHotspot)

    val normalWifiState = com.example.sync.WifiHotspotMonitor.buildWifiState(
      isWifiConnected = true,
      androidIp = "192.168.1.42",
      gatewayIp = "192.168.1.1",
    )
    assertTrue(normalWifiState.isWifiConnected)
    assertTrue(!normalWifiState.isWindowsHotspot)

    val uiStateAutoHotspot = com.example.sync.DesktopSyncUiState(
      isEnabled = true,
      autoHotspotSync = true,
      serverPort = 8765,
      pairingToken = "PAIR1234",
      wifiState = hotspotState,
    )
    assertEquals("http://192.168.137.48:8765", uiStateAutoHotspot.androidServerUrl)
    assertEquals("http://192.168.137.1:8765", uiStateAutoHotspot.effectiveTargetPeerUrl)

    val spec = com.example.sync.SyncProtocolCodec.buildDesktopIntegrationSpec(
      phoneUrl = uiStateAutoHotspot.androidServerUrl,
      hotspotHostUrl = uiStateAutoHotspot.suggestedHotspotHostUrl,
      pairingToken = "PAIR1234",
      port = 8765,
    )
    assertTrue(spec.contains("Authorization: Bearer PAIR1234"))
    assertTrue(spec.contains("POST http://192.168.137.48:8765/api/v1/sync"))
    assertTrue(spec.contains("http://192.168.137.1:8765"))
  }

  @Test
  fun taskItem_subtaskProgressAndReorderingWorkCorrectly() {
    val emptyTask = TaskItem(id = "t-empty", title = "No subtasks")
    assertTrue(!emptyTask.hasSubtasks)
    assertEquals(0f, emptyTask.subtaskProgress, 0.0001f)
    assertEquals(0, emptyTask.subtaskProgressPercent)

    val s1 = com.example.data.model.SubtaskItem(
      id = "s1",
      title = "First",
      completed = true,
      dueAtMillis = 1_800_000_000_000L,
      reminderEnabled = true,
    )
    val s2 = com.example.data.model.SubtaskItem(
      id = "s2",
      title = "Second",
      completed = false,
      dueAtMillis = 1_800_003_600_000L,
      reminderEnabled = false,
    )
    val s3 = com.example.data.model.SubtaskItem(
      id = "s3",
      title = "Third",
      completed = false,
    )

    val oneDone = TaskItem(id = "t-sub", title = "Checklist", subtasks = listOf(s1, s2, s3))
    assertTrue(oneDone.hasSubtasks)
    assertEquals(33, oneDone.subtaskProgressPercent)

    val twoDone = oneDone.copy(subtasks = listOf(s1, s2.copy(completed = true), s3))
    assertEquals(67, twoDone.subtaskProgressPercent)

    val allDone = oneDone.copy(subtasks = listOf(s1, s2.copy(completed = true), s3.copy(completed = true)))
    assertEquals(100, allDone.subtaskProgressPercent)

    val movedFirstToEnd = TaskItem.reorderSubtask(oneDone.subtasks, fromIndex = 0, toIndex = 2)
    assertEquals(listOf("s2", "s3", "s1"), movedFirstToEnd.map { it.id })
    assertEquals(1_800_000_000_000L, movedFirstToEnd.last().dueAtMillis)
    assertTrue(movedFirstToEnd.last().reminderEnabled)

    val movedBackUp = TaskItem.reorderSubtask(movedFirstToEnd, fromIndex = 2, toIndex = 1)
    assertEquals(listOf("s2", "s1", "s3"), movedBackUp.map { it.id })

    assertEquals(oneDone.subtasks, TaskItem.reorderSubtask(oneDone.subtasks, fromIndex = -1, toIndex = 1))
    assertEquals(oneDone.subtasks, TaskItem.reorderSubtask(oneDone.subtasks, fromIndex = 1, toIndex = 5))
    assertEquals(oneDone.subtasks, TaskItem.reorderSubtask(oneDone.subtasks, fromIndex = 1, toIndex = 1))
  }

  @Test
  fun reminderScheduler_subtaskRequestCodesNeverCollide() {
    val taskIds = listOf("task-1", "task-2", "guest_abc_999")
    val subIds = listOf("sub-a", "sub-b", "sub-c")
    val seenCodes = mutableSetOf<Int>()

    taskIds.forEach { taskId ->
      val taskCode = ReminderScheduler.taskRequestCode(taskId)
      val dailyCode = ReminderScheduler.dailyTaskRequestCode(taskId)
      assertTrue(seenCodes.add(taskCode))
      assertTrue(seenCodes.add(dailyCode))

      subIds.forEach { subId ->
        val subCode = ReminderScheduler.subtaskRequestCode(taskId, subId)
        assertNotEquals(taskCode, subCode)
        assertNotEquals(dailyCode, subCode)
        assertEquals(0x20000000, subCode and 0x60000000)
        assertTrue(seenCodes.add(subCode))
      }
    }
  }

  @Test
  fun syncDiagnosticClassifier_classifiesNetworkAndHttpFailuresWithActionableHints() {
    val refused = com.example.sync.SyncDiagnosticClassifier.classifyFailure(
      throwable = java.net.ConnectException("Connection refused"),
      statusCode = null,
      targetHost = "192.168.137.1",
      targetPort = 8765,
    )
    assertTrue(refused.first.contains("Connection refused"))
    assertTrue(refused.second.contains("0.0.0.0:8765"))

    val timeout = com.example.sync.SyncDiagnosticClassifier.classifyFailure(
      throwable = java.net.SocketTimeoutException("connect timed out"),
      statusCode = null,
      targetHost = "192.168.137.1",
      targetPort = 8765,
    )
    assertTrue(timeout.first.contains("timed out"))
    assertTrue(timeout.second.contains("Windows Defender Firewall"))

    val unknownHost = com.example.sync.SyncDiagnosticClassifier.classifyFailure(
      throwable = java.net.UnknownHostException("desktop.local"),
      statusCode = null,
      targetHost = "desktop.local",
      targetPort = 8765,
    )
    assertTrue(unknownHost.first.contains("Cannot resolve host"))
    assertTrue(unknownHost.second.contains("192.168.137.1"))

    val auth401 = com.example.sync.SyncDiagnosticClassifier.classifyFailure(
      throwable = null,
      statusCode = 401,
      targetHost = "192.168.137.1",
      targetPort = 8765,
    )
    assertTrue(auth401.first.contains("HTTP 401"))
    assertTrue(auth401.second.contains("Bearer"))

    val notFound404 = com.example.sync.SyncDiagnosticClassifier.classifyFailure(
      throwable = null,
      statusCode = 404,
      targetHost = "192.168.137.1",
      targetPort = 8765,
    )
    assertTrue(notFound404.first.contains("HTTP 404"))
    assertTrue(notFound404.second.contains("/api/v1/health"))

    val badJson400 = com.example.sync.SyncDiagnosticClassifier.classifyFailure(
      throwable = null,
      statusCode = 400,
      targetHost = "192.168.137.1",
      targetPort = 8765,
    )
    assertTrue(badJson400.first.contains("HTTP 400"))
    assertTrue(badJson400.second.contains("timeBlocks"))

    val server500 = com.example.sync.SyncDiagnosticClassifier.classifyFailure(
      throwable = com.example.sync.SyncExchangeException(500, "boom"),
      statusCode = null,
      targetHost = "192.168.137.1",
      targetPort = 8765,
    )
    assertTrue(server500.first.contains("HTTP 500"))

    val fwCmd = com.example.sync.SyncDiagnosticClassifier.firewallRuleCommand(8765)
    assertEquals(
      "netsh advfirewall firewall add rule name=\"Cadence Sync\" dir=in action=allow protocol=TCP localport=8765",
      fwCmd,
    )

    val defaultState = com.example.sync.DesktopSyncUiState()
    assertEquals(null, defaultState.serverBindError)
    assertEquals(false, defaultState.isRunningDiagnostics)
    assertTrue(defaultState.diagnosticSteps.isEmpty())
    assertTrue(defaultState.activityLog.isEmpty())
  }

  @Test
  fun syncMergeEngine_preservesSubtaskRemindersAndDetectedDesktopFallback() {
    val tOld = com.google.firebase.Timestamp(java.util.Date(1_000_000L))
    val tNew = com.google.firebase.Timestamp(java.util.Date(2_000_000L))
    val reminderAt1 = 1_850_000_000_000L
    val reminderAt2 = 1_850_003_600_000L

    val localTask = TaskItem(
      id = "task-sub-rem",
      title = "Release Launch",
      subtasks = listOf(
        com.example.data.model.SubtaskItem(
          id = "sub-1",
          title = "Tag build",
          completed = false,
          dueAtMillis = reminderAt1,
          reminderEnabled = true,
        ),
        com.example.data.model.SubtaskItem(
          id = "sub-2",
          title = "Notify team",
          completed = false,
          dueAtMillis = reminderAt2,
          reminderEnabled = true,
        ),
      ),
      updatedAt = tOld,
    )

    // Desktop Temp_web_app strips dueAtMillis and reminderEnabled on subtasks and stamps newer updatedAt
    val desktopUpdatedTask = TaskItem(
      id = "task-sub-rem",
      title = "Release Launch Updated",
      subtasks = listOf(
        com.example.data.model.SubtaskItem(
          id = "sub-1",
          title = "Tag build",
          completed = false,
          dueAtMillis = null,
          reminderEnabled = false,
        ),
        com.example.data.model.SubtaskItem(
          id = "sub-2",
          title = "Notify team",
          completed = true,
          dueAtMillis = null,
          reminderEnabled = false,
        ),
      ),
      updatedAt = tNew,
    )

    val plan = com.example.sync.SyncMergeEngine.computeMergePlan(
      localTasks = listOf(localTask),
      localBlocks = emptyList(),
      localJournalEntries = emptyList(),
      localTombstones = com.example.sync.TombstoneSnapshot(),
      remotePayload = com.example.sync.SyncPayloadDto(tasks = listOf(desktopUpdatedTask)),
    )

    val mergedTask = plan.tasks.upsertsFromRemote.single().item
    assertEquals("Release Launch Updated", mergedTask.title)
    assertEquals(reminderAt1, mergedTask.subtasks[0].dueAtMillis)
    assertTrue(mergedTask.subtasks[0].reminderEnabled)
    // Subtask 2 was completed on Desktop: keep timestamp history, disable alarm
    assertEquals(reminderAt2, mergedTask.subtasks[1].dueAtMillis)
    assertTrue(!mergedTask.subtasks[1].reminderEnabled)

    val detectedHostState = com.example.sync.DesktopSyncUiState(
      isEnabled = true,
      autoHotspotSync = false,
      detectedDesktopHost = com.example.sync.DetectedDesktopHostInfo(
        baseUrl = "http://192.168.137.1:3000",
        pairingToken = "ABC123",
        requireMasterEachTime = true,
        pendingReviewCount = 2,
      ),
    )
    assertEquals("http://192.168.137.1:3000", detectedHostState.effectiveTargetPeerUrl)
  }

  @Test
  fun timeBlockTimelineLayout_exposesRemainingGapsBeforeAfterAndBetweenBusyBlocks() {
    val previousLocale = java.util.Locale.getDefault()
    try {
      java.util.Locale.setDefault(java.util.Locale.US)
      assertEquals(
        "12:00 AM - 1:00 AM",
        com.example.data.model.TimeBlockFormatters.formatSlotRange(0, 60),
      )

      // Case 1: 3h grid (180m) with 9:00 AM - 10:00 AM busy -> 10:00 AM - 12:00 PM remaining 2h gap after
      val slots3h = generateSequence(0) { it + 180 }.takeWhile { it < 1440 }.toList()
      val medProject = com.example.data.model.TimeBlockItem(
        id = "med-1",
        title = "Med Project",
        dayKey = "2026-12-10",
        startMinuteOfDay = 540, // 9:00 AM
        durationMinutes = 60,   // ends 10:00 AM
      )
      val planAfter = com.example.data.model.TimeBlockTimelineLayout.buildTimelinePlan(
        slotStarts = slots3h,
        slotMinutes = 180,
        dayStartMinute = 0,
        dayEndMinute = 1440,
        dayBlocks = listOf(medProject),
      )
      val gapAfter = planAfter.rows
        .filterIsInstance<com.example.data.model.TimeBlockTimelineRow.EmptySlot>()
        .first { it.isRemainingGap }
      assertEquals(600, gapAfter.slotStart)
      assertEquals(720, gapAfter.slotEnd)
      assertEquals(120, gapAfter.durationMinutes)

      // Case 2: 3h grid with 10:00 AM - 11:00 AM busy -> BOTH 9:00-10:00 (before) and 11:00-12:00 (after) gaps
      val midBlock = com.example.data.model.TimeBlockItem(
        id = "med-mid",
        title = "Mid Focus",
        dayKey = "2026-12-10",
        startMinuteOfDay = 600, // 10:00 AM
        durationMinutes = 60,   // ends 11:00 AM
      )
      val planBoth = com.example.data.model.TimeBlockTimelineLayout.buildTimelinePlan(
        slotStarts = slots3h,
        slotMinutes = 180,
        dayStartMinute = 0,
        dayEndMinute = 1440,
        dayBlocks = listOf(midBlock),
      )
      val bothGaps = planBoth.rows
        .filterIsInstance<com.example.data.model.TimeBlockTimelineRow.EmptySlot>()
        .filter { it.isRemainingGap }
      assertEquals(2, bothGaps.size)
      assertEquals(540 to 600, bothGaps[0].slotStart to bothGaps[0].slotEnd)
      assertEquals(660 to 720, bothGaps[1].slotStart to bothGaps[1].slotEnd)

      // Case 3: 30m grid with 9:00 AM - 10:00 AM busy -> 9:30 AM must NOT appear as open slot
      val slots30m = generateSequence(480) { it + 30 }.takeWhile { it < 720 }.toList()
      val plan30m = com.example.data.model.TimeBlockTimelineLayout.buildTimelinePlan(
        slotStarts = slots30m,
        slotMinutes = 30,
        dayStartMinute = 480,
        dayEndMinute = 720,
        dayBlocks = listOf(medProject),
      )
      val open30mStarts = plan30m.rows
        .filterIsInstance<com.example.data.model.TimeBlockTimelineRow.EmptySlot>()
        .map { it.slotStart }
      assertTrue(540 !in open30mStarts)
      assertTrue(570 !in open30mStarts)
      assertTrue(600 in open30mStarts)
    } finally {
      java.util.Locale.setDefault(previousLocale)
    }
  }

  @Test
  fun timeBlockTimelineLayout_detectsBusyOverlapAndFindsNextFreeStart() {
    val existing = listOf(
      com.example.data.model.TimeBlockItem(
        id = "b-med",
        title = "Med Project",
        dayKey = "2026-12-10",
        startMinuteOfDay = 540, // 9:00 AM
        durationMinutes = 60,   // till 10:00 AM
      ),
    )

    // Trying to assign 9:30 AM - 10:00 AM conflicts with busy time
    assertEquals(
      "b-med",
      com.example.data.model.TimeBlockTimelineLayout.findConflictingBlock(
        dayBlocks = existing,
        startMinuteOfDay = 570,
        durationMinutes = 30,
      )?.id,
    )
    // Partial overlap from 8:30 AM - 9:30 AM also conflicts
    assertEquals(
      "b-med",
      com.example.data.model.TimeBlockTimelineLayout.findConflictingBlock(
        dayBlocks = existing,
        startMinuteOfDay = 510,
        durationMinutes = 60,
      )?.id,
    )
    // Editing the same block itself is allowed
    assertEquals(
      null,
      com.example.data.model.TimeBlockTimelineLayout.findConflictingBlock(
        dayBlocks = existing,
        startMinuteOfDay = 540,
        durationMinutes = 60,
        excludingBlockId = "b-med",
      ),
    )
    // Starting right at 10:00 AM (600) is free
    assertEquals(
      null,
      com.example.data.model.TimeBlockTimelineLayout.findConflictingBlock(
        dayBlocks = existing,
        startMinuteOfDay = 600,
        durationMinutes = 30,
      ),
    )
    // Next free start from 9:00 AM skips to 10:00 AM (600)
    assertEquals(
      600,
      com.example.data.model.TimeBlockTimelineLayout.nextAvailableStartMinute(
        dayBlocks = existing,
        preferredStartMinute = 540,
        durationMinutes = 30,
      ),
    )
  }

  @Test
  fun taskItem_canCompleteTaskRequiresAllSubtasksDone() {
    val noSubtasks = TaskItem(id = "t1", title = "Simple Task")
    assertTrue(noSubtasks.canCompleteTask)

    val partialSubtasks = TaskItem(
      id = "t2",
      title = "Med Project",
      subtasks = listOf(
        com.example.data.model.SubtaskItem(id = "s1", title = "Ideate", completed = true),
        com.example.data.model.SubtaskItem(id = "s2", title = "Code", completed = false),
      ),
    )
    assertTrue(!partialSubtasks.canCompleteTask)

    val allDoneSubtasks = partialSubtasks.copy(
      subtasks = partialSubtasks.subtasks.map { it.copy(completed = true) },
    )
    assertTrue(allDoneSubtasks.canCompleteTask)
  }

  @Test
  fun aimItem_milestoneProgressAndReorderWorkCorrectly() {
    val emptyAim = com.example.data.model.AimItem(
      id = "aim-empty",
      title = "Launch Beta",
    )
    assertTrue(!emptyAim.hasMilestones)
    assertEquals(0f, emptyAim.milestoneProgress, 0.0001f)
    assertEquals(0, emptyAim.milestoneProgressPercent)

    val completedWithoutMilestones = emptyAim.copy(
      status = com.example.data.model.AimStatus.COMPLETED.name,
    )
    assertEquals(1f, completedWithoutMilestones.milestoneProgress, 0.0001f)
    assertEquals(100, completedWithoutMilestones.milestoneProgressPercent)

    val m1 = com.example.data.model.AimMilestoneItem(id = "m1", title = "Design", completed = true)
    val m2 = com.example.data.model.AimMilestoneItem(id = "m2", title = "Prototype", completed = false)
    val m3 = com.example.data.model.AimMilestoneItem(id = "m3", title = "Field Test", completed = false)
    val withMilestones = emptyAim.copy(milestones = listOf(m1, m2, m3))

    assertTrue(withMilestones.hasMilestones)
    assertEquals(1, withMilestones.completedMilestoneCount)
    assertEquals(33, withMilestones.milestoneProgressPercent)

    val reordered = com.example.data.model.AimItem.reorderMilestone(
      withMilestones.milestones,
      fromIndex = 0,
      toIndex = 2,
    )
    assertEquals(listOf("m2", "m3", "m1"), reordered.map { it.id })
    assertEquals(
      withMilestones.milestones,
      com.example.data.model.AimItem.reorderMilestone(withMilestones.milestones, -1, 1),
    )
  }

  @Test
  fun aimMetricsCalculator_filtersGroupsComputesStatsAndExportsProperly() {
    val aimWork = com.example.data.model.AimItem(
      id = "aim-work",
      title = "Med Project",
      description = "Hardware prototype & firmware",
      category = "Work",
      horizon = com.example.data.model.AimHorizon.QUARTER.name,
      status = com.example.data.model.AimStatus.ACTIVE.name,
      targetAtMillis = 1_800_000_000_000L,
      milestones = listOf(
        com.example.data.model.AimMilestoneItem("m1", "Ideate", completed = true),
        com.example.data.model.AimMilestoneItem("m2", "Wire power", completed = false),
      ),
    )
    val aimHealth = com.example.data.model.AimItem(
      id = "aim-health",
      title = "Half Marathon",
      category = "Health",
      horizon = com.example.data.model.AimHorizon.THIS_YEAR.name,
      status = com.example.data.model.AimStatus.PAUSED.name,
    )
    val aimArchived = com.example.data.model.AimItem(
      id = "aim-arch",
      title = "Old Archive",
      category = "Personal",
      status = com.example.data.model.AimStatus.ARCHIVED.name,
    )
    val aims = listOf(aimWork, aimHealth, aimArchived)

    val defaultVisible = com.example.data.model.AimMetricsCalculator.filterAndSortAims(aims)
    assertEquals(listOf("aim-work", "aim-health"), defaultVisible.map { it.id })

    val archivedFiltered = com.example.data.model.AimMetricsCalculator.filterAndSortAims(
      aims = aims,
      selectedStatus = com.example.data.model.AimStatus.ARCHIVED,
    )
    assertEquals(listOf("aim-arch"), archivedFiltered.map { it.id })

    val horizonFiltered = com.example.data.model.AimMetricsCalculator.filterAndSortAims(
      aims = aims,
      selectedHorizon = com.example.data.model.AimHorizon.QUARTER,
      searchQuery = "firmware",
    )
    assertEquals(listOf("aim-work"), horizonFiltered.map { it.id })

    val groups = com.example.data.model.AimMetricsCalculator.groupByCategory(defaultVisible)
    assertEquals(listOf("Work", "Health"), groups.map { it.category })
    assertEquals(1, groups[0].activeCount)

    val linkedTasks = listOf(
      TaskItem(id = "t1", title = "PCB layout", aimId = "aim-work", completed = false),
      TaskItem(id = "t2", title = "Order parts", aimId = "aim-work", completed = true),
      TaskItem(id = "t3", title = "Unlinked", aimId = null, completed = false),
    )
    val linkedBlocks = listOf(
      // Direct aimId on block
      com.example.data.model.TimeBlockItem(
        id = "b1",
        title = "Soldering",
        dayKey = "2026-12-10",
        startMinuteOfDay = 540,
        durationMinutes = 90,
        aimId = "aim-work",
      ),
      // Inherited via linkedTaskId -> aimId
      com.example.data.model.TimeBlockItem(
        id = "b2",
        title = "PCB Sprint",
        dayKey = "2026-12-10",
        startMinuteOfDay = 660,
        durationMinutes = 60,
        linkedTaskId = "t1",
        aimId = null,
      ),
    )

    val statsMap = com.example.data.model.AimMetricsCalculator.computeLinkedStats(
      aims = aims,
      tasks = linkedTasks,
      blocks = linkedBlocks,
    )
    val workStats = statsMap["aim-work"]!!
    assertEquals(1, workStats.activeTasks)
    assertEquals(1, workStats.completedTasks)
    assertEquals(2, workStats.totalTasks)
    assertEquals(2, workStats.blockCount)
    assertEquals(150, workStats.blockMinutes)

    val dashboardMetrics = com.example.data.model.AimMetricsCalculator.computeDashboardMetrics(
      aims = aims,
      tasks = linkedTasks,
      blocks = linkedBlocks,
    )
    assertEquals(1, dashboardMetrics.activeCount)
    assertEquals(1, dashboardMetrics.pausedCount)
    assertEquals(0.5f, dashboardMetrics.averageMilestoneProgress, 0.001f)
    assertEquals(1, dashboardMetrics.linkedActiveTasksCount)
    assertEquals(listOf("aim-work"), dashboardMetrics.spotlightAims.map { it.id })

    val tasksByAim = TaskMetricsCalculator.filterAndSortTasks(
      tasks = linkedTasks,
      scope = TaskFilterScope.ALL,
      selectedPriority = null,
      selectedCategory = null,
      searchQuery = "",
      selectedAimId = "aim-work",
    )
    assertEquals(listOf("t1", "t2"), tasksByAim.map { it.id })

    val md = com.example.data.model.AimMetricsCalculator.exportAimsAsMarkdown(defaultVisible, statsMap)
    assertTrue(md.contains("## Work (1)"))
    assertTrue(md.contains("- [x] Ideate"))
    assertTrue(md.contains("1 active / 1 done tasks"))
  }

  @Test
  fun syncMergeEngine_mergesAimsAndPreservesLocalAimsWhenRemoteOmitsThem() {
    val ts100 = com.google.firebase.Timestamp(java.util.Date(1_000_000L))
    val ts200 = com.google.firebase.Timestamp(java.util.Date(2_000_000L))
    val aimLocal = com.example.data.model.AimItem(
      id = "aim-1",
      title = "Local Aim",
      category = "Work",
      horizon = com.example.data.model.AimHorizon.QUARTER.name,
      status = com.example.data.model.AimStatus.ACTIVE.name,
      milestones = listOf(com.example.data.model.AimMilestoneItem("m1", "Step 1", true)),
      updatedAt = ts100,
    )

    // Legacy desktop payload with empty `aims` & `deletedAimIds` preserves local aims
    val legacyPlan = com.example.sync.SyncMergeEngine.computeMergePlan(
      localTasks = emptyList(),
      localBlocks = emptyList(),
      localJournalEntries = emptyList(),
      localAims = listOf(aimLocal),
      localTombstones = com.example.sync.TombstoneSnapshot(),
      remotePayload = com.example.sync.SyncPayloadDto(
        tasks = listOf(TaskItem(id = "t-win", title = "Windows Task", updatedAt = ts200)),
      ),
    )
    assertEquals(listOf("aim-1"), legacyPlan.aims.mergedItems.map { it.id })
    assertTrue(legacyPlan.aims.deletesLocally.isEmpty())

    // Modern desktop payload with newer Aim version updates local Aim
    val remoteNewerAim = aimLocal.copy(
      title = "Updated Aim On Desktop",
      updatedAt = ts200,
    )
    val modernPlan = com.example.sync.SyncMergeEngine.computeMergePlan(
      localTasks = emptyList(),
      localBlocks = emptyList(),
      localJournalEntries = emptyList(),
      localAims = listOf(aimLocal),
      localTombstones = com.example.sync.TombstoneSnapshot(),
      remotePayload = com.example.sync.SyncPayloadDto(aims = listOf(remoteNewerAim)),
    )
    assertEquals(
      "Updated Aim On Desktop",
      modernPlan.aims.upsertsFromRemote.single().item.title,
    )
  }

  @Test
  fun aimHorizon_supportsCustomMultiYearSpanFrom2To200YearsAndFiltersProperly() {
    assertEquals(
      com.example.data.model.AimHorizon.THIS_YEAR to null,
      com.example.data.model.AimHorizon.parseHorizonAndYears("1 Year", null),
    )
    assertEquals(
      com.example.data.model.AimHorizon.LONG_TERM to 25,
      com.example.data.model.AimHorizon.parseHorizonAndYears("25 Years", null),
    )
    assertEquals(
      com.example.data.model.AimHorizon.LONG_TERM to 200,
      com.example.data.model.AimHorizon.parseHorizonAndYears("multi_year_250y", null),
    )
    assertEquals(
      com.example.data.model.AimHorizon.LONG_TERM to null,
      com.example.data.model.AimHorizon.parseHorizonAndYears("Ongoing Vision", null),
    )

    val oneYear = com.example.data.model.AimItem(
      id = "a-1y",
      title = "1 Year Goal",
      horizon = com.example.data.model.AimHorizon.THIS_YEAR.name,
      horizonYears = 50, // non-LONG_TERM ignores custom years
    )
    val twoYear = com.example.data.model.AimItem(
      id = "a-2y",
      title = "2 Year Goal",
      horizon = com.example.data.model.AimHorizon.LONG_TERM.name,
      horizonYears = 2,
    )
    val twentyFiveYear = com.example.data.model.AimItem(
      id = "a-25y",
      title = "25 Year Legacy",
      horizon = com.example.data.model.AimHorizon.LONG_TERM.name,
      horizonYears = 25,
    )
    val twoHundredYear = com.example.data.model.AimItem(
      id = "a-200y",
      title = "200 Year Endowment",
      horizon = com.example.data.model.AimHorizon.LONG_TERM.name,
      horizonYears = 200,
    )
    val ongoingVision = com.example.data.model.AimItem(
      id = "a-vision",
      title = "Timeless Vision",
      horizon = com.example.data.model.AimHorizon.LONG_TERM.name,
      horizonYears = null,
    )

    assertEquals("1 Year", oneYear.horizonDisplayLabel())
    assertEquals(null, oneYear.customHorizonYears)
    assertEquals("25 Years", twentyFiveYear.horizonDisplayLabel())
    assertEquals("25Y", twentyFiveYear.horizonShortDisplayLabel())
    assertEquals("200 Years", twoHundredYear.horizonDisplayLabel())
    assertEquals("Ongoing Vision", ongoingVision.horizonDisplayLabel())

    val sortedAll = com.example.data.model.AimMetricsCalculator.filterAndSortAims(
      aims = listOf(ongoingVision, twoHundredYear, oneYear, twentyFiveYear, twoYear),
    )
    assertEquals(
      listOf("a-1y", "a-2y", "a-25y", "a-200y", "a-vision"),
      sortedAll.map { it.id },
    )

    val cappedAt25 = com.example.data.model.AimMetricsCalculator.filterAndSortAims(
      aims = listOf(ongoingVision, twoHundredYear, oneYear, twentyFiveYear, twoYear),
      selectedHorizon = com.example.data.model.AimHorizon.LONG_TERM,
      maxHorizonYears = 25,
    )
    assertEquals(listOf("a-2y", "a-25y"), cappedAt25.map { it.id })
  }

  @Test
  fun timeBlockTimelineLayout_resolvesJumpTargetAcrossAllBlockSizesIncluding1dAndOccupiedSpans() {
    val nineAmBlock = com.example.data.model.TimeBlockItem(
      id = "b-9am",
      title = "Morning Focus",
      dayKey = "2026-12-11",
      startMinuteOfDay = 540, // 9:00 AM
      durationMinutes = 60,   // ends 10:00 AM
    )

    listOf(5, 10, 15, 30, 60, 120, 180, 360, 720, 1440).forEach { slotMinutes ->
      val dayStart = 0
      val dayEnd = 1440
      val slotStarts = generateSequence(dayStart) { it + slotMinutes }
        .takeWhile { it < dayEnd }
        .toList()
      val plan = com.example.data.model.TimeBlockTimelineLayout.buildTimelinePlan(
        slotStarts = slotStarts,
        slotMinutes = slotMinutes,
        dayStartMinute = dayStart,
        dayEndMinute = dayEnd,
        dayBlocks = listOf(nineAmBlock),
      )

      // Jumping to 3:00 PM (900) lands cleanly on an open row containing 900 and suggests 3:00 PM
      val jump3Pm = com.example.data.model.TimeBlockTimelineLayout.resolveJumpTarget(
        timelinePlan = plan,
        dayBlocks = listOf(nineAmBlock),
        slotMinutes = slotMinutes,
        dayStartMinute = dayStart,
        dayEndMinute = dayEnd,
        targetMinute = 900,
      )!!
      assertTrue("Expected non-occupied target at 3 PM for ${slotMinutes}m", !jump3Pm.isOccupied)
      assertEquals(900, jump3Pm.suggestedBlockStartMinute)
      assertTrue(jump3Pm.suggestedBlockDurationMinutes >= com.example.data.model.TimeBlockItem.MIN_DURATION_MINUTES)

      // Jumping to 9:00 AM (540) resolves to the OccupiedSpan row and suggests 10:00 AM (next free slot)
      val jump9Am = com.example.data.model.TimeBlockTimelineLayout.resolveJumpTarget(
        timelinePlan = plan,
        dayBlocks = listOf(nineAmBlock),
        slotMinutes = slotMinutes,
        dayStartMinute = dayStart,
        dayEndMinute = dayEnd,
        targetMinute = 540,
      )!!
      assertTrue("Expected occupied target at 9 AM for ${slotMinutes}m", jump9Am.isOccupied)
      assertTrue(plan.rows[jump9Am.rowIndex] is com.example.data.model.TimeBlockTimelineRow.OccupiedSpan)
      assertEquals(600, jump9Am.suggestedBlockStartMinute)
    }
  }

  @Test
  fun computeDailyRandomReminderSlots_isDeterministicBoundedAndAscending() {
    val firstRun = TaskMetricsCalculator.computeDailyRandomReminderSlots(
      taskId = "task-random-1",
      dayKey = "2026-12-18",
      count = 4,
      startHour = 9,
      endHour = 21,
    )
    val secondRun = TaskMetricsCalculator.computeDailyRandomReminderSlots(
      taskId = "task-random-1",
      dayKey = "2026-12-18",
      count = 4,
      startHour = 9,
      endHour = 21,
    )
    assertEquals(firstRun, secondRun)
    assertEquals(4, firstRun.size)
    assertEquals(4, firstRun.distinct().size)
    assertEquals(firstRun.sorted(), firstRun)
    assertTrue(firstRun.all { it in (9 * 60)..(21 * 60) })

    // Clamps out-of-range count & inverted window
    val clamped = TaskMetricsCalculator.computeDailyRandomReminderSlots(
      taskId = "task-random-2",
      dayKey = "2026-12-18",
      count = 20,
      startHour = 18,
      endHour = 10,
    )
    assertEquals(TaskItem.MAX_RANDOM_DAILY_COUNT, clamped.size)
    assertTrue(clamped.all { it in (18 * 60)..(18 * 60 + 59) })

    // Different day generates a distinct schedule
    val nextDay = TaskMetricsCalculator.computeDailyRandomReminderSlots(
      taskId = "task-random-1",
      dayKey = "2026-12-19",
      count = 4,
      startHour = 9,
      endHour = 21,
    )
    assertNotEquals(firstRun, nextDay)
  }

  @Test
  fun randomDailyReminderTask_countsTowardTodayScopeAndDoesNotCollideRequestCodes() {
    val futureDeadline = System.currentTimeMillis() + 5L * 86_400_000L
    val randomTask = TaskItem(
      id = "task-rand-today",
      title = "Stretch & Hydrate",
      dueAtMillis = futureDeadline,
      dailyReminderRandomEnabled = true,
      dailyReminderRandomCount = 3,
      dailyReminderRandomStartHour = 8,
      dailyReminderRandomEndHour = 20,
      completed = false,
    )

    val dashboard = TaskMetricsCalculator.computeDashboardMetrics(listOf(randomTask))
    assertEquals(1, dashboard.todayTotal)
    assertEquals(0, dashboard.todayCompleted)

    val todayList = TaskMetricsCalculator.filterAndSortTasks(
      tasks = listOf(randomTask),
      scope = TaskFilterScope.TODAY,
      selectedPriority = null,
      selectedCategory = null,
      searchQuery = "",
    )
    assertEquals(listOf("task-rand-today"), todayList.map { it.id })

    val counts = TaskMetricsCalculator.computeScopeCounts(listOf(randomTask))
    assertEquals(1, counts[TaskFilterScope.TODAY])

    // Verify all AlarmManager request codes remain distinct across deadline, fixed daily, subtasks, and 6 random slots
    val codes = mutableSetOf(
      com.example.notifications.ReminderScheduler.taskRequestCode(randomTask.id),
      com.example.notifications.ReminderScheduler.dailyTaskRequestCode(randomTask.id),
      com.example.notifications.ReminderScheduler.subtaskRequestCode(randomTask.id, "sub_1"),
    )
    for (slotIdx in 0 until TaskItem.MAX_RANDOM_DAILY_COUNT) {
      codes.add(com.example.notifications.ReminderScheduler.randomDailyTaskRequestCode(randomTask.id, slotIdx))
    }
    assertEquals(3 + TaskItem.MAX_RANDOM_DAILY_COUNT, codes.size)
  }

  @Test
  fun aimModels_parseDesktopWireTokensForYearsAndAchievedStatus() {
    assertEquals(
      com.example.data.model.AimHorizon.LONG_TERM,
      com.example.data.model.AimHorizon.fromRaw("YEARS"),
    )
    assertEquals(
      com.example.data.model.AimHorizon.LONG_TERM to 15,
      com.example.data.model.AimHorizon.parseHorizonAndYears("YEARS", 15),
    )
    assertEquals(
      com.example.data.model.AimStatus.COMPLETED,
      com.example.data.model.AimStatus.fromRaw("ACHIEVED"),
    )
    assertEquals(
      com.example.data.model.AimStatus.COMPLETED,
      com.example.data.model.AimStatus.fromRaw("done"),
    )
  }

  @Test
  fun taskMetricsCalculator_defaultsDeadlineToEndOfDayAndSplitsTodayVsOverdue() {
    val millisDefault = TaskMetricsCalculator.combineDateTimeDefaultEndOfDay(2026, Calendar.DECEMBER, 19)
    val cal = Calendar.getInstance().apply { timeInMillis = millisDefault }
    assertEquals(23, cal.get(Calendar.HOUR_OF_DAY))
    assertEquals(59, cal.get(Calendar.MINUTE))

    val now = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 19, 10, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val overdueTask = TaskItem(
      id = "t-over",
      title = "Missed yesterday",
      priority = TaskPriority.HIGH.name,
      dueAtMillis = now - 3600_000L,
      completed = false,
    )
    val todayHigh = TaskItem(
      id = "t-today-h",
      title = "Ship feature",
      priority = TaskPriority.HIGH.name,
      dueAtMillis = now + 3600_000L,
      completed = false,
    )
    val tomorrowLow = TaskItem(
      id = "t-tmrw",
      title = "Plan week",
      priority = TaskPriority.LOW.name,
      dueAtMillis = now + 48L * 3600_000L,
      completed = false,
    )

    assertTrue(!TaskMetricsCalculator.isTaskToday(overdueTask, now))
    assertTrue(TaskMetricsCalculator.isOverdue(overdueTask, now))
    assertTrue(TaskMetricsCalculator.isTaskToday(todayHigh, now))
    assertTrue(TaskMetricsCalculator.isUpcoming(tomorrowLow, now))

    val metrics = TaskMetricsCalculator.computeDashboardMetrics(
      tasks = listOf(overdueTask, todayHigh, tomorrowLow),
      nowMillis = now,
    )
    assertEquals(1, metrics.activeTodayCount)
    assertEquals(1, metrics.overdueCount)
    assertEquals(1, metrics.upcomingCount)
    assertEquals(1, metrics.highPriorityToday)
    assertEquals(0, metrics.mediumPriorityToday)
    assertEquals(0, metrics.lowPriorityToday)
    assertEquals(2, metrics.highPriorityActive)
  }

  @Test
  fun ledgerMathCalculator_computesSimpleCompoundInterestSchedulesEventsAndReminders() {
    val monthsExact = com.example.data.model.LedgerMathCalculator.computeExactMonthsElapsed(
      "2026-01-31",
      "2026-02-28",
    )
    assertEquals(1.0, monthsExact, 0.001)

    val simpleInterest = com.example.data.model.LedgerMathCalculator.computeInterestForDates(
      principal = 1000.0,
      ratePercent = 2.0,
      ratePeriod = com.example.data.model.LedgerInterestPeriod.MONTHLY,
      interestType = com.example.data.model.LedgerInterestType.SIMPLE,
      compoundFrequency = com.example.data.model.LedgerInterestPeriod.MONTHLY,
      startDateKey = "2026-01-01",
      endDateKey = "2026-04-01",
    )
    assertEquals(60.0, simpleInterest, 0.05)

    val compoundInterest = com.example.data.model.LedgerMathCalculator.computeInterestForDates(
      principal = 1000.0,
      ratePercent = 10.0,
      ratePeriod = com.example.data.model.LedgerInterestPeriod.YEARLY,
      interestType = com.example.data.model.LedgerInterestType.COMPOUND,
      compoundFrequency = com.example.data.model.LedgerInterestPeriod.YEARLY,
      startDateKey = "2026-01-01",
      endDateKey = "2028-01-01",
    )
    assertEquals(210.0, compoundInterest, 0.5)

    val entry = com.example.data.model.LedgerEntryItem(
      id = "l-1",
      type = com.example.data.model.LedgerEntryType.LEND.name,
      itemKind = com.example.data.model.LedgerItemKind.MONEY.name,
      title = "Equipment Loan",
      counterparty = "Alex",
      principalAmount = 1000.0,
      currencySymbol = null,
      startDateKey = "2026-01-15",
      dueDateKey = "2026-04-15",
      paymentCycle = com.example.data.model.LedgerPaymentCycle.MONTHLY.name,
      interestEnabled = true,
      interestType = com.example.data.model.LedgerInterestType.SIMPLE.name,
      interestRatePercent = 2.0,
      interestRatePeriod = com.example.data.model.LedgerInterestPeriod.MONTHLY.name,
      reminderEnabled = true,
    )
    val schedule = com.example.data.model.LedgerMathCalculator.computeInterestSchedule(entry, "2026-03-15")
    assertEquals(40.0, schedule.accruedInterest, 0.1)
    assertEquals(60.0, schedule.projectedDueInterest, 0.1)
    assertTrue(schedule.monthlySchedule.isNotEmpty())
    assertTrue(schedule.yearlySchedule.isNotEmpty())

    assertEquals("₹1,000", com.example.data.model.LedgerMathCalculator.formatAmount(1000.0, "₹"))
    assertEquals("1,000", com.example.data.model.LedgerMathCalculator.formatAmount(1000.0, ""))
    assertEquals("₹", com.example.data.model.LedgerMathCalculator.resolveCurrencySymbol(entry.currencySymbol, "₹"))
    assertEquals("$", com.example.data.model.LedgerMathCalculator.resolveCurrencySymbol(entry.copy(currencySymbol = "$").currencySymbol, "₹"))

    val cycleDates = com.example.data.model.LedgerMathCalculator.getPaymentCycleDates(entry, "2026-01-01", "2026-05-01")
    assertEquals(listOf("2026-02-15", "2026-03-15"), cycleDates)

    val eventsByDay = com.example.data.model.LedgerMathCalculator.buildCalendarEventsByDay(
      listOf(entry),
      "2026-01-01",
      "2026-05-01",
    )
    assertTrue(eventsByDay["2026-01-15"]?.any { it.kind == com.example.data.model.LedgerCalendarEventKind.START } == true)
    assertTrue(eventsByDay["2026-02-15"]?.any { it.kind == com.example.data.model.LedgerCalendarEventKind.PAYMENT } == true)
    assertTrue(eventsByDay["2026-04-15"]?.any { it.kind == com.example.data.model.LedgerCalendarEventKind.DUE } == true)

    val dueNow = com.example.data.model.LedgerMathCalculator.computeDueAtMillis("2026-04-15", null)
    val checkpoints = com.example.data.model.LedgerMathCalculator.computeReminderCheckpoints(entry, dueNow - 24L * 3600_000L)
    assertTrue(checkpoints.isNotEmpty())
  }

  @Test
  fun generalTask_dailyLogsStreakAndDerivedPriorityWorkCorrectly() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 15, 10, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val now = cal.timeInMillis
    val todayKey = com.example.data.model.TimeBlockFormatters.dayKeyForMillis(now)
    val yesterdayKey = com.example.data.model.TimeBlockFormatters.shiftDayKey(todayKey, -1)
    val twoDaysAgoKey = com.example.data.model.TimeBlockFormatters.shiftDayKey(todayKey, -2)
    val fourDaysAgoKey = com.example.data.model.TimeBlockFormatters.shiftDayKey(todayKey, -4)

    val child1 = com.example.data.model.SubtaskChildItem(id = "c1", title = "Warm-up 5m")
    val child2 = com.example.data.model.SubtaskChildItem(id = "c2", title = "Intervals 15m")
    val sub1 = com.example.data.model.SubtaskItem(
      id = "s1",
      title = "Cardio",
      children = listOf(child1, child2),
    )
    val sub2 = com.example.data.model.SubtaskItem(
      id = "s2",
      title = "Stretch",
    )
    val sub3 = com.example.data.model.SubtaskItem(
      id = "s3",
      title = "Hydrate",
    )

    // 3 top-level + 2 nested = 5 steps -> HIGH priority automatically
    assertEquals(Triple(3, 2, 5), TaskMetricsCalculator.countTaskSubtaskSteps(listOf(sub1, sub2, sub3)))
    assertEquals(TaskPriority.LOW, TaskMetricsCalculator.derivePriorityFromSubtaskCount(0))
    assertEquals(TaskPriority.LOW, TaskMetricsCalculator.derivePriorityFromSubtaskCount(1))
    assertEquals(TaskPriority.MEDIUM, TaskMetricsCalculator.derivePriorityFromSubtaskCount(2))
    assertEquals(TaskPriority.MEDIUM, TaskMetricsCalculator.derivePriorityFromSubtaskCount(4))
    assertEquals(TaskPriority.HIGH, TaskMetricsCalculator.derivePriorityFromSubtaskCount(5))

    val baseLogs = listOf(
      com.example.data.model.DailyTaskLogEntry(dayKey = fourDaysAgoKey, completed = true, note = "Older"),
      com.example.data.model.DailyTaskLogEntry(dayKey = twoDaysAgoKey, completed = true, note = "Solid"),
      com.example.data.model.DailyTaskLogEntry(dayKey = yesterdayKey, completed = true, note = "Consistent"),
    )
    val updatedLogs = TaskMetricsCalculator.upsertDailyLogEntry(
      baseLogs,
      com.example.data.model.DailyTaskLogEntry(
        dayKey = todayKey,
        note = "Felt great",
        completed = false,
        completedSubtaskIds = listOf("s1"),
        completedChildKeys = listOf(TaskMetricsCalculator.makeSubtaskChildKey("s1", "c1")),
      ),
    )
    assertEquals(todayKey, updatedLogs.first().dayKey)
    assertEquals(4, updatedLogs.size)

    val generalTask = TaskItem(
      id = "gen-1",
      title = "Morning Routine",
      taskType = com.example.data.model.TaskType.GENERAL.name,
      priority = TaskPriority.LOW.name,
      priorityBySubtasks = true,
      dailyLogs = updatedLogs,
      subtasks = listOf(sub1, sub2, sub3),
    )

    assertTrue(generalTask.isGeneral)
    assertEquals(TaskPriority.HIGH, TaskMetricsCalculator.resolveEffectiveTaskPriority(generalTask))
    assertEquals(false, TaskMetricsCalculator.isOverdue(generalTask, now))
    assertEquals(false, TaskMetricsCalculator.isUpcoming(generalTask, now))
    assertEquals(true, TaskMetricsCalculator.isTaskToday(generalTask, now))
    assertEquals(false, TaskMetricsCalculator.isTaskCompletedForDay(generalTask, todayKey))
    assertEquals(true, TaskMetricsCalculator.isTaskCompletedForDay(generalTask, yesterdayKey))
    assertEquals(true, TaskMetricsCalculator.isSubtaskCompletedForDay(generalTask, sub1, todayKey))
    assertEquals(false, TaskMetricsCalculator.isSubtaskCompletedForDay(generalTask, sub1, yesterdayKey))
    assertEquals(true, TaskMetricsCalculator.isChildCompletedForDay(generalTask, "s1", child1, todayKey))
    assertEquals(false, TaskMetricsCalculator.isChildCompletedForDay(generalTask, "s1", child2, todayKey))
    assertEquals(1 to 3, TaskMetricsCalculator.getSubtaskProgressForDay(generalTask, todayKey))
    assertEquals(true, TaskMetricsCalculator.hasIncompleteSubtasksForDay(generalTask, todayKey))
    assertEquals(2, TaskMetricsCalculator.computeGeneralTaskStreak(generalTask, todayKey))

    // Mark today completed -> streak becomes 3 and isTaskToday becomes false
    val completedTodayTask = generalTask.copy(
      dailyLogs = TaskMetricsCalculator.upsertDailyLogEntry(
        generalTask.dailyLogs,
        updatedLogs.first().copy(completed = true, completedSubtaskIds = listOf("s1", "s2", "s3")),
      ),
    )
    assertEquals(3, TaskMetricsCalculator.computeGeneralTaskStreak(completedTodayTask, todayKey))
    assertEquals(false, TaskMetricsCalculator.isTaskToday(completedTodayTask, now))
    assertEquals(false, TaskMetricsCalculator.hasIncompleteSubtasksForDay(completedTodayTask, todayKey))

    // Scope filtering & counts
    val standardTask = TaskItem(
      id = "std-1",
      title = "Send invoice",
      priority = TaskPriority.MEDIUM.name,
      dueAtMillis = now + 3_600_000L,
      completed = false,
    )
    val generalOnly = TaskMetricsCalculator.filterAndSortTasks(
      tasks = listOf(generalTask, standardTask),
      scope = TaskFilterScope.GENERAL,
      selectedPriority = null,
      selectedCategory = null,
      searchQuery = "",
      nowMillis = now,
    )
    assertEquals(listOf("gen-1"), generalOnly.map { it.id })

    val counts = TaskMetricsCalculator.computeScopeCounts(listOf(generalTask, standardTask), now)
    assertEquals(1, counts[TaskFilterScope.GENERAL])
    assertEquals(2, counts[TaskFilterScope.TODAY])
    assertEquals(0, counts[TaskFilterScope.OVERDUE])

    val metrics = TaskMetricsCalculator.computeDashboardMetrics(listOf(generalTask, standardTask), now)
    assertEquals(2, metrics.activeTodayCount)
    assertEquals(0, metrics.overdueCount)
    assertEquals(1, metrics.highPriorityToday)
  }

  @Test
  fun subtaskProjection_projectsScheduledAndRecurringSubtasksForCalendarAndBlocks() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 15, 9, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val now = cal.timeInMillis
    val todayKey = com.example.data.model.TimeBlockFormatters.dayKeyForMillis(now)
    val tomorrowMillis = now + 24L * 3_600_000L
    val tomorrowKey = com.example.data.model.TimeBlockFormatters.dayKeyForMillis(tomorrowMillis)

    val scheduledSub = com.example.data.model.SubtaskItem(
      id = "sub-due",
      title = "Submit draft",
      notes = "Export PDF first",
      priority = TaskPriority.HIGH.name,
      category = "Work",
      dueAtMillis = tomorrowMillis,
      reminderEnabled = true,
    )
    val recurringSub = com.example.data.model.SubtaskItem(
      id = "sub-rec",
      title = "Daily check-in",
      dailyReminderEnabled = true,
      dailyReminderHour = 18,
      dailyReminderMinute = 0,
    )
    val unscheduledSub = com.example.data.model.SubtaskItem(
      id = "sub-plain",
      title = "Buy paper",
    )
    val parent = TaskItem(
      id = "parent-1",
      title = "Proposal",
      category = "Personal",
      priority = TaskPriority.LOW.name,
      subtasks = listOf(scheduledSub, recurringSub, unscheduledSub),
    )

    val projected = TaskMetricsCalculator.projectSubtaskEntries(listOf(parent))
    assertEquals(listOf("sub-due", "sub-rec"), projected.map { it.subtask.id })
    assertEquals(TaskPriority.HIGH, projected[0].priority)
    assertEquals("Work", projected[0].category)
    assertEquals(TaskPriority.LOW, projected[1].priority)
    assertEquals("Personal", projected[1].category)

    val blockNotes = TaskMetricsCalculator.formatNotesForSubtaskBlock(parent, scheduledSub)
    assertTrue(blockNotes.contains("Export PDF first"))
    assertTrue(blockNotes.contains("Subtask of: Proposal"))

    val byDay = TaskMetricsCalculator.buildCalendarSubtasksByDay(listOf(parent), todayKey)
    assertTrue(byDay[tomorrowKey]?.any { it.subtask.id == "sub-due" } == true)
    assertTrue(byDay[todayKey]?.any { it.subtask.id == "sub-rec" } == true)
    assertTrue(byDay[tomorrowKey]?.any { it.subtask.id == "sub-rec" } == true)
  }

  @Test
  fun weeklySnapshotAndSundayFirstWeekMath_matchDesktop5be685b() {
    // 2026-12-22 is Tuesday; Sun-Sat week is 2026-12-20 .. 2026-12-26
    // Last completed Sun-Sat week is 2026-12-13 .. 2026-12-19
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 22, 10, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val tuesdayMillis = cal.timeInMillis
    val tuesdayKey = com.example.ui.screens.CalendarDayKey(2026, Calendar.DECEMBER, 22)
    assertEquals(2, tuesdayKey.weekdaySundayFirst())
    assertEquals(0, com.example.ui.screens.CalendarDayKey(2026, Calendar.DECEMBER, 20).weekdaySundayFirst())
    assertEquals(6, com.example.ui.screens.CalendarDayKey(2026, Calendar.DECEMBER, 26).weekdaySundayFirst())

    assertEquals("2026-12-20", TaskMetricsCalculator.getWeekStartSundayKey("2026-12-22"))
    assertEquals("2026-12-26", TaskMetricsCalculator.getWeekEndSaturdayKey("2026-12-22"))
    val lastRange = TaskMetricsCalculator.getLastCompletedWeekRange(tuesdayMillis)
    assertEquals("2026-12-13", lastRange.weekStartKey)
    assertEquals("2026-12-19", lastRange.weekEndKey)
    assertTrue(TaskMetricsCalculator.formatWeekRangeLabel(lastRange.weekStartKey, lastRange.weekEndKey).contains("Dec"))

    // Category display normalizes legacy "General" to "Daily"
    assertEquals(
      "Daily",
      TaskMetricsCalculator.formatTaskCategoryDisplay("General", com.example.data.model.TaskType.GENERAL.name),
    )

    // todayTotal == 0 -> 0% completion rate
    val emptyMetrics = TaskMetricsCalculator.computeDashboardMetrics(emptyList(), tuesdayMillis)
    assertEquals(0, emptyMetrics.todayPercentage)

    // Build snapshot for 2026-12-13 .. 2026-12-19
    val doneLastWeekCal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 15, 14, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val doneTask = TaskItem(
      id = "t-done-wk",
      title = "Finish report",
      category = "Work",
      completed = true,
      completedAtMillis = doneLastWeekCal.timeInMillis,
    )
    val overdueTask = TaskItem(
      id = "t-over-wk",
      title = "Renew license",
      category = "Admin",
      completed = false,
      dueAtMillis = doneLastWeekCal.timeInMillis,
    )
    val dailyTask = TaskItem(
      id = "t-daily-wk",
      title = "Walk",
      taskType = com.example.data.model.TaskType.GENERAL.name,
      category = "Daily",
      dailyLogs = listOf(
        com.example.data.model.DailyTaskLogEntry(dayKey = "2026-12-13", completed = true, note = "30m"),
        com.example.data.model.DailyTaskLogEntry(dayKey = "2026-12-14", completed = true),
      ),
    )
    val block = com.example.data.model.TimeBlockItem(
      id = "b-wk",
      title = "Deep Work",
      dayKey = "2026-12-15",
      startMinuteOfDay = 540,
      durationMinutes = 90,
      completed = true,
    )
    val journal = com.example.data.model.JournalEntryItem(
      id = "j-wk",
      dayKey = "2026-12-16",
      title = "Good rhythm",
      content = "Steady progress",
    )

    val result = TaskMetricsCalculator.buildWeeklyProgressSnapshot(
      tasks = listOf(doneTask, overdueTask, dailyTask),
      blocks = listOf(block),
      journalEntries = listOf(journal),
      weekStartKey = lastRange.weekStartKey,
      weekEndKey = lastRange.weekEndKey,
      userId = "u1",
      nowMillis = tuesdayMillis,
    )
    assertTrue(result.hasMeaningfulData)
    assertEquals(1, result.snapshot.stats.completedTasksCount)
    assertEquals(1, result.snapshot.stats.overdueTasksCount)
    assertEquals(2, result.snapshot.stats.dailyCheckInsCount)
    assertEquals(90, result.snapshot.stats.focusedMinutes)
    assertEquals(1, result.snapshot.stats.reflectionsCount)
    assertTrue("t-done-wk" in result.archivedTaskIds)
    assertTrue("t-over-wk" in result.archivedTaskIds)
    assertTrue("t-daily-wk" !in result.archivedTaskIds)

    val md = TaskMetricsCalculator.formatWeeklySnapshotMarkdown(result.snapshot)
    assertTrue(md.contains("Finish report"))
    assertTrue(md.contains("Renew license"))
    assertTrue(md.contains("Walk"))

    // Calendar tasks index: daily future omitted by default, repeats capped at 14 days
    val todayKey = com.example.ui.screens.CalendarDayKey(2026, Calendar.DECEMBER, 22)
    val repeatTask = TaskItem(
      id = "t-rep",
      title = "Standup",
      dailyReminderEnabled = true,
      completed = false,
    )
    val indexDefault = com.example.ui.screens.buildCalendarTasksIndex(listOf(dailyTask, repeatTask), todayKey, includeDailyFuture = false)
    assertTrue(indexDefault.tasksFor(todayKey).any { it.id == "t-daily-wk" })
    assertTrue(indexDefault.tasksFor(todayKey.shiftDays(3)).none { it.id == "t-daily-wk" })
    assertTrue(indexDefault.tasksFor(com.example.ui.screens.CalendarDayKey(2026, Calendar.DECEMBER, 13)).any { it.id == "t-daily-wk" })
    assertTrue(indexDefault.tasksFor(todayKey.shiftDays(14)).any { it.id == "t-rep" })
    assertTrue(indexDefault.tasksFor(todayKey.shiftDays(15)).none { it.id == "t-rep" })

    val indexFuture = com.example.ui.screens.buildCalendarTasksIndex(listOf(dailyTask), todayKey, includeDailyFuture = true)
    assertTrue(indexFuture.tasksFor(todayKey.shiftDays(3)).any { it.id == "t-daily-wk" })
  }

  @Test
  fun nextAvailableStartMinute_clampsToDayStartMinute() {
    val free = com.example.data.model.TimeBlockTimelineLayout.nextAvailableStartMinute(
      dayBlocks = emptyList(),
      preferredStartMinute = 300, // 5:00 AM
      durationMinutes = 60,
      dayStartMinute = 480,       // 8:00 AM
    )
    assertEquals(480, free)
  }

  @Test
  fun milestoneCalculator_andSyncMergeEngine_matchDesktop87bc8a7() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 22, 10, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val now = cal.timeInMillis
    val m1 = com.example.data.model.AimMilestoneItem(
      id = "m1",
      title = "Design",
      completed = true,
      notes = "Wireframes signed off",
      targetDateKey = "2026-12-10",
      completedAtMillis = now - 86_400_000L * 2,
    )
    val m2 = com.example.data.model.AimMilestoneItem(
      id = "m2",
      title = "Build",
      completed = false,
      targetDateKey = "2026-12-30",
    )
    val aim = com.example.data.model.AimItem(
      id = "aim-1",
      title = "App v2",
      milestones = listOf(m1, m2),
    )

    // Task linked to both aim-1 and m2 must NOT be double-counted in AimProgressMetrics
    val tasks = listOf(
      TaskItem(
        id = "t-m2",
        title = "Implement screens",
        aimId = "aim-1",
        milestoneId = "m2",
        completed = false,
        subtasks = listOf(
          com.example.data.model.SubtaskItem("s1", "Home", completed = true),
          com.example.data.model.SubtaskItem("s2", "Settings", completed = false),
        ),
      ),
      TaskItem(
        id = "t-aim-only",
        title = "Write release notes",
        aimId = "aim-1",
        milestoneId = null,
        completed = true,
        completedAtMillis = now - 3_600_000L,
      ),
    )
    val blocks = listOf(
      com.example.data.model.TimeBlockItem(
        id = "b1",
        title = "Coding",
        dayKey = "2026-12-22",
        startMinuteOfDay = 540,
        durationMinutes = 60,
        linkedTaskId = "t-m2",
        completed = true,
      ),
    )
    val journals = listOf(
      com.example.data.model.JournalEntryItem(
        id = "j1",
        dayKey = "2026-12-21",
        title = "UI halfway done",
        content = "Good momentum",
        aimId = "aim-1",
        milestoneId = "m2",
        progressPercent = 50,
      ),
    )

    val m2Progress = com.example.viewmodel.MilestoneCalculator.computeMilestoneProgress(
      milestone = m2,
      tasks = tasks,
      blocks = blocks,
      journalEntries = journals,
      nowMillis = now,
    )
    assertEquals(1, m2Progress.totalTasks)
    assertEquals(1, m2Progress.doneSubtasks)
    assertEquals(2, m2Progress.totalSubtasks)
    assertEquals(60, m2Progress.completedMinutes)
    assertEquals(1, m2Progress.logCount)
    assertEquals(50, m2Progress.latestProgressPercent)
    assertEquals(50, m2Progress.progressPercent)

    val aimProgress = com.example.viewmodel.MilestoneCalculator.computeAimProgressWithMilestones(
      aim = aim,
      tasks = tasks,
      blocks = blocks,
      journalEntries = journals,
      nowMillis = now,
    )
    assertEquals(1, aimProgress.doneMilestones)
    assertEquals(2, aimProgress.totalMilestones)
    assertEquals(1, aimProgress.completedTasks)
    assertEquals(1, aimProgress.activeTasks)
    assertEquals(60, aimProgress.completedMinutes)

    val timeline = com.example.viewmodel.MilestoneCalculator.buildMilestoneTimeline(
      milestone = m1,
      tasks = tasks,
      journalEntries = journals,
    )
    assertTrue(timeline.any { it.kind == com.example.viewmodel.MilestoneTimelineEventKind.MILESTONE_DONE })

    val timelineM2 = com.example.viewmodel.MilestoneCalculator.buildMilestoneTimeline(
      milestone = m2,
      tasks = tasks,
      journalEntries = journals,
    )
    assertTrue(timelineM2.any { it.kind == com.example.viewmodel.MilestoneTimelineEventKind.JOURNAL })

    // SyncMergeEngine preserves local milestone metadata, task.milestoneId, and journal progressPercent
    val tOld = com.google.firebase.Timestamp(java.util.Date(1_000_000L))
    val tNew = com.google.firebase.Timestamp(java.util.Date(2_000_000L))
    val localTask = TaskItem(id = "t-sync", title = "Sync me", aimId = "aim-1", milestoneId = "m2", updatedAt = tOld)
    val remoteTask = TaskItem(id = "t-sync", title = "Sync me v2", aimId = "aim-1", milestoneId = null, updatedAt = tNew)
    val localJournal = com.example.data.model.JournalEntryItem(
      id = "j-sync",
      dayKey = "2026-12-22",
      title = "Log",
      aimId = "aim-1",
      milestoneId = "m2",
      progressPercent = 40,
      updatedAt = tOld,
    )
    val remoteJournal = com.example.data.model.JournalEntryItem(
      id = "j-sync",
      dayKey = "2026-12-22",
      title = "Log v2",
      aimId = null,
      milestoneId = null,
      progressPercent = null,
      updatedAt = tNew,
    )
    val remoteAim = aim.copy(
      milestones = listOf(
        com.example.data.model.AimMilestoneItem(id = "m1", title = "Design", completed = true, notes = "", targetDateKey = null, completedAtMillis = null),
        com.example.data.model.AimMilestoneItem(id = "m2", title = "Build", completed = false, notes = "", targetDateKey = null, completedAtMillis = null),
      ),
      updatedAt = tNew,
    )

    val plan = com.example.sync.SyncMergeEngine.computeMergePlan(
      localTasks = listOf(localTask),
      localBlocks = emptyList(),
      localJournalEntries = listOf(localJournal),
      localAims = listOf(aim.copy(updatedAt = tOld)),
      localTombstones = com.example.sync.TombstoneSnapshot(),
      remotePayload = com.example.sync.SyncPayloadDto(
        tasks = listOf(remoteTask),
        journalEntries = listOf(remoteJournal),
        aims = listOf(remoteAim),
      ),
    )

    assertEquals("m2", plan.tasks.upsertsFromRemote.single().item.milestoneId)
    val mergedJ = plan.journalEntries.upsertsFromRemote.single().item
    assertEquals("aim-1", mergedJ.aimId)
    assertEquals("m2", mergedJ.milestoneId)
    assertEquals(40, mergedJ.progressPercent)
    val mergedM1 = plan.aims.upsertsFromRemote.single().item.milestones.first { it.id == "m1" }
    assertEquals("Wireframes signed off", mergedM1.notes)
    assertEquals("2026-12-10", mergedM1.targetDateKey)
    assertEquals(m1.completedAtMillis, mergedM1.completedAtMillis)
  }

  @Test
  fun taskProgressJournals_aimWorkspaceAndManualActive_matchDesktopParity() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 22, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val now = cal.timeInMillis
    val todayKey = "2026-12-22"

    // 1. isAimInternalTask & isTaskToday with manualActive
    val plainUndated = TaskItem(id = "t-plain", title = "Backlog idea", dueAtMillis = null, manualActive = false)
    val activeUndated = TaskItem(id = "t-active", title = "Focus today", dueAtMillis = null, manualActive = true)
    val aimOnlyTask = TaskItem(id = "t-aim-only", title = "Internal aim step", aimId = "a1", aimOnly = true, manualActive = true)
    val milestoneTask = TaskItem(id = "t-ms", title = "Milestone step", aimId = "a1", milestoneId = "m1", dueAtMillis = now)
    val promotedAimTask = TaskItem(id = "t-promoted", title = "Promoted step", aimId = "a1", aimOnly = false, milestoneId = null, manualActive = true)

    assertTrue(!TaskMetricsCalculator.isAimInternalTask(plainUndated))
    assertTrue(TaskMetricsCalculator.isAimInternalTask(aimOnlyTask))
    assertTrue(TaskMetricsCalculator.isAimInternalTask(milestoneTask))
    assertTrue(!TaskMetricsCalculator.isAimInternalTask(promotedAimTask))

    assertTrue(!TaskMetricsCalculator.isTaskToday(plainUndated, now))
    assertTrue(TaskMetricsCalculator.isTaskToday(activeUndated, now))

    // 2. Task progress journal metrics, counts, timeline, and calendar
    val taskWithSub = TaskItem(
      id = "t-prog",
      title = "Write spec",
      aimId = "a1",
      dueAtMillis = now + 2 * 86_400_000L,
      createdAt = com.google.firebase.Timestamp(java.util.Date(now - 3 * 86_400_000L)),
      completed = false,
      subtasks = listOf(
        com.example.data.model.SubtaskItem(id = "s1", title = "Outline", completed = true, completedAtMillis = now - 3_600_000L),
        com.example.data.model.SubtaskItem(id = "s2", title = "Draft", completed = false),
      ),
    )
    val taskJournals = listOf(
      com.example.data.model.JournalEntryItem(
        id = "jt1",
        dayKey = todayKey,
        title = "Halfway drafted",
        content = "Good flow",
        aimId = "a1",
        taskId = "t-prog",
        subtaskId = null,
        progressPercent = 60,
      ),
      com.example.data.model.JournalEntryItem(
        id = "js1",
        dayKey = "2026-12-21",
        title = "Outline locked",
        content = "Ready to draft",
        aimId = "a1",
        taskId = "t-prog",
        subtaskId = "s1",
        progressPercent = 100,
      ),
      com.example.data.model.JournalEntryItem(
        id = "jd1",
        dayKey = todayKey,
        title = "Evening reflection",
        content = "Quiet day",
      ),
    )
    val blocks = listOf(
      com.example.data.model.TimeBlockItem(
        id = "b-prog",
        title = "Spec writing",
        dayKey = todayKey,
        startMinuteOfDay = 600,
        durationMinutes = 90,
        aimId = "a1",
        linkedTaskId = "t-prog",
        completed = true,
      ),
    )

    assertEquals(1, com.example.viewmodel.TaskProgressJournalCalculator.getTaskJournalLogCount(taskJournals, "t-prog", null))
    assertEquals(1, com.example.viewmodel.TaskProgressJournalCalculator.getTaskJournalLogCount(taskJournals, "t-prog", "s1"))
    assertEquals(0, com.example.viewmodel.TaskProgressJournalCalculator.getTaskJournalLogCount(taskJournals, "t-prog", "s2"))

    val progress = com.example.viewmodel.TaskProgressJournalCalculator.computeTaskJournalProgress(
      task = taskWithSub,
      subtask = null,
      blocks = blocks,
      journalEntries = taskJournals,
      nowMillis = now,
      targetDayKey = todayKey,
    )
    assertEquals(90, progress.completedMinutes)
    assertEquals(1, progress.logCount)
    assertEquals(1, progress.childLogCount)
    assertEquals(60, progress.latestProgressPercent)
    assertEquals(1, progress.doneSteps)
    assertEquals(2, progress.totalSteps)

    val taskTimeline = com.example.viewmodel.TaskProgressJournalCalculator.buildTaskJournalTimeline(
      task = taskWithSub,
      subtask = null,
      journalEntries = taskJournals,
    )
    assertTrue(taskTimeline.size >= 2)

    val taskCal = com.example.viewmodel.TaskProgressJournalCalculator.buildTaskCalendarMonthData(
      task = taskWithSub,
      subtask = null,
      blocks = blocks,
      journalEntries = taskJournals,
      monthAnchorKey = todayKey,
      selectedDayKey = todayKey,
      nowMillis = now,
    )
    assertTrue(taskCal.cells.isNotEmpty())
    assertTrue(taskCal.monthLoggedDaysCount >= 1)

    // 3. AimAndCalendarCalculators: Aim timeline, journal allotment, completed items for day
    val aim = com.example.data.model.AimItem(
      id = "a1",
      title = "Launch V2",
      status = com.example.data.model.AimStatus.COMPLETED.name,
      completedAtMillis = now,
      milestones = listOf(
        com.example.data.model.AimMilestoneItem(
          id = "m1",
          title = "Spec",
          completed = true,
          completedAtMillis = now - 86_400_000L,
        ),
      ),
    )
    val aimTimeline = com.example.viewmodel.AimAndCalendarCalculators.buildAimTimeline(
      aim = aim,
      tasks = listOf(taskWithSub, milestoneTask),
      journalEntries = taskJournals,
    )
    assertTrue(aimTimeline.any { it.kind == com.example.viewmodel.AimTimelineEventKind.AIM_ACHIEVED })
    assertTrue(aimTimeline.any { it.kind == com.example.viewmodel.AimTimelineEventKind.MILESTONE_DONE })

    val allotment = com.example.viewmodel.AimAndCalendarCalculators.buildJournalAllotmentMonthData(
      entries = taskJournals,
      tasks = listOf(taskWithSub),
      blocks = blocks,
      monthAnchorKey = todayKey,
      selectedDayKey = todayKey,
      nowMillis = now,
    )
    assertEquals(1, allotment.monthReflectionsCount)
    assertEquals(2, allotment.monthTaskLogsCount)
    assertEquals(90, allotment.monthBlockMinutes)

    val completedTaskToday = TaskItem(
      id = "t-done-today",
      title = "Ship build",
      completed = true,
      completedAtMillis = now,
    )
    val completedDay = com.example.viewmodel.AimAndCalendarCalculators.buildCompletedItemsForDay(
      tasks = listOf(completedTaskToday, taskWithSub),
      dayKey = todayKey,
    )
    assertEquals(1, completedDay.completedTasks.size)
    assertEquals("t-done-today", completedDay.completedTasks.single().id)
    assertEquals(1, completedDay.completedSubtasks.size)
    assertEquals("s1", completedDay.completedSubtasks.single().subtask.id)

    // 4. SyncMergeEngine preserves local journal taskId/subtaskId and progressPercent when IDs match
    val tOld = com.google.firebase.Timestamp(java.util.Date(1_000_000L))
    val tNew = com.google.firebase.Timestamp(java.util.Date(2_000_000L))
    val localJ = com.example.data.model.JournalEntryItem(
      id = "j-task-sync",
      dayKey = todayKey,
      title = "Old",
      taskId = "t-prog",
      subtaskId = "s1",
      progressPercent = 75,
      updatedAt = tOld,
    )
    val remoteJ = com.example.data.model.JournalEntryItem(
      id = "j-task-sync",
      dayKey = todayKey,
      title = "New",
      taskId = null,
      subtaskId = null,
      progressPercent = null,
      updatedAt = tNew,
    )
    val plan = com.example.sync.SyncMergeEngine.computeMergePlan(
      localTasks = emptyList(),
      localBlocks = emptyList(),
      localJournalEntries = listOf(localJ),
      localAims = emptyList(),
      localTombstones = com.example.sync.TombstoneSnapshot(),
      remotePayload = com.example.sync.SyncPayloadDto(journalEntries = listOf(remoteJ)),
    )
    val merged = plan.journalEntries.upsertsFromRemote.single().item
    assertEquals("t-prog", merged.taskId)
    assertEquals("s1", merged.subtaskId)
    assertEquals(75, merged.progressPercent)
  }

  @Test
  fun taskTreeCalculator_nestingProgressCycleRejectionReparentFlattenAndReorder() {
    val tBase = com.google.firebase.Timestamp(java.util.Date(1_000_000L))
    val root = TaskItem(
      id = "t-root",
      title = "Launch App",
      aimId = "aim-1",
      milestoneId = "m-1",
      completed = true,
      sortOrder = 0,
      createdAt = tBase,
    )
    val childA = TaskItem(
      id = "t-child-a",
      title = "Build UI",
      aimId = "aim-1",
      milestoneId = "m-1",
      parentTaskId = "t-root",
      completed = false,
      sortOrder = 1,
      createdAt = tBase,
    )
    val childB = TaskItem(
      id = "t-child-b",
      title = "Write Tests",
      aimId = "aim-1",
      milestoneId = "m-1",
      parentTaskId = "t-root",
      completed = true,
      sortOrder = 0,
      createdAt = tBase,
    )
    val grandChild = TaskItem(
      id = "t-grand",
      title = "Fix spacing",
      aimId = "aim-1",
      milestoneId = "m-1",
      parentTaskId = "t-child-a",
      completed = false,
      sortOrder = 0,
      createdAt = tBase,
    )
    val targetCompletedParent = TaskItem(
      id = "t-done-parent",
      title = "Done Bucket",
      aimId = "aim-2",
      milestoneId = "m-2",
      completed = true,
      sortOrder = 0,
      createdAt = tBase,
    )
    val allTasks = listOf(root, childA, childB, grandChild, targetCompletedParent)

    val childrenMap = com.example.viewmodel.TaskTreeCalculator.buildChildrenMap(allTasks)
    val progress = com.example.viewmodel.TaskTreeCalculator.getTaskTreeProgress(root, childrenMap)
    assertEquals(1, progress.directDone)
    assertEquals(2, progress.directTotal)
    assertEquals(1, progress.subtreeDone)
    assertEquals(3, progress.subtreeTotal)
    assertTrue(progress.hasIncompleteChildren)
    assertTrue(progress.hasIncompleteAny)

    // Cycle rejection: cannot move root inside its own grandchild
    val cyclePlan = com.example.viewmodel.TaskTreeCalculator.buildReparentPlan(
      sourceTask = root,
      target = com.example.viewmodel.TaskTreeCalculator.let {
        com.example.viewmodel.ReparentTarget.ChildTask(
          parentTaskId = "t-grand",
          aimId = "aim-1",
          milestoneId = "m-1",
        )
      },
      allTasks = allTasks,
      allJournalEntries = emptyList(),
      allBlocks = emptyList(),
    )
    assertTrue(!cyclePlan.valid)
    assertTrue(cyclePlan.errorMessage?.contains("itself") == true)

    // Reparent childA (with incomplete grandChild) under completed targetCompletedParent in aim-2/m-2
    val linkedJournal = com.example.data.model.JournalEntryItem(
      id = "j-grand",
      dayKey = "2026-12-22",
      title = "Spacing check",
      taskId = "t-grand",
      aimId = "aim-1",
      milestoneId = "m-1",
    )
    val linkedBlock = com.example.data.model.TimeBlockItem(
      id = "b-child-a",
      title = "UI Sprint",
      dayKey = "2026-12-22",
      startMinuteOfDay = 600,
      durationMinutes = 60,
      linkedTaskId = "t-child-a",
      aimId = "aim-1",
    )
    val movePlan = com.example.viewmodel.TaskTreeCalculator.buildReparentPlan(
      sourceTask = childA,
      target = com.example.viewmodel.ReparentTarget.ChildTask(
        parentTaskId = "t-done-parent",
        aimId = "aim-2",
        milestoneId = "m-2",
      ),
      allTasks = allTasks,
      allJournalEntries = listOf(linkedJournal),
      allBlocks = listOf(linkedBlock),
    )
    assertTrue(movePlan.valid)
    assertEquals(1, movePlan.descendantCount)
    assertEquals(1, movePlan.reopenedAncestorCount)
    val grandPatch = movePlan.taskUpdates.first { it.taskId == "t-grand" }
    assertEquals("aim-2", grandPatch.aimId)
    assertEquals("m-2", grandPatch.milestoneId)
    val ancestorPatch = movePlan.taskUpdates.first { it.taskId == "t-done-parent" }
    assertTrue(ancestorPatch.reopen)
    assertEquals("j-grand", movePlan.journalUpdates.single().entryId)
    assertEquals("aim-2", movePlan.journalUpdates.single().aimId)
    assertEquals("m-2", movePlan.journalUpdates.single().milestoneId)
    assertEquals("b-child-a", movePlan.blockUpdates.single().blockId)
    assertEquals("aim-2", movePlan.blockUpdates.single().aimId)

    // Flatten with filter preserves ancestor chain and marks ancestor-only rows
    val filteredRows = com.example.viewmodel.TaskTreeCalculator.flattenVisibleTree(
      scopeTasks = allTasks,
      matchedIds = setOf("t-grand"),
      expandedIds = emptySet(),
      autoExpandAllWhenFiltered = true,
    )
    assertEquals(listOf("t-root", "t-child-a", "t-grand"), filteredRows.map { it.task.id })
    assertTrue(filteredRows[0].isAncestorMatchOnly)
    assertTrue(filteredRows[1].isAncestorMatchOnly)
    assertTrue(!filteredRows[2].isAncestorMatchOnly)
    assertEquals(2, filteredRows[2].depth)

    // Sibling reorder updates
    val reordered = com.example.viewmodel.TaskTreeCalculator.computeSiblingReorderUpdates(
      orderedSiblingIds = listOf("a", "b", "c"),
      taskId = "c",
      moveUp = true,
    )
    assertEquals(listOf("a" to 0, "c" to 1, "b" to 2), reordered)
  }

  @Test
  fun dayJournalSnapshot_groupsAllFourLogBucketsAndDailyCheckIns() {
    val dayKey = "2026-12-22"
    val aim = com.example.data.model.AimItem(
      id = "aim-1",
      title = "Launch V2",
      milestones = listOf(com.example.data.model.AimMilestoneItem(id = "m-1", title = "Beta", completed = false)),
    )
    val standardTask = TaskItem(
      id = "t-1",
      title = "Ship UI",
      aimId = "aim-1",
      subtasks = listOf(com.example.data.model.SubtaskItem(id = "s-1", title = "Icons", completed = false)),
    )
    val dailyTask = TaskItem(
      id = "d-1",
      title = "Hydrate",
      taskType = com.example.data.model.TaskType.GENERAL.name,
      dailyLogs = listOf(
        com.example.data.model.DailyTaskLogEntry(dayKey = dayKey, note = "2L water", completed = true),
      ),
    )
    val entries = listOf(
      com.example.data.model.JournalEntryItem(id = "j-main", dayKey = dayKey, title = "Daily Note"),
      com.example.data.model.JournalEntryItem(id = "j-aim", dayKey = dayKey, title = "Aim Note", aimId = "aim-1", milestoneId = "m-1"),
      com.example.data.model.JournalEntryItem(id = "j-task", dayKey = dayKey, title = "Task Note", taskId = "t-1"),
      com.example.data.model.JournalEntryItem(id = "j-sub", dayKey = dayKey, title = "Subtask Note", taskId = "t-1", subtaskId = "s-1"),
      com.example.data.model.JournalEntryItem(id = "j-other-day", dayKey = "2026-12-21", title = "Yesterday"),
    )

    val snapshot = com.example.viewmodel.AimAndCalendarCalculators.buildDayJournalData(
      dayKey = dayKey,
      tasks = listOf(standardTask, dailyTask),
      journalEntries = entries,
      aims = listOf(aim),
    )
    assertEquals(listOf("j-main"), snapshot.mainReflections.map { it.id })
    assertEquals(listOf("j-aim"), snapshot.aimAndMilestoneLogs.map { it.entry.id })
    assertEquals("m-1", snapshot.aimAndMilestoneLogs.single().milestone?.id)
    assertEquals(listOf("j-task"), snapshot.taskLogs.map { it.entry.id })
    assertEquals(listOf("j-sub"), snapshot.subtaskLogs.map { it.entry.id })
    assertEquals("s-1", snapshot.subtaskLogs.single().subtask?.id)
    assertEquals(1, snapshot.dailyDoneCount)
    assertEquals(1, snapshot.dailyTotalCount)
    assertEquals("2L water", snapshot.dailyTasks.single().note)
  }

  @Test
  fun journalCustomMood_normalizesResolvesAndMatchesSearch() {
    assertEquals(
      "Grateful & calm",
      com.example.data.model.JournalMood.normalizeCustomLabel("  grateful   & calm  "),
    )
    assertEquals(
      "Energized",
      com.example.data.model.JournalMood.resolveLabel(com.example.data.model.JournalMood.OTHER, "Energized"),
    )
    assertEquals(
      "Other",
      com.example.data.model.JournalMood.resolveLabel(com.example.data.model.JournalMood.OTHER, "  "),
    )
    assertEquals(
      "Calm",
      com.example.data.model.JournalMood.resolveLabel(com.example.data.model.JournalMood.CALM, "Ignored"),
    )

    val customEntry = com.example.data.model.JournalEntryItem(
      id = "j-custom",
      dayKey = "2026-12-22",
      title = "Evening notes",
      content = "Quiet walk",
      mood = com.example.data.model.JournalMood.OTHER.name,
      customMood = "Determined",
    )
    assertEquals("Determined", customEntry.resolvedMoodLabel)

    val matched = com.example.data.model.JournalMetricsCalculator.filterAndSortEntries(
      entries = listOf(customEntry),
      searchQuery = "determin",
    )
    assertEquals(listOf("j-custom"), matched.map { it.id })
  }

  @Test
  fun motivationItem_capsSortsAndSanitizesImageSources() {
    fun ts(ms: Long) = com.google.firebase.Timestamp(java.util.Date(ms))
    val m1 = com.example.data.model.MotivationItem(id = "m1", title = "One", slotOrder = 0, createdAt = ts(100), updatedAt = ts(100))
    val m2 = com.example.data.model.MotivationItem(id = "m2", title = "Two", slotOrder = 2, createdAt = ts(200), updatedAt = ts(400))
    val m3 = com.example.data.model.MotivationItem(id = "m3", title = "Three", slotOrder = 1, createdAt = ts(300), updatedAt = ts(300))
    val m4 = com.example.data.model.MotivationItem(id = "m4", title = "Four", slotOrder = 0, createdAt = ts(400), updatedAt = ts(500))

    val capped = com.example.data.model.MotivationItem.capAndSort(listOf(m1, m2, m3, m4))
    // Keeps newest 3 by updatedAt (m4=500, m2=400, m3=300), then sorts by slotOrder asc (m4:0, m3:1, m2:2)
    assertEquals(listOf("m4", "m3", "m2"), capped.map { it.id })

    assertEquals(
      "data:image/png;base64,iVBORw0KGgo=",
      com.example.data.model.MotivationItem.sanitizeImageDataUrl("data:image/png;base64,iVBORw0KGgo="),
    )
    assertEquals(
      null,
      com.example.data.model.MotivationItem.sanitizeImageDataUrl("javascript:alert(1)"),
    )
    assertEquals(
      "https://example.com/photo.jpg",
      com.example.data.model.MotivationItem.sanitizeImageUrl(" https://example.com/photo.jpg "),
    )
    assertEquals(
      null,
      com.example.data.model.MotivationItem.sanitizeImageUrl("ftp://example.com/photo.jpg"),
    )
  }

  @Test
  fun syncMergeEngine_preservesTreeSortOrderCustomMoodAndCapsMotivationsWithEvictions() {
    val tOld = com.google.firebase.Timestamp(java.util.Date(1_000_000L))
    val tMid = com.google.firebase.Timestamp(java.util.Date(2_000_000L))
    val tNew = com.google.firebase.Timestamp(java.util.Date(3_000_000L))

    val localTask = TaskItem(id = "t-tree", title = "Old", parentTaskId = "t-parent", sortOrder = 4, updatedAt = tOld)
    val remoteTask = TaskItem(id = "t-tree", title = "New", parentTaskId = null, sortOrder = null, updatedAt = tNew)

    val localJ = com.example.data.model.JournalEntryItem(
      id = "j-mood",
      dayKey = "2026-12-22",
      title = "Old",
      mood = com.example.data.model.JournalMood.OTHER.name,
      customMood = "Steady",
      updatedAt = tOld,
    )
    val remoteJ = com.example.data.model.JournalEntryItem(
      id = "j-mood",
      dayKey = "2026-12-22",
      title = "New",
      mood = com.example.data.model.JournalMood.OTHER.name,
      customMood = null,
      updatedAt = tNew,
    )

    val mKeepOld = com.example.data.model.MotivationItem(id = "m-evict", title = "Oldest", slotOrder = 0, updatedAt = tOld)
    val mLocalMid = com.example.data.model.MotivationItem(id = "m-2", title = "Two", slotOrder = 1, updatedAt = tMid)
    val mRemoteNew1 = com.example.data.model.MotivationItem(id = "m-3", title = "Three", slotOrder = 2, updatedAt = tNew)
    val mRemoteNew2 = com.example.data.model.MotivationItem(
      id = "m-4",
      title = "Four",
      slotOrder = 0,
      updatedAt = com.google.firebase.Timestamp(java.util.Date(4_000_000L)),
    )
    val mDeleted = com.example.data.model.MotivationItem(id = "m-del", title = "Deleted", slotOrder = 1, updatedAt = tOld)

    val plan = com.example.sync.SyncMergeEngine.computeMergePlan(
      localTasks = listOf(localTask),
      localBlocks = emptyList(),
      localJournalEntries = listOf(localJ),
      localMotivations = listOf(mKeepOld, mLocalMid, mDeleted),
      localTombstones = com.example.sync.TombstoneSnapshot(
        deletedMotivations = mapOf("m-del" to 5_000_000L),
      ),
      remotePayload = com.example.sync.SyncPayloadDto(
        tasks = listOf(remoteTask),
        journalEntries = listOf(remoteJ),
        motivations = listOf(mRemoteNew1, mRemoteNew2),
      ),
    )

    val mergedTask = plan.tasks.upsertsFromRemote.single().item
    assertEquals("t-parent", mergedTask.parentTaskId)
    assertEquals(4, mergedTask.sortOrder)

    val mergedJ = plan.journalEntries.upsertsFromRemote.single().item
    assertEquals("Steady", mergedJ.customMood)

    assertEquals(3, plan.motivations.mergedItems.size)
    assertEquals(listOf("m-4", "m-2", "m-3"), plan.motivations.mergedItems.map { it.id })
    assertTrue("m-del" in plan.motivations.deletesLocally)
    assertTrue("m-evict" in plan.motivations.deletesLocally)
  }
}



