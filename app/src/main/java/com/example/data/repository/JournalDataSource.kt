package com.example.data.repository

import android.content.Context
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

interface JournalDataSource {
  fun observeJournalEntries(): Flow<SyncedJournalSnapshot>

  suspend fun createJournalEntry(
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String? = null,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String? = null,
    milestoneId: String? = null,
    taskId: String? = null,
    subtaskId: String? = null,
    progressPercent: Int? = null,
  ): Result<String>

  suspend fun updateJournalEntry(
    entryId: String,
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String? = null,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String? = null,
    milestoneId: String? = null,
    taskId: String? = null,
    subtaskId: String? = null,
    progressPercent: Int? = null,
  ): Result<Unit>

  suspend fun togglePinned(entryId: String, pinned: Boolean): Result<Unit>

  suspend fun deleteJournalEntry(entryId: String): Result<Unit>

  suspend fun upsertJournalEntryFromSync(entry: JournalEntryItem, existsLocally: Boolean): Result<Unit>
}

class FirestoreJournalDataSource(
  private val userId: String,
  private val repository: JournalRepository,
) : JournalDataSource {
  override fun observeJournalEntries(): Flow<SyncedJournalSnapshot> =
    repository.observeJournalEntries(userId)

  override suspend fun createJournalEntry(
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String?,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String?,
    milestoneId: String?,
    taskId: String?,
    subtaskId: String?,
    progressPercent: Int?,
  ): Result<String> = repository.createJournalEntry(
    userId = userId,
    dayKey = dayKey,
    title = title,
    content = content,
    mood = mood,
    customMood = customMood,
    energyLevel = energyLevel,
    gratitude = gratitude,
    promptQuestion = promptQuestion,
    promptAnswer = promptAnswer,
    tags = tags,
    pinned = pinned,
    aimId = aimId,
    milestoneId = milestoneId,
    taskId = taskId,
    subtaskId = subtaskId,
    progressPercent = progressPercent,
  )

  override suspend fun updateJournalEntry(
    entryId: String,
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String?,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String?,
    milestoneId: String?,
    taskId: String?,
    subtaskId: String?,
    progressPercent: Int?,
  ): Result<Unit> = repository.updateJournalEntry(
    userId = userId,
    entryId = entryId,
    dayKey = dayKey,
    title = title,
    content = content,
    mood = mood,
    customMood = customMood,
    energyLevel = energyLevel,
    gratitude = gratitude,
    promptQuestion = promptQuestion,
    promptAnswer = promptAnswer,
    tags = tags,
    pinned = pinned,
    aimId = aimId,
    milestoneId = milestoneId,
    taskId = taskId,
    subtaskId = subtaskId,
    progressPercent = progressPercent,
  )

  override suspend fun togglePinned(entryId: String, pinned: Boolean): Result<Unit> =
    repository.togglePinned(userId = userId, entryId = entryId, pinned = pinned)

  override suspend fun deleteJournalEntry(entryId: String): Result<Unit> =
    repository.deleteJournalEntry(userId = userId, entryId = entryId)

  override suspend fun upsertJournalEntryFromSync(
    entry: JournalEntryItem,
    existsLocally: Boolean,
  ): Result<Unit> =
    repository.upsertJournalEntryFromSync(userId = userId, entry = entry, existsLocally = existsLocally)
}

private class SharedGuestJournalStore(private val storageFile: File) {
  val mutex = Mutex()
  val entriesState = MutableStateFlow<List<JournalEntryItem>>(emptyList())
  @Volatile private var loaded = false

  suspend fun ensureLoaded(): List<JournalEntryItem> {
    if (loaded) return entriesState.value
    return mutex.withLock {
      if (!loaded) {
        entriesState.value = withContext(Dispatchers.IO) { readEntriesSync() }
        loaded = true
      }
      entriesState.value
    }
  }

  suspend fun readFresh(): List<JournalEntryItem> = mutex.withLock {
    val fresh = withContext(Dispatchers.IO) { readEntriesSync() }
    entriesState.value = fresh
    loaded = true
    fresh
  }

