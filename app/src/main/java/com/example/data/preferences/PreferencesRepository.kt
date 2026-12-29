package com.example.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.security.SecureRandom

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "cadence_preferences"
)

enum class IntervalNotificationMode(val label: String) {
  SPECIFIED("Specified"),
  RANDOM("Random");

  companion object {
    fun fromRaw(raw: String?): IntervalNotificationMode =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SPECIFIED
  }
}

@Immutable
data class AppPreferences(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val taskRemindersEnabled: Boolean = true,
  val morningDigestEnabled: Boolean = true,
  val morningDigestHour: Int = 8,
  val morningDigestMinute: Int = 0,
  val cachedDigestPendingCount: Int = 0,
  val cachedDigestHighCount: Int = 0,
  val cachedDigestTopTitle: String = "",
  val isGuestMode: Boolean = false,
  val intervalNotificationsEnabled: Boolean = false,
  val intervalNotificationMode: IntervalNotificationMode = IntervalNotificationMode.SPECIFIED,
  val specifiedIntervalMinutes: Int = 60,
  val randomMinIntervalMinutes: Int = 30,
  val randomMaxIntervalMinutes: Int = 120,
  val intervalPauseOvernight: Boolean = false,
  val nextIntervalTriggerMillis: Long = 0L,
  val timeBlockSlotMinutes: Int = 60,
  val timeBlockDefaultStartMinute: Int = 540,
  val timeBlockDayStartMinute: Int = 0,
  val timeBlockDayEndMinute: Int = 1440,
  val desktopSyncEnabled: Boolean = true,
  val desktopAutoHotspotSync: Boolean = true,
  val desktopSyncPort: Int = 8765,
  val desktopPeerUrl: String = "",
  val desktopPairingToken: String = "",
  val lastDesktopSyncAtMillis: Long = 0L,
  val lastDesktopSyncSummary: String = "",
  val defaultCurrencySymbol: String = "",
  val motivationLabel: String = com.example.data.model.MotivationItem.DEFAULT_LABEL,
  val customMoods: List<String> = emptyList(),
  val lastRefreshedWeekEndKey: String = "",
)

class PreferencesRepository(private val context: Context) {
  private val dataStore = context.applicationContext.cadenceDataStore

