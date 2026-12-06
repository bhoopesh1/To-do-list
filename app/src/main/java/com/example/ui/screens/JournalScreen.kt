package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.Battery3Bar
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMetrics
import com.example.data.model.JournalMood
import com.example.data.model.JournalPrompts
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.UiState
import com.example.ui.components.SyncStatusPill

@Composable
fun moodIcon(mood: JournalMood): ImageVector = when (mood) {
  JournalMood.RADIANT -> Icons.Outlined.WbSunny
  JournalMood.GOOD -> Icons.Outlined.SentimentSatisfied
  JournalMood.CALM -> Icons.Outlined.Spa
  JournalMood.REFLECTIVE -> Icons.Outlined.SelfImprovement
  JournalMood.TIRED -> Icons.Outlined.Bedtime
  JournalMood.STRESSED -> Icons.Outlined.Bolt
}

@Composable
fun moodColors(mood: JournalMood): Pair<Color, Color> = when (mood) {
  JournalMood.RADIANT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
  JournalMood.GOOD -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
  JournalMood.CALM -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
  JournalMood.REFLECTIVE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
  JournalMood.TIRED -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
  JournalMood.STRESSED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
}

@Composable
fun JournalScreen(
  entriesState: UiState<List<JournalEntryItem>>,
  filteredEntries: List<JournalEntryItem>,
  selectedEntry: JournalEntryItem?,
  metrics: JournalMetrics,
  selectedMoodFilter: JournalMood?,
  pinnedOnly: Boolean,
  searchQuery: String,
  isOnline: Boolean,
  hasPendingWrites: Boolean,
  isGuest: Boolean,
  onToggleMoodFilter: (JournalMood) -> Unit,
  onTogglePinnedOnly: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onClearFilters: () -> Unit,
  onSelectEntry: (JournalEntryItem) -> Unit,
  onClearSelectedEntry: () -> Unit,
  onTogglePinned: (JournalEntryItem) -> Unit,
  onEditEntry: (JournalEntryItem) -> Unit,
  onDeleteEntry: (JournalEntryItem) -> Unit,
  onNewEntry: (String?, String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val todayKey = remember { TimeBlockFormatters.dayKeyForMillis() }
  var promptOffset by rememberSaveable { mutableIntStateOf(0) }
  val activePrompt = remember(todayKey, promptOffset) {
    JournalPrompts.promptForDay(todayKey, promptOffset)
  }
  val haptic = LocalHapticFeedback.current
  var compactReadingEntry by remember { mutableStateOf<JournalEntryItem?>(null) }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 840.dp

    Row(modifier = Modifier.fillMaxSize()) {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
          .weight(if (isExpanded) 0.56f else 1f)
          .fillMaxHeight()
          .testTag("journal_list"),
      ) {
        // Editorial Header
        item(key = "journal_header", contentType = "header") {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "DAILY JOURNAL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Reflections",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }

            SyncStatusPill(
              isOnline = isOnline,
              hasPendingWrites = hasPendingWrites,
              isGuest = isGuest,
            )
          }
        }

        // Streak & Writing Insights Hero Card
        item(key = "journal_insights", contentType = "insights") {
          JournalInsightsCard(
            metrics = metrics,
            onWriteToday = { onNewEntry(todayKey, activePrompt) },
          )
        }

        // Guided Daily Prompt Card
        item(key = "daily_prompt", contentType = "prompt_card") {
          DailyPromptCard(
            prompt = activePrompt,
            onCyclePrompt = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              promptOffset++
            },
            onReflectWithPrompt = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onNewEntry(todayKey, activePrompt)
            },
          )
        }

        // Search Bar
        item(key = "journal_search", contentType = "search") {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            placeholder = { Text("Search reflections, gratitude, or tags...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                }
              }
            },
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("journal_search_input"),
          )
        }

        // Mood + Pinned Filter Strip
        item(key = "journal_filters", contentType = "filters") {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          ) {
            FilterChip(
              selected = pinnedOnly,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTogglePinnedOnly()
              },
              label = {
                Text(
                  if (metrics.pinnedCount > 0) "Pinned (${metrics.pinnedCount})" else "Pinned",
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = if (pinnedOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              modifier = Modifier.testTag("journal_filter_pinned"),
            )

            JournalMood.entries.forEach { mood ->
              val selected = selectedMoodFilter == mood
              val count = metrics.moodCounts[mood] ?: 0
              val (containerTint, contentTint) = moodColors(mood)
              FilterChip(
                selected = selected,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleMoodFilter(mood)
                },
                label = {
                  Text(if (count > 0) "${mood.label} ($count)" else mood.label)
                },
                leadingIcon = {
                  Icon(
                    imageVector = moodIcon(mood),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = containerTint,
                  selectedLabelColor = contentTint,
                  selectedLeadingIconColor = contentTint,
                ),
                modifier = Modifier.testTag("journal_filter_${mood.name.lowercase()}"),
              )
            }
          }
        }

        // Content List
        when (entriesState) {
          is UiState.Loading -> {
            item(key = "journal_loading") {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(180.dp),
              ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
              }
            }
          }

          is UiState.Error -> {
            item(key = "journal_error") {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(18.dp)) {
                  Text("Journal sync issue", style = MaterialTheme.typography.titleMedium)
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(entriesState.message, style = MaterialTheme.typography.bodyMedium)
                }
              }
            }
          }

          is UiState.Success -> {
            if (entriesState.data.isEmpty()) {
              item(key = "journal_empty") {
                JournalEmptyCard(
                  onStartWriting = { onNewEntry(todayKey, activePrompt) },
                )
              }
            } else if (filteredEntries.isEmpty()) {
              item(key = "journal_no_matches") {
                Surface(
                  color = MaterialTheme.colorScheme.surfaceContainerLowest,
                  shape = MaterialTheme.shapes.large,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp),
                  ) {
                    Text(
                      text = "No matching entries",
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                      text = "Try clearing your mood filter or search query.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = onClearFilters) {
                      Text("Reset filters")
                    }
                  }
                }
              }
            } else {
              items(
                items = filteredEntries,
                key = { it.id },
                contentType = { "journal_card" },
              ) { entry ->
                JournalEntryCard(
                  entry = entry,
                  todayKey = todayKey,
                  isSelected = isExpanded && selectedEntry?.id == entry.id,
                  onClick = {
                    if (isExpanded) {
                      onSelectEntry(entry)
                    } else {
                      compactReadingEntry = entry
                    }
                  },
                  onTogglePinned = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePinned(entry)
                  },
                  onEdit = { onEditEntry(entry) },
                  onDelete = { onDeleteEntry(entry) },
                  modifier = Modifier.animateItem(),
                )
              }
            }
          }
        }

        item(key = "journal_bottom_spacer") {
          Spacer(modifier = Modifier.height(80.dp))
        }
      }

      if (isExpanded) {
        VerticalJournalDetailPane(
          entry = selectedEntry,
          todayKey = todayKey,
          onTogglePinned = { entry -> onTogglePinned(entry) },
          onEdit = { entry -> onEditEntry(entry) },
          onDelete = { entry ->
            onClearSelectedEntry()
            onDeleteEntry(entry)
          },
          onNewEntry = { onNewEntry(todayKey, activePrompt) },
          modifier = Modifier
            .weight(0.44f)
            .fillMaxHeight()
            .padding(top = 16.dp, end = 20.dp, bottom = 16.dp),
        )
      }
    }
  }

  val readerEntry = compactReadingEntry
  if (readerEntry != null) {
    JournalReaderSheet(
      entry = readerEntry,
      todayKey = todayKey,
      onDismiss = { compactReadingEntry = null },
      onTogglePinned = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onTogglePinned(readerEntry)
        compactReadingEntry = readerEntry.copy(pinned = !readerEntry.pinned)
      },
      onEdit = {
        compactReadingEntry = null
        onEditEntry(readerEntry)
      },
      onDelete = {
        compactReadingEntry = null
        onDeleteEntry(readerEntry)
      },
    )
  }
}

