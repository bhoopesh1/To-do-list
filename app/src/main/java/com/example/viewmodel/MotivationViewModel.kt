package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MotivationItem
import com.example.data.model.UiState
import com.example.data.repository.MotivationDataSource
import com.example.sync.SyncTombstoneStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MotivationEvent {
  data class ShowMessage(val text: String) : MotivationEvent
  data class ShowError(val text: String) : MotivationEvent
}

class MotivationViewModel(
  private val dataSource: MotivationDataSource,
  private val isGuest: Boolean,
  private val tombstoneStore: SyncTombstoneStore? = null,
) : ViewModel() {

  private val _events = MutableSharedFlow<MotivationEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<MotivationEvent> = _events.asSharedFlow()

  val motivationsUiState: StateFlow<UiState<List<MotivationItem>>> = dataSource.observeMotivations()
    .map<_, UiState<List<MotivationItem>>> { snapshot ->
      UiState.Success(MotivationItem.capAndSort(snapshot.items))
    }
    .flowOn(Dispatchers.Default)
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      Log.w(TAG, "Error observing motivations", rootError)
      emit(UiState.Error(rootError.localizedMessage ?: "Unable to load motivations."))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Lazily,
      initialValue = UiState.Loading,
    )

  val allMotivationsList: StateFlow<List<MotivationItem>> = motivationsUiState
    .map { (it as? UiState.Success)?.data.orEmpty() }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  fun saveMotivation(
    editingItem: MotivationItem?,
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ) {
    val cleanTitle = title.trim().take(MotivationItem.MAX_TITLE_LENGTH)
    if (cleanTitle.isEmpty()) {
      _events.tryEmit(MotivationEvent.ShowError("Please enter a title."))
      return
    }
    val current = allMotivationsList.value
    if (editingItem == null && current.size >= MotivationItem.MAX_ITEMS) {
      _events.tryEmit(MotivationEvent.ShowError("Up to ${MotivationItem.MAX_ITEMS} items allowed."))
      return
    }
    val cleanDataUrl = MotivationItem.sanitizeImageDataUrl(imageDataUrl)
    val cleanImageUrl = if (cleanDataUrl == null) MotivationItem.sanitizeImageUrl(imageUrl) else null
    val safeSlot = slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1)

    viewModelScope.launch {
      val result = if (editingItem == null) {
        dataSource.createMotivation(
          title = cleanTitle,
          body = body.trim().take(MotivationItem.MAX_BODY_LENGTH),
          imageDataUrl = cleanDataUrl,
          imageUrl = cleanImageUrl,
          slotOrder = safeSlot,
        ).map { Unit }
      } else {
        dataSource.updateMotivation(
          motivationId = editingItem.id,
          title = cleanTitle,
          body = body.trim().take(MotivationItem.MAX_BODY_LENGTH),
          imageDataUrl = cleanDataUrl,
          imageUrl = cleanImageUrl,
          slotOrder = safeSlot,
        )
      }
      result.onSuccess {
        val msg = when {
          editingItem != null -> "Updated"
          isGuest -> "Saved on device"
          else -> "Saved"
        }
        _events.tryEmit(MotivationEvent.ShowMessage(msg))
      }.onFailure { err ->
        _events.tryEmit(MotivationEvent.ShowError(err.localizedMessage ?: "Could not save item."))
      }
    }
  }

  fun deleteMotivation(item: MotivationItem) {
    viewModelScope.launch {
      dataSource.deleteMotivation(item.id)
        .onSuccess {
          tombstoneStore?.recordMotivationDeletion(item.id)
          _events.tryEmit(MotivationEvent.ShowMessage("Removed \"${item.title}\""))
        }
        .onFailure { err ->
          _events.tryEmit(MotivationEvent.ShowError(err.localizedMessage ?: "Could not remove item."))
        }
    }
  }

  fun moveSlot(item: MotivationItem, direction: Int) {
    val sorted = allMotivationsList.value.sortedBy { it.slotOrder }
    val idx = sorted.indexOfFirst { it.id == item.id }
    val targetIdx = idx + direction
    if (idx < 0 || targetIdx !in sorted.indices) return
    val other = sorted[targetIdx]
    viewModelScope.launch {
      dataSource.updateMotivation(
        motivationId = item.id,
        title = item.title,
        body = item.body,
        imageDataUrl = item.imageDataUrl,
        imageUrl = item.imageUrl,
        slotOrder = targetIdx,
      )
      dataSource.updateMotivation(
        motivationId = other.id,
        title = other.title,
        body = other.body,
        imageDataUrl = other.imageDataUrl,
        imageUrl = other.imageUrl,
        slotOrder = idx,
      )
    }
  }

  private companion object {
    const val TAG = "MotivationVM"
  }
}
