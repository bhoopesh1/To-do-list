package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.IntervalNotificationMode
import com.example.data.preferences.PreferencesRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TRIGGER_TIME_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
}

private val SPECIFIED_PRESETS = listOf(15, 30, 45, 60, 120, 180, 240, 360)
private val RANDOM_RANGE_PRESETS = listOf(
  15 to 45,
  30 to 120,
  60 to 180,
  120 to 240,
)

private enum class CustomIntervalTarget {
  SPECIFIED,
  RANDOM_MIN,
  RANDOM_MAX,
}

fun formatIntervalSummary(preferences: AppPreferences): String {
  if (!preferences.intervalNotificationsEnabled) return "Off · Tap to set up"
  val base = when (preferences.intervalNotificationMode) {
    IntervalNotificationMode.SPECIFIED -> "Every ${formatIntervalMinutes(preferences.specifiedIntervalMinutes)}"
    IntervalNotificationMode.RANDOM ->
      "Random ${formatIntervalMinutes(preferences.randomMinIntervalMinutes)}–${formatIntervalMinutes(preferences.randomMaxIntervalMinutes)}"
  }
  return if (preferences.intervalPauseOvernight) "$base · Overnight pause" else base
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntervalSettingsSheet(
  preferences: AppPreferences,
  hasNotificationPermission: Boolean,
  onIntervalEnabledChange: (Boolean) -> Unit,
  onIntervalModeChange: (IntervalNotificationMode) -> Unit,
  onSpecifiedIntervalChange: (Int) -> Unit,
  onRandomIntervalRangeChange: (Int, Int) -> Unit,
  onPauseOvernightChange: (Boolean) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onSendTestIntervalNotification: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 4.dp)
        .padding(bottom = 24.dp)
        .testTag("interval_settings_sheet"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Interval Check-Ins",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Get gentle nudges on a fixed or random rhythm",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close interval settings")
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
      Spacer(modifier = Modifier.height(14.dp))

      IntervalNotificationContent(
        preferences = preferences,
        hasNotificationPermission = hasNotificationPermission,
        onIntervalEnabledChange = onIntervalEnabledChange,
        onIntervalModeChange = onIntervalModeChange,
        onSpecifiedIntervalChange = onSpecifiedIntervalChange,
        onRandomIntervalRangeChange = onRandomIntervalRangeChange,
        onPauseOvernightChange = onPauseOvernightChange,
        onRequestNotificationPermission = onRequestNotificationPermission,
        onSendTestIntervalNotification = onSendTestIntervalNotification,
        switchTestTag = "sheet_interval_notifications_switch",
      )

      Spacer(modifier = Modifier.height(14.dp))

      Button(
        onClick = onDismiss,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("interval_settings_done_button"),
      ) {
        Text("Done", maxLines = 1)
      }
    }
  }
}

