package com.example.data.repository

import android.content.Context
import com.example.data.model.JournalMood
import com.example.data.model.SubtaskChildItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.WeeklyArchivedTask
import com.example.data.model.WeeklyDailyNoteEntry
import com.example.data.model.WeeklyDailySummary
import com.example.data.model.WeeklyProgressSnapshot
import com.example.data.model.WeeklyReflectionSummary
import com.example.data.model.WeeklySnapshotStats
import com.example.data.model.WeeklyTimeBlockSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

interface WeeklySnapshotDataSource {
  fun observeSnapshots(): Flow<SyncedWeeklySnapshotsState>
  suspend fun upsertSnapshot(snapshot: WeeklyProgressSnapshot): Result<Unit>
  suspend fun deleteSnapshot(snapshotId: String): Result<Unit>
}

class FirestoreWeeklySnapshotDataSource(
  private val userId: String,
  private val repository: WeeklySnapshotRepository,
) : WeeklySnapshotDataSource {
  override fun observeSnapshots(): Flow<SyncedWeeklySnapshotsState> =
    repository.observeSnapshots(userId)

  override suspend fun upsertSnapshot(snapshot: WeeklyProgressSnapshot): Result<Unit> =
    repository.upsertSnapshot(userId, snapshot)

  override suspend fun deleteSnapshot(snapshotId: String): Result<Unit> =
    repository.deleteSnapshot(userId, snapshotId)
}

private class SharedGuestWeeklySnapshotStore(private val storageFile: File) {
  val mutex = Mutex()
  val state = MutableStateFlow<List<WeeklyProgressSnapshot>>(emptyList())
  @Volatile private var loaded = false

  suspend fun ensureLoaded(): List<WeeklyProgressSnapshot> {
    if (loaded) return state.value
    return mutex.withLock {
      if (!loaded) {
        state.value = withContext(Dispatchers.IO) { readSync() }
        loaded = true
      }
      state.value
    }
  }

  suspend fun clearAll() {
    mutex.withLock {
      withContext(Dispatchers.IO) { if (storageFile.exists()) storageFile.delete() }
      state.value = emptyList()
      loaded = true
    }
  }

  suspend fun mutate(transform: (List<WeeklyProgressSnapshot>) -> List<WeeklyProgressSnapshot>) {
    mutex.withLock {
      if (!loaded) {
        state.value = withContext(Dispatchers.IO) { readSync() }
        loaded = true
      }
      val next = transform(state.value)
        .sortedByDescending { it.weekEndKey }
        .take(WeeklyProgressSnapshot.MAX_SNAPSHOTS_OBSERVED)
      withContext(Dispatchers.IO) { writeSync(next) }
      state.value = next
    }
  }

  private fun readSync(): List<WeeklyProgressSnapshot> {
    if (!storageFile.exists()) return emptyList()
    return try {
      val raw = storageFile.readText()
      if (raw.isBlank()) return emptyList()
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          add(jsonToSnapshot(obj))
        }
      }.sortedByDescending { it.weekEndKey }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun writeSync(items: List<WeeklyProgressSnapshot>) {
    val arr = JSONArray()
    items.forEach { arr.put(snapshotToJson(it)) }
    storageFile.parentFile?.mkdirs()
    val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
    tmp.writeText(arr.toString())
    if (!tmp.renameTo(storageFile)) {
      storageFile.writeText(arr.toString())
      tmp.delete()
    }
  }

  private fun snapshotToJson(s: WeeklyProgressSnapshot): JSONObject = JSONObject().apply {
    put("id", s.id)
    put("userId", s.userId)
    put("weekStartKey", s.weekStartKey)
    put("weekEndKey", s.weekEndKey)
    put("createdAtMillis", s.createdAtMillis)
    put("completionRate", s.completionRate)
    put("stats", JSONObject().apply {
      put("completedTasksCount", s.stats.completedTasksCount)
      put("overdueTasksCount", s.stats.overdueTasksCount)
      put("dailyTasksCount", s.stats.dailyTasksCount)
      put("dailyCheckInsCount", s.stats.dailyCheckInsCount)
      put("blocksTotalCount", s.stats.blocksTotalCount)
      put("blocksCompletedCount", s.stats.blocksCompletedCount)
      put("focusedMinutes", s.stats.focusedMinutes)
      put("reflectionsCount", s.stats.reflectionsCount)
    })
    put("completedTasks", JSONArray().apply { s.completedTasks.forEach { put(archivedTaskToJson(it)) } })
    put("overdueTasks", JSONArray().apply { s.overdueTasks.forEach { put(archivedTaskToJson(it)) } })
    put("dailySummary", JSONArray().apply {
      s.dailySummary.forEach { d ->
        put(JSONObject().apply {
          put("taskId", d.taskId)
          put("title", d.title)
          put("category", d.category)
          put("daysCompleted", d.daysCompleted)
          put("streak", d.streak)
          put("completedDayKeys", JSONArray(d.completedDayKeys))
          put("notes", JSONArray().apply {
            d.notes.forEach { n ->
              put(JSONObject().apply {
                put("dayKey", n.dayKey)
                put("note", n.note)
              })
            }
          })
        })
      }
    })
    put("timeBlocks", JSONArray().apply {
      s.timeBlocks.forEach { b ->
        put(JSONObject().apply {
          put("id", b.id)
          put("title", b.title)
          put("dayKey", b.dayKey)
          put("startMinuteOfDay", b.startMinuteOfDay)
          put("durationMinutes", b.durationMinutes)
          put("category", b.category)
          put("completed", b.completed)
        })
      }
    })
    put("reflections", JSONArray().apply {
      s.reflections.forEach { r ->
        put(JSONObject().apply {
          put("id", r.id)
          put("dayKey", r.dayKey)
          put("title", r.title)
          put("mood", r.mood)
          put("energyLevel", r.energyLevel)
        })
      }
    })
  }

