package com.example.sync

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class TombstoneSnapshot(
  val deletedTasks: Map<String, Long> = emptyMap(),
  val deletedBlocks: Map<String, Long> = emptyMap(),
  val deletedJournalEntries: Map<String, Long> = emptyMap(),
  val deletedAims: Map<String, Long> = emptyMap(),
  val deletedLedgerEntries: Map<String, Long> = emptyMap(),
  val deletedMotivations: Map<String, Long> = emptyMap(),
)

class SyncTombstoneStore private constructor(private val storageFile: File) {
  private val mutex = Mutex()
  @Volatile private var loaded = false
  private var snapshot = TombstoneSnapshot()

  suspend fun getSnapshot(): TombstoneSnapshot = mutex.withLock {
    ensureLoadedLocked()
    pruneLocked(System.currentTimeMillis())
    snapshot
  }

  suspend fun recordTaskDeletion(taskId: String, deletedAtMillis: Long = System.currentTimeMillis()) {
    if (taskId.isBlank()) return
    mutateLocked { current ->
      current.copy(deletedTasks = current.deletedTasks + (taskId to deletedAtMillis))
    }
  }

  suspend fun recordTaskDeletionsBatch(
    taskIds: List<String>,
    deletedAtMillis: Long = System.currentTimeMillis(),
  ) {
    val cleanIds = taskIds.filter { it.isNotBlank() }
    if (cleanIds.isEmpty()) return
    mutateLocked { current ->
      val next = current.deletedTasks.toMutableMap()
      cleanIds.forEach { next[it] = deletedAtMillis }
      current.copy(deletedTasks = next)
    }
  }

  suspend fun clearTaskDeletion(taskId: String) {
    if (taskId.isBlank()) return
    mutateLocked { current ->
      if (taskId in current.deletedTasks) {
        current.copy(deletedTasks = current.deletedTasks - taskId)
      } else current
    }
  }

  suspend fun recordBlockDeletion(blockId: String, deletedAtMillis: Long = System.currentTimeMillis()) {
    if (blockId.isBlank()) return
    mutateLocked { current ->
      current.copy(deletedBlocks = current.deletedBlocks + (blockId to deletedAtMillis))
    }
  }

  suspend fun recordJournalDeletion(entryId: String, deletedAtMillis: Long = System.currentTimeMillis()) {
    if (entryId.isBlank()) return
    mutateLocked { current ->
      current.copy(deletedJournalEntries = current.deletedJournalEntries + (entryId to deletedAtMillis))
    }
  }

  suspend fun clearJournalDeletion(entryId: String) {
    if (entryId.isBlank()) return
    mutateLocked { current ->
      if (entryId in current.deletedJournalEntries) {
        current.copy(deletedJournalEntries = current.deletedJournalEntries - entryId)
      } else current
    }
  }

  suspend fun recordAimDeletion(aimId: String, deletedAtMillis: Long = System.currentTimeMillis()) {
    if (aimId.isBlank()) return
    mutateLocked { current ->
      current.copy(deletedAims = current.deletedAims + (aimId to deletedAtMillis))
    }
  }

  suspend fun clearAimDeletion(aimId: String) {
    if (aimId.isBlank()) return
    mutateLocked { current ->
      if (aimId in current.deletedAims) {
        current.copy(deletedAims = current.deletedAims - aimId)
      } else current
    }
  }

  suspend fun recordLedgerDeletion(entryId: String, deletedAtMillis: Long = System.currentTimeMillis()) {
    if (entryId.isBlank()) return
    mutateLocked { current ->
      current.copy(deletedLedgerEntries = current.deletedLedgerEntries + (entryId to deletedAtMillis))
    }
  }

  suspend fun clearLedgerDeletion(entryId: String) {
    if (entryId.isBlank()) return
    mutateLocked { current ->
      if (entryId in current.deletedLedgerEntries) {
        current.copy(deletedLedgerEntries = current.deletedLedgerEntries - entryId)
      } else current
    }
  }

  suspend fun recordMotivationDeletion(motivationId: String, deletedAtMillis: Long = System.currentTimeMillis()) {
    if (motivationId.isBlank()) return
    mutateLocked { current ->
      current.copy(deletedMotivations = current.deletedMotivations + (motivationId to deletedAtMillis))
    }
  }

  suspend fun clearMotivationDeletion(motivationId: String) {
    if (motivationId.isBlank()) return
    mutateLocked { current ->
      if (motivationId in current.deletedMotivations) {
        current.copy(deletedMotivations = current.deletedMotivations - motivationId)
      } else current
    }
  }

