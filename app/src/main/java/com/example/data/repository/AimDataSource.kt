package com.example.data.repository

import android.content.Context
import com.example.data.model.AimHorizon
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.data.model.TaskItem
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

interface AimDataSource {
  fun observeAims(): Flow<SyncedAimsSnapshot>

  suspend fun createAim(
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int? = null,
    status: AimStatus = AimStatus.ACTIVE,
    targetAtMillis: Long? = null,
    milestones: List<AimMilestoneItem> = emptyList(),
  ): Result<String>

  suspend fun updateAim(
    aimId: String,
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int? = null,
    status: AimStatus,
    targetAtMillis: Long?,
    existingCompletedAtMillis: Long?,
    milestones: List<AimMilestoneItem>,
  ): Result<Unit>

  suspend fun updateAimMilestones(aimId: String, milestones: List<AimMilestoneItem>): Result<Unit>

  suspend fun updateAimStatus(aimId: String, status: AimStatus): Result<Unit>

  suspend fun deleteAim(aimId: String): Result<Unit>

  suspend fun upsertAimFromSync(aim: AimItem, existsLocally: Boolean): Result<Unit>
}

class FirestoreAimDataSource(
  private val userId: String,
  private val repository: AimRepository,
) : AimDataSource {
  override fun observeAims(): Flow<SyncedAimsSnapshot> = repository.observeAims(userId)

  override suspend fun createAim(
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int?,
    status: AimStatus,
    targetAtMillis: Long?,
    milestones: List<AimMilestoneItem>,
  ): Result<String> = repository.createAim(
    userId = userId,
    title = title,
    description = description,
    category = category,
    horizon = horizon,
    horizonYears = horizonYears,
    status = status,
    targetAtMillis = targetAtMillis,
    milestones = milestones,
  )

  override suspend fun updateAim(
    aimId: String,
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int?,
    status: AimStatus,
    targetAtMillis: Long?,
    existingCompletedAtMillis: Long?,
    milestones: List<AimMilestoneItem>,
  ): Result<Unit> = repository.updateAim(
    userId = userId,
    aimId = aimId,
    title = title,
    description = description,
    category = category,
    horizon = horizon,
    horizonYears = horizonYears,
    status = status,
    targetAtMillis = targetAtMillis,
    existingCompletedAtMillis = existingCompletedAtMillis,
    milestones = milestones,
  )

  override suspend fun updateAimMilestones(
    aimId: String,
    milestones: List<AimMilestoneItem>,
  ): Result<Unit> = repository.updateAimMilestones(
    userId = userId,
    aimId = aimId,
    milestones = milestones,
  )

  override suspend fun updateAimStatus(aimId: String, status: AimStatus): Result<Unit> =
    repository.updateAimStatus(userId = userId, aimId = aimId, status = status)

  override suspend fun deleteAim(aimId: String): Result<Unit> =
    repository.deleteAim(userId = userId, aimId = aimId)

  override suspend fun upsertAimFromSync(aim: AimItem, existsLocally: Boolean): Result<Unit> =
    repository.upsertAimFromSync(userId = userId, aim = aim, existsLocally = existsLocally)
}

private class SharedGuestAimStore(private val storageFile: File) {
  val mutex = Mutex()
  val aimsState = MutableStateFlow<List<AimItem>>(emptyList())
  @Volatile private var loaded = false

  suspend fun ensureLoaded(): List<AimItem> {
    if (loaded) return aimsState.value
    return mutex.withLock {
      if (!loaded) {
        val initial = withContext(Dispatchers.IO) { readAimsSync() }
        aimsState.value = initial
        loaded = true
      }
      aimsState.value
    }
  }

  suspend fun readFresh(): List<AimItem> = mutex.withLock {
    val fresh = withContext(Dispatchers.IO) { readAimsSync() }
    aimsState.value = fresh
    loaded = true
    fresh
  }

  suspend fun clearAll() {
    mutex.withLock {
      withContext(Dispatchers.IO) {
        if (storageFile.exists()) storageFile.delete()
      }
      aimsState.value = emptyList()
      loaded = true
    }
  }