  private fun archivedTaskToJson(t: WeeklyArchivedTask): JSONObject = JSONObject().apply {
    put("id", t.id)
    put("title", t.title)
    put("notes", t.notes)
    put("priority", t.priority)
    put("category", t.category)
    if (!t.aimId.isNullOrBlank()) put("aimId", t.aimId)
    if (t.dueAtMillis != null) put("dueAtMillis", t.dueAtMillis)
    if (t.completedAtMillis != null) put("completedAtMillis", t.completedAtMillis)
    put("subtaskDone", t.subtaskDone)
    put("subtaskTotal", t.subtaskTotal)
    put("subtasks", JSONArray().apply {
      t.subtasks.forEach { sub ->
        put(JSONObject().apply {
          put("id", sub.id)
          put("title", sub.title)
          put("completed", sub.completed)
          if (sub.notes.isNotEmpty()) put("notes", sub.notes)
          if (sub.priority != null) put("priority", sub.priority)
          if (!sub.category.isNullOrBlank()) put("category", sub.category)
          if (sub.dueAtMillis != null) put("dueAtMillis", sub.dueAtMillis)
          if (sub.children.isNotEmpty()) {
            put("children", JSONArray().apply {
              sub.children.forEach { ch ->
                put(JSONObject().apply {
                  put("id", ch.id)
                  put("title", ch.title)
                  put("completed", ch.completed)
                  if (ch.notes.isNotEmpty()) put("notes", ch.notes)
                })
              }
            })
          }
        })
      }
    })
  }

  private fun jsonToSnapshot(obj: JSONObject): WeeklyProgressSnapshot {
    val statsObj = obj.optJSONObject("stats")
    val stats = WeeklySnapshotStats(
      completedTasksCount = statsObj?.optInt("completedTasksCount", 0) ?: 0,
      overdueTasksCount = statsObj?.optInt("overdueTasksCount", 0) ?: 0,
      dailyTasksCount = statsObj?.optInt("dailyTasksCount", 0) ?: 0,
      dailyCheckInsCount = statsObj?.optInt("dailyCheckInsCount", 0) ?: 0,
      blocksTotalCount = statsObj?.optInt("blocksTotalCount", 0) ?: 0,
      blocksCompletedCount = statsObj?.optInt("blocksCompletedCount", 0) ?: 0,
      focusedMinutes = statsObj?.optInt("focusedMinutes", 0) ?: 0,
      reflectionsCount = statsObj?.optInt("reflectionsCount", 0) ?: 0,
    )
    return WeeklyProgressSnapshot(
      id = obj.optString("id"),
      userId = obj.optString("userId", "guest_local"),
      weekStartKey = obj.optString("weekStartKey"),
      weekEndKey = obj.optString("weekEndKey"),
      createdAtMillis = obj.optLong("createdAtMillis", 0L),
      completionRate = obj.optInt("completionRate", 0).coerceIn(0, 100),
      stats = stats,
      completedTasks = jsonToArchivedTasks(obj.optJSONArray("completedTasks")),
      overdueTasks = jsonToArchivedTasks(obj.optJSONArray("overdueTasks")),
      dailySummary = jsonToDailySummaries(obj.optJSONArray("dailySummary")),
      timeBlocks = jsonToBlockSummaries(obj.optJSONArray("timeBlocks")),
      reflections = jsonToReflections(obj.optJSONArray("reflections")),
    )
  }

