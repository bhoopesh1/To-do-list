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
    aimId: String? = null,
    linkedSubtaskId: String? = null,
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
    aimId: String? = null,
    linkedSubtaskId: String? = null,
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

  suspend fun upsertTimeBlockFromSync(block: TimeBlockItem, existsLocally: Boolean): Result<Unit>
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
    aimId: String?,
    linkedSubtaskId: String?,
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
    aimId = aimId,
    linkedSubtaskId = linkedSubtaskId,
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
    aimId: String?,
    linkedSubtaskId: String?,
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
    aimId = aimId,
    linkedSubtaskId = linkedSubtaskId,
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

  override suspend fun upsertTimeBlockFromSync(
    block: TimeBlockItem,
    existsLocally: Boolean,
  ): Result<Unit> =
    repository.upsertTimeBlockFromSync(userId = userId, block = block, existsLocally = existsLocally)
}

private class SharedGuestBlockStore(private val storageFile: File) {
  val mutex = Mutex()
  val blocksState = MutableStateFlow<List<TimeBlockItem>>(emptyList())
  @Volatile private var loaded = false

  suspend fun ensureLoaded(): List<TimeBlockItem> {
    if (loaded) return blocksState.value
    return mutex.withLock {
      if (!loaded) {
        val initial = withContext(Dispatchers.IO) { readBlocksSync() }
        blocksState.value = initial
        loaded = true
      }
      blocksState.value
    }
  }

  suspend fun readFresh(): List<TimeBlockItem> = mutex.withLock {
    val fresh = withContext(Dispatchers.IO) { readBlocksSync() }
    blocksState.value = fresh
    loaded = true
    fresh
  }

  suspend fun clearAll() {
    mutex.withLock {
      withContext(Dispatchers.IO) {
        if (storageFile.exists()) storageFile.delete()
      }
      blocksState.value = emptyList()
      loaded = true
    }
  }

  suspend fun mutate(transform: (List<TimeBlockItem>) -> List<TimeBlockItem>) {
    mutex.withLock {
      if (!loaded) {
        blocksState.value = withContext(Dispatchers.IO) { readBlocksSync() }
        loaded = true
      }
      val updated = transform(blocksState.value)
      withContext(Dispatchers.IO) { writeBlocksSync(updated) }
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
              linkedSubtaskId = if (obj.has("linkedSubtaskId") && !obj.isNull("linkedSubtaskId")) {
                obj.optString("linkedSubtaskId").trim().takeIf { it.isNotEmpty() }?.take(64)
              } else null,
              aimId = if (obj.has("aimId") && !obj.isNull("aimId")) {
                obj.optString("aimId").trim().takeIf { it.isNotEmpty() }?.take(128)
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
        if (!block.linkedSubtaskId.isNullOrBlank()) put("linkedSubtaskId", block.linkedSubtaskId)
        if (!block.aimId.isNullOrBlank()) put("aimId", block.aimId)
        put("completed", block.completed)
        block.createdAt?.toDate()?.time?.let { put("createdAtMillis", it) }
        block.updatedAt?.toDate()?.time?.let { put("updatedAtMillis", it) }
      }
      array.put(obj)
    }
    storageFile.parentFile?.mkdirs()
    val tmpFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
    tmpFile.writeText(array.toString())
    if (!tmpFile.renameTo(storageFile)) {
      storageFile.writeText(array.toString())
      tmpFile.delete()
    }
  }

  companion object {
    const val GUEST_USER_ID = "guest_local"
  }
}

class GuestTimeBlockLocalDataSource(context: Context) : TimeBlockDataSource {
  private val store = getStore(context.applicationContext)

  override fun observeTimeBlocks(): Flow<SyncedTimeBlocksSnapshot> = kotlinx.coroutines.flow.flow {
    store.ensureLoaded()
    store.blocksState.collect { blocks ->
      emit(
        SyncedTimeBlocksSnapshot(
          blocks = blocks,
          hasPendingWrites = false,
          isFromCache = true,
        )
      )
    }
  }

  suspend fun getAllBlocks(): List<TimeBlockItem> = store.readFresh()

  suspend fun clearAllBlocks() = store.clearAll()