  suspend fun mutate(transform: (List<AimItem>) -> List<AimItem>) {
    mutex.withLock {
      if (!loaded) {
        aimsState.value = withContext(Dispatchers.IO) { readAimsSync() }
        loaded = true
      }
      val updated = transform(aimsState.value)
      withContext(Dispatchers.IO) { writeAimsSync(updated) }
      aimsState.value = updated
    }
  }

  private fun readAimsSync(): List<AimItem> {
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
          val milestonesJson = obj.optJSONArray("milestones")
          val milestones = if (milestonesJson != null) {
            buildList {
              for (j in 0 until milestonesJson.length()) {
                val mObj = milestonesJson.optJSONObject(j) ?: continue
                val mTitle = mObj.optString("title").trim().take(AimItem.MAX_MILESTONE_TITLE_LENGTH)
                if (mTitle.isNotEmpty()) {
                  val mNotes = mObj.optString("notes", "").trim().take(AimMilestoneItem.MAX_NOTES_LENGTH)
                  val mTargetDateKey = if (mObj.has("targetDateKey") && !mObj.isNull("targetDateKey")) {
                    mObj.optString("targetDateKey").trim().takeIf { Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(it) }
                  } else null
                  val mCompleted = mObj.optBoolean("completed", false)
                  val mCompletedAt = if (mCompleted && mObj.has("completedAtMillis") && !mObj.isNull("completedAtMillis")) {
                    mObj.optLong("completedAtMillis", -1L).takeIf { it >= 0L }
                  } else null
                  add(
                    AimMilestoneItem(
                      id = mObj.optString("id").ifBlank { UUID.randomUUID().toString().take(24) },
                      title = mTitle,
                      completed = mCompleted,
                      notes = mNotes,
                      targetDateKey = mTargetDateKey,
                      completedAtMillis = mCompletedAt,
                    ),
                  )
                }
              }
            }.take(AimItem.MAX_MILESTONES)
          } else {
            emptyList()
          }
          val explicitYears = if (obj.has("horizonYears") && !obj.isNull("horizonYears")) {
            obj.optInt("horizonYears", -1).takeIf { it > 0 }
          } else null
          val (parsedHorizon, parsedYears) = AimHorizon.parseHorizonAndYears(
            rawHorizon = obj.optString("horizon", AimHorizon.QUARTER.name),
            explicitHorizonYears = explicitYears,
          )
          add(
            AimItem(
              id = obj.optString("id"),
              userId = obj.optString("userId", GUEST_USER_ID),
              title = obj.optString("title"),
              description = obj.optString("description"),
              category = obj.optString("category", TaskItem.DEFAULT_CATEGORIES.first()),
              horizon = parsedHorizon.name,
              horizonYears = parsedYears,
              status = AimStatus.fromRaw(obj.optString("status", AimStatus.ACTIVE.name)).name,
              targetAtMillis = if (obj.has("targetAtMillis") && !obj.isNull("targetAtMillis")) {
                obj.optLong("targetAtMillis").takeIf { it >= 0L }
              } else null,
              milestones = milestones,
              completedAtMillis = if (obj.has("completedAtMillis") && !obj.isNull("completedAtMillis")) {
                obj.optLong("completedAtMillis").takeIf { it >= 0L }
              } else null,
              createdAt = createdMillis?.let { Timestamp(Date(it)) },
              updatedAt = updatedMillis?.let { Timestamp(Date(it)) },
            ),
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun writeAimsSync(aims: List<AimItem>) {
    val array = JSONArray()
    aims.forEach { aim ->
      val obj = JSONObject().apply {
        put("id", aim.id)
        put("userId", aim.userId)
        put("title", aim.title)
        put("description", aim.description)
        put("category", aim.category)
        put("horizon", aim.horizonTier.name)
        aim.customHorizonYears?.let { put("horizonYears", it) }
        put("status", aim.statusTier.name)
        if (aim.targetAtMillis != null) put("targetAtMillis", aim.targetAtMillis)
        if (aim.completedAtMillis != null) put("completedAtMillis", aim.completedAtMillis)
        if (aim.milestones.isNotEmpty()) {
          val mArray = JSONArray()
          aim.milestones.forEach { milestone ->
            mArray.put(
              JSONObject().apply {
                put("id", milestone.id)
                put("title", milestone.title)
                put("completed", milestone.completed)
                if (milestone.notes.isNotBlank()) put("notes", milestone.notes.trim().take(AimMilestoneItem.MAX_NOTES_LENGTH))
                milestone.targetDateKey?.trim()?.takeIf { it.isNotEmpty() }?.let { put("targetDateKey", it) }
                milestone.completedAtMillis?.takeIf { it >= 0L }?.let { put("completedAtMillis", it) }
              },
            )
          }
          put("milestones", mArray)
        }
        aim.createdAt?.toDate()?.time?.let { put("createdAtMillis", it) }
        aim.updatedAt?.toDate()?.time?.let { put("updatedAtMillis", it) }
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

class GuestAimLocalDataSource(context: Context) : AimDataSource {
  private val store = getStore(context.applicationContext)

  override fun observeAims(): Flow<SyncedAimsSnapshot> = kotlinx.coroutines.flow.flow {
    store.ensureLoaded()
    store.aimsState.collect { aims ->
      emit(
        SyncedAimsSnapshot(
          aims = aims,
          hasPendingWrites = false,
          isFromCache = true,
        ),
      )
    }
  }

  suspend fun getAllAims(): List<AimItem> = store.readFresh()

  suspend fun clearAllAims() = store.clearAll()

  private fun sanitizeMilestones(milestones: List<AimMilestoneItem>): List<AimMilestoneItem> {
    val seen = HashSet<String>()
    val dateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    return milestones.mapNotNull { item ->
      val cleanTitle = item.title.trim().take(AimItem.MAX_MILESTONE_TITLE_LENGTH)
      if (cleanTitle.isEmpty()) return@mapNotNull null
      val cleanId = item.id.trim().take(AimMilestoneItem.MAX_ID_LENGTH).ifEmpty {
        UUID.randomUUID().toString().take(24)
      }
      if (!seen.add(cleanId)) return@mapNotNull null
      val cleanNotes = item.notes.trim().take(AimMilestoneItem.MAX_NOTES_LENGTH)
      val cleanTargetDateKey = item.targetDateKey?.trim()?.takeIf { dateRegex.matches(it) }
      val safeCompletedAt = if (item.completed) item.completedAtMillis?.takeIf { it >= 0L } else null
      AimMilestoneItem(
        id = cleanId,
        title = cleanTitle,
        completed = item.completed,
        notes = cleanNotes,
        targetDateKey = cleanTargetDateKey,
        completedAtMillis = safeCompletedAt,
      )
    }.take(AimItem.MAX_MILESTONES)
  }

  override suspend fun createAim(
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int?,
    status: AimStatus,
    targetAtMillis: Long?,
    milestones: List<AimMilestoneItem>,
  ): Result<String> = runCatching {
    val cleanTitle = title.trim()
    val cleanDescription = description.trim().take(AimItem.MAX_DESCRIPTION_LENGTH)
    val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val cleanMilestones = sanitizeMilestones(milestones)
    val safeHorizonYears = AimItem.normalizeHorizonYears(horizon, horizonYears)
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= AimItem.MAX_TITLE_LENGTH) {
      "Title must be between 1 and ${AimItem.MAX_TITLE_LENGTH} characters."
    }
    require(cleanCategory.length <= AimItem.MAX_CATEGORY_LENGTH) {
      "Category must be ${AimItem.MAX_CATEGORY_LENGTH} characters or fewer."
    }

    val now = Timestamp(Date())
    val newId = "guest_aim_${UUID.randomUUID()}"
    val newAim = AimItem(
      id = newId,
      userId = SharedGuestAimStore.GUEST_USER_ID,
      title = cleanTitle,
      description = cleanDescription,
      category = cleanCategory,
      horizon = horizon.name,
      horizonYears = safeHorizonYears,
      status = status.name,
      targetAtMillis = targetAtMillis?.takeIf { it >= 0L },
      milestones = cleanMilestones,
      completedAtMillis = if (status == AimStatus.COMPLETED) System.currentTimeMillis() else null,
      createdAt = now,
      updatedAt = now,
    )
    store.mutate { it + newAim }
    newId
  }

  override suspend fun updateAim(
    aimId: String,
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int?,
    status: AimStatus,
    targetAtMillis: Long?,
    existingCompletedAtMillis: Long?,
    milestones: List<AimMilestoneItem>,
  ): Result<Unit> = runCatching {
    val cleanTitle = title.trim()
    val cleanDescription = description.trim().take(AimItem.MAX_DESCRIPTION_LENGTH)
    val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val cleanMilestones = sanitizeMilestones(milestones)
    val safeHorizonYears = AimItem.normalizeHorizonYears(horizon, horizonYears)
    require(aimId.isNotBlank()) { "Aim ID must not be blank." }
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= AimItem.MAX_TITLE_LENGTH) {
      "Title must be between 1 and ${AimItem.MAX_TITLE_LENGTH} characters."
    }
    require(cleanCategory.length <= AimItem.MAX_CATEGORY_LENGTH) {
      "Category must be ${AimItem.MAX_CATEGORY_LENGTH} characters or fewer."
    }

    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == aimId) {
          existing.copy(
            title = cleanTitle,
            description = cleanDescription,
            category = cleanCategory,
            horizon = horizon.name,
            horizonYears = safeHorizonYears,
            status = status.name,
            targetAtMillis = targetAtMillis?.takeIf { it >= 0L },
            milestones = cleanMilestones,
            completedAtMillis = if (status == AimStatus.COMPLETED) {
              existingCompletedAtMillis ?: System.currentTimeMillis()
            } else null,
            updatedAt = now,
          )
        } else {
          existing
        }
      }
    }
  }

  override suspend fun updateAimMilestones(
    aimId: String,
    milestones: List<AimMilestoneItem>,
  ): Result<Unit> = runCatching {
    val cleanMilestones = sanitizeMilestones(milestones)
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == aimId) {
          existing.copy(milestones = cleanMilestones, updatedAt = now)
        } else {
          existing
        }
      }
    }
  }

  override suspend fun updateAimStatus(aimId: String, status: AimStatus): Result<Unit> = runCatching {
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == aimId) {
          existing.copy(
            status = status.name,
            completedAtMillis = if (status == AimStatus.COMPLETED) {
              existing.completedAtMillis ?: System.currentTimeMillis()
            } else null,
            updatedAt = now,
          )
        } else {
          existing
        }
      }
    }
  }

  override suspend fun deleteAim(aimId: String): Result<Unit> = runCatching {
    store.mutate { list -> list.filterNot { it.id == aimId } }
  }

  override suspend fun upsertAimFromSync(aim: AimItem, existsLocally: Boolean): Result<Unit> = runCatching {
    val cleanId = aim.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "guest_aim_${UUID.randomUUID()}" }
    val cleanTitle = aim.title.trim().take(AimItem.MAX_TITLE_LENGTH).ifBlank { "Untitled aim" }
    val cleanDescription = aim.description.trim().take(AimItem.MAX_DESCRIPTION_LENGTH)
    val cleanCategory = aim.category.trim().take(AimItem.MAX_CATEGORY_LENGTH)
      .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val cleanStatus = aim.statusTier
    val nowTs = aim.updatedAt ?: Timestamp(Date())

    store.mutate { list ->
      val idx = list.indexOfFirst { it.id == cleanId }
      val normalized = AimItem(
        id = cleanId,
        userId = SharedGuestAimStore.GUEST_USER_ID,
        title = cleanTitle,
        description = cleanDescription,
        category = cleanCategory,
        horizon = aim.horizonTier.name,
        horizonYears = aim.customHorizonYears,
        status = cleanStatus.name,
        targetAtMillis = aim.targetAtMillis?.takeIf { it >= 0L },
        milestones = sanitizeMilestones(aim.milestones),
        completedAtMillis = if (cleanStatus == AimStatus.COMPLETED) {
          aim.completedAtMillis?.takeIf { it >= 0L } ?: System.currentTimeMillis()
        } else null,
        createdAt = if (idx >= 0) list[idx].createdAt ?: aim.createdAt ?: nowTs else aim.createdAt ?: nowTs,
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
    const val FILE_NAME = "guest_aims.json"
    private val storesLock = Any()
    private val stores = mutableMapOf<String, SharedGuestAimStore>()

    fun getStore(appContext: Context): SharedGuestAimStore {
      val file = File(appContext.filesDir, FILE_NAME)
      val key = file.absolutePath
      synchronized(storesLock) {
        return stores.getOrPut(key) { SharedGuestAimStore(file) }
      }
    }
  }
}
