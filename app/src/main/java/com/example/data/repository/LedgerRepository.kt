package com.example.data.repository

import android.content.Context
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerInterestPeriod
import com.example.data.model.LedgerInterestType
import com.example.data.model.LedgerItemKind
import com.example.data.model.LedgerMathCalculator
import com.example.data.model.LedgerPaymentCycle
import com.example.data.model.LedgerStatus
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

data class SyncedLedgerSnapshot(
  val entries: List<LedgerEntryItem>,
  val hasPendingWrites: Boolean,
  val isFromCache: Boolean,
)

data class LedgerEntryDraft(
  val type: LedgerEntryType = LedgerEntryType.LEND,
  val itemKind: LedgerItemKind = LedgerItemKind.MONEY,
  val title: String = "",
  val counterparty: String = "",
  val notes: String = "",
  val principalAmount: Double = 0.0,
  val currencySymbol: String? = null,
  val startDateKey: String = LedgerMathCalculator.todayDayKey(),
  val dueDateKey: String = LedgerMathCalculator.todayDayKey(),
  val dueTimeMinutes: Int? = null,
  val returnedDateKey: String? = null,
  val status: LedgerStatus = LedgerStatus.ACTIVE,
  val paymentCycle: LedgerPaymentCycle = LedgerPaymentCycle.ONE_TIME,
  val interestEnabled: Boolean = false,
  val interestType: LedgerInterestType = LedgerInterestType.SIMPLE,
  val interestRatePercent: Double = 0.0,
  val interestRatePeriod: LedgerInterestPeriod = LedgerInterestPeriod.MONTHLY,
  val compoundFrequency: LedgerInterestPeriod = LedgerInterestPeriod.MONTHLY,
  val reminderEnabled: Boolean = true,
)

class LedgerRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(FirestoreProvider.getInstance(context))

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeLedgerEntries(userId: String): Flow<SyncedLedgerSnapshot> = flow {
    val activeUid = requireUserId()
    check(activeUid == userId) { "Signed-in user changed; refusing cross-user listener." }
    val path = "users/$userId/ledgerEntries"

    emitAll(
      db.collection("users")
        .document(userId)
        .collection("ledgerEntries")
        .snapshots(MetadataChanges.INCLUDE)
        .map { snapshot ->
          val items = snapshot.toObjects(
            LedgerEntryItem::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          SyncedLedgerSnapshot(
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
        },
    )
  }

  private fun normalizeDraft(draft: LedgerEntryDraft): LedgerEntryDraft {
    val cleanTitle = draft.title.trim().take(LedgerEntryItem.MAX_TITLE_LENGTH)
    require(cleanTitle.isNotEmpty()) { "Please enter a title." }
    val todayKey = LedgerMathCalculator.todayDayKey()
    val cleanStart = draft.startDateKey.trim().takeIf { LedgerEntryItem.DAY_KEY_REGEX.matches(it) } ?: todayKey
    val cleanDue = draft.dueDateKey.trim().takeIf { LedgerEntryItem.DAY_KEY_REGEX.matches(it) } ?: cleanStart
    val cleanDueTime = draft.dueTimeMinutes?.coerceIn(0, 1439)
    val cleanCurrency = draft.currencySymbol?.trim()?.take(LedgerEntryItem.MAX_CURRENCY_LENGTH)?.ifEmpty { null }
    val cleanReturned = if (draft.status == LedgerStatus.RETURNED) {
      draft.returnedDateKey?.trim()?.takeIf { LedgerEntryItem.DAY_KEY_REGEX.matches(it) } ?: todayKey
    } else null
    val safePrincipal = if (draft.principalAmount.isFinite()) {
      draft.principalAmount.coerceIn(0.0, LedgerEntryItem.MAX_PRINCIPAL_AMOUNT)
    } else 0.0
    val safeRate = if (draft.interestRatePercent.isFinite()) {
      draft.interestRatePercent.coerceIn(0.0, LedgerEntryItem.MAX_INTEREST_RATE)
    } else 0.0

    return draft.copy(
      title = cleanTitle,
      counterparty = draft.counterparty.trim().take(LedgerEntryItem.MAX_COUNTERPARTY_LENGTH),
      notes = draft.notes.trim().take(LedgerEntryItem.MAX_NOTES_LENGTH),
      principalAmount = safePrincipal,
      currencySymbol = cleanCurrency,
      startDateKey = cleanStart,
      dueDateKey = cleanDue,
      dueTimeMinutes = cleanDueTime,
      returnedDateKey = cleanReturned,
      interestRatePercent = safeRate,
    )
  }

  private fun buildPayload(
    userId: String,
    draft: LedgerEntryDraft,
    includeCreatedAt: Boolean,
  ): MutableMap<String, Any> {
    val normalized = normalizeDraft(draft)
    val dueAtMillis = LedgerMathCalculator.computeDueAtMillis(normalized.dueDateKey, normalized.dueTimeMinutes)
    val map = linkedMapOf<String, Any>(
      "userId" to userId,
      "type" to normalized.type.name,
      "itemKind" to normalized.itemKind.name,
      "title" to normalized.title,
      "counterparty" to normalized.counterparty,
      "notes" to normalized.notes,
      "principalAmount" to normalized.principalAmount,
      "startDateKey" to normalized.startDateKey,
      "dueDateKey" to normalized.dueDateKey,
      "dueAtMillis" to dueAtMillis,
      "status" to normalized.status.name,
      "paymentCycle" to normalized.paymentCycle.name,
      "interestEnabled" to normalized.interestEnabled,
      "interestType" to normalized.interestType.name,
      "interestRatePercent" to normalized.interestRatePercent,
      "interestRatePeriod" to normalized.interestRatePeriod.name,
      "compoundFrequency" to normalized.compoundFrequency.name,
      "reminderEnabled" to normalized.reminderEnabled,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (normalized.currencySymbol != null) {
      map["currencySymbol"] = normalized.currencySymbol
    }
    if (normalized.dueTimeMinutes != null) {
      map["dueTimeMinutes"] = normalized.dueTimeMinutes
    }
    if (normalized.returnedDateKey != null) {
      map["returnedDateKey"] = normalized.returnedDateKey
    }
    if (includeCreatedAt) {
      map["createdAt"] = FieldValue.serverTimestamp()
    }
    return map
  }

  suspend fun createEntry(userId: String, draft: LedgerEntryDraft): Result<String> {
    var docPath = "users/$userId/ledgerEntries"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      val payload = buildPayload(userId = userId, draft = draft, includeCreatedAt = true)
      val docRef = db.collection("users").document(userId).collection("ledgerEntries").document()
      docPath = docRef.path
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

  suspend fun updateEntry(userId: String, entryId: String, draft: LedgerEntryDraft): Result<Unit> {
    var docPath = "users/$userId/ledgerEntries/$entryId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(entryId.isNotBlank()) { "Entry ID must not be blank for update." }

      val normalized = normalizeDraft(draft)
      val dueAtMillis = LedgerMathCalculator.computeDueAtMillis(normalized.dueDateKey, normalized.dueTimeMinutes)
      val updates = mapOf<String, Any>(
        "type" to normalized.type.name,
        "itemKind" to normalized.itemKind.name,
        "title" to normalized.title,
        "counterparty" to normalized.counterparty,
        "notes" to normalized.notes,
        "principalAmount" to normalized.principalAmount,
        "currencySymbol" to (normalized.currencySymbol ?: FieldValue.delete()),
        "startDateKey" to normalized.startDateKey,
        "dueDateKey" to normalized.dueDateKey,
        "dueTimeMinutes" to (normalized.dueTimeMinutes ?: FieldValue.delete()),
        "dueAtMillis" to dueAtMillis,
        "returnedDateKey" to (normalized.returnedDateKey ?: FieldValue.delete()),
        "status" to normalized.status.name,
        "paymentCycle" to normalized.paymentCycle.name,
        "interestEnabled" to normalized.interestEnabled,
        "interestType" to normalized.interestType.name,
        "interestRatePercent" to normalized.interestRatePercent,
        "interestRatePeriod" to normalized.interestRatePeriod.name,
        "compoundFrequency" to normalized.compoundFrequency.name,
        "reminderEnabled" to normalized.reminderEnabled,
        "updatedAt" to FieldValue.serverTimestamp(),
      )

      val docRef = db.collection("users").document(userId).collection("ledgerEntries").document(entryId)
      docPath = docRef.path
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

  suspend fun updateEntryStatus(
    userId: String,
    entryId: String,
    status: LedgerStatus,
    returnedDateKey: String?,
  ): Result<Unit> {
    var docPath = "users/$userId/ledgerEntries/$entryId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(entryId.isNotBlank()) { "Entry ID must not be blank for status update." }

      val cleanReturned = if (status == LedgerStatus.RETURNED) {
        returnedDateKey?.trim()?.takeIf { LedgerEntryItem.DAY_KEY_REGEX.matches(it) }
          ?: LedgerMathCalculator.todayDayKey()
      } else null

      val docRef = db.collection("users").document(userId).collection("ledgerEntries").document(entryId)
      docPath = docRef.path
      val updates = mapOf<String, Any>(
        "status" to status.name,
        "returnedDateKey" to (cleanReturned ?: FieldValue.delete()),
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

  suspend fun deleteEntry(userId: String, entryId: String): Result<Unit> {
    var docPath = "users/$userId/ledgerEntries/$entryId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(entryId.isNotBlank()) { "Entry ID must not be blank for delete." }

      val docRef = db.collection("users").document(userId).collection("ledgerEntries").document(entryId)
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

  suspend fun upsertEntryFromSync(
    userId: String,
    entry: LedgerEntryItem,
    existsLocally: Boolean,
  ): Result<Unit> {
    val safeId = sanitizeFirestoreDocId(entry.id)
    val draft = LedgerEntryDraft(
      type = entry.entryType,
      itemKind = entry.kind,
      title = entry.title.trim().take(LedgerEntryItem.MAX_TITLE_LENGTH).ifBlank { "Untitled entry" },
      counterparty = entry.counterparty,
      notes = entry.notes,
      principalAmount = entry.principalAmount,
      currencySymbol = entry.currencySymbol,
      startDateKey = entry.startDateKey,
      dueDateKey = entry.dueDateKey,
      dueTimeMinutes = entry.dueTimeMinutes,
      returnedDateKey = entry.returnedDateKey,
      status = entry.entryStatus,
      paymentCycle = entry.cycle,
      interestEnabled = entry.interestEnabled,
      interestType = entry.interestCalcType,
      interestRatePercent = entry.interestRatePercent,
      interestRatePeriod = entry.ratePeriod,
      compoundFrequency = entry.compoundPeriod,
      reminderEnabled = entry.reminderEnabled,
    )

    if (existsLocally) {
      val updateResult = updateEntry(userId = userId, entryId = safeId, draft = draft)
      if (updateResult.isSuccess) return updateResult
      val err = updateResult.exceptionOrNull() as? FirebaseFirestoreException
      if (err?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
        return updateResult
      }
    }

    var docPath = "users/$userId/ledgerEntries/$safeId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Signed-in user changed; refusing cross-user write." }
      val payload = buildPayload(userId = userId, draft = draft, includeCreatedAt = true)
      val docRef = db.collection("users").document(userId).collection("ledgerEntries").document(safeId)
      docPath = docRef.path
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
    return cleaned.ifBlank { "ledger_${UUID.randomUUID().toString().take(24)}" }
  }
}
