package com.example.viewmodel

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ThemeMode
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.IntervalNotificationMode
import com.example.data.preferences.PreferencesRepository
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class TimeBlockPrefs(
  val slotMinutes: Int = 60,
  val defaultStartMinute: Int = 540,
  val dayStartMinute: Int = 0,
  val dayEndMinute: Int = 1440,
)

@Immutable
data class DigestSchedulePrefs(
  val enabled: Boolean = true,
  val hour: Int = 8,
  val minute: Int = 0,
)

class PreferencesViewModel(
  private val appContext: Context,
  private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

  val preferencesOrNull: StateFlow<AppPreferences?> = preferencesRepository.preferences
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = null,
    )

  val preferences: StateFlow<AppPreferences> = preferencesOrNull
    .map { it ?: AppPreferences() }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AppPreferences(),
    )

  val themeMode: StateFlow<ThemeMode> = preferences
    .map { it.themeMode }
    .distinctUntilChanged()
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = ThemeMode.SYSTEM,
    )

  val isGuestModeOrNull: StateFlow<Boolean?> = preferencesOrNull
    .map { it?.isGuestMode }
    .distinctUntilChanged()
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = null,
    )

  val timeBlockPrefs: StateFlow<TimeBlockPrefs> = preferences
    .map {
      TimeBlockPrefs(
        slotMinutes = it.timeBlockSlotMinutes,
        defaultStartMinute = it.timeBlockDefaultStartMinute,
        dayStartMinute = it.timeBlockDayStartMinute,
        dayEndMinute = it.timeBlockDayEndMinute,
      )
    }
    .distinctUntilChanged()
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = TimeBlockPrefs(),
    )

  val digestSchedulePrefs: StateFlow<DigestSchedulePrefs> = preferences
    .map {
      DigestSchedulePrefs(
        enabled = it.morningDigestEnabled,
        hour = it.morningDigestHour,
        minute = it.morningDigestMinute,
      )
    }
    .distinctUntilChanged()
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = DigestSchedulePrefs(),
    )

  val intervalNotificationsEnabled: StateFlow<Boolean> = preferences
    .map { it.intervalNotificationsEnabled }
    .distinctUntilChanged()
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = false,
    )

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch {
      preferencesRepository.setThemeMode(mode)
    }
  }

  fun setGuestMode(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setGuestMode(enabled)
    }
  }

  fun setTaskRemindersEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setTaskRemindersEnabled(enabled)
    }
  }

  fun setMorningDigestEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setMorningDigestEnabled(enabled)
      val current = preferencesRepository.getCurrentPreferences()
      ReminderScheduler.scheduleMorningDigest(
        context = appContext,
        enabled = enabled,
        hour = current.morningDigestHour,
        minute = current.morningDigestMinute,
      )
    }
  }

  fun setMorningDigestTime(hour: Int, minute: Int) {
    viewModelScope.launch {
      preferencesRepository.setMorningDigestTime(hour, minute)
      val current = preferencesRepository.getCurrentPreferences()
      ReminderScheduler.scheduleMorningDigest(
        context = appContext,
        enabled = current.morningDigestEnabled,
        hour = hour,
        minute = minute,
      )
    }
  }

  fun setIntervalNotificationsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setIntervalNotificationsEnabled(enabled)
      rescheduleIntervalNotifications()
    }
  }

  fun setIntervalNotificationMode(mode: IntervalNotificationMode) {
    viewModelScope.launch {
      preferencesRepository.setIntervalNotificationMode(mode)
      rescheduleIntervalNotifications()
    }
  }

  fun setSpecifiedIntervalMinutes(minutes: Int) {
    viewModelScope.launch {
      preferencesRepository.setSpecifiedIntervalMinutes(minutes)
      rescheduleIntervalNotifications()
    }
  }

  fun setRandomIntervalRange(minMinutes: Int, maxMinutes: Int) {
    viewModelScope.launch {
      preferencesRepository.setRandomIntervalRange(minMinutes, maxMinutes)
      rescheduleIntervalNotifications()
    }
  }

  fun setIntervalPauseOvernight(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setIntervalPauseOvernight(enabled)
      rescheduleIntervalNotifications()
    }
  }

  fun setTimeBlockSlotMinutes(minutes: Int) {
    viewModelScope.launch {
      preferencesRepository.setTimeBlockSlotMinutes(minutes)
    }
  }

  fun setTimeBlockDefaultStartMinute(minuteOfDay: Int) {
    viewModelScope.launch {
      preferencesRepository.setTimeBlockDefaultStartMinute(minuteOfDay)
    }
  }

  fun setTimeBlockDayWindow(startMinute: Int, endMinute: Int) {
    viewModelScope.launch {
      preferencesRepository.setTimeBlockDayWindow(startMinute, endMinute)
    }
  }

  fun resetTimeBlockSettings() {
    viewModelScope.launch {
      preferencesRepository.resetTimeBlockSettings()
    }
  }

  fun ensureIntervalScheduleUpToDate() {
    viewModelScope.launch {
      val current = preferencesRepository.getCurrentPreferences()
      if (current.intervalNotificationsEnabled &&
        current.nextIntervalTriggerMillis <= System.currentTimeMillis()
      ) {
        val next = ReminderScheduler.scheduleIntervalNotification(appContext, current)
        preferencesRepository.setNextIntervalTriggerMillis(next)
      }
    }
  }

  private suspend fun rescheduleIntervalNotifications() {
    val updated = preferencesRepository.getCurrentPreferences()
    if (updated.intervalNotificationsEnabled) {
      val nextTrigger = ReminderScheduler.scheduleIntervalNotification(appContext, updated)
      preferencesRepository.setNextIntervalTriggerMillis(nextTrigger)
    } else {
      ReminderScheduler.cancelIntervalNotification(appContext)
      preferencesRepository.setNextIntervalTriggerMillis(0L)
    }
  }

  fun sendTestDigestNotification(): Boolean {
    if (!NotificationHelper.hasNotificationPermission(appContext)) return false
    val current = preferences.value
    NotificationHelper.showMorningDigest(
      context = appContext,
      pendingCount = current.cachedDigestPendingCount,
      highPriorityCount = current.cachedDigestHighCount,
      topTaskTitle = current.cachedDigestTopTitle,
    )
    return true
  }

  fun sendTestIntervalNotification(): Boolean {
    if (!NotificationHelper.hasNotificationPermission(appContext)) return false
    val current = preferences.value
    NotificationHelper.showIntervalCheckIn(
      context = appContext,
      pendingCount = current.cachedDigestPendingCount,
      highPriorityCount = current.cachedDigestHighCount,
      topTaskTitle = current.cachedDigestTopTitle,
      isRandomMode = current.intervalNotificationMode == IntervalNotificationMode.RANDOM,
    )
    return true
  }

  fun clearTaskRemindersOnSignOut() {
    viewModelScope.launch {
      val scheduledIds = preferencesRepository.getScheduledTaskIds()
      if (scheduledIds.isNotEmpty()) {
        ReminderScheduler.cancelAllTaskReminders(appContext, scheduledIds)
        preferencesRepository.setScheduledTaskIds(emptySet())
      }
    }
  }

  fun setDesktopSyncEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setDesktopSyncEnabled(enabled)
      if (enabled) {
        preferencesRepository.ensureDesktopPairingToken()
      }
    }
  }

  fun setDesktopAutoHotspotSync(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setDesktopAutoHotspotSync(enabled)
    }
  }

  fun setDesktopSyncPort(port: Int) {
    viewModelScope.launch {
      preferencesRepository.setDesktopSyncPort(port)
    }
  }

  fun setDesktopPeerUrl(url: String) {
    viewModelScope.launch {
      preferencesRepository.setDesktopPeerUrl(url)
    }
  }

  fun ensureDesktopPairingToken() {
    viewModelScope.launch {
      preferencesRepository.ensureDesktopPairingToken()
    }
  }

  fun regenerateDesktopPairingToken() {
    viewModelScope.launch {
      preferencesRepository.regenerateDesktopPairingToken()
    }
  }

  fun setDesktopPairingToken(token: String) {
    viewModelScope.launch {
      preferencesRepository.setDesktopPairingToken(token)
    }
  }

  fun setDefaultCurrencySymbol(symbol: String) {
    viewModelScope.launch {
      preferencesRepository.setDefaultCurrencySymbol(symbol)
    }
  }

  fun setLastRefreshedWeekEndKey(weekEndKey: String) {
    viewModelScope.launch {
      preferencesRepository.setLastRefreshedWeekEndKey(weekEndKey)
    }
  }

  fun setMotivationLabel(label: String) {
    viewModelScope.launch {
      preferencesRepository.setMotivationLabel(label)
    }
  }

  fun setCustomMoods(moods: List<String>) {
    viewModelScope.launch {
      preferencesRepository.setCustomMoods(moods)
    }
  }

  fun addCustomMood(mood: String) {
    viewModelScope.launch {
      preferencesRepository.addCustomMood(mood)
    }
  }

  fun removeCustomMood(mood: String) {
    viewModelScope.launch {
      preferencesRepository.removeCustomMood(mood)
    }
  }
}
