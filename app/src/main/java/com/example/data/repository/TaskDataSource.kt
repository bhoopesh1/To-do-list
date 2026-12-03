package com.example.data.repository

import android.content.Context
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
  ): Result<String>

  suspend fun updateTask(
    taskId: String,
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    completed: Boolean,
    existingCompletedAtMillis: Long?,
  ): Result<Unit>

  suspend fun toggleTaskCompletion(taskId: String, completed: Boolean): Result<Unit>

  suspend fun deleteTask(taskId: String): Result<Unit>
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
  ): Result<String> = repository.createTask(
    userId = userId,
    title = title,
    notes = notes,
    priority = priority,
    category = category,
    dueAtMillis = dueAtMillis,
    reminderEnabled = reminderEnabled,
  )

  override suspend fun updateTask(
    taskId: String,
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
    completed: Boolean,
    existingCompletedAtMillis: Long?,
  ): Result<Unit> = repository.updateTask(
    userId = userId,
    taskId = taskId,
    title = title,
    notes = notes,
    priority = priority,
    category = category,
    dueAtMillis = dueAtMillis,
    reminderEnabled = reminderEnabled,
    completed = completed,
    existingCompletedAtMillis = existingCompletedAtMillis,
  )

  override suspend fun toggleTaskCompletion(taskId: String, completed: Boolean): Result<Unit> =
    repository.toggleTaskCompletion(userId = userId, taskId = taskId, completed = completed)

  override suspend fun deleteTask(taskId: String): Result<Unit> =
    repository.deleteTask(userId = userId, taskId = taskId)
}

class GuestTaskLocalDataSource(context: Context) : TaskDataSource {
  private val storageFile = File(context.applicationContext.filesDir, FILE_NAME)
  private val mutex = Mutex()
  private val tasksState = MutableStateFlow(readTasksSync())

  override fun observeTasks(): Flow<SyncedTasksSnapshot> =
    tasksState.map { tasks ->
      SyncedTasksSnapshot(
        tasks = tasks,
        hasPendingWrites = false,
        isFromCache = true,
      )
    }

  suspend fun getAllTasks(): List<TaskItem> = mutex.withLock {
    readTasksSync()
  }

  suspend fun clearAllTasks() {
    mutex.withLock {
      withContext(Dispatchers.IO) {
        if (storageFile.exists()) storageFile.delete()
      }
      tasksState.value = emptyList()
    }
  }

  override suspend fun createTask(
    title: String,
    notes: String,
    priority: TaskPriority,
    category: String,
    dueAtMillis: Long?,
    reminderEnabled: Boolean,
  ): Result<String> = runCatching {
    val cleanTitle = title.trim()
    val cleanNotes = notes.trim()
    val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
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
      userId = GUEST_USER_ID,
      title = cleanTitle,
      notes = cleanNotes,
      priority = priority.name,
      category = cleanCategory,
      dueAtMillis = dueAtMillis,
      reminderEnabled = reminderEnabled && dueAtMillis != null,
      completed = false,
      completedAtMillis = null,
      createdAt = now,
      updatedAt = now,
    )

    mutex.withLock {
      val updated = tasksState.value + newTask
      writeTasksSync(updated)
      tasksState.value = updated
    }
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
    completed: Boolean,
    existingCompletedAtMillis: Long?,
  ): Result<Unit> = runCatching {
    val cleanTitle = title.trim()
    val cleanNotes = notes.trim()
    val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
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
    mutex.withLock {
      val updated = tasksState.value.map { existing ->
        if (existing.id == taskId) {
          existing.copy(
            title = cleanTitle,
            notes = cleanNotes,
            priority = priority.name,
            category = cleanCategory,
            dueAtMillis = dueAtMillis,
            reminderEnabled = reminderEnabled && dueAtMillis != null && !completed,
            completed = completed,
            completedAtMillis = if (completed) existingCompletedAtMillis ?: System.currentTimeMillis() else null,
            updatedAt = now,
          )
        } else {
          existing
        }
      }
      writeTasksSync(updated)
      tasksState.value = updated
    }
  }

  override suspend fun toggleTaskCompletion(taskId: String, completed: Boolean): Result<Unit> =
    runCatching {
      val now = Timestamp(Date())
      mutex.withLock {
        val updated = tasksState.value.map { existing ->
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
        writeTasksSync(updated)
        tasksState.value = updated
      }
    }

  override suspend fun deleteTask(taskId: String): Result<Unit> = runCatching {
    mutex.withLock {
      val updated = tasksState.value.filterNot { it.id == taskId }
      writeTasksSync(updated)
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
          add(
            TaskItem(
              id = obj.optString("id"),
              userId = obj.optString("userId", GUEST_USER_ID),
              title = obj.optString("title"),
              notes = obj.optString("notes"),
              priority = obj.optString("priority", TaskPriority.MEDIUM.name),
              category = obj.optString("category", TaskItem.DEFAULT_CATEGORIES.first()),
              dueAtMillis = if (obj.has("dueAtMillis") && !obj.isNull("dueAtMillis")) {
                obj.optLong("dueAtMillis")
              } else null,
              reminderEnabled = obj.optBoolean("reminderEnabled", false),
              completed = obj.optBoolean("completed", false),
              completedAtMillis = if (obj.has("completedAtMillis") && !obj.isNull("completedAtMillis")) {
                obj.optLong("completedAtMillis")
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
        if (task.dueAtMillis != null) put("dueAtMillis", task.dueAtMillis)
        put("reminderEnabled", task.reminderEnabled)
        put("completed", task.completed)
        if (task.completedAtMillis != null) put("completedAtMillis", task.completedAtMillis)
        task.createdAt?.toDate()?.time?.let { put("createdAtMillis", it) }
        task.updatedAt?.toDate()?.time?.let { put("updatedAtMillis", it) }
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
    const val FILE_NAME = "guest_tasks.json"
    const val GUEST_USER_ID = "guest_local"
  }
}
