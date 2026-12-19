package com.example.data.repository

import android.content.Context
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerInterestPeriod
import com.example.data.model.LedgerInterestType
import com.example.data.model.LedgerItemKind
import com.example.data.model.LedgerMathCalculator
import com.example.data.model.LedgerPaymentCycle
import com.example.data.model.LedgerStatus
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

interface LedgerDataSource {
  fun observeLedgerEntries(): Flow<SyncedLedgerSnapshot>
  suspend fun createEntry(draft: LedgerEntryDraft): Result<String>
  suspend fun updateEntry(entryId: String, draft: LedgerEntryDraft): Result<Unit>
  suspend fun updateEntryStatus(entryId: String, status: LedgerStatus, returnedDateKey: String?): Result<Unit>
  suspend fun deleteEntry(entryId: String): Result<Unit>
  suspend fun upsertEntryFromSync(entry: LedgerEntryItem, existsLocally: Boolean): Result<Unit>
}

class FirestoreLedgerDataSource(
  private val userId: String,
  private val repository: LedgerRepository,
) : LedgerDataSource {
  override fun observeLedgerEntries(): Flow<SyncedLedgerSnapshot> = repository.observeLedgerEntries(userId)

  override suspend fun createEntry(draft: LedgerEntryDraft): Result<String> =
    repository.createEntry(userId = userId, draft = draft)

  override suspend fun updateEntry(entryId: String, draft: LedgerEntryDraft): Result<Unit> =
    repository.updateEntry(userId = userId, entryId = entryId, draft = draft)

  override suspend fun updateEntryStatus(
    entryId: String,
    status: LedgerStatus,
    returnedDateKey: String?,
  ): Result<Unit> = repository.updateEntryStatus(userId, entryId, status, returnedDateKey)

  override suspend fun deleteEntry(entryId: String): Result<Unit> =
    repository.deleteEntry(userId, entryId)

  override suspend fun upsertEntryFromSync(entry: LedgerEntryItem, existsLocally: Boolean): Result<Unit> =
    repository.upsertEntryFromSync(userId, entry, existsLocally)
}

private class SharedGuestLedgerStore(private val storageFile: File) {
  val mutex = Mutex()
  val state = MutableStateFlow<List<LedgerEntryItem>>(emptyList())
  @Volatile private var loaded = false

  suspend fun ensureLoaded(): List<LedgerEntryItem> {
    if (loaded) return state.value
    return mutex.withLock {
      if (!loaded) {
        val initial = withContext(Dispatchers.IO) { readSync() }
        state.value = initial
        loaded = true
      }
      state.value
    }
  }

  suspend fun readFresh(): List<LedgerEntryItem> = mutex.withLock {
    val fresh = withContext(Dispatchers.IO) { readSync() }
    state.value = fresh
    loaded = true
    fresh
  }

  suspend fun clearAll() {
    mutex.withLock {
      withContext(Dispatchers.IO) {
        if (storageFile.exists()) storageFile.delete()
      }
      state.value = emptyList()
      loaded = true
    }
  }

  suspend fun mutate(transform: (List<LedgerEntryItem>) -> List<LedgerEntryItem>) {
    mutex.withLock {
      if (!loaded) {
        state.value = withContext(Dispatchers.IO) { readSync() }
        loaded = true
      }
      val updated = transform(state.value)
      withContext(Dispatchers.IO) { writeSync(updated) }
      state.value = updated
    }
  }

