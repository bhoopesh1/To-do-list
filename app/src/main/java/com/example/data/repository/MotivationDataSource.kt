package com.example.data.repository

import android.content.Context
import com.example.data.model.MotivationItem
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

interface MotivationDataSource {
  fun observeMotivations(): Flow<SyncedMotivationsSnapshot>

  suspend fun createMotivation(
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ): Result<String>

  suspend fun updateMotivation(
    motivationId: String,
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ): Result<Unit>

  suspend fun deleteMotivation(motivationId: String): Result<Unit>

  suspend fun upsertMotivationFromSync(item: MotivationItem, existsLocally: Boolean): Result<Unit>
}

class FirestoreMotivationDataSource(
  private val userId: String,
  private val repository: MotivationRepository,
) : MotivationDataSource {
  override fun observeMotivations(): Flow<SyncedMotivationsSnapshot> =
    repository.observeMotivations(userId)

  override suspend fun createMotivation(
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ): Result<String> = repository.createMotivation(
    userId = userId,
    title = title,
    body = body,
    imageDataUrl = imageDataUrl,
    imageUrl = imageUrl,
    slotOrder = slotOrder,
  )

  override suspend fun updateMotivation(
    motivationId: String,
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ): Result<Unit> = repository.updateMotivation(
    userId = userId,
    motivationId = motivationId,
    title = title,
    body = body,
    imageDataUrl = imageDataUrl,
    imageUrl = imageUrl,
    slotOrder = slotOrder,
  )

  override suspend fun deleteMotivation(motivationId: String): Result<Unit> =
    repository.deleteMotivation(userId, motivationId)

  override suspend fun upsertMotivationFromSync(item: MotivationItem, existsLocally: Boolean): Result<Unit> =
    repository.upsertMotivationFromSync(userId, item, existsLocally)
}

private class SharedGuestMotivationStore(private val file: File) {
  private val mutex = Mutex()
  private val state = MutableStateFlow(
    SyncedMotivationsSnapshot(
      items = loadFromDisk(),
      hasPendingWrites = false,
      isFromCache = false,
    ),
  )

  fun observe(): Flow<SyncedMotivationsSnapshot> = state

  suspend fun readAll(): List<MotivationItem> = mutex.withLock {
    loadFromDisk().also { fresh ->
      state.value = SyncedMotivationsSnapshot(items = fresh, hasPendingWrites = false, isFromCache = false)
    }
  }

  suspend fun clearAll() = mutex.withLock {
    withContext(Dispatchers.IO) { if (file.exists()) file.delete() }
    state.value = SyncedMotivationsSnapshot(items = emptyList(), hasPendingWrites = false, isFromCache = false)
  }

  suspend fun mutate(transform: (List<MotivationItem>) -> List<MotivationItem>) {
    mutex.withLock {
      val updated = MotivationItem.capAndSort(transform(state.value.items))
      state.value = SyncedMotivationsSnapshot(
        items = updated,
        hasPendingWrites = false,
        isFromCache = false,
      )
      withContext(Dispatchers.IO) { saveToDisk(updated) }
    }
  }

  private fun loadFromDisk(): List<MotivationItem> = runCatching {
    if (!file.exists()) return emptyList()
    val raw = file.readText()
    if (raw.isBlank()) return emptyList()
    val arr = JSONArray(raw)
    val result = mutableListOf<MotivationItem>()
    for (i in 0 until arr.length()) {
      val obj = arr.optJSONObject(i) ?: continue
      val id = obj.optString("id").trim()
      val title = obj.optString("title").trim()
      if (id.isEmpty() || title.isEmpty()) continue
      val createdMs = obj.optLong("createdAtMillis", System.currentTimeMillis())
      val updatedMs = obj.optLong("updatedAtMillis", createdMs)
      result += MotivationItem(
        id = id,
        userId = GUEST_USER_ID,
        title = title.take(MotivationItem.MAX_TITLE_LENGTH),
        body = obj.optString("body").take(MotivationItem.MAX_BODY_LENGTH),
        imageDataUrl = MotivationItem.sanitizeImageDataUrl(obj.optString("imageDataUrl").takeIf { it.isNotBlank() }),
        imageUrl = MotivationItem.sanitizeImageUrl(obj.optString("imageUrl").takeIf { it.isNotBlank() }),
        slotOrder = obj.optInt("slotOrder", i % MotivationItem.MAX_ITEMS).coerceIn(0, MotivationItem.MAX_ITEMS - 1),
        createdAt = Timestamp(Date(createdMs)),
        updatedAt = Timestamp(Date(updatedMs)),
      )
    }
    MotivationItem.capAndSort(result)
  }.getOrDefault(emptyList())

