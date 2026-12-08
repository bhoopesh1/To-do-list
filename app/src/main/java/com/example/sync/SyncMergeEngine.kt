package com.example.sync

import com.example.data.model.JournalEntryItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockItem

data class DomainMergeResult<T>(
  val upsertsFromRemote: List<UpsertTarget<T>>,
  val deletesLocally: List<String>,
  val mergedTombstones: Map<String, Long>,
  val mergedItems: List<T>,
)

data class UpsertTarget<T>(
  val item: T,
  val existsLocally: Boolean,
)

data class FullSyncMergePlan(
  val tasks: DomainMergeResult<TaskItem>,
  val blocks: DomainMergeResult<TimeBlockItem>,
  val journalEntries: DomainMergeResult<JournalEntryItem>,
) {
  val localMutationCount: Int
    get() = tasks.upsertsFromRemote.size +
      tasks.deletesLocally.size +
      blocks.upsertsFromRemote.size +
      blocks.deletesLocally.size +
      journalEntries.upsertsFromRemote.size +
      journalEntries.deletesLocally.size
}

object SyncMergeEngine {

  fun <T> mergeDomain(
    localItems: List<T>,
    remoteItems: List<T>,
    localTombstones: Map<String, Long>,
    remoteTombstones: Map<String, Long>,
    idSelector: (T) -> String,
    updatedAtSelector: (T) -> Long,
  ): DomainMergeResult<T> {
    val localById = linkedMapOf<String, T>()
    localItems.forEach { item ->
      val id = idSelector(item)
      if (id.isNotBlank()) localById[id] = item
    }

    val remoteById = linkedMapOf<String, T>()
    remoteItems.forEach { item ->
      val id = idSelector(item)
      if (id.isNotBlank()) remoteById[id] = item
    }

    val allIds = LinkedHashSet<String>().apply {
      addAll(localById.keys)
      addAll(remoteById.keys)
      addAll(localTombstones.keys)
      addAll(remoteTombstones.keys)
    }

    val upserts = mutableListOf<UpsertTarget<T>>()
    val deletes = mutableListOf<String>()
    val mergedTombstones = linkedMapOf<String, Long>()
    val mergedItems = mutableListOf<T>()

    for (id in allIds) {
      val local = localById[id]
      val remote = remoteById[id]
      val localUpdated = local?.let(updatedAtSelector) ?: 0L
      val remoteUpdated = remote?.let(updatedAtSelector) ?: 0L
      val deletedAt = maxOf(localTombstones[id] ?: 0L, remoteTombstones[id] ?: 0L)

      val latestUpdate = maxOf(localUpdated, remoteUpdated)
      if (deletedAt > 0L && deletedAt >= latestUpdate) {
        mergedTombstones[id] = deletedAt
        if (local != null) {
          deletes += id
        }
        continue
      }

      when {
        remote != null && local == null -> {
          upserts += UpsertTarget(item = remote, existsLocally = false)
          mergedItems += remote
        }
        local != null && remote == null -> {
          mergedItems += local
        }
        local != null && remote != null -> {
          if (remoteUpdated > localUpdated) {
            upserts += UpsertTarget(item = remote, existsLocally = true)
            mergedItems += remote
          } else {
            mergedItems += local
          }
        }
      }
    }

    return DomainMergeResult(
      upsertsFromRemote = upserts,
      deletesLocally = deletes,
      mergedTombstones = mergedTombstones,
      mergedItems = mergedItems,
    )
  }

  fun computeMergePlan(
    localTasks: List<TaskItem>,
    localBlocks: List<TimeBlockItem>,
    localJournalEntries: List<JournalEntryItem>,
    localTombstones: TombstoneSnapshot,
    remotePayload: SyncPayloadDto,
    localTimestampFallbacks: Map<String, Long> = emptyMap(),
  ): FullSyncMergePlan {
    val taskPlan = mergeDomain(
      localItems = localTasks,
      remoteItems = remotePayload.tasks,
      localTombstones = localTombstones.deletedTasks,
      remoteTombstones = remotePayload.deletedTaskIds,
      idSelector = { it.id },
      updatedAtSelector = { item ->
        item.updatedAt?.toDate()?.time
          ?: item.createdAt?.toDate()?.time
          ?: localTimestampFallbacks[item.id]
          ?: 0L
      },
    )

    val blockPlan = mergeDomain(
      localItems = localBlocks,
      remoteItems = remotePayload.timeBlocks,
      localTombstones = localTombstones.deletedBlocks,
      remoteTombstones = remotePayload.deletedBlockIds,
      idSelector = { it.id },
      updatedAtSelector = { item ->
        item.updatedAt?.toDate()?.time
          ?: item.createdAt?.toDate()?.time
          ?: localTimestampFallbacks[item.id]
          ?: 0L
      },
    )

    val journalPlan = mergeDomain(
      localItems = localJournalEntries,
      remoteItems = remotePayload.journalEntries,
      localTombstones = localTombstones.deletedJournalEntries,
      remoteTombstones = remotePayload.deletedJournalIds,
      idSelector = { it.id },
      updatedAtSelector = { item ->
        item.updatedAt?.toDate()?.time
          ?: item.createdAt?.toDate()?.time
          ?: localTimestampFallbacks[item.id]
          ?: 0L
      },
    )

    return FullSyncMergePlan(
      tasks = taskPlan,
      blocks = blockPlan,
      journalEntries = journalPlan,
    )
  }
}
