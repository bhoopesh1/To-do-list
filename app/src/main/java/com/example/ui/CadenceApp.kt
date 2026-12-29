package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.data.firebase.FirestoreProvider
import com.example.data.model.AimItem
import com.example.data.model.AppDestination
import com.example.data.model.JournalEntryItem
import com.example.data.model.LedgerEntryItem
import com.example.data.model.MotivationItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskFilterScope
import com.example.data.model.TaskItem
import com.example.data.model.ThemeMode
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.TimeBlockTimelineLayout
import com.example.data.model.UiState
import com.example.data.preferences.ConnectivityObserver
import com.example.data.model.TaskType
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.AimRepository
import com.example.data.repository.FirestoreAimDataSource
import com.example.data.repository.FirestoreJournalDataSource
import com.example.data.repository.FirestoreLedgerDataSource
import com.example.data.repository.FirestoreMotivationDataSource
import com.example.data.repository.FirestoreTaskDataSource
import com.example.data.repository.FirestoreTimeBlockDataSource
import com.example.data.repository.FirestoreWeeklySnapshotDataSource
import com.example.data.repository.GuestAimLocalDataSource
import com.example.data.repository.GuestJournalLocalDataSource
import com.example.data.repository.GuestLedgerLocalDataSource
import com.example.data.repository.GuestMotivationLocalDataSource
import com.example.data.repository.GuestTaskLocalDataSource
import com.example.data.repository.GuestTimeBlockLocalDataSource
import com.example.data.repository.GuestWeeklySnapshotLocalDataSource
import com.example.data.repository.JournalRepository
import com.example.data.repository.LedgerEntryDraft
import com.example.data.repository.LedgerRepository
import com.example.data.repository.MotivationRepository
import com.example.data.repository.TaskRepository
import com.example.data.repository.TimeBlockRepository
import com.example.data.repository.WeeklySnapshotRepository
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderScheduler
import com.example.sync.DesktopSyncCoordinator
import com.example.sync.DesktopSyncUiState
import com.example.sync.SyncTombstoneStore
import com.example.ui.screens.ActiveOverdueSheet
import com.example.ui.screens.ActiveOverdueSheetTab
import com.example.ui.screens.AimDetailScreen
import com.example.ui.screens.AimEditorSheet
import com.example.ui.screens.AimsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DayJournalScreen
import com.example.ui.screens.DesktopSyncSheet
import com.example.ui.screens.JournalEditorSheet
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.JournalSubTab
import com.example.ui.screens.LedgerEntrySheet
import com.example.ui.screens.MilestoneDetailScreen
import com.example.ui.screens.MotivationEditorSheet
import com.example.ui.screens.MotivationScreen
import com.example.ui.screens.MoveTaskSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubtaskEditorSheet
import com.example.ui.screens.TaskEditorSheet
import com.example.ui.screens.TaskProgressJournalScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TimeBlockEditorSheet
import com.example.ui.screens.TimeBlockSettingsSheet
import com.example.ui.screens.TimeBlockingScreen
import com.example.ui.screens.WeeklyCompletedSheet
import com.example.ui.theme.CadenceTheme
import com.example.viewmodel.AimEvent
import com.example.viewmodel.AimViewModel
import com.example.viewmodel.JournalEvent
import com.example.viewmodel.JournalViewModel
import com.example.viewmodel.LedgerEvent
import com.example.viewmodel.LedgerViewModel
import com.example.viewmodel.MilestoneCalculator
import com.example.viewmodel.MotivationEvent
import com.example.viewmodel.MotivationViewModel
import com.example.viewmodel.PlannerEvent
import com.example.viewmodel.PreferencesViewModel
import com.example.viewmodel.ReminderSyncBridge
import com.example.viewmodel.TaskMetricsCalculator
import com.example.viewmodel.TaskPlannerViewModel
import com.example.viewmodel.TimeBlockEvent
import com.example.viewmodel.TimeBlockViewModel
import com.example.viewmodel.WeeklySnapshotViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

@Composable
fun CadenceApp(
  deepLinkDestination: AppDestination? = null,
  deepLinkTaskId: String? = null,
  onDeepLinkConsumed: () -> Unit = {},
) {
  val context = LocalContext.current
  val appContext = context.applicationContext
  val prefsRepo = remember(appContext) { PreferencesRepository(appContext) }

  val preferencesViewModel: PreferencesViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        PreferencesViewModel(
          appContext = app.applicationContext,
          preferencesRepository = PreferencesRepository(app.applicationContext),
        )
      }
    },
  )

  val themeMode by preferencesViewModel.themeMode.collectAsStateWithLifecycle()
  val isGuestModeOrNull by preferencesViewModel.isGuestModeOrNull.collectAsStateWithLifecycle()

  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val prefsLoaded = isGuestModeOrNull != null
  LaunchedEffect(prefsLoaded) {
    if (isGuestModeOrNull == false) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        onUnauthenticated = {},
        scope = scope,
      )
    }
  }

  // If user signs in with Google after using Guest Mode, migrate local guest Aims -> Tasks -> TimeBlocks -> Journal into Firestore
  LaunchedEffect(currentUser?.uid) {
    val uid = currentUser?.uid ?: return@LaunchedEffect
    prefsRepo.setGuestMode(false)
    val db = FirestoreProvider.getInstance(appContext)

    val guestAimStore = GuestAimLocalDataSource(appContext)
    val guestAims = guestAimStore.getAllAims()
    val guestAimIdToCloudId = mutableMapOf<String, String>()
    if (guestAims.isNotEmpty()) {
      val aimRepo = AimRepository(db)
      var migratedAllAims = true
      guestAims.forEach { aim ->
        val createResult = aimRepo.createAim(
          userId = uid,
          title = aim.title,
          description = aim.description,
          category = aim.category,
          horizon = aim.horizonTier,
          horizonYears = aim.customHorizonYears,
          status = aim.statusTier,
          targetAtMillis = aim.targetAtMillis,
          milestones = aim.milestones,
        )
        createResult.onSuccess { createdId ->
          guestAimIdToCloudId[aim.id] = createdId
        }.onFailure {
          migratedAllAims = false
        }
      }
      if (migratedAllAims) {
        guestAimStore.clearAllAims()
      }
    }

    val guestStore = GuestTaskLocalDataSource(appContext)
    val guestTasks = guestStore.getAllTasks()
    val guestTaskIdToCloudId = mutableMapOf<String, String>()
    if (guestTasks.isNotEmpty()) {
      val repo = TaskRepository(db)
      var migratedAll = true
      guestTasks.forEach { task ->
        val remappedAimId = task.aimId?.let { guestAimIdToCloudId[it] ?: it }
        val createResult = repo.createTask(
          userId = uid,
          title = task.title,
          notes = task.notes,
          priority = task.priorityTier,
          category = task.category,
          dueAtMillis = task.dueAtMillis,
          reminderEnabled = task.reminderEnabled,
          dailyReminderEnabled = task.dailyReminderEnabled,
          dailyReminderHour = task.dailyReminderHour,
          dailyReminderMinute = task.dailyReminderMinute,
          dailyReminderRandomEnabled = task.dailyReminderRandomEnabled,
          dailyReminderRandomCount = task.dailyReminderRandomCount,
          dailyReminderRandomStartHour = task.dailyReminderRandomStartHour,
          dailyReminderRandomEndHour = task.dailyReminderRandomEndHour,
          subtasks = task.subtasks,
          aimId = remappedAimId,
        )
        createResult.onSuccess { createdId ->
          guestTaskIdToCloudId[task.id] = createdId
          if (task.completed) {
            repo.toggleTaskCompletion(uid, createdId, true)
          }
        }.onFailure {
          migratedAll = false
        }
      }
      if (migratedAll) {
        guestStore.clearAllTasks()
      }
    }

    val guestBlockStore = GuestTimeBlockLocalDataSource(appContext)
    val guestBlocks = guestBlockStore.getAllBlocks()
    if (guestBlocks.isNotEmpty()) {
      val blockRepo = TimeBlockRepository(db)
      var migratedAllBlocks = true
      guestBlocks.forEach { block ->
        val remappedLinkedTaskId = block.linkedTaskId?.let { guestTaskIdToCloudId[it] ?: it }
        val remappedAimId = block.aimId?.let { guestAimIdToCloudId[it] ?: it }
        val createResult = blockRepo.createTimeBlock(
          userId = uid,
          title = block.title,
          notes = block.notes,
          dayKey = block.dayKey,
          startMinuteOfDay = block.startMinuteOfDay,
          durationMinutes = block.durationMinutes,
          priority = block.priorityTier,
          category = block.category,
          linkedTaskId = remappedLinkedTaskId,
          aimId = remappedAimId,
        )
        createResult.onSuccess { createdId ->
          if (block.completed) {
            blockRepo.toggleCompleted(uid, createdId, true)
          }
        }.onFailure {
          migratedAllBlocks = false
        }
      }
      if (migratedAllBlocks) {
        guestBlockStore.clearAllBlocks()
      }
    }

    val guestJournalStore = GuestJournalLocalDataSource(appContext)
    val guestJournalEntries = guestJournalStore.getAllEntries()
    if (guestJournalEntries.isNotEmpty()) {
      val journalRepo = JournalRepository(FirestoreProvider.getInstance(appContext))
      var migratedAllEntries = true
      guestJournalEntries.forEach { entry ->
        val createResult = journalRepo.createJournalEntry(
          userId = uid,
          dayKey = entry.dayKey,
          title = entry.title,
          content = entry.content,
          mood = entry.moodTier,
          customMood = entry.customMood,
          energyLevel = entry.energyLevel,
          gratitude = entry.gratitude,
          promptQuestion = entry.promptQuestion,
          promptAnswer = entry.promptAnswer,
          tags = entry.tags,
          pinned = entry.pinned,
        )
        createResult.onFailure {
          migratedAllEntries = false
        }
      }
      if (migratedAllEntries) {
        guestJournalStore.clearAllEntries()
      }
    }

    val guestLedgerStore = GuestLedgerLocalDataSource(appContext)
    val guestLedgerEntries = guestLedgerStore.getAllEntries()
    if (guestLedgerEntries.isNotEmpty()) {
      val ledgerRepo = LedgerRepository(db)
      var migratedAllLedger = true
      guestLedgerEntries.forEach { entry ->
        val draft = LedgerEntryDraft(
          type = entry.entryType,
          itemKind = entry.kind,
          title = entry.title,
          counterparty = entry.counterparty,
          notes = entry.notes,
          principalAmount = entry.principalAmount,
          currencySymbol = entry.currencySymbol,
          startDateKey = entry.startDateKey,
          dueDateKey = entry.dueDateKey,
          dueTimeMinutes = entry.dueTimeMinutes,
          returnedDateKey = entry.returnedDateKey,
          status = entry.entryStatus,
          paymentCycle = entry.cycle,
          interestEnabled = entry.interestEnabled,
          interestType = entry.interestCalcType,
          interestRatePercent = entry.interestRatePercent,
          interestRatePeriod = entry.ratePeriod,
          compoundFrequency = entry.compoundPeriod,
          reminderEnabled = entry.reminderEnabled,
        )
        ledgerRepo.createEntry(uid, draft).onFailure {
          migratedAllLedger = false
        }
      }
      if (migratedAllLedger) {
        guestLedgerStore.clearAllEntries()
      }
    }

    val guestMotivationStore = GuestMotivationLocalDataSource(appContext)
    val guestMotivations = guestMotivationStore.getAllMotivations()
    if (guestMotivations.isNotEmpty()) {
      val motRepo = MotivationRepository(db)
      var migratedAllMotivations = true
      guestMotivations.forEach { item ->
        motRepo.createMotivation(
          userId = uid,
          title = item.title,
          body = item.body,
          imageDataUrl = item.imageDataUrl,
          imageUrl = item.imageUrl,
          slotOrder = item.slotOrder,
        ).onFailure {
          migratedAllMotivations = false
        }
      }
      if (migratedAllMotivations) {
        guestMotivationStore.clearAllMotivations()
      }
    }
  }

  val cycleThemeMode = remember(preferencesViewModel) {
    {
      val next = when (preferencesViewModel.themeMode.value) {
        ThemeMode.SYSTEM -> ThemeMode.DARK
        ThemeMode.DARK -> ThemeMode.LIGHT
        ThemeMode.LIGHT -> ThemeMode.SYSTEM
      }
      preferencesViewModel.setThemeMode(next)
    }
  }

  CadenceTheme(themeMode = themeMode) {
    val loadedGuestMode = isGuestModeOrNull
    if (loadedGuestMode == null) {
      Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
      ) {}
    } else {
      val user = currentUser
      if (user == null && !loadedGuestMode) {
        AuthScreen(
          themeMode = themeMode,
          onCycleTheme = cycleThemeMode,
          onAuthSuccess = {
            preferencesViewModel.setGuestMode(false)
            currentUser = Firebase.auth.currentUser
          },
          onContinueAsGuest = {
            preferencesViewModel.setGuestMode(true)
          },
        )
      } else {
        val isGuest = user == null
        val sessionKey = if (user != null) "user_${user.uid}" else "guest_local"
        key(sessionKey) {
          AuthenticatedCadenceShell(
            sessionKey = sessionKey,
            user = user,
            isGuest = isGuest,
            preferencesViewModel = preferencesViewModel,
            onCycleTheme = cycleThemeMode,
            onGoogleUpgradeSuccess = {
              preferencesViewModel.setGuestMode(false)
              currentUser = Firebase.auth.currentUser
            },
            onExitGuestMode = {
              preferencesViewModel.setGuestMode(false)
            },
            onSignOut = {
              preferencesViewModel.clearTaskRemindersOnSignOut()
              signOut(
                credentialManager = credentialManager,
                scope = scope,
                onSignOutComplete = { currentUser = null },
              )
            },
            deepLinkDestination = deepLinkDestination,
            deepLinkTaskId = deepLinkTaskId,
            onDeepLinkConsumed = onDeepLinkConsumed,
          )
        }
      }
    }
  }
}