  suspend fun replaceMerged(
    deletedTasks: Map<String, Long>,
    deletedBlocks: Map<String, Long>,
    deletedJournalEntries: Map<String, Long>,
    deletedAims: Map<String, Long> = emptyMap(),
    deletedLedgerEntries: Map<String, Long> = emptyMap(),
    deletedMotivations: Map<String, Long> = emptyMap(),
  ) {
    mutateLocked {
      TombstoneSnapshot(
        deletedTasks = deletedTasks,
        deletedBlocks = deletedBlocks,
        deletedJournalEntries = deletedJournalEntries,
        deletedAims = deletedAims,
        deletedLedgerEntries = deletedLedgerEntries,
        deletedMotivations = deletedMotivations,
      )
    }
  }

  private suspend fun mutateLocked(transform: (TombstoneSnapshot) -> TombstoneSnapshot) {
    mutex.withLock {
      ensureLoadedLocked()
      snapshot = transform(snapshot)
      pruneLocked(System.currentTimeMillis())
      withContext(Dispatchers.IO) { writeSync(snapshot) }
    }
  }

  private suspend fun ensureLoadedLocked() {
    if (!loaded) {
      snapshot = withContext(Dispatchers.IO) { readSync() }
      loaded = true
    }
  }

  private fun pruneLocked(nowMillis: Long) {
    val cutoff = nowMillis - RETENTION_MILLIS
    snapshot = TombstoneSnapshot(
      deletedTasks = snapshot.deletedTasks.filterValues { it >= cutoff },
      deletedBlocks = snapshot.deletedBlocks.filterValues { it >= cutoff },
      deletedJournalEntries = snapshot.deletedJournalEntries.filterValues { it >= cutoff },
      deletedAims = snapshot.deletedAims.filterValues { it >= cutoff },
      deletedLedgerEntries = snapshot.deletedLedgerEntries.filterValues { it >= cutoff },
      deletedMotivations = snapshot.deletedMotivations.filterValues { it >= cutoff },
    )
  }

  private fun readSync(): TombstoneSnapshot {
    if (!storageFile.exists()) return TombstoneSnapshot()
    return try {
      val root = JSONObject(storageFile.readText())
      TombstoneSnapshot(
        deletedTasks = readMap(root.optJSONObject("deletedTasks")),
        deletedBlocks = readMap(root.optJSONObject("deletedBlocks")),
        deletedJournalEntries = readMap(root.optJSONObject("deletedJournalEntries")),
        deletedAims = readMap(root.optJSONObject("deletedAims")),
        deletedLedgerEntries = readMap(root.optJSONObject("deletedLedgerEntries")),
        deletedMotivations = readMap(root.optJSONObject("deletedMotivations")),
      )
    } catch (_: Exception) {
      TombstoneSnapshot()
    }
  }

  private fun readMap(obj: JSONObject?): Map<String, Long> {
    if (obj == null) return emptyMap()
    val result = linkedMapOf<String, Long>()
    val keys = obj.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val v = obj.optLong(k, 0L)
      if (k.isNotBlank() && v > 0L) {
        result[k] = v
      }
    }
    return result
  }

  private fun writeSync(value: TombstoneSnapshot) {
    val root = JSONObject().apply {
      put("deletedTasks", JSONObject(value.deletedTasks))
      put("deletedBlocks", JSONObject(value.deletedBlocks))
      put("deletedJournalEntries", JSONObject(value.deletedJournalEntries))
      put("deletedAims", JSONObject(value.deletedAims))
      put("deletedLedgerEntries", JSONObject(value.deletedLedgerEntries))
      put("deletedMotivations", JSONObject(value.deletedMotivations))
    }
    storageFile.parentFile?.mkdirs()
    val tmpFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
    tmpFile.writeText(root.toString())
    if (!tmpFile.renameTo(storageFile)) {
      storageFile.writeText(root.toString())
      tmpFile.delete()
    }
  }

  companion object {
    private const val RETENTION_MILLIS = 30L * 24L * 3_600_000L
    private val instancesLock = Any()
    private val instances = mutableMapOf<String, SyncTombstoneStore>()

    fun getInstance(context: Context, scopeKey: String = "default"): SyncTombstoneStore {
      val safeScope = scopeKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }
      val file = File(context.applicationContext.filesDir, "sync_tombstones_$safeScope.json")
      val path = file.absolutePath
      synchronized(instancesLock) {
        return instances.getOrPut(path) { SyncTombstoneStore(file) }
      }
    }
  }
}
