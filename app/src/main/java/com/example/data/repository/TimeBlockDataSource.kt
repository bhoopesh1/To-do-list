package com.example.data.repository

import android.content.Context
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TimeBlockItem
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

interface TimeBlockDataSource {
  fun observeTimeBlocks(): Flow<SyncedTimeBlocksSnapshot>

  suspend fun createTimeBlock(
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
  ): Result<String>

  suspend fun updateTimeBlock(
    blockId: String,
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
    completed: Boolean,
  ): Result<Unit>

  suspend fun toggleCompleted(blockId: String, completed: Boolean): Result<Unit>

  suspend fun combineTwoBlocks(
    primaryBlock: TimeBlockItem,
    secondaryBlock: TimeBlockItem,
    mergedTitle: String,
    mergedNotes: String,
    mergedStartMinuteOfDay: Int,
    mergedDurationMinutes: Int,
    mergedPriority: TaskPriority,
    mergedCategory: String,
    mergedCompleted: Boolean,
  ): Result<Unit>

  suspend fun deleteTimeBlock(blockId: String): Result<Unit>
}

class FirestoreTimeBlockDataSource(
  private val userId: String,
  private val repository: TimeBlockRepository,
) : TimeBlockDataSource {
  override fun observeTimeBlocks(): Flow<SyncedTimeBlocksSnapshot> =
    repository.observeTimeBlocks(userId)

  override suspend fun createTimeBlock(
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
  ): Result<String> = repository.createTimeBlock(
    userId = userId,
    title = title,
    notes = notes,
    dayKey = dayKey,
    startMinuteOfDay = startMinuteOfDay,
    durationMinutes = durationMinutes,
    priority = priority,
    category = category,
    linkedTaskId = linkedTaskId,
  )

  override suspend fun updateTimeBlock(
    blockId: String,
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
    completed: Boolean,
  ): Result<Unit> = repository.updateTimeBlock(
    userId = userId,
    blockId = blockId,
    title = title,
    notes = notes,
    dayKey = dayKey,
    startMinuteOfDay = startMinuteOfDay,
    durationMinutes = durationMinutes,
    priority = priority,
    category = category,
    linkedTaskId = linkedTaskId,
    completed = completed,
  )

  override suspend fun toggleCompleted(blockId: String, completed: Boolean): Result<Unit> =
    repository.toggleCompleted(userId = userId, blockId = blockId, completed = completed)

  override suspend fun combineTwoBlocks(
    primaryBlock: TimeBlockItem,
    secondaryBlock: TimeBlockItem,
    mergedTitle: String,
    mergedNotes: String,
    mergedStartMinuteOfDay: Int,
    mergedDurationMinutes: Int,
    mergedPriority: TaskPriority,
    mergedCategory: String,
    mergedCompleted: Boolean,
  ): Result<Unit> = repository.combineTwoBlocks(
    userId = userId,
    primaryBlock = primaryBlock,
    secondaryBlock = secondaryBlock,
    mergedTitle = mergedTitle,
    mergedNotes = mergedNotes,
    mergedStartMinuteOfDay = mergedStartMinuteOfDay,
    mergedDurationMinutes = mergedDurationMinutes,
    mergedPriority = mergedPriority,
    mergedCategory = mergedCategory,
    mergedCompleted = mergedCompleted,
  )

  override suspend fun deleteTimeBlock(blockId: String): Result<Unit> =
    repository.deleteTimeBlock(userId = userId, blockId = blockId)
}

class GuestTimeBlockLocalDataSource(context: Context) : TimeBlockDataSource {
  private val storageFile = File(context.applicationContext.filesDir, FILE_NAME)
  private val mutex = Mutex()
  private val blocksState = MutableStateFlow(readBlocksSync())

  override fun observeTimeBlocks(): Flow<SyncedTimeBlocksSnapshot> =
    blocksState.map { blocks ->
      SyncedTimeBlocksSnapshot(
        blocks = blocks,
        hasPendingWrites = false,
        isFromCache = true,
      )
    }

