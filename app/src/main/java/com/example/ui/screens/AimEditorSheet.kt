package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AimHorizon
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AimEditorSheet(
  editingAim: AimItem?,
  availableCategories: List<String>,
  onDismiss: () -> Unit,
  onSave: (
    title: String,
    description: String,
    category: String,
    horizon: AimHorizon,
    horizonYears: Int?,
    status: AimStatus,
    targetAtMillis: Long?,
    milestones: List<AimMilestoneItem>,
  ) -> Unit,
  onDelete: ((AimItem) -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val haptic = LocalHapticFeedback.current

  var title by remember(editingAim) { mutableStateOf(editingAim?.title.orEmpty()) }
  var description by remember(editingAim) { mutableStateOf(editingAim?.description.orEmpty()) }
  var category by remember(editingAim) {
    mutableStateOf(editingAim?.category ?: AimItem.DEFAULT_CATEGORIES.first())
  }
  var customCategoryDraft by remember { mutableStateOf("") }
  var showCustomCategoryField by remember { mutableStateOf(false) }

  var horizon by remember(editingAim) {
    mutableStateOf(editingAim?.horizonTier ?: AimHorizon.QUARTER)
  }
  var useCustomMultiYear by remember(editingAim) {
    mutableStateOf(editingAim?.horizonTier == AimHorizon.LONG_TERM && editingAim.customHorizonYears != null)
  }
  var customHorizonYears by remember(editingAim) {
    mutableIntStateOf(editingAim?.customHorizonYears ?: 5)
  }
  var customYearsInput by remember(editingAim) {
    mutableStateOf((editingAim?.customHorizonYears ?: 5).toString())
  }
  var status by remember(editingAim) {
    mutableStateOf(editingAim?.statusTier ?: AimStatus.ACTIVE)
  }
  var targetAtMillis by remember(editingAim) { mutableStateOf(editingAim?.targetAtMillis) }
  var milestones by remember(editingAim) { mutableStateOf(editingAim?.milestones.orEmpty()) }
  var milestoneDraft by remember(editingAim) { mutableStateOf("") }

  var showTargetDatePicker by remember { mutableStateOf(false) }
  var validationError by remember { mutableStateOf<String?>(null) }

  fun addMilestoneDraft() {
    val clean = milestoneDraft.trim().take(AimItem.MAX_MILESTONE_TITLE_LENGTH)
    if (clean.isEmpty() || milestones.size >= AimItem.MAX_MILESTONES) return
    milestones = milestones + AimMilestoneItem(
      id = UUID.randomUUID().toString().take(24),
      title = clean,
      completed = false,
    )
    milestoneDraft = ""
  }

  val categoryOptions = remember(availableCategories, category) {
    (availableCategories + category).filter { it.isNotBlank() }.distinct()
  }
  val targetDateLabel = remember(targetAtMillis) {
    targetAtMillis?.let { formatAimTargetDate(it) }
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
        Text(
          text = if (editingAim == null) "New aim" else "Edit aim",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.weight(1f),
        )
        if (editingAim != null && onDelete != null) {
          IconButton(
            onClick = {
              onDelete(editingAim)
              onDismiss()
            },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("aim_editor_delete_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete aim",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      OutlinedTextField(
        value = title,
        onValueChange = {
          if (it.length <= AimItem.MAX_TITLE_LENGTH) {
            title = it
            validationError = null
          }
        },
        label = { Text("Goal title") },
        placeholder = { Text("What long-term outcome are you aiming for?") },
        singleLine = true,
        isError = validationError != null,
        supportingText = {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(validationError ?: "Required")
            Text("${title.length}/${AimItem.MAX_TITLE_LENGTH}")
          }
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("aim_editor_title_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = description,
        onValueChange = {
          if (it.length <= AimItem.MAX_DESCRIPTION_LENGTH) description = it
        },
        label = { Text("Why it matters & outcome (optional)") },
        placeholder = { Text("Define success criteria, vision, or constraints") },
        minLines = 2,
        maxLines = 4,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("aim_editor_description_input"),
      )

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "Time horizon",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        AimHorizon.entries.forEach { tier ->
          val chipLabel = if (tier == AimHorizon.LONG_TERM) "Multi-Year / Vision" else tier.label
          FilterChip(
            selected = horizon == tier,
            onClick = {
              horizon = tier
              if (tier == AimHorizon.LONG_TERM && !useCustomMultiYear && editingAim?.customHorizonYears != null) {
                useCustomMultiYear = true
              }
            },
            label = { Text(chipLabel, maxLines = 1) },
            modifier = Modifier.testTag("aim_editor_horizon_${tier.name.lowercase()}"),
          )
        }
      }

      if (horizon == AimHorizon.LONG_TERM) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("aim_editor_multi_year_panel"),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              FilterChip(
                selected = useCustomMultiYear,
                onClick = { useCustomMultiYear = true },
                label = { Text("Custom years (2–200)") },
                modifier = Modifier.testTag("aim_editor_custom_years_toggle"),
              )
              FilterChip(
                selected = !useCustomMultiYear,
                onClick = { useCustomMultiYear = false },
                label = { Text("Ongoing Vision") },
                modifier = Modifier.testTag("aim_editor_ongoing_vision_toggle"),
              )
            }

            if (useCustomMultiYear) {
              Spacer(modifier = Modifier.height(10.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Span after 1 Year",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Text(
                    text = "$customHorizonYears Years",
                    style = MaterialTheme.typography.labelLarge.copy(
                      fontFamily = JetBrainsMonoFontFamily,
                      fontWeight = FontWeight.Bold,
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }

              Slider(
                value = customHorizonYears.toFloat(),
                onValueChange = { value ->
                  val rounded = value.roundToInt().coerceIn(AimItem.MIN_CUSTOM_YEARS, AimItem.MAX_CUSTOM_YEARS)
                  customHorizonYears = rounded
                  customYearsInput = rounded.toString()
                },
                valueRange = AimItem.MIN_CUSTOM_YEARS.toFloat()..AimItem.MAX_CUSTOM_YEARS.toFloat(),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("aim_editor_years_slider"),
              )

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                OutlinedTextField(
                  value = customYearsInput,
                  onValueChange = { raw ->
                    val digitsOnly = raw.filter { it.isDigit() }.take(3)
                    customYearsInput = digitsOnly
                    val parsed = digitsOnly.toIntOrNull()
                    if (parsed != null) {
                      customHorizonYears = parsed.coerceIn(AimItem.MIN_CUSTOM_YEARS, AimItem.MAX_CUSTOM_YEARS)
                    }
                  },
                  label = { Text("Years (${AimItem.MIN_CUSTOM_YEARS}–${AimItem.MAX_CUSTOM_YEARS})") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                  ),
                  keyboardActions = KeyboardActions(
                    onDone = {
                      val clamped = (customYearsInput.toIntOrNull() ?: customHorizonYears)
                        .coerceIn(AimItem.MIN_CUSTOM_YEARS, AimItem.MAX_CUSTOM_YEARS)
                      customHorizonYears = clamped
                      customYearsInput = clamped.toString()
                    },
                  ),
                  shape = MaterialTheme.shapes.medium,
                  modifier = Modifier
                    .width(156.dp)
                    .testTag("aim_editor_years_input"),
                )
                Text(
                  text = "Set any span up to 200 years",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f),
                )
              }

              Spacer(modifier = Modifier.height(8.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
              ) {
                AimItem.MULTI_YEAR_PRESETS.forEach { preset ->
                  FilterChip(
                    selected = customHorizonYears == preset,
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      customHorizonYears = preset
                      customYearsInput = preset.toString()
                    },
                    label = { Text("${preset}y", maxLines = 1) },
                    modifier = Modifier.testTag("aim_editor_year_preset_$preset"),
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = "Status",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        AimStatus.entries.forEach { candidate ->
          FilterChip(
            selected = status == candidate,
            onClick = { status = candidate },
            label = { Text(candidate.label, maxLines = 1) },
            modifier = Modifier.testTag("aim_editor_status_${candidate.name.lowercase()}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Category",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        TextButton(onClick = { showCustomCategoryField = !showCustomCategoryField }) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (showCustomCategoryField) "Close" else "Custom tag")
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        categoryOptions.forEach { cat ->
          FilterChip(
            selected = category.equals(cat, ignoreCase = true),
            onClick = { category = cat },
            label = { Text(cat) },
          )
        }
      }

      if (showCustomCategoryField) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedTextField(
            value = customCategoryDraft,
            onValueChange = { if (it.length <= AimItem.MAX_CATEGORY_LENGTH) customCategoryDraft = it },
            label = { Text("Custom category") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = {
              val trimmed = customCategoryDraft.trim()
              if (trimmed.isNotEmpty()) {
                category = trimmed
                customCategoryDraft = ""
                showCustomCategoryField = false
              }
            },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Apply", maxLines = 1)
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "Target date",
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
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
              imageVector = Icons.Outlined.CalendarToday,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = targetDateLabel?.let { "Target: $it" } ?: "No target date set",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          if (targetAtMillis != null) {
            IconButton(
              onClick = { targetAtMillis = null },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Outlined.Clear, contentDescription = "Clear target date")
            }
          }
          OutlinedButton(
            onClick = { showTargetDatePicker = true },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .heightIn(min = 44.dp)
              .testTag("aim_editor_target_date_button"),
          ) {
            Text(if (targetAtMillis == null) "Pick date" else "Change", maxLines = 1)
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Outlined.Checklist,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Milestones",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
        Text(
          text = if (milestones.isEmpty()) {
            "Up to ${AimItem.MAX_MILESTONES}"
          } else {
            "${milestones.count { it.completed }}/${milestones.size} reached"
          },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(8.dp))

      if (milestones.isNotEmpty()) {
        val doneCount = milestones.count { it.completed }
        val progress = (doneCount.toFloat() / milestones.size.toFloat()).coerceIn(0f, 1f)
        val pct = (progress * 100f).roundToInt().coerceIn(0, 100)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        ) {
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
              .weight(1f)
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
          )
          Text(
            text = "$pct%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(10.dp)) {
          if (milestones.isNotEmpty()) {
            milestones.forEachIndexed { index, milestone ->
              key(milestone.id) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .testTag("aim_editor_milestone_row_${milestone.id}"),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(40.dp)
                      .clip(CircleShape)
                      .clickable(role = Role.Checkbox) {
                        milestones = milestones.map { item ->
                          if (item.id == milestone.id) item.copy(completed = !item.completed) else item
                        }
                      }
                      .testTag("aim_editor_milestone_checkbox_${milestone.id}"),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (milestone.completed) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(
                          width = 1.75.dp,
                          color = if (milestone.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                          shape = CircleShape,
                        ),
                    ) {
                      if (milestone.completed) {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = "Milestone reached",
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(12.dp),
                        )
                      }
                    }
                  }

                  Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      textDecoration = if (milestone.completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (milestone.completed) {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                      MaterialTheme.colorScheme.onBackground
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )

                  if (milestones.size > 1) {
                    IconButton(
                      enabled = index > 0,
                      onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        milestones = AimItem.reorderMilestone(milestones, index, index - 1)
                      },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Move ${milestone.title} up",
                        modifier = Modifier.size(16.dp),
                      )
                    }
                    IconButton(
                      enabled = index < milestones.lastIndex,
                      onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        milestones = AimItem.reorderMilestone(milestones, index, index + 1)
                      },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = "Move ${milestone.title} down",
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }

                  IconButton(
                    onClick = { milestones = milestones.filterNot { it.id == milestone.id } },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Close,
                      contentDescription = "Remove milestone ${milestone.title}",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                if (index < milestones.lastIndex) {
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = milestoneDraft,
              onValueChange = { if (it.length <= AimItem.MAX_MILESTONE_TITLE_LENGTH) milestoneDraft = it },
              placeholder = { Text("Add a milestone step...") },
              singleLine = true,
              enabled = milestones.size < AimItem.MAX_MILESTONES,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { addMilestoneDraft() }),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .weight(1f)
                .testTag("aim_editor_milestone_input"),
            )
            FilledIconButton(
              onClick = { addMilestoneDraft() },
              enabled = milestoneDraft.isNotBlank() && milestones.size < AimItem.MAX_MILESTONES,
              colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier
                .size(48.dp)
                .testTag("aim_editor_milestone_add_button"),
            ) {
              Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add milestone")
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 16.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 50.dp),
          shape = MaterialTheme.shapes.medium,
        ) {
          Text("Cancel", maxLines = 1)
        }
        Button(
          onClick = {
            if (title.trim().isEmpty()) {
              validationError = "Please enter a goal title"
              return@Button
            }
            val pending = milestoneDraft.trim().take(AimItem.MAX_MILESTONE_TITLE_LENGTH)
            val finalMilestones = if (pending.isNotEmpty() && milestones.size < AimItem.MAX_MILESTONES) {
              milestones + AimMilestoneItem(
                id = UUID.randomUUID().toString().take(24),
                title = pending,
                completed = false,
              )
            } else {
              milestones
            }
            val resolvedHorizonYears = if (horizon == AimHorizon.LONG_TERM && useCustomMultiYear) {
              (customYearsInput.toIntOrNull() ?: customHorizonYears)
                .coerceIn(AimItem.MIN_CUSTOM_YEARS, AimItem.MAX_CUSTOM_YEARS)
            } else {
              null
            }
            onSave(
              title,
              description,
              category,
              horizon,
              resolvedHorizonYears,
              status,
              targetAtMillis,
              finalMilestones,
            )
          },
          modifier = Modifier
            .weight(1.4f)
            .heightIn(min = 50.dp)
            .testTag("aim_editor_save_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Text(if (editingAim == null) "Create aim" else "Save changes", maxLines = 1)
        }
      }
    }
  }

  if (showTargetDatePicker) {
    val initialUtcMillis = remember(targetAtMillis) {
      val localMillis = targetAtMillis ?: System.currentTimeMillis()
      val tz = TimeZone.getDefault()
      localMillis + tz.getOffset(localMillis)
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
    DatePickerDialog(
      onDismissRequest = { showTargetDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            val selectedUtc = datePickerState.selectedDateMillis
            if (selectedUtc != null) {
              val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = selectedUtc
              }
              val localCal = Calendar.getInstance().apply {
                set(
                  utcCal.get(Calendar.YEAR),
                  utcCal.get(Calendar.MONTH),
                  utcCal.get(Calendar.DAY_OF_MONTH),
                  18,
                  0,
                  0,
                )
                set(Calendar.MILLISECOND, 0)
              }
              targetAtMillis = localCal.timeInMillis
            }
            showTargetDatePicker = false
          },
        ) {
          Text("Apply")
        }
      },
      dismissButton = {
        TextButton(onClick = { showTargetDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }
}

private val AIM_DATE_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
}

fun formatAimTargetDate(millis: Long): String =
  (AIM_DATE_FORMAT.get() ?: SimpleDateFormat("MMM d, yyyy", Locale.getDefault())).format(Date(millis))