@Composable
fun IntervalNotificationCard(
  preferences: AppPreferences,
  hasNotificationPermission: Boolean,
  onIntervalEnabledChange: (Boolean) -> Unit,
  onIntervalModeChange: (IntervalNotificationMode) -> Unit,
  onSpecifiedIntervalChange: (Int) -> Unit,
  onRandomIntervalRangeChange: (Int, Int) -> Unit,
  onPauseOvernightChange: (Boolean) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onSendTestIntervalNotification: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = modifier
      .widthIn(max = 640.dp)
      .fillMaxWidth()
      .testTag("interval_notification_card"),
  ) {
    Column(modifier = Modifier.padding(20.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.Schedule,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = "Interval Check-In Alerts",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      IntervalNotificationContent(
        preferences = preferences,
        hasNotificationPermission = hasNotificationPermission,
        onIntervalEnabledChange = onIntervalEnabledChange,
        onIntervalModeChange = onIntervalModeChange,
        onSpecifiedIntervalChange = onSpecifiedIntervalChange,
        onRandomIntervalRangeChange = onRandomIntervalRangeChange,
        onPauseOvernightChange = onPauseOvernightChange,
        onRequestNotificationPermission = onRequestNotificationPermission,
        onSendTestIntervalNotification = onSendTestIntervalNotification,
        switchTestTag = "settings_interval_notifications_switch",
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntervalNotificationContent(
  preferences: AppPreferences,
  hasNotificationPermission: Boolean,
  onIntervalEnabledChange: (Boolean) -> Unit,
  onIntervalModeChange: (IntervalNotificationMode) -> Unit,
  onSpecifiedIntervalChange: (Int) -> Unit,
  onRandomIntervalRangeChange: (Int, Int) -> Unit,
  onPauseOvernightChange: (Boolean) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onSendTestIntervalNotification: () -> Unit,
  switchTestTag: String,
) {
  var customTarget by remember { mutableStateOf<CustomIntervalTarget?>(null) }
  val haptic = LocalHapticFeedback.current

  val nextTriggerText = remember(preferences.nextIntervalTriggerMillis, preferences.intervalNotificationsEnabled) {
    val trigger = preferences.nextIntervalTriggerMillis
    if (!preferences.intervalNotificationsEnabled || trigger <= 0L) {
      null
    } else {
      val fmt = TRIGGER_TIME_FORMAT.get() ?: SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
      fmt.format(Date(trigger))
    }
  }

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
        text = "Enable interval check-ins",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "Receive periodic nudges between tasks",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = preferences.intervalNotificationsEnabled,
      onCheckedChange = { enabled ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onIntervalEnabledChange(enabled)
        if (enabled && !hasNotificationPermission) {
          onRequestNotificationPermission()
        }
      },
      modifier = Modifier.testTag(switchTestTag),
    )
  }

  AnimatedVisibility(visible = preferences.intervalNotificationsEnabled) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = "Schedule type",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        IntervalNotificationMode.entries.forEachIndexed { index, mode ->
          SegmentedButton(
            selected = preferences.intervalNotificationMode == mode,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onIntervalModeChange(mode)
            },
            shape = SegmentedButtonDefaults.itemShape(
              index = index,
              count = IntervalNotificationMode.entries.size,
            ),
            modifier = Modifier.testTag("interval_mode_${mode.name.lowercase()}"),
          ) {
            Text(mode.label, maxLines = 1)
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      if (preferences.intervalNotificationMode == IntervalNotificationMode.SPECIFIED) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Specified interval",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Alert every ${formatIntervalMinutes(preferences.specifiedIntervalMinutes)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          OutlinedButton(
            onClick = { customTarget = CustomIntervalTarget.SPECIFIED },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("custom_specified_interval_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Text("Custom", maxLines = 1)
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (preferences.specifiedIntervalMinutes !in SPECIFIED_PRESETS) {
            FilterChip(
              selected = true,
              onClick = { customTarget = CustomIntervalTarget.SPECIFIED },
              label = { Text(formatIntervalMinutes(preferences.specifiedIntervalMinutes), maxLines = 1) },
            )
          }
          SPECIFIED_PRESETS.forEach { minutes ->
            FilterChip(
              selected = preferences.specifiedIntervalMinutes == minutes,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSpecifiedIntervalChange(minutes)
              },
              label = { Text(formatIntervalMinutes(minutes), maxLines = 1) },
              modifier = Modifier.testTag("specified_interval_$minutes"),
            )
          }
        }
      } else {
        Text(
          text = "Random interval range",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Next alert triggers randomly between ${formatIntervalMinutes(preferences.randomMinIntervalMinutes)} and ${formatIntervalMinutes(preferences.randomMaxIntervalMinutes)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          RANDOM_RANGE_PRESETS.forEach { (minM, maxM) ->
            val selected = preferences.randomMinIntervalMinutes == minM &&
              preferences.randomMaxIntervalMinutes == maxM
            FilterChip(
              selected = selected,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRandomIntervalRangeChange(minM, maxM)
              },
              label = {
                Text(
                  "${formatIntervalMinutes(minM)}–${formatIntervalMinutes(maxM)}",
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("random_preset_${minM}_$maxM"),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        IntervalStepRow(
          label = "Minimum interval",
          minutes = preferences.randomMinIntervalMinutes,
          canDecrease = preferences.randomMinIntervalMinutes > PreferencesRepository.MIN_INTERVAL_MINUTES,
          canIncrease = preferences.randomMinIntervalMinutes + 5 <= preferences.randomMaxIntervalMinutes,
          onDecrease = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val nextMin = (preferences.randomMinIntervalMinutes - 5)
              .coerceAtLeast(PreferencesRepository.MIN_INTERVAL_MINUTES)
            onRandomIntervalRangeChange(nextMin, preferences.randomMaxIntervalMinutes)
          },
          onIncrease = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val nextMin = (preferences.randomMinIntervalMinutes + 5)
              .coerceAtMost(preferences.randomMaxIntervalMinutes)
            onRandomIntervalRangeChange(nextMin, preferences.randomMaxIntervalMinutes)
          },
          onCustomClick = { customTarget = CustomIntervalTarget.RANDOM_MIN },
          decTag = "random_min_dec",
          incTag = "random_min_inc",
        )

        Spacer(modifier = Modifier.height(6.dp))

        IntervalStepRow(
          label = "Maximum interval",
          minutes = preferences.randomMaxIntervalMinutes,
          canDecrease = preferences.randomMaxIntervalMinutes - 5 >= preferences.randomMinIntervalMinutes,
          canIncrease = preferences.randomMaxIntervalMinutes < PreferencesRepository.MAX_INTERVAL_MINUTES,
          onDecrease = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val nextMax = (preferences.randomMaxIntervalMinutes - 5)
              .coerceAtLeast(preferences.randomMinIntervalMinutes)
            onRandomIntervalRangeChange(preferences.randomMinIntervalMinutes, nextMax)
          },
          onIncrease = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val nextMax = (preferences.randomMaxIntervalMinutes + 5)
              .coerceAtMost(PreferencesRepository.MAX_INTERVAL_MINUTES)
            onRandomIntervalRangeChange(preferences.randomMinIntervalMinutes, nextMax)
          },
          onCustomClick = { customTarget = CustomIntervalTarget.RANDOM_MAX },
          decTag = "random_max_dec",
          incTag = "random_max_inc",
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
            text = "Pause overnight (10 PM – 8 AM)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Shift night alerts to 8:00 AM",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = preferences.intervalPauseOvernight,
          onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPauseOvernightChange(it)
          },
          modifier = Modifier.testTag("settings_interval_quiet_hours_switch"),
        )
      }

      if (nextTriggerText != null) {
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Schedule,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Next alert: $nextTriggerText",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedButton(
        onClick = onSendTestIntervalNotification,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("send_test_interval_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(
          imageVector = Icons.Outlined.NotificationsActive,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Send test interval alert", maxLines = 1, softWrap = false)
      }
    }
  }

  val activeCustomTarget = customTarget
  if (activeCustomTarget != null) {
    val dialogConfig = when (activeCustomTarget) {
      CustomIntervalTarget.SPECIFIED -> IntervalDialogConfig(
        "Custom specified interval (minutes)",
        preferences.specifiedIntervalMinutes,
        PreferencesRepository.MIN_INTERVAL_MINUTES,
        PreferencesRepository.MAX_INTERVAL_MINUTES,
      )
      CustomIntervalTarget.RANDOM_MIN -> IntervalDialogConfig(
        "Minimum random interval (minutes)",
        preferences.randomMinIntervalMinutes,
        PreferencesRepository.MIN_INTERVAL_MINUTES,
        preferences.randomMaxIntervalMinutes,
      )
      CustomIntervalTarget.RANDOM_MAX -> IntervalDialogConfig(
        "Maximum random interval (minutes)",
        preferences.randomMaxIntervalMinutes,
        preferences.randomMinIntervalMinutes,
        PreferencesRepository.MAX_INTERVAL_MINUTES,
      )
    }
    val dialogTitle = dialogConfig.title
    val initialMinutes = dialogConfig.initialMinutes
    val minAllowed = dialogConfig.minAllowed
    val maxAllowed = dialogConfig.maxAllowed
    var draftText by remember(activeCustomTarget, initialMinutes) {
      mutableStateOf(initialMinutes.toString())
    }
    var inputError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { customTarget = null },
      title = { Text(dialogTitle) },
      text = {
        Column {
          OutlinedTextField(
            value = draftText,
            onValueChange = { raw ->
              draftText = raw.filter { it.isDigit() }.take(3)
              inputError = null
            },
            label = { Text("Minutes ($minAllowed–$maxAllowed)") },
            singleLine = true,
            isError = inputError != null,
            supportingText = inputError?.let { err -> { Text(err) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val parsed = draftText.toIntOrNull()
            if (parsed == null || parsed < minAllowed || parsed > maxAllowed) {
              inputError = "Enter a number between $minAllowed and $maxAllowed"
              return@Button
            }
            when (activeCustomTarget) {
              CustomIntervalTarget.SPECIFIED -> onSpecifiedIntervalChange(parsed)
              CustomIntervalTarget.RANDOM_MIN ->
                onRandomIntervalRangeChange(parsed, preferences.randomMaxIntervalMinutes)
              CustomIntervalTarget.RANDOM_MAX ->
                onRandomIntervalRangeChange(preferences.randomMinIntervalMinutes, parsed)
            }
            customTarget = null
          },
        ) {
          Text("Apply")
        }
      },
      dismissButton = {
        TextButton(onClick = { customTarget = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun IntervalStepRow(
  label: String,
  minutes: Int,
  canDecrease: Boolean,
  canIncrease: Boolean,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
  onCustomClick: () -> Unit,
  decTag: String,
  incTag: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onBackground,
      modifier = Modifier.weight(1f),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onDecrease,
        enabled = canDecrease,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag(decTag),
      ) {
        Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
      }
      OutlinedButton(
        onClick = onCustomClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
      ) {
        Text(formatIntervalMinutes(minutes), maxLines = 1)
      }
      IconButton(
        onClick = onIncrease,
        enabled = canIncrease,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag(incTag),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
      }
    }
  }
}

private data class IntervalDialogConfig(
  val title: String,
  val initialMinutes: Int,
  val minAllowed: Int,
  val maxAllowed: Int,
)

private fun formatIntervalMinutes(minutes: Int): String {
  val clamped = minutes.coerceAtLeast(1)
  val hours = clamped / 60
  val rem = clamped % 60
  return when {
    hours == 0 -> "${rem}m"
    rem == 0 -> "${hours}h"
    else -> "${hours}h ${rem}m"
  }
}
