package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AimCategoryGroup
import com.example.data.model.AimDashboardMetrics
import com.example.data.model.AimHorizon
import com.example.data.model.AimItem
import com.example.data.model.AimLinkedStats
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.data.model.AimsViewMode
import com.example.data.model.TimeBlockDuration
import com.example.data.model.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.AimProgressMetrics
import com.example.viewmodel.MilestoneProgressMetrics
import kotlin.math.roundToInt

@Composable
fun AimsScreen(
  aimsState: UiState<List<AimItem>>,
  filteredAims: List<AimItem>,
  groupedAims: List<AimCategoryGroup>,
  selectedAim: AimItem?,
  viewMode: AimsViewMode,
  selectedStatus: AimStatus?,
  selectedCategory: String?,
  selectedHorizon: AimHorizon?,
  maxHorizonYears: Int? = null,
  availableCategories: List<String>,
  searchQuery: String,
  linkedStatsByAimId: Map<String, AimLinkedStats>,
  aimProgressByAimId: Map<String, AimProgressMetrics> = emptyMap(),
  milestoneProgressById: Map<String, MilestoneProgressMetrics> = emptyMap(),
  metrics: AimDashboardMetrics,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean = false,
  onViewModeChange: (AimsViewMode) -> Unit,
  onToggleStatus: (AimStatus?) -> Unit,
  onToggleCategory: (String?) -> Unit,
  onToggleHorizon: (AimHorizon?) -> Unit,
  onMaxHorizonYearsChange: (Int?) -> Unit = {},
  onSearchQueryChange: (String) -> Unit,
  onClearFilters: () -> Unit,
  onSelectAim: (AimItem) -> Unit,
  onClearSelectedAim: () -> Unit,
  onEditAim: (AimItem) -> Unit,
  onUpdateAimStatus: (AimItem, AimStatus) -> Unit,
  onToggleMilestone: (AimItem, String) -> Unit,
  onAddMilestone: (AimItem, String) -> Unit,
  onDeleteMilestone: (AimItem, String) -> Unit,
  onMoveMilestone: (AimItem, Int, Int) -> Unit,
  onOpenMilestone: (AimItem, AimMilestoneItem) -> Unit = { _, _ -> },
  onOpenAimDetail: ((AimItem) -> Unit)? = null,
  onDeleteAim: (AimItem) -> Unit,
  onNewAimClick: () -> Unit,
  onViewLinkedTasks: (AimItem) -> Unit,
  onBuildExportJson: () -> String,
  onBuildExportMarkdown: () -> String,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  var searchExpanded by rememberSaveable { mutableStateOf(false) }
  var filtersExpanded by rememberSaveable { mutableStateOf(false) }
  var showExportMenu by remember { mutableStateOf(false) }

  val hasSecondaryFilter = selectedStatus != null || selectedCategory != null || selectedHorizon != null || maxHorizonYears != null
  val showSearchBar = searchExpanded || searchQuery.isNotBlank()
  val showFilters = filtersExpanded || selectedStatus != null || selectedCategory != null

  fun copyToClipboard(label: String, text: String, feedback: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    onShowMessage(feedback)
  }

  fun shareText(subject: String, text: String, mimeType: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_SUBJECT, subject)
      putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
      context.startActivity(Intent.createChooser(sendIntent, "Export Aims"))
    }.onFailure {
      copyToClipboard(subject, text, "Copied Aims export to clipboard")
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isExpandedListDetail = maxWidth >= 840.dp

    if (isExpandedListDetail && selectedAim != null) {
      BackHandler(onBack = onClearSelectedAim)
    }

    Row(modifier = Modifier.fillMaxSize()) {
      Column(
        modifier = Modifier
          .weight(if (isExpandedListDetail) 1.15f else 1f)
          .fillMaxHeight(),
      ) {
        // Header + Actions + View Mode Switcher
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Aims",
              style = MaterialTheme.typography.headlineLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Box {
                IconButton(
                  onClick = { showExportMenu = true },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("aims_export_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "Export aims",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                DropdownMenu(
                  expanded = showExportMenu,
                  onDismissRequest = { showExportMenu = false },
                ) {
                  DropdownMenuItem(
                    text = { Text("Share Markdown summary") },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    onClick = {
                      showExportMenu = false
                      val md = onBuildExportMarkdown()
                      copyToClipboard("Cadence Aims Markdown", md, "Ready to share Markdown")
                      shareText("Cadence Aims Summary", md, "text/markdown")
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Share JSON backup") },
                    leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                    onClick = {
                      showExportMenu = false
                      val json = onBuildExportJson()
                      copyToClipboard("Cadence Aims JSON", json, "Ready to share JSON")
                      shareText("Cadence Aims Backup", json, "application/json")
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Copy Markdown summary") },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                      showExportMenu = false
                      copyToClipboard(
                        "Cadence Aims Markdown",
                        onBuildExportMarkdown(),
                        "Copied Markdown summary to clipboard",
                      )
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Copy JSON backup") },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                      showExportMenu = false
                      copyToClipboard(
                        "Cadence Aims JSON",
                        onBuildExportJson(),
                        "Copied JSON backup to clipboard",
                      )
                    },
                  )
                }
              }

              IconButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (showSearchBar && searchQuery.isNotBlank()) {
                    onSearchQueryChange("")
                    searchExpanded = false
                  } else {
                    searchExpanded = !searchExpanded
                  }
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("aims_toggle_search_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Search,
                  contentDescription = "Toggle search",
                  tint = if (showSearchBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              IconButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  filtersExpanded = !filtersExpanded
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("aims_toggle_filters_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Tune,
                  contentDescription = "Toggle status, horizon, and category filters",
                  tint = if (showFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Spacer(modifier = Modifier.width(2.dp))
              SyncStatusPill(
                isOnline = isOnline,
                hasPendingWrites = hasPendingWrites,
                isGuest = isGuest,
              )
            }
          }

          AnimatedVisibility(visible = showSearchBar) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = onSearchQueryChange,
              placeholder = { Text("Search aims, milestones, or categories") },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
              trailingIcon = {
                IconButton(
                  onClick = {
                    onSearchQueryChange("")
                    searchExpanded = false
                  },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Outlined.Close, contentDescription = "Close search")
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .testTag("aim_search_input"),
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          // By Category vs All segmented toggle
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            AimsViewMode.entries.forEachIndexed { index, mode ->
              SegmentedButton(
                selected = viewMode == mode,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onViewModeChange(mode)
                },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = AimsViewMode.entries.size),
                modifier = Modifier.testTag("aims_view_mode_${mode.name.lowercase()}"),
              ) {
                Text(mode.label, maxLines = 1)
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Compact Overview Metrics Strip
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            AimOverviewStatPill(
              label = "Active",
              value = metrics.activeCount.toString(),
              highlighted = selectedStatus == AimStatus.ACTIVE,
              onClick = { onToggleStatus(AimStatus.ACTIVE) },
              modifier = Modifier.weight(1f),
            )
            AimOverviewStatPill(
              label = "Milestones",
              value = "${(metrics.averageMilestoneProgress * 100f).roundToInt().coerceIn(0, 100)}%",
              highlighted = false,
              onClick = {},
              modifier = Modifier.weight(1f),
            )
            AimOverviewStatPill(
              label = "Linked tasks",
              value = metrics.linkedActiveTasksCount.toString(),
              highlighted = false,
              onClick = {},
              modifier = Modifier.weight(1f),
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Horizon filter bar matching web configuration: All | 1 Month | 3 Months | 6 Months | 1 Year | Ongoing Vision
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            Text(
              text = "Horizon:",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilterChip(
              selected = selectedHorizon == null && maxHorizonYears == null,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (selectedHorizon != null) onToggleHorizon(selectedHorizon)
                onMaxHorizonYearsChange(null)
              },
              label = { Text("All", maxLines = 1) },
              modifier = Modifier.testTag("aim_horizon_filter_all"),
            )
            AimHorizon.entries.forEach { hz ->
              FilterChip(
                selected = selectedHorizon == hz,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleHorizon(hz)
                },
                label = { Text(hz.label, maxLines = 1) },
                modifier = Modifier.testTag("aim_horizon_filter_${hz.name.lowercase()}"),
              )
            }
          }

          AnimatedVisibility(
            visible = selectedHorizon == AimHorizon.LONG_TERM || maxHorizonYears != null,
          ) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .testTag("aim_filter_span_bar"),
            ) {
              Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = if (maxHorizonYears == null) {
                      "Multi-Year Span: All (2–200y & Vision)"
                    } else {
                      "Max Span: Up to $maxHorizonYears Years"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  if (maxHorizonYears != null) {
                    TextButton(
                      onClick = { onMaxHorizonYearsChange(null) },
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                      Text("All spans")
                    }
                  }
                }
                Slider(
                  value = (maxHorizonYears ?: AimItem.MAX_CUSTOM_YEARS).toFloat(),
                  onValueChange = { raw ->
                    onMaxHorizonYearsChange(raw.roundToInt().coerceIn(AimItem.MIN_CUSTOM_YEARS, AimItem.MAX_CUSTOM_YEARS))
                  },
                  valueRange = AimItem.MIN_CUSTOM_YEARS.toFloat()..AimItem.MAX_CUSTOM_YEARS.toFloat(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("aim_filter_span_slider"),
                )
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                ) {
                  FilterChip(
                    selected = maxHorizonYears == null,
                    onClick = { onMaxHorizonYearsChange(null) },
                    label = { Text("All", maxLines = 1) },
                  )
                  AimItem.MULTI_YEAR_PRESETS.forEach { preset ->
                    FilterChip(
                      selected = maxHorizonYears == preset,
                      onClick = {
                        onMaxHorizonYearsChange(if (maxHorizonYears == preset) null else preset)
                      },
                      label = { Text("≤ ${preset}y", maxLines = 1) },
                      modifier = Modifier.testTag("aim_filter_span_preset_$preset"),
                    )
                  }
                }
              }
            }
          }

          AnimatedVisibility(visible = showFilters) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
              ) {
                AimStatus.entries.forEach { st ->
                  FilterChip(
                    selected = selectedStatus == st,
                    onClick = { onToggleStatus(st) },
                    label = { Text(st.label, maxLines = 1) },
                    modifier = Modifier.testTag("aim_status_filter_${st.name.lowercase()}"),
                  )
                }
                availableCategories.forEach { cat ->
                  FilterChip(
                    selected = selectedCategory.equals(cat, ignoreCase = true),
                    onClick = { onToggleCategory(cat) },
                    label = { Text(cat, maxLines = 1) },
                    modifier = Modifier.testTag("aim_category_filter_${cat.lowercase()}"),
                  )
                }
                if (hasSecondaryFilter || searchQuery.isNotBlank()) {
                  TextButton(
                    onClick = {
                      onClearFilters()
                      filtersExpanded = false
                    },
                  ) {
                    Text("Reset")
                  }
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when (aimsState) {
          is UiState.Loading -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }

          is UiState.Error -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(24.dp),
            ) {
              Text(
                text = aimsState.message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }

          is UiState.Success -> {
            if (filteredAims.isEmpty()) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .verticalScroll(rememberScrollState()),
              ) {
                AimsEmptyState(
                  hasActiveFilters = hasSecondaryFilter || searchQuery.isNotBlank(),
                  onClearFilters = onClearFilters,
                  onNewAim = onNewAimClick,
                )
              }
            } else {
              LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .testTag("aims_lazy_column"),
              ) {
                if (viewMode == AimsViewMode.BY_CATEGORY) {
                  groupedAims.forEach { group ->
                    item(key = "cat_header_${group.category}", contentType = "category_header") {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                          .fillMaxWidth()
                          .padding(horizontal = 4.dp, vertical = 4.dp),
                      ) {
                        Text(
                          text = "${group.category} · ${group.aims.size}",
                          style = MaterialTheme.typography.titleMedium,
                          color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                          text = "${group.activeCount} active",
                          style = MaterialTheme.typography.labelMedium,
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                    items(
                      items = group.aims,
                      key = { it.id },
                      contentType = { "aim_card" },
                    ) { aim ->
                      EditorialAimCard(
                        aim = aim,
                        linkedStats = linkedStatsByAimId[aim.id] ?: AimLinkedStats(),
                        aimProgress = aimProgressByAimId[aim.id],
                        milestoneProgressById = milestoneProgressById,
                        isSelected = isExpandedListDetail && selectedAim?.id == aim.id,
                        onSingleTap = if (isExpandedListDetail) { { onSelectAim(aim) } } else null,
                        onEdit = { onEditAim(aim) },
                        onUpdateStatus = { nextStatus -> onUpdateAimStatus(aim, nextStatus) },
                        onToggleMilestone = { mId -> onToggleMilestone(aim, mId) },
                        onOpenMilestone = { m -> onOpenMilestone(aim, m) },
                        onAddMilestone = { title -> onAddMilestone(aim, title) },
                        onMoveMilestone = { from, to -> onMoveMilestone(aim, from, to) },
                        onOpenAimDetail = onOpenAimDetail?.let { open -> { open(aim) } },
                        onViewLinkedTasks = { onViewLinkedTasks(aim) },
                        onDelete = { onDeleteAim(aim) },
                        modifier = Modifier.animateItem(),
                      )
                    }
                  }
                } else {
                  items(
                    items = filteredAims,
                    key = { it.id },
                    contentType = { "aim_card" },
                  ) { aim ->
                    EditorialAimCard(
                      aim = aim,
                      linkedStats = linkedStatsByAimId[aim.id] ?: AimLinkedStats(),
                      aimProgress = aimProgressByAimId[aim.id],
                      milestoneProgressById = milestoneProgressById,
                      isSelected = isExpandedListDetail && selectedAim?.id == aim.id,
                      onSingleTap = if (isExpandedListDetail) { { onSelectAim(aim) } } else null,
                      onEdit = { onEditAim(aim) },
                      onUpdateStatus = { nextStatus -> onUpdateAimStatus(aim, nextStatus) },
                      onToggleMilestone = { mId -> onToggleMilestone(aim, mId) },
                      onOpenMilestone = { m -> onOpenMilestone(aim, m) },
                      onAddMilestone = { title -> onAddMilestone(aim, title) },
                      onMoveMilestone = { from, to -> onMoveMilestone(aim, from, to) },
                      onOpenAimDetail = onOpenAimDetail?.let { open -> { open(aim) } },
                      onViewLinkedTasks = { onViewLinkedTasks(aim) },
                      onDelete = { onDeleteAim(aim) },
                      modifier = Modifier.animateItem(),
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (isExpandedListDetail) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.large,
          modifier = Modifier
            .weight(0.85f)
            .fillMaxHeight()
            .padding(top = 14.dp, end = 20.dp, bottom = 20.dp),
        ) {
          if (selectedAim == null) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                  imageVector = Icons.Outlined.TrackChanges,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(36.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = "Select an aim to inspect",
                  style = MaterialTheme.typography.headlineSmall,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "Review milestones, target horizon, linked tasks, and time blocks.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            AimDetailPane(
              aim = selectedAim,
              linkedStats = linkedStatsByAimId[selectedAim.id] ?: AimLinkedStats(),
              aimProgress = aimProgressByAimId[selectedAim.id],
              milestoneProgressById = milestoneProgressById,
              onUpdateStatus = { next -> onUpdateAimStatus(selectedAim, next) },
              onToggleMilestone = { mId -> onToggleMilestone(selectedAim, mId) },
              onOpenMilestone = { m -> onOpenMilestone(selectedAim, m) },
              onAddMilestone = { title -> onAddMilestone(selectedAim, title) },
              onDeleteMilestone = { mId -> onDeleteMilestone(selectedAim, mId) },
              onMoveMilestone = { from, to -> onMoveMilestone(selectedAim, from, to) },
              onOpenAimDetail = onOpenAimDetail?.let { open -> { open(selectedAim) } },
              onViewLinkedTasks = { onViewLinkedTasks(selectedAim) },
              onEdit = { onEditAim(selectedAim) },
              onDelete = { onDeleteAim(selectedAim) },
              onClose = onClearSelectedAim,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AimOverviewStatPill(
  label: String,
  value: String,
  highlighted: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    color = if (highlighted) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLowest
    },
    border = BorderStroke(
      1.dp,
      if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    ),
    shape = RoundedCornerShape(12.dp),
    modifier = modifier.heightIn(min = 52.dp),
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
        color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorialAimCard(
  aim: AimItem,
  linkedStats: AimLinkedStats,
  aimProgress: AimProgressMetrics? = null,
  milestoneProgressById: Map<String, MilestoneProgressMetrics> = emptyMap(),
  isSelected: Boolean,
  onSingleTap: (() -> Unit)?,
  onEdit: () -> Unit,
  onUpdateStatus: (AimStatus) -> Unit,
  onToggleMilestone: (String) -> Unit,
  onOpenMilestone: (AimMilestoneItem) -> Unit = {},
  onAddMilestone: (String) -> Unit,
  onMoveMilestone: (Int, Int) -> Unit,
  onOpenAimDetail: (() -> Unit)? = null,
  onViewLinkedTasks: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  var milestonesExpanded by rememberSaveable(aim.id) {
    mutableStateOf(aim.hasMilestones && aim.isActive)
  }
  var reorderMode by rememberSaveable(aim.id) { mutableStateOf(false) }
  var inlineMilestoneDraft by remember(aim.id) { mutableStateOf("") }
  var showStatusMenu by remember { mutableStateOf(false) }

  val targetLabel = remember(aim.targetAtMillis) {
    aim.targetAtMillis?.let { formatAimTargetDate(it) }
  }
  val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
  val containerColor = if (aim.statusTier == AimStatus.COMPLETED || aim.statusTier == AimStatus.ARCHIVED) {
    MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerLowest
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .clickable {
        if (onSingleTap != null) {
          onSingleTap()
        } else {
          milestonesExpanded = !milestonesExpanded
        }
      }
      .testTag("aim_card_${aim.id}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box {
              AimStatusBadge(
                status = aim.statusTier,
                onClick = { showStatusMenu = true },
              )
              DropdownMenu(
                expanded = showStatusMenu,
                onDismissRequest = { showStatusMenu = false },
              ) {
                AimStatus.entries.forEach { st ->
                  DropdownMenuItem(
                    text = { Text(st.label) },
                    leadingIcon = {
                      Icon(
                        imageVector = statusIcon(st),
                        contentDescription = null,
                      )
                    },
                    onClick = {
                      showStatusMenu = false
                      onUpdateStatus(st)
                    },
                  )
                }
              }
            }

            AimHorizonBadge(
              horizon = aim.horizonTier,
              horizonYears = aim.customHorizonYears,
            )
            CategoryBadge(category = aim.category)
          }

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = aim.title,
            style = MaterialTheme.typography.titleMedium.copy(
              textDecoration = if (aim.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
            ),
            color = if (aim.isCompleted) {
              MaterialTheme.colorScheme.onSurfaceVariant
            } else {
              MaterialTheme.colorScheme.onBackground
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          if (aim.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = aim.description,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onEdit,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("aim_edit_${aim.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit ${aim.title}",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onDelete,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("aim_delete_${aim.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete ${aim.title}",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (aim.hasMilestones || (aimProgress != null && aimProgress.overallPercent > 0)) {
        val displayPercent = aimProgress?.overallPercent ?: aim.milestoneProgressPercent
        val displayFraction = (displayPercent.coerceIn(0, 100)) / 100f
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          LinearProgressIndicator(
            progress = { displayFraction },
            modifier = Modifier
              .weight(1f)
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
          )
          Text(
            text = if (aim.hasMilestones) {
              "${aim.completedMilestoneCount}/${aim.milestones.size} ($displayPercent%)"
            } else {
              "$displayPercent%"
            },
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (targetLabel != null) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 3.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.CalendarToday,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Target $targetLabel",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
            )
          }
        }

        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            milestonesExpanded = !milestonesExpanded
          },
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.testTag("aim_milestones_toggle_${aim.id}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Icon(Icons.Outlined.Checklist, contentDescription = null, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (aim.hasMilestones) {
                "${aim.completedMilestoneCount}/${aim.milestones.size} milestones"
              } else {
                "Milestones"
              },
              style = MaterialTheme.typography.labelSmall,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
              imageVector = if (milestonesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
          }
        }

        Surface(
          onClick = onViewLinkedTasks,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f),
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.testTag("aim_view_tasks_${aim.id}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (linkedStats.totalTasks > 0) {
                "${linkedStats.activeTasks} active · ${linkedStats.totalTasks} tasks"
              } else {
                "Filter tasks"
              },
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }

        if (onOpenAimDetail != null) {
          Surface(
            onClick = onOpenAimDetail,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.testTag("aim_open_detail_${aim.id}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Icon(Icons.Outlined.TrackChanges, contentDescription = null, modifier = Modifier.size(13.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Workspace",
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
        }

        if (linkedStats.blockCount > 0) {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Icon(Icons.Outlined.ViewDay, contentDescription = null, modifier = Modifier.size(13.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "${linkedStats.blockCount} blocks · ${TimeBlockDuration.formatMinutes(linkedStats.blockMinutes)}",
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
        }
      }

      AnimatedVisibility(visible = milestonesExpanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          Spacer(modifier = Modifier.height(6.dp))

          if (aim.milestones.size > 1) {
            Row(
              horizontalArrangement = Arrangement.End,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Surface(
                onClick = { reorderMode = !reorderMode },
                color = if (reorderMode) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                shape = RoundedCornerShape(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                  Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(13.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(if (reorderMode) "Done" else "Reorder", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }

          aim.milestones.forEachIndexed { idx, milestone ->
            val mProgress = milestoneProgressById[milestone.id]
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .testTag("aim_milestone_row_${milestone.id}"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(24.dp)
                  .clip(CircleShape)
                  .clickable(enabled = !reorderMode, role = Role.Checkbox) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMilestone(milestone.id)
                  }
                  .testTag("aim_milestone_toggle_${milestone.id}"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (milestone.completed) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .border(
                      1.6.dp,
                      if (milestone.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                      CircleShape,
                    ),
                ) {
                  if (milestone.completed) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Milestone reached",
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(11.dp),
                    )
                  }
                }
              }
              Column(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable(enabled = !reorderMode) { onOpenMilestone(milestone) }
                  .padding(vertical = 6.dp, horizontal = 4.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                      textDecoration = if (milestone.completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (milestone.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (mProgress != null) {
                    Text(
                      text = "${mProgress.progressPercent}%",
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
                val metaParts = buildList {
                  milestone.targetDateKey?.let { add(it) }
                  if (mProgress != null && (mProgress.totalTasks > 0 || mProgress.logCount > 0)) {
                    if (mProgress.totalTasks > 0) add("${mProgress.completedTasks}/${mProgress.totalTasks} tasks")
                    if (mProgress.logCount > 0) add("${mProgress.logCount} logs")
                  }
                }
                if (metaParts.isNotEmpty()) {
                  Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (milestone.notes.isNotBlank()) {
                  Text(
                    text = milestone.notes,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              if (reorderMode && aim.milestones.size > 1) {
                IconButton(
                  enabled = idx > 0,
                  onClick = { onMoveMilestone(idx, idx - 1) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                }
                IconButton(
                  enabled = idx < aim.milestones.lastIndex,
                  onClick = { onMoveMilestone(idx, idx + 1) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                }
              }
            }
          }

          if (aim.milestones.size < AimItem.MAX_MILESTONES) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Box(modifier = Modifier.weight(1f)) {
                if (inlineMilestoneDraft.isEmpty()) {
                  Text(
                    text = "Add milestone...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                  )
                }
                BasicTextField(
                  value = inlineMilestoneDraft,
                  onValueChange = {
                    if (it.length <= AimItem.MAX_MILESTONE_TITLE_LENGTH) inlineMilestoneDraft = it
                  },
                  singleLine = true,
                  textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground),
                  cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                  keyboardActions = KeyboardActions(
                    onDone = {
                      val clean = inlineMilestoneDraft.trim()
                      if (clean.isNotEmpty()) {
                        onAddMilestone(clean)
                        inlineMilestoneDraft = ""
                      }
                    },
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .testTag("aim_inline_milestone_input_${aim.id}"),
                )
              }
              if (inlineMilestoneDraft.isNotBlank()) {
                Text(
                  text = "Add",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                      val clean = inlineMilestoneDraft.trim()
                      if (clean.isNotEmpty()) {
                        onAddMilestone(clean)
                        inlineMilestoneDraft = ""
                      }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AimDetailPane(
  aim: AimItem,
  linkedStats: AimLinkedStats,
  aimProgress: AimProgressMetrics? = null,
  milestoneProgressById: Map<String, MilestoneProgressMetrics> = emptyMap(),
  onUpdateStatus: (AimStatus) -> Unit,
  onToggleMilestone: (String) -> Unit,
  onOpenMilestone: (AimMilestoneItem) -> Unit = {},
  onAddMilestone: (String) -> Unit,
  onDeleteMilestone: (String) -> Unit,
  onMoveMilestone: (Int, Int) -> Unit,
  onOpenAimDetail: (() -> Unit)? = null,
  onViewLinkedTasks: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onClose: () -> Unit,
) {
  var draftMilestone by remember(aim.id) { mutableStateOf("") }
  var reorderMode by rememberSaveable(aim.id) { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(24.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = "AIM DETAILS",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      IconButton(onClick = onClose, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Outlined.Close, contentDescription = "Close detail pane")
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = aim.title,
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(10.dp))

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
      AimStatusBadge(status = aim.statusTier, onClick = null)
      AimHorizonBadge(
        horizon = aim.horizonTier,
        horizonYears = aim.customHorizonYears,
      )
      CategoryBadge(category = aim.category)
    }

    if (aim.description.isNotBlank()) {
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = aim.description,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Status quick-switcher
    Text(
      text = "Status",
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
      AimStatus.entries.forEach { st ->
        FilterChip(
          selected = aim.statusTier == st,
          onClick = { onUpdateStatus(st) },
          label = { Text(st.label, maxLines = 1) },
        )
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(14.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = aim.targetAtMillis?.let { "Target date: ${formatAimTargetDate(it)}" }
              ?: "Target horizon: ${aim.horizonDisplayLabel()}",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${linkedStats.activeTasks} active · ${linkedStats.completedTasks} completed tasks · ${linkedStats.blockCount} blocks (${TimeBlockDuration.formatMinutes(linkedStats.blockMinutes)})",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(18.dp))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = "Milestones (${aim.completedMilestoneCount}/${aim.milestones.size})",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (aim.milestones.size > 1) {
        TextButton(onClick = { reorderMode = !reorderMode }) {
          Text(if (reorderMode) "Done" else "Reorder")
        }
      }
    }

    if (aim.hasMilestones || (aimProgress != null && aimProgress.overallPercent > 0)) {
      val pct = aimProgress?.overallPercent ?: aim.milestoneProgressPercent
      LinearProgressIndicator(
        progress = { (pct.coerceIn(0, 100)) / 100f },
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .clip(RoundedCornerShape(3.dp)),
      )
      Spacer(modifier = Modifier.height(8.dp))
    }

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        aim.milestones.forEachIndexed { idx, m ->
          val mProgress = milestoneProgressById[m.id]
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(40.dp)
                .clip(CircleShape)
                .clickable(role = Role.Checkbox) { onToggleMilestone(m.id) },
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(20.dp)
                  .clip(CircleShape)
                  .background(if (m.completed) MaterialTheme.colorScheme.primary else Color.Transparent)
                  .border(
                    1.75.dp,
                    if (m.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    CircleShape,
                  ),
              ) {
                if (m.completed) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Reached",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(12.dp),
                  )
                }
              }
            }
            Column(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onOpenMilestone(m) }
                .padding(vertical = 6.dp, horizontal = 4.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = m.title,
                  style = MaterialTheme.typography.bodyMedium.copy(
                    textDecoration = if (m.completed) TextDecoration.LineThrough else TextDecoration.None,
                  ),
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (mProgress != null) {
                  Text(
                    text = "${mProgress.progressPercent}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
              val detailMeta = buildList {
                m.targetDateKey?.let { add(it) }
                if (mProgress != null && mProgress.totalTasks > 0) add("${mProgress.completedTasks}/${mProgress.totalTasks} tasks")
                if (mProgress != null && mProgress.logCount > 0) add("${mProgress.logCount} logs")
              }
              if (detailMeta.isNotEmpty()) {
                Text(
                  text = detailMeta.joinToString(" · "),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (m.notes.isNotBlank()) {
                Text(
                  text = m.notes,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (reorderMode && aim.milestones.size > 1) {
              IconButton(enabled = idx > 0, onClick = { onMoveMilestone(idx, idx - 1) }) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
              }
              IconButton(enabled = idx < aim.milestones.lastIndex, onClick = { onMoveMilestone(idx, idx + 1) }) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
              }
            } else {
              IconButton(onClick = { onDeleteMilestone(m.id) }) {
                Icon(Icons.Outlined.Close, contentDescription = "Delete milestone", modifier = Modifier.size(16.dp))
              }
            }
          }
          if (idx < aim.milestones.lastIndex) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          }
        }

        if (aim.milestones.size < AimItem.MAX_MILESTONES) {
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = draftMilestone,
              onValueChange = { if (it.length <= AimItem.MAX_MILESTONE_TITLE_LENGTH) draftMilestone = it },
              placeholder = { Text("Add a milestone step...") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(
                onDone = {
                  val clean = draftMilestone.trim()
                  if (clean.isNotEmpty()) {
                    onAddMilestone(clean)
                    draftMilestone = ""
                  }
                },
              ),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.weight(1f),
            )
            FilledIconButton(
              onClick = {
                val clean = draftMilestone.trim()
                if (clean.isNotEmpty()) {
                  onAddMilestone(clean)
                  draftMilestone = ""
                }
              },
              enabled = draftMilestone.isNotBlank(),
              modifier = Modifier.size(48.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Add milestone")
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Button(
      onClick = onViewLinkedTasks,
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp),
    ) {
      Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text("View linked tasks (${linkedStats.totalTasks})", maxLines = 1)
      Spacer(modifier = Modifier.width(4.dp))
      Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
    }

    if (onOpenAimDetail != null) {
      Spacer(modifier = Modifier.height(8.dp))
      OutlinedButton(
        onClick = onOpenAimDetail,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("aim_detail_pane_open_workspace"),
      ) {
        Icon(Icons.Outlined.TrackChanges, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Open Aim Workspace", maxLines = 1)
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      OutlinedButton(
        onClick = onEdit,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp),
      ) {
        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Edit", maxLines = 1)
      }
      OutlinedButton(
        onClick = onDelete,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp),
      ) {
        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Delete", maxLines = 1)
      }
    }
  }
}

@Composable
fun AimStatusBadge(
  status: AimStatus,
  onClick: (() -> Unit)? = null,
) {
  val (bg, fg) = when (status) {
    AimStatus.ACTIVE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    AimStatus.PAUSED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    AimStatus.COMPLETED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    AimStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
  }
  val shape = RoundedCornerShape(8.dp)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .clip(shape)
      .background(bg, shape)
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .padding(horizontal = 8.dp, vertical = 3.dp),
  ) {
    Icon(
      imageVector = statusIcon(status),
      contentDescription = null,
      tint = fg,
      modifier = Modifier.size(12.dp),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = status.label,
      style = MaterialTheme.typography.labelMedium,
      color = fg,
      maxLines = 1,
    )
  }
}

@Composable
fun AimHorizonBadge(
  horizon: AimHorizon,
  horizonYears: Int? = null,
) {
  val label = if (horizon == AimHorizon.LONG_TERM && horizonYears != null &&
    horizonYears in AimItem.MIN_CUSTOM_YEARS..AimItem.MAX_CUSTOM_YEARS
  ) {
    "$horizonYears Years"
  } else {
    horizon.label
  }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
      .padding(horizontal = 8.dp, vertical = 3.dp),
  ) {
    Icon(
      imageVector = Icons.Outlined.TrackChanges,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.size(12.dp),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSecondaryContainer,
      maxLines = 1,
    )
  }
}

private fun statusIcon(status: AimStatus) = when (status) {
  AimStatus.ACTIVE -> Icons.Outlined.PlayCircle
  AimStatus.PAUSED -> Icons.Outlined.PauseCircle
  AimStatus.COMPLETED -> Icons.Outlined.CheckCircle
  AimStatus.ARCHIVED -> Icons.Outlined.Archive
}

@Composable
private fun AimsEmptyState(
  hasActiveFilters: Boolean,
  onClearFilters: () -> Unit,
  onNewAim: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 36.dp),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      shape = CircleShape,
      modifier = Modifier.size(64.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Outlined.TrackChanges,
          contentDescription = null,
          modifier = Modifier.size(30.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = if (hasActiveFilters) "No matching aims" else "Define your long-term aims",
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = if (hasActiveFilters) {
        "Try clearing your status, horizon, category, or search filters."
      } else {
        "Set goals by category and time horizon, add milestones, and connect daily tasks and time blocks."
      },
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Button(
      onClick = if (hasActiveFilters) onClearFilters else onNewAim,
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier
        .heightIn(min = 48.dp)
        .testTag("aims_empty_action_button"),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(if (hasActiveFilters) "Clear filters" else "New aim", maxLines = 1)
    }
  }
}
