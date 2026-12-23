package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.WeeklyProgressSnapshot
import com.example.data.repository.WeeklySnapshotDataSource
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WeeklySnapshotViewModel(
  private val dataSource: WeeklySnapshotDataSource,
) : ViewModel() {

  private val _loaded = MutableStateFlow(false)
  val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

  val snapshots: StateFlow<List<WeeklyProgressSnapshot>> = dataSource.observeSnapshots()
    .map { state ->
      _loaded.value = true
      state.snapshots
    }
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      Log.w(TAG, "Error observing weekly snapshots", firestoreError ?: error)
      _loaded.value = true
      emit(emptyList())
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  suspend fun upsertSnapshot(snapshot: WeeklyProgressSnapshot): Result<Unit> =
    dataSource.upsertSnapshot(snapshot)

  fun deleteSnapshot(
    snapshotId: String,
    onResult: ((Result<Unit>) -> Unit)? = null,
  ) {
    viewModelScope.launch {
      val result = dataSource.deleteSnapshot(snapshotId)
      onResult?.invoke(result)
    }
  }

  private companion object {
    const val TAG = "WeeklySnapshotVM"
  }
}