  private fun saveToDisk(items: List<MotivationItem>) {
    val arr = JSONArray()
    items.forEach { item ->
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("title", item.title)
          put("body", item.body)
          item.imageDataUrl?.let { put("imageDataUrl", it) }
          item.imageUrl?.let { put("imageUrl", it) }
          put("slotOrder", item.slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1))
          put("createdAtMillis", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
          put("updatedAtMillis", item.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
        },
      )
    }
    val parent = file.parentFile
    if (parent != null && !parent.exists()) parent.mkdirs()
    val tmp = File(file.parentFile, "${file.name}.tmp")
    tmp.writeText(arr.toString())
    if (!tmp.renameTo(file)) {
      file.writeText(arr.toString())
      tmp.delete()
    }
  }

  companion object {
    const val GUEST_USER_ID = "guest"
  }
}

class GuestMotivationLocalDataSource(context: Context) : MotivationDataSource {
  private val store = getStore(context.applicationContext)

  override fun observeMotivations(): Flow<SyncedMotivationsSnapshot> = store.observe()

  suspend fun getAllMotivations(): List<MotivationItem> = store.readAll()

  suspend fun clearAllMotivations() = store.clearAll()

  override suspend fun createMotivation(
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ): Result<String> = runCatching {
    val cleanTitle = title.trim().take(MotivationItem.MAX_TITLE_LENGTH)
    require(cleanTitle.isNotEmpty()) { "Title is required." }
    val cleanDataUrl = MotivationItem.sanitizeImageDataUrl(imageDataUrl)
    val cleanImageUrl = if (cleanDataUrl == null) MotivationItem.sanitizeImageUrl(imageUrl) else null
    val id = "guest_mot_${UUID.randomUUID()}"
    val now = Timestamp(Date())
    val item = MotivationItem(
      id = id,
      userId = SharedGuestMotivationStore.GUEST_USER_ID,
      title = cleanTitle,
      body = body.trim().take(MotivationItem.MAX_BODY_LENGTH),
      imageDataUrl = cleanDataUrl,
      imageUrl = cleanImageUrl,
      slotOrder = slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1),
      createdAt = now,
      updatedAt = now,
    )
    store.mutate { it + item }
    id
  }

  override suspend fun updateMotivation(
    motivationId: String,
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ): Result<Unit> = runCatching {
    val cleanTitle = title.trim().take(MotivationItem.MAX_TITLE_LENGTH)
    require(cleanTitle.isNotEmpty()) { "Title is required." }
    val cleanDataUrl = MotivationItem.sanitizeImageDataUrl(imageDataUrl)
    val cleanImageUrl = if (cleanDataUrl == null) MotivationItem.sanitizeImageUrl(imageUrl) else null
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == motivationId) {
          existing.copy(
            title = cleanTitle,
            body = body.trim().take(MotivationItem.MAX_BODY_LENGTH),
            imageDataUrl = cleanDataUrl,
            imageUrl = cleanImageUrl,
            slotOrder = slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1),
            updatedAt = now,
          )
        } else existing
      }
    }
  }

  override suspend fun deleteMotivation(motivationId: String): Result<Unit> = runCatching {
    store.mutate { list -> list.filterNot { it.id == motivationId } }
  }

  override suspend fun upsertMotivationFromSync(item: MotivationItem, existsLocally: Boolean): Result<Unit> = runCatching {
    val safeId = item.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "guest_mot_${UUID.randomUUID()}" }
    val safeTitle = item.title.trim().take(MotivationItem.MAX_TITLE_LENGTH).ifBlank { "Why I Start" }
    val safeDataUrl = MotivationItem.sanitizeImageDataUrl(item.imageDataUrl)
    val safeImageUrl = if (safeDataUrl == null) MotivationItem.sanitizeImageUrl(item.imageUrl) else null
    val nowTs = item.updatedAt ?: Timestamp(Date())
    store.mutate { list ->
      val idx = list.indexOfFirst { it.id == safeId }
      val normalized = MotivationItem(
        id = safeId,
        userId = SharedGuestMotivationStore.GUEST_USER_ID,
        title = safeTitle,
        body = item.body.trim().take(MotivationItem.MAX_BODY_LENGTH),
        imageDataUrl = safeDataUrl,
        imageUrl = safeImageUrl,
        slotOrder = item.slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1),
        createdAt = if (idx >= 0) list[idx].createdAt ?: item.createdAt ?: nowTs else item.createdAt ?: nowTs,
        updatedAt = nowTs,
      )
      if (idx >= 0) {
        list.mapIndexed { i, cur -> if (i == idx) normalized else cur }
      } else {
        list + normalized
      }
    }
  }

  private companion object {
    const val FILE_NAME = "guest_motivations.json"
    private val storesLock = Any()
    private val stores = mutableMapOf<String, SharedGuestMotivationStore>()

    fun getStore(appContext: Context): SharedGuestMotivationStore {
      val file = File(appContext.filesDir, FILE_NAME)
      val key = file.absolutePath
      synchronized(storesLock) {
        return stores.getOrPut(key) { SharedGuestMotivationStore(file) }
      }
    }
  }
}
