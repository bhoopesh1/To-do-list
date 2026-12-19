package com.example.data.repository

import android.content.Context
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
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

interface TaskDataSource {
  fun observeTasks(): Flow<SyncedTasksSnapshot>

  suspend fun createTask(
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean = false,
    dailyReminderHour: Int = 9,
    dailyReminderMinute: Int = 0,
    dailyReminderRandomEnabled: Boolean = false,
    dailyReminderRandomCount: Int = 2,
    dailyReminderRandomStartHour: Int = 9,
    dailyReminderRandomEndHour: Int = 21,
    subtasks: List<SubtaskItem> = emptyList(),
    aimId: String? = null,
  ): Result<String>

  suspend fun updateTask(
    taskId: String,
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean = false,
    dailyReminderHour: Int = 9,
    dailyReminderMinute: Int = 0,
    dailyReminderRandomEnabled: Boolean = false,
    dailyReminderRandomCount: Int = 2,
    dailyReminderRandomStartHour: Int = 9,
    dailyReminderRandomEndHour: Int = 21,
    completed: Boolean,
    existingCompletedAtMillis: Long?,
    subtasks: List<SubtaskItem> = emptyList(),
    aimId: String? = null,
  ): Result<Unit>

  suspend fun updateTaskSubtasks(taskId: String, subtasks: List<SubtaskItem>): Result<Unit>

  suspend fun toggleTaskCompletion(taskId: String, completed: Boolean): Result<Unit>

  suspend fun deleteTask(taskId: String): Result<Unit>

  suspend fun upsertTaskFromSync(task: TaskItem, existsLocally: Boolean): Result<Unit>
}

class FirestoreTaskDataSource(
  private val userId: String,
  private val repository: TaskRepository,
) : TaskDataSource {
  override fun observeTasks(): Flow<SyncedTasksSnapshot> = repository.observeTasks(userId)

  override suspend fun createTask(
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean,
    dailyReminderHour: Int,
    dailyReminderMinute: Int,
    dailyReminderRandomEnabled: Boolean,
    dailyReminderRandomCount: Int,
    dailyReminderRandomStartHour: Int,
    dailyReminderRandomEndHour: Int,
    subtasks: List<SubtaskItem>,
    aimId: String?,
  ): Result<String> = repository.createTask(
    userId = userId,
    title = title,
    notes = notes,
    priority = priority,
    category = category,
    dueAtMillis = dueAtMillis,
    reminderEnabled = reminderEnabled,
    dailyReminderEnabled = dailyReminderEnabled,
    dailyReminderHour = dailyReminderHour,
    dailyReminderMinute = dailyReminderMinute,
    dailyReminderRandomEnabled = dailyReminderRandomEnabled,
    dailyReminderRandomCount = dailyReminderRandomCount,
    dailyReminderRandomStartHour = dailyReminderRandomStartHour,
    dailyReminderRandomEndHour = dailyReminderRandomEndHour,
    subtasks = subtasks,
    aimId = aimId,
  )

  override suspend fun updateTask(
    taskId: String,
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean,
    dailyReminderHour: Int,
    dailyReminderMinute: Int,
    dailyReminderRandomEnabled: Boolean,
    dailyReminderRandomCount: Int,
    dailyReminderRandomStartHour: Int,
    dailyReminderRandomEndHour: Int,
    completed: Boolean,
    existingCompletedAtMillis: Long?,
    subtasks: List<SubtaskItem>,
    aimId: String?,
  ): Result<Unit> = repository.updateTask(
    userId = userId,
    taskId = taskId,
    title = title,
    notes = notes,
    priority = priority,
    category = category,
    dueAtMillis = dueAtMillis,
    reminderEnabled = reminderEnabled,
    dailyReminderEnabled = dailyReminderEnabled,
    dailyReminderHour = dailyReminderHour,
    dailyReminderMinute = dailyReminderMinute,
    dailyReminderRandomEnabled = dailyReminderRandomEnabled,
    dailyReminderRandomCount = dailyReminderRandomCount,
    dailyReminderRandomStartHour = dailyReminderRandomStartHour,
    dailyReminderRandomEndHour = dailyReminderRandomEndHour,
    completed = completed,
    existingCompletedAtMillis = existingCompletedAtMillis,
    subtasks = subtasks,
    aimId = aimId,
  )

  override suspend fun updateTaskSubtasks(taskId: String, subtasks: List<SubtaskItem>): Result<Unit> =
    repository.updateTaskSubtasks(userId = userId, taskId = taskId, subtasks = subtasks)

  override suspend fun toggleTaskCompletion(taskId: String, completed: Boolean): Result<Unit> =
    repository.toggleTaskCompletion(userId = userId, taskId = taskId, completed = completed)

  override suspend fun deleteTask(taskId: String): Result<Unit> =
    repository.deleteTask(userId = userId, taskId = taskId)

  override suspend fun upsertTaskFromSync(task: TaskItem, existsLocally: Boolean): Result<Unit> =
    repository.upsertTaskFromSync(userId = userId, task = task, existsLocally = existsLocally)
}

