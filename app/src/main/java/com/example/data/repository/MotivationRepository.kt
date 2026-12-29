package com.example.data.repository

import android.content.Context
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.MotivationItem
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

data class SyncedMotivationsSnapshot(
  val items: List<MotivationItem>,
  val hasPendingWrites: Boolean,
  val isFromCache: Boolean,
)

class MotivationRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(FirestoreProvider.getInstance(context))

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeMotivations(userId: String): Flow<SyncedMotivationsSnapshot> = flow {
    val activeUid = requireUserId()
    check(activeUid == userId) { "Signed-in user changed; refusing cross-user listener." }
    val path = "users/$userId/motivations"

    emitAll(
      db.collection("users")
        .document(userId)
        .collection("motivations")
        .snapshots(MetadataChanges.INCLUDE)
        .map { snapshot ->
          val items = snapshot.toObjects(
            MotivationItem::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          SyncedMotivationsSnapshot(
            items = MotivationItem.capAndSort(items),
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

  suspend fun createMotivation(
    userId: String,
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ): Result<String> {
    var docPath = "users/$userId/motivations"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      val cleanTitle = title.trim().take(MotivationItem.MAX_TITLE_LENGTH)
      require(cleanTitle.isNotEmpty()) { "Title is required." }
      val cleanBody = body.trim().take(MotivationItem.MAX_BODY_LENGTH)
      val cleanDataUrl = MotivationItem.sanitizeImageDataUrl(imageDataUrl)
      val cleanImageUrl = if (cleanDataUrl == null) MotivationItem.sanitizeImageUrl(imageUrl) else null
      val safeSlot = slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1)

      val docRef = db.collection("users").document(userId).collection("motivations").document()
      docPath = docRef.path
      val payload = buildMap<String, Any> {
        put("userId", userId)
        put("title", cleanTitle)
        put("body", cleanBody)
        if (cleanDataUrl != null) put("imageDataUrl", cleanDataUrl)
        if (cleanImageUrl != null) put("imageUrl", cleanImageUrl)
        put("slotOrder", safeSlot)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
      }
      val task = docRef.set(payload).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.CREATE, docPath)
      }
      withTimeoutOrNull(1500L) { task.await() }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateMotivation(
    userId: String,
    motivationId: String,
    title: String,
    body: String,
    imageDataUrl: String?,
    imageUrl: String?,
    slotOrder: Int,
  ): Result<Unit> {
    var docPath = "users/$userId/motivations/$motivationId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(motivationId.isNotBlank()) { "Motivation ID must not be blank." }
      val cleanTitle = title.trim().take(MotivationItem.MAX_TITLE_LENGTH)
      require(cleanTitle.isNotEmpty()) { "Title is required." }
      val cleanBody = body.trim().take(MotivationItem.MAX_BODY_LENGTH)
      val cleanDataUrl = MotivationItem.sanitizeImageDataUrl(imageDataUrl)
      val cleanImageUrl = if (cleanDataUrl == null) MotivationItem.sanitizeImageUrl(imageUrl) else null
      val safeSlot = slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1)

      val docRef = db.collection("users").document(userId).collection("motivations").document(motivationId)
      docPath = docRef.path
      val updates = mapOf<String, Any>(
        "title" to cleanTitle,
        "body" to cleanBody,
        "imageDataUrl" to (cleanDataUrl ?: FieldValue.delete()),
        "imageUrl" to (cleanImageUrl ?: FieldValue.delete()),
        "slotOrder" to safeSlot,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      val task = docRef.update(updates).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.UPDATE, docPath)
      }
      withTimeoutOrNull(1500L) { task.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteMotivation(userId: String, motivationId: String): Result<Unit> {
    var docPath = "users/$userId/motivations/$motivationId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(motivationId.isNotBlank()) { "Motivation ID must not be blank." }
      val docRef = db.collection("users").document(userId).collection("motivations").document(motivationId)
      docPath = docRef.path
      val task = docRef.delete().addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.DELETE, docPath)
      }
      withTimeoutOrNull(1200L) { task.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun upsertMotivationFromSync(
    userId: String,
    item: MotivationItem,
    existsLocally: Boolean,
  ): Result<Unit> {
    val safeId = item.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "mot_${UUID.randomUUID().toString().take(24)}" }
    val safeTitle = item.title.trim().take(MotivationItem.MAX_TITLE_LENGTH).ifBlank { "Why I Start" }
    val safeBody = item.body.trim().take(MotivationItem.MAX_BODY_LENGTH)
    val safeDataUrl = MotivationItem.sanitizeImageDataUrl(item.imageDataUrl)
    val safeImageUrl = if (safeDataUrl == null) MotivationItem.sanitizeImageUrl(item.imageUrl) else null
    val safeSlot = item.slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1)

    if (existsLocally) {
      val res = updateMotivation(
        userId = userId,
        motivationId = safeId,
        title = safeTitle,
        body = safeBody,
        imageDataUrl = safeDataUrl,
        imageUrl = safeImageUrl,
        slotOrder = safeSlot,
      )
      if (res.isSuccess) return res
      val err = res.exceptionOrNull() as? FirebaseFirestoreException
      if (err?.code != FirebaseFirestoreException.Code.NOT_FOUND) return res
    }

    var docPath = "users/$userId/motivations/$safeId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      val docRef = db.collection("users").document(userId).collection("motivations").document(safeId)
      docPath = docRef.path
      val payload = buildMap<String, Any> {
        put("userId", userId)
        put("title", safeTitle)
        put("body", safeBody)
        if (safeDataUrl != null) put("imageDataUrl", safeDataUrl)
        if (safeImageUrl != null) put("imageUrl", safeImageUrl)
        put("slotOrder", safeSlot)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
      }
      val task = docRef.set(payload).addOnFailureListener { e ->
        handleFirestoreError(e, OperationType.CREATE, docPath)
      }
      withTimeoutOrNull(1500L) { task.await() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }
}