  val preferences: Flow<AppPreferences> = dataStore.data
    .catch { exception ->
      if (exception is IOException) emit(emptyPreferences()) else throw exception
    }
    .map { prefs ->
      val minRandom = (prefs[KEY_RANDOM_MIN_INTERVAL_MINUTES] ?: 30).coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
      val maxRandom = (prefs[KEY_RANDOM_MAX_INTERVAL_MINUTES] ?: 120).coerceIn(minRandom, MAX_INTERVAL_MINUTES)
      val tbDayStart = (prefs[KEY_TB_DAY_START_MINUTE] ?: 0).coerceIn(0, 1380)
      val tbDayEnd = (prefs[KEY_TB_DAY_END_MINUTE] ?: 1440).coerceIn(tbDayStart + 60, 1440)
      AppPreferences(
        themeMode = ThemeMode.fromRaw(prefs[KEY_THEME_MODE]),
        taskRemindersEnabled = prefs[KEY_TASK_REMINDERS_ENABLED] ?: true,
        morningDigestEnabled = prefs[KEY_MORNING_DIGEST_ENABLED] ?: true,
        morningDigestHour = (prefs[KEY_MORNING_DIGEST_HOUR] ?: 8).coerceIn(0, 23),
        morningDigestMinute = (prefs[KEY_MORNING_DIGEST_MINUTE] ?: 0).coerceIn(0, 59),
        cachedDigestPendingCount = prefs[KEY_CACHED_PENDING_COUNT] ?: 0,
        cachedDigestHighCount = prefs[KEY_CACHED_HIGH_COUNT] ?: 0,
        cachedDigestTopTitle = prefs[KEY_CACHED_TOP_TITLE] ?: "",
        isGuestMode = prefs[KEY_IS_GUEST_MODE] ?: false,
        intervalNotificationsEnabled = prefs[KEY_INTERVAL_NOTIFICATIONS_ENABLED] ?: false,
        intervalNotificationMode = IntervalNotificationMode.fromRaw(prefs[KEY_INTERVAL_NOTIFICATION_MODE]),
        specifiedIntervalMinutes = (prefs[KEY_SPECIFIED_INTERVAL_MINUTES] ?: 60).coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES),
        randomMinIntervalMinutes = minRandom,
        randomMaxIntervalMinutes = maxRandom,
        intervalPauseOvernight = prefs[KEY_INTERVAL_PAUSE_OVERNIGHT] ?: false,
        nextIntervalTriggerMillis = prefs[KEY_NEXT_INTERVAL_TRIGGER_MILLIS] ?: 0L,
        timeBlockSlotMinutes = (prefs[KEY_TB_SLOT_MINUTES] ?: 60).coerceIn(MIN_TIME_BLOCK_MINUTES, MAX_TIME_BLOCK_MINUTES),
        timeBlockDefaultStartMinute = (prefs[KEY_TB_DEFAULT_START_MINUTE] ?: 540).coerceIn(0, 1439),
        timeBlockDayStartMinute = tbDayStart,
        timeBlockDayEndMinute = tbDayEnd,
        desktopSyncEnabled = prefs[KEY_DESKTOP_SYNC_ENABLED] ?: true,
        desktopAutoHotspotSync = prefs[KEY_DESKTOP_AUTO_HOTSPOT_SYNC] ?: true,
        desktopSyncPort = (prefs[KEY_DESKTOP_SYNC_PORT] ?: DEFAULT_DESKTOP_SYNC_PORT)
          .coerceIn(MIN_SYNC_PORT, MAX_SYNC_PORT),
        desktopPeerUrl = prefs[KEY_DESKTOP_PEER_URL] ?: "",
        desktopPairingToken = prefs[KEY_DESKTOP_PAIRING_TOKEN] ?: "",
        lastDesktopSyncAtMillis = prefs[KEY_LAST_DESKTOP_SYNC_AT_MILLIS] ?: 0L,
        lastDesktopSyncSummary = prefs[KEY_LAST_DESKTOP_SYNC_SUMMARY] ?: "",
        defaultCurrencySymbol = prefs[KEY_DEFAULT_CURRENCY_SYMBOL] ?: "",
        motivationLabel = com.example.data.model.MotivationItem.normalizeLabel(prefs[KEY_MOTIVATION_LABEL]),
        customMoods = decodeStringList(prefs[KEY_CUSTOM_MOODS_JSON]),
        lastRefreshedWeekEndKey = prefs[KEY_LAST_REFRESHED_WEEK_END_KEY] ?: "",
      )
    }

  suspend fun getCurrentPreferences(): AppPreferences = preferences.first()

  suspend fun setGuestMode(enabled: Boolean) {
    dataStore.edit { it[KEY_IS_GUEST_MODE] = enabled }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    dataStore.edit { it[KEY_THEME_MODE] = mode.name }
  }

  suspend fun setTaskRemindersEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_TASK_REMINDERS_ENABLED] = enabled }
  }

  suspend fun setMorningDigestEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_MORNING_DIGEST_ENABLED] = enabled }
  }

  suspend fun setMorningDigestTime(hour: Int, minute: Int) {
    dataStore.edit {
      it[KEY_MORNING_DIGEST_HOUR] = hour.coerceIn(0, 23)
      it[KEY_MORNING_DIGEST_MINUTE] = minute.coerceIn(0, 59)
    }
  }

  suspend fun setIntervalNotificationsEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_INTERVAL_NOTIFICATIONS_ENABLED] = enabled }
  }

  suspend fun setIntervalNotificationMode(mode: IntervalNotificationMode) {
    dataStore.edit { it[KEY_INTERVAL_NOTIFICATION_MODE] = mode.name }
  }

  suspend fun setSpecifiedIntervalMinutes(minutes: Int) {
    dataStore.edit {
      it[KEY_SPECIFIED_INTERVAL_MINUTES] = minutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
    }
  }

  suspend fun setRandomIntervalRange(minMinutes: Int, maxMinutes: Int) {
    val cleanMin = minMinutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
    val cleanMax = maxMinutes.coerceIn(cleanMin, MAX_INTERVAL_MINUTES)
    dataStore.edit {
      it[KEY_RANDOM_MIN_INTERVAL_MINUTES] = cleanMin
      it[KEY_RANDOM_MAX_INTERVAL_MINUTES] = cleanMax
    }
  }

  suspend fun setIntervalPauseOvernight(enabled: Boolean) {
    dataStore.edit { it[KEY_INTERVAL_PAUSE_OVERNIGHT] = enabled }
  }

  suspend fun setNextIntervalTriggerMillis(triggerAtMillis: Long) {
    dataStore.edit { it[KEY_NEXT_INTERVAL_TRIGGER_MILLIS] = triggerAtMillis.coerceAtLeast(0L) }
  }

  suspend fun setTimeBlockSlotMinutes(minutes: Int) {
    dataStore.edit {
      it[KEY_TB_SLOT_MINUTES] = minutes.coerceIn(MIN_TIME_BLOCK_MINUTES, MAX_TIME_BLOCK_MINUTES)
    }
  }

  suspend fun setTimeBlockDefaultStartMinute(minuteOfDay: Int) {
    dataStore.edit {
      it[KEY_TB_DEFAULT_START_MINUTE] = minuteOfDay.coerceIn(0, 1439)
    }
  }

  suspend fun setTimeBlockDayWindow(startMinute: Int, endMinute: Int) {
    val cleanStart = startMinute.coerceIn(0, 1380)
    val cleanEnd = endMinute.coerceIn(cleanStart + 60, 1440)
    dataStore.edit {
      it[KEY_TB_DAY_START_MINUTE] = cleanStart
      it[KEY_TB_DAY_END_MINUTE] = cleanEnd
    }
  }

  suspend fun resetTimeBlockSettings() {
    dataStore.edit {
      it[KEY_TB_SLOT_MINUTES] = 60
      it[KEY_TB_DEFAULT_START_MINUTE] = 540
      it[KEY_TB_DAY_START_MINUTE] = 0
      it[KEY_TB_DAY_END_MINUTE] = 1440
    }
  }

  suspend fun updateCachedDigestSummary(
    pendingCount: Int,
    highPriorityCount: Int,
    topTaskTitle: String,
  ) {
    dataStore.edit {
      if (it[KEY_CACHED_PENDING_COUNT] != pendingCount) {
        it[KEY_CACHED_PENDING_COUNT] = pendingCount
      }
      if (it[KEY_CACHED_HIGH_COUNT] != highPriorityCount) {
        it[KEY_CACHED_HIGH_COUNT] = highPriorityCount
      }
      if (it[KEY_CACHED_TOP_TITLE] != topTaskTitle) {
        it[KEY_CACHED_TOP_TITLE] = topTaskTitle
      }
    }
  }

  suspend fun getScheduledTaskIds(): Set<String> {
    return dataStore.data
      .catch { exception ->
        if (exception is IOException) emit(emptyPreferences()) else throw exception
      }
      .map { it[KEY_SCHEDULED_TASK_IDS].orEmpty() }
      .first()
  }

  suspend fun setScheduledTaskIds(ids: Set<String>) {
    dataStore.edit { prefs ->
      val existing = prefs[KEY_SCHEDULED_TASK_IDS].orEmpty()
      if (existing != ids) {
        prefs[KEY_SCHEDULED_TASK_IDS] = ids
      }
    }
  }

  suspend fun setDesktopSyncEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_DESKTOP_SYNC_ENABLED] = enabled }
  }

  suspend fun setDesktopAutoHotspotSync(enabled: Boolean) {
    dataStore.edit { it[KEY_DESKTOP_AUTO_HOTSPOT_SYNC] = enabled }
  }

  suspend fun setDesktopSyncPort(port: Int) {
    dataStore.edit {
      it[KEY_DESKTOP_SYNC_PORT] = port.coerceIn(MIN_SYNC_PORT, MAX_SYNC_PORT)
    }
  }

  suspend fun setDesktopPeerUrl(url: String) {
    dataStore.edit {
      it[KEY_DESKTOP_PEER_URL] = url.trim().take(200)
    }
  }

  suspend fun ensureDesktopPairingToken(): String {
    var resultToken = ""
    dataStore.edit { prefs ->
      val existing = prefs[KEY_DESKTOP_PAIRING_TOKEN].orEmpty().trim().uppercase()
      if (existing.length >= 4) {
        resultToken = existing
        if (prefs[KEY_DESKTOP_PAIRING_TOKEN] != existing) {
          prefs[KEY_DESKTOP_PAIRING_TOKEN] = existing
        }
      } else {
        resultToken = generatePairingToken(6)
        prefs[KEY_DESKTOP_PAIRING_TOKEN] = resultToken
      }
    }
    return resultToken
  }

  suspend fun regenerateDesktopPairingToken(): String {
    val next = generatePairingToken(6)
    dataStore.edit { it[KEY_DESKTOP_PAIRING_TOKEN] = next }
    return next
  }

  suspend fun setDesktopPairingToken(rawToken: String): Result<String> {
    val cleaned = rawToken.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "").take(32)
    if (cleaned.length < 4) {
      return Result.failure(IllegalArgumentException("Pairing key must be 4 to 32 letters or numbers."))
    }
    dataStore.edit { it[KEY_DESKTOP_PAIRING_TOKEN] = cleaned }
    return Result.success(cleaned)
  }

  suspend fun recordDesktopSyncSuccess(timestampMillis: Long, summary: String) {
    dataStore.edit {
      it[KEY_LAST_DESKTOP_SYNC_AT_MILLIS] = timestampMillis
      it[KEY_LAST_DESKTOP_SYNC_SUMMARY] = summary.trim().take(140)
    }
  }

  suspend fun setDefaultCurrencySymbol(symbol: String) {
    dataStore.edit {
      it[KEY_DEFAULT_CURRENCY_SYMBOL] = symbol.trim().take(8)
    }
  }

  suspend fun setLastRefreshedWeekEndKey(weekEndKey: String) {
    dataStore.edit {
      it[KEY_LAST_REFRESHED_WEEK_END_KEY] = weekEndKey.trim().take(16)
    }
  }

  suspend fun setMotivationLabel(label: String) {
    dataStore.edit {
      it[KEY_MOTIVATION_LABEL] = com.example.data.model.MotivationItem.normalizeLabel(label)
    }
  }

  suspend fun setCustomMoods(moods: List<String>) {
    val clean = moods
      .map { com.example.data.model.JournalMood.normalizeCustomLabel(it) }
      .filter { it.isNotEmpty() }
      .distinctBy { it.lowercase() }
      .take(com.example.data.model.JournalEntryItem.MAX_CUSTOM_MOODS)
    dataStore.edit {
      it[KEY_CUSTOM_MOODS_JSON] = encodeStringList(clean)
    }
  }

  suspend fun addCustomMood(rawMood: String) {
    val normalized = com.example.data.model.JournalMood.normalizeCustomLabel(rawMood)
    if (normalized.isEmpty()) return
    dataStore.edit { prefs ->
      val current = decodeStringList(prefs[KEY_CUSTOM_MOODS_JSON])
      if (current.any { it.equals(normalized, ignoreCase = true) }) return@edit
      val next = (current + normalized).take(com.example.data.model.JournalEntryItem.MAX_CUSTOM_MOODS)
      prefs[KEY_CUSTOM_MOODS_JSON] = encodeStringList(next)
    }
  }

  suspend fun removeCustomMood(rawMood: String) {
    val clean = rawMood.trim()
    if (clean.isEmpty()) return
    dataStore.edit { prefs ->
      val next = decodeStringList(prefs[KEY_CUSTOM_MOODS_JSON])
        .filterNot { it.equals(clean, ignoreCase = true) }
      prefs[KEY_CUSTOM_MOODS_JSON] = encodeStringList(next)
    }
  }

  private fun decodeStringList(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = org.json.JSONArray(raw)
      val out = mutableListOf<String>()
      for (i in 0 until arr.length()) {
        val value = com.example.data.model.JournalMood.normalizeCustomLabel(arr.optString(i))
        if (value.isNotEmpty() && out.none { it.equals(value, ignoreCase = true) }) {
          out.add(value)
        }
      }
      out.take(com.example.data.model.JournalEntryItem.MAX_CUSTOM_MOODS)
    }.getOrDefault(emptyList())
  }

  private fun encodeStringList(values: List<String>): String {
    val arr = org.json.JSONArray()
    values.forEach { arr.put(it) }
    return arr.toString()
  }

  companion object {
    const val MIN_INTERVAL_MINUTES = 5
    const val MAX_INTERVAL_MINUTES = 720
    const val MIN_TIME_BLOCK_MINUTES = 5
    const val MAX_TIME_BLOCK_MINUTES = 1440
    const val DEFAULT_DESKTOP_SYNC_PORT = 8765
    const val MIN_SYNC_PORT = 1024
    const val MAX_SYNC_PORT = 65535

    private const val PAIRING_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    private fun generatePairingToken(length: Int = 6): String {
      return buildString(length) {
        repeat(length) {
          append(PAIRING_ALPHABET[secureRandom.nextInt(PAIRING_ALPHABET.length)])
        }
      }
    }

    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_TASK_REMINDERS_ENABLED = booleanPreferencesKey("task_reminders_enabled")
    private val KEY_MORNING_DIGEST_ENABLED = booleanPreferencesKey("morning_digest_enabled")
    private val KEY_MORNING_DIGEST_HOUR = intPreferencesKey("morning_digest_hour")
    private val KEY_MORNING_DIGEST_MINUTE = intPreferencesKey("morning_digest_minute")
    private val KEY_CACHED_PENDING_COUNT = intPreferencesKey("cached_digest_pending_count")
    private val KEY_CACHED_HIGH_COUNT = intPreferencesKey("cached_digest_high_count")
    private val KEY_CACHED_TOP_TITLE = stringPreferencesKey("cached_digest_top_title")
    private val KEY_IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
    private val KEY_INTERVAL_NOTIFICATIONS_ENABLED = booleanPreferencesKey("interval_notifications_enabled")
    private val KEY_INTERVAL_NOTIFICATION_MODE = stringPreferencesKey("interval_notification_mode")
    private val KEY_SPECIFIED_INTERVAL_MINUTES = intPreferencesKey("specified_interval_minutes")
    private val KEY_RANDOM_MIN_INTERVAL_MINUTES = intPreferencesKey("random_min_interval_minutes")
    private val KEY_RANDOM_MAX_INTERVAL_MINUTES = intPreferencesKey("random_max_interval_minutes")
    private val KEY_INTERVAL_PAUSE_OVERNIGHT = booleanPreferencesKey("interval_pause_overnight")
    private val KEY_NEXT_INTERVAL_TRIGGER_MILLIS = longPreferencesKey("next_interval_trigger_millis")
    private val KEY_TB_SLOT_MINUTES = intPreferencesKey("tb_slot_minutes")
    private val KEY_TB_DEFAULT_START_MINUTE = intPreferencesKey("tb_default_start_minute")
    private val KEY_TB_DAY_START_MINUTE = intPreferencesKey("tb_day_start_minute")
    private val KEY_TB_DAY_END_MINUTE = intPreferencesKey("tb_day_end_minute")
    private val KEY_SCHEDULED_TASK_IDS = androidx.datastore.preferences.core.stringSetPreferencesKey("scheduled_task_ids")
    private val KEY_DESKTOP_SYNC_ENABLED = booleanPreferencesKey("desktop_sync_enabled")
    private val KEY_DESKTOP_AUTO_HOTSPOT_SYNC = booleanPreferencesKey("desktop_auto_hotspot_sync")
    private val KEY_DESKTOP_SYNC_PORT = intPreferencesKey("desktop_sync_port")
    private val KEY_DESKTOP_PEER_URL = stringPreferencesKey("desktop_peer_url")
    private val KEY_DESKTOP_PAIRING_TOKEN = stringPreferencesKey("desktop_pairing_token")
    private val KEY_LAST_DESKTOP_SYNC_AT_MILLIS = longPreferencesKey("last_desktop_sync_at_millis")
    private val KEY_LAST_DESKTOP_SYNC_SUMMARY = stringPreferencesKey("last_desktop_sync_summary")
    private val KEY_DEFAULT_CURRENCY_SYMBOL = stringPreferencesKey("default_currency_symbol")
    private val KEY_MOTIVATION_LABEL = stringPreferencesKey("motivation_label")
    private val KEY_CUSTOM_MOODS_JSON = stringPreferencesKey("custom_moods_json")
    private val KEY_LAST_REFRESHED_WEEK_END_KEY = stringPreferencesKey("last_refreshed_week_end_key")
  }
}
