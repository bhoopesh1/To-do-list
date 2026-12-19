package com.example.viewmodel

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerItemKind
import com.example.data.model.LedgerMathCalculator
import com.example.data.model.LedgerStatus
import com.example.data.model.UiState
import com.example.data.repository.LedgerDataSource
import com.example.data.repository.LedgerEntryDraft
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

sealed interface LedgerEvent {
  data class ShowMessage(val text: String) : LedgerEvent
  data class EntryDeleted(val entry: LedgerEntryItem) : LedgerEvent
  data class ShowError(val text: String) : LedgerEvent
}

@Immutable
data class LedgerFilterState(
  val typeFilter: LedgerEntryType? = null,
  val statusFilter: LedgerStatus? = null,
  val kindFilter: LedgerItemKind? = null,
  val searchQuery: String = "",
)

@Immutable
data class LedgerSummaryMetrics(
  val activeCount: Int = 0,
  val returnedCount: Int = 0,
  val overdueCount: Int = 0,
  val lentTotal: Double = 0.0,
  val borrowedTotal: Double = 0.0,
  val accruedInterestToReceive: Double = 0.0,
  val accruedInterestToPay: Double = 0.0,
)

class LedgerViewModel(
  private val dataSource: LedgerDataSource,
  private val isGuest: Boolean,
  private val isOnlineFlow: StateFlow<Boolean>,
  private val tombstoneStore: SyncTombstoneStore? = null,
) : ViewModel() {

  private val _typeFilter = MutableStateFlow<LedgerEntryType?>(null)
  private val _statusFilter = MutableStateFlow<LedgerStatus?>(null)
  private val _kindFilter = MutableStateFlow<LedgerItemKind?>(null)
  private val _searchQuery = MutableStateFlow("")

  val filterState: StateFlow<LedgerFilterState> = combine(
    _typeFilter,
    _statusFilter,
    _kindFilter,
    _searchQuery,
  ) { type, status, kind, query ->
    LedgerFilterState(type, status, kind, query)
  }.stateIn(viewModelScope, SharingStarted.Eagerly, LedgerFilterState())

  private val _events = MutableSharedFlow<LedgerEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<LedgerEvent> = _events.asSharedFlow()

  val ledgerUiState: StateFlow<UiState<List<LedgerEntryItem>>> = dataSource.observeLedgerEntries()
    .map { snapshot ->
      val sorted = snapshot.entries.sortedWith(
        compareBy<LedgerEntryItem>(
          { if (it.isReturned) 1 else 0 },
          { it.dueAtMillis },
          { -(it.createdAt?.seconds ?: 0L) },
        ),
      )
      UiState.Success(sorted) as UiState<List<LedgerEntryItem>>
    }
    .flowOn(Dispatchers.Default)
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      Log.w(TAG, "Error observing ledger entries", rootError)
      emit(UiState.Error(rootError.localizedMessage ?: "Unable to sync ledger entries right now."))
    }
    .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Loading)

  val allEntriesList: StateFlow<List<LedgerEntryItem>> = ledgerUiState
    .map { (it as? UiState.Success)?.data.orEmpty() }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val activeEntryCount: StateFlow<Int> = allEntriesList
    .map { list -> list.count { !it.isReturned } }
    .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

  val summaryMetrics: StateFlow<LedgerSummaryMetrics> = allEntriesList
    .map { entries ->
      val now = System.currentTimeMillis()
      val todayKey = LedgerMathCalculator.todayDayKey(now)
      var activeCount = 0
      var returnedCount = 0
      var overdueCount = 0
      var lentTotal = 0.0
      var borrowedTotal = 0.0
      var interestReceive = 0.0
      var interestPay = 0.0
      for (entry in entries) {
        if (entry.isReturned) {
          returnedCount++
          continue
        }
        activeCount++
        if (LedgerMathCalculator.isOverdue(entry, now)) overdueCount++
        val interest = if (entry.interestEnabled) {
          LedgerMathCalculator.computeInterestSchedule(entry, todayKey).accruedInterest
        } else 0.0
        if (entry.entryType.isOutflow) {
          lentTotal += entry.principalAmount
          interestReceive += interest
        } else {
          borrowedTotal += entry.principalAmount
          interestPay += interest
        }
      }
      LedgerSummaryMetrics(
        activeCount = activeCount,
        returnedCount = returnedCount,
        overdueCount = overdueCount,
        lentTotal = lentTotal,
        borrowedTotal = borrowedTotal,
        accruedInterestToReceive = interestReceive,
        accruedInterestToPay = interestPay,
      )
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.Lazily, LedgerSummaryMetrics())

  val filteredEntries: StateFlow<List<LedgerEntryItem>> = combine(
    allEntriesList,
    filterState,
  ) { entries, filter ->
    val query = filter.searchQuery.trim()
    entries.filter { entry ->
      val matchesType = filter.typeFilter == null || entry.entryType == filter.typeFilter
      val matchesStatus = filter.statusFilter == null || entry.entryStatus == filter.statusFilter
      val matchesKind = filter.kindFilter == null || entry.kind == filter.kindFilter
      val matchesQuery = query.isEmpty() ||
        entry.title.contains(query, ignoreCase = true) ||
        entry.counterparty.contains(query, ignoreCase = true) ||
        entry.notes.contains(query, ignoreCase = true)
      matchesType && matchesStatus && matchesKind && matchesQuery
    }
  }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun toggleTypeFilter(type: LedgerEntryType?) {
    _typeFilter.value = if (_typeFilter.value == type) null else type
  }

  fun toggleStatusFilter(status: LedgerStatus?) {
    _statusFilter.value = if (_statusFilter.value == status) null else status
  }

  fun toggleKindFilter(kind: LedgerItemKind?) {
    _kindFilter.value = if (_kindFilter.value == kind) null else kind
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun clearFilters() {
    _typeFilter.value = null
    _statusFilter.value = null
    _kindFilter.value = null
    _searchQuery.value = ""
  }

  fun saveEntry(editingEntry: LedgerEntryItem?, draft: LedgerEntryDraft) {
    if (draft.title.trim().isEmpty()) {
      _events.tryEmit(LedgerEvent.ShowError("Please enter a title."))
      return
    }
    viewModelScope.launch {
      val result = if (editingEntry == null) {
        dataSource.createEntry(draft).map { Unit }
      } else {
        dataSource.updateEntry(editingEntry.id, draft)
      }
      result.onSuccess {
        val message = if (editingEntry == null) {
          when {
            isGuest -> "Entry saved on this device"
            isOnlineFlow.value -> "Entry added & synced"
            else -> "Entry saved offline · will sync"
          }
        } else {
          "Entry updated"
        }
        _events.tryEmit(LedgerEvent.ShowMessage(message))
      }.onFailure { err ->
        _events.tryEmit(LedgerEvent.ShowError(err.localizedMessage ?: "Could not save entry."))
      }
    }
  }

  fun markReturned(entry: LedgerEntryItem, returnedDateKey: String = LedgerMathCalculator.todayDayKey()) {
    viewModelScope.launch {
      dataSource.updateEntryStatus(entry.id, LedgerStatus.RETURNED, returnedDateKey)
        .onSuccess { _events.tryEmit(LedgerEvent.ShowMessage("Marked returned")) }
        .onFailure { err -> _events.tryEmit(LedgerEvent.ShowError(err.localizedMessage ?: "Could not update status.")) }
    }
  }

  fun reopenEntry(entry: LedgerEntryItem) {
    viewModelScope.launch {
      dataSource.updateEntryStatus(entry.id, LedgerStatus.ACTIVE, null)
        .onSuccess { _events.tryEmit(LedgerEvent.ShowMessage("Marked active again")) }
        .onFailure { err -> _events.tryEmit(LedgerEvent.ShowError(err.localizedMessage ?: "Could not reopen entry.")) }
    }
  }

  fun deleteEntry(entry: LedgerEntryItem) {
    viewModelScope.launch {
      dataSource.deleteEntry(entry.id)
        .onSuccess {
          tombstoneStore?.recordLedgerDeletion(entry.id)
          _events.tryEmit(LedgerEvent.EntryDeleted(entry))
        }
        .onFailure { err ->
          _events.tryEmit(LedgerEvent.ShowError(err.localizedMessage ?: "Could not delete entry."))
        }
    }
  }

  fun restoreDeletedEntry(entry: LedgerEntryItem) {
    viewModelScope.launch {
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
      dataSource.createEntry(draft)
        .onFailure { err ->
          _events.tryEmit(LedgerEvent.ShowError(err.localizedMessage ?: "Could not restore entry."))
        }
    }
  }

  private companion object {
    const val TAG = "LedgerViewModel"
  }
}