  suspend fun getAllBlocks(): List<TimeBlockItem> = mutex.withLock {
    readBlocksSync()
  }

  suspend fun clearAllBlocks() {
    mutex.withLock {
      withContext(Dispatchers.IO) {
        if (storageFile.exists()) storageFile.delete()
      }
      blocksState.value = emptyList()
    }
  }

  override suspend fun createTimeBlock(
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
  ): Result<String> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= TimeBlockItem.MAX_TITLE_LENGTH) {
      "Title must be between 1 and ${TimeBlockItem.MAX_TITLE_LENGTH} characters."
    }
    val now = Timestamp(Date())
    val newId = "guest_blk_${UUID.randomUUID()}"
    val newBlock = TimeBlockItem(
      id = newId,
      userId = GUEST_USER_ID,
      title = cleanTitle,
      notes = notes.trim().take(TimeBlockItem.MAX_NOTES_LENGTH),
      dayKey = dayKey.trim(),
      startMinuteOfDay = startMinuteOfDay.coerceIn(0, 1439),
      durationMinutes = durationMinutes.coerceIn(
        TimeBlockItem.MIN_DURATION_MINUTES,
        TimeBlockItem.MAX_DURATION_MINUTES,
      ),
      priority = priority.name,
      category = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
      linkedTaskId = linkedTaskId?.trim()?.takeIf { it.isNotEmpty() },
      completed = false,
      createdAt = now,
      updatedAt = now,
    )
    mutex.withLock {
      val updated = blocksState.value + newBlock
      writeBlocksSync(updated)
      blocksState.value = updated
    }
    newId
  }

  override suspend fun updateTimeBlock(
    blockId: String,
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
    completed: Boolean,
  ): Result<Unit> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= TimeBlockItem.MAX_TITLE_LENGTH) {
      "Title must be between 1 and ${TimeBlockItem.MAX_TITLE_LENGTH} characters."
    }
    val now = Timestamp(Date())
    mutex.withLock {
      val updated = blocksState.value.map { existing ->
        if (existing.id == blockId) {
          existing.copy(
            title = cleanTitle,
            notes = notes.trim().take(TimeBlockItem.MAX_NOTES_LENGTH),
            dayKey = dayKey.trim(),
            startMinuteOfDay = startMinuteOfDay.coerceIn(0, 1439),
            durationMinutes = durationMinutes.coerceIn(
              TimeBlockItem.MIN_DURATION_MINUTES,
              TimeBlockItem.MAX_DURATION_MINUTES,
            ),
            priority = priority.name,
            category = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
            linkedTaskId = linkedTaskId?.trim()?.takeIf { it.isNotEmpty() },
            completed = completed,
            updatedAt = now,
          )
        } else existing
      }
      writeBlocksSync(updated)
      blocksState.value = updated
    }
  }

  override suspend fun toggleCompleted(blockId: String, completed: Boolean): Result<Unit> =
    runCatching {
      val now = Timestamp(Date())
      mutex.withLock {
        val updated = blocksState.value.map { existing ->
          if (existing.id == blockId) existing.copy(completed = completed, updatedAt = now)
          else existing
        }
        writeBlocksSync(updated)
        blocksState.value = updated
      }
    }

  override suspend fun combineTwoBlocks(
    primaryBlock: TimeBlockItem,
    secondaryBlock: TimeBlockItem,
    mergedTitle: String,
    mergedNotes: String,
    mergedStartMinuteOfDay: Int,
    mergedDurationMinutes: Int,
    mergedPriority: TaskPriority,
    mergedCategory: String,
    mergedCompleted: Boolean,
  ): Result<Unit> = runCatching {
    val now = Timestamp(Date())
    val linkedId = primaryBlock.linkedTaskId ?: secondaryBlock.linkedTaskId
    mutex.withLock {
      val updated = blocksState.value
        .filterNot { it.id == secondaryBlock.id }
        .map { existing ->
          if (existing.id == primaryBlock.id) {
            existing.copy(
              title = mergedTitle.trim().take(TimeBlockItem.MAX_TITLE_LENGTH).ifBlank { "Combined Block" },
              notes = mergedNotes.trim().take(TimeBlockItem.MAX_NOTES_LENGTH),
              startMinuteOfDay = mergedStartMinuteOfDay.coerceIn(0, 1439),
              durationMinutes = mergedDurationMinutes.coerceIn(
                TimeBlockItem.MIN_DURATION_MINUTES,
                TimeBlockItem.MAX_DURATION_MINUTES,
              ),
              priority = mergedPriority.name,
              category = mergedCategory.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
              linkedTaskId = linkedId,
              completed = mergedCompleted,
              updatedAt = now,
            )
          } else existing
        }
      writeBlocksSync(updated)
      blocksState.value = updated
    }
  }

  override suspend fun deleteTimeBlock(blockId: String): Result<Unit> = runCatching {
    mutex.withLock {
      val updated = blocksState.value.filterNot { it.id == blockId }
      writeBlocksSync(updated)
      blocksState.value = updated
    }
  }

  private fun readBlocksSync(): List<TimeBlockItem> {
    if (!storageFile.exists()) return emptyList()
    return try {
      val raw = storageFile.readText()
      if (raw.isBlank()) return emptyList()
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val createdMillis = if (obj.has("createdAtMillis") && !obj.isNull("createdAtMillis")) {
            obj.optLong("createdAtMillis")
          } else null
          val updatedMillis = if (obj.has("updatedAtMillis") && !obj.isNull("updatedAtMillis")) {
            obj.optLong("updatedAtMillis")
          } else null
          add(
            TimeBlockItem(
              id = obj.optString("id"),
              userId = obj.optString("userId", GUEST_USER_ID),
              title = obj.optString("title"),
              notes = obj.optString("notes"),
              dayKey = obj.optString("dayKey"),
              startMinuteOfDay = obj.optInt("startMinuteOfDay", 540),
              durationMinutes = obj.optInt("durationMinutes", 60),
              priority = obj.optString("priority", TaskPriority.MEDIUM.name),
              category = obj.optString("category", TaskItem.DEFAULT_CATEGORIES.first()),
              linkedTaskId = if (obj.has("linkedTaskId") && !obj.isNull("linkedTaskId")) {
                obj.optString("linkedTaskId").takeIf { it.isNotBlank() }
              } else null,
              completed = obj.optBoolean("completed", false),
              createdAt = createdMillis?.let { Timestamp(Date(it)) },
              updatedAt = updatedMillis?.let { Timestamp(Date(it)) },
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun writeBlocksSync(blocks: List<TimeBlockItem>) {
    val array = JSONArray()
    blocks.forEach { block ->
      val obj = JSONObject().apply {
        put("id", block.id)
        put("userId", block.userId)
        put("title", block.title)
        put("notes", block.notes)
        put("dayKey", block.dayKey)
        put("startMinuteOfDay", block.startMinuteOfDay)
        put("durationMinutes", block.durationMinutes)
        put("priority", block.priority)
        put("category", block.category)
        if (!block.linkedTaskId.isNullOrBlank()) put("linkedTaskId", block.linkedTaskId)
        put("completed", block.completed)
        block.createdAt?.toDate()?.time?.let { put("createdAtMillis", it) }
        block.updatedAt?.toDate()?.time?.let { put("updatedAtMillis", it) }
      }
      array.put(obj)
    }
    storageFile.parentFile?.mkdirs()
    val tmpFile = File(storageFile.parentFile, "$FILE_NAME.tmp")
    tmpFile.writeText(array.toString())
    if (!tmpFile.renameTo(storageFile)) {
      storageFile.writeText(array.toString())
      tmpFile.delete()
    }
  }

  private companion object {
    const val FILE_NAME = "guest_time_blocks.json"
    const val GUEST_USER_ID = "guest_local"
  }
}