@Composable
private fun JournalInsightsCard(
  metrics: JournalMetrics,
  onWriteToday: () -> Unit,
) {
  val animatedStreak by animateIntAsState(
    targetValue = metrics.currentStreak,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "streakCount",
  )
  val animatedTotal by animateIntAsState(
    targetValue = metrics.totalEntries,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "entryCount",
  )

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            color = if (metrics.currentStreak > 0) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = if (metrics.currentStreak > 0) {
              MaterialTheme.colorScheme.onPrimaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            shape = CircleShape,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = if (animatedStreak == 1) "1 day streak" else "$animatedStreak day streak",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = if (metrics.hasTodayEntry) {
                "Today's reflection is logged"
              } else {
                "Log an entry today to keep your rhythm"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (!metrics.hasTodayEntry) {
          Button(
            onClick = onWriteToday,
            shape = MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.testTag("journal_write_today_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Write")
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
      Spacer(modifier = Modifier.height(12.dp))

      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        InsightStat(label = "Entries", value = animatedTotal.toString())
        InsightStat(label = "This week", value = metrics.entriesThisWeek.toString())
        InsightStat(label = "Best streak", value = "${metrics.longestStreak}d")
        InsightStat(
          label = "Avg energy",
          value = if (metrics.totalEntries == 0) "—" else String.format(java.util.Locale.getDefault(), "%.1f/5", metrics.averageEnergy),
        )
      }
    }
  }
}

@Composable
private fun InsightStat(label: String, value: String) {
  Column {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(
        fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
      ),
      color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun DailyPromptCard(
  prompt: String,
  onCyclePrompt: () -> Unit,
  onReflectWithPrompt: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    contentColor = MaterialTheme.colorScheme.onBackground,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "PROMPT OF THE DAY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(
          onClick = onCyclePrompt,
          modifier = Modifier
            .size(36.dp)
            .testTag("cycle_journal_prompt_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = "New prompt",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = prompt,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Row(
        horizontalArrangement = Arrangement.End,
        modifier = Modifier.fillMaxWidth(),
      ) {
        TextButton(
          onClick = onReflectWithPrompt,
          modifier = Modifier.testTag("reflect_on_prompt_button"),
        ) {
          Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Answer prompt")
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalEntryCard(
  entry: JournalEntryItem,
  todayKey: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  onTogglePinned: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mood = entry.moodTier
  val (moodBg, moodFg) = moodColors(mood)
  val borderColor by animateColorAsState(
    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    animationSpec = tween(150),
    label = "journalCardBorder",
  )

  Card(
    onClick = onClick,
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("journal_card_${entry.id}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = TimeBlockFormatters.formatDayTitle(entry.dayKey, todayKey),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          MoodBadge(mood = mood, background = moodBg, foreground = moodFg)
          EnergyDots(level = entry.energyLevel)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onTogglePinned,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("journal_pin_${entry.id}"),
          ) {
            Icon(
              imageVector = if (entry.pinned) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
              contentDescription = if (entry.pinned) "Unpin entry" else "Pin entry",
              tint = if (entry.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = onEdit,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("journal_edit_${entry.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit entry",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = entry.title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      if (entry.content.isNotBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = entry.content,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      } else if (entry.promptAnswer.isNotBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = entry.promptAnswer,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (entry.gratitude.isNotBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.FavoriteBorder,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = entry.gratitude,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          entry.tags.forEach { tag ->
            Text(
              text = "#$tag",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier
                .background(
                  MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                  RoundedCornerShape(6.dp),
                )
                .padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "${entry.wordCount} w",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          IconButton(
            onClick = onDelete,
            modifier = Modifier
              .size(36.dp)
              .testTag("journal_delete_${entry.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete entry",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(17.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MoodBadge(
  mood: JournalMood,
  background: Color,
  foreground: Color,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .background(background, RoundedCornerShape(8.dp))
      .padding(horizontal = 8.dp, vertical = 3.dp),
  ) {
    Icon(
      imageVector = moodIcon(mood),
      contentDescription = null,
      tint = foreground,
      modifier = Modifier.size(12.dp),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = mood.label,
      style = MaterialTheme.typography.labelSmall,
      color = foreground,
    )
  }
}

@Composable
private fun EnergyDots(level: Int) {
  val activeColor = MaterialTheme.colorScheme.primary
  val idleColor = MaterialTheme.colorScheme.outlineVariant
  Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    for (i in 1..5) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(if (i <= level) activeColor else idleColor),
      )
    }
  }
}

@Composable
private fun JournalEmptyCard(onStartWriting: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(56.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(28.dp))
        }
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = "Your quiet notebook awaits",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Capture mood check-ins, daily gratitude, guided reflections, and honest notes in one calm place.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = onStartWriting,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("journal_empty_start_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Write first entry")
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalReaderSheet(
  entry: JournalEntryItem,
  todayKey: String,
  onDismiss: () -> Unit,
  onTogglePinned: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    JournalFullEntryBody(
      entry = entry,
      todayKey = todayKey,
      onTogglePinned = onTogglePinned,
      onEdit = onEdit,
      onDelete = onDelete,
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp, vertical = 10.dp)
        .padding(bottom = 28.dp),
    )
  }
}

@Composable
private fun VerticalJournalDetailPane(
  entry: JournalEntryItem?,
  todayKey: String,
  onTogglePinned: (JournalEntryItem) -> Unit,
  onEdit: (JournalEntryItem) -> Unit,
  onDelete: (JournalEntryItem) -> Unit,
  onNewEntry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    if (entry == null) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
          .fillMaxSize()
          .padding(28.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.MenuBook,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(36.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Select an entry to read",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Or capture today's reflection in a fresh page.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(onClick = onNewEntry) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("New entry")
        }
      }
    } else {
      JournalFullEntryBody(
        entry = entry,
        todayKey = todayKey,
        onTogglePinned = { onTogglePinned(entry) },
        onEdit = { onEdit(entry) },
        onDelete = { onDelete(entry) },
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(22.dp),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalFullEntryBody(
  entry: JournalEntryItem,
  todayKey: String,
  onTogglePinned: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mood = entry.moodTier
  val (moodBg, moodFg) = moodColors(mood)

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = TimeBlockFormatters.formatDayTitle(entry.dayKey, todayKey).uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onTogglePinned) {
          Icon(
            imageVector = if (entry.pinned) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (entry.pinned) "Unpin" else "Pin",
            tint = if (entry.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDelete) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = "Delete entry",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }

    Text(
      text = entry.title,
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      MoodBadge(mood = mood, background = moodBg, foreground = moodFg)
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Battery3Bar,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Energy ${entry.energyLevel}/5",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Text(
        text = "${entry.wordCount} words",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (entry.promptQuestion.isNotBlank() && entry.promptAnswer.isNotBlank()) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Psychology,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = entry.promptQuestion,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = entry.promptAnswer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }
    }

    if (entry.gratitude.isNotBlank()) {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.FavoriteBorder,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Gratitude & highlights",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = entry.gratitude,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      }
    }

    if (entry.content.isNotBlank()) {
      Text(
        text = entry.content,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    if (entry.tags.isNotEmpty()) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        entry.tags.forEach { tag ->
          Text(
            text = "#$tag",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
              .background(
                MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(8.dp),
              )
              .padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Button(
      onClick = onEdit,
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .testTag("journal_reader_edit_button"),
    ) {
      Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text("Edit entry")
    }
  }
}
