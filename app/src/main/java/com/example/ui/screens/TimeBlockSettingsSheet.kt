package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.TimeBlockDuration
import com.example.data.model.TimeBlockFormatters
import com.example.data.preferences.PreferencesRepository

private enum class TimeBlockPickerTarget {
  DEFAULT_START,
  DAY_START,
  DAY_END,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimeBlockSettingsSheet(
  slotMinutes: Int,
  defaultStartMinute: Int,
  dayStartMinute: Int,
  dayEndMinute: Int,
  onSlotMinutesChange: (Int) -> Unit,
  onDefaultStartMinuteChange: (Int) -> Unit,
  onDayWindowChange: (startMinute: Int, endMinute: Int) -> Unit,
  onResetDefaults: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var hoursText by remember { mutableStateOf((slotMinutes / 60).toString()) }
  var minutesText by remember { mutableStateOf((slotMinutes % 60).toString()) }
  var customTimeError by remember { mutableStateOf<String?>(null) }
  var pickerTarget by remember { mutableStateOf<TimeBlockPickerTarget?>(null) }

  LaunchedEffect(slotMinutes) {
    hoursText = (slotMinutes / 60).toString()
    minutesText = (slotMinutes % 60).toString()
    customTimeError = null
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(
            imageVector = Icons.Outlined.Tune,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "Time Block Settings",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Separate time values for blocks & day grid",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        TextButton(
          onClick = onResetDefaults,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("tb_settings_reset_button"),
        ) {
          Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Reset", maxLines = 1)
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Section 1: Separate Custom Time Value
      Text(
        text = "Time value per block",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Current time value",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = TimeBlockDuration.formatMinutes(slotMinutes),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = {
                  onSlotMinutesChange(
                    (slotMinutes - 5).coerceAtLeast(PreferencesRepository.MIN_TIME_BLOCK_MINUTES),
                  )
                },
                enabled = slotMinutes > PreferencesRepository.MIN_TIME_BLOCK_MINUTES,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("tb_settings_step_minus"),
              ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease time value by 5 minutes")
              }
              IconButton(
                onClick = {
                  onSlotMinutesChange(
                    (slotMinutes + 5).coerceAtMost(PreferencesRepository.MAX_TIME_BLOCK_MINUTES),
                  )
                },
                enabled = slotMinutes < PreferencesRepository.MAX_TIME_BLOCK_MINUTES,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("tb_settings_step_plus"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase time value by 5 minutes")
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Direct Hours & Minutes Separate Input
          Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = hoursText,
              onValueChange = { raw ->
                hoursText = raw.filter { it.isDigit() }.take(2)
                customTimeError = null
              },
              label = { Text("Hours") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier
                .weight(1f)
                .testTag("tb_settings_hours_input"),
            )
            OutlinedTextField(
              value = minutesText,
              onValueChange = { raw ->
                minutesText = raw.filter { it.isDigit() }.take(3)
                customTimeError = null
              },
              label = { Text("Minutes") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier
                .weight(1f)
                .testTag("tb_settings_minutes_input"),
            )
            Button(
              onClick = {
                val h = hoursText.toIntOrNull() ?: 0
                val m = minutesText.toIntOrNull() ?: 0
                val total = h * 60 + m
                if (total < PreferencesRepository.MIN_TIME_BLOCK_MINUTES ||
                  total > PreferencesRepository.MAX_TIME_BLOCK_MINUTES
                ) {
                  customTimeError = "Enter between 5m and 24h (1440m)"
                } else {
                  onSlotMinutesChange(total)
                  customTimeError = null
                }
              },
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .padding(top = 4.dp)
                .heightIn(min = 52.dp)
                .testTag("tb_settings_apply_custom_time_button"),
            ) {
              Text("Apply", maxLines = 1)
            }
          }

          if (customTimeError != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = customTimeError.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          Text(
            text = "Quick presets",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            TimeBlockDuration.entries.forEach { preset ->
              FilterChip(
                selected = slotMinutes == preset.minutes,
                onClick = { onSlotMinutesChange(preset.minutes) },
                label = { Text(preset.shortLabel, maxLines = 1) },
                modifier = Modifier.testTag("tb_settings_preset_${preset.shortLabel}"),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Section 2: Default Start Time for New Blocks
      Text(
        text = "Default start time",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.padding(14.dp),
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 12.dp),
          ) {
            Text(
              text = "New block start time",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Pre-filled when creating a block from + New block",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = { pickerTarget = TimeBlockPickerTarget.DEFAULT_START },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("tb_settings_default_start_button"),
          ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = TimeBlockFormatters.formatMinuteOfDay(defaultStartMinute),
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Section 3: Day Planning Window
      Text(
        text = "Day planning window",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            listOf(
              Triple("Full 24h", 0, 1440),
              Triple("6 AM – 10 PM", 360, 1320),
              Triple("8 AM – 6 PM", 480, 1080),
              Triple("9 AM – 5 PM", 540, 1020),
            ).forEach { (label, startM, endM) ->
              FilterChip(
                selected = dayStartMinute == startM && dayEndMinute == endM,
                onClick = { onDayWindowChange(startM, endM) },
                label = { Text(label, maxLines = 1) },
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedButton(
              onClick = { pickerTarget = TimeBlockPickerTarget.DAY_START },
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("tb_settings_day_start_button"),
            ) {
              Text(
                text = "Start: ${TimeBlockFormatters.formatMinuteOfDay(dayStartMinute)}",
                maxLines = 1,
                softWrap = false,
              )
            }
            OutlinedButton(
              onClick = { pickerTarget = TimeBlockPickerTarget.DAY_END },
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("tb_settings_day_end_button"),
            ) {
              val endLabel = if (dayEndMinute >= 1440) {
                "End: 12:00 AM"
              } else {
                "End: ${TimeBlockFormatters.formatMinuteOfDay(dayEndMinute)}"
              }
              Text(
                text = endLabel,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      Button(
        onClick = onDismiss,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 16.dp)
          .heightIn(min = 50.dp)
          .testTag("tb_settings_done_button"),
      ) {
        Text("Done", maxLines = 1)
      }
    }
  }

  val activePicker = pickerTarget
  if (activePicker != null) {
    val (title, initialMinute) = when (activePicker) {
      TimeBlockPickerTarget.DEFAULT_START -> "Default start time" to defaultStartMinute
      TimeBlockPickerTarget.DAY_START -> "Day starts at" to dayStartMinute
      TimeBlockPickerTarget.DAY_END -> "Day ends at" to (if (dayEndMinute >= 1440) 0 else dayEndMinute)
    }
    val pickerState = rememberTimePickerState(
      initialHour = (initialMinute / 60).coerceIn(0, 23),
      initialMinute = (initialMinute % 60).coerceIn(0, 59),
    )
    AlertDialog(
      onDismissRequest = { pickerTarget = null },
      title = { Text(title) },
      text = {
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TimePicker(state = pickerState)
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            val pickedMinute = pickerState.hour * 60 + pickerState.minute
            when (activePicker) {
              TimeBlockPickerTarget.DEFAULT_START -> onDefaultStartMinuteChange(pickedMinute)
              TimeBlockPickerTarget.DAY_START -> {
                val safeStart = pickedMinute.coerceIn(0, 1380)
                val safeEnd = dayEndMinute.coerceAtLeast(safeStart + 60)
                onDayWindowChange(safeStart, safeEnd)
              }
              TimeBlockPickerTarget.DAY_END -> {
                val resolvedEnd = if (pickedMinute == 0) 1440 else pickedMinute
                val safeEnd = resolvedEnd.coerceIn(dayStartMinute + 60, 1440)
                onDayWindowChange(dayStartMinute, safeEnd)
              }
            }
            pickerTarget = null
          },
        ) {
          Text("Apply")
        }
      },
      dismissButton = {
        TextButton(onClick = { pickerTarget = null }) { Text("Cancel") }
      },
    )
  }
}
