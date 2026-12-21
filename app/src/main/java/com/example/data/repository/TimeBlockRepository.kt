package com.example.data.repository

import android.content.Context
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TimeBlockItem
import com.google.firebase.Firebase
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

data class SyncedTimeBlocksSnapshot(
  val blocks: List<TimeBlockItem>,
  val hasPendingWrites: Boolean,
  val isFromCache: Boolean,
)

class TimeBlockRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(FirestoreProvider.getInstance(context))

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeTimeBlocks(userId: String): Flow<SyncedTimeBlocksSnapshot> = flow {
    val activeUid = requireUserId()
    check(activeUid == userId) { "Signed-in user changed; refusing cross-user listener." }
    val path = "users/$userId/timeBlocks"

    emitAll(
      db.collection("users")
        .document(userId)
        .collection("timeBlocks")
        .snapshots(MetadataChanges.INCLUDE)
        .map { snapshot ->
          val items = snapshot.toObjects(
            TimeBlockItem::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          SyncedTimeBlocksSnapshot(
            blocks = items,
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

  suspend fun createTimeBlock(
    userId: String,
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
    aimId: String? = null,
    linkedSubtaskId: String? = null,
  ): Result<String> {
    var docPath = "users/$userId/timeBlocks"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }

      val cleanTitle = title.trim()
      val cleanNotes = notes.trim()
      val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
      val cleanDayKey = dayKey.trim()
      val cleanStart = startMinuteOfDay.coerceIn(0, 1439)
      val cleanDuration = durationMinutes.coerceIn(
        TimeBlockItem.MIN_DURATION_MINUTES,
        TimeBlockItem.MAX_DURATION_MINUTES,
      )
      val cleanLinkedTaskId = linkedTaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanLinkedSubtaskId = linkedSubtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
      val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)

      require(cleanTitle.isNotEmpty() && cleanTitle.length <= TimeBlockItem.MAX_TITLE_LENGTH) {
        "Title must be between 1 and ${TimeBlockItem.MAX_TITLE_LENGTH} characters."
      }
      require(cleanNotes.length <= TimeBlockItem.MAX_NOTES_LENGTH) {
        "Notes must be ${TimeBlockItem.MAX_NOTES_LENGTH} characters or fewer."
      }
      require(DAY_KEY_REGEX.matches(cleanDayKey)) {
        "Invalid day format."
      }

      val docRef = db.collection("users").document(userId).collection("timeBlocks").document()
      docPath = docRef.path

      val rawPayload = mutableMapOf<String, Any?>(
        "userId" to userId,
        "title" to cleanTitle,
        "notes" to cleanNotes,
        "dayKey" to cleanDayKey,
        "startMinuteOfDay" to cleanStart,
        "durationMinutes" to cleanDuration,
        "priority" to priority.name,
        "category" to cleanCategory,
        "linkedTaskId" to cleanLinkedTaskId,
        "linkedSubtaskId" to cleanLinkedSubtaskId,
        "aimId" to cleanAimId,
        "completed" to false,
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

  suspend fun updateTimeBlock(
    userId: String,
    blockId: String,
    title: String,
    notes: String,
    dayKey: String,
    startMinuteOfDay: Int,
    durationMinutes: Int,
    priority: TaskPriority,
    category: String,
    linkedTaskId: String?,
    completed: Boolean,
    aimId: String? = null,
    linkedSubtaskId: String? = null,
  ): Result<Unit> {
    var docPath = "users/$userId/timeBlocks/$blockId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(blockId.isNotBlank()) { "Block ID must not be blank." }

      val cleanTitle = title.trim()
      val cleanNotes = notes.trim()
      val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
      val cleanDayKey = dayKey.trim()
      val cleanStart = startMinuteOfDay.coerceIn(0, 1439)
      val cleanDuration = durationMinutes.coerceIn(
        TimeBlockItem.MIN_DURATION_MINUTES,
        TimeBlockItem.MAX_DURATION_MINUTES,
      )
      val cleanLinkedTaskId = linkedTaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanLinkedSubtaskId = linkedSubtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
      val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)

      require(cleanTitle.isNotEmpty() && cleanTitle.length <= TimeBlockItem.MAX_TITLE_LENGTH) {
        "Title must be between 1 and ${TimeBlockItem.MAX_TITLE_LENGTH} characters."
      }
      require(cleanNotes.length <= TimeBlockItem.MAX_NOTES_LENGTH) {
        "Notes must be ${TimeBlockItem.MAX_NOTES_LENGTH} characters or fewer."
      }
      require(cleanCategory.length <= TimeBlockItem.MAX_CATEGORY_LENGTH) {
        "Category must be ${TimeBlockItem.MAX_CATEGORY_LENGTH} characters or fewer."
      }
      require(DAY_KEY_REGEX.matches(cleanDayKey)) { "Invalid day format." }

      val docRef = db.collection("users").document(userId).collection("timeBlocks").document(blockId)
      docPath = docRef.path

      val updates = mapOf<String, Any>(
        "title" to cleanTitle,
        "notes" to cleanNotes,
        "dayKey" to cleanDayKey,
        "startMinuteOfDay" to cleanStart,
        "durationMinutes" to cleanDuration,
        "priority" to priority.name,
        "category" to cleanCategory,
        "linkedTaskId" to (cleanLinkedTaskId ?: FieldValue.delete()),
        "linkedSubtaskId" to (cleanLinkedSubtaskId ?: FieldValue.delete()),
        "aimId" to (cleanAimId ?: FieldValue.delete()),
        "completed" to completed,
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

  suspend fun toggleCompleted(userId: String, blockId: String, completed: Boolean): Result<Unit> {
    var docPath = "users/$userId/timeBlocks/$blockId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(blockId.isNotBlank()) { "Block ID must not be blank." }

      val docRef = db.collection("users").document(userId).collection("timeBlocks").document(blockId)
      docPath = docRef.path

      val updates = mapOf<String, Any>(
        "completed" to completed,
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

  suspend fun combineTwoBlocks(
    userId: String,
    primaryBlock: TimeBlockItem,
    secondaryBlock: TimeBlockItem,
    mergedTitle: String,
    mergedNotes: String,
    mergedStartMinuteOfDay: Int,
    mergedDurationMinutes: Int,
    mergedPriority: TaskPriority,
    mergedCategory: String,
    mergedCompleted: Boolean,
  ): Result<Unit> {
    val primaryPath = "users/$userId/timeBlocks/${primaryBlock.id}"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(primaryBlock.id.isNotBlank() && secondaryBlock.id.isNotBlank()) {
        "Both blocks must have valid IDs to combine."
      }

      val blocksCol = db.collection("users").document(userId).collection("timeBlocks")
      val primaryRef = blocksCol.document(primaryBlock.id)
      val secondaryRef = blocksCol.document(secondaryBlock.id)
      val linkedId = primaryBlock.linkedTaskId ?: secondaryBlock.linkedTaskId
      val linkedSubId = primaryBlock.linkedSubtaskId ?: secondaryBlock.linkedSubtaskId
      val linkedAimId = primaryBlock.aimId ?: secondaryBlock.aimId

      val batch = db.batch()
      val updates = mapOf<String, Any>(
        "title" to mergedTitle.trim().take(TimeBlockItem.MAX_TITLE_LENGTH).ifBlank { "Combined Block" },
        "notes" to mergedNotes.trim().take(TimeBlockItem.MAX_NOTES_LENGTH),
        "dayKey" to primaryBlock.dayKey,
        "startMinuteOfDay" to mergedStartMinuteOfDay.coerceIn(0, 1439),
        "durationMinutes" to mergedDurationMinutes.coerceIn(
          TimeBlockItem.MIN_DURATION_MINUTES,
          TimeBlockItem.MAX_DURATION_MINUTES,
        ),
        "priority" to mergedPriority.name,
        "category" to mergedCategory.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
        "linkedTaskId" to (linkedId ?: FieldValue.delete()),
        "linkedSubtaskId" to (linkedSubId ?: FieldValue.delete()),
        "aimId" to (linkedAimId ?: FieldValue.delete()),
        "completed" to mergedCompleted,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      batch.update(primaryRef, updates)
      batch.delete(secondaryRef)

      val writeTask = batch.commit().addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.WRITE, primaryPath)
      }
      withTimeoutOrNull(1200L) { writeTask.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, primaryPath)
      Result.failure(e)
    }
  }

  suspend fun deleteTimeBlock(userId: String, blockId: String): Result<Unit> {
    var docPath = "users/$userId/timeBlocks/$blockId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(blockId.isNotBlank()) { "Block ID must not be blank." }

      val docRef = db.collection("users").document(userId).collection("timeBlocks").document(blockId)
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

  suspend fun upsertTimeBlockFromSync(
    userId: String,
    block: TimeBlockItem,
    existsLocally: Boolean,
  ): Result<Unit> {
    val safeId = block.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "blk_${UUID.randomUUID().toString().take(24)}" }
    val cleanDayKey = block.dayKey.trim().takeIf { DAY_KEY_REGEX.matches(it) }
      ?: com.example.data.model.TimeBlockFormatters.dayKeyForMillis()
    val cleanTitle = block.title.trim().take(TimeBlockItem.MAX_TITLE_LENGTH).ifBlank { "Time Block" }
    val cleanNotes = block.notes.trim().take(TimeBlockItem.MAX_NOTES_LENGTH)
    val cleanCategory = block.category.trim().take(TimeBlockItem.MAX_CATEGORY_LENGTH)
      .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val cleanLinkedId = block.linkedTaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val cleanLinkedSubId = block.linkedSubtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
    val cleanAimId = block.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
    val cleanStart = block.startMinuteOfDay.coerceIn(0, 1439)
    val cleanDuration = block.durationMinutes.coerceIn(
      TimeBlockItem.MIN_DURATION_MINUTES,
      TimeBlockItem.MAX_DURATION_MINUTES,
    )

    var docPath = "users/$userId/timeBlocks/$safeId"
    if (existsLocally) {
      val updateResult = updateTimeBlock(
        userId = userId,
        blockId = safeId,
        title = cleanTitle,
        notes = cleanNotes,
        dayKey = cleanDayKey,
        startMinuteOfDay = cleanStart,
        durationMinutes = cleanDuration,
        priority = block.priorityTier,
        category = cleanCategory,
        linkedTaskId = cleanLinkedId,
        completed = block.completed,
        aimId = cleanAimId,
        linkedSubtaskId = cleanLinkedSubId,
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

      val docRef = db.collection("users").document(userId).collection("timeBlocks").document(safeId)
      docPath = docRef.path
      val rawPayload = mutableMapOf<String, Any?>(
        "userId" to userId,
        "title" to cleanTitle,
        "notes" to cleanNotes,
        "dayKey" to cleanDayKey,
        "startMinuteOfDay" to cleanStart,
        "durationMinutes" to cleanDuration,
        "priority" to block.priorityTier.name,
        "category" to cleanCategory,
        "linkedTaskId" to cleanLinkedId,
        "linkedSubtaskId" to cleanLinkedSubId,
        "aimId" to cleanAimId,
        "completed" to block.completed,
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

  private companion object {
    val DAY_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
  }
}
