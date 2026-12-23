package com.example.data.repository

import android.content.Context
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.DailyTaskLogEntry
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.WeeklyArchivedTask
import com.example.data.model.WeeklyProgressSnapshot
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class SyncedWeeklySnapshotsState(
  val snapshots: List<WeeklyProgressSnapshot>,
  val hasPendingWrites: Boolean,
  val isFromCache: Boolean,
)

class WeeklySnapshotRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(FirestoreProvider.getInstance(context))

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeSnapshots(userId: String): Flow<SyncedWeeklySnapshotsState> = flow {
    val activeUid = requireUserId()
    check(activeUid == userId) { "Signed-in user changed; refusing cross-user listener." }
    val path = "users/$userId/weeklySnapshots"

    emitAll(
      db.collection("users")
        .document(userId)
        .collection("weeklySnapshots")
        .orderBy("weekEndKey", Query.Direction.DESCENDING)
        .limit(WeeklyProgressSnapshot.MAX_SNAPSHOTS_OBSERVED.toLong())
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
          val items = snap.toObjects(
            WeeklyProgressSnapshot::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          SyncedWeeklySnapshotsState(
            snapshots = items,
            hasPendingWrites = snap.metadata.hasPendingWrites(),
            isFromCache = snap.metadata.isFromCache,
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

  suspend fun upsertSnapshot(userId: String, snapshot: WeeklyProgressSnapshot): Result<Unit> {
    val safeId = sanitizeId(snapshot.id)
    var docPath = "users/$userId/weeklySnapshots/$safeId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      val docRef = db.collection("users").document(userId).collection("weeklySnapshots").document(safeId)
      docPath = docRef.path

      val payload = mapOf<String, Any>(
        "userId" to userId,
        "weekStartKey" to snapshot.weekStartKey.trim().take(16),
        "weekEndKey" to snapshot.weekEndKey.trim().take(16),
        "createdAtMillis" to snapshot.createdAtMillis.coerceAtLeast(0L),
        "completionRate" to snapshot.completionRate.coerceIn(0, 100),
        "stats" to mapOf(
          "completedTasksCount" to snapshot.stats.completedTasksCount.coerceAtLeast(0),
          "overdueTasksCount" to snapshot.stats.overdueTasksCount.coerceAtLeast(0),
          "dailyTasksCount" to snapshot.stats.dailyTasksCount.coerceAtLeast(0),
          "dailyCheckInsCount" to snapshot.stats.dailyCheckInsCount.coerceAtLeast(0),
          "blocksTotalCount" to snapshot.stats.blocksTotalCount.coerceAtLeast(0),
          "blocksCompletedCount" to snapshot.stats.blocksCompletedCount.coerceAtLeast(0),
          "focusedMinutes" to snapshot.stats.focusedMinutes.coerceAtLeast(0),
          "reflectionsCount" to snapshot.stats.reflectionsCount.coerceAtLeast(0),
        ),
        "completedTasks" to snapshot.completedTasks.take(WeeklyProgressSnapshot.MAX_ARCHIVED_TASKS).map(::archivedTaskToMap),
        "overdueTasks" to snapshot.overdueTasks.take(WeeklyProgressSnapshot.MAX_ARCHIVED_TASKS).map(::archivedTaskToMap),
        "dailySummary" to snapshot.dailySummary.take(WeeklyProgressSnapshot.MAX_DAILY_SUMMARIES).map { d ->
          mapOf(
            "taskId" to d.taskId.trim().take(128),
            "title" to d.title.trim().take(TaskItem.MAX_TITLE_LENGTH),
            "category" to d.category.trim().take(TaskItem.MAX_CATEGORY_LENGTH).ifBlank { "Daily" },
            "daysCompleted" to d.daysCompleted.coerceIn(0, 7),
            "streak" to d.streak.coerceAtLeast(0),
            "completedDayKeys" to d.completedDayKeys.take(7).map { it.trim().take(16) },
            "notes" to d.notes.take(7).map { n ->
              mapOf(
                "dayKey" to n.dayKey.trim().take(16),
                "note" to n.note.trim().take(DailyTaskLogEntry.MAX_NOTE_LENGTH),
              )
            },
          )
        },
        "timeBlocks" to snapshot.timeBlocks.take(WeeklyProgressSnapshot.MAX_TIME_BLOCKS).map { b ->
          mapOf(
            "id" to b.id.trim().take(128),
            "title" to b.title.trim().take(TaskItem.MAX_TITLE_LENGTH),
            "dayKey" to b.dayKey.trim().take(16),
            "startMinuteOfDay" to b.startMinuteOfDay.coerceIn(0, 1439),
            "durationMinutes" to b.durationMinutes.coerceIn(5, com.example.data.model.TimeBlockItem.MAX_DURATION_MINUTES),
            "category" to b.category.trim().take(TaskItem.MAX_CATEGORY_LENGTH).ifBlank { "Work" },
            "completed" to b.completed,
          )
        },
        "reflections" to snapshot.reflections.take(WeeklyProgressSnapshot.MAX_REFLECTIONS).map { r ->
          mapOf(
            "id" to r.id.trim().take(128),
            "dayKey" to r.dayKey.trim().take(16),
            "title" to r.title.trim().take(TaskItem.MAX_TITLE_LENGTH),
            "mood" to r.moodTier.name,
            "energyLevel" to r.energyLevel.coerceIn(1, 5),
          )
        },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )

      val writeTask = docRef.set(payload).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.CREATE, docPath)
      }
      withTimeoutOrNull(1500L) { writeTask.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteSnapshot(userId: String, snapshotId: String): Result<Unit> {
    var docPath = "users/$userId/weeklySnapshots/$snapshotId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user delete." }
      val docRef = db.collection("users").document(userId).collection("weeklySnapshots").document(snapshotId)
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
      val tasksCol = db.collection("users").document(userId).collection("tasks")
      for (chunk in taskIds.chunked(400)) {
        val batch = db.batch()
        chunk.forEach { taskId ->
          if (taskId.isNotBlank()) batch.delete(tasksCol.document(taskId))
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

  private fun archivedTaskToMap(t: WeeklyArchivedTask): Map<String, Any?> = buildMap {
    put("id", t.id.trim().take(128))
    put("title", t.title.trim().take(TaskItem.MAX_TITLE_LENGTH))
    put("notes", t.notes.trim().take(TaskItem.MAX_NOTES_LENGTH))
    put("priority", TaskPriority.fromRaw(t.priority).name)
    put("category", t.category.trim().take(TaskItem.MAX_CATEGORY_LENGTH).ifBlank { "Personal" })
    put("aimId", t.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128))
    put("dueAtMillis", t.dueAtMillis?.takeIf { it >= 0L })
    put("completedAtMillis", t.completedAtMillis?.takeIf { it >= 0L })
    put("subtaskDone", t.subtaskDone.coerceAtLeast(0))
    put("subtaskTotal", t.subtaskTotal.coerceAtLeast(0))
    put("subtasks", t.subtasks.take(TaskItem.MAX_SUBTASKS).map(::subtaskToMap))
  }

  private fun subtaskToMap(s: SubtaskItem): Map<String, Any> = buildMap {
    put("id", s.id.trim().take(SubtaskItem.MAX_ID_LENGTH))
    put("title", s.title.trim().take(SubtaskItem.MAX_TITLE_LENGTH))
    put("completed", s.completed)
    if (s.notes.isNotEmpty()) put("notes", s.notes.trim().take(SubtaskItem.MAX_NOTES_LENGTH))
    s.priority?.let { put("priority", TaskPriority.fromRaw(it).name) }
    s.category?.takeIf { it.isNotBlank() }?.let { put("category", it.trim().take(TaskItem.MAX_CATEGORY_LENGTH)) }
    s.dueAtMillis?.takeIf { it >= 0L }?.let { put("dueAtMillis", it) }
    if (s.reminderEnabled) put("reminderEnabled", true)
    if (s.dailyReminderEnabled) {
      put("dailyReminderEnabled", true)
      put("dailyReminderHour", s.dailyReminderHour.coerceIn(0, 23))
      put("dailyReminderMinute", s.dailyReminderMinute.coerceIn(0, 59))
    }
    if (s.dailyReminderRandomEnabled) {
      put("dailyReminderRandomEnabled", true)
      put("dailyReminderRandomCount", s.dailyReminderRandomCount.coerceIn(1, 6))
      put("dailyReminderRandomStartHour", s.dailyReminderRandomStartHour.coerceIn(0, 23))
      put("dailyReminderRandomEndHour", s.dailyReminderRandomEndHour.coerceIn(s.dailyReminderRandomStartHour.coerceIn(0, 23), 23))
    }
    s.completedAtMillis?.takeIf { it >= 0L }?.let { put("completedAtMillis", it) }
    if (s.children.isNotEmpty()) {
      put("children", s.children.take(SubtaskItem.MAX_CHILDREN).map { ch ->
        buildMap {
          put("id", ch.id.trim().take(64))
          put("title", ch.title.trim().take(120))
          put("completed", ch.completed)
          if (ch.notes.isNotEmpty()) put("notes", ch.notes.trim().take(400))
          ch.priority?.let { put("priority", TaskPriority.fromRaw(it).name) }
          ch.category?.takeIf { it.isNotBlank() }?.let { put("category", it.trim().take(40)) }
          ch.dueAtMillis?.takeIf { it >= 0L }?.let { put("dueAtMillis", it) }
          ch.completedAtMillis?.takeIf { it >= 0L }?.let { put("completedAtMillis", it) }
        }
      })
    }
  }

  private fun sanitizeId(raw: String): String {
    val clean = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
    return clean.ifBlank { "week_${System.currentTimeMillis()}" }
  }
}