private enum class PendingNotificationTest {
  DIGEST,
  INTERVAL,
}

@Composable
private fun NotificationScheduleSyncEffect(
  preferencesViewModel: PreferencesViewModel,
) {
  val context = LocalContext.current
  val digestPrefs by preferencesViewModel.digestSchedulePrefs.collectAsStateWithLifecycle()
  val intervalEnabled by preferencesViewModel.intervalNotificationsEnabled.collectAsStateWithLifecycle()

  LaunchedEffect(digestPrefs.enabled, digestPrefs.hour, digestPrefs.minute) {
    ReminderScheduler.scheduleMorningDigest(
      context = context,
      enabled = digestPrefs.enabled,
      hour = digestPrefs.hour,
      minute = digestPrefs.minute,
    )
  }

  LaunchedEffect(intervalEnabled) {
    preferencesViewModel.ensureIntervalScheduleUpToDate()
  }
}

@Composable
private fun AuthenticatedCadenceShell(
  sessionKey: String,
  user: FirebaseUser?,
  isGuest: Boolean,
  preferencesViewModel: PreferencesViewModel,
  onCycleTheme: () -> Unit,
  onGoogleUpgradeSuccess: () -> Unit,
  onExitGuestMode: () -> Unit,
  onSignOut: () -> Unit,
  deepLinkDestination: AppDestination?,
  deepLinkTaskId: String?,
  onDeepLinkConsumed: () -> Unit,
) {
  val context = LocalContext.current
  val appContext = context.applicationContext
  val sharedPrefsRepo = remember(appContext) { PreferencesRepository(appContext) }
  val tombstoneStore = remember(appContext, sessionKey) {
    SyncTombstoneStore.getInstance(appContext, sessionKey)
  }
  val taskDataSource = remember(appContext, sessionKey, user?.uid) {
    if (user != null) {
      FirestoreTaskDataSource(
        userId = user.uid,
        repository = TaskRepository(FirestoreProvider.getInstance(appContext)),
      )
    } else {
      GuestTaskLocalDataSource(appContext)
    }
  }
  val timeBlockDataSource = remember(appContext, sessionKey, user?.uid) {
    if (user != null) {
      FirestoreTimeBlockDataSource(
        userId = user.uid,
        repository = TimeBlockRepository(FirestoreProvider.getInstance(appContext)),
      )
    } else {
      GuestTimeBlockLocalDataSource(appContext)
    }
  }
  val journalDataSource = remember(appContext, sessionKey, user?.uid) {
    if (user != null) {
      FirestoreJournalDataSource(
        userId = user.uid,
        repository = JournalRepository(FirestoreProvider.getInstance(appContext)),
      )
    } else {
      GuestJournalLocalDataSource(appContext)
    }
  }
  val aimDataSource = remember(appContext, sessionKey, user?.uid) {
    if (user != null) {
      FirestoreAimDataSource(
        userId = user.uid,
        repository = AimRepository(FirestoreProvider.getInstance(appContext)),
      )
    } else {
      GuestAimLocalDataSource(appContext)
    }
  }
  val ledgerDataSource = remember(appContext, sessionKey, user?.uid) {
    if (user != null) {
      FirestoreLedgerDataSource(
        userId = user.uid,
        repository = LedgerRepository(FirestoreProvider.getInstance(appContext)),
      )
    } else {
      GuestLedgerLocalDataSource(appContext)
    }
  }
  val weeklySnapshotDataSource = remember(appContext, sessionKey, user?.uid) {
    if (user != null) {
      FirestoreWeeklySnapshotDataSource(
        userId = user.uid,
        repository = WeeklySnapshotRepository(FirestoreProvider.getInstance(appContext)),
      )
    } else {
      GuestWeeklySnapshotLocalDataSource(appContext)
    }
  }
  val motivationDataSource = remember(appContext, sessionKey, user?.uid) {
    if (user != null) {
      FirestoreMotivationDataSource(
        userId = user.uid,
        repository = MotivationRepository(FirestoreProvider.getInstance(appContext)),
      )
    } else {
      GuestMotivationLocalDataSource(appContext)
    }
  }

  val plannerViewModel: TaskPlannerViewModel = viewModel(
    key = sessionKey,
    factory = viewModelFactory {
      initializer {
        TaskPlannerViewModel(
          dataSource = taskDataSource,
          isGuest = isGuest,
          preferencesRepository = sharedPrefsRepo,
          connectivityObserver = ConnectivityObserver(appContext),
          reminderSyncBridge = ReminderSyncBridge(appContext, sharedPrefsRepo),
          tombstoneStore = tombstoneStore,
          onGuestRelinkJournals = { updates ->
            (journalDataSource as? GuestJournalLocalDataSource)?.relinkEntries(updates)
          },
          onGuestRelinkBlocks = { updates ->
            (timeBlockDataSource as? GuestTimeBlockLocalDataSource)?.relinkBlocks(updates)
          },
        )
      }
    },
  )

  val timeBlockViewModel: TimeBlockViewModel = viewModel(
    key = "${sessionKey}_blocks",
    factory = viewModelFactory {
      initializer {
        TimeBlockViewModel(
          dataSource = timeBlockDataSource,
          isGuest = isGuest,
          tombstoneStore = tombstoneStore,
        )
      }
    },
  )

  val journalViewModel: JournalViewModel = viewModel(
    key = "${sessionKey}_journal",
    factory = viewModelFactory {
      initializer {
        JournalViewModel(
          dataSource = journalDataSource,
          isGuest = isGuest,
          tombstoneStore = tombstoneStore,
        )
      }
    },
  )

  val aimViewModel: AimViewModel = viewModel(
    key = "${sessionKey}_aims",
    factory = viewModelFactory {
      initializer {
        AimViewModel(
          dataSource = aimDataSource,
          isGuest = isGuest,
          tasksFlow = plannerViewModel.allTasksList,
          blocksFlow = timeBlockViewModel.allBlocksList,
          journalEntriesFlow = journalViewModel.allEntriesList,
          isOnlineFlow = plannerViewModel.isOnline,
          tombstoneStore = tombstoneStore,
        )
      }
    },
  )

  val ledgerViewModel: LedgerViewModel = viewModel(
    key = "${sessionKey}_ledger",
    factory = viewModelFactory {
      initializer {
        LedgerViewModel(
          dataSource = ledgerDataSource,
          isGuest = isGuest,
          isOnlineFlow = plannerViewModel.isOnline,
          tombstoneStore = tombstoneStore,
        )
      }
    },
  )

  val weeklySnapshotViewModel: WeeklySnapshotViewModel = viewModel(
    key = "${sessionKey}_weekly_snapshots",
    factory = viewModelFactory {
      initializer {
        WeeklySnapshotViewModel(dataSource = weeklySnapshotDataSource)
      }
    },
  )

  val motivationViewModel: MotivationViewModel = viewModel(
    key = "${sessionKey}_motivations",
    factory = viewModelFactory {
      initializer {
        MotivationViewModel(
          dataSource = motivationDataSource,
          isGuest = isGuest,
          tombstoneStore = tombstoneStore,
        )
      }
    },
  )

  val desktopSyncCoordinator = remember(
    appContext,
    sessionKey,
    sharedPrefsRepo,
    taskDataSource,
    timeBlockDataSource,
    journalDataSource,
    aimDataSource,
    ledgerDataSource,
    motivationDataSource,
    plannerViewModel,
    timeBlockViewModel,
    journalViewModel,
    aimViewModel,
    ledgerViewModel,
    motivationViewModel,
  ) {
    DesktopSyncCoordinator(
      appContext = appContext,
      sessionKey = sessionKey,
      preferencesRepository = sharedPrefsRepo,
      taskDataSource = taskDataSource,
      timeBlockDataSource = timeBlockDataSource,
      journalDataSource = journalDataSource,
      aimDataSource = aimDataSource,
      ledgerDataSource = ledgerDataSource,
      tasksFlow = plannerViewModel.allTasksList,
      blocksFlow = timeBlockViewModel.allBlocksList,
      journalFlow = journalViewModel.allEntriesList,
      aimsFlow = aimViewModel.allAimsList,
      ledgerFlow = ledgerViewModel.allEntriesList,
      motivationDataSource = motivationDataSource,
      motivationsFlow = motivationViewModel.allMotivationsList,
    )
  }

  DisposableEffect(desktopSyncCoordinator) {
    desktopSyncCoordinator.start()
    onDispose { desktopSyncCoordinator.stop() }
  }

  val desktopSyncState by desktopSyncCoordinator.uiState.collectAsStateWithLifecycle()

  var currentDestination by rememberSaveable { mutableStateOf(AppDestination.DASHBOARD) }
  var showEditorSheet by remember { mutableStateOf(false) }
  var editingTask by remember { mutableStateOf<TaskItem?>(null) }
  var editorInitialDueAtMillis by remember { mutableStateOf<Long?>(null) }
  var editorInitialAimId by remember { mutableStateOf<String?>(null) }
  var editorInitialMilestoneId by remember { mutableStateOf<String?>(null) }
  var editorInitialTaskType by remember { mutableStateOf(TaskType.STANDARD) }
  var editorInitialAimOnly by remember { mutableStateOf(false) }
  var editorInitialParentTask by remember { mutableStateOf<TaskItem?>(null) }
  var moveTaskTargets by remember { mutableStateOf<List<TaskItem>?>(null) }
  var activeDayJournalKey by remember { mutableStateOf<String?>(null) }
  var showMotivationEditorSheet by remember { mutableStateOf(false) }
  var editingMotivation by remember { mutableStateOf<MotivationItem?>(null) }
  var activeMilestoneTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
  var activeAimDetailId by remember { mutableStateOf<String?>(null) }
  var activeTaskJournalTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }
  var weeklyCompletedDayKey by remember { mutableStateOf<String?>(null) }

  var showBlockEditorSheet by remember { mutableStateOf(false) }
  var editingBlock by remember { mutableStateOf<TimeBlockItem?>(null) }
  var blockEditorPrefillTask by remember { mutableStateOf<TaskItem?>(null) }
  var blockEditorPrefillSubtask by remember { mutableStateOf<SubtaskItem?>(null) }
  var blockEditorInitialStartMinute by remember { mutableStateOf(540) }
  var blockEditorInitialDuration by remember { mutableStateOf(60) }
  var pendingOpenBlocksAfterSave by remember { mutableStateOf(false) }

  var editingSubtaskTarget by remember { mutableStateOf<Pair<TaskItem, SubtaskItem>?>(null) }

  var showJournalEditorSheet by remember { mutableStateOf(false) }
  var editingJournalEntry by remember { mutableStateOf<JournalEntryItem?>(null) }
  var journalInitialDayKey by remember { mutableStateOf(TimeBlockFormatters.dayKeyForMillis()) }
  var journalInitialPrompt by remember { mutableStateOf<String?>(null) }

  var showAimEditorSheet by remember { mutableStateOf(false) }
  var editingAim by remember { mutableStateOf<AimItem?>(null) }

  var showLedgerEditorSheet by remember { mutableStateOf(false) }
  var editingLedgerEntry by remember { mutableStateOf<LedgerEntryItem?>(null) }
  var journalIsLedgerTab by remember { mutableStateOf(false) }
  var journalInitialLedgerTab by remember { mutableStateOf(false) }
  var journalInitialSubTab by remember { mutableStateOf<JournalSubTab?>(null) }
  var externalOpenLedgerEntryId by remember { mutableStateOf<String?>(null) }
  var externalSelectJournalEntryId by remember { mutableStateOf<String?>(null) }
  var activeOverdueSheetTab by remember { mutableStateOf<ActiveOverdueSheetTab?>(null) }

  var hasNotificationPermission by remember {
    mutableStateOf(NotificationHelper.hasNotificationPermission(context))
  }

  val snackbarHostState = remember { SnackbarHostState() }
  val snackbarScope = rememberCoroutineScope()
  var pendingTestNotification by remember { mutableStateOf<PendingNotificationTest?>(null) }

  fun dispatchTestNotification(type: PendingNotificationTest) {
    val sent = when (type) {
      PendingNotificationTest.DIGEST -> preferencesViewModel.sendTestDigestNotification()
      PendingNotificationTest.INTERVAL -> preferencesViewModel.sendTestIntervalNotification()
    }
    if (sent) {
      val msg = if (type == PendingNotificationTest.DIGEST) {
        "Test alert sent"
      } else {
        "Test interval alert sent"
      }
      snackbarScope.launch {
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
      }
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    val isGranted = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    hasNotificationPermission = isGranted
    val pending = pendingTestNotification
    pendingTestNotification = null
    if (isGranted && pending != null) {
      dispatchTestNotification(pending)
    } else if (!isGranted && pending != null) {
      snackbarScope.launch {
        snackbarHostState.showSnackbar(
          "Enable notification permission in Android settings to receive alerts",
          duration = SnackbarDuration.Short,
        )
      }
    }
  }

  fun requestNotificationPermissionIfNeeded(onTestPending: PendingNotificationTest? = null) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !NotificationHelper.hasNotificationPermission(context)
    ) {
      pendingTestNotification = onTestPending
      permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      hasNotificationPermission = true
      if (onTestPending != null) {
        dispatchTestNotification(onTestPending)
      }
    }
  }

  NotificationScheduleSyncEffect(preferencesViewModel = preferencesViewModel)

  LaunchedEffect(deepLinkDestination, deepLinkTaskId) {
    if (deepLinkDestination != null) {
      currentDestination = deepLinkDestination
      if (!deepLinkTaskId.isNullOrBlank()) {
        plannerViewModel.setFilterScope(TaskFilterScope.ALL)
        plannerViewModel.selectTask(deepLinkTaskId)
      }
      onDeepLinkConsumed()
    }
  }

  // Silent Sunday-morning weekly snapshot rollover matching desktop 5be685b
  val weeklySnapshotsLoaded by weeklySnapshotViewModel.loaded.collectAsStateWithLifecycle()
  val weeklySnapshotsList by weeklySnapshotViewModel.snapshots.collectAsStateWithLifecycle()
  val prefsOrNull by preferencesViewModel.preferencesOrNull.collectAsStateWithLifecycle()
  val rolloverTasksState by plannerViewModel.tasksUiState.collectAsStateWithLifecycle()
  var weeklyRolloverAttemptedKey by remember(sessionKey) { mutableStateOf<String?>(null) }

  LaunchedEffect(weeklySnapshotsLoaded, prefsOrNull?.lastRefreshedWeekEndKey, rolloverTasksState) {
    val prefs = prefsOrNull ?: return@LaunchedEffect
    if (!weeklySnapshotsLoaded || rolloverTasksState !is UiState.Success) return@LaunchedEffect
    val nowMillis = System.currentTimeMillis()
    val lastCompleted = TaskMetricsCalculator.getLastCompletedWeekRange(nowMillis)
    if (prefs.lastRefreshedWeekEndKey >= lastCompleted.weekEndKey) return@LaunchedEffect
    if (weeklyRolloverAttemptedKey == lastCompleted.weekEndKey) return@LaunchedEffect
    weeklyRolloverAttemptedKey = lastCompleted.weekEndKey

    val snapshotId = "week_${lastCompleted.weekStartKey}_${lastCompleted.weekEndKey}"
    if (weeklySnapshotsList.any { it.id == snapshotId }) {
      preferencesViewModel.setLastRefreshedWeekEndKey(lastCompleted.weekEndKey)
      return@LaunchedEffect
    }

    val allTasksNow = (rolloverTasksState as UiState.Success<List<TaskItem>>).data
    val allBlocksNow = timeBlockViewModel.allBlocksList.value
    val allJournalsNow = journalViewModel.allEntriesList.value
    val built = TaskMetricsCalculator.buildWeeklyProgressSnapshot(
      tasks = allTasksNow,
      blocks = allBlocksNow,
      journalEntries = allJournalsNow,
      weekStartKey = lastCompleted.weekStartKey,
      weekEndKey = lastCompleted.weekEndKey,
      userId = user?.uid ?: "guest",
      nowMillis = nowMillis,
    )
    if (built.hasMeaningfulData) {
      val upsertResult = weeklySnapshotViewModel.upsertSnapshot(built.snapshot)
      if (upsertResult.isSuccess) {
        if (built.archivedTaskIds.isNotEmpty()) {
          plannerViewModel.deleteTasksBatch(built.archivedTaskIds, allTasksNow)
        }
        preferencesViewModel.setLastRefreshedWeekEndKey(lastCompleted.weekEndKey)
        val res = snackbarHostState.showSnackbar(
          message = "Weekly report ready (${TaskMetricsCalculator.formatWeekRangeLabel(lastCompleted.weekStartKey, lastCompleted.weekEndKey)})",
          actionLabel = "View report",
          duration = SnackbarDuration.Long,
        )
        if (res == SnackbarResult.ActionPerformed) {
          activeTaskJournalTarget = null
          activeMilestoneTarget = null
          activeAimDetailId = null
          journalInitialSubTab = JournalSubTab.WEEKLY
          currentDestination = AppDestination.JOURNAL
        }
      }
    } else {
      preferencesViewModel.setLastRefreshedWeekEndKey(lastCompleted.weekEndKey)
    }
  }

  LaunchedEffect(plannerViewModel) {
    plannerViewModel.events.collect { event ->
      when (event) {
        is PlannerEvent.ShowMessage -> {
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Short)
        }
        is PlannerEvent.ShowError -> {
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Long)
        }
        is PlannerEvent.TaskDeleted -> {
          val result = snackbarHostState.showSnackbar(
            message = "Deleted \"${event.task.title}\"",
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
          )
          if (result == SnackbarResult.ActionPerformed) {
            plannerViewModel.restoreDeletedTask(event.task)
          }
        }
      }
    }
  }

  LaunchedEffect(timeBlockViewModel) {
    timeBlockViewModel.events.collect { event ->
      when (event) {
        is TimeBlockEvent.ShowMessage -> {
          val offerJumpToBlocks = pendingOpenBlocksAfterSave && currentDestination != AppDestination.TIME_BLOCKS
          pendingOpenBlocksAfterSave = false
          if (offerJumpToBlocks) {
            val result = snackbarHostState.showSnackbar(
              message = event.text,
              actionLabel = "Open",
              duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
              currentDestination = AppDestination.TIME_BLOCKS
            }
          } else {
            snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Short)
          }
        }
        is TimeBlockEvent.ShowError -> {
          pendingOpenBlocksAfterSave = false
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Long)
        }
      }
    }
  }

  LaunchedEffect(journalViewModel) {
    journalViewModel.events.collect { event ->
      when (event) {
        is JournalEvent.ShowMessage -> {
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Short)
        }
        is JournalEvent.ShowError -> {
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Long)
        }
        is JournalEvent.EntryDeleted -> {
          val result = snackbarHostState.showSnackbar(
            message = "Deleted \"${event.entry.title}\"",
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
          )
          if (result == SnackbarResult.ActionPerformed) {
            journalViewModel.restoreDeletedEntry(event.entry)
          }
        }
      }
    }
  }

  LaunchedEffect(aimViewModel) {
    aimViewModel.events.collect { event ->
      when (event) {
        is AimEvent.ShowMessage -> {
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Short)
        }
        is AimEvent.ShowError -> {
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Long)
        }
        is AimEvent.AimDeleted -> {
          val result = snackbarHostState.showSnackbar(
            message = "Deleted \"${event.aim.title}\"",
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
          )
          if (result == SnackbarResult.ActionPerformed) {
            aimViewModel.restoreDeletedAim(event.aim)
          }
        }
      }
    }
  }

  LaunchedEffect(ledgerViewModel) {
    ledgerViewModel.events.collect { event ->
      when (event) {
        is LedgerEvent.ShowMessage -> {
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Short)
        }
        is LedgerEvent.ShowError -> {
          snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Long)
        }
        is LedgerEvent.EntryDeleted -> {
          val result = snackbarHostState.showSnackbar(
            message = "Deleted \"${event.entry.title}\"",
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
          )
          if (result == SnackbarResult.ActionPerformed) {
            ledgerViewModel.restoreDeletedEntry(event.entry)
          }
        }
      }
    }
  }

  LaunchedEffect(motivationViewModel) {
    motivationViewModel.events.collect { event ->
      when (event) {
        is MotivationEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Short)
        is MotivationEvent.ShowError -> snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Long)
      }
    }
  }

  if (currentDestination != AppDestination.DASHBOARD) {
    BackHandler { currentDestination = AppDestination.DASHBOARD }
  }

  var showBlockSettingsSheet by remember { mutableStateOf(false) }
  var showDesktopSyncSheet by remember { mutableStateOf(false) }

  val openNewTaskEditor = remember(plannerViewModel) {
    { initialDueAtMillis: Long? ->
      editingTask = null
      editorInitialDueAtMillis = initialDueAtMillis
      editorInitialAimId = if (currentDestination == AppDestination.TASKS) {
        plannerViewModel.selectedAimId.value
      } else null
      editorInitialMilestoneId = null
      editorInitialTaskType = TaskType.STANDARD
      editorInitialAimOnly = false
      showEditorSheet = true
    }
  }

  val openNewDailyTaskEditor = remember {
    {
      editingTask = null
      editorInitialDueAtMillis = null
      editorInitialAimId = null
      editorInitialMilestoneId = null
      editorInitialTaskType = TaskType.GENERAL
      editorInitialAimOnly = false
      showEditorSheet = true
    }
  }

  val openNewTaskForAim = remember {
    { aim: AimItem ->
      editingTask = null
      editorInitialDueAtMillis = null
      editorInitialAimId = aim.id
      editorInitialMilestoneId = null
      editorInitialTaskType = TaskType.STANDARD
      editorInitialAimOnly = true
      showEditorSheet = true
    }
  }

  val openNewTaskForMilestone = remember {
    { aim: AimItem, milestone: com.example.data.model.AimMilestoneItem ->
      editingTask = null
      editorInitialDueAtMillis = null
      editorInitialAimId = aim.id
      editorInitialMilestoneId = milestone.id
      editorInitialTaskType = TaskType.STANDARD
      editorInitialAimOnly = true
      showEditorSheet = true
    }
  }

  val openEditTaskEditor = remember {
    { task: TaskItem ->
      editingTask = task
      editorInitialDueAtMillis = null
      editorInitialAimId = null
      editorInitialMilestoneId = null
      editorInitialTaskType = task.taskTypeEnum
      editorInitialAimOnly = false
      editorInitialParentTask = null
      showEditorSheet = true
    }
  }

  val openAddChildTaskEditor = remember {
    { parent: TaskItem ->
      editingTask = null
      editorInitialDueAtMillis = null
      editorInitialAimId = parent.aimId
      editorInitialMilestoneId = parent.milestoneId
      editorInitialTaskType = TaskType.STANDARD
      editorInitialAimOnly = parent.aimOnly
      editorInitialParentTask = parent
      showEditorSheet = true
    }
  }

  val openTaskJournal: (TaskItem, SubtaskItem?) -> Unit = remember {
    { task, subtask ->
      activeTaskJournalTarget = task.id to subtask?.id
    }
  }

  val openNewAimEditor = remember {
    {
      editingAim = null
      showAimEditorSheet = true
    }
  }

  val openEditAimEditor = remember {
    { aim: AimItem ->
      editingAim = aim
      showAimEditorSheet = true
    }
  }

  val openNewLedgerEditor = remember {
    {
      editingLedgerEntry = null
      showLedgerEditorSheet = true
    }
  }

  val openEditLedgerEditor = remember {
    { entry: LedgerEntryItem ->
      editingLedgerEntry = entry
      showLedgerEditorSheet = true
    }
  }

  val moveOverdueTaskToActive = remember(plannerViewModel) {
    { task: TaskItem, newDueAtMillis: Long ->
      plannerViewModel.saveTask(
        editingTask = task,
        title = task.title,
        notes = task.notes,
        priority = task.priorityTier,
        category = task.category,
        dueAtMillis = newDueAtMillis,
        reminderEnabled = true,
        dailyReminderEnabled = task.dailyReminderEnabled,
        dailyReminderHour = task.dailyReminderHour,
        dailyReminderMinute = task.dailyReminderMinute,
        dailyReminderRandomEnabled = task.dailyReminderRandomEnabled,
        dailyReminderRandomCount = task.dailyReminderRandomCount,
        dailyReminderRandomStartHour = task.dailyReminderRandomStartHour,
        dailyReminderRandomEndHour = task.dailyReminderRandomEndHour,
        subtasks = task.subtasks,
        aimId = task.aimId,
      )
    }
  }

  val openNewBlockEditor = remember {
    { startMinuteOfDay: Int, durationMinutes: Int ->
      editingBlock = null
      blockEditorPrefillTask = null
      blockEditorPrefillSubtask = null
      blockEditorInitialStartMinute = startMinuteOfDay
      blockEditorInitialDuration = durationMinutes
      showBlockEditorSheet = true
    }
  }

  val openEditBlockEditor = remember {
    { block: TimeBlockItem ->
      editingBlock = block
      blockEditorPrefillTask = null
      blockEditorPrefillSubtask = null
      blockEditorInitialStartMinute = block.startMinuteOfDay
      blockEditorInitialDuration = block.durationMinutes
      showBlockEditorSheet = true
    }
  }

  val openBlockEditorFromTask = remember(timeBlockViewModel, preferencesViewModel) {
    { task: TaskItem ->
      val tbPrefs = preferencesViewModel.timeBlockPrefs.value
      val targetDayKey = task.dueAtMillis?.let { TimeBlockFormatters.dayKeyForMillis(it) }
        ?: timeBlockViewModel.selectedDayKey.value
      timeBlockViewModel.setDayKey(targetDayKey)

      val preferredStart = task.dueAtMillis?.let { dueMillis ->
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = dueMillis }
        val minuteOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        if (minuteOfDay == 23 * 60 + 59) {
          tbPrefs.defaultStartMinute
        } else {
          ((minuteOfDay + 2) / 5 * 5).coerceIn(0, 1435)
        }
      } ?: tbPrefs.defaultStartMinute

      val dayBlocks = timeBlockViewModel.allBlocksList.value.filter { it.dayKey == targetDayKey }
      val freeStart = TimeBlockTimelineLayout.nextAvailableStartMinute(
        dayBlocks = dayBlocks,
        preferredStartMinute = preferredStart,
        durationMinutes = tbPrefs.slotMinutes,
      ) ?: preferredStart

      editingBlock = null
      blockEditorPrefillTask = task
      blockEditorPrefillSubtask = null
      blockEditorInitialStartMinute = freeStart
      blockEditorInitialDuration = tbPrefs.slotMinutes
      showBlockEditorSheet = true
    }
  }

  val openBlockEditorFromSubtask = remember(timeBlockViewModel, preferencesViewModel) {
    { task: TaskItem, subtask: SubtaskItem ->
      val tbPrefs = preferencesViewModel.timeBlockPrefs.value
      val targetDayKey = (subtask.dueAtMillis ?: task.dueAtMillis)?.let { TimeBlockFormatters.dayKeyForMillis(it) }
        ?: timeBlockViewModel.selectedDayKey.value
      timeBlockViewModel.setDayKey(targetDayKey)

      val preferredDue = subtask.dueAtMillis ?: task.dueAtMillis
      val preferredStart = preferredDue?.let { dueMillis ->
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = dueMillis }
        val minuteOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        if (minuteOfDay == 23 * 60 + 59) {
          tbPrefs.defaultStartMinute
        } else {
          ((minuteOfDay + 2) / 5 * 5).coerceIn(0, 1435)
        }
      } ?: tbPrefs.defaultStartMinute

      val dayBlocks = timeBlockViewModel.allBlocksList.value.filter { it.dayKey == targetDayKey }
      val freeStart = TimeBlockTimelineLayout.nextAvailableStartMinute(
        dayBlocks = dayBlocks,
        preferredStartMinute = preferredStart,
        durationMinutes = tbPrefs.slotMinutes,
      ) ?: preferredStart

      editingBlock = null
      blockEditorPrefillTask = task
      blockEditorPrefillSubtask = subtask
      blockEditorInitialStartMinute = freeStart
      blockEditorInitialDuration = tbPrefs.slotMinutes
      showBlockEditorSheet = true
    }
  }

  val openNewJournalEditor = remember {
    { dayKey: String?, prompt: String? ->
      editingJournalEntry = null
      journalInitialDayKey = dayKey ?: TimeBlockFormatters.dayKeyForMillis()
      journalInitialPrompt = prompt
      showJournalEditorSheet = true
    }
  }

  val openEditJournalEditor = remember {
    { entry: JournalEntryItem ->
      editingJournalEntry = entry
      journalInitialDayKey = entry.dayKey
      journalInitialPrompt = entry.promptQuestion
      showJournalEditorSheet = true
    }
  }

  val renderDestinationContent: @Composable () -> Unit = {
    val taskJournalTarget = activeTaskJournalTarget
    val milestoneTarget = activeMilestoneTarget
    val aimDetailId = activeAimDetailId
    val dayJournalKey = activeDayJournalKey
    if (dayJournalKey != null) {
      val allAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
      val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
      val allJournals by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
      DayJournalScreen(
        dayKey = dayJournalKey,
        tasks = allTasks,
        journalEntries = allJournals,
        aims = allAims,
        onChangeDay = { activeDayJournalKey = it },
        onBack = { activeDayJournalKey = null },
        onNewReflection = { dk -> openNewJournalEditor(dk, null) },
        onOpenEntry = { entry -> openEditJournalEditor(entry) },
        onOpenMilestone = { aim, ms ->
          activeDayJournalKey = null
          activeMilestoneTarget = aim.id to ms.id
        },
        onOpenTaskJournal = { task, sub ->
          activeDayJournalKey = null
          openTaskJournal(task, sub)
        },
      )
    } else if (taskJournalTarget != null) {
      val allAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
      val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
      val allBlocks by timeBlockViewModel.allBlocksList.collectAsStateWithLifecycle()
      val allJournals by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
      val targetTask = allTasks.firstOrNull { it.id == taskJournalTarget.first }
      val targetSubtask = taskJournalTarget.second?.let { sid ->
        targetTask?.subtasks?.firstOrNull { it.id == sid }
      }
      if (targetTask != null) {
        val backLabel = when {
          milestoneTarget != null -> "Milestone"
          aimDetailId != null -> "Aim"
          else -> currentDestination.label
        }
        TaskProgressJournalScreen(
          task = targetTask,
          subtask = targetSubtask,
          aims = allAims,
          blocks = allBlocks,
          journalEntries = allJournals,
          backLabel = backLabel,
          onBack = { activeTaskJournalTarget = null },
          onSwitchTarget = { nextTask, nextSub ->
            activeTaskJournalTarget = nextTask.id to nextSub?.id
          },
          onToggleTask = { t, dayKey -> plannerViewModel.toggleTaskCompleted(t, dayKey) },
          onToggleSubtask = { t, subId, dayKey -> plannerViewModel.toggleSubtaskCompleted(t, subId, dayKey) },
          onToggleSubtaskChild = { t, subId, childId, dayKey ->
            plannerViewModel.toggleSubtaskChildCompleted(t, subId, childId, dayKey)
          },
          onAddSubtask = plannerViewModel::addSubtask,
          onOpenTaskEditor = openEditTaskEditor,
          onOpenSubtaskEditor = { t, s -> editingSubtaskTarget = t to s },
          onScheduleTaskBlock = openBlockEditorFromTask,
          onScheduleSubtaskBlock = openBlockEditorFromSubtask,
          onSaveJournalLog = { editing, dayKey, title, content, mood, energyLevel, gratitude, pinned, progressPercent ->
            journalViewModel.saveEntry(
              editingEntry = editing,
              dayKey = dayKey,
              title = title,
              content = content,
              mood = mood,
              energyLevel = energyLevel,
              gratitude = gratitude,
              promptQuestion = editing?.promptQuestion.orEmpty(),
              promptAnswer = editing?.promptAnswer.orEmpty(),
              tags = editing?.tags.orEmpty(),
              pinned = pinned,
              aimId = targetTask.aimId,
              milestoneId = targetTask.milestoneId,
              taskId = targetTask.id,
              subtaskId = targetSubtask?.id,
              progressPercent = progressPercent,
            )
          },
          onTogglePinJournal = journalViewModel::togglePinned,
          onDeleteJournalLog = journalViewModel::deleteEntry,
          onOpenJournalEntry = { entry ->
            activeTaskJournalTarget = null
            activeMilestoneTarget = null
            activeAimDetailId = null
            journalInitialSubTab = JournalSubTab.REFLECTIONS
            externalSelectJournalEntryId = entry.id
            currentDestination = AppDestination.JOURNAL
          },
          onSaveDailyLogNote = plannerViewModel::saveDailyLogNote,
        )
      } else {
        LaunchedEffect(taskJournalTarget) { activeTaskJournalTarget = null }
      }
    } else if (milestoneTarget != null) {
      val allAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
      val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
      val allBlocks by timeBlockViewModel.allBlocksList.collectAsStateWithLifecycle()
      val allJournals by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
      val milestoneProgressMap by aimViewModel.milestoneProgressById.collectAsStateWithLifecycle()
      val targetAim = allAims.firstOrNull { it.id == milestoneTarget.first }
      val targetMilestone = targetAim?.milestones?.firstOrNull { it.id == milestoneTarget.second }
      if (targetAim != null && targetMilestone != null) {
        val msMetrics = milestoneProgressMap[targetMilestone.id]
          ?: MilestoneCalculator.computeMilestoneProgress(targetMilestone, allTasks, allBlocks, allJournals)
        MilestoneDetailScreen(
          aim = targetAim,
          milestone = targetMilestone,
          metrics = msMetrics,
          allTasks = allTasks,
          allBlocks = allBlocks,
          allJournalEntries = allJournals,
          onBack = { activeMilestoneTarget = null },
          onToggleMilestoneCompleted = aimViewModel::toggleMilestoneCompleted,
          onUpdateMilestoneMeta = aimViewModel::updateMilestoneMeta,
          onNewTaskForMilestone = openNewTaskForMilestone,
          onLinkTaskToMilestone = plannerViewModel::setTaskMilestone,
          onToggleTaskComplete = plannerViewModel::toggleTaskCompleted,
          onEditTask = openEditTaskEditor,
          onSaveProgressLog = { dayKey, title, content, mood, energyLevel, progressPercent ->
            journalViewModel.saveEntry(
              editingEntry = null,
              dayKey = dayKey,
              title = title,
              content = content,
              mood = mood,
              energyLevel = energyLevel,
              gratitude = "",
              promptQuestion = "",
              promptAnswer = "",
              tags = emptyList(),
              pinned = false,
              aimId = targetAim.id,
              milestoneId = targetMilestone.id,
              progressPercent = progressPercent,
            )
          },
          onEditJournalEntry = openEditJournalEditor,
          onDeleteJournalEntry = journalViewModel::deleteEntry,
          onOpenJournalEntry = { entryId ->
            activeTaskJournalTarget = null
            activeMilestoneTarget = null
            activeAimDetailId = null
            journalInitialSubTab = JournalSubTab.REFLECTIONS
            externalSelectJournalEntryId = entryId
            currentDestination = AppDestination.JOURNAL
          },
          onOpenTaskJournal = openTaskJournal,
          onDeleteTask = plannerViewModel::deleteTask,
          onToggleSubtask = plannerViewModel::toggleSubtaskCompleted,
          onDeleteSubtask = plannerViewModel::deleteSubtask,
        )
      } else {
        LaunchedEffect(milestoneTarget) { activeMilestoneTarget = null }
      }
    } else if (aimDetailId != null) {
      val allAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
      val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
      val allBlocks by timeBlockViewModel.allBlocksList.collectAsStateWithLifecycle()
      val allJournals by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
      val targetAim = allAims.firstOrNull { it.id == aimDetailId }
      if (targetAim != null) {
        AimDetailScreen(
          aim = targetAim,
          allTasks = allTasks,
          allBlocks = allBlocks,
          allJournalEntries = allJournals,
          onBack = { activeAimDetailId = null },
          onEditAim = openEditAimEditor,
          onCycleAimStatus = aimViewModel::updateAimStatus,
          onToggleMilestone = aimViewModel::toggleMilestoneCompleted,
          onOpenMilestone = { aim, milestone -> activeMilestoneTarget = aim.id to milestone.id },
          onNewTaskForAim = openNewTaskForAim,
          onToggleTaskComplete = plannerViewModel::toggleTaskCompleted,
          onToggleSubtask = plannerViewModel::toggleSubtaskCompleted,
          onEditTask = openEditTaskEditor,
          onOpenTaskJournal = openTaskJournal,
          onPromoteTaskToTasks = { task -> plannerViewModel.setTaskAimOnly(task, false) },
          onDeleteTask = plannerViewModel::deleteTask,
          onDeleteSubtask = plannerViewModel::deleteSubtask,
          onSaveAimJournalLog = { dayKey, title, content, mood, energyLevel, progressPercent ->
            journalViewModel.saveEntry(
              editingEntry = null,
              dayKey = dayKey,
              title = title,
              content = content,
              mood = mood,
              energyLevel = energyLevel,
              gratitude = "",
              promptQuestion = "",
              promptAnswer = "",
              tags = emptyList(),
              pinned = false,
              aimId = targetAim.id,
              milestoneId = null,
              progressPercent = progressPercent,
            )
          },
          onOpenJournalEntry = { entryId ->
            activeTaskJournalTarget = null
            activeMilestoneTarget = null
            activeAimDetailId = null
            journalInitialSubTab = JournalSubTab.REFLECTIONS
            externalSelectJournalEntryId = entryId
            currentDestination = AppDestination.JOURNAL
          },
        )
      } else {
        LaunchedEffect(aimDetailId) { activeAimDetailId = null }
      }
    } else {
      DestinationContent(
        destination = currentDestination,
        user = user,
        isGuest = isGuest,
        hasNotificationPermission = hasNotificationPermission,
        plannerViewModel = plannerViewModel,
        timeBlockViewModel = timeBlockViewModel,
        journalViewModel = journalViewModel,
        aimViewModel = aimViewModel,
        ledgerViewModel = ledgerViewModel,
        weeklySnapshotViewModel = weeklySnapshotViewModel,
        motivationViewModel = motivationViewModel,
        preferencesViewModel = preferencesViewModel,
        onNavigateToDestination = {
          activeDayJournalKey = null
          activeTaskJournalTarget = null
          activeMilestoneTarget = null
          activeAimDetailId = null
          currentDestination = it
        },
        onCycleTheme = onCycleTheme,
        onNewTaskAt = openNewTaskEditor,
        onNewDailyTask = openNewDailyTaskEditor,
        onEditTask = openEditTaskEditor,
        onAddToTimeBlock = openBlockEditorFromTask,
        onScheduleSubtaskAsBlock = openBlockEditorFromSubtask,
        onEditSubtaskDetail = { task, subtask -> editingSubtaskTarget = task to subtask },
        onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
        onSendTestNotification = {
          requestNotificationPermissionIfNeeded(onTestPending = PendingNotificationTest.DIGEST)
        },
        onSendTestIntervalNotification = {
          requestNotificationPermissionIfNeeded(onTestPending = PendingNotificationTest.INTERVAL)
        },
        onGoogleUpgradeSuccess = onGoogleUpgradeSuccess,
        onExitGuestMode = onExitGuestMode,
        onSignOut = onSignOut,
        onOpenBlockSettings = { showBlockSettingsSheet = true },
        desktopSyncState = desktopSyncState,
        onOpenDesktopSync = {
          desktopSyncCoordinator.refreshWifiStatus()
          showDesktopSyncSheet = true
        },
        onEditBlock = openEditBlockEditor,
        onNewBlockAt = openNewBlockEditor,
        onNewJournalEntry = openNewJournalEditor,
        onEditJournalEntry = openEditJournalEditor,
        onOpenJournalEntry = { entryId ->
          activeTaskJournalTarget = null
          activeMilestoneTarget = null
          activeAimDetailId = null
          journalInitialSubTab = JournalSubTab.REFLECTIONS
          externalSelectJournalEntryId = entryId
          currentDestination = AppDestination.JOURNAL
        },
        onNewAimClick = openNewAimEditor,
        onEditAim = openEditAimEditor,
        onOpenAimDetail = { aim -> activeAimDetailId = aim.id },
        onOpenMilestone = { aim, milestone -> activeMilestoneTarget = aim.id to milestone.id },
        onOpenTaskJournal = openTaskJournal,
        onOpenCompletedDay = { dayKey -> weeklyCompletedDayKey = dayKey },
        onOpenActiveSheet = { activeOverdueSheetTab = ActiveOverdueSheetTab.ACTIVE },
        onOpenOverdueSheet = { activeOverdueSheetTab = ActiveOverdueSheetTab.OVERDUE },
        onMoveTaskToActive = moveOverdueTaskToActive,
        journalInitialLedgerTab = journalInitialLedgerTab,
        journalInitialSubTab = journalInitialSubTab,
        onConsumeJournalInitialLedgerTab = {
          journalInitialLedgerTab = false
          journalInitialSubTab = null
        },
        onJournalSubTabChange = { journalIsLedgerTab = it },
        externalOpenLedgerEntryId = externalOpenLedgerEntryId,
        onConsumeExternalOpenLedgerEntry = { externalOpenLedgerEntryId = null },
        externalSelectJournalEntryId = externalSelectJournalEntryId,
        onConsumeExternalSelectJournalEntry = { externalSelectJournalEntryId = null },
        onOpenLedgerEntryFromCalendar = { entryId ->
          journalInitialLedgerTab = true
          externalOpenLedgerEntryId = entryId
          currentDestination = AppDestination.JOURNAL
        },
        onNewLedgerEntry = openNewLedgerEditor,
        onEditLedgerEntry = openEditLedgerEditor,
        onOpenDayJournal = { dk -> activeDayJournalKey = dk },
        onAddChildTask = openAddChildTaskEditor,
        onMoveTasks = { targets -> moveTaskTargets = targets },
        onOpenMotivationEditor = { item ->
          editingMotivation = item
          showMotivationEditorSheet = true
        },
        onShowMessage = { msg ->
          snackbarScope.launch {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
          }
        },
      )
    }
  }

  val haptic = LocalHapticFeedback.current

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 600.dp

    if (useNavigationRail) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing),
      ) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
          header = {
            Spacer(modifier = Modifier.height(8.dp))
            FloatingActionButton(
              onClick = {
                when (currentDestination) {
                  AppDestination.TIME_BLOCKS -> {
                    val tbPrefs = preferencesViewModel.timeBlockPrefs.value
                    openNewBlockEditor(
                      tbPrefs.defaultStartMinute,
                      tbPrefs.slotMinutes,
                    )
                  }
                  AppDestination.JOURNAL -> {
                    if (journalIsLedgerTab) openNewLedgerEditor() else openNewJournalEditor(null, null)
                  }
                  AppDestination.AIMS -> openNewAimEditor()
                  AppDestination.MOTIVATIONS -> {
                    editingMotivation = null
                    showMotivationEditorSheet = true
                  }
                  else -> openNewTaskEditor(null)
                }
              },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.testTag("rail_new_task_fab"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = when (currentDestination) {
                  AppDestination.TIME_BLOCKS -> "New block"
                  AppDestination.JOURNAL -> if (journalIsLedgerTab) "Add ledger entry" else stringResource(R.string.action_new_journal)
                  AppDestination.AIMS -> stringResource(R.string.action_new_aim)
                  AppDestination.MOTIVATIONS -> "Add motivation"
                  else -> stringResource(R.string.action_new_task)
                },
              )
            }
            Spacer(modifier = Modifier.height(12.dp))
          },
          modifier = Modifier.fillMaxHeight(),
        ) {
          Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
          ) {
            AppDestination.entries.forEach { destination ->
              val selected = currentDestination == destination
              NavigationRailItem(
                selected = selected,
                onClick = {
                  if (currentDestination != destination) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentDestination = destination
                  }
                },
                icon = { DestinationIcon(destination = destination, selected = selected) },
                label = { Text(destination.label, maxLines = 1, softWrap = false) },
                colors = NavigationRailItemDefaults.colors(
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("nav_rail_${destination.name.lowercase()}"),
              )
            }
          }
        }

        Scaffold(
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          modifier = Modifier.weight(1f),
        ) { innerPadding ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            renderDestinationContent()
          }
        }
      }
    } else {
      Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
          var showMoreMenu by remember { mutableStateOf(false) }
          val primaryDestinations = remember {
            listOf(
              AppDestination.DASHBOARD,
              AppDestination.TASKS,
              AppDestination.CALENDAR,
              AppDestination.TIME_BLOCKS,
            )
          }
          val overflowDestinations = remember {
            listOf(
              AppDestination.AIMS,
              AppDestination.JOURNAL,
              AppDestination.MOTIVATIONS,
              AppDestination.SETTINGS,
            )
          }
          val isOverflowSelected = currentDestination in overflowDestinations

          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
          ) {
            primaryDestinations.forEach { destination ->
              val selected = currentDestination == destination
              NavigationBarItem(
                selected = selected,
                onClick = {
                  showMoreMenu = false
                  if (currentDestination != destination) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentDestination = destination
                  }
                },
                icon = { DestinationIcon(destination = destination, selected = selected) },
                label = {
                  Text(
                    text = destination.label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                colors = NavigationBarItemDefaults.colors(
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("nav_bar_${destination.name.lowercase()}"),
              )
            }

            Box(modifier = Modifier.weight(1f)) {
              Row(modifier = Modifier.fillMaxWidth()) {
                NavigationBarItem(
                  selected = isOverflowSelected || showMoreMenu,
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showMoreMenu = !showMoreMenu
                  },
                  icon = {
                    Icon(
                      imageVector = Icons.Rounded.MoreVert,
                      contentDescription = stringResource(R.string.nav_more),
                    )
                  },
                  label = {
                    Text(
                      text = stringResource(R.string.nav_more),
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                  modifier = Modifier.testTag("nav_bar_more"),
                )
              }

              DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { showMoreMenu = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.testTag("nav_bar_more_menu"),
              ) {
                overflowDestinations.forEach { destination ->
                  val itemSelected = currentDestination == destination
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = destination.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (itemSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (itemSelected) {
                          MaterialTheme.colorScheme.primary
                        } else {
                          MaterialTheme.colorScheme.onSurface
                        },
                      )
                    },
                    leadingIcon = {
                      DestinationIcon(destination = destination, selected = itemSelected)
                    },
                    trailingIcon = if (itemSelected) {
                      {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                        )
                      }
                    } else {
                      null
                    },
                    onClick = {
                      showMoreMenu = false
                      if (currentDestination != destination) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentDestination = destination
                      }
                    },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("nav_bar_${destination.name.lowercase()}"),
                  )
                }
              }
            }
          }
        },
        floatingActionButton = {
          when (currentDestination) {
            AppDestination.TIME_BLOCKS -> {
              ExtendedFloatingActionButton(
                onClick = {
                  val tbPrefs = preferencesViewModel.timeBlockPrefs.value
                  openNewBlockEditor(
                    tbPrefs.defaultStartMinute,
                    tbPrefs.slotMinutes,
                  )
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New block") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_block_fab"),
              )
            }
            AppDestination.JOURNAL -> {
              if (!journalIsLedgerTab) {
                ExtendedFloatingActionButton(
                  onClick = { openNewJournalEditor(null, null) },
                  icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                  text = { Text(stringResource(R.string.action_new_journal)) },
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.testTag("new_journal_fab"),
                )
              }
            }
            AppDestination.AIMS -> {
              ExtendedFloatingActionButton(
                onClick = openNewAimEditor,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_new_aim)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_aim_fab"),
              )
            }
            AppDestination.MOTIVATIONS -> Unit
            AppDestination.SETTINGS -> Unit
            else -> {
              ExtendedFloatingActionButton(
                onClick = { openNewTaskEditor(null) },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_new_task)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_task_fab"),
              )
            }
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          renderDestinationContent()
        }
      }
    }
  }

  if (showEditorSheet) {
    val availableCategories by plannerViewModel.availableCategories.collectAsStateWithLifecycle()
    val aimCategories by aimViewModel.availableCategories.collectAsStateWithLifecycle()
    val mergedCategories = remember(availableCategories, aimCategories) {
      (availableCategories + aimCategories).distinct()
    }
    val allAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
    val blocksState by timeBlockViewModel.blocksUiState.collectAsStateWithLifecycle()
    val scheduledBlockTaskIds = remember(blocksState) {
      (blocksState as? UiState.Success)?.data?.mapNotNull { it.linkedTaskId }?.toSet().orEmpty()
    }
    TaskEditorSheet(
      editingTask = editingTask,
      availableCategories = mergedCategories,
      availableAims = allAims,
      initialDueAtMillis = editorInitialDueAtMillis,
      initialAimId = editorInitialAimId,
      initialMilestoneId = editorInitialMilestoneId,
      initialParentTaskTitle = editorInitialParentTask?.title,
      initialTaskType = editorInitialTaskType,
      isScheduledInBlock = editingTask?.id in scheduledBlockTaskIds,
      onDismiss = {
        showEditorSheet = false
        editorInitialDueAtMillis = null
        editorInitialAimId = null
        editorInitialMilestoneId = null
        editorInitialParentTask = null
        editorInitialTaskType = TaskType.STANDARD
        editorInitialAimOnly = false
      },
      onSave = { title, notes, priority, category, dueAtMillis, reminderEnabled, dailyEnabled, dailyHour, dailyMinute, randomDailyEnabled, randomDailyCount, randomStartHour, randomEndHour, subtasks, aimId, milestoneId, taskType, priorityBySubtasks, dailyLogs, scheduleInSeparateBlock, manualActive ->
        val wasNew = editingTask == null
        plannerViewModel.saveTask(
          editingTask = editingTask,
          title = title,
          notes = notes,
          priority = priority,
          category = category,
          dueAtMillis = dueAtMillis,
          reminderEnabled = reminderEnabled,
          dailyReminderEnabled = dailyEnabled,
          dailyReminderHour = dailyHour,
          dailyReminderMinute = dailyMinute,
          dailyReminderRandomEnabled = randomDailyEnabled,
          dailyReminderRandomCount = randomDailyCount,
          dailyReminderRandomStartHour = randomStartHour,
          dailyReminderRandomEndHour = randomEndHour,
          subtasks = subtasks,
          aimId = aimId,
          milestoneId = milestoneId,
          parentTaskId = if (wasNew) editorInitialParentTask?.id else editingTask?.parentTaskId,
          sortOrder = editingTask?.sortOrder,
          taskType = taskType,
          priorityBySubtasks = priorityBySubtasks,
          dailyLogs = dailyLogs,
          aimOnly = if (editingTask == null) editorInitialAimOnly else editingTask!!.aimOnly,
          manualActive = manualActive,
          onTaskCreated = if (wasNew && scheduleInSeparateBlock) {
            { created -> openBlockEditorFromTask(created) }
          } else {
            null
          },
        )
        showEditorSheet = false
        editorInitialDueAtMillis = null
        editorInitialAimId = null
        editorInitialMilestoneId = null
        editorInitialParentTask = null
        editorInitialTaskType = TaskType.STANDARD
        editorInitialAimOnly = false
      },
      onAddToTimeBlock = { task ->
        showEditorSheet = false
        editorInitialDueAtMillis = null
        editorInitialAimId = null
        editorInitialMilestoneId = null
        editorInitialParentTask = null
        editorInitialTaskType = TaskType.STANDARD
        editorInitialAimOnly = false
        openBlockEditorFromTask(task)
      },
      onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded,
    )
  }

  if (showBlockEditorSheet) {
    val availableCategories by plannerViewModel.availableCategories.collectAsStateWithLifecycle()
    val aimCategories by aimViewModel.availableCategories.collectAsStateWithLifecycle()
    val mergedCategories = remember(availableCategories, aimCategories) {
      (availableCategories + aimCategories).distinct()
    }
    val allAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
    val tasksState by plannerViewModel.tasksUiState.collectAsStateWithLifecycle()
    val selectedDayKey by timeBlockViewModel.selectedDayKey.collectAsStateWithLifecycle()
    val allBlocks by timeBlockViewModel.allBlocksList.collectAsStateWithLifecycle()
    val tbPrefs by preferencesViewModel.timeBlockPrefs.collectAsStateWithLifecycle()
    val effectiveDayKey = editingBlock?.dayKey ?: selectedDayKey
    val existingDayBlocks = remember(allBlocks, effectiveDayKey) {
      allBlocks.filter { it.dayKey == effectiveDayKey }
    }
    TimeBlockEditorSheet(
      editingBlock = editingBlock,
      prefillTask = blockEditorPrefillTask,
      prefillSubtask = blockEditorPrefillSubtask,
      dayKey = selectedDayKey,
      initialStartMinuteOfDay = blockEditorInitialStartMinute,
      initialDurationMinutes = blockEditorInitialDuration,
      slotMinutes = tbPrefs.slotMinutes,
      dayStartMinute = tbPrefs.dayStartMinute,
      existingDayBlocks = existingDayBlocks,
      availableCategories = mergedCategories,
      availableAims = allAims,
      activeTasks = (tasksState as? UiState.Success)?.data.orEmpty(),
      onDismiss = {
        showBlockEditorSheet = false
        editingBlock = null
        blockEditorPrefillTask = null
        blockEditorPrefillSubtask = null
      },
      onSave = { title, notes, dayKey, startMinute, durationMinutes, priority, category, linkedTaskId, aimId, linkedSubtaskId ->
        pendingOpenBlocksAfterSave =
          blockEditorPrefillTask != null && currentDestination != AppDestination.TIME_BLOCKS
        timeBlockViewModel.saveTimeBlock(
          editingBlock = editingBlock,
          title = title,
          notes = notes,
          dayKey = dayKey,
          startMinuteOfDay = startMinute,
          durationMinutes = durationMinutes,
          priority = priority,
          category = category,
          linkedTaskId = linkedTaskId,
          aimId = aimId,
          linkedSubtaskId = linkedSubtaskId,
        )
        showBlockEditorSheet = false
        editingBlock = null
        blockEditorPrefillTask = null
        blockEditorPrefillSubtask = null
      },
      onDelete = timeBlockViewModel::deleteTimeBlock,
    )
  }

  editingSubtaskTarget?.let { (initialParent, initialSubtask) ->
    val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
    val availableCategories by plannerViewModel.availableCategories.collectAsStateWithLifecycle()
    val aimCategories by aimViewModel.availableCategories.collectAsStateWithLifecycle()
    val mergedCategories = remember(availableCategories, aimCategories) {
      (availableCategories + aimCategories).distinct()
    }
    val latestParent = allTasks.firstOrNull { it.id == initialParent.id } ?: initialParent
    val latestSubtask = latestParent.subtasks.firstOrNull { it.id == initialSubtask.id } ?: initialSubtask
    val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
    SubtaskEditorSheet(
      parentTask = latestParent,
      subtask = latestSubtask,
      availableCategories = mergedCategories,
      dayKey = todayKey,
      onDismiss = { editingSubtaskTarget = null },
      onSave = { updated ->
        plannerViewModel.updateSubtaskDetail(latestParent, updated)
        editingSubtaskTarget = null
      },
      onToggleChildForGeneral = { childId ->
        plannerViewModel.toggleSubtaskChildCompleted(latestParent, latestSubtask.id, childId, todayKey)
      },
      onScheduleAsBlock = { t, sub ->
        editingSubtaskTarget = null
        openBlockEditorFromSubtask(t, sub)
      },
      onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
    )
  }

  if (showBlockSettingsSheet) {
    val tbPrefs by preferencesViewModel.timeBlockPrefs.collectAsStateWithLifecycle()
    TimeBlockSettingsSheet(
      slotMinutes = tbPrefs.slotMinutes,
      defaultStartMinute = tbPrefs.defaultStartMinute,
      dayStartMinute = tbPrefs.dayStartMinute,
      dayEndMinute = tbPrefs.dayEndMinute,
      onSlotMinutesChange = preferencesViewModel::setTimeBlockSlotMinutes,
      onDefaultStartMinuteChange = preferencesViewModel::setTimeBlockDefaultStartMinute,
      onDayWindowChange = preferencesViewModel::setTimeBlockDayWindow,
      onResetDefaults = preferencesViewModel::resetTimeBlockSettings,
      onDismiss = { showBlockSettingsSheet = false },
    )
  }

  if (showDesktopSyncSheet) {
    DesktopSyncSheet(
      syncState = desktopSyncState,
      onToggleEnabled = preferencesViewModel::setDesktopSyncEnabled,
      onToggleAutoHotspotSync = preferencesViewModel::setDesktopAutoHotspotSync,
      onSavePeerUrl = preferencesViewModel::setDesktopPeerUrl,
      onSavePort = preferencesViewModel::setDesktopSyncPort,
      onRegenerateToken = preferencesViewModel::regenerateDesktopPairingToken,
      onSetPairingToken = preferencesViewModel::setDesktopPairingToken,
      onRefreshNetwork = desktopSyncCoordinator::refreshWifiStatus,
      onSyncNow = { overrideUrl ->
        desktopSyncCoordinator.syncWithDesktopNow(overridePeerUrl = overrideUrl, quiet = false)
      },
      onTestConnection = { overrideUrl ->
        desktopSyncCoordinator.runConnectionDiagnostics(overridePeerUrl = overrideUrl)
      },
      onClearActivityLog = desktopSyncCoordinator::clearActivityLog,
      onDismiss = { showDesktopSyncSheet = false },
    )
  }

  if (showJournalEditorSheet) {
    val availableAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
    val prefs by preferencesViewModel.preferences.collectAsStateWithLifecycle()
    JournalEditorSheet(
      editingEntry = editingJournalEntry,
      initialDayKey = journalInitialDayKey,
      initialPrompt = journalInitialPrompt,
      availableAims = availableAims,
      savedCustomMoods = prefs.customMoods,
      onSaveCustomMood = preferencesViewModel::addCustomMood,
      onDismiss = {
        showJournalEditorSheet = false
        editingJournalEntry = null
        journalInitialPrompt = null
      },
      onSave = { dayKey, title, content, mood, customMood, energyLevel, gratitude, promptQuestion, promptAnswer, tags, pinned, aimId, milestoneId, progressPercent ->
        journalViewModel.saveEntry(
          editingEntry = editingJournalEntry,
          dayKey = dayKey,
          title = title,
          content = content,
          mood = mood,
          customMood = customMood,
          energyLevel = energyLevel,
          gratitude = gratitude,
          promptQuestion = promptQuestion,
          promptAnswer = promptAnswer,
          tags = tags,
          pinned = pinned,
          aimId = aimId,
          milestoneId = milestoneId,
          progressPercent = progressPercent,
        )
        showJournalEditorSheet = false
        editingJournalEntry = null
        journalInitialPrompt = null
      },
      onDelete = journalViewModel::deleteEntry,
    )
  }

  val pendingMoveTargets = moveTaskTargets
  if (!pendingMoveTargets.isNullOrEmpty()) {
    val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
    val allAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
    val allJournals by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
    val allBlocks by timeBlockViewModel.allBlocksList.collectAsStateWithLifecycle()
    MoveTaskSheet(
      sourceTasks = pendingMoveTargets,
      allTasks = allTasks,
      allAims = allAims,
      allJournalEntries = allJournals,
      allBlocks = allBlocks,
      onDismiss = { moveTaskTargets = null },
      onConfirmMove = { target ->
        if (pendingMoveTargets.size == 1) {
          plannerViewModel.moveTask(pendingMoveTargets.first(), target, allTasks, allJournals, allBlocks)
        } else {
          plannerViewModel.batchMoveTasks(pendingMoveTargets, target, allTasks, allJournals, allBlocks)
        }
        moveTaskTargets = null
      },
    )
  }

  if (showMotivationEditorSheet) {
    val prefs by preferencesViewModel.preferences.collectAsStateWithLifecycle()
    val allMotivations by motivationViewModel.allMotivationsList.collectAsStateWithLifecycle()
    val usedSlots = remember(allMotivations) { allMotivations.mapTo(HashSet()) { it.slotOrder } }
    val nextFreeSlot = remember(usedSlots) { (0 until MotivationItem.MAX_ITEMS).firstOrNull { it !in usedSlots } ?: 0 }
    MotivationEditorSheet(
      editingItem = editingMotivation,
      defaultSlotOrder = nextFreeSlot,
      sectionLabel = prefs.motivationLabel,
      onDismiss = {
        showMotivationEditorSheet = false
        editingMotivation = null
      },
      onSave = { title, body, imageDataUrl, imageUrl, slotOrder ->
        motivationViewModel.saveMotivation(
          editingItem = editingMotivation,
          title = title,
          body = body,
          imageDataUrl = imageDataUrl,
          imageUrl = imageUrl,
          slotOrder = slotOrder,
        )
        showMotivationEditorSheet = false
        editingMotivation = null
      },
      onDelete = { item ->
        motivationViewModel.deleteMotivation(item)
        showMotivationEditorSheet = false
        editingMotivation = null
      },
    )
  }

  if (showAimEditorSheet) {
    val taskCategories by plannerViewModel.availableCategories.collectAsStateWithLifecycle()
    val aimCategories by aimViewModel.availableCategories.collectAsStateWithLifecycle()
    val mergedCategories = remember(aimCategories, taskCategories) {
      (aimCategories + taskCategories).distinct()
    }
    AimEditorSheet(
      editingAim = editingAim,
      availableCategories = mergedCategories,
      onDismiss = {
        showAimEditorSheet = false
        editingAim = null
      },
      onSave = { title, description, category, horizon, horizonYears, status, targetAtMillis, milestones ->
        aimViewModel.saveAim(
          editingAim = editingAim,
          title = title,
          description = description,
          category = category,
          horizon = horizon,
          horizonYears = horizonYears,
          status = status,
          targetAtMillis = targetAtMillis,
          milestones = milestones,
        )
        showAimEditorSheet = false
        editingAim = null
      },
      onDelete = aimViewModel::deleteAim,
    )
  }

  if (showLedgerEditorSheet) {
    val prefs by preferencesViewModel.preferences.collectAsStateWithLifecycle()
    LedgerEntrySheet(
      editingEntry = editingLedgerEntry,
      defaultCurrencySymbol = prefs.defaultCurrencySymbol,
      onDismiss = {
        showLedgerEditorSheet = false
        editingLedgerEntry = null
      },
      onSave = { draft ->
        ledgerViewModel.saveEntry(editingLedgerEntry, draft)
        showLedgerEditorSheet = false
        editingLedgerEntry = null
      },
    )
  }

  activeOverdueSheetTab?.let { initialTab ->
    val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
    ActiveOverdueSheet(
      initialTab = initialTab,
      allTasks = allTasks,
      onDismiss = { activeOverdueSheetTab = null },
      onToggleComplete = plannerViewModel::toggleTaskCompleted,
      onToggleSubtask = plannerViewModel::toggleSubtaskCompleted,
      onEditTask = { task ->
        activeOverdueSheetTab = null
        openEditTaskEditor(task)
      },
      onDeleteTask = plannerViewModel::deleteTask,
      onMoveToActive = moveOverdueTaskToActive,
      onOpenTaskJournal = { task, sub ->
        activeOverdueSheetTab = null
        openTaskJournal(task, sub)
      },
    )
  }

  weeklyCompletedDayKey?.let { dayKey ->
    val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
    WeeklyCompletedSheet(
      dayKey = dayKey,
      tasks = allTasks,
      onDismiss = { weeklyCompletedDayKey = null },
      onEditTask = { task ->
        weeklyCompletedDayKey = null
        openEditTaskEditor(task)
      },
      onOpenTaskJournal = { task, sub ->
        weeklyCompletedDayKey = null
        openTaskJournal(task, sub)
      },
    )
  }
}