private class SharedGuestTaskStore(private val storageFile: File) {
  val mutex = Mutex()
  val tasksState = MutableStateFlow<List<TaskItem>>(emptyList())
  @Volatile private var loaded = false

  suspend fun ensureLoaded(): List<TaskItem> {
    if (loaded) return tasksState.value
    return mutex.withLock {
      if (!loaded) {
        val initial = withContext(Dispatchers.IO) { readTasksSync() }
        tasksState.value = initial
        loaded = true
      }
      tasksState.value
    }
  }

  suspend fun readFresh(): List<TaskItem> = mutex.withLock {
    val fresh = withContext(Dispatchers.IO) { readTasksSync() }
    tasksState.value = fresh
    loaded = true
    fresh
  }

  suspend fun clearAll() {
    mutex.withLock {
      withContext(Dispatchers.IO) {
        if (storageFile.exists()) storageFile.delete()
      }
      tasksState.value = emptyList()
      loaded = true
    }
  }

  suspend fun mutate(transform: (List<TaskItem>) -> List<TaskItem>) {
    mutex.withLock {
      if (!loaded) {
        tasksState.value = withContext(Dispatchers.IO) { readTasksSync() }
        loaded = true
      }
      val updated = transform(tasksState.value)
      withContext(Dispatchers.IO) { writeTasksSync(updated) }
      tasksState.value = updated
    }
  }

