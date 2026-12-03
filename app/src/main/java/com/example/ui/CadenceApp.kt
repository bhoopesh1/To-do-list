package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.data.model.AppDestination
import com.example.data.model.TaskFilterScope
import com.example.data.model.TaskItem
import com.example.data.model.ThemeMode
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ConnectivityObserver
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.FirestoreTaskDataSource
import com.example.data.repository.GuestTaskLocalDataSource
import com.example.data.repository.TaskRepository
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderScheduler
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TaskEditorSheet
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.CadenceTheme
import com.example.viewmodel.PlannerEvent
import com.example.viewmodel.PreferencesViewModel
import com.example.viewmodel.ReminderSyncBridge
import com.example.viewmodel.TaskPlannerViewModel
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

  val prefs by preferencesViewModel.preferences.collectAsStateWithLifecycle()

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

  LaunchedEffect(Unit) {
    val initialPrefs = prefsRepo.getCurrentPreferences()
    if (!initialPrefs.isGuestMode) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        onUnauthenticated = {},
        scope = scope,
      )
    }
  }

  // If user signs in with Google after using Guest Mode, migrate any local guest tasks into Firestore
  LaunchedEffect(currentUser?.uid) {
    val uid = currentUser?.uid ?: return@LaunchedEffect
    prefsRepo.setGuestMode(false)
    val guestStore = GuestTaskLocalDataSource(appContext)
    val guestTasks = guestStore.getAllTasks()
    if (guestTasks.isNotEmpty()) {
      val repo = TaskRepository(FirestoreProvider.getInstance(appContext))
      var migratedAll = true
      guestTasks.forEach { task ->
        val createResult = repo.createTask(
          userId = uid,
          title = task.title,
          notes = task.notes,
          priority = task.priorityTier,
          category = task.category,
          dueAtMillis = task.dueAtMillis,
          reminderEnabled = task.reminderEnabled,
        )
        createResult.onSuccess { createdId ->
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
  }

  fun cycleThemeMode() {
    val next = when (prefs.themeMode) {
      ThemeMode.SYSTEM -> ThemeMode.DARK
      ThemeMode.DARK -> ThemeMode.LIGHT
      ThemeMode.LIGHT -> ThemeMode.SYSTEM
    }
    preferencesViewModel.setThemeMode(next)
  }

  CadenceTheme(themeMode = prefs.themeMode) {
    val user = currentUser
    if (user == null && !prefs.isGuestMode) {
      AuthScreen(
        themeMode = prefs.themeMode,
        onCycleTheme = ::cycleThemeMode,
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
          preferences = prefs,
          preferencesViewModel = preferencesViewModel,
          onCycleTheme = ::cycleThemeMode,
          onGoogleUpgradeSuccess = {
            preferencesViewModel.setGuestMode(false)
            currentUser = Firebase.auth.currentUser
          },
          onExitGuestMode = {
            preferencesViewModel.setGuestMode(false)
          },
          onSignOut = {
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

@Composable
private fun AuthenticatedCadenceShell(
  sessionKey: String,
  user: FirebaseUser?,
  isGuest: Boolean,
  preferences: AppPreferences,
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
  val plannerViewModel: TaskPlannerViewModel = viewModel(
    key = sessionKey,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        val appContext = app.applicationContext
        val prefsRepo = PreferencesRepository(appContext)
        val dataSource = if (user != null) {
          FirestoreTaskDataSource(
            userId = user.uid,
            repository = TaskRepository(FirestoreProvider.getInstance(appContext)),
          )
        } else {
          GuestTaskLocalDataSource(appContext)
        }
        TaskPlannerViewModel(
          dataSource = dataSource,
          isGuest = isGuest,
          preferencesRepository = prefsRepo,
          connectivityObserver = ConnectivityObserver(appContext),
          reminderSyncBridge = ReminderSyncBridge(appContext, prefsRepo),
        )
      }
    },
  )

  var currentDestination by rememberSaveable { mutableStateOf(AppDestination.DASHBOARD) }
  var showEditorSheet by remember { mutableStateOf(false) }
  var editingTask by remember { mutableStateOf<TaskItem?>(null) }

  var hasNotificationPermission by remember {
    mutableStateOf(NotificationHelper.hasNotificationPermission(context))
  }

  val snackbarHostState = remember { SnackbarHostState() }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasNotificationPermission = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
  }

  fun requestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !NotificationHelper.hasNotificationPermission(context)
    ) {
      permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      hasNotificationPermission = true
    }
  }

  LaunchedEffect(
    preferences.morningDigestEnabled,
    preferences.morningDigestHour,
    preferences.morningDigestMinute,
  ) {
    ReminderScheduler.scheduleMorningDigest(
      context = context,
      enabled = preferences.morningDigestEnabled,
      hour = preferences.morningDigestHour,
      minute = preferences.morningDigestMinute,
    )
  }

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

  if (currentDestination != AppDestination.DASHBOARD) {
    BackHandler { currentDestination = AppDestination.DASHBOARD }
  }

  val tasksState by plannerViewModel.tasksUiState.collectAsStateWithLifecycle()
  val metrics by plannerViewModel.dashboardMetrics.collectAsStateWithLifecycle()
  val filteredTasks by plannerViewModel.filteredTasks.collectAsStateWithLifecycle()
  val selectedTask by plannerViewModel.selectedTask.collectAsStateWithLifecycle()
  val filterScope by plannerViewModel.filterScope.collectAsStateWithLifecycle()
  val selectedPriority by plannerViewModel.selectedPriority.collectAsStateWithLifecycle()
  val selectedCategory by plannerViewModel.selectedCategory.collectAsStateWithLifecycle()
  val availableCategories by plannerViewModel.availableCategories.collectAsStateWithLifecycle()
  val searchQuery by plannerViewModel.searchQuery.collectAsStateWithLifecycle()
  val isOnline by plannerViewModel.isOnline.collectAsStateWithLifecycle()
  val hasPendingWrites by plannerViewModel.hasPendingWrites.collectAsStateWithLifecycle()

  fun openNewTaskEditor() {
    editingTask = null
    showEditorSheet = true
  }

  fun openEditTaskEditor(task: TaskItem) {
    editingTask = task
    showEditorSheet = true
  }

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
              onClick = ::openNewTaskEditor,
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.testTag("rail_new_task_fab"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.action_new_task),
              )
            }
            Spacer(modifier = Modifier.height(12.dp))
          },
          modifier = Modifier.fillMaxHeight(),
        ) {
          AppDestination.entries.forEach { destination ->
            val selected = currentDestination == destination
            NavigationRailItem(
              selected = selected,
              onClick = { currentDestination = destination },
              icon = { DestinationIcon(destination = destination, selected = selected) },
              label = { Text(destination.label) },
              modifier = Modifier.testTag("nav_rail_${destination.name.lowercase()}"),
            )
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
            DestinationContent(
              destination = currentDestination,
              user = user,
              isGuest = isGuest,
              preferences = preferences,
              hasNotificationPermission = hasNotificationPermission,
              tasksState = tasksState,
              metrics = metrics,
              filteredTasks = filteredTasks,
              selectedTask = selectedTask,
              filterScope = filterScope,
              selectedPriority = selectedPriority,
              selectedCategory = selectedCategory,
              availableCategories = availableCategories,
              searchQuery = searchQuery,
              isOnline = isOnline,
              hasPendingWrites = hasPendingWrites,
              onCycleTheme = onCycleTheme,
              onNavigateToTasksWithPriority = { priority ->
                plannerViewModel.clearFilters()
                plannerViewModel.setFilterScope(TaskFilterScope.TODAY)
                if (priority != null) plannerViewModel.togglePriorityFilter(priority)
                currentDestination = AppDestination.TASKS
              },
              onNavigateToOverdue = {
                plannerViewModel.clearFilters()
                plannerViewModel.setFilterScope(TaskFilterScope.OVERDUE)
                currentDestination = AppDestination.TASKS
              },
              onNewTask = ::openNewTaskEditor,
              onEditTask = ::openEditTaskEditor,
              onSelectTask = { plannerViewModel.selectTask(it.id) },
              onClearSelectedTask = { plannerViewModel.selectTask(null) },
              onToggleTaskComplete = plannerViewModel::toggleTaskCompleted,
              onDeleteTask = plannerViewModel::deleteTask,
              onFilterScopeChange = plannerViewModel::setFilterScope,
              onTogglePriority = plannerViewModel::togglePriorityFilter,
              onToggleCategory = plannerViewModel::toggleCategoryFilter,
              onSearchQueryChange = plannerViewModel::setSearchQuery,
              onClearFilters = plannerViewModel::clearFilters,
              onThemeModeChange = preferencesViewModel::setThemeMode,
              onTaskRemindersChange = preferencesViewModel::setTaskRemindersEnabled,
              onMorningDigestChange = preferencesViewModel::setMorningDigestEnabled,
              onMorningDigestTimeChange = preferencesViewModel::setMorningDigestTime,
              onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded,
              onSendTestNotification = {
                if (!NotificationHelper.hasNotificationPermission(context)) {
                  requestNotificationPermissionIfNeeded()
                } else {
                  preferencesViewModel.sendTestDigestNotification()
                }
              },
              onGoogleUpgradeSuccess = onGoogleUpgradeSuccess,
              onExitGuestMode = onExitGuestMode,
              onSignOut = onSignOut,
            )
          }
        }
      }
    } else {
      Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
          ) {
            AppDestination.entries.forEach { destination ->
              val selected = currentDestination == destination
              NavigationBarItem(
                selected = selected,
                onClick = { currentDestination = destination },
                icon = { DestinationIcon(destination = destination, selected = selected) },
                label = { Text(destination.label) },
                modifier = Modifier.testTag("nav_bar_${destination.name.lowercase()}"),
              )
            }
          }
        },
        floatingActionButton = {
          if (currentDestination != AppDestination.SETTINGS) {
            ExtendedFloatingActionButton(
              onClick = ::openNewTaskEditor,
              icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
              text = { Text(stringResource(R.string.action_new_task)) },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.testTag("new_task_fab"),
            )
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          DestinationContent(
            destination = currentDestination,
            user = user,
            isGuest = isGuest,
            preferences = preferences,
            hasNotificationPermission = hasNotificationPermission,
            tasksState = tasksState,
            metrics = metrics,
            filteredTasks = filteredTasks,
            selectedTask = selectedTask,
            filterScope = filterScope,
            selectedPriority = selectedPriority,
            selectedCategory = selectedCategory,
            availableCategories = availableCategories,
            searchQuery = searchQuery,
            isOnline = isOnline,
            hasPendingWrites = hasPendingWrites,
            onCycleTheme = onCycleTheme,
            onNavigateToTasksWithPriority = { priority ->
              plannerViewModel.clearFilters()
              plannerViewModel.setFilterScope(TaskFilterScope.TODAY)
              if (priority != null) plannerViewModel.togglePriorityFilter(priority)
              currentDestination = AppDestination.TASKS
            },
            onNavigateToOverdue = {
              plannerViewModel.clearFilters()
              plannerViewModel.setFilterScope(TaskFilterScope.OVERDUE)
              currentDestination = AppDestination.TASKS
            },
            onNewTask = ::openNewTaskEditor,
            onEditTask = ::openEditTaskEditor,
            onSelectTask = { plannerViewModel.selectTask(it.id) },
            onClearSelectedTask = { plannerViewModel.selectTask(null) },
            onToggleTaskComplete = plannerViewModel::toggleTaskCompleted,
            onDeleteTask = plannerViewModel::deleteTask,
            onFilterScopeChange = plannerViewModel::setFilterScope,
            onTogglePriority = plannerViewModel::togglePriorityFilter,
            onToggleCategory = plannerViewModel::toggleCategoryFilter,
            onSearchQueryChange = plannerViewModel::setSearchQuery,
            onClearFilters = plannerViewModel::clearFilters,
            onThemeModeChange = preferencesViewModel::setThemeMode,
            onTaskRemindersChange = preferencesViewModel::setTaskRemindersEnabled,
            onMorningDigestChange = preferencesViewModel::setMorningDigestEnabled,
            onMorningDigestTimeChange = preferencesViewModel::setMorningDigestTime,
            onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded,
            onSendTestNotification = {
              if (!NotificationHelper.hasNotificationPermission(context)) {
                requestNotificationPermissionIfNeeded()
              } else {
                preferencesViewModel.sendTestDigestNotification()
              }
            },
            onGoogleUpgradeSuccess = onGoogleUpgradeSuccess,
            onExitGuestMode = onExitGuestMode,
            onSignOut = onSignOut,
          )
        }
      }
    }
  }

  if (showEditorSheet) {
    TaskEditorSheet(
      editingTask = editingTask,
      availableCategories = availableCategories,
      onDismiss = { showEditorSheet = false },
      onSave = { title, notes, priority, category, dueAtMillis, reminderEnabled ->
        plannerViewModel.saveTask(
          editingTask = editingTask,
          title = title,
          notes = notes,
          priority = priority,
          category = category,
          dueAtMillis = dueAtMillis,
          reminderEnabled = reminderEnabled,
        )
        showEditorSheet = false
      },
      onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded,
    )
  }
}

