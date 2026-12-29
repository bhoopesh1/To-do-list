package com.example.sync

import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.LedgerEntryItem
import com.example.data.model.MotivationItem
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
  val motivations: DomainMergeResult<MotivationItem> = DomainMergeResult(emptyList(), emptyList(), emptyMap(), emptyList()),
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
      ledgerEntries.deletesLocally.size +
      motivations.upsertsFromRemote.size +
      motivations.deletesLocally.size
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

  fun mergeDailyLogs(
    localLogs: List<com.example.data.model.DailyTaskLogEntry>,
    remoteLogs: List<com.example.data.model.DailyTaskLogEntry>,
  ): List<com.example.data.model.DailyTaskLogEntry> {
    if (localLogs.isEmpty()) return remoteLogs.sortedByDescending { it.dayKey }.take(com.example.data.model.DailyTaskLogEntry.MAX_LOGS)
    if (remoteLogs.isEmpty()) return localLogs.sortedByDescending { it.dayKey }.take(com.example.data.model.DailyTaskLogEntry.MAX_LOGS)

    val byDay = linkedMapOf<String, com.example.data.model.DailyTaskLogEntry>()
    val allDays = LinkedHashSet<String>().apply {
      localLogs.forEach { add(it.dayKey) }
      remoteLogs.forEach { add(it.dayKey) }
    }
    val localByDay = localLogs.associateBy { it.dayKey }
    val remoteByDay = remoteLogs.associateBy { it.dayKey }

    for (dayKey in allDays) {
      val local = localByDay[dayKey]
      val remote = remoteByDay[dayKey]
      when {
        local != null && remote == null -> byDay[dayKey] = local
        remote != null && local == null -> byDay[dayKey] = remote
        local != null && remote != null -> {
          val localTs = local.updatedAtMillis ?: 0L
          val remoteTs = remote.updatedAtMillis ?: 0L
          val winner = when {
            remoteTs > localTs -> remote
            localTs > remoteTs -> local
            else -> {
              val note = remote.note.ifBlank { local.note }
              com.example.data.model.DailyTaskLogEntry(
                dayKey = dayKey,
                note = note.take(com.example.data.model.DailyTaskLogEntry.MAX_NOTE_LENGTH),
                completed = local.completed || remote.completed,
                completedSubtaskIds = (local.completedSubtaskIds + remote.completedSubtaskIds)
                  .distinct()
                  .take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_SUBTASK_IDS),
                completedChildKeys = (local.completedChildKeys + remote.completedChildKeys)
                  .distinct()
                  .take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_CHILD_KEYS),
                updatedAtMillis = maxOf(localTs, remoteTs).takeIf { it > 0L },
              )
            }
          }
          byDay[dayKey] = winner
        }
      }
    }

    return byDay.values
      .sortedByDescending { it.dayKey }
      .take(com.example.data.model.DailyTaskLogEntry.MAX_LOGS)
  }

  fun computeMergePlan(
    localTasks: List<TaskItem>,
    localBlocks: List<TimeBlockItem>,
    localJournalEntries: List<JournalEntryItem>,
    localAims: List<AimItem> = emptyList(),
    localLedgerEntries: List<LedgerEntryItem> = emptyList(),
    localMotivations: List<MotivationItem> = emptyList(),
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
          ?: localTimestampFallbacks[item.id]
          ?: item.createdAt?.toDate()?.time
          ?: 0L
      },
    )

    val localTasksById = localTasks.associateBy { it.id }
    val remoteTasksById = remotePayload.tasks.associateBy { it.id }
    val upsertTaskIds = rawTaskPlan.upsertsFromRemote.mapTo(HashSet()) { it.item.id }
    val mergedTaskUpserts = mutableListOf<UpsertTarget<TaskItem>>()

    // Handle remote-wins upserts with reminder, aimId, and dailyLogs preservation
    for (target in rawTaskPlan.upsertsFromRemote) {
      val localMatch = localTasksById[target.item.id]
      if (localMatch != null) {
        var merged = preserveSubtaskReminders(localMatch, target.item)
        if (merged.aimId.isNullOrBlank() && !localMatch.aimId.isNullOrBlank()) {
          merged = merged.copy(aimId = localMatch.aimId)
        }
        if (merged.milestoneId.isNullOrBlank() && !localMatch.milestoneId.isNullOrBlank() &&
          !merged.aimId.isNullOrBlank() && merged.aimId == localMatch.aimId
        ) {
          merged = merged.copy(milestoneId = localMatch.milestoneId)
        }
        if (merged.parentTaskId.isNullOrBlank() && !localMatch.parentTaskId.isNullOrBlank()) {
          merged = merged.copy(parentTaskId = localMatch.parentTaskId)
        }
        if (merged.sortOrder == null && localMatch.sortOrder != null) {
          merged = merged.copy(sortOrder = localMatch.sortOrder)
        }
        if (localMatch.isGeneral || merged.isGeneral) {
          val combinedLogs = mergeDailyLogs(localMatch.dailyLogs, merged.dailyLogs)
          if (combinedLogs != merged.dailyLogs) {
            merged = merged.copy(dailyLogs = combinedLogs)
          }
        }
        mergedTaskUpserts += target.copy(item = merged)
      } else {
        mergedTaskUpserts += target
      }
    }

    // Also pull in newer/missing dailyLogs from remote when local task won LWW
    for (localTask in localTasks) {
      if (localTask.id in upsertTaskIds) continue
      if (localTask.id in rawTaskPlan.deletesLocally) continue
      val remoteMatch = remoteTasksById[localTask.id] ?: continue
      if (!localTask.isGeneral && !remoteMatch.isGeneral) continue
      val combinedLogs = mergeDailyLogs(localTask.dailyLogs, remoteMatch.dailyLogs)
      if (combinedLogs != localTask.dailyLogs) {
        mergedTaskUpserts += UpsertTarget(
          item = localTask.copy(dailyLogs = combinedLogs),
          existsLocally = true,
        )
      }
    }

    val preservedUpsertMap = mergedTaskUpserts.associateBy { it.item.id }
    val taskPlan = rawTaskPlan.copy(
      upsertsFromRemote = mergedTaskUpserts,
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
          ?: localTimestampFallbacks[item.id]
          ?: item.createdAt?.toDate()?.time
          ?: 0L
      },
    )
    val localBlocksById = localBlocks.associateBy { it.id }
    val preservedBlockUpserts = rawBlockPlan.upsertsFromRemote.map { target ->
      val localMatch = localBlocksById[target.item.id]
      if (localMatch != null) {
        val keepSubtaskId = if (target.item.linkedSubtaskId.isNullOrBlank() && !localMatch.linkedSubtaskId.isNullOrBlank()) {
          localMatch.linkedSubtaskId
        } else target.item.linkedSubtaskId
        val keepAimId = if (target.item.aimId.isNullOrBlank() && !localMatch.aimId.isNullOrBlank()) {
          localMatch.aimId
        } else target.item.aimId
        if (keepSubtaskId != target.item.linkedSubtaskId || keepAimId != target.item.aimId) {
          target.copy(item = target.item.copy(linkedSubtaskId = keepSubtaskId, aimId = keepAimId))
        } else target
      } else {
        target
      }
    }
    val preservedBlockMap = preservedBlockUpserts.associateBy { it.item.id }
    val blockPlan = rawBlockPlan.copy(
      upsertsFromRemote = preservedBlockUpserts,
      mergedItems = rawBlockPlan.mergedItems.map { preservedBlockMap[it.id]?.item ?: it },
    )

    val rawJournalPlan = mergeDomain(
      localItems = localJournalEntries,
      remoteItems = remotePayload.journalEntries,
      localTombstones = localTombstones.deletedJournalEntries,
      remoteTombstones = remotePayload.deletedJournalIds,
      idSelector = { it.id },
      updatedAtSelector = { item ->
        item.updatedAt?.toDate()?.time
          ?: localTimestampFallbacks[item.id]
          ?: item.createdAt?.toDate()?.time
          ?: 0L
      },
    )
    val localJournalsById = localJournalEntries.associateBy { it.id }
    val preservedJournalUpserts = rawJournalPlan.upsertsFromRemote.map { target ->
      val localMatch = localJournalsById[target.item.id]
      if (localMatch != null) {
        val keepAimId = if (target.item.aimId.isNullOrBlank() && !localMatch.aimId.isNullOrBlank()) {
          localMatch.aimId
        } else target.item.aimId
        val keepMilestoneId = if (
          target.item.milestoneId.isNullOrBlank() &&
          !localMatch.milestoneId.isNullOrBlank() &&
          !keepAimId.isNullOrBlank() && keepAimId == localMatch.aimId
        ) {
          localMatch.milestoneId
        } else target.item.milestoneId
        val keepTaskId = if (target.item.taskId.isNullOrBlank() && !localMatch.taskId.isNullOrBlank()) {
          localMatch.taskId
        } else target.item.taskId
        val keepSubtaskId = if (
          target.item.subtaskId.isNullOrBlank() &&
          !localMatch.subtaskId.isNullOrBlank() &&
          !keepTaskId.isNullOrBlank() && keepTaskId == localMatch.taskId
        ) {
          localMatch.subtaskId
        } else target.item.subtaskId
        val keepProgress = target.item.progressPercent
          ?: if (keepMilestoneId == localMatch.milestoneId && keepTaskId == localMatch.taskId && keepSubtaskId == localMatch.subtaskId) {
            localMatch.progressPercent
          } else null
        val keepCustomMood = if (
          target.item.moodTier == com.example.data.model.JournalMood.OTHER &&
          target.item.customMood.isNullOrBlank() &&
          !localMatch.customMood.isNullOrBlank()
        ) {
          localMatch.customMood
        } else target.item.customMood
        if (
          keepAimId != target.item.aimId ||
          keepMilestoneId != target.item.milestoneId ||
          keepTaskId != target.item.taskId ||
          keepSubtaskId != target.item.subtaskId ||
          keepProgress != target.item.progressPercent ||
          keepCustomMood != target.item.customMood
        ) {
          target.copy(
            item = target.item.copy(
              aimId = keepAimId,
              milestoneId = keepMilestoneId,
              taskId = keepTaskId,
              subtaskId = keepSubtaskId,
              progressPercent = keepProgress,
              customMood = keepCustomMood,
            ),
          )
        } else target
      } else target
    }
    val preservedJournalMap = preservedJournalUpserts.associateBy { it.item.id }
    val journalPlan = rawJournalPlan.copy(
      upsertsFromRemote = preservedJournalUpserts,
      mergedItems = rawJournalPlan.mergedItems.map { preservedJournalMap[it.id]?.item ?: it },
    )

    val rawAimPlan = mergeDomain(
      localItems = localAims,
      remoteItems = remotePayload.aims,
      localTombstones = localTombstones.deletedAims,
      remoteTombstones = remotePayload.deletedAimIds,
      idSelector = { it.id },
      updatedAtSelector = { item ->
        item.updatedAt?.toDate()?.time
          ?: localTimestampFallbacks[item.id]
          ?: item.createdAt?.toDate()?.time
          ?: 0L
      },
    )
    val localAimsById = localAims.associateBy { it.id }
    val preservedAimUpserts = rawAimPlan.upsertsFromRemote.map { target ->
      val localMatch = localAimsById[target.item.id]
      if (localMatch != null && localMatch.milestones.isNotEmpty() && target.item.milestones.isNotEmpty()) {
        val localMsById = localMatch.milestones.associateBy { it.id }
        val mergedMilestones = target.item.milestones.map { remoteMs ->
          val localMs = localMsById[remoteMs.id] ?: return@map remoteMs
          remoteMs.copy(
            notes = remoteMs.notes.ifBlank { localMs.notes },
            targetDateKey = remoteMs.targetDateKey ?: localMs.targetDateKey,
            completedAtMillis = if (remoteMs.completed) (remoteMs.completedAtMillis ?: localMs.completedAtMillis) else null,
          )
        }
        if (mergedMilestones != target.item.milestones) {
          target.copy(item = target.item.copy(milestones = mergedMilestones))
        } else target
      } else target
    }
    val preservedAimMap = preservedAimUpserts.associateBy { it.item.id }
    val aimPlan = rawAimPlan.copy(
      upsertsFromRemote = preservedAimUpserts,
      mergedItems = rawAimPlan.mergedItems.map { preservedAimMap[it.id]?.item ?: it },
    )

    val ledgerPlan = mergeDomain(
      localItems = localLedgerEntries,
      remoteItems = remotePayload.ledgerEntries,
      localTombstones = localTombstones.deletedLedgerEntries,
      remoteTombstones = remotePayload.deletedLedgerIds,
      idSelector = { it.id },
      updatedAtSelector = { item ->
        item.updatedAt?.toDate()?.time
          ?: localTimestampFallbacks[item.id]
          ?: item.createdAt?.toDate()?.time
          ?: 0L
      },
    )

    val rawMotivationPlan = mergeDomain(
      localItems = localMotivations,
      remoteItems = remotePayload.motivations,
      localTombstones = localTombstones.deletedMotivations,
      remoteTombstones = remotePayload.deletedMotivationIds,
      idSelector = { it.id },
      updatedAtSelector = { item ->
        item.updatedAt?.toDate()?.time
          ?: localTimestampFallbacks[item.id]
          ?: item.createdAt?.toDate()?.time
          ?: 0L
      },
    )
    val cappedMotivations = MotivationItem.capAndSort(rawMotivationPlan.mergedItems)
    val cappedIds = cappedMotivations.mapTo(HashSet()) { it.id }
    val evictedLocalIds = localMotivations.map { it.id }.filter { it !in cappedIds && it !in rawMotivationPlan.deletesLocally }
    val motivationPlan = rawMotivationPlan.copy(
      upsertsFromRemote = rawMotivationPlan.upsertsFromRemote.filter { it.item.id in cappedIds },
      deletesLocally = (rawMotivationPlan.deletesLocally + evictedLocalIds).distinct(),
      mergedItems = cappedMotivations,
    )

    return FullSyncMergePlan(
      tasks = taskPlan,
      blocks = blockPlan,
      journalEntries = journalPlan,
      aims = aimPlan,
      ledgerEntries = ledgerPlan,
      motivations = motivationPlan,
    )
  }
}
