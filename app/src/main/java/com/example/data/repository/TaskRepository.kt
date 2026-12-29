package com.example.data.repository

import android.content.Context
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class SyncedTasksSnapshot(
  val tasks: List<TaskItem>,
  val hasPendingWrites: Boolean,
  val isFromCache: Boolean,
)

class TaskRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(FirestoreProvider.getInstance(context))

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeTasks(userId: String): Flow<SyncedTasksSnapshot> = flow {
    val activeUid = requireUserId()
    check(activeUid == userId) { "Signed-in user changed; refusing cross-user listener." }
    val path = "users/$userId/tasks"

    emitAll(
      db.collection("users")
        .document(userId)
        .collection("tasks")
        .snapshots(MetadataChanges.INCLUDE)
        .map { snapshot ->
          val items = snapshot.toObjects(
            TaskItem::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          SyncedTasksSnapshot(
            tasks = items,
            hasPendingWrites = snapshot.metadata.hasPendingWrites(),
            isFromCache = snapshot.metadata.isFromCache,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  private fun sanitizeChildren(children: List<com.example.data.model.SubtaskChildItem>): List<com.example.data.model.SubtaskChildItem> {
    val seen = HashSet<String>()
    return children.mapNotNull { item ->
      val cleanTitle = item.title.trim().take(com.example.data.model.SubtaskChildItem.MAX_TITLE_LENGTH)
      if (cleanTitle.isEmpty()) return@mapNotNull null
      val cleanId = item.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        .take(com.example.data.model.SubtaskChildItem.MAX_ID_LENGTH)
        .ifEmpty { "ch_${UUID.randomUUID().toString().take(12)}" }
      if (!seen.add(cleanId)) return@mapNotNull null
      val cleanNotes = item.notes.trim().take(com.example.data.model.SubtaskChildItem.MAX_NOTES_LENGTH)
      val cleanPrio = item.priority?.let { TaskPriority.fromRaw(it).name }
      val cleanCat = item.category?.trim()?.take(TaskItem.MAX_CATEGORY_LENGTH)?.takeIf { it.isNotEmpty() }
      val safeDue = item.dueAtMillis?.takeIf { it >= 0L }
      val safeCompletedAt = if (item.completed) item.completedAtMillis?.takeIf { it >= 0L } else null
      com.example.data.model.SubtaskChildItem(
        id = cleanId,
        title = cleanTitle,
        completed = item.completed,
        notes = cleanNotes,
        priority = cleanPrio,
        category = cleanCat,
        dueAtMillis = safeDue,
        completedAtMillis = safeCompletedAt,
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
        completedSubtaskIds = raw.completedSubtaskIds.map { it.trim().take(SubtaskItem.MAX_ID_LENGTH) }
          .filter { it.isNotEmpty() }.distinct().take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_SUBTASK_IDS),
        completedChildKeys = raw.completedChildKeys.map { it.trim().take(140) }
          .filter { it.isNotEmpty() }.distinct().take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_CHILD_KEYS),
        updatedAtMillis = raw.updatedAtMillis?.takeIf { it >= 0L },
      )
    }
    return byDay.values.sortedByDescending { it.dayKey }.take(com.example.data.model.DailyTaskLogEntry.MAX_LOGS)
  }

  private fun serializeDailyLogs(logs: List<com.example.data.model.DailyTaskLogEntry>): List<Map<String, Any>> {
    return sanitizeDailyLogs(logs).map { lg ->
      buildMap {
        put("dayKey", lg.dayKey)
        put("note", lg.note)
        put("completed", lg.completed)
        if (lg.completedSubtaskIds.isNotEmpty()) put("completedSubtaskIds", lg.completedSubtaskIds)
        if (lg.completedChildKeys.isNotEmpty()) put("completedChildKeys", lg.completedChildKeys)
        lg.updatedAtMillis?.let { put("updatedAtMillis", it) }
      }
    }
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

  private fun serializeSubtasks(subtasks: List<SubtaskItem>): List<Map<String, Any>> {
    return sanitizeSubtasks(subtasks).map { sub ->
      buildMap {
        put("id", sub.id)
        put("title", sub.title)
        put("completed", sub.completed)
        if (sub.notes.isNotEmpty()) put("notes", sub.notes)
        sub.priority?.let { put("priority", it) }
        sub.category?.let { put("category", it) }
        sub.dueAtMillis?.let { put("dueAtMillis", it) }
        if (sub.reminderEnabled) put("reminderEnabled", true)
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
        sub.completedAtMillis?.let { put("completedAtMillis", it) }
        if (sub.children.isNotEmpty()) {
          put(
            "children",
            sub.children.map { ch ->
              buildMap {
                put("id", ch.id)
                put("title", ch.title)
                put("completed", ch.completed)
                if (ch.notes.isNotEmpty()) put("notes", ch.notes)
                ch.priority?.let { put("priority", it) }
                ch.category?.let { put("category", it) }
                ch.dueAtMillis?.let { put("dueAtMillis", it) }
                ch.completedAtMillis?.let { put("completedAtMillis", it) }
              }
            }
          )
        }
      }
    }
  }

  suspend fun createTask(
    userId: String,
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
    aimOnly: Boolean = false,
    manualActive: Boolean = false,
    parentTaskId: String? = null,
    sortOrder: Int? = null,
    taskType: com.example.data.model.TaskType = com.example.data.model.TaskType.STANDARD,
    priorityBySubtasks: Boolean = false,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry> = emptyList(),
  ): Result<String> {
    var docPath = "users/$userId/tasks"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }

      val cleanTitle = title.trim()
      val cleanNotes = notes.trim()
      val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
      val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanMilestoneId = if (cleanAimId != null) {
        milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
      } else null
      val cleanParentTaskId = parentTaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val safeSortOrder = sortOrder?.coerceIn(0, 1_000_000)
      val safeDailyHour = dailyReminderHour.coerceIn(0, 23)
      val safeDailyMinute = dailyReminderMinute.coerceIn(0, 59)
      val safeRandomCount = dailyReminderRandomCount.coerceIn(
        TaskItem.MIN_RANDOM_DAILY_COUNT,
        TaskItem.MAX_RANDOM_DAILY_COUNT,
      )
      val safeRandomStartHour = dailyReminderRandomStartHour.coerceIn(0, 23)
      val safeRandomEndHour = dailyReminderRandomEndHour.coerceIn(safeRandomStartHour, 23)
      val serializedSubtasks = serializeSubtasks(subtasks)
      val serializedLogs = serializeDailyLogs(dailyLogs)
      require(cleanTitle.isNotEmpty() && cleanTitle.length <= TaskItem.MAX_TITLE_LENGTH) {
        "Title must be between 1 and ${TaskItem.MAX_TITLE_LENGTH} characters."
      }
      require(cleanNotes.length <= TaskItem.MAX_NOTES_LENGTH) {
        "Notes must be ${TaskItem.MAX_NOTES_LENGTH} characters or fewer."
      }
      require(cleanCategory.length <= TaskItem.MAX_CATEGORY_LENGTH) {
        "Category must be ${TaskItem.MAX_CATEGORY_LENGTH} characters or fewer."
      }
      if (dueAtMillis != null) {
        require(dueAtMillis >= 0L) { "Due date cannot be negative." }
      }

      val docRef = db.collection("users").document(userId).collection("tasks").document()
      docPath = docRef.path

      val rawPayload = mutableMapOf<String, Any?>(
        "userId" to userId,
        "title" to cleanTitle,
        "notes" to cleanNotes,
        "priority" to priority.name,
        "category" to cleanCategory,
        "aimId" to cleanAimId,
        "milestoneId" to cleanMilestoneId,
        "aimOnly" to aimOnly,
        "manualActive" to (taskType == com.example.data.model.TaskType.STANDARD && dueAtMillis == null && manualActive),
        "parentTaskId" to cleanParentTaskId,
        "sortOrder" to safeSortOrder,
        "dueAtMillis" to dueAtMillis,
        "reminderEnabled" to (reminderEnabled && dueAtMillis != null),
        "dailyReminderEnabled" to dailyReminderEnabled,
        "dailyReminderHour" to safeDailyHour,
        "dailyReminderMinute" to safeDailyMinute,
        "dailyReminderRandomEnabled" to dailyReminderRandomEnabled,
        "dailyReminderRandomCount" to safeRandomCount,
        "dailyReminderRandomStartHour" to safeRandomStartHour,
        "dailyReminderRandomEndHour" to safeRandomEndHour,
        "completed" to false,
        "taskType" to taskType.name,
        "priorityBySubtasks" to priorityBySubtasks,
        "dailyLogs" to serializedLogs,
        "subtasks" to serializedSubtasks,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      @Suppress("UNCHECKED_CAST")
      val payload = rawPayload.filterValues { it != null } as Map<String, Any>

      val writeTask = docRef.set(payload).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.CREATE, docPath)
      }
      withTimeoutOrNull(1200L) { writeTask.await() }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateTask(
    userId: String,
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
    aimOnly: Boolean = false,
    manualActive: Boolean = false,
    parentTaskId: String? = null,
    sortOrder: Int? = null,
    taskType: com.example.data.model.TaskType = com.example.data.model.TaskType.STANDARD,
    priorityBySubtasks: Boolean = false,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>? = null,
  ): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(taskId.isNotBlank()) { "Task ID must not be blank for update." }

      val cleanTitle = title.trim()
      val cleanNotes = notes.trim()
      val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
      val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanMilestoneId = if (cleanAimId != null) {
        milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
      } else null
      val cleanParentTaskId = parentTaskId?.trim()?.takeIf { it.isNotEmpty() && it != taskId }?.take(128)
      val safeSortOrder = sortOrder?.coerceIn(0, 1_000_000)
      val safeDailyHour = dailyReminderHour.coerceIn(0, 23)
      val safeDailyMinute = dailyReminderMinute.coerceIn(0, 59)
      val safeRandomCount = dailyReminderRandomCount.coerceIn(
        TaskItem.MIN_RANDOM_DAILY_COUNT,
        TaskItem.MAX_RANDOM_DAILY_COUNT,
      )
      val safeRandomStartHour = dailyReminderRandomStartHour.coerceIn(0, 23)
      val safeRandomEndHour = dailyReminderRandomEndHour.coerceIn(safeRandomStartHour, 23)
      val serializedSubtasks = serializeSubtasks(subtasks)
      require(cleanTitle.isNotEmpty() && cleanTitle.length <= TaskItem.MAX_TITLE_LENGTH) {
        "Title must be between 1 and ${TaskItem.MAX_TITLE_LENGTH} characters."
      }
      require(cleanNotes.length <= TaskItem.MAX_NOTES_LENGTH) {
        "Notes must be ${TaskItem.MAX_NOTES_LENGTH} characters or fewer."
      }
      require(cleanCategory.length <= TaskItem.MAX_CATEGORY_LENGTH) {
        "Category must be ${TaskItem.MAX_CATEGORY_LENGTH} characters or fewer."
      }
      if (dueAtMillis != null) {
        require(dueAtMillis >= 0L) { "Due date cannot be negative." }
      }

      val docRef = db.collection("users").document(userId).collection("tasks").document(taskId)
      docPath = docRef.path

      val nextCompletedAt: Any = if (completed) {
        existingCompletedAtMillis ?: System.currentTimeMillis()
      } else {
        FieldValue.delete()
      }

      val updates = buildMap<String, Any> {
        put("title", cleanTitle)
        put("notes", cleanNotes)
        put("priority", priority.name)
        put("category", cleanCategory)
        put("aimId", cleanAimId ?: FieldValue.delete())
        put("milestoneId", cleanMilestoneId ?: FieldValue.delete())
        put("aimOnly", aimOnly)
        put("manualActive", taskType == com.example.data.model.TaskType.STANDARD && dueAtMillis == null && manualActive)
        put("parentTaskId", cleanParentTaskId ?: FieldValue.delete())
        put("sortOrder", safeSortOrder ?: FieldValue.delete())
        put("dueAtMillis", dueAtMillis ?: FieldValue.delete())
        put("reminderEnabled", reminderEnabled && dueAtMillis != null && !completed)
        put("dailyReminderEnabled", dailyReminderEnabled)
        put("dailyReminderHour", safeDailyHour)
        put("dailyReminderMinute", safeDailyMinute)
        put("dailyReminderRandomEnabled", dailyReminderRandomEnabled)
        put("dailyReminderRandomCount", safeRandomCount)
        put("dailyReminderRandomStartHour", safeRandomStartHour)
        put("dailyReminderRandomEndHour", safeRandomEndHour)
        put("completed", completed)
        put("completedAtMillis", nextCompletedAt)
        put("taskType", taskType.name)
        put("priorityBySubtasks", priorityBySubtasks)
        if (dailyLogs != null) put("dailyLogs", serializeDailyLogs(dailyLogs))
        put("subtasks", serializedSubtasks)
        put("updatedAt", FieldValue.serverTimestamp())
      }

      val writeTask = docRef.update(updates).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.UPDATE, docPath)
      }
      withTimeoutOrNull(1200L) { writeTask.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateTaskSubtasks(
    userId: String,
    taskId: String,
    subtasks: List<SubtaskItem>,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>? = null,
  ): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(taskId.isNotBlank()) { "Task ID must not be blank for subtask update." }

      val docRef = db.collection("users").document(userId).collection("tasks").document(taskId)
      docPath = docRef.path

      val updates = buildMap<String, Any> {
        put("subtasks", serializeSubtasks(subtasks))
        if (dailyLogs != null) put("dailyLogs", serializeDailyLogs(dailyLogs))
        put("updatedAt", FieldValue.serverTimestamp())
      }

      val writeTask = docRef.update(updates).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.UPDATE, docPath)
      }
      withTimeoutOrNull(1200L) { writeTask.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateTaskDailyLogs(
    userId: String,
    taskId: String,
    dailyLogs: List<com.example.data.model.DailyTaskLogEntry>,
  ): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(taskId.isNotBlank()) { "Task ID must not be blank for daily log update." }

      val docRef = db.collection("users").document(userId).collection("tasks").document(taskId)
      docPath = docRef.path

      val updates = mapOf<String, Any>(
        "dailyLogs" to serializeDailyLogs(dailyLogs),
        "updatedAt" to FieldValue.serverTimestamp(),
      )

      val writeTask = docRef.update(updates).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.UPDATE, docPath)
      }
      withTimeoutOrNull(1200L) { writeTask.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun toggleTaskCompletion(
    userId: String,
    taskId: String,
    completed: Boolean,
  ): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(taskId.isNotBlank()) { "Task ID must not be blank for completion toggle." }

      val docRef = db.collection("users").document(userId).collection("tasks").document(taskId)
      docPath = docRef.path

      val updates = mapOf<String, Any>(
        "completed" to completed,
        "completedAtMillis" to if (completed) System.currentTimeMillis() else FieldValue.delete(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )

      val writeTask = docRef.update(updates).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.UPDATE, docPath)
      }
      withTimeoutOrNull(1200L) { writeTask.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(taskId.isNotBlank()) { "Task ID must not be blank for delete." }

      val docRef = db.collection("users").document(userId).collection("tasks").document(taskId)
      docPath = docRef.path

      val writeTask = docRef.delete().addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.DELETE, docPath)
      }
      withTimeoutOrNull(1200L) { writeTask.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteTasksBatch(userId: String, taskIds: List<String>): Result<Unit> {
    if (taskIds.isEmpty()) return Result.success(Unit)
    val docPath = "users/$userId/tasks"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user delete." }
      val col = db.collection("users").document(userId).collection("tasks")
      for (chunk in taskIds.chunked(400)) {
        val batch = db.batch()
        chunk.forEach { id ->
          if (id.isNotBlank()) batch.delete(col.document(id))
        }
        val task = batch.commit().addOnFailureListener { e ->
          handleFirestoreError(e, OperationType.DELETE, docPath)
        }
        withTimeoutOrNull(2000L) { task.await() }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun batchUpdateTaskSortOrders(
    userId: String,
    updates: List<Pair<String, Int>>,
  ): Result<Unit> {
    if (updates.isEmpty()) return Result.success(Unit)
    val docPath = "users/$userId/tasks"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user update." }
      val col = db.collection("users").document(userId).collection("tasks")
      for (chunk in updates.chunked(400)) {
        val batch = db.batch()
        chunk.forEach { (id, order) ->
          if (id.isNotBlank()) {
            batch.update(
              col.document(id),
              mapOf(
                "sortOrder" to order.coerceIn(0, 1_000_000),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }
        val task = batch.commit().addOnFailureListener { e ->
          handleFirestoreError(e, OperationType.UPDATE, docPath)
        }
        withTimeoutOrNull(2000L) { task.await() }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun reparentTasksBatch(
    userId: String,
    taskUpdates: List<ReparentTaskPatch>,
    journalUpdates: List<ReparentJournalPatch> = emptyList(),
    blockUpdates: List<ReparentBlockPatch> = emptyList(),
  ): Result<Unit> {
    if (taskUpdates.isEmpty() && journalUpdates.isEmpty() && blockUpdates.isEmpty()) {
      return Result.success(Unit)
    }
    val docPath = "users/$userId/tasks"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user batch move." }
      val userDoc = db.collection("users").document(userId)
      val ops = mutableListOf<com.google.firebase.firestore.WriteBatch.() -> Unit>()
      for (t in taskUpdates) {
        if (t.taskId.isBlank()) continue
        val ref = userDoc.collection("tasks").document(t.taskId)
        val cleanAimId = t.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
        val cleanMsId = if (cleanAimId != null) t.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64) else null
        val cleanParentId = t.parentTaskId?.trim()?.takeIf { it.isNotEmpty() && it != t.taskId }?.take(128)
        val map = buildMap<String, Any> {
          put("aimId", cleanAimId ?: FieldValue.delete())
          put("milestoneId", cleanMsId ?: FieldValue.delete())
          put("parentTaskId", cleanParentId ?: FieldValue.delete())
          if (t.aimOnly != null) put("aimOnly", t.aimOnly)
          if (t.reopen) {
            put("completed", false)
            put("completedAtMillis", FieldValue.delete())
          }
          put("updatedAt", FieldValue.serverTimestamp())
        }
        ops += { update(ref, map) }
      }
      for (j in journalUpdates) {
        if (j.entryId.isBlank()) continue
        val ref = userDoc.collection("journalEntries").document(j.entryId)
        val cleanAimId = j.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
        val cleanMsId = if (cleanAimId != null) j.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(128) else null
        ops += {
          update(
            ref,
            mapOf(
              "aimId" to (cleanAimId ?: FieldValue.delete()),
              "milestoneId" to (cleanMsId ?: FieldValue.delete()),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }
      for (b in blockUpdates) {
        if (b.blockId.isBlank()) continue
        val ref = userDoc.collection("timeBlocks").document(b.blockId)
        val cleanAimId = b.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
        ops += {
          update(
            ref,
            mapOf(
              "aimId" to (cleanAimId ?: FieldValue.delete()),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }
      for (chunk in ops.chunked(400)) {
        val batch = db.batch()
        chunk.forEach { it(batch) }
        val task = batch.commit().addOnFailureListener { e ->
          handleFirestoreError(e, OperationType.UPDATE, docPath)
        }
        withTimeoutOrNull(2500L) { task.await() }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun upsertTaskFromSync(
    userId: String,
    task: TaskItem,
    existsLocally: Boolean,
  ): Result<Unit> {
    val safeId = sanitizeFirestoreDocId(task.id)
    var docPath = "users/$userId/tasks/$safeId"
    if (existsLocally) {
      val updateResult = updateTask(
        userId = userId,
        taskId = safeId,
        title = task.title.trim().take(TaskItem.MAX_TITLE_LENGTH).ifBlank { "Untitled task" },
        notes = task.notes.trim().take(TaskItem.MAX_NOTES_LENGTH),
        priority = task.priorityTier,
        category = task.category.trim().take(TaskItem.MAX_CATEGORY_LENGTH).ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
        dueAtMillis = task.dueAtMillis?.takeIf { it >= 0L },
        reminderEnabled = task.reminderEnabled,
        dailyReminderEnabled = task.dailyReminderEnabled,
        dailyReminderHour = task.dailyReminderHour,
        dailyReminderMinute = task.dailyReminderMinute,
        dailyReminderRandomEnabled = task.dailyReminderRandomEnabled,
        dailyReminderRandomCount = task.dailyReminderRandomCount,
        dailyReminderRandomStartHour = task.dailyReminderRandomStartHour,
        dailyReminderRandomEndHour = task.dailyReminderRandomEndHour,
        completed = task.completed,
        existingCompletedAtMillis = task.completedAtMillis?.takeIf { it >= 0L },
        subtasks = task.subtasks,
        aimId = task.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
        milestoneId = task.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
        aimOnly = task.aimOnly,
        manualActive = task.manualActive,
        parentTaskId = task.parentTaskId?.trim()?.takeIf { it.isNotEmpty() && it != safeId }?.take(128),
        sortOrder = task.sortOrder?.coerceIn(0, 1_000_000),
        taskType = task.taskTypeEnum,
        priorityBySubtasks = task.priorityBySubtasks,
        dailyLogs = task.dailyLogs,
      )
      if (updateResult.isSuccess) return updateResult
      val err = updateResult.exceptionOrNull() as? FirebaseFirestoreException
      if (err?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
        return updateResult
      }
    }

    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      val cleanTitle = task.title.trim().take(TaskItem.MAX_TITLE_LENGTH).ifBlank { "Untitled task" }
      val cleanNotes = task.notes.trim().take(TaskItem.MAX_NOTES_LENGTH)
      val cleanCategory = task.category.trim().take(TaskItem.MAX_CATEGORY_LENGTH)
        .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
      val cleanAimId = task.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanMilestoneId = if (cleanAimId != null) {
        task.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
      } else null
      val safeDue = task.dueAtMillis?.takeIf { it >= 0L }
      val safeCompletedAt = if (task.completed) {
        task.completedAtMillis?.takeIf { it >= 0L } ?: System.currentTimeMillis()
      } else {
        null
      }
      val safeRandomCount = task.dailyReminderRandomCount.coerceIn(
        TaskItem.MIN_RANDOM_DAILY_COUNT,
        TaskItem.MAX_RANDOM_DAILY_COUNT,
      )
      val safeRandomStartHour = task.dailyReminderRandomStartHour.coerceIn(0, 23)
      val safeRandomEndHour = task.dailyReminderRandomEndHour.coerceIn(safeRandomStartHour, 23)

      val docRef = db.collection("users").document(userId).collection("tasks").document(safeId)
      docPath = docRef.path
      val rawPayload = mutableMapOf<String, Any?>(
        "userId" to userId,
        "title" to cleanTitle,
        "notes" to cleanNotes,
        "priority" to task.priorityTier.name,
        "category" to cleanCategory,
        "aimId" to cleanAimId,
        "milestoneId" to cleanMilestoneId,
        "aimOnly" to task.aimOnly,
        "manualActive" to task.manualActive,
        "parentTaskId" to task.parentTaskId?.trim()?.takeIf { it.isNotEmpty() && it != safeId }?.take(128),
        "sortOrder" to task.sortOrder?.coerceIn(0, 1_000_000),
        "dueAtMillis" to safeDue,
        "reminderEnabled" to (task.reminderEnabled && safeDue != null && !task.completed),
        "dailyReminderEnabled" to task.dailyReminderEnabled,
        "dailyReminderHour" to task.dailyReminderHour.coerceIn(0, 23),
        "dailyReminderMinute" to task.dailyReminderMinute.coerceIn(0, 59),
        "dailyReminderRandomEnabled" to task.dailyReminderRandomEnabled,
        "dailyReminderRandomCount" to safeRandomCount,
        "dailyReminderRandomStartHour" to safeRandomStartHour,
        "dailyReminderRandomEndHour" to safeRandomEndHour,
        "completed" to task.completed,
        "completedAtMillis" to safeCompletedAt,
        "taskType" to task.taskTypeEnum.name,
        "priorityBySubtasks" to task.priorityBySubtasks,
        "dailyLogs" to serializeDailyLogs(task.dailyLogs),
        "subtasks" to serializeSubtasks(task.subtasks),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      @Suppress("UNCHECKED_CAST")
      val payload = rawPayload.filterValues { it != null } as Map<String, Any>
      val writeTask = docRef.set(payload).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.CREATE, docPath)
      }
      withTimeoutOrNull(1200L) { writeTask.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  private fun sanitizeFirestoreDocId(rawId: String): String {
    val cleaned = rawId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
    return cleaned.ifBlank { "sync_${UUID.randomUUID().toString().take(24)}" }
  }
}