@Composable
private fun DestinationIcon(destination: AppDestination, selected: Boolean) {
  val icon = when (destination) {
    AppDestination.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    AppDestination.TASKS -> if (selected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle
    AppDestination.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
  }
  Icon(imageVector = icon, contentDescription = destination.label)
}

@Composable
private fun DestinationContent(
  destination: AppDestination,
  user: FirebaseUser?,
  isGuest: Boolean,
  preferences: AppPreferences,
  hasNotificationPermission: Boolean,
  tasksState: com.example.data.model.UiState<List<TaskItem>>,
  metrics: com.example.data.model.DashboardMetrics,
  filteredTasks: List<TaskItem>,
  selectedTask: TaskItem?,
  filterScope: TaskFilterScope,
  selectedPriority: com.example.data.model.TaskPriority?,
  selectedCategory: String?,
  availableCategories: List<String>,
  searchQuery: String,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  onCycleTheme: () -> Unit,
  onNavigateToTasksWithPriority: (com.example.data.model.TaskPriority?) -> Unit,
  onNavigateToOverdue: () -> Unit,
  onNewTask: () -> Unit,
  onEditTask: (TaskItem) -> Unit,
  onSelectTask: (TaskItem) -> Unit,
  onClearSelectedTask: () -> Unit,
  onToggleTaskComplete: (TaskItem) -> Unit,
  onDeleteTask: (TaskItem) -> Unit,
  onFilterScopeChange: (TaskFilterScope) -> Unit,
  onTogglePriority: (com.example.data.model.TaskPriority?) -> Unit,
  onToggleCategory: (String?) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onClearFilters: () -> Unit,
  onThemeModeChange: (ThemeMode) -> Unit,
  onTaskRemindersChange: (Boolean) -> Unit,
  onMorningDigestChange: (Boolean) -> Unit,
  onMorningDigestTimeChange: (Int, Int) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onSendTestNotification: () -> Unit,
  onGoogleUpgradeSuccess: () -> Unit,
  onExitGuestMode: () -> Unit,
  onSignOut: () -> Unit,
) {
  when (destination) {
    AppDestination.DASHBOARD -> DashboardScreen(
      userDisplayName = if (isGuest) "Guest" else user?.displayName,
      tasksState = tasksState,
      metrics = metrics,
      isOnline = isOnline,
      hasPendingWrites = hasPendingWrites,
      isGuest = isGuest,
      themeMode = preferences.themeMode,
      onCycleTheme = onCycleTheme,
      onToggleTaskComplete = onToggleTaskComplete,
      onTaskClick = onEditTask,
      onNavigateToTasksWithPriority = onNavigateToTasksWithPriority,
      onNavigateToOverdue = onNavigateToOverdue,
      onNewTaskClick = onNewTask,
    )

    AppDestination.TASKS -> TasksScreen(
      tasksState = tasksState,
      filteredTasks = filteredTasks,
      selectedTask = selectedTask,
      filterScope = filterScope,
      selectedPriority = selectedPriority,
      selectedCategory = selectedCategory,
      availableCategories = availableCategories,
      searchQuery = searchQuery,
      isOnline = isOnline,
      hasPendingWrites = hasPendingWrites,
      isGuest = isGuest,
      onFilterScopeChange = onFilterScopeChange,
      onTogglePriority = onTogglePriority,
      onToggleCategory = onToggleCategory,
      onSearchQueryChange = onSearchQueryChange,
      onClearFilters = onClearFilters,
      onSelectTask = onSelectTask,
      onClearSelectedTask = onClearSelectedTask,
      onEditTask = onEditTask,
      onToggleTaskComplete = onToggleTaskComplete,
      onDeleteTask = onDeleteTask,
      onNewTaskClick = onNewTask,
    )

    AppDestination.SETTINGS -> SettingsScreen(
      userDisplayName = user?.displayName,
      userEmail = user?.email,
      userPhotoUrl = user?.photoUrl?.toString(),
      isGuest = isGuest,
      preferences = preferences,
      hasNotificationPermission = hasNotificationPermission,
      isOnline = isOnline,
      hasPendingWrites = hasPendingWrites,
      onThemeModeChange = onThemeModeChange,
      onTaskRemindersChange = onTaskRemindersChange,
      onMorningDigestChange = onMorningDigestChange,
      onMorningDigestTimeChange = onMorningDigestTimeChange,
      onRequestNotificationPermission = onRequestNotificationPermission,
      onSendTestNotification = onSendTestNotification,
      onGoogleUpgradeSuccess = onGoogleUpgradeSuccess,
      onExitGuestMode = onExitGuestMode,
      onSignOut = onSignOut,
    )
  }
}
