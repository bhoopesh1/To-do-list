package com.example.data.repository

import android.content.Context
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AimHorizon
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.data.model.TaskItem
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

data class SyncedAimsSnapshot(
  val aims: List<AimItem>,
  val hasPendingWrites: Boolean,
  val isFromCache: Boolean,
)

class AimRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(FirestoreProvider.getInstance(context))

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeAims(userId: String): Flow<SyncedAimsSnapshot> = flow {
    val activeUid = requireUserId()
    check(activeUid == userId) { "Signed-in user changed; refusing cross-user listener." }
    val path = "users/$userId/aims"

    emitAll(
      db.collection("users")
        .document(userId)
        .collection("aims")
        .snapshots(MetadataChanges.INCLUDE)
        .map { snapshot ->
          val items = snapshot.toObjects(
            AimItem::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          SyncedAimsSnapshot(
            aims = items,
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
        },
    )
  }

  private fun sanitizeMilestones(milestones: List<AimMilestoneItem>): List<AimMilestoneItem> {
    val dateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    val seen = HashSet<String>()
    return milestones.mapNotNull { item ->
      val cleanTitle = item.title.trim().take(AimItem.MAX_MILESTONE_TITLE_LENGTH)
      if (cleanTitle.isEmpty()) return@mapNotNull null
      val cleanId = item.id.trim().take(AimMilestoneItem.MAX_ID_LENGTH).ifEmpty {
        UUID.randomUUID().toString().take(24)
      }
      if (!seen.add(cleanId)) return@mapNotNull null
      val cleanNotes = item.notes.trim().take(AimMilestoneItem.MAX_NOTES_LENGTH)
      val cleanTargetDate = item.targetDateKey?.trim()?.takeIf { dateRegex.matches(it) }
      val cleanCompletedAt = item.completedAtMillis?.takeIf { it >= 0L }
      AimMilestoneItem(
        id = cleanId,
        title = cleanTitle,
        completed = item.completed,
        notes = cleanNotes,
        targetDateKey = cleanTargetDate,
        completedAtMillis = cleanCompletedAt,
      )
    }.take(AimItem.MAX_MILESTONES)
  }

  private fun serializeMilestones(milestones: List<AimMilestoneItem>): List<Map<String, Any>> {
    return sanitizeMilestones(milestones).map { m ->
      buildMap {
        put("id", m.id)
        put("title", m.title)
        put("completed", m.completed)
        if (m.notes.isNotEmpty()) put("notes", m.notes)
        m.targetDateKey?.let { put("targetDateKey", it) }
        m.completedAtMillis?.let { put("completedAtMillis", it) }
      }
    }
  }

  suspend fun createAim(
    userId: String,
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int? = null,
    status: AimStatus = AimStatus.ACTIVE,
    targetAtMillis: Long? = null,
    milestones: List<AimMilestoneItem> = emptyList(),
  ): Result<String> {
    var docPath = "users/$userId/aims"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }

      val cleanTitle = title.trim()
      val cleanDescription = description.trim().take(AimItem.MAX_DESCRIPTION_LENGTH)
      val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
      val safeTarget = targetAtMillis?.takeIf { it >= 0L }
      val safeHorizonYears = AimItem.normalizeHorizonYears(horizon, horizonYears)
      val serializedMilestones = serializeMilestones(milestones)

      require(cleanTitle.isNotEmpty() && cleanTitle.length <= AimItem.MAX_TITLE_LENGTH) {
        "Title must be between 1 and ${AimItem.MAX_TITLE_LENGTH} characters."
      }
      require(cleanCategory.length <= AimItem.MAX_CATEGORY_LENGTH) {
        "Category must be ${AimItem.MAX_CATEGORY_LENGTH} characters or fewer."
      }

      val docRef = db.collection("users").document(userId).collection("aims").document()
      docPath = docRef.path

      val completedAt = if (status == AimStatus.COMPLETED) System.currentTimeMillis() else null
      val rawPayload = mutableMapOf<String, Any?>(
        "userId" to userId,
        "title" to cleanTitle,
        "description" to cleanDescription,
        "category" to cleanCategory,
        "horizon" to horizon.name,
        "horizonYears" to safeHorizonYears,
        "status" to status.name,
        "targetAtMillis" to safeTarget,
        "milestones" to serializedMilestones,
        "completedAtMillis" to completedAt,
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

  suspend fun updateAim(
    userId: String,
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
  ): Result<Unit> {
    var docPath = "users/$userId/aims/$aimId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(aimId.isNotBlank()) { "Aim ID must not be blank for update." }

      val cleanTitle = title.trim()
      val cleanDescription = description.trim().take(AimItem.MAX_DESCRIPTION_LENGTH)
      val cleanCategory = category.trim().ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
      val safeTarget = targetAtMillis?.takeIf { it >= 0L }
      val safeHorizonYears = AimItem.normalizeHorizonYears(horizon, horizonYears)
      val serializedMilestones = serializeMilestones(milestones)

      require(cleanTitle.isNotEmpty() && cleanTitle.length <= AimItem.MAX_TITLE_LENGTH) {
        "Title must be between 1 and ${AimItem.MAX_TITLE_LENGTH} characters."
      }
      require(cleanCategory.length <= AimItem.MAX_CATEGORY_LENGTH) {
        "Category must be ${AimItem.MAX_CATEGORY_LENGTH} characters or fewer."
      }

      val docRef = db.collection("users").document(userId).collection("aims").document(aimId)
      docPath = docRef.path

      val nextCompletedAt: Any = if (status == AimStatus.COMPLETED) {
        existingCompletedAtMillis ?: System.currentTimeMillis()
      } else {
        FieldValue.delete()
      }

      val updates = mapOf<String, Any>(
        "title" to cleanTitle,
        "description" to cleanDescription,
        "category" to cleanCategory,
        "horizon" to horizon.name,
        "horizonYears" to (safeHorizonYears ?: FieldValue.delete()),
        "status" to status.name,
        "targetAtMillis" to (safeTarget ?: FieldValue.delete()),
        "milestones" to serializedMilestones,
        "completedAtMillis" to nextCompletedAt,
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

  suspend fun updateAimMilestones(
    userId: String,
    aimId: String,
    milestones: List<AimMilestoneItem>,
  ): Result<Unit> {
    var docPath = "users/$userId/aims/$aimId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(aimId.isNotBlank()) { "Aim ID must not be blank for milestone update." }

      val docRef = db.collection("users").document(userId).collection("aims").document(aimId)
      docPath = docRef.path

      val updates = mapOf<String, Any>(
        "milestones" to serializeMilestones(milestones),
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

  suspend fun updateAimStatus(
    userId: String,
    aimId: String,
    status: AimStatus,
  ): Result<Unit> {
    var docPath = "users/$userId/aims/$aimId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(aimId.isNotBlank()) { "Aim ID must not be blank for status update." }

      val docRef = db.collection("users").document(userId).collection("aims").document(aimId)
      docPath = docRef.path

      val updates = mapOf<String, Any>(
        "status" to status.name,
        "completedAtMillis" to if (status == AimStatus.COMPLETED) System.currentTimeMillis() else FieldValue.delete(),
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

  suspend fun deleteAim(userId: String, aimId: String): Result<Unit> {
    var docPath = "users/$userId/aims/$aimId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(aimId.isNotBlank()) { "Aim ID must not be blank for delete." }

      val docRef = db.collection("users").document(userId).collection("aims").document(aimId)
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

  suspend fun upsertAimFromSync(
    userId: String,
    aim: AimItem,
    existsLocally: Boolean,
  ): Result<Unit> {
    val safeId = sanitizeFirestoreDocId(aim.id)
    val cleanTitle = aim.title.trim().take(AimItem.MAX_TITLE_LENGTH).ifBlank { "Untitled aim" }
    val cleanDescription = aim.description.trim().take(AimItem.MAX_DESCRIPTION_LENGTH)
    val cleanCategory = aim.category.trim().take(AimItem.MAX_CATEGORY_LENGTH)
      .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() }
    val safeTarget = aim.targetAtMillis?.takeIf { it >= 0L }
    val cleanStatus = aim.statusTier
    val cleanCompletedAt = if (cleanStatus == AimStatus.COMPLETED) {
      aim.completedAtMillis?.takeIf { it >= 0L }
    } else null

    if (existsLocally) {
      val updateResult = updateAim(
        userId = userId,
        aimId = safeId,
        title = cleanTitle,
        description = cleanDescription,
        category = cleanCategory,
        horizon = aim.horizonTier,
        horizonYears = aim.customHorizonYears,
        status = cleanStatus,
        targetAtMillis = safeTarget,
        existingCompletedAtMillis = cleanCompletedAt,
        milestones = aim.milestones,
      )
      if (updateResult.isSuccess) return updateResult
      val err = updateResult.exceptionOrNull() as? FirebaseFirestoreException
      if (err?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
        return updateResult
      }
    }

    var docPath = "users/$userId/aims/$safeId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }

      val docRef = db.collection("users").document(userId).collection("aims").document(safeId)
      docPath = docRef.path
      val rawPayload = mutableMapOf<String, Any?>(
        "userId" to userId,
        "title" to cleanTitle,
        "description" to cleanDescription,
        "category" to cleanCategory,
        "horizon" to aim.horizonTier.name,
        "horizonYears" to aim.customHorizonYears,
        "status" to cleanStatus.name,
        "targetAtMillis" to safeTarget,
        "milestones" to serializeMilestones(aim.milestones),
        "completedAtMillis" to if (cleanStatus == AimStatus.COMPLETED) {
          cleanCompletedAt ?: System.currentTimeMillis()
        } else null,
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
    return cleaned.ifBlank { "aim_${UUID.randomUUID().toString().take(24)}" }
  }
}
