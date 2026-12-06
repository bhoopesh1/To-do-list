package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.auth.GoogleSignInButton
import com.example.data.model.ThemeMode
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.IntervalNotificationMode
import com.example.ui.components.IntervalNotificationCard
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
  modifier: Modifier = Modifier,
) {
  var showDigestTimePicker by remember { mutableStateOf(false) }
  var showSignOutConfirm by remember { mutableStateOf(false) }
  var authUpgradeError by remember { mutableStateOf<String?>(null) }

  val digestTimeLabel = remember(preferences.morningDigestHour, preferences.morningDigestMinute) {
    TaskMetricsCalculator.formatTimeOfDay(
      preferences.morningDigestHour,
      preferences.morningDigestMinute,
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .fillMaxSize()
      .testTag("settings_screen"),
  ) {
    item(key = "settings_header", contentType = "header") {
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
      ) {
        Text(
          text = "Settings",
          style = MaterialTheme.typography.headlineLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Theme accessibility, push notifications, offline storage, and cross-platform sync.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Appearance & Dark Mode Accessibility
    item(key = "settings_appearance", contentType = "section_card") {
      SettingsSectionCard(
        title = "Appearance & Accessibility",
        icon = Icons.Outlined.DarkMode,
      ) {
        Text(
          text = "Choose System to match your device, or lock Light or Dark mode for reading comfort and high contrast.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
              selected = preferences.themeMode == mode,
              onClick = { onThemeModeChange(mode) },
              shape = SegmentedButtonDefaults.itemShape(
                index = index,
                count = ThemeMode.entries.size,
              ),
              modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
            ) {
              Text(text = mode.label, maxLines = 1)
            }
          }
        }
      }
    }

    // Notifications & Morning Digest
    item(key = "settings_notifications", contentType = "section_card") {
      SettingsSectionCard(
        title = "Push Notifications & Morning Digest",
        icon = if (hasNotificationPermission) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
      ) {
        if (!hasNotificationPermission) {
          Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 12.dp),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text(
                text = "Notifications are currently disabled",
                style = MaterialTheme.typography.titleSmall,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Grant notification permission so due-time alerts and your morning digest can reach you.",
                style = MaterialTheme.typography.bodySmall,
              )
              Spacer(modifier = Modifier.height(10.dp))
              Button(
                onClick = onRequestNotificationPermission,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("grant_notifications_button"),
              ) {
                Text("Enable notifications", maxLines = 1)
              }
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Task due-time alerts",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Notify when scheduled tasks are due",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.taskRemindersEnabled,
            onCheckedChange = {
              onTaskRemindersChange(it)
              if (it && !hasNotificationPermission) onRequestNotificationPermission()
            },
            modifier = Modifier.testTag("settings_task_reminders_switch"),
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Daily morning digest",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Daily summary of today's tasks and top priority",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.morningDigestEnabled,
            onCheckedChange = {
              onMorningDigestChange(it)
              if (it && !hasNotificationPermission) onRequestNotificationPermission()
            },
            modifier = Modifier.testTag("settings_morning_digest_switch"),
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 12.dp),
          ) {
            Text(
              text = "Morning digest time",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Scheduled local delivery time",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          OutlinedButton(
            onClick = { showDigestTimePicker = true },
            enabled = preferences.morningDigestEnabled,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("digest_time_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(
              imageVector = Icons.Outlined.Schedule,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = digestTimeLabel,
              maxLines = 1,
              softWrap = false,
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
          onClick = onSendTestNotification,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("send_test_notification_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Icon(
            imageVector = Icons.Outlined.NotificationsActive,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Send test alert",
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }

    // Interval Notifications (Random or Specified)
    item(key = "settings_interval", contentType = "interval_card") {
      IntervalNotificationCard(
        preferences = preferences,
        hasNotificationPermission = hasNotificationPermission,
        onIntervalEnabledChange = onIntervalNotificationsChange,
        onIntervalModeChange = onIntervalModeChange,
        onSpecifiedIntervalChange = onSpecifiedIntervalChange,
        onRandomIntervalRangeChange = onRandomIntervalRangeChange,
        onPauseOvernightChange = onIntervalPauseOvernightChange,
        onRequestNotificationPermission = onRequestNotificationPermission,
        onSendTestIntervalNotification = onSendTestIntervalNotification,
      )
    }

    // Cloud Sync & Offline Cache
    item(key = "settings_sync", contentType = "section_card") {
      SettingsSectionCard(
        title = "Offline Storage & Sync",
        icon = if (isGuest || !isOnline) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone,
      ) {
        val statusSummary = when {
          isGuest -> "Guest Mode active — your tasks are saved locally on this device. Sign in with Google below to back them up and sync across devices."
          !isOnline -> "Offline mode active — tasks are stored locally on your device and will sync automatically when you reconnect."
          hasPendingWrites -> "Syncing local edits to your cloud workspace..."
          else -> "All tasks are backed up locally for offline access and synced across your signed-in devices."
        }
        Text(
          text = statusSummary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Account Card (Guest upgrade or Google Account)
    item(key = "settings_account", contentType = "section_card") {
      SettingsSectionCard(
        title = if (isGuest) "Guest Session" else "Synced Account",
        icon = Icons.Rounded.AccountCircle,
      ) {
        if (isGuest) {
          Text(
            text = "You're using Cadence as a Guest. Link your Google account to sync your existing tasks to the cloud and access them on other devices.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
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
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(
            onClick = onExitGuestMode,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("exit_guest_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Logout,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Return to sign-in screen",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (!userPhotoUrl.isNullOrBlank()) {
              AsyncImage(
                model = userPhotoUrl,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google User",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              if (!userEmail.isNullOrBlank()) {
                Text(
                  text = userEmail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          OutlinedButton(
            onClick = { showSignOutConfirm = true },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("sign_out_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Logout,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sign out", maxLines = 1)
          }
        }
      }
    }

    item(key = "settings_bottom_spacer", contentType = "spacer") { Spacer(modifier = Modifier.height(64.dp)) }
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

  if (showSignOutConfirm) {
    AlertDialog(
      onDismissRequest = { showSignOutConfirm = false },
      title = { Text("Sign out of Cadence?") },
      text = { Text("Your tasks stay safely synced in the cloud for when you sign back in.") },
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
private fun SettingsSectionCard(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  content: @Composable () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier
      .widthIn(max = 640.dp)
      .fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(20.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      content()
    }
  }
}
