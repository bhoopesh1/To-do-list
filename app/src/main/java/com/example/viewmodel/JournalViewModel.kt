package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMetrics
import com.example.data.model.JournalMetricsCalculator
import com.example.data.model.JournalMood
import com.example.data.model.UiState
import com.example.data.repository.JournalDataSource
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

sealed interface JournalEvent {
  data class ShowMessage(val text: String) : JournalEvent
  data class ShowError(val text: String) : JournalEvent
  data class EntryDeleted(val entry: JournalEntryItem) : JournalEvent
}

class JournalViewModel(
  private val dataSource: JournalDataSource,
  private val isGuest: Boolean,
  private val tombstoneStore: SyncTombstoneStore? = null,
) : ViewModel() {

  private val _selectedMoodFilter = MutableStateFlow<JournalMood?>(null)
  val selectedMoodFilter: StateFlow<JournalMood?> = _selectedMoodFilter.asStateFlow()

  private val _pinnedOnly = MutableStateFlow(false)
  val pinnedOnly: StateFlow<Boolean> = _pinnedOnly.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _selectedEntryId = MutableStateFlow<String?>(null)
  val selectedEntryId: StateFlow<String?> = _selectedEntryId.asStateFlow()

  private val _events = MutableSharedFlow<JournalEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<JournalEvent> = _events.asSharedFlow()

  val entriesUiState: StateFlow<UiState<List<JournalEntryItem>>> = dataSource.observeJournalEntries()
    .map<_, UiState<List<JournalEntryItem>>> { snapshot ->
      val sorted = JournalMetricsCalculator.filterAndSortEntries(snapshot.entries)
      UiState.Success(sorted)
    }
    .flowOn(Dispatchers.Default)
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      Log.w(TAG, "Error observing journal entries", rootError)
      emit(UiState.Error(rootError.localizedMessage ?: "Unable to load journal entries."))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = UiState.Loading,
    )

  val allEntriesList: StateFlow<List<JournalEntryItem>> = entriesUiState
    .map { (it as? UiState.Success)?.data.orEmpty() }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  val filteredEntries: StateFlow<List<JournalEntryItem>> = combine(
    entriesUiState,
    _selectedMoodFilter,
    _pinnedOnly,
    _searchQuery,
  ) { state, mood, pinnedOnly, query ->
    val all = (state as? UiState.Success)?.data.orEmpty()
    JournalMetricsCalculator.filterAndSortEntries(
      entries = all,
      selectedMood = mood,
      pinnedOnly = pinnedOnly,
      searchQuery = query,
    )
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyList(),
    )

  val journalMetrics: StateFlow<JournalMetrics> = entriesUiState
    .map { state ->
      val all = (state as? UiState.Success)?.data.orEmpty()
      JournalMetricsCalculator.computeMetrics(all)
    }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = JournalMetrics(),
    )

  val selectedEntry: StateFlow<JournalEntryItem?> = combine(
    entriesUiState,
    _selectedEntryId,
  ) { state, id ->
    if (id == null) return@combine null
    (state as? UiState.Success)?.data?.firstOrNull { it.id == id }
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = null,
    )

  fun toggleMoodFilter(mood: JournalMood) {
    _selectedMoodFilter.value = if (_selectedMoodFilter.value == mood) null else mood
  }

  fun togglePinnedOnly() {
    _pinnedOnly.value = !_pinnedOnly.value
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun clearFilters() {
    _selectedMoodFilter.value = null
    _pinnedOnly.value = false
    _searchQuery.value = ""
  }

  fun selectEntry(entryId: String?) {
    _selectedEntryId.value = entryId
  }

  fun saveEntry(
    editingEntry: JournalEntryItem?,
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String? = editingEntry?.customMood,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String? = editingEntry?.aimId,
    milestoneId: String? = editingEntry?.milestoneId,
    taskId: String? = editingEntry?.taskId,
    subtaskId: String? = editingEntry?.subtaskId,
    progressPercent: Int? = editingEntry?.progressPercent,
  ) {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) {
      _events.tryEmit(JournalEvent.ShowError("Please add a headline for your journal entry."))
      return
    }
    val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val cleanMilestoneId = if (cleanAimId != null) {
      milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
    } else null
    val cleanTaskId = taskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val cleanSubtaskId = if (cleanTaskId != null) {
      subtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
    } else null
    val cleanProgress = progressPercent?.coerceIn(0, 100)
    val cleanCustomMood = if (mood == JournalMood.OTHER) JournalMood.normalizeCustomLabel(customMood) else null
    viewModelScope.launch {
      val result = if (editingEntry == null) {
        dataSource.createJournalEntry(
          dayKey = dayKey,
          title = cleanTitle,
          content = content,
          mood = mood,
          customMood = cleanCustomMood,
          energyLevel = energyLevel,
          gratitude = gratitude,
          promptQuestion = promptQuestion,
          promptAnswer = promptAnswer,
          tags = tags,
          pinned = pinned,
          aimId = cleanAimId,
          milestoneId = cleanMilestoneId,
          taskId = cleanTaskId,
          subtaskId = cleanSubtaskId,
          progressPercent = cleanProgress,
        ).map { createdId ->
          _selectedEntryId.value = createdId
        }
      } else {
        dataSource.updateJournalEntry(
          entryId = editingEntry.id,
          dayKey = dayKey,
          title = cleanTitle,
          content = content,
          mood = mood,
          customMood = cleanCustomMood,
          energyLevel = energyLevel,
          gratitude = gratitude,
          promptQuestion = promptQuestion,
          promptAnswer = promptAnswer,
          tags = tags,
          pinned = pinned,
          aimId = cleanAimId,
          milestoneId = cleanMilestoneId,
          taskId = cleanTaskId,
          subtaskId = cleanSubtaskId,
          progressPercent = cleanProgress,
        )
      }

      result.onSuccess {
        val msg = if (editingEntry == null) {
          if (isGuest) "Journal entry saved on device" else "Journal entry saved"
        } else {
          "Journal entry updated"
        }
        _events.tryEmit(JournalEvent.ShowMessage(msg))
      }.onFailure { err ->
        _events.tryEmit(JournalEvent.ShowError(err.localizedMessage ?: "Could not save journal entry."))
      }
    }
  }

  fun togglePinned(entry: JournalEntryItem) {
    viewModelScope.launch {
      dataSource.togglePinned(entry.id, !entry.pinned)
        .onFailure { err ->
          _events.tryEmit(JournalEvent.ShowError(err.localizedMessage ?: "Could not update pin."))
        }
    }
  }

  fun deleteEntry(entry: JournalEntryItem) {
    if (_selectedEntryId.value == entry.id) {
      _selectedEntryId.value = null
    }
    viewModelScope.launch {
      dataSource.deleteJournalEntry(entry.id)
        .onSuccess {
          tombstoneStore?.recordJournalDeletion(entry.id)
          _events.tryEmit(JournalEvent.EntryDeleted(entry))
        }
        .onFailure { err ->
          _events.tryEmit(JournalEvent.ShowError(err.localizedMessage ?: "Could not delete entry."))
        }
    }
  }

  fun restoreDeletedEntry(entry: JournalEntryItem) {
    viewModelScope.launch {
      dataSource.createJournalEntry(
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
        aimId = entry.aimId,
        milestoneId = entry.milestoneId,
        taskId = entry.taskId,
        subtaskId = entry.subtaskId,
        progressPercent = entry.progressPercent,
      ).onFailure { err ->
        _events.tryEmit(JournalEvent.ShowError(err.localizedMessage ?: "Could not restore journal entry."))
      }
    }
  }

  private companion object {
    const val TAG = "JournalVM"
  }
}
