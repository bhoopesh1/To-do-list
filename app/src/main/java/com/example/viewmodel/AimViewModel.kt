package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AimCategoryGroup
import com.example.data.model.AimDashboardMetrics
import com.example.data.model.AimHorizon
import com.example.data.model.AimItem
import com.example.data.model.AimLinkedStats
import com.example.data.model.AimMetricsCalculator
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.data.model.AimsViewMode
import com.example.data.model.JournalEntryItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockItem
import com.example.data.model.UiState
import com.example.data.repository.AimDataSource
import com.example.sync.SyncTombstoneStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AimEvent {
  data class ShowMessage(val text: String) : AimEvent
  data class AimDeleted(val aim: AimItem) : AimEvent
  data class ShowError(val text: String) : AimEvent
}

private data class AimFilterCriteria(
  val status: AimStatus? = null,
  val category: String? = null,
  val horizon: AimHorizon? = null,
  val maxHorizonYears: Int? = null,
  val query: String = "",
)

class AimViewModel(
  private val dataSource: AimDataSource,
  private val isGuest: Boolean,
  private val tasksFlow: StateFlow<List<TaskItem>>,
  private val blocksFlow: StateFlow<List<TimeBlockItem>>,
  private val isOnlineFlow: StateFlow<Boolean>,
  private val tombstoneStore: SyncTombstoneStore? = null,
  private val journalEntriesFlow: StateFlow<List<JournalEntryItem>> = MutableStateFlow(emptyList()),
) : ViewModel() {

  private val _viewMode = MutableStateFlow(AimsViewMode.BY_CATEGORY)
  val viewMode: StateFlow<AimsViewMode> = _viewMode.asStateFlow()

  private val _selectedStatusFilter = MutableStateFlow<AimStatus?>(null)
  val selectedStatusFilter: StateFlow<AimStatus?> = _selectedStatusFilter.asStateFlow()

  private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
  val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter.asStateFlow()

  private val _selectedHorizonFilter = MutableStateFlow<AimHorizon?>(null)
  val selectedHorizonFilter: StateFlow<AimHorizon?> = _selectedHorizonFilter.asStateFlow()

  private val _maxHorizonYearsFilter = MutableStateFlow<Int?>(null)
  val maxHorizonYearsFilter: StateFlow<Int?> = _maxHorizonYearsFilter.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _selectedAimId = MutableStateFlow<String?>(null)
  val selectedAimId: StateFlow<String?> = _selectedAimId.asStateFlow()

  private val _events = MutableSharedFlow<AimEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<AimEvent> = _events.asSharedFlow()

  val aimsUiState: StateFlow<UiState<List<AimItem>>> = dataSource.observeAims()
    .map { snapshot ->
      val sorted = AimMetricsCalculator.filterAndSortAims(
        aims = snapshot.aims,
        selectedStatus = AimStatus.entries.firstOrNull { false }, // keep full list sorted cleanly
      ).let { activeAndPaused ->
        // Include archived at the bottom of the raw list so status filters & counts see everything.
        val archived = snapshot.aims.filter { it.statusTier == AimStatus.ARCHIVED }
        (activeAndPaused + archived).distinctBy { it.id }
      }
      UiState.Success(sorted) as UiState<List<AimItem>>
    }
    .flowOn(Dispatchers.Default)
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      Log.w(TAG, "Error observing aims", rootError)
      emit(UiState.Error(rootError.localizedMessage ?: "Unable to sync aims right now."))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = UiState.Loading,
    )

  val allAimsList: StateFlow<List<AimItem>> = aimsUiState
    .map { (it as? UiState.Success)?.data.orEmpty() }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  val aimsById: StateFlow<Map<String, AimItem>> = allAimsList
    .map { list -> list.associateBy { it.id } }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyMap(),
    )

  val availableCategories: StateFlow<List<String>> = allAimsList
    .map { aims ->
      val custom = aims.map { it.category.trim() }.filter { it.isNotEmpty() }
      (AimItem.DEFAULT_CATEGORIES + custom).distinct()
    }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = AimItem.DEFAULT_CATEGORIES,
    )

  private val filterCriteria = combine(
    _selectedStatusFilter,
    _selectedCategoryFilter,
    _selectedHorizonFilter,
    _maxHorizonYearsFilter,
    _searchQuery,
  ) { status, category, horizon, maxYears, query ->
    AimFilterCriteria(
      status = status,
      category = category,
      horizon = horizon,
      maxHorizonYears = maxYears,
      query = query,
    )
  }

  val filteredAims: StateFlow<List<AimItem>> = combine(
    aimsUiState,
    filterCriteria,
  ) { state, criteria ->
    val all = (state as? UiState.Success)?.data.orEmpty()
    AimMetricsCalculator.filterAndSortAims(
      aims = all,
      selectedStatus = criteria.status,
      selectedCategory = criteria.category,
      selectedHorizon = criteria.horizon,
      maxHorizonYears = criteria.maxHorizonYears,
      searchQuery = criteria.query,
    )
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyList(),
    )

  val aimsGroupedByCategory: StateFlow<List<AimCategoryGroup>> = filteredAims
    .map { aims -> AimMetricsCalculator.groupByCategory(aims) }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyList(),
    )

  val linkedStatsByAimId: StateFlow<Map<String, AimLinkedStats>> = combine(
    allAimsList,
    tasksFlow,
    blocksFlow,
  ) { aims, tasks, blocks ->
    AimMetricsCalculator.computeLinkedStats(aims = aims, tasks = tasks, blocks = blocks)
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyMap(),
    )

  val aimProgressByAimId: StateFlow<Map<String, AimProgressMetrics>> = combine(
    allAimsList,
    tasksFlow,
    blocksFlow,
    journalEntriesFlow,
  ) { aims, tasks, blocks, journals ->
    aims.associate { aim ->
      aim.id to MilestoneCalculator.computeAimProgressWithMilestones(
        aim = aim,
        tasks = tasks,
        blocks = blocks,
        journalEntries = journals,
      )
    }
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyMap(),
    )

  val milestoneProgressById: StateFlow<Map<String, MilestoneProgressMetrics>> = combine(
    allAimsList,
    tasksFlow,
    blocksFlow,
    journalEntriesFlow,
  ) { aims, tasks, blocks, journals ->
    buildMap {
      aims.forEach { aim ->
        aim.milestones.forEach { ms ->
          put(
            ms.id,
            MilestoneCalculator.computeMilestoneProgress(
              milestone = ms,
              tasks = tasks,
              blocks = blocks,
              journalEntries = journals,
            ),
          )
        }
      }
    }
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyMap(),
    )

  val aimDashboardMetrics: StateFlow<AimDashboardMetrics> = combine(
    allAimsList,
    tasksFlow,
    blocksFlow,
  ) { aims, tasks, blocks ->
    AimMetricsCalculator.computeDashboardMetrics(aims = aims, tasks = tasks, blocks = blocks)
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = AimDashboardMetrics(),
    )

  val selectedAim: StateFlow<AimItem?> = combine(
    allAimsList,
    _selectedAimId,
  ) { aims, id ->
    aims.firstOrNull { it.id == id }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Lazily,
    initialValue = null,
  )

  fun setViewMode(mode: AimsViewMode) {
    _viewMode.value = mode
  }

  fun toggleStatusFilter(status: AimStatus?) {
    _selectedStatusFilter.value = if (_selectedStatusFilter.value == status) null else status
  }

  fun toggleCategoryFilter(category: String?) {
    _selectedCategoryFilter.value = if (_selectedCategoryFilter.value == category) null else category
  }

  fun toggleHorizonFilter(horizon: AimHorizon?) {
    val next = if (_selectedHorizonFilter.value == horizon) null else horizon
    _selectedHorizonFilter.value = next
    if (next != null && next != AimHorizon.LONG_TERM) {
      _maxHorizonYearsFilter.value = null
    }
  }

  fun setMaxHorizonYearsFilter(years: Int?) {
    _maxHorizonYearsFilter.value = years?.coerceIn(AimItem.MIN_CUSTOM_YEARS, AimItem.MAX_CUSTOM_YEARS)
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun selectAim(aimId: String?) {
    _selectedAimId.value = aimId
  }

  fun clearFilters() {
    _selectedStatusFilter.value = null
    _selectedCategoryFilter.value = null
    _selectedHorizonFilter.value = null
    _maxHorizonYearsFilter.value = null
    _searchQuery.value = ""
  }

  fun saveAim(
    editingAim: AimItem?,
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int?,
    status: AimStatus,
    targetAtMillis: Long?,
    milestones: List<AimMilestoneItem>,
  ) {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) {
      _events.tryEmit(AimEvent.ShowError("Please enter a goal title."))
      return
    }
    val safeHorizonYears = AimItem.normalizeHorizonYears(horizon, horizonYears)
    viewModelScope.launch {
      val result = if (editingAim == null) {
        dataSource.createAim(
          title = cleanTitle,
          description = description,
          category = category,
          horizon = horizon,
          horizonYears = safeHorizonYears,
          status = status,
          targetAtMillis = targetAtMillis,
          milestones = milestones,
        ).map { Unit }
      } else {
        dataSource.updateAim(
          aimId = editingAim.id,
          title = cleanTitle,
          description = description,
          category = category,
          horizon = horizon,
          horizonYears = safeHorizonYears,
          status = status,
          targetAtMillis = targetAtMillis,
          existingCompletedAtMillis = editingAim.completedAtMillis,
          milestones = milestones,
        )
      }

      result.onSuccess {
        val message = if (editingAim == null) {
          when {
            isGuest -> "Aim saved on this device"
            isOnlineFlow.value -> "Aim added & synced"
            else -> "Aim saved offline · will sync"
          }
        } else {
          "Aim updated"
        }
        _events.tryEmit(AimEvent.ShowMessage(message))
      }.onFailure { err ->
        _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Failed to save aim."))
      }
    }
  }

  fun updateAimStatus(aim: AimItem, status: AimStatus) {
    if (aim.statusTier == status) return
    viewModelScope.launch {
      dataSource.updateAimStatus(aim.id, status)
        .onSuccess {
          _events.tryEmit(AimEvent.ShowMessage("Aim marked ${status.label.lowercase()}"))
        }
        .onFailure { err ->
          _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Could not update aim status."))
        }
    }
  }

  fun toggleMilestoneCompleted(aim: AimItem, milestoneId: String) {
    val now = System.currentTimeMillis()
    val updated = aim.milestones.map { item ->
      if (item.id == milestoneId) {
        val nextCompleted = !item.completed
        item.copy(
          completed = nextCompleted,
          completedAtMillis = if (nextCompleted) now else null,
        )
      } else {
        item
      }
    }
    viewModelScope.launch {
      dataSource.updateAimMilestones(aim.id, updated)
        .onFailure { err ->
          _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Could not update milestone."))
        }
    }
  }

  fun updateMilestoneMeta(
    aim: AimItem,
    milestoneId: String,
    title: String,
    notes: String,
    targetDateKey: String?,
  ) {
    val cleanTitle = title.trim().take(AimItem.MAX_MILESTONE_TITLE_LENGTH)
    if (cleanTitle.isEmpty()) {
      _events.tryEmit(AimEvent.ShowError("Please enter a milestone title."))
      return
    }
    val cleanNotes = notes.trim().take(AimMilestoneItem.MAX_NOTES_LENGTH)
    val dateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    val cleanTarget = targetDateKey?.trim()?.takeIf { dateRegex.matches(it) }
    val updated = aim.milestones.map { item ->
      if (item.id == milestoneId) {
        item.copy(
          title = cleanTitle,
          notes = cleanNotes,
          targetDateKey = cleanTarget,
        )
      } else {
        item
      }
    }
    viewModelScope.launch {
      dataSource.updateAimMilestones(aim.id, updated)
        .onSuccess {
          _events.tryEmit(AimEvent.ShowMessage("Milestone saved"))
        }
        .onFailure { err ->
          _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Could not update milestone."))
        }
    }
  }

  fun addMilestone(aim: AimItem, rawTitle: String) {
    val cleanTitle = rawTitle.trim().take(AimItem.MAX_MILESTONE_TITLE_LENGTH)
    if (cleanTitle.isEmpty()) return
    if (aim.milestones.size >= AimItem.MAX_MILESTONES) {
      _events.tryEmit(AimEvent.ShowError("Up to ${AimItem.MAX_MILESTONES} milestones per aim."))
      return
    }
    val updated = aim.milestones + AimMilestoneItem(
      id = UUID.randomUUID().toString().take(24),
      title = cleanTitle,
      completed = false,
    )
    viewModelScope.launch {
      dataSource.updateAimMilestones(aim.id, updated)
        .onFailure { err ->
          _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Could not add milestone."))
        }
    }
  }

  fun deleteMilestone(aim: AimItem, milestoneId: String) {
    val updated = aim.milestones.filterNot { it.id == milestoneId }
    viewModelScope.launch {
      dataSource.updateAimMilestones(aim.id, updated)
        .onFailure { err ->
          _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Could not remove milestone."))
        }
    }
  }

  fun reorderMilestones(aim: AimItem, fromIndex: Int, toIndex: Int) {
    val reordered = AimItem.reorderMilestone(aim.milestones, fromIndex, toIndex)
    if (reordered == aim.milestones) return
    viewModelScope.launch {
      dataSource.updateAimMilestones(aim.id, reordered)
        .onFailure { err ->
          _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Could not reorder milestones."))
        }
    }
  }

  fun deleteAim(aim: AimItem) {
    if (_selectedAimId.value == aim.id) {
      _selectedAimId.value = null
    }
    viewModelScope.launch {
      dataSource.deleteAim(aim.id)
        .onSuccess {
          tombstoneStore?.recordAimDeletion(aim.id)
          _events.tryEmit(AimEvent.AimDeleted(aim))
        }
        .onFailure { err ->
          _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Could not delete aim."))
        }
    }
  }

  fun restoreDeletedAim(aim: AimItem) {
    viewModelScope.launch {
      dataSource.createAim(
        title = aim.title,
        description = aim.description,
        category = aim.category,
        horizon = aim.horizonTier,
        horizonYears = aim.customHorizonYears,
        status = aim.statusTier,
        targetAtMillis = aim.targetAtMillis,
        milestones = aim.milestones,
      ).onFailure { err ->
        _events.tryEmit(AimEvent.ShowError(err.localizedMessage ?: "Failed to restore aim."))
      }
    }
  }

  fun buildExportJson(onlyFiltered: Boolean = false): String {
    val source = if (onlyFiltered) filteredAims.value else allAimsList.value
    return AimMetricsCalculator.exportAimsAsJson(
      aims = source,
      linkedStats = linkedStatsByAimId.value,
    )
  }

  fun buildExportMarkdown(onlyFiltered: Boolean = false): String {
    val source = if (onlyFiltered) filteredAims.value else allAimsList.value
    return AimMetricsCalculator.exportAimsAsMarkdown(
      aims = source,
      linkedStats = linkedStatsByAimId.value,
    )
  }

  private companion object {
    const val TAG = "AimViewModel"
  }
}
