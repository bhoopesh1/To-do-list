package com.example.data.repository

import android.content.Context
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood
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

data class SyncedJournalSnapshot(
  val entries: List<JournalEntryItem>,
  val hasPendingWrites: Boolean,
  val isFromCache: Boolean,
)

class JournalRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(FirestoreProvider.getInstance(context))

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeJournalEntries(userId: String): Flow<SyncedJournalSnapshot> = flow {
    val activeUid = requireUserId()
    check(activeUid == userId) { "Signed-in user changed; refusing cross-user listener." }
    val path = "users/$userId/journalEntries"

    emitAll(
      db.collection("users")
        .document(userId)
        .collection("journalEntries")
        .snapshots(MetadataChanges.INCLUDE)
        .map { snapshot ->
          val items = snapshot.toObjects(
            JournalEntryItem::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          SyncedJournalSnapshot(
            entries = items,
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

  suspend fun createJournalEntry(
    userId: String,
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String? = null,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String? = null,
    milestoneId: String? = null,
    taskId: String? = null,
    subtaskId: String? = null,
    progressPercent: Int? = null,
  ): Result<String> {
    var docPath = "users/$userId/journalEntries"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }

      val sanitized = sanitizeFields(
        dayKey = dayKey,
        title = title,
        content = content,
        energyLevel = energyLevel,
        gratitude = gratitude,
        promptQuestion = promptQuestion,
        promptAnswer = promptAnswer,
        tags = tags,
      )

      val docRef = db.collection("users").document(userId).collection("journalEntries").document()
      docPath = docRef.path

      val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanMilestoneId = milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanTaskId = taskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanSubtaskId = if (cleanTaskId != null) {
        subtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
      } else null
      val safeProgress = progressPercent?.coerceIn(0, 100)
      val payload = buildMap<String, Any> {
        put("userId", userId)
        put("dayKey", sanitized.dayKey)
        put("title", sanitized.title)
        put("content", sanitized.content)
        put("mood", mood.name)
        val cleanCustomMood = if (mood == JournalMood.OTHER) {
          JournalMood.normalizeCustomLabel(customMood).ifEmpty { null }
        } else null
        if (cleanCustomMood != null) put("customMood", cleanCustomMood)
        put("energyLevel", sanitized.energyLevel)
        put("gratitude", sanitized.gratitude)
        put("promptQuestion", sanitized.promptQuestion)
        put("promptAnswer", sanitized.promptAnswer)
        put("tags", sanitized.tags)
        put("pinned", pinned)
        if (cleanAimId != null) put("aimId", cleanAimId)
        if (cleanMilestoneId != null) put("milestoneId", cleanMilestoneId)
        if (cleanTaskId != null) put("taskId", cleanTaskId)
        if (cleanSubtaskId != null) put("subtaskId", cleanSubtaskId)
        if (safeProgress != null) put("progressPercent", safeProgress)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
      }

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

  suspend fun updateJournalEntry(
    userId: String,
    entryId: String,
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    customMood: String? = null,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String? = null,
    milestoneId: String? = null,
    taskId: String? = null,
    subtaskId: String? = null,
    progressPercent: Int? = null,
  ): Result<Unit> {
    var docPath = "users/$userId/journalEntries/$entryId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(entryId.isNotBlank()) { "Journal entry ID must not be blank." }

      val sanitized = sanitizeFields(
        dayKey = dayKey,
        title = title,
        content = content,
        energyLevel = energyLevel,
        gratitude = gratitude,
        promptQuestion = promptQuestion,
        promptAnswer = promptAnswer,
        tags = tags,
      )

      val docRef = db.collection("users").document(userId).collection("journalEntries").document(entryId)
      docPath = docRef.path

      val cleanAimId = aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanMilestoneId = milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanTaskId = taskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanSubtaskId = if (cleanTaskId != null) {
        subtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
      } else null
      val safeProgress = progressPercent?.coerceIn(0, 100)
      val updates = buildMap<String, Any> {
        put("dayKey", sanitized.dayKey)
        put("title", sanitized.title)
        put("content", sanitized.content)
        put("mood", mood.name)
        val cleanCustomMood = if (mood == JournalMood.OTHER) {
          JournalMood.normalizeCustomLabel(customMood).ifEmpty { null }
        } else null
        put("customMood", cleanCustomMood ?: FieldValue.delete())
        put("energyLevel", sanitized.energyLevel)
        put("gratitude", sanitized.gratitude)
        put("promptQuestion", sanitized.promptQuestion)
        put("promptAnswer", sanitized.promptAnswer)
        put("tags", sanitized.tags)
        put("pinned", pinned)
        put("aimId", cleanAimId ?: FieldValue.delete())
        put("milestoneId", cleanMilestoneId ?: FieldValue.delete())
        put("taskId", cleanTaskId ?: FieldValue.delete())
        put("subtaskId", cleanSubtaskId ?: FieldValue.delete())
        put("progressPercent", safeProgress ?: FieldValue.delete())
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

  suspend fun togglePinned(userId: String, entryId: String, pinned: Boolean): Result<Unit> {
    var docPath = "users/$userId/journalEntries/$entryId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(entryId.isNotBlank()) { "Journal entry ID must not be blank." }

      val docRef = db.collection("users").document(userId).collection("journalEntries").document(entryId)
      docPath = docRef.path

      val updates = mapOf<String, Any>(
        "pinned" to pinned,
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

  suspend fun deleteJournalEntry(userId: String, entryId: String): Result<Unit> {
    var docPath = "users/$userId/journalEntries/$entryId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(entryId.isNotBlank()) { "Journal entry ID must not be blank." }

      val docRef = db.collection("users").document(userId).collection("journalEntries").document(entryId)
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

  suspend fun upsertJournalEntryFromSync(
    userId: String,
    entry: JournalEntryItem,
    existsLocally: Boolean,
  ): Result<Unit> {
    val safeId = entry.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "jrn_${UUID.randomUUID().toString().take(24)}" }
    val safeDayKey = entry.dayKey.trim().takeIf { DAY_KEY_REGEX.matches(it) }
      ?: com.example.data.model.TimeBlockFormatters.dayKeyForMillis()
    val safeTitle = entry.title.trim().take(JournalEntryItem.MAX_TITLE_LENGTH).ifBlank { "Daily Reflection" }

    var docPath = "users/$userId/journalEntries/$safeId"
    if (existsLocally) {
      val updateResult = updateJournalEntry(
        userId = userId,
        entryId = safeId,
        dayKey = safeDayKey,
        title = safeTitle,
        content = entry.content.trim().take(JournalEntryItem.MAX_CONTENT_LENGTH),
        mood = entry.moodTier,
        customMood = entry.customMood,
        energyLevel = entry.energyLevel,
        gratitude = entry.gratitude.trim().take(JournalEntryItem.MAX_GRATITUDE_LENGTH),
        promptQuestion = entry.promptQuestion.trim().take(JournalEntryItem.MAX_PROMPT_QUESTION_LENGTH),
        promptAnswer = entry.promptAnswer.trim().take(JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH),
        tags = entry.tags,
        pinned = entry.pinned,
        aimId = entry.aimId,
        milestoneId = entry.milestoneId,
        taskId = entry.taskId,
        subtaskId = entry.subtaskId,
        progressPercent = entry.progressPercent,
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
      val sanitized = sanitizeFields(
        dayKey = safeDayKey,
        title = safeTitle,
        content = entry.content.take(JournalEntryItem.MAX_CONTENT_LENGTH),
        energyLevel = entry.energyLevel,
        gratitude = entry.gratitude.take(JournalEntryItem.MAX_GRATITUDE_LENGTH),
        promptQuestion = entry.promptQuestion.take(JournalEntryItem.MAX_PROMPT_QUESTION_LENGTH),
        promptAnswer = entry.promptAnswer.take(JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH),
        tags = entry.tags,
      )
      val docRef = db.collection("users").document(userId).collection("journalEntries").document(safeId)
      docPath = docRef.path
      val cleanAimId = entry.aimId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanMilestoneId = entry.milestoneId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanTaskId = entry.taskId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanSubtaskId = if (cleanTaskId != null) {
        entry.subtaskId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
      } else null
      val safeProgress = entry.progressPercent?.coerceIn(0, 100)
      val payload = buildMap<String, Any> {
        put("userId", userId)
        put("dayKey", sanitized.dayKey)
        put("title", sanitized.title)
        put("content", sanitized.content)
        put("mood", entry.moodTier.name)
        val cleanCustomMood = if (entry.moodTier == JournalMood.OTHER) {
          JournalMood.normalizeCustomLabel(entry.customMood).ifEmpty { null }
        } else null
        if (cleanCustomMood != null) put("customMood", cleanCustomMood)
        put("energyLevel", sanitized.energyLevel)
        put("gratitude", sanitized.gratitude)
        put("promptQuestion", sanitized.promptQuestion)
        put("promptAnswer", sanitized.promptAnswer)
        put("tags", sanitized.tags)
        put("pinned", entry.pinned)
        if (cleanAimId != null) put("aimId", cleanAimId)
        if (cleanMilestoneId != null) put("milestoneId", cleanMilestoneId)
        if (cleanTaskId != null) put("taskId", cleanTaskId)
        if (cleanSubtaskId != null) put("subtaskId", cleanSubtaskId)
        if (safeProgress != null) put("progressPercent", safeProgress)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
      }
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

  private data class SanitizedJournalFields(
    val dayKey: String,
    val title: String,
    val content: String,
    val energyLevel: Int,
    val gratitude: String,
    val promptQuestion: String,
    val promptAnswer: String,
    val tags: List<String>,
  )

  private fun sanitizeFields(
    dayKey: String,
    title: String,
    content: String,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
  ): SanitizedJournalFields {
    val cleanDayKey = dayKey.trim()
    val cleanTitle = title.trim()
    val cleanContent = content.trim()
    val cleanGratitude = gratitude.trim()
    val cleanPromptQ = promptQuestion.trim()
    val cleanPromptA = promptAnswer.trim()
    val cleanTags = tags.asSequence()
      .map { it.trim().take(JournalEntryItem.MAX_TAG_LENGTH) }
      .filter { it.isNotEmpty() }
      .distinct()
      .take(JournalEntryItem.MAX_TAGS)
      .toList()

    require(DAY_KEY_REGEX.matches(cleanDayKey)) { "Invalid journal date format." }
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= JournalEntryItem.MAX_TITLE_LENGTH) {
      "Headline must be between 1 and ${JournalEntryItem.MAX_TITLE_LENGTH} characters."
    }
    require(cleanContent.length <= JournalEntryItem.MAX_CONTENT_LENGTH) {
      "Journal body must be ${JournalEntryItem.MAX_CONTENT_LENGTH} characters or fewer."
    }
    require(cleanGratitude.length <= JournalEntryItem.MAX_GRATITUDE_LENGTH) {
      "Gratitude notes must be ${JournalEntryItem.MAX_GRATITUDE_LENGTH} characters or fewer."
    }
    require(cleanPromptQ.length <= JournalEntryItem.MAX_PROMPT_QUESTION_LENGTH) {
      "Prompt must be ${JournalEntryItem.MAX_PROMPT_QUESTION_LENGTH} characters or fewer."
    }
    require(cleanPromptA.length <= JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH) {
      "Prompt reflection must be ${JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH} characters or fewer."
    }

    return SanitizedJournalFields(
      dayKey = cleanDayKey,
      title = cleanTitle,
      content = cleanContent,
      energyLevel = energyLevel.coerceIn(1, 5),
      gratitude = cleanGratitude,
      promptQuestion = cleanPromptQ,
      promptAnswer = cleanPromptA,
      tags = cleanTags,
    )
  }

  private companion object {
    val DAY_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
  }
}
