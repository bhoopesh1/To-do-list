package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodSelector(
  selectedMood: JournalMood,
  customMood: String,
  savedCustomMoods: List<String>,
  onSelectMood: (JournalMood) -> Unit,
  onCustomMoodChange: (String) -> Unit,
  onPickSavedCustomMood: (String) -> Unit,
  onSaveCustomMood: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      JournalMood.entries.forEach { mood ->
        val selected = selectedMood == mood
        FilterChip(
          selected = selected,
          onClick = { onSelectMood(mood) },
          label = { Text(mood.label, style = MaterialTheme.typography.labelMedium) },
          leadingIcon = if (selected) {
            {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
          } else null,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("mood_chip_${mood.name.lowercase()}"),
        )
      }
    }

    if (selectedMood == JournalMood.OTHER) {
      val trimmed = customMood.trim()
      val canQuickSave = trimmed.isNotEmpty() &&
        savedCustomMoods.none { it.equals(trimmed, ignoreCase = true) }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = customMood,
          onValueChange = { raw ->
            onCustomMoodChange(raw.take(JournalEntryItem.MAX_CUSTOM_MOOD_LENGTH))
          },
          label = { Text("Custom mood") },
          placeholder = { Text("e.g., Focused, Grateful, Anxious") },
          singleLine = true,
          supportingText = {
            Text("${customMood.length}/${JournalEntryItem.MAX_CUSTOM_MOOD_LENGTH}")
          },
          modifier = Modifier
            .weight(1f)
            .testTag("custom_mood_input"),
        )
      }

      if (canQuickSave) {
        AssistChip(
          onClick = { onSaveCustomMood(trimmed) },
          label = {
            Text(
              "Save \"$trimmed\" to presets",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("save_custom_mood_preset_button"),
        )
      }

      if (savedCustomMoods.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Saved custom moods",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            savedCustomMoods.forEach { preset ->
              val isPicked = customMood.trim().equals(preset, ignoreCase = true)
              FilterChip(
                selected = isPicked,
                onClick = { onPickSavedCustomMood(preset) },
                label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("saved_custom_mood_${preset.lowercase().replace(" ", "_")}"),
              )
            }
          }
        }
      }
    }
  }
}