  private fun jsonToArchivedTasks(arr: JSONArray?): List<WeeklyArchivedTask> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val subsArr = o.optJSONArray("subtasks")
        val subs = if (subsArr != null) {
          buildList {
            for (j in 0 until subsArr.length()) {
              val s = subsArr.optJSONObject(j) ?: continue
              val chArr = s.optJSONArray("children")
              val children = if (chArr != null) {
                buildList {
                  for (k in 0 until chArr.length()) {
                    val c = chArr.optJSONObject(k) ?: continue
                    add(
                      SubtaskChildItem(
                        id = c.optString("id"),
                        title = c.optString("title"),
                        completed = c.optBoolean("completed", false),
                        notes = c.optString("notes", ""),
                      )
                    )
                  }
                }
              } else emptyList()
              add(
                SubtaskItem(
                  id = s.optString("id"),
                  title = s.optString("title"),
                  completed = s.optBoolean("completed", false),
                  notes = s.optString("notes", ""),
                  priority = if (s.has("priority") && !s.isNull("priority")) s.optString("priority") else null,
                  category = if (s.has("category") && !s.isNull("category")) s.optString("category") else null,
                  dueAtMillis = if (s.has("dueAtMillis") && !s.isNull("dueAtMillis")) s.optLong("dueAtMillis") else null,
                  children = children,
                )
              )
            }
          }
        } else emptyList()
        add(
          WeeklyArchivedTask(
            id = o.optString("id"),
            title = o.optString("title"),
            notes = o.optString("notes", ""),
            priority = TaskPriority.fromRaw(o.optString("priority")).name,
            category = o.optString("category", "Personal"),
            aimId = if (o.has("aimId") && !o.isNull("aimId")) o.optString("aimId").ifBlank { null } else null,
            dueAtMillis = if (o.has("dueAtMillis") && !o.isNull("dueAtMillis")) o.optLong("dueAtMillis") else null,
            completedAtMillis = if (o.has("completedAtMillis") && !o.isNull("completedAtMillis")) o.optLong("completedAtMillis") else null,
            subtaskDone = o.optInt("subtaskDone", 0),
            subtaskTotal = o.optInt("subtaskTotal", 0),
            subtasks = subs,
          )
        )
      }
    }
  }

  private fun jsonToDailySummaries(arr: JSONArray?): List<WeeklyDailySummary> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val dayKeysArr = o.optJSONArray("completedDayKeys")
        val dayKeys = if (dayKeysArr != null) {
          buildList { for (j in 0 until dayKeysArr.length()) add(dayKeysArr.optString(j)) }
        } else emptyList()
        val notesArr = o.optJSONArray("notes")
        val notes = if (notesArr != null) {
          buildList {
            for (j in 0 until notesArr.length()) {
              val n = notesArr.optJSONObject(j) ?: continue
              add(WeeklyDailyNoteEntry(dayKey = n.optString("dayKey"), note = n.optString("note")))
            }
          }
        } else emptyList()
        add(
          WeeklyDailySummary(
            taskId = o.optString("taskId"),
            title = o.optString("title"),
            category = o.optString("category", "Daily"),
            daysCompleted = o.optInt("daysCompleted", 0),
            streak = o.optInt("streak", 0),
            completedDayKeys = dayKeys,
            notes = notes,
          )
        )
      }
    }
  }

  private fun jsonToBlockSummaries(arr: JSONArray?): List<WeeklyTimeBlockSummary> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        add(
          WeeklyTimeBlockSummary(
            id = o.optString("id"),
            title = o.optString("title"),
            dayKey = o.optString("dayKey"),
            startMinuteOfDay = o.optInt("startMinuteOfDay", 540),
            durationMinutes = o.optInt("durationMinutes", 60),
            category = o.optString("category", "Work"),
            completed = o.optBoolean("completed", false),
          )
        )
      }
    }
  }

  private fun jsonToReflections(arr: JSONArray?): List<WeeklyReflectionSummary> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        add(
          WeeklyReflectionSummary(
            id = o.optString("id"),
            dayKey = o.optString("dayKey"),
            title = o.optString("title"),
            mood = JournalMood.fromRaw(o.optString("mood")).name,
            energyLevel = o.optInt("energyLevel", 3).coerceIn(1, 5),
          )
        )
      }
    }
  }
}

class GuestWeeklySnapshotLocalDataSource(context: Context) : WeeklySnapshotDataSource {
  private val store = getStore(context.applicationContext)

  override fun observeSnapshots(): Flow<SyncedWeeklySnapshotsState> = flow {
    store.ensureLoaded()
    store.state.collect { items ->
      emit(SyncedWeeklySnapshotsState(snapshots = items, hasPendingWrites = false, isFromCache = true))
    }
  }

  override suspend fun upsertSnapshot(snapshot: WeeklyProgressSnapshot): Result<Unit> = runCatching {
    store.mutate { list ->
      listOf(snapshot.copy(userId = "guest_local")) + list.filterNot { it.id == snapshot.id }
    }
  }

  override suspend fun deleteSnapshot(snapshotId: String): Result<Unit> = runCatching {
    store.mutate { list -> list.filterNot { it.id == snapshotId } }
  }

  suspend fun clearAll() = store.clearAll()

  private companion object {
    const val FILE_NAME = "guest_weekly_snapshots.json"
    private val lock = Any()
    private val stores = mutableMapOf<String, SharedGuestWeeklySnapshotStore>()

    fun getStore(appContext: Context): SharedGuestWeeklySnapshotStore {
      val file = File(appContext.filesDir, FILE_NAME)
      return synchronized(lock) {
        stores.getOrPut(file.absolutePath) { SharedGuestWeeklySnapshotStore(file) }
      }
    }
  }
}