  suspend fun clearAll() {
    mutex.withLock {
      withContext(Dispatchers.IO) {
        if (storageFile.exists()) storageFile.delete()
      }
      entriesState.value = emptyList()
      loaded = true
    }
  }

  suspend fun mutate(transform: (List<JournalEntryItem>) -> List<JournalEntryItem>) {
    mutex.withLock {
      if (!loaded) {
        entriesState.value = withContext(Dispatchers.IO) { readEntriesSync() }
        loaded = true
      }
      val updated = transform(entriesState.value)
      withContext(Dispatchers.IO) { writeEntriesSync(updated) }
      entriesState.value = updated
    }
  }

  private fun readEntriesSync(): List<JournalEntryItem> {
    if (!storageFile.exists()) return emptyList()
    return try {
      val raw = storageFile.readText()
      if (raw.isBlank()) return emptyList()
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val tagsArray = obj.optJSONArray("tags")
          val tags = buildList {
            if (tagsArray != null) {
              for (t in 0 until tagsArray.length()) {
                val tag = tagsArray.optString(t).trim()
                if (tag.isNotEmpty()) add(tag)
              }
            }
          }
          val createdMillis = if (obj.has("createdAtMillis") && !obj.isNull("createdAtMillis")) {
            obj.optLong("createdAtMillis")
          } else null
          val updatedMillis = if (obj.has("updatedAtMillis") && !obj.isNull("updatedAtMillis")) {
            obj.optLong("updatedAtMillis")
          } else null
          add(
            JournalEntryItem(
              id = obj.optString("id"),
              userId = obj.optString("userId", GUEST_USER_ID),
              dayKey = obj.optString("dayKey"),
              title = obj.optString("title"),
              content = obj.optString("content"),
              mood = obj.optString("mood", JournalMood.CALM.name),
              customMood = if (obj.has("customMood") && !obj.isNull("customMood")) {
                JournalMood.normalizeCustomLabel(obj.optString("customMood"))
              } else null,
              energyLevel = obj.optInt("energyLevel", 3).coerceIn(1, 5),
              gratitude = obj.optString("gratitude"),
              promptQuestion = obj.optString("promptQuestion"),
              promptAnswer = obj.optString("promptAnswer"),
              tags = tags,
              pinned = obj.optBoolean("pinned", false),
              aimId = obj.optString("aimId", "").trim().takeIf { it.isNotEmpty() }?.take(128),
              milestoneId = obj.optString("milestoneId", "").trim().takeIf { it.isNotEmpty() }?.take(128),
              taskId = obj.optString("taskId", "").trim().takeIf { it.isNotEmpty() }?.take(128),
              subtaskId = obj.optString("subtaskId", "").trim().takeIf { it.isNotEmpty() }?.take(64),
              progressPercent = if (obj.has("progressPercent") && !obj.isNull("progressPercent")) {
                obj.optInt("progressPercent", -1).takeIf { it in 0..100 }
              } else null,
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

  private fun writeEntriesSync(entries: List<JournalEntryItem>) {
    val array = JSONArray()
    entries.forEach { entry ->
      val obj = JSONObject().apply {
        put("id", entry.id)
        put("userId", entry.userId)
        put("dayKey", entry.dayKey)
        put("title", entry.title)
        put("content", entry.content)
        put("mood", entry.mood)
        if (!entry.customMood.isNullOrBlank()) put("customMood", entry.customMood)
        put("energyLevel", entry.energyLevel)
        put("gratitude", entry.gratitude)
        put("promptQuestion", entry.promptQuestion)
        put("promptAnswer", entry.promptAnswer)
        put("tags", JSONArray(entry.tags))
        put("pinned", entry.pinned)
        entry.aimId?.takeIf { it.isNotBlank() }?.let { put("aimId", it) }
        entry.milestoneId?.takeIf { it.isNotBlank() }?.let { put("milestoneId", it) }
        entry.taskId?.takeIf { it.isNotBlank() }?.let { put("taskId", it) }
        entry.subtaskId?.takeIf { it.isNotBlank() }?.let { put("subtaskId", it) }
        entry.progressPercent?.let { put("progressPercent", it.coerceIn(0, 100)) }
        entry.createdAt?.toDate()?.time?.let { put("createdAtMillis", it) }
        entry.updatedAt?.toDate()?.time?.let { put("updatedAtMillis", it) }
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

class GuestJournalLocalDataSource(context: Context) : JournalDataSource {
  private val store = getStore(context.applicationContext)

  override fun observeJournalEntries(): Flow<SyncedJournalSnapshot> = kotlinx.coroutines.flow.flow {
    store.ensureLoaded()
    store.entriesState.collect { entries ->
      emit(
        SyncedJournalSnapshot(
          entries = entries,
          hasPendingWrites = false,
          isFromCache = true,
        )
      )
    }
  }

  suspend fun getAllEntries(): List<JournalEntryItem> = store.readFresh()

  suspend fun clearAllEntries() = store.clearAll()

  suspend fun relinkEntries(updates: List<ReparentJournalPatch>): Result<Unit> = runCatching {
    if (updates.isEmpty()) return@runCatching
    val patchMap = updates.associateBy { it.entryId }
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        val patch = patchMap[existing.id] ?: return@map existing
        val cleanAimId = patch.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
        val cleanMsId = if (cleanAimId != null) patch.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(128) else null
        existing.copy(aimId = cleanAimId, milestoneId = cleanMsId, updatedAt = now)
      }
    }
  }

  override suspend fun createJournalEntry(
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String?,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String?,
    milestoneId: String?,
    taskId: String?,
    subtaskId: String?,
    progressPercent: Int?,
  ): Result<String> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= JournalEntryItem.MAX_TITLE_LENGTH) {
      "Headline must be between 1 and ${JournalEntryItem.MAX_TITLE_LENGTH} characters."
    }
    val now = Timestamp(Date())
    val newId = "guest_jrn_${UUID.randomUUID()}"
    val cleanCustomMood = if (mood == JournalMood.OTHER) JournalMood.normalizeCustomLabel(customMood) else null
    val cleanTags = tags.asSequence()
      .map { it.trim().take(JournalEntryItem.MAX_TAG_LENGTH) }
      .filter { it.isNotEmpty() }
      .distinct()
      .take(JournalEntryItem.MAX_TAGS)
      .toList()
    val item = JournalEntryItem(
      id = newId,
      userId = SharedGuestJournalStore.GUEST_USER_ID,
      dayKey = dayKey.trim(),
      title = cleanTitle,
      content = content.trim().take(JournalEntryItem.MAX_CONTENT_LENGTH),
      mood = mood.name,
      customMood = cleanCustomMood,
      energyLevel = energyLevel.coerceIn(1, 5),
      gratitude = gratitude.trim().take(JournalEntryItem.MAX_GRATITUDE_LENGTH),
      promptQuestion = promptQuestion.trim().take(JournalEntryItem.MAX_PROMPT_QUESTION_LENGTH),
      promptAnswer = promptAnswer.trim().take(JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH),
      tags = cleanTags,
      pinned = pinned,
      aimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
      milestoneId = milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
      taskId = taskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
      subtaskId = if (!taskId.isNullOrBlank()) subtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64) else null,
      progressPercent = progressPercent?.coerceIn(0, 100),
      createdAt = now,
      updatedAt = now,
    )
    store.mutate { it + item }
    newId
  }

  override suspend fun updateJournalEntry(
    entryId: String,
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String?,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String?,
    milestoneId: String?,
    taskId: String?,
    subtaskId: String?,
    progressPercent: Int?,
  ): Result<Unit> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= JournalEntryItem.MAX_TITLE_LENGTH) {
      "Headline must be between 1 and ${JournalEntryItem.MAX_TITLE_LENGTH} characters."
    }
    val now = Timestamp(Date())
    val cleanCustomMood = if (mood == JournalMood.OTHER) JournalMood.normalizeCustomLabel(customMood) else null
    val cleanTags = tags.asSequence()
      .map { it.trim().take(JournalEntryItem.MAX_TAG_LENGTH) }
      .filter { it.isNotEmpty() }
      .distinct()
      .take(JournalEntryItem.MAX_TAGS)
      .toList()
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == entryId) {
          existing.copy(
            dayKey = dayKey.trim(),
            title = cleanTitle,
            content = content.trim().take(JournalEntryItem.MAX_CONTENT_LENGTH),
            mood = mood.name,
            customMood = cleanCustomMood,
            energyLevel = energyLevel.coerceIn(1, 5),
            gratitude = gratitude.trim().take(JournalEntryItem.MAX_GRATITUDE_LENGTH),
            promptQuestion = promptQuestion.trim().take(JournalEntryItem.MAX_PROMPT_QUESTION_LENGTH),
            promptAnswer = promptAnswer.trim().take(JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH),
            tags = cleanTags,
            pinned = pinned,
            aimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
            milestoneId = milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
            taskId = taskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
            subtaskId = if (!taskId.isNullOrBlank()) subtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64) else null,
            progressPercent = progressPercent?.coerceIn(0, 100),
            updatedAt = now,
          )
        } else existing
      }
    }
  }

  override suspend fun togglePinned(entryId: String, pinned: Boolean): Result<Unit> = runCatching {
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == entryId) existing.copy(pinned = pinned, updatedAt = now)
        else existing
      }
    }
  }

  override suspend fun deleteJournalEntry(entryId: String): Result<Unit> = runCatching {
    store.mutate { list -> list.filterNot { it.id == entryId } }
  }

  override suspend fun upsertJournalEntryFromSync(
    entry: JournalEntryItem,
    existsLocally: Boolean,
  ): Result<Unit> = runCatching {
    val cleanId = entry.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "guest_jrn_${UUID.randomUUID()}" }
    val cleanDayKey = entry.dayKey.trim().takeIf { Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(it) }
      ?: com.example.data.model.TimeBlockFormatters.dayKeyForMillis()
    val cleanTitle = entry.title.trim().take(JournalEntryItem.MAX_TITLE_LENGTH).ifBlank { "Daily Reflection" }
    val cleanTags = entry.tags.asSequence()
      .map { it.trim().take(JournalEntryItem.MAX_TAG_LENGTH) }
      .filter { it.isNotEmpty() }
      .distinct()
      .take(JournalEntryItem.MAX_TAGS)
      .toList()
    val nowTs = entry.updatedAt ?: Timestamp(Date())
    store.mutate { list ->
      val idx = list.indexOfFirst { it.id == cleanId }
      val normalized = JournalEntryItem(
        id = cleanId,
        userId = SharedGuestJournalStore.GUEST_USER_ID,
        dayKey = cleanDayKey,
        title = cleanTitle,
        content = entry.content.trim().take(JournalEntryItem.MAX_CONTENT_LENGTH),
        mood = entry.moodTier.name,
        customMood = if (entry.moodTier == JournalMood.OTHER) JournalMood.normalizeCustomLabel(entry.customMood) else null,
        energyLevel = entry.energyLevel.coerceIn(1, 5),
        gratitude = entry.gratitude.trim().take(JournalEntryItem.MAX_GRATITUDE_LENGTH),
        promptQuestion = entry.promptQuestion.trim().take(JournalEntryItem.MAX_PROMPT_QUESTION_LENGTH),
        promptAnswer = entry.promptAnswer.trim().take(JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH),
        tags = cleanTags,
        pinned = entry.pinned,
        aimId = entry.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        milestoneId = entry.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        taskId = entry.taskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        subtaskId = if (!entry.taskId.isNullOrBlank()) entry.subtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64) else null,
        progressPercent = entry.progressPercent?.coerceIn(0, 100),
        createdAt = if (idx >= 0) list[idx].createdAt ?: entry.createdAt ?: nowTs else entry.createdAt ?: nowTs,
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
    const val FILE_NAME = "guest_journal_entries.json"
    private val storesLock = Any()
    private val stores = mutableMapOf<String, SharedGuestJournalStore>()

    fun getStore(appContext: Context): SharedGuestJournalStore {
      val file = File(appContext.filesDir, FILE_NAME)
      val key = file.absolutePath
      synchronized(storesLock) {
        return stores.getOrPut(key) { SharedGuestJournalStore(file) }
      }
    }
  }
}
