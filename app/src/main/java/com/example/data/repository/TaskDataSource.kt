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

data class ReparentTaskPatch(
  val taskId: String,
  val aimId: String?,
  val milestoneId: String?,
  val parentTaskId: String?,
  val aimOnly: Boolean? = null,
  val reopen: Boolean = false,
)

data class ReparentJournalPatch(
  val entryId: String,
  val aimId: String?,
  val milestoneId: String?,
)

data class ReparentBlockPatch(
  val blockId: String,
  val aimId: String?,
)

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
    milestoneId: String? = null,
    parentTaskId: String? = null,
    sortOrder: Int? = null,
    aimOnly: Boolean = false,
    manualActive: Boolean = false,
    taskType: com.example.data.model.TaskType = com.example.data.model.TaskType.STANDARD,
    priorityBySubtasks: Boolean = false,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry> = emptyList(),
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
    milestoneId: String? = null,
    parentTaskId: String? = null,
    sortOrder: Int? = null,
    aimOnly: Boolean = false,
    manualActive: Boolean = false,
    taskType: com.example.data.model.TaskType = com.example.data.model.TaskType.STANDARD,
    priorityBySubtasks: Boolean = false,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>? = null,
  ): Result<Unit>

  suspend fun updateTaskSubtasks(
    taskId: String,
    subtasks: List<SubtaskItem>,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>? = null,
  ): Result<Unit>

  suspend fun updateTaskDailyLogs(
    taskId: String,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>,
  ): Result<Unit>

  suspend fun toggleTaskCompletion(taskId: String, completed: Boolean): Result<Unit>

  suspend fun deleteTask(taskId: String): Result<Unit>

  suspend fun deleteTasksBatch(taskIds: List<String>): Result<Unit>

  suspend fun batchUpdateTaskSortOrders(updates: List<Pair<String, Int>>): Result<Unit>

  suspend fun reparentTasksBatch(
    taskUpdates: List<ReparentTaskPatch>,
    journalUpdates: List<ReparentJournalPatch> = emptyList(),
    blockUpdates: List<ReparentBlockPatch> = emptyList(),
  ): Result<Unit>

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
    milestoneId: String?,
    parentTaskId: String?,
    sortOrder: Int?,
    aimOnly: Boolean,
    manualActive: Boolean,
    taskType: com.example.data.model.TaskType,
    priorityBySubtasks: Boolean,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>,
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
    milestoneId = milestoneId,
    parentTaskId = parentTaskId,
    sortOrder = sortOrder,
    aimOnly = aimOnly,
    manualActive = manualActive,
    taskType = taskType,
    priorityBySubtasks = priorityBySubtasks,
    dailyLogs = dailyLogs,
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
    milestoneId: String?,
    parentTaskId: String?,
    sortOrder: Int?,
    aimOnly: Boolean,
    manualActive: Boolean,
    taskType: com.example.data.model.TaskType,
    priorityBySubtasks: Boolean,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>?,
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
    milestoneId = milestoneId,
    parentTaskId = parentTaskId,
    sortOrder = sortOrder,
    aimOnly = aimOnly,
    manualActive = manualActive,
    taskType = taskType,
    priorityBySubtasks = priorityBySubtasks,
    dailyLogs = dailyLogs,
  )

  override suspend fun updateTaskSubtasks(
    taskId: String,
    subtasks: List<SubtaskItem>,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>?,
  ): Result<Unit> = repository.updateTaskSubtasks(
    userId = userId,
    taskId = taskId,
    subtasks = subtasks,
    dailyLogs = dailyLogs,
  )

  override suspend fun updateTaskDailyLogs(
    taskId: String,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>,
  ): Result<Unit> = repository.updateTaskDailyLogs(
    userId = userId,
    taskId = taskId,
    dailyLogs = dailyLogs,
  )

  override suspend fun toggleTaskCompletion(taskId: String, completed: Boolean): Result<Unit> =
    repository.toggleTaskCompletion(userId = userId, taskId = taskId, completed = completed)

  override suspend fun deleteTask(taskId: String): Result<Unit> =
    repository.deleteTask(userId = userId, taskId = taskId)

  override suspend fun deleteTasksBatch(taskIds: List<String>): Result<Unit> =
    repository.deleteTasksBatch(userId = userId, taskIds = taskIds)

  override suspend fun batchUpdateTaskSortOrders(updates: List<Pair<String, Int>>): Result<Unit> =
    repository.batchUpdateTaskSortOrders(userId = userId, updates = updates)

  override suspend fun reparentTasksBatch(
    taskUpdates: List<ReparentTaskPatch>,
    journalUpdates: List<ReparentJournalPatch>,
    blockUpdates: List<ReparentBlockPatch>,
  ): Result<Unit> = repository.reparentTasksBatch(
    userId = userId,
    taskUpdates = taskUpdates,
    journalUpdates = journalUpdates,
    blockUpdates = blockUpdates,
  )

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
                  val subPrio = if (subObj.has("priority") && !subObj.isNull("priority")) {
                    subObj.optString("priority").trim().takeIf { it.isNotEmpty() }?.let { TaskPriority.fromRaw(it).name }
                  } else null
                  val subCat = if (subObj.has("category") && !subObj.isNull("category")) {
                    subObj.optString("category").trim().take(TaskItem.MAX_CATEGORY_LENGTH).takeIf { it.isNotEmpty() }
                  } else null
                  val subCompleted = subObj.optBoolean("completed", false)
                  val subCompletedAt = if (subCompleted && subObj.has("completedAtMillis") && !subObj.isNull("completedAtMillis")) {
                    subObj.optLong("completedAtMillis", -1L).takeIf { it >= 0L }
                  } else null
                  val sRandStart = subObj.optInt("dailyReminderRandomStartHour", 9).coerceIn(0, 23)
                  val sRandEnd = subObj.optInt("dailyReminderRandomEndHour", 21).coerceIn(sRandStart, 23)
                  val chJson = subObj.optJSONArray("children")
                  val children = if (chJson != null) {
                    buildList {
                      for (k in 0 until chJson.length()) {
                        val cObj = chJson.optJSONObject(k) ?: continue
                        val cTitle = cObj.optString("title").trim().take(com.example.data.model.SubtaskChildItem.MAX_TITLE_LENGTH)
                        if (cTitle.isEmpty()) continue
                        val cDue = if (cObj.has("dueAtMillis") && !cObj.isNull("dueAtMillis")) {
                          cObj.optLong("dueAtMillis", -1L).takeIf { it >= 0L }
                        } else null
                        val cCompleted = cObj.optBoolean("completed", false)
                        val cCompletedAt = if (cCompleted && cObj.has("completedAtMillis") && !cObj.isNull("completedAtMillis")) {
                          cObj.optLong("completedAtMillis", -1L).takeIf { it >= 0L }
                        } else null
                        add(
                          com.example.data.model.SubtaskChildItem(
                            id = cObj.optString("id").ifBlank { UUID.randomUUID().toString().take(16) },
                            title = cTitle,
                            completed = cCompleted,
                            notes = cObj.optString("notes", "").trim().take(com.example.data.model.SubtaskChildItem.MAX_NOTES_LENGTH),
                            priority = if (cObj.has("priority") && !cObj.isNull("priority")) {
                              cObj.optString("priority").trim().takeIf { it.isNotEmpty() }?.let { TaskPriority.fromRaw(it).name }
                            } else null,
                            category = if (cObj.has("category") && !cObj.isNull("category")) {
                              cObj.optString("category").trim().take(TaskItem.MAX_CATEGORY_LENGTH).takeIf { it.isNotEmpty() }
                            } else null,
                            dueAtMillis = cDue,
                            completedAtMillis = cCompletedAt,
                          )
                        )
                      }
                    }.take(com.example.data.model.SubtaskChildItem.MAX_CHILDREN)
                  } else emptyList()
                  add(
                    SubtaskItem(
                      id = subObj.optString("id").ifBlank { UUID.randomUUID().toString().take(24) },
                      title = subTitle,
                      completed = subCompleted,
                      notes = subObj.optString("notes", "").trim().take(SubtaskItem.MAX_NOTES_LENGTH),
                      priority = subPrio,
                      category = subCat,
                      dueAtMillis = subDue,
                      reminderEnabled = subObj.optBoolean("reminderEnabled", false) && subDue != null,
                      dailyReminderEnabled = subObj.optBoolean("dailyReminderEnabled", false),
                      dailyReminderHour = subObj.optInt("dailyReminderHour", 9).coerceIn(0, 23),
                      dailyReminderMinute = subObj.optInt("dailyReminderMinute", 0).coerceIn(0, 59),
                      dailyReminderRandomEnabled = subObj.optBoolean("dailyReminderRandomEnabled", false),
                      dailyReminderRandomCount = subObj.optInt("dailyReminderRandomCount", 2).coerceIn(
                        TaskItem.MIN_RANDOM_DAILY_COUNT,
                        TaskItem.MAX_RANDOM_DAILY_COUNT,
                      ),
                      dailyReminderRandomStartHour = sRandStart,
                      dailyReminderRandomEndHour = sRandEnd,
                      completedAtMillis = subCompletedAt,
                      children = children,
                    )
                  )
                }
              }
            }.take(TaskItem.MAX_SUBTASKS)
          } else {
            emptyList()
          }
          val logsJson = obj.optJSONArray("dailyLogs")
          val dailyLogs = if (logsJson != null) {
            buildList {
              for (j in 0 until logsJson.length()) {
                val lgObj = logsJson.optJSONObject(j) ?: continue
                val dk = lgObj.optString("dayKey").trim()
                if (!Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dk)) continue
                val subIdsArr = lgObj.optJSONArray("completedSubtaskIds")
                val subIds = if (subIdsArr != null) {
                  buildList {
                    for (k in 0 until subIdsArr.length()) {
                      val v = subIdsArr.optString(k).trim().take(SubtaskItem.MAX_ID_LENGTH)
                      if (v.isNotEmpty() && !contains(v)) add(v)
                    }
                  }.take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_SUBTASK_IDS)
                } else emptyList()
                val chKeysArr = lgObj.optJSONArray("completedChildKeys")
                val chKeys = if (chKeysArr != null) {
                  buildList {
                    for (k in 0 until chKeysArr.length()) {
                      val v = chKeysArr.optString(k).trim().take(140)
                      if (v.isNotEmpty() && !contains(v)) add(v)
                    }
                  }.take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_CHILD_KEYS)
                } else emptyList()
                add(
                  com.example.data.model.DailyTaskLogEntry(
                    dayKey = dk,
                    note = lgObj.optString("note", "").trim().take(com.example.data.model.DailyTaskLogEntry.MAX_NOTE_LENGTH),
                    completed = lgObj.optBoolean("completed", false),
                    completedSubtaskIds = subIds,
                    completedChildKeys = chKeys,
                    updatedAtMillis = if (lgObj.has("updatedAtMillis") && !lgObj.isNull("updatedAtMillis")) {
                      lgObj.optLong("updatedAtMillis", -1L).takeIf { it >= 0L }
                    } else null,
                  )
                )
              }
            }.sortedByDescending { it.dayKey }.take(com.example.data.model.DailyTaskLogEntry.MAX_LOGS)
          } else emptyList()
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
              milestoneId = if (obj.has("milestoneId") && !obj.isNull("milestoneId")) {
                obj.optString("milestoneId").trim().takeIf { it.isNotEmpty() }?.take(64)
              } else null,
              parentTaskId = if (obj.has("parentTaskId") && !obj.isNull("parentTaskId")) {
                obj.optString("parentTaskId").trim().takeIf { it.isNotEmpty() }?.take(128)
              } else null,
              sortOrder = if (obj.has("sortOrder") && !obj.isNull("sortOrder")) {
                obj.optInt("sortOrder", -1).takeIf { it in 0..1_000_000 }
              } else null,
              aimOnly = obj.optBoolean("aimOnly", false),
              manualActive = obj.optBoolean("manualActive", false),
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
              taskType = com.example.data.model.TaskType.fromRaw(obj.optString("taskType")).name,
              priorityBySubtasks = obj.optBoolean("priorityBySubtasks", false),
              dailyLogs = dailyLogs,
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
        if (!task.milestoneId.isNullOrBlank()) put("milestoneId", task.milestoneId)
        if (!task.parentTaskId.isNullOrBlank()) put("parentTaskId", task.parentTaskId)
        if (task.sortOrder != null) put("sortOrder", task.sortOrder.coerceIn(0, 1_000_000))
        if (task.aimOnly) put("aimOnly", true)
        if (task.manualActive) put("manualActive", true)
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
        put("taskType", task.taskTypeEnum.name)
        put("priorityBySubtasks", task.priorityBySubtasks)
        if (task.dailyLogs.isNotEmpty()) {
          val logsArr = JSONArray()
          task.dailyLogs.forEach { lg ->
            logsArr.put(JSONObject().apply {
              put("dayKey", lg.dayKey)
              put("note", lg.note)
              put("completed", lg.completed)
              if (lg.completedSubtaskIds.isNotEmpty()) put("completedSubtaskIds", JSONArray(lg.completedSubtaskIds))
              if (lg.completedChildKeys.isNotEmpty()) put("completedChildKeys", JSONArray(lg.completedChildKeys))
              if (lg.updatedAtMillis != null) put("updatedAtMillis", lg.updatedAtMillis)
            })
          }
          put("dailyLogs", logsArr)
        }
        if (task.subtasks.isNotEmpty()) {
          val subArray = JSONArray()
          task.subtasks.forEach { sub ->
            subArray.put(
              JSONObject().apply {
                put("id", sub.id)
                put("title", sub.title)
                put("completed", sub.completed)
                if (sub.notes.isNotEmpty()) put("notes", sub.notes)
                if (sub.priority != null) put("priority", sub.priority)
                if (!sub.category.isNullOrBlank()) put("category", sub.category)
                if (sub.dueAtMillis != null) put("dueAtMillis", sub.dueAtMillis)
                put("reminderEnabled", sub.reminderEnabled)
                if (sub.dailyReminderEnabled) {
                  put("dailyReminderEnabled", true)
                  put("dailyReminderHour", sub.dailyReminderHour)
                  put("dailyReminderMinute", sub.dailyReminderMinute)
                }
                if (sub.dailyReminderRandomEnabled) {
                  put("dailyReminderRandomEnabled", true)
                  put("dailyReminderRandomCount", sub.dailyReminderRandomCount)
                  put("dailyReminderRandomStartHour", sub.dailyReminderRandomStartHour)
                  put("dailyReminderRandomEndHour", sub.dailyReminderRandomEndHour)
                }
                if (sub.completedAtMillis != null) put("completedAtMillis", sub.completedAtMillis)
                if (sub.children.isNotEmpty()) {
                  val chArr = JSONArray()
                  sub.children.forEach { ch ->
                    chArr.put(JSONObject().apply {
                      put("id", ch.id)
                      put("title", ch.title)
                      put("completed", ch.completed)
                      if (ch.notes.isNotEmpty()) put("notes", ch.notes)
                      if (ch.priority != null) put("priority", ch.priority)
                      if (!ch.category.isNullOrBlank()) put("category", ch.category)
                      if (ch.dueAtMillis != null) put("dueAtMillis", ch.dueAtMillis)
                      if (ch.completedAtMillis != null) put("completedAtMillis", ch.completedAtMillis)
                    })
                  }
                  put("children", chArr)
                }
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

  private fun sanitizeChildren(children: List<com.example.data.model.SubtaskChildItem>): List<com.example.data.model.SubtaskChildItem> {
    val seen = HashSet<String>()
    return children.mapNotNull { item ->
      val cleanTitle = item.title.trim().take(com.example.data.model.SubtaskChildItem.MAX_TITLE_LENGTH)
      if (cleanTitle.isEmpty()) return@mapNotNull null
      val cleanId = item.id.trim().take(com.example.data.model.SubtaskChildItem.MAX_ID_LENGTH)
        .ifEmpty { "ch_${UUID.randomUUID().toString().take(12)}" }
      if (!seen.add(cleanId)) return@mapNotNull null
      com.example.data.model.SubtaskChildItem(
        id = cleanId,
        title = cleanTitle,
        completed = item.completed,
        notes = item.notes.trim().take(com.example.data.model.SubtaskChildItem.MAX_NOTES_LENGTH),
        priority = item.priority?.let { TaskPriority.fromRaw(it).name },
        category = item.category?.trim()?.take(TaskItem.MAX_CATEGORY_LENGTH)?.takeIf { it.isNotEmpty() },
        dueAtMillis = item.dueAtMillis?.takeIf { it >= 0L },
        completedAtMillis = if (item.completed) item.completedAtMillis?.takeIf { it >= 0L } else null,
      )
    }.take(com.example.data.model.SubtaskChildItem.MAX_CHILDREN)
  }

  private fun sanitizeDailyLogs(logs: List<com.example.data.model.DailyTaskLogEntry>): List<com.example.data.model.DailyTaskLogEntry> {
    val byDay = LinkedHashMap<String, com.example.data.model.DailyTaskLogEntry>()
    val regex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    for (raw in logs) {
      val dk = raw.dayKey.trim()
      if (!regex.matches(dk)) continue
      byDay[dk] = com.example.data.model.DailyTaskLogEntry(
        dayKey = dk,
        note = raw.note.trim().take(com.example.data.model.DailyTaskLogEntry.MAX_NOTE_LENGTH),
        completed = raw.completed,
        completedSubtaskIds = raw.completedSubtaskIds.distinct().take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_SUBTASK_IDS),
        completedChildKeys = raw.completedChildKeys.distinct().take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_CHILD_KEYS),
        updatedAtMillis = raw.updatedAtMillis?.takeIf { it >= 0L },
      )
    }
    return byDay.values.sortedByDescending { it.dayKey }.take(com.example.data.model.DailyTaskLogEntry.MAX_LOGS)
  }

  private fun sanitizeSubtasks(subtasks: List<SubtaskItem>): List<SubtaskItem> {
    val seen = HashSet<String>()
    return subtasks.mapNotNull { item ->
      val cleanTitle = item.title.trim().take(TaskItem.MAX_SUBTASK_TITLE_LENGTH)
      if (cleanTitle.isEmpty()) return@mapNotNull null
      val cleanId = item.id.trim().take(SubtaskItem.MAX_ID_LENGTH).ifEmpty {
        UUID.randomUUID().toString().take(24)
      }
      if (!seen.add(cleanId)) return@mapNotNull null
      val safeDue = item.dueAtMillis?.takeIf { it >= 0L }
      val startHr = item.dailyReminderRandomStartHour.coerceIn(0, 23)
      val endHr = item.dailyReminderRandomEndHour.coerceIn(startHr, 23)
      SubtaskItem(
        id = cleanId,
        title = cleanTitle,
        completed = item.completed,
        notes = item.notes.trim().take(SubtaskItem.MAX_NOTES_LENGTH),
        priority = item.priority?.let { TaskPriority.fromRaw(it).name },
        category = item.category?.trim()?.take(TaskItem.MAX_CATEGORY_LENGTH)?.takeIf { it.isNotEmpty() },
        dueAtMillis = safeDue,
        reminderEnabled = item.reminderEnabled && safeDue != null,
        dailyReminderEnabled = item.dailyReminderEnabled,
        dailyReminderHour = item.dailyReminderHour.coerceIn(0, 23),
        dailyReminderMinute = item.dailyReminderMinute.coerceIn(0, 59),
        dailyReminderRandomEnabled = item.dailyReminderRandomEnabled,
        dailyReminderRandomCount = item.dailyReminderRandomCount.coerceIn(
          TaskItem.MIN_RANDOM_DAILY_COUNT,
          TaskItem.MAX_RANDOM_DAILY_COUNT,
        ),
        dailyReminderRandomStartHour = startHr,
        dailyReminderRandomEndHour = endHr,
        completedAtMillis = if (item.completed) item.completedAtMillis?.takeIf { it >= 0L } else null,
        children = sanitizeChildren(item.children),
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
    milestoneId: String?,
    parentTaskId: String?,
    sortOrder: Int?,
    aimOnly: Boolean,
    manualActive: Boolean,
    taskType: com.example.data.model.TaskType,
    priorityBySubtasks: Boolean,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>,
  ): Result<String> = runCatching {
    val cleanTitle = title.trim()
    val cleanNotes = notes.trim()
    val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val cleanMilestoneId = if (cleanAimId != null) {
      milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
    } else null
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
      milestoneId = cleanMilestoneId,
      parentTaskId = parentTaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
      sortOrder = sortOrder?.coerceIn(0, 1_000_000),
      aimOnly = aimOnly,
      manualActive = taskType == com.example.data.model.TaskType.STANDARD && dueAtMillis == null && manualActive,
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
      taskType = taskType.name,
      priorityBySubtasks = priorityBySubtasks,
      dailyLogs = sanitizeDailyLogs(dailyLogs),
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
    milestoneId: String?,
    parentTaskId: String?,
    sortOrder: Int?,
    aimOnly: Boolean,
    manualActive: Boolean,
    taskType: com.example.data.model.TaskType,
    priorityBySubtasks: Boolean,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>?,
  ): Result<Unit> = runCatching {
    val cleanTitle = title.trim()
    val cleanNotes = notes.trim()
    val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val cleanMilestoneId = if (cleanAimId != null) {
      milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
    } else null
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
            milestoneId = cleanMilestoneId,
            parentTaskId = parentTaskId?.trim()?.takeIf { it.isNotEmpty() && it != taskId }?.take(128),
            sortOrder = sortOrder?.coerceIn(0, 1_000_000),
            aimOnly = aimOnly,
            manualActive = taskType == com.example.data.model.TaskType.STANDARD && dueAtMillis == null && manualActive,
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
            taskType = taskType.name,
            priorityBySubtasks = priorityBySubtasks,
            dailyLogs = if (dailyLogs != null) sanitizeDailyLogs(dailyLogs) else existing.dailyLogs,
            subtasks = cleanSubtasks,
            updatedAt = now,
          )
        } else {
          existing
        }
      }
    }
  }

  override suspend fun updateTaskSubtasks(
    taskId: String,
    subtasks: List<SubtaskItem>,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>?,
  ): Result<Unit> = runCatching {
    val cleanSubtasks = sanitizeSubtasks(subtasks)
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == taskId) {
          existing.copy(
            subtasks = cleanSubtasks,
            dailyLogs = if (dailyLogs != null) sanitizeDailyLogs(dailyLogs) else existing.dailyLogs,
            updatedAt = now,
          )
        } else {
          existing
        }
      }
    }
  }

  override suspend fun updateTaskDailyLogs(
    taskId: String,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>,
  ): Result<Unit> = runCatching {
    val cleanLogs = sanitizeDailyLogs(dailyLogs)
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == taskId) {
          existing.copy(dailyLogs = cleanLogs, updatedAt = now)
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

  override suspend fun deleteTasksBatch(taskIds: List<String>): Result<Unit> = runCatching {
    val removeSet = taskIds.filter { it.isNotBlank() }.toSet()
    if (removeSet.isEmpty()) return@runCatching
    store.mutate { list -> list.filterNot { it.id in removeSet } }
  }

  override suspend fun batchUpdateTaskSortOrders(updates: List<Pair<String, Int>>): Result<Unit> = runCatching {
    if (updates.isEmpty()) return@runCatching
    val orderMap = updates.associate { (id, order) -> id to order.coerceIn(0, 1_000_000) }
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        val nextOrder = orderMap[existing.id]
        if (nextOrder != null) existing.copy(sortOrder = nextOrder, updatedAt = now) else existing
      }
    }
  }

  override suspend fun reparentTasksBatch(
    taskUpdates: List<ReparentTaskPatch>,
    journalUpdates: List<ReparentJournalPatch>,
    blockUpdates: List<ReparentBlockPatch>,
  ): Result<Unit> = runCatching {
    if (taskUpdates.isEmpty()) return@runCatching
    val patchMap = taskUpdates.associateBy { it.taskId }
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        val patch = patchMap[existing.id] ?: return@map existing
        val cleanAimId = patch.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
        val cleanMsId = if (cleanAimId != null) patch.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64) else null
        val cleanParentId = patch.parentTaskId?.trim()?.takeIf { it.isNotEmpty() && it != existing.id }?.take(128)
        existing.copy(
          aimId = cleanAimId,
          milestoneId = cleanMsId,
          parentTaskId = cleanParentId,
          aimOnly = patch.aimOnly ?: existing.aimOnly,
          completed = if (patch.reopen) false else existing.completed,
          completedAtMillis = if (patch.reopen) null else existing.completedAtMillis,
          updatedAt = now,
        )
      }
    }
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
        milestoneId = if (!task.aimId.isNullOrBlank()) {
          task.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
        } else null,
        parentTaskId = task.parentTaskId?.trim()?.takeIf { it.isNotEmpty() && it != cleanId }?.take(128),
        sortOrder = task.sortOrder?.coerceIn(0, 1_000_000),
        aimOnly = task.aimOnly,
        manualActive = task.manualActive,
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
        taskType = task.taskTypeEnum.name,
        priorityBySubtasks = task.priorityBySubtasks,
        dailyLogs = sanitizeDailyLogs(task.dailyLogs),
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
