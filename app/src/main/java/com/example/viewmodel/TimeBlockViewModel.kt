package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.TaskPriority
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.example.data.model.UiState
import com.example.data.repository.TimeBlockDataSource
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

sealed interface TimeBlockEvent {
  data class ShowMessage(val text: String) : TimeBlockEvent
  data class ShowError(val text: String) : TimeBlockEvent
}

class TimeBlockViewModel(
  private val dataSource: TimeBlockDataSource,
  private val isGuest: Boolean,
  private val tombstoneStore: SyncTombstoneStore? = null,
) : ViewModel() {

  private val _selectedDayKey = MutableStateFlow(TimeBlockFormatters.dayKeyForMillis())
  val selectedDayKey: StateFlow<String> = _selectedDayKey.asStateFlow()

  private val _combineModeActive = MutableStateFlow(false)
  val combineModeActive: StateFlow<Boolean> = _combineModeActive.asStateFlow()

  private val _combineSelectedIds = MutableStateFlow<List<String>>(emptyList())
  val combineSelectedIds: StateFlow<List<String>> = _combineSelectedIds.asStateFlow()

  private val _events = MutableSharedFlow<TimeBlockEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<TimeBlockEvent> = _events.asSharedFlow()

  val blocksUiState: StateFlow<UiState<List<TimeBlockItem>>> = dataSource.observeTimeBlocks()
    .map<_, UiState<List<TimeBlockItem>>> { snapshot ->
      val sorted = snapshot.blocks.sortedWith(
        compareBy<TimeBlockItem>(
          { it.dayKey },
          { it.startMinuteOfDay },
          { it.priorityTier.sortRank },
        )
      )
      UiState.Success(sorted)
    }
    .flowOn(Dispatchers.Default)
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      Log.w(TAG, "Error observing time blocks", rootError)
      emit(UiState.Error(rootError.localizedMessage ?: "Unable to load time blocks."))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = UiState.Loading,
    )

  val allBlocksList: StateFlow<List<TimeBlockItem>> = blocksUiState
    .map { (it as? UiState.Success)?.data.orEmpty() }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  val selectedDayBlocks: StateFlow<List<TimeBlockItem>> = combine(
    blocksUiState,
    _selectedDayKey,
  ) { state, dayKey ->
    val all = (state as? UiState.Success)?.data.orEmpty()
    all.filter { it.dayKey == dayKey }
  }
    .flowOn(Dispatchers.Default)
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = emptyList(),
    )

  fun setDayKey(dayKey: String) {
    _selectedDayKey.value = dayKey
    _combineSelectedIds.value = emptyList()
  }

  fun shiftDay(deltaDays: Int) {
    setDayKey(TimeBlockFormatters.shiftDayKey(_selectedDayKey.value, deltaDays))
  }

  fun jumpToToday() {
    setDayKey(TimeBlockFormatters.dayKeyForMillis())
  }

  fun toggleCombineMode() {
    val next = !_combineModeActive.value
    _combineModeActive.value = next
    _combineSelectedIds.value = emptyList()
  }

  fun clearCombineSelection() {
    _combineModeActive.value = false
    _combineSelectedIds.value = emptyList()
  }

  fun toggleBlockForCombine(blockId: String) {
    val current = _combineSelectedIds.value
    _combineSelectedIds.value = when {
      blockId in current -> current - blockId
      current.size >= 2 -> listOf(current[1], blockId)
      else -> current + blockId
    }
  }

  fun saveTimeBlock(
    editingBlock: TimeBlockItem?,
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
  ) {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) {
      _events.tryEmit(TimeBlockEvent.ShowError("Please enter a block title."))
      return
    }
    viewModelScope.launch {
      val result = if (editingBlock == null) {
        dataSource.createTimeBlock(
          title = cleanTitle,
          notes = notes,
          dayKey = dayKey,
          startMinuteOfDay = startMinuteOfDay,
          durationMinutes = durationMinutes,
          priority = priority,
          category = category,
          linkedTaskId = linkedTaskId,
        ).map { Unit }
      } else {
        dataSource.updateTimeBlock(
          blockId = editingBlock.id,
          title = cleanTitle,
          notes = notes,
          dayKey = dayKey,
          startMinuteOfDay = startMinuteOfDay,
          durationMinutes = durationMinutes,
          priority = priority,
          category = category,
          linkedTaskId = linkedTaskId,
          completed = editingBlock.completed,
        )
      }

      result.onSuccess {
        val msg = if (editingBlock == null) {
          if (isGuest) "Time block saved on device" else "Time block added"
        } else {
          "Time block updated"
        }
        _events.tryEmit(TimeBlockEvent.ShowMessage(msg))
      }.onFailure { err ->
        _events.tryEmit(TimeBlockEvent.ShowError(err.localizedMessage ?: "Failed to save time block."))
      }
    }
  }

  fun toggleCompleted(block: TimeBlockItem) {
    viewModelScope.launch {
      dataSource.toggleCompleted(block.id, !block.completed)
        .onFailure { err ->
          _events.tryEmit(TimeBlockEvent.ShowError(err.localizedMessage ?: "Could not update block."))
        }
    }
  }

  fun deleteTimeBlock(block: TimeBlockItem) {
    _combineSelectedIds.value = _combineSelectedIds.value - block.id
    viewModelScope.launch {
      dataSource.deleteTimeBlock(block.id)
        .onSuccess {
          tombstoneStore?.recordBlockDeletion(block.id)
          _events.tryEmit(TimeBlockEvent.ShowMessage("Removed \"${block.title}\""))
        }
        .onFailure { err ->
          _events.tryEmit(TimeBlockEvent.ShowError(err.localizedMessage ?: "Could not delete block."))
        }
    }
  }

  fun combineTwoBlocks(blockA: TimeBlockItem, blockB: TimeBlockItem) {
    if (blockA.id == blockB.id) return
    val ordered = listOf(blockA, blockB).sortedBy { it.startMinuteOfDay }
    val first = ordered[0]
    val second = ordered[1]

    val mergedDuration = (first.durationMinutes + second.durationMinutes).coerceIn(
      TimeBlockItem.MIN_DURATION_MINUTES,
      TimeBlockItem.MAX_DURATION_MINUTES,
    )
    val mergedTitle = if (first.title.equals(second.title, ignoreCase = true)) {
      first.title
    } else {
      "${first.title} + ${second.title}".take(TimeBlockItem.MAX_TITLE_LENGTH)
    }
    val mergedNotes = listOf(first.notes, second.notes)
      .filter { it.isNotBlank() }
      .distinct()
      .joinToString("\n")
      .take(TimeBlockItem.MAX_NOTES_LENGTH)
    val mergedPriority = if (first.priorityTier.sortRank <= second.priorityTier.sortRank) {
      first.priorityTier
    } else {
      second.priorityTier
    }

    viewModelScope.launch {
      dataSource.combineTwoBlocks(
        primaryBlock = first,
        secondaryBlock = second,
        mergedTitle = mergedTitle,
        mergedNotes = mergedNotes,
        mergedStartMinuteOfDay = first.startMinuteOfDay,
        mergedDurationMinutes = mergedDuration,
        mergedPriority = mergedPriority,
        mergedCategory = first.category,
        mergedCompleted = first.completed && second.completed,
      ).onSuccess {
        tombstoneStore?.recordBlockDeletion(second.id)
        clearCombineSelection()
        _events.tryEmit(
          TimeBlockEvent.ShowMessage(
            "Combined 2 blocks (${TimeBlockDuration.formatMinutes(mergedDuration)})",
          ),
        )
      }.onFailure { err ->
        _events.tryEmit(TimeBlockEvent.ShowError(err.localizedMessage ?: "Failed to combine blocks."))
      }
    }
  }

  private companion object {
    const val TAG = "TimeBlockVM"
  }
}
