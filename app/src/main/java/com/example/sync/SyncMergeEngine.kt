package com.example.sync

import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.LedgerEntryItem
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
  val aims: DomainMergeResult<AimItem>,
  val ledgerEntries: DomainMergeResult<LedgerEntryItem>,
) {
  val localMutationCount: Int
    get() = tasks.upsertsFromRemote.size +
      tasks.deletesLocally.size +
      blocks.upsertsFromRemote.size +
      blocks.deletesLocally.size +
      journalEntries.upsertsFromRemote.size +
      journalEntries.deletesLocally.size +
      aims.upsertsFromRemote.size +
      aims.deletesLocally.size +
      ledgerEntries.upsertsFromRemote.size +
      ledgerEntries.deletesLocally.size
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

  fun preserveSubtaskReminders(localTask: TaskItem, remoteTask: TaskItem): TaskItem {
    if (localTask.subtasks.isEmpty() || remoteTask.subtasks.isEmpty()) return remoteTask
    val localById = localTask.subtasks.associateBy { it.id }
    val mergedSubtasks = remoteTask.subtasks.map { remoteSub ->
      val localSub = localById[remoteSub.id]
      if (
        localSub != null &&
        remoteSub.dueAtMillis == null &&
        !remoteSub.reminderEnabled &&
        (localSub.dueAtMillis != null || localSub.reminderEnabled)
      ) {
        remoteSub.copy(
          dueAtMillis = localSub.dueAtMillis,
          reminderEnabled = localSub.reminderEnabled && localSub.dueAtMillis != null && !remoteSub.completed,
        )
      } else {
        remoteSub
      }
    }
    return if (mergedSubtasks == remoteTask.subtasks) {
      remoteTask
    } else {
      remoteTask.copy(subtasks = mergedSubtasks)
    }
  }

  fun computeMergePlan(
    localTasks: List<TaskItem>,
    localBlocks: List<TimeBlockItem>,
    localJournalEntries: List<JournalEntryItem>,
    localAims: List<AimItem> = emptyList(),
    localLedgerEntries: List<LedgerEntryItem> = emptyList(),
    localTombstones: TombstoneSnapshot,
    remotePayload: SyncPayloadDto,
    localTimestampFallbacks: Map<String, Long> = emptyMap(),
  ): FullSyncMergePlan {
    val rawTaskPlan = mergeDomain(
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

    val localTasksById = localTasks.associateBy { it.id }
    val preservedUpserts = rawTaskPlan.upsertsFromRemote.map { target ->
      val localMatch = localTasksById[target.item.id]
      if (localMatch != null) {
        target.copy(item = preserveSubtaskReminders(localMatch, target.item))
      } else {
        target
      }
    }
    val preservedUpsertMap = preservedUpserts.associateBy { it.item.id }
    val taskPlan = rawTaskPlan.copy(
      upsertsFromRemote = preservedUpserts,
      mergedItems = rawTaskPlan.mergedItems.map { item ->
        preservedUpsertMap[item.id]?.item ?: item
      },
    )

    val rawBlockPlan = mergeDomain(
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
    val localBlocksById = localBlocks.associateBy { it.id }
    val preservedBlockUpserts = rawBlockPlan.upsertsFromRemote.map { target ->
      val localMatch = localBlocksById[target.item.id]
      if (localMatch != null && target.item.linkedSubtaskId.isNullOrBlank() && !localMatch.linkedSubtaskId.isNullOrBlank()) {
        target.copy(item = target.item.copy(linkedSubtaskId = localMatch.linkedSubtaskId))
      } else {
        target
      }
    }
    val preservedBlockMap = preservedBlockUpserts.associateBy { it.item.id }
    val blockPlan = rawBlockPlan.copy(
      upsertsFromRemote = preservedBlockUpserts,
      mergedItems = rawBlockPlan.mergedItems.map { preservedBlockMap[it.id]?.item ?: it },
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

    val aimPlan = mergeDomain(
      localItems = localAims,
      remoteItems = remotePayload.aims,
      localTombstones = localTombstones.deletedAims,
      remoteTombstones = remotePayload.deletedAimIds,
      idSelector = { it.id },
      updatedAtSelector = { item ->
        item.updatedAt?.toDate()?.time
          ?: item.createdAt?.toDate()?.time
          ?: localTimestampFallbacks[item.id]
          ?: 0L
      },
    )

    val ledgerPlan = mergeDomain(
      localItems = localLedgerEntries,
      remoteItems = remotePayload.ledgerEntries,
      localTombstones = localTombstones.deletedLedgerEntries,
      remoteTombstones = remotePayload.deletedLedgerIds,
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
      aims = aimPlan,
      ledgerEntries = ledgerPlan,
    )
  }
}
