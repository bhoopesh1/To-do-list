package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood
import com.example.data.model.JournalPrompts
import com.example.data.model.TimeBlockFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JournalEditorSheet(
  editingEntry: JournalEntryItem?,
  initialDayKey: String,
  initialPrompt: String?,
  availableAims: List<AimItem> = emptyList(),
  initialAimId: String? = null,
  initialMilestoneId: String? = null,
  initialProgressPercent: Int? = null,
  onDismiss: () -> Unit,
  onSave: (
    dayKey: String,
    title: String,
    content: String,
    mood: JournalMood,
    energyLevel: Int,
    gratitude: String,
    promptQuestion: String,
    promptAnswer: String,
    tags: List<String>,
    pinned: Boolean,
    aimId: String?,
    milestoneId: String?,
    progressPercent: Int?,
  ) -> Unit,
  onDelete: ((JournalEntryItem) -> Unit)? = null,
) {
  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val haptic = LocalHapticFeedback.current

  var dayKey by remember(editingEntry?.id, initialDayKey) {
    mutableStateOf(editingEntry?.dayKey?.takeIf { it.isNotBlank() } ?: initialDayKey.ifBlank { todayKey })
  }
  var title by remember(editingEntry?.id) { mutableStateOf(editingEntry?.title.orEmpty()) }
  var content by remember(editingEntry?.id) { mutableStateOf(editingEntry?.content.orEmpty()) }
  var selectedMood by remember(editingEntry?.id) {
    mutableStateOf(editingEntry?.moodTier ?: JournalMood.CALM)
  }
  var energyLevel by remember(editingEntry?.id) {
    mutableIntStateOf((editingEntry?.energyLevel ?: 3).coerceIn(1, 5))
  }
  var gratitude by remember(editingEntry?.id) { mutableStateOf(editingEntry?.gratitude.orEmpty()) }
  var promptOffset by remember { mutableIntStateOf(0) }
  var promptQuestion by remember(editingEntry?.id, initialPrompt) {
    mutableStateOf(
      editingEntry?.promptQuestion?.takeIf { it.isNotBlank() }
        ?: initialPrompt?.takeIf { it.isNotBlank() }
        ?: JournalPrompts.promptForDay(dayKey, 0)
    )
  }
  var promptAnswer by remember(editingEntry?.id) { mutableStateOf(editingEntry?.promptAnswer.orEmpty()) }
  var selectedTags by remember(editingEntry?.id) { mutableStateOf(editingEntry?.tags.orEmpty()) }
  var customTagInput by remember { mutableStateOf("") }
  var pinned by remember(editingEntry?.id) { mutableStateOf(editingEntry?.pinned ?: false) }
  var selectedAimId by remember(editingEntry?.id, initialAimId) {
    mutableStateOf(editingEntry?.aimId ?: initialAimId)
  }
  var selectedMilestoneId by remember(editingEntry?.id, initialMilestoneId) {
    mutableStateOf(
      if ((editingEntry?.aimId ?: initialAimId) != null) {
        editingEntry?.milestoneId ?: initialMilestoneId
      } else {
        null
      },
    )
  }
  var includeProgress by remember(editingEntry?.id, initialProgressPercent) {
    mutableStateOf((editingEntry?.progressPercent ?: initialProgressPercent) != null)
  }
  var progressSlider by remember(editingEntry?.id, initialProgressPercent) {
    mutableFloatStateOf((editingEntry?.progressPercent ?: initialProgressPercent ?: 0).toFloat())
  }

  val titleError = title.trim().isEmpty()
  val wordCount = remember(title, content, gratitude, promptAnswer) {
    JournalEntryItem.countWords(title) +
      JournalEntryItem.countWords(content) +
      JournalEntryItem.countWords(gratitude) +
      JournalEntryItem.countWords(promptAnswer)
  }

  fun addCustomTag() {
    val clean = customTagInput.trim().removePrefix("#").take(JournalEntryItem.MAX_TAG_LENGTH)
    if (clean.isNotEmpty() && selectedTags.size < JournalEntryItem.MAX_TAGS && clean !in selectedTags) {
      selectedTags = selectedTags + clean
    }
    customTagInput = ""
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)
        .padding(bottom = 28.dp),
    ) {
      // Sheet Header + Pin toggle
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = if (editingEntry == null) "New journal entry" else "Edit reflection",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              pinned = !pinned
            },
            modifier = Modifier.testTag("journal_editor_pin_toggle"),
          ) {
            Icon(
              imageVector = if (pinned) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
              contentDescription = if (pinned) "Unpin entry" else "Pin entry",
              tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (editingEntry != null && onDelete != null) {
            IconButton(
              onClick = {
                onDelete(editingEntry)
                onDismiss()
              },
              modifier = Modifier.testTag("journal_editor_delete_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete entry",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }

      // Day Selector Row
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          IconButton(onClick = { dayKey = TimeBlockFormatters.shiftDayKey(dayKey, -1) }) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
          }
          Text(
            text = TimeBlockFormatters.formatDayTitle(dayKey, todayKey),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (dayKey != todayKey) {
              TextButton(onClick = { dayKey = todayKey }) {
                Text("Today")
              }
            }
            IconButton(onClick = { dayKey = TimeBlockFormatters.shiftDayKey(dayKey, 1) }) {
              Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
            }
          }
        }
      }

      // Mood Check-in
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "How are you feeling?",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          JournalMood.entries.forEach { mood ->
            val selected = selectedMood == mood
            val (bg, fg) = moodColors(mood)
            FilterChip(
              selected = selected,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedMood = mood
              },
              label = { Text(mood.label) },
              leadingIcon = {
                Icon(
                  imageVector = moodIcon(mood),
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = bg,
                selectedLabelColor = fg,
                selectedLeadingIconColor = fg,
              ),
              modifier = Modifier.testTag("journal_mood_${mood.name.lowercase()}"),
            )
          }
        }
        Text(
          text = selectedMood.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Energy Level (1..5)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Energy level",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "$energyLevel / 5",
            style = MaterialTheme.typography.labelMedium.copy(
              fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
            ),
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          for (lvl in 1..5) {
            val active = lvl <= energyLevel
            val bg by animateColorAsState(
              targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              animationSpec = tween(140),
              label = "energyBg",
            )
            val border by animateColorAsState(
              targetValue = if (lvl == energyLevel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
              animationSpec = tween(140),
              label = "energyBorder",
            )
            Surface(
              color = bg,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, border),
              modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  energyLevel = lvl
                }
                .testTag("journal_energy_$lvl"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = lvl.toString(),
                  style = MaterialTheme.typography.titleSmall,
                  color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Headline + 1-tap starter chips
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { if (it.length <= JournalEntryItem.MAX_TITLE_LENGTH) title = it },
          label = { Text("Headline *") },
          placeholder = { Text("Give today a short title...") },
          singleLine = true,
          supportingText = { Text("${title.length}/${JournalEntryItem.MAX_TITLE_LENGTH}") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("journal_title_input"),
        )
        if (title.isBlank()) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            listOf(
              "Evening reflection",
              "Morning intention",
              "Quiet progress",
              "Daily wins",
            ).forEach { suggestion ->
              SuggestionChip(
                onClick = { title = suggestion },
                label = { Text(suggestion) },
              )
            }
          }
        }
      }

      // Guided Reflection Prompt Section
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(14.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Guided prompt",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            TextButton(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                promptOffset++
                promptQuestion = JournalPrompts.promptForDay(dayKey, promptOffset)
              },
            ) {
              Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Swap")
            }
          }

          Text(
            text = promptQuestion,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )

          OutlinedTextField(
            value = promptAnswer,
            onValueChange = { if (it.length <= JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH) promptAnswer = it },
            placeholder = { Text("Write a few honest lines...") },
            minLines = 2,
            maxLines = 5,
            supportingText = {
              Text("${promptAnswer.length}/${JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH}")
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("journal_prompt_answer_input"),
          )
        }
      }

      // Gratitude Highlights
      OutlinedTextField(
        value = gratitude,
        onValueChange = { if (it.length <= JournalEntryItem.MAX_GRATITUDE_LENGTH) gratitude = it },
        label = { Text("Gratitude & good moments") },
        leadingIcon = { Icon(Icons.Outlined.FavoriteBorder, contentDescription = null) },
        placeholder = { Text("1–3 things you're thankful for today...") },
        minLines = 2,
        maxLines = 4,
        supportingText = { Text("${gratitude.length}/${JournalEntryItem.MAX_GRATITUDE_LENGTH}") },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("journal_gratitude_input"),
      )

      // Free-form Daily Entry
      OutlinedTextField(
        value = content,
        onValueChange = { if (it.length <= JournalEntryItem.MAX_CONTENT_LENGTH) content = it },
        label = { Text("Free-form reflection") },
        placeholder = { Text("Unpack your thoughts, lessons, or moments from today...") },
        minLines = 4,
        maxLines = 10,
        supportingText = {
          Text("$wordCount words · ${content.length}/${JournalEntryItem.MAX_CONTENT_LENGTH}")
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("journal_content_input"),
      )

      // Topic Tags
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Tags (${selectedTags.size}/${JournalEntryItem.MAX_TAGS})",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val allTags = (JournalEntryItem.DEFAULT_TAGS + selectedTags).distinct()
          allTags.forEach { tag ->
            val selected = tag in selectedTags
            FilterChip(
              selected = selected,
              onClick = {
                selectedTags = if (selected) {
                  selectedTags - tag
                } else if (selectedTags.size < JournalEntryItem.MAX_TAGS) {
                  selectedTags + tag
                } else {
                  selectedTags
                }
              },
              label = { Text("#$tag") },
            )
          }
        }

        if (selectedTags.size < JournalEntryItem.MAX_TAGS) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = customTagInput,
              onValueChange = { if (it.length <= JournalEntryItem.MAX_TAG_LENGTH) customTagInput = it },
              placeholder = { Text("Add custom tag...") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { addCustomTag() }),
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(
              onClick = { addCustomTag() },
              enabled = customTagInput.trim().isNotEmpty(),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Add")
            }
          }
        }
      }

      // Optional Aim / Milestone Link & Progress %
      if (availableAims.isNotEmpty()) {
        val selectedAim = remember(availableAims, selectedAimId) {
          availableAims.firstOrNull { it.id == selectedAimId }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Link to Aim / Milestone (optional)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            FilterChip(
              selected = selectedAimId.isNullOrBlank(),
              onClick = {
                selectedAimId = null
                selectedMilestoneId = null
              },
              label = { Text("None", maxLines = 1) },
            )
            availableAims.forEach { aim ->
              FilterChip(
                selected = selectedAimId == aim.id,
                onClick = {
                  val next = if (selectedAimId == aim.id) null else aim.id
                  selectedAimId = next
                  if (next == null || aim.milestones.none { it.id == selectedMilestoneId }) {
                    selectedMilestoneId = null
                  }
                },
                leadingIcon = {
                  Icon(Icons.Outlined.TrackChanges, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(aim.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              )
            }
          }
          if (selectedAim != null && selectedAim.milestones.isNotEmpty()) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            ) {
              FilterChip(
                selected = selectedMilestoneId.isNullOrBlank(),
                onClick = { selectedMilestoneId = null },
                label = { Text("Aim only", maxLines = 1) },
              )
              selectedAim.milestones.forEach { ms ->
                FilterChip(
                  selected = selectedMilestoneId == ms.id,
                  onClick = {
                    selectedMilestoneId = if (selectedMilestoneId == ms.id) null else ms.id
                  },
                  leadingIcon = {
                    Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(15.dp))
                  },
                  label = { Text(ms.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
              }
            }
          }
          if (!selectedMilestoneId.isNullOrBlank()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = if (includeProgress) "Milestone progress: ${progressSlider.roundToInt()}%" else "Log progress %",
                style = MaterialTheme.typography.labelLarge,
              )
              Switch(
                checked = includeProgress,
                onCheckedChange = { includeProgress = it },
                modifier = Modifier.testTag("journal_editor_progress_switch"),
              )
            }
            if (includeProgress) {
              Slider(
                value = progressSlider,
                onValueChange = { progressSlider = it },
                valueRange = 0f..100f,
                modifier = Modifier.testTag("journal_editor_progress_slider"),
              )
            }
          }
        }
      }

      // Action Buttons
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
        ) {
          Text("Cancel")
        }
        Button(
          onClick = {
            if (!titleError) {
              onSave(
                dayKey,
                title,
                content,
                selectedMood,
                energyLevel,
                gratitude,
                if (promptAnswer.isNotBlank()) promptQuestion else "",
                promptAnswer,
                selectedTags,
                pinned,
                selectedAimId,
                if (selectedAimId.isNullOrBlank()) null else selectedMilestoneId,
                if (!selectedMilestoneId.isNullOrBlank() && includeProgress) {
                  progressSlider.roundToInt().coerceIn(0, 100)
                } else {
                  null
                },
              )
            }
          },
          enabled = !titleError,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("journal_save_button"),
        ) {
          Text(if (editingEntry == null) "Save entry" else "Update")
        }
      }
    }
  }
}
