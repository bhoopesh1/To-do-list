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

  private fun serializeSubtasks(subtasks: List<SubtaskItem>): List<Map<String, Any>> {
    return sanitizeSubtasks(subtasks).map { sub ->
      buildMap {
        put("id", sub.id)
        put("title", sub.title)
        put("completed", sub.completed)
        sub.dueAtMillis?.let { put("dueAtMillis", it) }
        put("reminderEnabled", sub.reminderEnabled)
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
  ): Result<String> {
    var docPath = "users/$userId/tasks"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }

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

      val docRef = db.collection("users").document(userId).collection("tasks").document()
      docPath = docRef.path

      val rawPayload = mutableMapOf<String, Any?>(
        "userId" to userId,
        "title" to cleanTitle,
        "notes" to cleanNotes,
        "priority" to priority.name,
        "category" to cleanCategory,
        "aimId" to cleanAimId,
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
        "subtasks" to serializedSubtasks,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      @Suppress("UNCHECKED_CAST")
      val payload = rawPayload.filterValues { it != null } as Map<String, Any>

      val writeTask = docRef.set(payload).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.CREATE, docPath)
      }
      // Await briefly if online to surface rule errors immediately; return smoothly if offline-queued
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

      val updates = mapOf<String, Any>(
        "title" to cleanTitle,
        "notes" to cleanNotes,
        "priority" to priority.name,
        "category" to cleanCategory,
        "aimId" to (cleanAimId ?: FieldValue.delete()),
        "dueAtMillis" to (dueAtMillis ?: FieldValue.delete()),
        "reminderEnabled" to (reminderEnabled && dueAtMillis != null && !completed),
        "dailyReminderEnabled" to dailyReminderEnabled,
        "dailyReminderHour" to safeDailyHour,
        "dailyReminderMinute" to safeDailyMinute,
        "dailyReminderRandomEnabled" to dailyReminderRandomEnabled,
        "dailyReminderRandomCount" to safeRandomCount,
        "dailyReminderRandomStartHour" to safeRandomStartHour,
        "dailyReminderRandomEndHour" to safeRandomEndHour,
        "completed" to completed,
        "completedAtMillis" to nextCompletedAt,
        "subtasks" to serializedSubtasks,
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

  suspend fun updateTaskSubtasks(
    userId: String,
    taskId: String,
    subtasks: List<SubtaskItem>,
  ): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(taskId.isNotBlank()) { "Task ID must not be blank for subtask update." }

      val docRef = db.collection("users").document(userId).collection("tasks").document(taskId)
      docPath = docRef.path

      val updates = mapOf<String, Any>(
        "subtasks" to serializeSubtasks(subtasks),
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