  private fun readSync(): List<LedgerEntryItem> {
    if (!storageFile.exists()) return emptyList()
    return try {
      val raw = storageFile.readText()
      if (raw.isBlank()) return emptyList()
      val array = JSONArray(raw)
      val today = LedgerMathCalculator.todayDayKey()
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val createdMillis = if (obj.has("createdAtMillis") && !obj.isNull("createdAtMillis")) {
            obj.optLong("createdAtMillis")
          } else null
          val updatedMillis = if (obj.has("updatedAtMillis") && !obj.isNull("updatedAtMillis")) {
            obj.optLong("updatedAtMillis")
          } else null
          val startKey = obj.optString("startDateKey").trim()
            .takeIf { LedgerEntryItem.DAY_KEY_REGEX.matches(it) } ?: today
          val dueKey = obj.optString("dueDateKey").trim()
            .takeIf { LedgerEntryItem.DAY_KEY_REGEX.matches(it) } ?: startKey
          val dueTime = if (obj.has("dueTimeMinutes") && !obj.isNull("dueTimeMinutes")) {
            obj.optInt("dueTimeMinutes").coerceIn(0, 1439)
          } else null
          val currency = if (obj.has("currencySymbol") && !obj.isNull("currencySymbol")) {
            obj.optString("currencySymbol").trim().take(LedgerEntryItem.MAX_CURRENCY_LENGTH).ifEmpty { null }
          } else null
          val returnedKey = if (obj.has("returnedDateKey") && !obj.isNull("returnedDateKey")) {
            obj.optString("returnedDateKey").trim().takeIf { LedgerEntryItem.DAY_KEY_REGEX.matches(it) }
          } else null
          val dueMillis = obj.optLong("dueAtMillis", -1L).takeIf { it >= 0L }
            ?: LedgerMathCalculator.computeDueAtMillis(dueKey, dueTime)
          add(
            LedgerEntryItem(
              id = obj.optString("id"),
              userId = obj.optString("userId", GUEST_USER_ID),
              type = LedgerEntryType.fromRaw(obj.optString("type")).name,
              itemKind = LedgerItemKind.fromRaw(obj.optString("itemKind")).name,
              title = obj.optString("title"),
              counterparty = obj.optString("counterparty"),
              notes = obj.optString("notes"),
              principalAmount = obj.optDouble("principalAmount", 0.0)
                .takeIf { it.isFinite() }?.coerceIn(0.0, LedgerEntryItem.MAX_PRINCIPAL_AMOUNT) ?: 0.0,
              currencySymbol = currency,
              startDateKey = startKey,
              dueDateKey = dueKey,
              dueTimeMinutes = dueTime,
              dueAtMillis = dueMillis,
              returnedDateKey = returnedKey,
              status = LedgerStatus.fromRaw(obj.optString("status")).name,
              paymentCycle = LedgerPaymentCycle.fromRaw(obj.optString("paymentCycle")).name,
              interestEnabled = obj.optBoolean("interestEnabled", false),
              interestType = LedgerInterestType.fromRaw(obj.optString("interestType")).name,
              interestRatePercent = obj.optDouble("interestRatePercent", 0.0)
                .takeIf { it.isFinite() }?.coerceIn(0.0, LedgerEntryItem.MAX_INTEREST_RATE) ?: 0.0,
              interestRatePeriod = LedgerInterestPeriod.fromRaw(obj.optString("interestRatePeriod")).name,
              compoundFrequency = LedgerInterestPeriod.fromRaw(obj.optString("compoundFrequency")).name,
              reminderEnabled = obj.optBoolean("reminderEnabled", true),
              createdAt = createdMillis?.let { Timestamp(Date(it)) },
              updatedAt = updatedMillis?.let { Timestamp(Date(it)) },
            ),
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun writeSync(entries: List<LedgerEntryItem>) {
    val array = JSONArray()
    entries.forEach { entry ->
      val obj = JSONObject().apply {
        put("id", entry.id)
        put("userId", entry.userId)
        put("type", entry.entryType.name)
        put("itemKind", entry.kind.name)
        put("title", entry.title)
        put("counterparty", entry.counterparty)
        put("notes", entry.notes)
        put("principalAmount", entry.principalAmount)
        if (!entry.currencySymbol.isNullOrBlank()) put("currencySymbol", entry.currencySymbol)
        put("startDateKey", entry.startDateKey)
        put("dueDateKey", entry.dueDateKey)
        if (entry.dueTimeMinutes != null) put("dueTimeMinutes", entry.dueTimeMinutes)
        put("dueAtMillis", entry.dueAtMillis)
        if (!entry.returnedDateKey.isNullOrBlank()) put("returnedDateKey", entry.returnedDateKey)
        put("status", entry.entryStatus.name)
        put("paymentCycle", entry.cycle.name)
        put("interestEnabled", entry.interestEnabled)
        put("interestType", entry.interestCalcType.name)
        put("interestRatePercent", entry.interestRatePercent)
        put("interestRatePeriod", entry.ratePeriod.name)
        put("compoundFrequency", entry.compoundPeriod.name)
        put("reminderEnabled", entry.reminderEnabled)
        entry.createdAt?.toDate()?.time?.let { put("createdAtMillis", it) }
        entry.updatedAt?.toDate()?.time?.let { put("updatedAtMillis", it) }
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

class GuestLedgerLocalDataSource(context: Context) : LedgerDataSource {
  private val store = getStore(context.applicationContext)

  override fun observeLedgerEntries(): Flow<SyncedLedgerSnapshot> = flow {
    store.ensureLoaded()
    store.state.collect { items ->
      emit(
        SyncedLedgerSnapshot(
          entries = items,
          hasPendingWrites = false,
          isFromCache = true,
        ),
      )
    }
  }

  suspend fun getAllEntries(): List<LedgerEntryItem> = store.readFresh()

  suspend fun clearAllEntries() = store.clearAll()

  private fun draftToItem(
    id: String,
    draft: LedgerEntryDraft,
    createdAt: Timestamp,
    updatedAt: Timestamp,
  ): LedgerEntryItem {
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
    val dueAtMillis = LedgerMathCalculator.computeDueAtMillis(cleanDue, cleanDueTime)

    return LedgerEntryItem(
      id = id,
      userId = SharedGuestLedgerStore.GUEST_USER_ID,
      type = draft.type.name,
      itemKind = draft.itemKind.name,
      title = cleanTitle,
      counterparty = draft.counterparty.trim().take(LedgerEntryItem.MAX_COUNTERPARTY_LENGTH),
      notes = draft.notes.trim().take(LedgerEntryItem.MAX_NOTES_LENGTH),
      principalAmount = if (draft.principalAmount.isFinite()) {
        draft.principalAmount.coerceIn(0.0, LedgerEntryItem.MAX_PRINCIPAL_AMOUNT)
      } else 0.0,
      currencySymbol = cleanCurrency,
      startDateKey = cleanStart,
      dueDateKey = cleanDue,
      dueTimeMinutes = cleanDueTime,
      dueAtMillis = dueAtMillis,
      returnedDateKey = cleanReturned,
      status = draft.status.name,
      paymentCycle = draft.paymentCycle.name,
      interestEnabled = draft.interestEnabled,
      interestType = draft.interestType.name,
      interestRatePercent = if (draft.interestRatePercent.isFinite()) {
        draft.interestRatePercent.coerceIn(0.0, LedgerEntryItem.MAX_INTEREST_RATE)
      } else 0.0,
      interestRatePeriod = draft.interestRatePeriod.name,
      compoundFrequency = draft.compoundFrequency.name,
      reminderEnabled = draft.reminderEnabled,
      createdAt = createdAt,
      updatedAt = updatedAt,
    )
  }

  override suspend fun createEntry(draft: LedgerEntryDraft): Result<String> = runCatching {
    val now = Timestamp(Date())
    val newId = "guest_ledger_${UUID.randomUUID()}"
    val item = draftToItem(newId, draft, createdAt = now, updatedAt = now)
    store.mutate { it + item }
    newId
  }

  override suspend fun updateEntry(entryId: String, draft: LedgerEntryDraft): Result<Unit> = runCatching {
    require(entryId.isNotBlank()) { "Entry ID must not be blank." }
    val now = Timestamp(Date())
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == entryId) {
          draftToItem(entryId, draft, createdAt = existing.createdAt ?: now, updatedAt = now)
        } else {
          existing
        }
      }
    }
  }

  override suspend fun updateEntryStatus(
    entryId: String,
    status: LedgerStatus,
    returnedDateKey: String?,
  ): Result<Unit> = runCatching {
    val now = Timestamp(Date())
    val cleanReturned = if (status == LedgerStatus.RETURNED) {
      returnedDateKey?.trim()?.takeIf { LedgerEntryItem.DAY_KEY_REGEX.matches(it) }
        ?: LedgerMathCalculator.todayDayKey()
    } else null
    store.mutate { list ->
      list.map { existing ->
        if (existing.id == entryId) {
          existing.copy(
            status = status.name,
            returnedDateKey = cleanReturned,
            updatedAt = now,
          )
        } else {
          existing
        }
      }
    }
  }

  override suspend fun deleteEntry(entryId: String): Result<Unit> = runCatching {
    store.mutate { list -> list.filterNot { it.id == entryId } }
  }

  override suspend fun upsertEntryFromSync(entry: LedgerEntryItem, existsLocally: Boolean): Result<Unit> = runCatching {
    val cleanId = entry.id.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
      .ifBlank { "guest_ledger_${UUID.randomUUID()}" }
    val nowTs = entry.updatedAt ?: Timestamp(Date())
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
    store.mutate { list ->
      val idx = list.indexOfFirst { it.id == cleanId }
      val createdTs = if (idx >= 0) list[idx].createdAt ?: entry.createdAt ?: nowTs else entry.createdAt ?: nowTs
      val normalized = draftToItem(cleanId, draft, createdAt = createdTs, updatedAt = nowTs)
      if (idx >= 0) {
        list.mapIndexed { i, item -> if (i == idx) normalized else item }
      } else {
        list + normalized
      }
    }
  }

  private companion object {
    const val FILE_NAME = "guest_ledger.json"
    private val storesLock = Any()
    private val stores = mutableMapOf<String, SharedGuestLedgerStore>()

    fun getStore(appContext: Context): SharedGuestLedgerStore {
      val file = File(appContext.filesDir, FILE_NAME)
      val key = file.absolutePath
      synchronized(storesLock) {
        return stores.getOrPut(key) { SharedGuestLedgerStore(file) }
      }
    }
  }
}
