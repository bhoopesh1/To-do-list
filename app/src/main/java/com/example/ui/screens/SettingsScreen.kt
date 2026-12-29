package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LaptopWindows
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.auth.GoogleSignInButton
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerMathCalculator
import com.example.data.model.ThemeMode
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.IntervalNotificationMode
import com.example.sync.DesktopSyncUiState
import com.example.ui.components.IntervalSettingsSheet
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.formatIntervalSummary
import com.example.viewmodel.TaskMetricsCalculator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  userDisplayName: String?,
  userEmail: String?,
  userPhotoUrl: String?,
  isGuest: Boolean,
  preferences: AppPreferences,
  hasNotificationPermission: Boolean,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  onThemeModeChange: (ThemeMode) -> Unit,
  onTaskRemindersChange: (Boolean) -> Unit,
  onMorningDigestChange: (Boolean) -> Unit,
  onMorningDigestTimeChange: (Int, Int) -> Unit,
  onIntervalNotificationsChange: (Boolean) -> Unit,
  onIntervalModeChange: (IntervalNotificationMode) -> Unit,
  onSpecifiedIntervalChange: (Int) -> Unit,
  onRandomIntervalRangeChange: (Int, Int) -> Unit,
  onIntervalPauseOvernightChange: (Boolean) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onSendTestNotification: () -> Unit,
  onSendTestIntervalNotification: () -> Unit,
  onGoogleUpgradeSuccess: () -> Unit,
  onExitGuestMode: () -> Unit,
  onSignOut: () -> Unit,
  onOpenTimeBlockSettings: () -> Unit = {},
  desktopSyncState: DesktopSyncUiState = DesktopSyncUiState(),
  onOpenDesktopSync: () -> Unit = {},
  onDefaultCurrencySymbolChange: (String) -> Unit = {},
  onMotivationLabelChange: (String) -> Unit = {},
  onAddCustomMood: (String) -> Unit = {},
  onRemoveCustomMood: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  var showThemeDialog by remember { mutableStateOf(false) }
  var showDigestTimePicker by remember { mutableStateOf(false) }
  var showIntervalSheet by remember { mutableStateOf(false) }
  var showSignOutConfirm by remember { mutableStateOf(false) }
  var authUpgradeError by remember { mutableStateOf<String?>(null) }

  val digestTimeLabel = remember(preferences.morningDigestHour, preferences.morningDigestMinute) {
    TaskMetricsCalculator.formatTimeOfDay(
      preferences.morningDigestHour,
      preferences.morningDigestMinute,
    )
  }

  val blockSummary = remember(
    preferences.timeBlockSlotMinutes,
    preferences.timeBlockDayStartMinute,
    preferences.timeBlockDayEndMinute,
  ) {
    val slot = TimeBlockDuration.formatMinutes(preferences.timeBlockSlotMinutes)
    val start = TimeBlockFormatters.formatMinuteOfDay(preferences.timeBlockDayStartMinute)
    val end = TimeBlockFormatters.formatMinuteOfDay(preferences.timeBlockDayEndMinute)
    "$slot slots · $start – $end"
  }

  val intervalSummary = remember(preferences) {
    formatIntervalSummary(preferences)
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .fillMaxSize()
      .testTag("settings_screen"),
  ) {
    item(key = "settings_header", contentType = "header") {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
      ) {
        Text(
          text = "Settings",
          style = MaterialTheme.typography.headlineLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        SyncStatusPill(
          isOnline = isOnline,
          hasPendingWrites = hasPendingWrites,
          isGuest = isGuest,
        )
      }
    }

    // Profile / Account Banner Card
    item(key = "settings_profile_banner", contentType = "profile_banner") {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (!isGuest && !userPhotoUrl.isNullOrBlank()) {
              AsyncImage(
                model = userPhotoUrl,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape),
              )
            } else {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isGuest) {
                  "Guest Workspace"
                } else {
                  userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = if (isGuest) {
                  "Saved on this device · Sign in to back up"
                } else {
                  userEmail?.takeIf { it.isNotBlank() } ?: "Cloud sync active"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (isGuest) {
            if (authUpgradeError != null) {
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = authUpgradeError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            Spacer(modifier = Modifier.height(14.dp))
            GoogleSignInButton(
              onAuthSuccess = {
                authUpgradeError = null
                onGoogleUpgradeSuccess()
              },
              onAuthError = { authUpgradeError = it },
            )
          }
        }
      }
    }

    // General Section
    item(key = "settings_general", contentType = "settings_group") {
      SettingsGroup(title = "General") {
        val themeIcon = when (preferences.themeMode) {
          ThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
          ThemeMode.LIGHT -> Icons.Outlined.LightMode
          ThemeMode.DARK -> Icons.Outlined.DarkMode
        }
        SettingsNavigationRow(
          icon = themeIcon,
          iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
          iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
          title = "Theme",
          subtitle = when (preferences.themeMode) {
            ThemeMode.SYSTEM -> "Match device setting"
            ThemeMode.LIGHT -> "Always light appearance"
            ThemeMode.DARK -> "Always dark appearance"
          },
          trailingLabel = preferences.themeMode.label,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showThemeDialog = true
          },
          modifier = Modifier.testTag("settings_theme_row"),
        )

        SettingsRowDivider()

        SettingsNavigationRow(
          icon = Icons.Outlined.ViewDay,
          iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
          iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
          title = "Time blocking",
          subtitle = blockSummary,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenTimeBlockSettings()
          },
          modifier = Modifier.testTag("settings_time_block_defaults_row"),
        )
      }
    }

    // Notifications Section
    item(key = "settings_notifications", contentType = "settings_group") {
      SettingsGroup(title = "Notifications") {
        if (!hasNotificationPermission) {
          Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Outlined.NotificationsOff,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = "Notifications paused by Android",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Button(
                onClick = onRequestNotificationPermission,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                  .heightIn(min = 40.dp)
                  .testTag("grant_notifications_button"),
              ) {
                Text("Allow", maxLines = 1)
              }
            }
          }
          SettingsRowDivider(fullBleed = true)
        }

        SettingsSwitchRow(
          icon = Icons.Outlined.NotificationsActive,
          iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
          iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
          title = "Task due-time alerts",
          subtitle = "Notify when scheduled tasks are due",
          checked = preferences.taskRemindersEnabled,
          onCheckedChange = { enabled ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTaskRemindersChange(enabled)
            if (enabled && !hasNotificationPermission) onRequestNotificationPermission()
          },
          switchTestTag = "settings_task_reminders_switch",
        )

        SettingsRowDivider()

        SettingsSwitchRow(
          icon = Icons.Outlined.WbSunny,
          iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
          iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
          title = "Daily morning digest",
          subtitle = "Morning summary of today's tasks",
          checked = preferences.morningDigestEnabled,
          onCheckedChange = { enabled ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onMorningDigestChange(enabled)
            if (enabled && !hasNotificationPermission) onRequestNotificationPermission()
          },
          switchTestTag = "settings_morning_digest_switch",
        )

        SettingsRowDivider()

        SettingsNavigationRow(
          icon = Icons.Outlined.Schedule,
          iconContainerColor = MaterialTheme.colorScheme.surfaceVariant,
          iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
          title = "Morning digest time",
          subtitle = "Daily delivery schedule",
          trailingLabel = digestTimeLabel,
          enabled = preferences.morningDigestEnabled,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showDigestTimePicker = true
          },
          modifier = Modifier.testTag("digest_time_button"),
        )

        SettingsRowDivider()

        // Split interactive row: tap left to customize fixed/random schedule sheet, switch toggles on/off
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showIntervalSheet = true
            }
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
            .testTag("settings_interval_configure_row"),
        ) {
          SettingsIconBadge(
            icon = Icons.Outlined.Timer,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          )
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Interval check-ins",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = intervalSummary,
              style = MaterialTheme.typography.bodySmall,
              color = if (preferences.intervalNotificationsEnabled) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Configure interval check-ins",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          VerticalDivider(
            modifier = Modifier.height(24.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
          )
          Spacer(modifier = Modifier.width(12.dp))
          Switch(
            checked = preferences.intervalNotificationsEnabled,
            onCheckedChange = { enabled ->
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onIntervalNotificationsChange(enabled)
              if (enabled && !hasNotificationPermission) {
                onRequestNotificationPermission()
              }
            },
            modifier = Modifier.testTag("settings_interval_notifications_switch"),
          )
        }

        SettingsRowDivider()

        SettingsNavigationRow(
          icon = Icons.AutoMirrored.Outlined.Send,
          iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          iconTint = MaterialTheme.colorScheme.primary,
          title = "Send test notification",
          subtitle = "Verify instant alert delivery",
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSendTestNotification()
          },
          modifier = Modifier.testTag("send_test_notification_button"),
        )
      }
    }

    // Lending & Currency Section
    item(key = "settings_ledger_currency", contentType = "settings_group") {
      SettingsGroup(title = "Lending & Currency") {
        @OptIn(ExperimentalLayoutApi::class)
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        ) {
          val currentSym = preferences.defaultCurrencySymbol
          var draftSym by remember(currentSym) { mutableStateOf(currentSym) }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = draftSym,
              onValueChange = { raw ->
                val clipped = raw.take(LedgerEntryItem.MAX_CURRENCY_LENGTH)
                draftSym = clipped
                onDefaultCurrencySymbolChange(clipped.trim())
              },
              label = { Text("Default symbol") },
              placeholder = { Text("Optional (e.g. $, ₹)") },
              singleLine = true,
              modifier = Modifier
                .weight(1f)
                .testTag("settings_currency_symbol_input"),
            )
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
              shape = RoundedCornerShape(12.dp),
            ) {
              Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              ) {
                Text(
                  text = "PREVIEW",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = LedgerMathCalculator.formatAmount(12500.5, currentSym),
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            LedgerEntryItem.CURRENCY_PRESETS.forEach { preset ->
              val label = if (preset.isEmpty()) "Plain" else preset
              val selected = currentSym.trim() == preset
              FilterChip(
                selected = selected,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  draftSym = preset
                  onDefaultCurrencySymbolChange(preset)
                },
                label = { Text(label) },
                modifier = Modifier.testTag("settings_currency_preset_${label.lowercase()}"),
              )
            }
          }
          Text(
            text = "Applied to Lending & Rentals entries that don't specify a custom symbol.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Motivation & Custom Moods Section
    item(key = "settings_personalization", contentType = "settings_group") {
      SettingsGroup(title = "Journal & Motivation") {
        @OptIn(ExperimentalLayoutApi::class)
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        ) {
          val currentLabel = preferences.motivationLabel
          var draftLabel by remember(currentLabel) { mutableStateOf(currentLabel) }
          OutlinedTextField(
            value = draftLabel,
            onValueChange = { raw ->
              val clipped = raw.take(com.example.data.model.MotivationItem.MAX_LABEL_LENGTH)
              draftLabel = clipped
              onMotivationLabelChange(clipped)
            },
            label = { Text("Motivation section heading") },
            placeholder = { Text(com.example.data.model.MotivationItem.DEFAULT_LABEL) },
            singleLine = true,
            supportingText = {
              Text("${draftLabel.length}/${com.example.data.model.MotivationItem.MAX_LABEL_LENGTH} · Shown on Home & Motivation screen")
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("settings_motivation_label_input"),
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

          Text(
            text = "Saved custom moods (${preferences.customMoods.size}/${com.example.data.model.JournalEntryItem.MAX_CUSTOM_MOODS})",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          var newMoodDraft by remember { mutableStateOf("") }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = newMoodDraft,
              onValueChange = { newMoodDraft = it.take(com.example.data.model.JournalEntryItem.MAX_CUSTOM_MOOD_LENGTH) },
              placeholder = { Text("e.g., Focused, Grateful") },
              singleLine = true,
              modifier = Modifier
                .weight(1f)
                .testTag("settings_custom_mood_input"),
            )
            Button(
              onClick = {
                val clean = com.example.data.model.JournalMood.normalizeCustomLabel(newMoodDraft)
                if (clean != null) {
                  onAddCustomMood(clean)
                  newMoodDraft = ""
                }
              },
              enabled = newMoodDraft.trim().isNotEmpty() &&
                preferences.customMoods.size < com.example.data.model.JournalEntryItem.MAX_CUSTOM_MOODS,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("settings_add_custom_mood_button"),
            ) {
              Text("Add")
            }
          }
          if (preferences.customMoods.isNotEmpty()) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              preferences.customMoods.forEach { mood ->
                FilterChip(
                  selected = false,
                  onClick = { onRemoveCustomMood(mood) },
                  label = { Text("$mood ×") },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_remove_mood_${mood.lowercase().replace(" ", "_")}"),
                )
              }
            }
            Text(
              text = "Tap a mood chip to remove it from your quick presets.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Data & Account Section
    item(key = "settings_data_account", contentType = "settings_group") {
      SettingsGroup(title = "Data & Account") {
        val syncIcon = when {
          isGuest || !isOnline -> Icons.Outlined.CloudOff
          hasPendingWrites -> Icons.Outlined.Sync
          else -> Icons.Outlined.CloudDone
        }
        val syncSubtitle = when {
          isGuest -> "On-device only · Link Google above to sync"
          !isOnline -> "Offline · Edits will sync when back online"
          hasPendingWrites -> "Syncing local edits to cloud..."
          else -> "Backed up locally and synced across devices"
        }
        SettingsInfoRow(
          icon = syncIcon,
          iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
          iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
          title = "Storage & sync",
          subtitle = syncSubtitle,
        )

        SettingsRowDivider()

        val desktopBadge = when {
          !desktopSyncState.isEnabled -> "Off"
          desktopSyncState.isSyncing -> "Syncing"
          desktopSyncState.wifiState.isWindowsHotspot -> "Hotspot"
          desktopSyncState.serverRunning -> "Ready"
          else -> "Wi-Fi"
        }
        val desktopSubtitle = when {
          !desktopSyncState.isEnabled -> "Paused · Tap to enable hotspot sync"
          desktopSyncState.wifiState.isWindowsHotspot ->
            "Hotspot connected · ${desktopSyncState.androidServerUrl ?: "Port ${desktopSyncState.serverPort}"}"
          desktopSyncState.wifiState.isWifiConnected ->
            "Wi-Fi ready · ${desktopSyncState.androidServerUrl ?: "Port ${desktopSyncState.serverPort}"}"
          else -> "Connect mobile Wi-Fi to Windows Hotspot"
        }
        SettingsNavigationRow(
          icon = Icons.Outlined.LaptopWindows,
          iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
          iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
          title = "Windows Hotspot & Desktop Sync",
          subtitle = desktopSubtitle,
          trailingLabel = desktopBadge,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenDesktopSync()
          },
          modifier = Modifier.testTag("settings_desktop_sync_row"),
        )

        SettingsRowDivider()

        if (isGuest) {
          SettingsNavigationRow(
            icon = Icons.AutoMirrored.Rounded.Logout,
            iconContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = "Return to sign-in screen",
            subtitle = "Switch to an existing Google account",
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onExitGuestMode()
            },
            modifier = Modifier.testTag("exit_guest_button"),
          )
        } else {
          SettingsNavigationRow(
            icon = Icons.AutoMirrored.Rounded.Logout,
            iconContainerColor = MaterialTheme.colorScheme.errorContainer,
            iconTint = MaterialTheme.colorScheme.onErrorContainer,
            title = "Sign out",
            subtitle = "Your synced data stays safe in cloud",
            titleColor = MaterialTheme.colorScheme.error,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showSignOutConfirm = true
            },
            modifier = Modifier.testTag("sign_out_button"),
          )
        }
      }
    }

    // Subtle About Footer
    item(key = "settings_about_footer", contentType = "footer") {
      Text(
        text = "Cadence v1.0 · Tasks, Time Blocks & Daily Journal",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth()
          .padding(top = 4.dp, bottom = 56.dp),
      )
    }
  }

  if (showThemeDialog) {
    AlertDialog(
      onDismissRequest = { showThemeDialog = false },
      title = { Text("Choose theme") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          ThemeMode.entries.forEach { mode ->
            val selected = preferences.themeMode == mode
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.RadioButton) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onThemeModeChange(mode)
                  showThemeDialog = false
                }
                .padding(horizontal = 8.dp, vertical = 10.dp)
                .testTag("theme_mode_${mode.name.lowercase()}"),
            ) {
              RadioButton(
                selected = selected,
                onClick = null,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = mode.label,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = when (mode) {
                    ThemeMode.SYSTEM -> "Follows Android system setting"
                    ThemeMode.LIGHT -> "Bright daylight canvas"
                    ThemeMode.DARK -> "Low-glare dark canvas"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showThemeDialog = false }) {
          Text("Done")
        }
      },
    )
  }

  if (showDigestTimePicker) {
    val timeState = rememberTimePickerState(
      initialHour = preferences.morningDigestHour,
      initialMinute = preferences.morningDigestMinute,
    )
    AlertDialog(
      onDismissRequest = { showDigestTimePicker = false },
      title = { Text("Morning digest time") },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = timeState)
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onMorningDigestTimeChange(timeState.hour, timeState.minute)
            showDigestTimePicker = false
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDigestTimePicker = false }) { Text("Cancel") }
      },
    )
  }

  if (showIntervalSheet) {
    IntervalSettingsSheet(
      preferences = preferences,
      hasNotificationPermission = hasNotificationPermission,
      onIntervalEnabledChange = onIntervalNotificationsChange,
      onIntervalModeChange = onIntervalModeChange,
      onSpecifiedIntervalChange = onSpecifiedIntervalChange,
      onRandomIntervalRangeChange = onRandomIntervalRangeChange,
      onPauseOvernightChange = onIntervalPauseOvernightChange,
      onRequestNotificationPermission = onRequestNotificationPermission,
      onSendTestIntervalNotification = onSendTestIntervalNotification,
      onDismiss = { showIntervalSheet = false },
    )
  }

  if (showSignOutConfirm) {
    AlertDialog(
      onDismissRequest = { showSignOutConfirm = false },
      title = { Text("Sign out of Cadence?") },
      text = { Text("Your tasks, blocks, and journal entries stay safely synced in the cloud.") },
      confirmButton = {
        Button(
          onClick = {
            showSignOutConfirm = false
            onSignOut()
          },
        ) {
          Text("Sign out")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SettingsGroup(
  title: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = Modifier
      .widthIn(max = 640.dp)
      .fillMaxWidth(),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
  }
}

@Composable
private fun SettingsIconBadge(
  icon: ImageVector,
  containerColor: Color,
  contentColor: Color,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(36.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(containerColor),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(19.dp),
    )
  }
}

@Composable
private fun SettingsRowDivider(fullBleed: Boolean = false) {
  HorizontalDivider(
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    modifier = Modifier.padding(start = if (fullBleed) 0.dp else 66.dp),
  )
}

@Composable
private fun SettingsNavigationRow(
  icon: ImageVector,
  iconContainerColor: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  trailingLabel: String? = null,
  titleColor: Color = MaterialTheme.colorScheme.onBackground,
  enabled: Boolean = true,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 60.dp)
      .alpha(if (enabled) 1f else 0.48f)
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    SettingsIconBadge(
      icon = icon,
      containerColor = iconContainerColor,
      contentColor = iconTint,
    )
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = titleColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (trailingLabel != null) {
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(8.dp),
      ) {
        Text(
          text = trailingLabel,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }
    Spacer(modifier = Modifier.width(6.dp))
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
private fun SettingsSwitchRow(
  icon: ImageVector,
  iconContainerColor: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  switchTestTag: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 60.dp)
      .clickable(role = Role.Switch) { onCheckedChange(!checked) }
      .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    SettingsIconBadge(
      icon = icon,
      containerColor = iconContainerColor,
      contentColor = iconTint,
    )
    Spacer(modifier = Modifier.width(14.dp))
    Column(
      modifier = Modifier
        .weight(1f)
        .padding(end = 12.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(switchTestTag),
    )
  }
}

@Composable
private fun SettingsInfoRow(
  icon: ImageVector,
  iconContainerColor: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 60.dp)
      .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    SettingsIconBadge(
      icon = icon,
      containerColor = iconContainerColor,
      contentColor = iconTint,
    )
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