@Composable
private fun DestinationIcon(destination: AppDestination, selected: Boolean) {
  val icon = when (destination) {
    AppDestination.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    AppDestination.AIMS -> if (selected) Icons.Filled.TrackChanges else Icons.Outlined.TrackChanges
    AppDestination.TASKS -> if (selected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle
    AppDestination.CALENDAR -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
    AppDestination.TIME_BLOCKS -> if (selected) Icons.Filled.ViewDay else Icons.Outlined.ViewDay
    AppDestination.JOURNAL -> if (selected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
    AppDestination.MOTIVATIONS -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    AppDestination.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
  }
  Icon(imageVector = icon, contentDescription = destination.label)
}

@Composable
private fun DestinationContent(
  destination: AppDestination,
  user: FirebaseUser?,
  isGuest: Boolean,
  hasNotificationPermission: Boolean,
  plannerViewModel: TaskPlannerViewModel,
  timeBlockViewModel: TimeBlockViewModel,
  journalViewModel: JournalViewModel,
  aimViewModel: AimViewModel,
  ledgerViewModel: LedgerViewModel,
  weeklySnapshotViewModel: WeeklySnapshotViewModel,
  motivationViewModel: MotivationViewModel,
  preferencesViewModel: PreferencesViewModel,
  onNavigateToDestination: (AppDestination) -> Unit,
  onCycleTheme: () -> Unit,
  onNewTaskAt: (Long?) -> Unit,
  onNewDailyTask: () -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onAddToTimeBlock: (TaskItem) -> Unit,
  onScheduleSubtaskAsBlock: (TaskItem, SubtaskItem) -> Unit,
  onEditSubtaskDetail: (TaskItem, SubtaskItem) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onSendTestNotification: () -> Unit,
  onSendTestIntervalNotification: () -> Unit,
  onGoogleUpgradeSuccess: () -> Unit,
  onExitGuestMode: () -> Unit,
  onSignOut: () -> Unit,
  onOpenBlockSettings: () -> Unit,
  desktopSyncState: DesktopSyncUiState,
  onOpenDesktopSync: () -> Unit,
  onEditBlock: (TimeBlockItem) -> Unit,
  onNewBlockAt: (Int, Int) -> Unit,
  onNewJournalEntry: (String?, String?) -> Unit,
  onEditJournalEntry: (JournalEntryItem) -> Unit,
  onOpenJournalEntry: (String) -> Unit,
  onNewAimClick: () -> Unit,
  onEditAim: (AimItem) -> Unit,
  onOpenAimDetail: (AimItem) -> Unit,
  onOpenMilestone: (AimItem, com.example.data.model.AimMilestoneItem) -> Unit,
  onOpenTaskJournal: (TaskItem, SubtaskItem?) -> Unit,
  onOpenCompletedDay: (String) -> Unit,
  onOpenActiveSheet: () -> Unit,
  onOpenOverdueSheet: () -> Unit,
  onMoveTaskToActive: (TaskItem, Long) -> Unit,
  journalInitialLedgerTab: Boolean,
  journalInitialSubTab: JournalSubTab?,
  onConsumeJournalInitialLedgerTab: () -> Unit,
  onJournalSubTabChange: (Boolean) -> Unit,
  externalOpenLedgerEntryId: String?,
  onConsumeExternalOpenLedgerEntry: () -> Unit,
  externalSelectJournalEntryId: String?,
  onConsumeExternalSelectJournalEntry: () -> Unit,
  onOpenLedgerEntryFromCalendar: (String) -> Unit,
  onNewLedgerEntry: () -> Unit,
  onEditLedgerEntry: (LedgerEntryItem) -> Unit,
  onOpenDayJournal: (String) -> Unit,
  onAddChildTask: (TaskItem) -> Unit,
  onMoveTasks: (List<TaskItem>) -> Unit,
  onOpenMotivationEditor: (MotivationItem?) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val blocksState by timeBlockViewModel.blocksUiState.collectAsStateWithLifecycle()
  val scheduledBlockTaskIds = remember(blocksState) {
    (blocksState as? UiState.Success)?.data?.mapNotNull { it.linkedTaskId }?.toSet().orEmpty()
  }
  val aimsById by aimViewModel.aimsById.collectAsStateWithLifecycle()
  val availableAims by aimViewModel.allAimsList.collectAsStateWithLifecycle()
  val saveableStateHolder = rememberSaveableStateHolder()
  saveableStateHolder.SaveableStateProvider(destination.name) {
    when (destination) {
      AppDestination.DASHBOARD -> {
        val tasksState by plannerViewModel.tasksUiState.collectAsStateWithLifecycle()
        val metrics by plannerViewModel.dashboardMetrics.collectAsStateWithLifecycle()
        val journalMetrics by journalViewModel.journalMetrics.collectAsStateWithLifecycle()
        val aimMetrics by aimViewModel.aimDashboardMetrics.collectAsStateWithLifecycle()
        val isOnline by plannerViewModel.isOnline.collectAsStateWithLifecycle()
        val hasPendingWrites by plannerViewModel.hasPendingWrites.collectAsStateWithLifecycle()
        val themeMode by preferencesViewModel.themeMode.collectAsStateWithLifecycle()
        val prefs by preferencesViewModel.preferences.collectAsStateWithLifecycle()
        val allJournalEntries by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
        val allMotivations by motivationViewModel.allMotivationsList.collectAsStateWithLifecycle()
        DashboardScreen(
          userDisplayName = if (isGuest) "Guest" else user?.displayName,
          tasksState = tasksState,
          metrics = metrics,
          journalMetrics = journalMetrics,
          aimMetrics = aimMetrics,
          aimsById = aimsById,
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
          themeMode = themeMode,
          scheduledBlockTaskIds = scheduledBlockTaskIds,
          onCycleTheme = onCycleTheme,
          onToggleTaskComplete = plannerViewModel::toggleTaskCompleted,
          onToggleSubtask = plannerViewModel::toggleSubtaskCompleted,
          onToggleSubtaskChild = { task, subId, childId ->
            plannerViewModel.toggleSubtaskChildCompleted(task, subId, childId)
          },
          onSaveDailyLogNote = plannerViewModel::saveDailyLogNote,
          onAddSubtask = plannerViewModel::addSubtask,
          onMoveSubtask = plannerViewModel::reorderSubtasks,
          onUpdateSubtaskReminder = plannerViewModel::updateSubtaskReminder,
          onEditSubtaskDetail = onEditSubtaskDetail,
          onScheduleSubtaskAsBlock = onScheduleSubtaskAsBlock,
          onRequestNotificationPermission = onRequestNotificationPermission,
          onAddToTimeBlock = onAddToTimeBlock,
          onTaskClick = onEditTask,
          onNavigateToTasksWithPriority = { priority ->
            plannerViewModel.clearFilters()
            plannerViewModel.setFilterScope(TaskFilterScope.TODAY)
            if (priority != null) plannerViewModel.togglePriorityFilter(priority)
            onNavigateToDestination(AppDestination.TASKS)
          },
          onNavigateToOverdue = {
            plannerViewModel.clearFilters()
            plannerViewModel.setFilterScope(TaskFilterScope.OVERDUE)
            onNavigateToDestination(AppDestination.TASKS)
          },
          onNavigateToAims = { onNavigateToDestination(AppDestination.AIMS) },
          onNewAimClick = onNewAimClick,
          onFilterTasksByAim = { aimId ->
            plannerViewModel.clearFilters()
            plannerViewModel.setFilterScope(TaskFilterScope.ALL)
            plannerViewModel.setAimFilter(aimId)
            onNavigateToDestination(AppDestination.TASKS)
          },
          onNavigateToJournal = { onNavigateToDestination(AppDestination.JOURNAL) },
          onNewJournalEntry = {
            onNavigateToDestination(AppDestination.JOURNAL)
            onNewJournalEntry(null, null)
          },
          onNavigateToTimeBlocks = { onNavigateToDestination(AppDestination.TIME_BLOCKS) },
          onOpenActiveSheet = onOpenActiveSheet,
          onOpenOverdueSheet = onOpenOverdueSheet,
          journalEntries = allJournalEntries,
          onOpenTaskJournal = onOpenTaskJournal,
          onOpenCompletedDay = onOpenCompletedDay,
          onNewTaskClick = { onNewTaskAt(null) },
          motivationLabel = prefs.motivationLabel,
          motivations = allMotivations,
          onOpenMotivations = { onNavigateToDestination(AppDestination.MOTIVATIONS) },
          onSelectMotivation = { onOpenMotivationEditor(it) },
          onAddMotivation = { onOpenMotivationEditor(null) },
        )
      }

      AppDestination.AIMS -> {
        val aimsState by aimViewModel.aimsUiState.collectAsStateWithLifecycle()
        val filteredAims by aimViewModel.filteredAims.collectAsStateWithLifecycle()
        val groupedAims by aimViewModel.aimsGroupedByCategory.collectAsStateWithLifecycle()
        val selectedAim by aimViewModel.selectedAim.collectAsStateWithLifecycle()
        val viewMode by aimViewModel.viewMode.collectAsStateWithLifecycle()
        val selectedStatus by aimViewModel.selectedStatusFilter.collectAsStateWithLifecycle()
        val selectedCategory by aimViewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
        val selectedHorizon by aimViewModel.selectedHorizonFilter.collectAsStateWithLifecycle()
        val maxHorizonYears by aimViewModel.maxHorizonYearsFilter.collectAsStateWithLifecycle()
        val availableCategories by aimViewModel.availableCategories.collectAsStateWithLifecycle()
        val searchQuery by aimViewModel.searchQuery.collectAsStateWithLifecycle()
        val linkedStatsByAimId by aimViewModel.linkedStatsByAimId.collectAsStateWithLifecycle()
        val aimProgressByAimId by aimViewModel.aimProgressByAimId.collectAsStateWithLifecycle()
        val milestoneProgressById by aimViewModel.milestoneProgressById.collectAsStateWithLifecycle()
        val aimMetrics by aimViewModel.aimDashboardMetrics.collectAsStateWithLifecycle()
        val isOnline by plannerViewModel.isOnline.collectAsStateWithLifecycle()
        val hasPendingWrites by plannerViewModel.hasPendingWrites.collectAsStateWithLifecycle()
        AimsScreen(
          aimsState = aimsState,
          filteredAims = filteredAims,
          groupedAims = groupedAims,
          selectedAim = selectedAim,
          viewMode = viewMode,
          selectedStatus = selectedStatus,
          selectedCategory = selectedCategory,
          selectedHorizon = selectedHorizon,
          maxHorizonYears = maxHorizonYears,
          availableCategories = availableCategories,
          searchQuery = searchQuery,
          linkedStatsByAimId = linkedStatsByAimId,
          aimProgressByAimId = aimProgressByAimId,
          milestoneProgressById = milestoneProgressById,
          metrics = aimMetrics,
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
          onViewModeChange = aimViewModel::setViewMode,
          onToggleStatus = aimViewModel::toggleStatusFilter,
          onToggleCategory = aimViewModel::toggleCategoryFilter,
          onToggleHorizon = aimViewModel::toggleHorizonFilter,
          onMaxHorizonYearsChange = aimViewModel::setMaxHorizonYearsFilter,
          onSearchQueryChange = aimViewModel::setSearchQuery,
          onClearFilters = aimViewModel::clearFilters,
          onSelectAim = { aimViewModel.selectAim(it.id) },
          onClearSelectedAim = { aimViewModel.selectAim(null) },
          onEditAim = onEditAim,
          onUpdateAimStatus = aimViewModel::updateAimStatus,
          onToggleMilestone = aimViewModel::toggleMilestoneCompleted,
          onAddMilestone = aimViewModel::addMilestone,
          onDeleteMilestone = aimViewModel::deleteMilestone,
          onMoveMilestone = aimViewModel::reorderMilestones,
          onOpenMilestone = onOpenMilestone,
          onOpenAimDetail = onOpenAimDetail,
          onDeleteAim = aimViewModel::deleteAim,
          onNewAimClick = onNewAimClick,
          onViewLinkedTasks = { aim ->
            plannerViewModel.clearFilters()
            plannerViewModel.setFilterScope(TaskFilterScope.ALL)
            plannerViewModel.setAimFilter(aim.id)
            onNavigateToDestination(AppDestination.TASKS)
          },
          onBuildExportJson = { aimViewModel.buildExportJson(onlyFiltered = false) },
          onBuildExportMarkdown = { aimViewModel.buildExportMarkdown(onlyFiltered = false) },
          onShowMessage = onShowMessage,
        )
      }

      AppDestination.TASKS -> {
        val tasksState by plannerViewModel.tasksUiState.collectAsStateWithLifecycle()
        val filteredTasks by plannerViewModel.filteredTasks.collectAsStateWithLifecycle()
        val selectedTask by plannerViewModel.selectedTask.collectAsStateWithLifecycle()
        val filterScope by plannerViewModel.filterScope.collectAsStateWithLifecycle()
        val selectedPriority by plannerViewModel.selectedPriority.collectAsStateWithLifecycle()
        val selectedCategory by plannerViewModel.selectedCategory.collectAsStateWithLifecycle()
        val selectedAimId by plannerViewModel.selectedAimId.collectAsStateWithLifecycle()
        val availableCategories by plannerViewModel.availableCategories.collectAsStateWithLifecycle()
        val searchQuery by plannerViewModel.searchQuery.collectAsStateWithLifecycle()
        val isOnline by plannerViewModel.isOnline.collectAsStateWithLifecycle()
        val hasPendingWrites by plannerViewModel.hasPendingWrites.collectAsStateWithLifecycle()
        val scopeCounts by plannerViewModel.scopeCounts.collectAsStateWithLifecycle()
        val allJournalEntries by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
        val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
        TasksScreen(
          tasksState = tasksState,
          filteredTasks = filteredTasks,
          selectedTask = selectedTask,
          filterScope = filterScope,
          selectedPriority = selectedPriority,
          selectedCategory = selectedCategory,
          selectedAimId = selectedAimId,
          availableAims = availableAims,
          aimsById = aimsById,
          availableCategories = availableCategories,
          searchQuery = searchQuery,
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
          scopeCounts = scopeCounts,
          scheduledBlockTaskIds = scheduledBlockTaskIds,
          onQuickAddTask = plannerViewModel::quickAddTask,
          onFilterScopeChange = plannerViewModel::setFilterScope,
          onTogglePriority = plannerViewModel::togglePriorityFilter,
          onToggleCategory = plannerViewModel::toggleCategoryFilter,
          onToggleAimFilter = plannerViewModel::toggleAimFilter,
          onSearchQueryChange = plannerViewModel::setSearchQuery,
          onClearFilters = plannerViewModel::clearFilters,
          onSelectTask = { plannerViewModel.selectTask(it.id) },
          onClearSelectedTask = { plannerViewModel.selectTask(null) },
          onEditTask = onEditTask,
          onToggleTaskComplete = plannerViewModel::toggleTaskCompleted,
          onToggleSubtask = plannerViewModel::toggleSubtaskCompleted,
          onToggleSubtaskChild = { task, subId, childId ->
            plannerViewModel.toggleSubtaskChildCompleted(task, subId, childId)
          },
          onSaveDailyLogNote = plannerViewModel::saveDailyLogNote,
          onAddSubtask = plannerViewModel::addSubtask,
          onDeleteSubtask = plannerViewModel::deleteSubtask,
          onMoveSubtask = plannerViewModel::reorderSubtasks,
          onUpdateSubtaskReminder = plannerViewModel::updateSubtaskReminder,
          onEditSubtaskDetail = onEditSubtaskDetail,
          onScheduleSubtaskAsBlock = onScheduleSubtaskAsBlock,
          onRequestNotificationPermission = onRequestNotificationPermission,
          onAddToTimeBlock = onAddToTimeBlock,
          onMoveToActive = onMoveTaskToActive,
          journalEntries = allJournalEntries,
          onOpenTaskJournal = onOpenTaskJournal,
          onDeleteTask = plannerViewModel::deleteTask,
          onNewTaskClick = { onNewTaskAt(null) },
          allTasks = allTasks,
          onReorderSiblingTasks = plannerViewModel::reorderSiblingTasks,
          onAddChildTask = onAddChildTask,
          onMoveTask = { task -> onMoveTasks(listOf(task)) },
          onBatchMoveTasks = onMoveTasks,
          onBatchCompleteTasks = plannerViewModel::batchToggleCompleted,
          onBatchDeleteTasks = { targets ->
            targets.forEach { t -> plannerViewModel.deleteTaskWithSubtree(t, allTasks) }
          },
          onDeleteTaskWithSubtree = { t -> plannerViewModel.deleteTaskWithSubtree(t, allTasks) },
        )
      }

      AppDestination.CALENDAR -> {
        val tasksState by plannerViewModel.tasksUiState.collectAsStateWithLifecycle()
        val todayKey by plannerViewModel.calendarTodayKey.collectAsStateWithLifecycle()
        val tasksIndex by plannerViewModel.calendarTasksIndex.collectAsStateWithLifecycle()
        val unscheduledActiveTasks by plannerViewModel.unscheduledActiveTasks.collectAsStateWithLifecycle()
        val isOnline by plannerViewModel.isOnline.collectAsStateWithLifecycle()
        val hasPendingWrites by plannerViewModel.hasPendingWrites.collectAsStateWithLifecycle()
        val ledgerEntries by ledgerViewModel.allEntriesList.collectAsStateWithLifecycle()
        val allBlocks by timeBlockViewModel.allBlocksList.collectAsStateWithLifecycle()
        val allJournalEntries by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
        val preferences by preferencesViewModel.preferences.collectAsStateWithLifecycle()
        CalendarScreen(
          tasksState = tasksState,
          todayKey = todayKey,
          tasksIndex = tasksIndex,
          unscheduledActiveTasks = unscheduledActiveTasks,
          aimsById = aimsById,
          ledgerEntries = ledgerEntries,
          blocks = allBlocks,
          journalEntries = allJournalEntries,
          defaultCurrencySymbol = preferences.defaultCurrencySymbol,
          onOpenLedgerEntry = onOpenLedgerEntryFromCalendar,
          onOpenBlock = onEditBlock,
          onOpenJournalEntry = onOpenJournalEntry,
          onQuickAddTaskForDay = { title, dueMillis ->
            plannerViewModel.saveTask(
              editingTask = null,
              title = title,
              notes = "",
              priority = com.example.data.model.TaskPriority.MEDIUM,
              category = "Personal",
              dueAtMillis = dueMillis,
              reminderEnabled = false,
            )
          },
          onRefreshToday = plannerViewModel::refreshCalendarTodayKey,
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
          onToggleTaskComplete = plannerViewModel::toggleTaskCompleted,
          onToggleSubtask = plannerViewModel::toggleSubtaskCompleted,
          onAddSubtask = plannerViewModel::addSubtask,
          onMoveSubtask = plannerViewModel::reorderSubtasks,
          onUpdateSubtaskReminder = plannerViewModel::updateSubtaskReminder,
          onRequestNotificationPermission = onRequestNotificationPermission,
          onEditTask = onEditTask,
          onDeleteTask = plannerViewModel::deleteTask,
          onNewTaskAt = { dueMillis -> onNewTaskAt(dueMillis) },
        )
      }

      AppDestination.TIME_BLOCKS -> {
        val blocksState by timeBlockViewModel.blocksUiState.collectAsStateWithLifecycle()
        val selectedDayKey by timeBlockViewModel.selectedDayKey.collectAsStateWithLifecycle()
        val selectedDayBlocks by timeBlockViewModel.selectedDayBlocks.collectAsStateWithLifecycle()
        val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
        val tasksById = remember(allTasks) { allTasks.associateBy { it.id } }
        val tbPrefs by preferencesViewModel.timeBlockPrefs.collectAsStateWithLifecycle()
        val isOnline by plannerViewModel.isOnline.collectAsStateWithLifecycle()
        val hasPendingWrites by plannerViewModel.hasPendingWrites.collectAsStateWithLifecycle()
        TimeBlockingScreen(
          blocksState = blocksState,
          selectedDayKey = selectedDayKey,
          selectedDayBlocks = selectedDayBlocks,
          tasksById = tasksById,
          aimsById = aimsById,
          slotMinutes = tbPrefs.slotMinutes,
          dayStartMinute = tbPrefs.dayStartMinute,
          dayEndMinute = tbPrefs.dayEndMinute,
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
          onSlotMinutesChange = preferencesViewModel::setTimeBlockSlotMinutes,
          onPreviousDay = { timeBlockViewModel.shiftDay(-1) },
          onNextDay = { timeBlockViewModel.shiftDay(1) },
          onJumpToday = timeBlockViewModel::jumpToToday,
          onOpenSettings = onOpenBlockSettings,
          onToggleCompleted = timeBlockViewModel::toggleCompleted,
          onEditBlock = onEditBlock,
          onOpenLinkedTask = onEditTask,
          onToggleLinkedSubtask = plannerViewModel::toggleSubtaskCompleted,
          onToggleLinkedSubtaskForDay = plannerViewModel::toggleSubtaskCompleted,
          onToggleLinkedSubtaskChild = plannerViewModel::toggleSubtaskChildCompleted,
          onOpenSubtaskEditor = onEditSubtaskDetail,
          onDeleteBlock = timeBlockViewModel::deleteTimeBlock,
          onNewBlockAt = onNewBlockAt,
        )
      }

      AppDestination.JOURNAL -> {
        val entriesState by journalViewModel.entriesUiState.collectAsStateWithLifecycle()
        val filteredEntries by journalViewModel.filteredEntries.collectAsStateWithLifecycle()
        val selectedEntry by journalViewModel.selectedEntry.collectAsStateWithLifecycle()
        val metrics by journalViewModel.journalMetrics.collectAsStateWithLifecycle()
        val selectedMoodFilter by journalViewModel.selectedMoodFilter.collectAsStateWithLifecycle()
        val pinnedOnly by journalViewModel.pinnedOnly.collectAsStateWithLifecycle()
        val searchQuery by journalViewModel.searchQuery.collectAsStateWithLifecycle()
        val isOnline by plannerViewModel.isOnline.collectAsStateWithLifecycle()
        val hasPendingWrites by plannerViewModel.hasPendingWrites.collectAsStateWithLifecycle()
        val ledgerState by ledgerViewModel.ledgerUiState.collectAsStateWithLifecycle()
        val filteredLedgerEntries by ledgerViewModel.filteredEntries.collectAsStateWithLifecycle()
        val ledgerSummary by ledgerViewModel.summaryMetrics.collectAsStateWithLifecycle()
        val ledgerFilterState by ledgerViewModel.filterState.collectAsStateWithLifecycle()
        val activeLedgerCount by ledgerViewModel.activeEntryCount.collectAsStateWithLifecycle()
        val weeklySnapshots by weeklySnapshotViewModel.snapshots.collectAsStateWithLifecycle()
        val allTasks by plannerViewModel.allTasksList.collectAsStateWithLifecycle()
        val allBlocks by timeBlockViewModel.allBlocksList.collectAsStateWithLifecycle()
        val allJournalEntries by journalViewModel.allEntriesList.collectAsStateWithLifecycle()
        val preferences by preferencesViewModel.preferences.collectAsStateWithLifecycle()
        JournalScreen(
          entriesState = entriesState,
          filteredEntries = filteredEntries,
          selectedEntry = selectedEntry,
          metrics = metrics,
          selectedMoodFilter = selectedMoodFilter,
          pinnedOnly = pinnedOnly,
          searchQuery = searchQuery,
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
          onToggleMoodFilter = journalViewModel::toggleMoodFilter,
          onTogglePinnedOnly = journalViewModel::togglePinnedOnly,
          onSearchQueryChange = journalViewModel::setSearchQuery,
          onClearFilters = journalViewModel::clearFilters,
          onSelectEntry = { journalViewModel.selectEntry(it.id) },
          onClearSelectedEntry = { journalViewModel.selectEntry(null) },
          onTogglePinned = journalViewModel::togglePinned,
          onEditEntry = onEditJournalEntry,
          onDeleteEntry = journalViewModel::deleteEntry,
          onNewEntry = onNewJournalEntry,
          ledgerState = ledgerState,
          filteredLedgerEntries = filteredLedgerEntries,
          ledgerSummary = ledgerSummary,
          ledgerFilterState = ledgerFilterState,
          activeLedgerCount = activeLedgerCount,
          defaultCurrencySymbol = preferences.defaultCurrencySymbol,
          initialLedgerTab = journalInitialLedgerTab,
          initialSubTab = journalInitialSubTab,
          onConsumeInitialLedgerTab = onConsumeJournalInitialLedgerTab,
          onSubTabChange = onJournalSubTabChange,
          externalOpenLedgerEntryId = externalOpenLedgerEntryId,
          onConsumeExternalOpenLedgerEntry = onConsumeExternalOpenLedgerEntry,
          externalSelectEntryId = externalSelectJournalEntryId,
          onConsumeExternalSelectEntry = onConsumeExternalSelectJournalEntry,
          weeklySnapshots = weeklySnapshots,
          allTasks = allTasks,
          allBlocks = allBlocks,
          allJournalEntries = allJournalEntries,
          currentUserId = user?.uid ?: "guest",
          onRestoreArchivedTask = plannerViewModel::restoreArchivedTask,
          onDeleteWeeklySnapshot = { id -> weeklySnapshotViewModel.deleteSnapshot(id) },
          onShowWeeklyMessage = onShowMessage,
          onToggleDailyTaskComplete = { task, _ -> plannerViewModel.toggleTaskCompleted(task) },
          onToggleDailySubtaskComplete = { task, subId, _ -> plannerViewModel.toggleSubtaskCompleted(task, subId) },
          onToggleDailyChildComplete = { task, subId, childId, _ -> plannerViewModel.toggleSubtaskChildCompleted(task, subId, childId) },
          onSaveDailyTaskNote = plannerViewModel::saveDailyLogNote,
          onEditDailyTask = onEditTask,
          onNewDailyTask = onNewDailyTask,
          aims = availableAims,
          onOpenMilestone = onOpenMilestone,
          onOpenTaskJournal = onOpenTaskJournal,
          onLedgerToggleTypeFilter = ledgerViewModel::toggleTypeFilter,
          onLedgerToggleStatusFilter = ledgerViewModel::toggleStatusFilter,
          onLedgerToggleKindFilter = ledgerViewModel::toggleKindFilter,
          onLedgerSearchQueryChange = ledgerViewModel::setSearchQuery,
          onLedgerClearFilters = ledgerViewModel::clearFilters,
          onNewLedgerEntry = onNewLedgerEntry,
          onEditLedgerEntry = onEditLedgerEntry,
          onMarkLedgerReturned = ledgerViewModel::markReturned,
          onReopenLedgerEntry = ledgerViewModel::reopenEntry,
          onDeleteLedgerEntry = ledgerViewModel::deleteEntry,
          onOpenDayJournal = onOpenDayJournal,
        )
      }

      AppDestination.MOTIVATIONS -> {
        val motivationsState by motivationViewModel.motivationsUiState.collectAsStateWithLifecycle()
        val preferences by preferencesViewModel.preferences.collectAsStateWithLifecycle()
        MotivationScreen(
          sectionLabel = preferences.motivationLabel,
          motivationsState = motivationsState,
          onAddNew = { onOpenMotivationEditor(null) },
          onEdit = { onOpenMotivationEditor(it) },
          onDelete = motivationViewModel::deleteMotivation,
          onMoveSlot = motivationViewModel::moveSlot,
        )
      }

      AppDestination.SETTINGS -> {
        val preferences by preferencesViewModel.preferences.collectAsStateWithLifecycle()
        val isOnline by plannerViewModel.isOnline.collectAsStateWithLifecycle()
        val hasPendingWrites by plannerViewModel.hasPendingWrites.collectAsStateWithLifecycle()
        SettingsScreen(
          userDisplayName = if (isGuest) "Guest" else user?.displayName,
          userEmail = user?.email,
          userPhotoUrl = user?.photoUrl?.toString(),
          isGuest = isGuest,
          preferences = preferences,
          hasNotificationPermission = hasNotificationPermission,
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          onThemeModeChange = preferencesViewModel::setThemeMode,
          onTaskRemindersChange = preferencesViewModel::setTaskRemindersEnabled,
          onMorningDigestChange = preferencesViewModel::setMorningDigestEnabled,
          onMorningDigestTimeChange = preferencesViewModel::setMorningDigestTime,
          onIntervalNotificationsChange = preferencesViewModel::setIntervalNotificationsEnabled,
          onIntervalModeChange = preferencesViewModel::setIntervalNotificationMode,
          onSpecifiedIntervalChange = preferencesViewModel::setSpecifiedIntervalMinutes,
          onRandomIntervalRangeChange = preferencesViewModel::setRandomIntervalRange,
          onIntervalPauseOvernightChange = preferencesViewModel::setIntervalPauseOvernight,
          onRequestNotificationPermission = onRequestNotificationPermission,
          onSendTestNotification = onSendTestNotification,
          onSendTestIntervalNotification = onSendTestIntervalNotification,
          onGoogleUpgradeSuccess = onGoogleUpgradeSuccess,
          onExitGuestMode = onExitGuestMode,
          onSignOut = onSignOut,
          onOpenTimeBlockSettings = onOpenBlockSettings,
          desktopSyncState = desktopSyncState,
          onOpenDesktopSync = onOpenDesktopSync,
          onDefaultCurrencySymbolChange = preferencesViewModel::setDefaultCurrencySymbol,
          onMotivationLabelChange = preferencesViewModel::setMotivationLabel,
          onAddCustomMood = preferencesViewModel::addCustomMood,
          onRemoveCustomMood = preferencesViewModel::removeCustomMood,
        )
      }
    }
  }
}
