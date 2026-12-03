package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "cadence_preferences"
)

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
)

class PreferencesRepository(private val context: Context) {
  private val dataStore = context.applicationContext.cadenceDataStore

  val preferences: Flow<AppPreferences> = dataStore.data
    .catch { exception ->
      if (exception is IOException) emit(emptyPreferences()) else throw exception
    }
    .map { prefs ->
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

  suspend fun updateCachedDigestSummary(
    pendingCount: Int,
    highPriorityCount: Int,
    topTaskTitle: String,
  ) {
    dataStore.edit {
      it[KEY_CACHED_PENDING_COUNT] = pendingCount
      it[KEY_CACHED_HIGH_COUNT] = highPriorityCount
      it[KEY_CACHED_TOP_TITLE] = topTaskTitle
    }
  }

  private companion object {
    val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    val KEY_TASK_REMINDERS_ENABLED = booleanPreferencesKey("task_reminders_enabled")
    val KEY_MORNING_DIGEST_ENABLED = booleanPreferencesKey("morning_digest_enabled")
    val KEY_MORNING_DIGEST_HOUR = intPreferencesKey("morning_digest_hour")
    val KEY_MORNING_DIGEST_MINUTE = intPreferencesKey("morning_digest_minute")
    val KEY_CACHED_PENDING_COUNT = intPreferencesKey("cached_digest_pending_count")
    val KEY_CACHED_HIGH_COUNT = intPreferencesKey("cached_digest_high_count")
    val KEY_CACHED_TOP_TITLE = stringPreferencesKey("cached_digest_top_title")
    val KEY_IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
  }
}