  private fun readTasksSync(): List<TaskItem> {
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
          val subtasksJson = obj.optJSONArray("subtasks")
          val subtasks = if (subtasksJson != null) {
            buildList {
              for (j in 0 until subtasksJson.length()) {
                val subObj = subtasksJson.optJSONObject(j) ?: continue
                val subTitle = subObj.optString("title").trim().take(TaskItem.MAX_SUBTASK_TITLE_LENGTH)
                if (subTitle.isNotEmpty()) {
                  val subDue = if (subObj.has("dueAtMillis") && !subObj.isNull("dueAtMillis")) {
                    subObj.optLong("dueAtMillis", -1L).takeIf { it >= 0L }
                  } else null
                  add(
                    SubtaskItem(
                      id = subObj.optString("id").ifBlank { UUID.randomUUID().toString().take(24) },
                      title = subTitle,
                      completed = subObj.optBoolean("completed", false),
                      dueAtMillis = subDue,
                      reminderEnabled = subObj.optBoolean("reminderEnabled", false) && subDue != null,
                    )
                  )
                }
              }
            }.take(TaskItem.MAX_SUBTASKS)
          } else {
            emptyList()
          }
          val randomStartHr = obj.optInt("dailyReminderRandomStartHour", 9).coerceIn(0, 23)
          val randomEndHr = obj.optInt("dailyReminderRandomEndHour", 21).coerceIn(randomStartHr, 23)
          val randomCount = obj.optInt("dailyReminderRandomCount", 2).coerceIn(
            TaskItem.MIN_RANDOM_DAILY_COUNT,
            TaskItem.MAX_RANDOM_DAILY_COUNT,
          )
          add(
            TaskItem(
              id = obj.optString("id"),
              userId = obj.optString("userId", GUEST_USER_ID),
              title = obj.optString("title"),
              notes = obj.optString("notes"),
              priority = obj.optString("priority", TaskPriority.MEDIUM.name),
              category = obj.optString("category", TaskItem.DEFAULT_CATEGORIES.first()),
              aimId = if (obj.has("aimId") && !obj.isNull("aimId")) {
                obj.optString("aimId").trim().takeIf { it.isNotEmpty() }?.take(128)
              } else null,
              dueAtMillis = if (obj.has("dueAtMillis") && !obj.isNull("dueAtMillis")) {
                obj.optLong("dueAtMillis")
              } else null,
              reminderEnabled = obj.optBoolean("reminderEnabled", false),
              dailyReminderEnabled = obj.optBoolean("dailyReminderEnabled", false),
              dailyReminderHour = obj.optInt("dailyReminderHour", 9).coerceIn(0, 23),
              dailyReminderMinute = obj.optInt("dailyReminderMinute", 0).coerceIn(0, 59),
              dailyReminderRandomEnabled = obj.optBoolean("dailyReminderRandomEnabled", false),
              dailyReminderRandomCount = randomCount,
              dailyReminderRandomStartHour = randomStartHr,
              dailyReminderRandomEndHour = randomEndHr,
              completed = obj.optBoolean("completed", false),
              completedAtMillis = if (obj.has("completedAtMillis") && !obj.isNull("completedAtMillis")) {
                obj.optLong("completedAtMillis")
              } else null,
              subtasks = subtasks,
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

  private fun writeTasksSync(tasks: List<TaskItem>) {
    val array = JSONArray()
    tasks.forEach { task ->
      val obj = JSONObject().apply {
        put("id", task.id)
        put("userId", task.userId)
        put("title", task.title)
        put("notes", task.notes)
        put("priority", task.priority)
        put("category", task.category)
        if (!task.aimId.isNullOrBlank()) put("aimId", task.aimId)
        if (task.dueAtMillis != null) put("dueAtMillis", task.dueAtMillis)
        put("reminderEnabled", task.reminderEnabled)
        put("dailyReminderEnabled", task.dailyReminderEnabled)
        put("dailyReminderHour", task.dailyReminderHour)
        put("dailyReminderMinute", task.dailyReminderMinute)
        put("dailyReminderRandomEnabled", task.dailyReminderRandomEnabled)
        put("dailyReminderRandomCount", task.dailyReminderRandomCount)
        put("dailyReminderRandomStartHour", task.dailyReminderRandomStartHour)
        put("dailyReminderRandomEndHour", task.dailyReminderRandomEndHour)
        put("completed", task.completed)
        if (task.completedAtMillis != null) put("completedAtMillis", task.completedAtMillis)
        if (task.subtasks.isNotEmpty()) {
          val subArray = JSONArray()
          task.subtasks.forEach { sub ->
            subArray.put(
              JSONObject().apply {
                put("id", sub.id)
                put("title", sub.title)
                put("completed", sub.completed)
                if (sub.dueAtMillis != null) put("dueAtMillis", sub.dueAtMillis)
                put("reminderEnabled", sub.reminderEnabled)
              }
            )
          }
          put("subtasks", subArray)
        }
        task.createdAt?.toDate()?.time?.let { put("createdAtMillis", it) }
        task.updatedAt?.toDate()?.time?.let { put("updatedAtMillis", it) }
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

class GuestTaskLocalDataSource(context: Context) : TaskDataSource {
  private val store = getStore(context.applicationContext)

  override fun observeTasks(): Flow<SyncedTasksSnapshot> = kotlinx.coroutines.flow.flow {
    store.ensureLoaded()
    store.tasksState.collect { tasks ->
      emit(
        SyncedTasksSnapshot(
          tasks = tasks,
          hasPendingWrites = false,
          isFromCache = true,
        )
      )
    }
  }

  suspend fun getAllTasks(): List<TaskItem> = store.readFresh()

  suspend fun clearAllTasks() = store.clearAll()

  private fun sanitizeSubtasks(subtasks: List<SubtaskItem>): List<SubtaskItem> {
    return subtasks.mapNotNull { item ->
      val cleanTitle = item.title.trim().take(TaskItem.MAX_SUBTASK_TITLE_LENGTH)
      if (cleanTitle.isEmpty()) return@mapNotNull null
      val cleanId = item.id.trim().take(SubtaskItem.MAX_ID_LENGTH).ifEmpty {
        UUID.randomUUID().toString().take(24)
      }
      val safeDue = item.dueAtMillis?.takeIf { it >= 0L }
      SubtaskItem(
        id = cleanId,
        title = cleanTitle,
        completed = item.completed,
        dueAtMillis = safeDue,
        reminderEnabled = item.reminderEnabled && safeDue != null,
      )
    }.take(TaskItem.MAX_SUBTASKS)
  }

  override suspend fun createTask(
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean,
    dailyReminderHour: Int,
    dailyReminderMinute: Int,
    dailyReminderRandomEnabled: Boolean,
    dailyReminderRandomCount: Int,
    dailyReminderRandomStartHour: Int,
    dailyReminderRandomEndHour: Int,
    subtasks: List<SubtaskItem>,
    aimId: String?,
  ): Result<String> = runCatching {
    val cleanTitle = title.trim()
    val cleanNotes = notes.trim()
    val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val safeDailyHour = dailyReminderHour.coerceIn(0, 23)
    val safeDailyMinute = dailyReminderMinute.coerceIn(0, 59)
    val safeRandomCount = dailyReminderRandomCount.coerceIn(
      TaskItem.MIN_RANDOM_DAILY_COUNT,
      TaskItem.MAX_RANDOM_DAILY_COUNT,
    )
    val safeRandomStartHour = dailyReminderRandomStartHour.coerceIn(0, 23)
    val safeRandomEndHour = dailyReminderRandomEndHour.coerceIn(safeRandomStartHour, 23)
    val cleanSubtasks = sanitizeSubtasks(subtasks)
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= TaskItem.MAX_TITLE_LENGTH) {
      "Title must be between 1 and ${TaskItem.MAX_TITLE_LENGTH} characters."
    }
    require(cleanNotes.length <= TaskItem.MAX_NOTES_LENGTH) {
      "Notes must be ${TaskItem.MAX_NOTES_LENGTH} characters or fewer."
    }
    require(cleanCategory.length <= TaskItem.MAX_CATEGORY_LENGTH) {
      "Category must be ${TaskItem.MAX_CATEGORY_LENGTH} characters or fewer."
    }

    val now = Timestamp(Date())
    val newId = "guest_${UUID.randomUUID()}"
    val newTask = TaskItem(
      id = newId,
      userId = SharedGuestTaskStore.GUEST_USER_ID,
      title = cleanTitle,
      notes = cleanNotes,
      priority = priority.name,
      category = cleanCategory,
      aimId = cleanAimId,
      dueAtMillis = dueAtMillis,
      reminderEnabled = reminderEnabled && dueAtMillis != null,
      dailyReminderEnabled = dailyReminderEnabled,
      dailyReminderHour = safeDailyHour,
      dailyReminderMinute = safeDailyMinute,
      dailyReminderRandomEnabled = dailyReminderRandomEnabled,
      dailyReminderRandomCount = safeRandomCount,
      dailyReminderRandomStartHour = safeRandomStartHour,
      dailyReminderRandomEndHour = safeRandomEndHour,
      completed = false,
      completedAtMillis = null,
      subtasks = cleanSubtasks,
      createdAt = now,
      updatedAt = now,
    )

    store.mutate { it + newTask }
    newId
  }

  override suspend fun updateTask(
    taskId: String,
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    dailyReminderEnabled: Boolean,
    dailyReminderHour: Int,
    dailyReminderMinute: Int,
    dailyReminderRandomEnabled: Boolean,
    dailyReminderRandomCount: Int,
    dailyReminderRandomStartHour: Int,
    dailyReminderRandomEndHour: Int,
    completed: Boolean,
    existingCompletedAtMillis: Long?,
    subtasks: List<SubtaskItem>,
    aimId: String?,
  ): Result<Unit> = runCatching {
    val cleanTitle = title.trim()
    val cleanNotes = notes.trim()
    val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val safeDailyHour = dailyReminderHour.coerceIn(0, 23)
    val safeDailyMinute = dailyReminderMinute.coerceIn(0, 59)
    val safeRandomCount = dailyReminderRandomCount.coerceIn(
      TaskItem.MIN_RANDOM_DAILY_COUNT,
      TaskItem.MAX_RANDOM_DAILY_COUNT,
    )
    val safeRandomStartHour = dailyReminderRandomStartHour.coerceIn(0, 23)
    val safeRandomEndHour = dailyReminderRandomEndHour.coerceIn(safeRandomStartHour, 23)
    val cleanSubtasks = sanitizeSubtasks(subtasks)
    require(taskId.isNotBlank()) { "Task ID must not be blank." }
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= TaskItem.MAX_TITLE_LENGTH) {
      "Title must be between 1 and ${TaskItem.MAX_TITLE_LENGTH} characters."
    }
    require(cleanNotes.length <= TaskItem.MAX_NOTES_LENGTH) {
      "Notes must be ${TaskItem.MAX_NOTES_LENGTH} characters or fewer."
    }
    require(cleanCategory.length <= TaskItem.MAX_CATEGORY_LENGTH) {
      "Category must be ${TaskItem.MAX_CATEGORY_LENGTH} characters or fewer."
    }

    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == taskId) {
          existing.copy(
            title = cleanTitle,
            notes = cleanNotes,
            priority = priority.name,
            category = cleanCategory,
            aimId = cleanAimId,
            dueAtMillis = dueAtMillis,
            reminderEnabled = reminderEnabled && dueAtMillis != null && !completed,
            dailyReminderEnabled = dailyReminderEnabled,
            dailyReminderHour = safeDailyHour,
            dailyReminderMinute = safeDailyMinute,
            dailyReminderRandomEnabled = dailyReminderRandomEnabled,
            dailyReminderRandomCount = safeRandomCount,
            dailyReminderRandomStartHour = safeRandomStartHour,
            dailyReminderRandomEndHour = safeRandomEndHour,
            completed = completed,
            completedAtMillis = if (completed) existingCompletedAtMillis ?: System.currentTimeMillis() else null,
            subtasks = cleanSubtasks,
            updatedAt = now,
          )
        } else {
          existing
        }
      }
    }
  }

  override suspend fun updateTaskSubtasks(taskId: String, subtasks: List<SubtaskItem>): Result<Unit> =
    runCatching {
      val cleanSubtasks = sanitizeSubtasks(subtasks)
      val now = Timestamp(Date())
      store.mutate { list ->
        list.map { existing ->
          if (existing.id == taskId) {
            existing.copy(subtasks = cleanSubtasks, updatedAt = now)
          } else {
            existing
          }
        }
      }
    }

  override suspend fun toggleTaskCompletion(taskId: String, completed: Boolean): Result<Unit> =
    runCatching {
      val now = Timestamp(Date())
      store.mutate { list ->
        list.map { existing ->
          if (existing.id == taskId) {
            existing.copy(
              completed = completed,
              completedAtMillis = if (completed) System.currentTimeMillis() else null,
              updatedAt = now,
            )
          } else {
            existing
          }
        }
      }
    }

  override suspend fun deleteTask(taskId: String): Result<Unit> = runCatching {
    store.mutate { list -> list.filterNot { it.id == taskId } }
  }

  override suspend fun upsertTaskFromSync(task: TaskItem, existsLocally: Boolean): Result<Unit> = runCatching {
    val cleanId = task.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "guest_${UUID.randomUUID()}" }
    val cleanTitle = task.title.trim().take(TaskItem.MAX_TITLE_LENGTH).ifBlank { "Untitled task" }
    val cleanNotes = task.notes.trim().take(TaskItem.MAX_NOTES_LENGTH)
    val cleanCategory = task.category.trim().take(TaskItem.MAX_CATEGORY_LENGTH)
      .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val safeDue = task.dueAtMillis?.takeIf { it >= 0L }
    val cleanSubtasks = sanitizeSubtasks(task.subtasks)
    val nowTs = task.updatedAt ?: Timestamp(Date())

    store.mutate { list ->
      val idx = list.indexOfFirst { it.id == cleanId }
        val randomStartHr = task.dailyReminderRandomStartHour.coerceIn(0, 23)
        val randomEndHr = task.dailyReminderRandomEndHour.coerceIn(randomStartHr, 23)
        val normalized = TaskItem(
        id = cleanId,
        userId = SharedGuestTaskStore.GUEST_USER_ID,
        title = cleanTitle,
        notes = cleanNotes,
        priority = task.priorityTier.name,
        category = cleanCategory,
        aimId = task.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        dueAtMillis = safeDue,
        reminderEnabled = task.reminderEnabled && safeDue != null && !task.completed,
        dailyReminderEnabled = task.dailyReminderEnabled,
        dailyReminderHour = task.dailyReminderHour.coerceIn(0, 23),
        dailyReminderMinute = task.dailyReminderMinute.coerceIn(0, 59),
        dailyReminderRandomEnabled = task.dailyReminderRandomEnabled,
        dailyReminderRandomCount = task.dailyReminderRandomCount.coerceIn(
          TaskItem.MIN_RANDOM_DAILY_COUNT,
          TaskItem.MAX_RANDOM_DAILY_COUNT,
        ),
        dailyReminderRandomStartHour = randomStartHr,
        dailyReminderRandomEndHour = randomEndHr,
        completed = task.completed,
        completedAtMillis = if (task.completed) {
          task.completedAtMillis?.takeIf { it >= 0L } ?: System.currentTimeMillis()
        } else null,
        subtasks = cleanSubtasks,
        createdAt = if (idx >= 0) list[idx].createdAt ?: task.createdAt ?: nowTs else task.createdAt ?: nowTs,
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
    const val FILE_NAME = "guest_tasks.json"
    private val storesLock = Any()
    private val stores = mutableMapOf<String, SharedGuestTaskStore>()

    fun getStore(appContext: Context): SharedGuestTaskStore {
      val file = File(appContext.filesDir, FILE_NAME)
      val key = file.absolutePath
      synchronized(storesLock) {
        return stores.getOrPut(key) { SharedGuestTaskStore(file) }
      }
    }
  }
}