  suspend fun relinkBlocks(updates: List<ReparentBlockPatch>): Result<Unit> = runCatching {
    if (updates.isEmpty()) return@runCatching
    val patchMap = updates.associateBy { it.blockId }
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        val patch = patchMap[existing.id] ?: return@map existing
        val cleanAimId = patch.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
        existing.copy(aimId = cleanAimId, updatedAt = now)
      }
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
    aimId: String?,
    linkedSubtaskId: String?,
  ): Result<String> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= TimeBlockItem.MAX_TITLE_LENGTH) {
      "Title must be between 1 and ${TimeBlockItem.MAX_TITLE_LENGTH} characters."
    }
    val now = Timestamp(Date())
    val newId = "guest_blk_${UUID.randomUUID()}"
    val newBlock = TimeBlockItem(
      id = newId,
      userId = SharedGuestBlockStore.GUEST_USER_ID,
      title = cleanTitle,
      notes = notes.trim().take(TimeBlockItem.MAX_NOTES_LENGTH),
      dayKey = dayKey.trim(),
      startMinuteOfDay = startMinuteOfDay.coerceIn(0, 1439),
      durationMinutes = durationMinutes.coerceIn(
        TimeBlockItem.MIN_DURATION_MINUTES,
        TimeBlockItem.MAX_DURATION_MINUTES,
      ),
      priority = priority.name,
      category = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }.take(TimeBlockItem.MAX_CATEGORY_LENGTH),
      linkedTaskId = linkedTaskId?.trim()?.takeIf { it.isNotEmpty() },
      linkedSubtaskId = linkedSubtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
      aimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
      completed = false,
      createdAt = now,
      updatedAt = now,
    )
    store.mutate { it + newBlock }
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
    aimId: String?,
    linkedSubtaskId: String?,
  ): Result<Unit> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= TimeBlockItem.MAX_TITLE_LENGTH) {
      "Title must be between 1 and ${TimeBlockItem.MAX_TITLE_LENGTH} characters."
    }
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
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
            category = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }.take(TimeBlockItem.MAX_CATEGORY_LENGTH),
            linkedTaskId = linkedTaskId?.trim()?.takeIf { it.isNotEmpty() },
            linkedSubtaskId = linkedSubtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
            aimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
            completed = completed,
            updatedAt = now,
          )
        } else existing
      }
    }
  }

  override suspend fun toggleCompleted(blockId: String, completed: Boolean): Result<Unit> =
    runCatching {
      val now = Timestamp(Date())
      store.mutate { list ->
        list.map { existing ->
          if (existing.id == blockId) existing.copy(completed = completed, updatedAt = now)
          else existing
        }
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
    val linkedAimId = primaryBlock.aimId ?: secondaryBlock.aimId
    store.mutate { list ->
      list.filterNot { it.id == secondaryBlock.id }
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
              category = mergedCategory.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }.take(TimeBlockItem.MAX_CATEGORY_LENGTH),
              linkedTaskId = linkedId,
              aimId = linkedAimId,
              completed = mergedCompleted,
              updatedAt = now,
            )
          } else existing
        }
    }
  }

  override suspend fun deleteTimeBlock(blockId: String): Result<Unit> = runCatching {
    store.mutate { list -> list.filterNot { it.id == blockId } }
  }

  override suspend fun upsertTimeBlockFromSync(
    block: TimeBlockItem,
    existsLocally: Boolean,
  ): Result<Unit> = runCatching {
    val cleanId = block.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "guest_blk_${UUID.randomUUID()}" }
    val cleanTitle = block.title.trim().take(TimeBlockItem.MAX_TITLE_LENGTH).ifBlank { "Time Block" }
    val cleanDayKey = block.dayKey.trim().takeIf { Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(it) }
      ?: com.example.data.model.TimeBlockFormatters.dayKeyForMillis()
    val nowTs = block.updatedAt ?: Timestamp(Date())
    store.mutate { list ->
      val idx = list.indexOfFirst { it.id == cleanId }
      val normalized = TimeBlockItem(
        id = cleanId,
        userId = SharedGuestBlockStore.GUEST_USER_ID,
        title = cleanTitle,
        notes = block.notes.trim().take(TimeBlockItem.MAX_NOTES_LENGTH),
        dayKey = cleanDayKey,
        startMinuteOfDay = block.startMinuteOfDay.coerceIn(0, 1439),
        durationMinutes = block.durationMinutes.coerceIn(
          TimeBlockItem.MIN_DURATION_MINUTES,
          TimeBlockItem.MAX_DURATION_MINUTES,
        ),
        priority = block.priorityTier.name,
        category = block.category.trim().take(TimeBlockItem.MAX_CATEGORY_LENGTH)
          .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
        linkedTaskId = block.linkedTaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        linkedSubtaskId = block.linkedSubtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
        aimId = block.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        completed = block.completed,
        createdAt = if (idx >= 0) list[idx].createdAt ?: block.createdAt ?: nowTs else block.createdAt ?: nowTs,
        updatedAt = nowTs,
      )
      if (idx >= 0) {
        list.mapIndexed { i, item -> if (i == idx) normalized else item }
      } else {
        list + normalized
      }
    }
  }

  private companion object {
    const val FILE_NAME = "guest_time_blocks.json"
    private val storesLock = Any()
    private val stores = mutableMapOf<String, SharedGuestBlockStore>()

    fun getStore(appContext: Context): SharedGuestBlockStore {
      val file = File(appContext.filesDir, FILE_NAME)
      val key = file.absolutePath
      synchronized(storesLock) {
        return stores.getOrPut(key) { SharedGuestBlockStore(file) }
      }
    }
  }
}
