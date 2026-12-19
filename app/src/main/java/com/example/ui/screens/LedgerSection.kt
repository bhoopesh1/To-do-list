package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerInterestPeriodRow
import com.example.data.model.LedgerItemKind
import com.example.data.model.LedgerMathCalculator
import com.example.data.model.LedgerStatus
import com.example.data.model.UiState
import com.example.viewmodel.LedgerFilterState
import com.example.viewmodel.LedgerSummaryMetrics
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerSection(
  ledgerState: UiState<List<LedgerEntryItem>>,
  filteredEntries: List<LedgerEntryItem>,
  summary: LedgerSummaryMetrics,
  filterState: LedgerFilterState,
  defaultCurrencySymbol: String,
  externalOpenEntryId: String? = null,
  onConsumeExternalOpenEntry: () -> Unit = {},
  onToggleTypeFilter: (LedgerEntryType?) -> Unit,
  onToggleStatusFilter: (LedgerStatus?) -> Unit,
  onToggleKindFilter: (LedgerItemKind?) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onClearFilters: () -> Unit,
  onNewEntry: () -> Unit,
  onEditEntry: (LedgerEntryItem) -> Unit,
  onMarkReturned: (LedgerEntryItem, String) -> Unit,
  onReopenEntry: (LedgerEntryItem) -> Unit,
  onDeleteEntry: (LedgerEntryItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expandedEntryId by remember { mutableStateOf<String?>(null) }
  var returnTarget by remember { mutableStateOf<LedgerEntryItem?>(null) }

  LaunchedEffect(externalOpenEntryId) {
    if (!externalOpenEntryId.isNullOrBlank()) {
      expandedEntryId = externalOpenEntryId
      onConsumeExternalOpenEntry()
    }
  }

  val hasFilters = filterState.typeFilter != null ||
    filterState.statusFilter != null ||
    filterState.kindFilter != null ||
    filterState.searchQuery.isNotBlank()

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier
      .fillMaxSize()
      .testTag("ledger_section_list"),
  ) {
    // Summary KPI strip
    item(key = "ledger_kpis", contentType = "kpis") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          LedgerKpiCard(
            label = "Lent / Leased",
            value = LedgerMathCalculator.formatAmount(summary.lentTotal, defaultCurrencySymbol),
            subtitle = if (summary.accruedInterestToReceive > 0) {
              "+${LedgerMathCalculator.formatAmount(summary.accruedInterestToReceive, defaultCurrencySymbol)} interest"
            } else "${summary.activeCount} active",
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
          )
          LedgerKpiCard(
            label = "Borrowed / Rented",
            value = LedgerMathCalculator.formatAmount(summary.borrowedTotal, defaultCurrencySymbol),
            subtitle = if (summary.accruedInterestToPay > 0) {
              "+${LedgerMathCalculator.formatAmount(summary.accruedInterestToPay, defaultCurrencySymbol)} interest"
            } else "${summary.returnedCount} returned",
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
        }
        if (summary.overdueCount > 0) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
              Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "${summary.overdueCount} overdue ledger ${if (summary.overdueCount == 1) "entry" else "entries"}",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }
    }

    // Search + Add button
    item(key = "ledger_search_row", contentType = "search") {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedTextField(
          value = filterState.searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text("Search title, person, notes…") },
          leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
          trailingIcon = if (filterState.searchQuery.isNotEmpty()) {
            {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
              }
            }
          } else null,
          singleLine = true,
          modifier = Modifier
            .weight(1f)
            .testTag("ledger_search_input"),
        )
        Button(
          onClick = onNewEntry,
          modifier = Modifier.testTag("ledger_add_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add")
        }
      }
    }

    // Filter chips
    item(key = "ledger_filters", contentType = "filters") {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        LedgerEntryType.entries.forEach { t ->
          FilterChip(
            selected = filterState.typeFilter == t,
            onClick = { onToggleTypeFilter(t) },
            label = { Text(t.label) },
            modifier = Modifier.testTag("ledger_filter_${t.name.lowercase()}"),
          )
        }
        LedgerStatus.entries.forEach { s ->
          FilterChip(
            selected = filterState.statusFilter == s,
            onClick = { onToggleStatusFilter(s) },
            label = { Text(s.label) },
          )
        }
        LedgerItemKind.entries.forEach { k ->
          FilterChip(
            selected = filterState.kindFilter == k,
            onClick = { onToggleKindFilter(k) },
            label = { Text(k.label) },
          )
        }
        if (hasFilters) {
          TextButton(onClick = onClearFilters) {
            Text("Reset")
          }
        }
      }
    }

    when (ledgerState) {
      is UiState.Loading -> {
        item(key = "ledger_loading") {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 48.dp),
          ) {
            CircularProgressIndicator()
          }
        }
      }

      is UiState.Error -> {
        item(key = "ledger_error") {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = ledgerState.message,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      }

      is UiState.Success -> {
        if (filteredEntries.isEmpty()) {
          item(key = "ledger_empty") {
            Card(
              shape = RoundedCornerShape(18.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(28.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.AccountBalanceWallet,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(36.dp),
                )
                Text(
                  text = if (hasFilters) "No matching entries" else "Track lending, borrowing & rentals",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = if (hasFilters) {
                    "Try clearing filters to see all ledger entries."
                  } else {
                    "Record money or items with due dates, reminders, and automatic interest schedules."
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(onClick = if (hasFilters) onClearFilters else onNewEntry) {
                  Text(if (hasFilters) "Clear filters" else "Add first entry")
                }
              }
            }
          }
        } else {
          items(filteredEntries, key = { it.id }) { entry ->
            LedgerEntryCard(
              entry = entry,
              defaultCurrencySymbol = defaultCurrencySymbol,
              isExpanded = expandedEntryId == entry.id,
              onToggleExpand = {
                expandedEntryId = if (expandedEntryId == entry.id) null else entry.id
              },
              onEdit = { onEditEntry(entry) },
              onRequestMarkReturned = { returnTarget = entry },
              onReopen = { onReopenEntry(entry) },
              onDelete = { onDeleteEntry(entry) },
            )
          }
        }
      }
    }

    item(key = "ledger_bottom_spacer") {
      Spacer(modifier = Modifier.height(80.dp))
    }
  }

  returnTarget?.let { target ->
    val initialKey = remember(target.id) { LedgerMathCalculator.todayDayKey() }
    val initialUtcMillis = remember(initialKey) {
      val parsed = LedgerMathCalculator.parseDayKey(initialKey)
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        if (parsed != null) set(parsed.first, parsed.second, parsed.third)
      }.timeInMillis
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
    DatePickerDialog(
      onDismissRequest = { returnTarget = null },
      confirmButton = {
        TextButton(
          onClick = {
            val selectedKey = pickerState.selectedDateMillis?.let { millis ->
              val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
              LedgerMathCalculator.formatDayKey(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH),
              )
            } ?: initialKey
            onMarkReturned(target, selectedKey)
            returnTarget = null
          },
        ) { Text("Mark returned") }
      },
      dismissButton = {
        TextButton(onClick = { returnTarget = null }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }
}

@Composable
private fun LedgerKpiCard(
  label: String,
  value: String,
  subtitle: String,
  containerColor: androidx.compose.ui.graphics.Color,
  contentColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(16.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        value,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun LedgerEntryCard(
  entry: LedgerEntryItem,
  defaultCurrencySymbol: String,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
  onEdit: () -> Unit,
  onRequestMarkReturned: () -> Unit,
  onReopen: () -> Unit,
  onDelete: () -> Unit,
) {
  val symbol = remember(entry.currencySymbol, defaultCurrencySymbol) {
    LedgerMathCalculator.resolveCurrencySymbol(entry.currencySymbol, defaultCurrencySymbol)
  }
  val isOverdue = remember(entry.status, entry.dueAtMillis) {
    LedgerMathCalculator.isOverdue(entry)
  }
  val interestSummary = remember(entry) {
    LedgerMathCalculator.computeInterestSchedule(entry)
  }
  var scheduleTab by remember(entry.id) { mutableIntStateOf(0) } // 0 = Monthly, 1 = Yearly

  val typeColor = if (entry.entryType.isOutflow) {
    MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
  } else {
    MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
  }

  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(
      width = 1.dp,
      color = if (isOverdue) MaterialTheme.colorScheme.error.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("ledger_entry_card_${entry.id}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onToggleExpand),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(color = typeColor.first, contentColor = typeColor.second, shape = RoundedCornerShape(6.dp)) {
              Text(
                text = entry.entryType.shortLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
            if (entry.isReturned) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = "RETURNED",
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            } else if (isOverdue) {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = "OVERDUE",
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
            Text(
              text = entry.kind.label,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = entry.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (entry.counterparty.isNotBlank()) {
            Text(
              text = "${entry.entryType.counterpartyLabel}: ${entry.counterparty}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = LedgerMathCalculator.formatAmount(entry.principalAmount, symbol),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (entry.interestEnabled && interestSummary.accruedInterest > 0.0) {
            Text(
              text = "+${LedgerMathCalculator.formatAmount(interestSummary.accruedInterest, symbol)} int.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Icon(
            imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = if (isExpanded) "Collapse details" else "Expand details",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = buildString {
          append("Start ${entry.startDateKey} · Due ${entry.dueDateKey}")
          if (entry.dueTimeMinutes != null) {
            append(" (${LedgerMathCalculator.minutesToTimeLabel(entry.dueTimeMinutes)})")
          }
          if (entry.cycle.name != "ONE_TIME") {
            append(" · ${entry.cycle.label}")
          }
          if (entry.isReturned && !entry.returnedDateKey.isNullOrBlank()) {
            append(" · Returned ${entry.returnedDateKey}")
          }
        },
        style = MaterialTheme.typography.labelSmall,
        color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
      )

      AnimatedVisibility(visible = isExpanded) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(top = 12.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          if (entry.notes.isNotBlank()) {
            Text(
              text = entry.notes,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          if (entry.interestEnabled && entry.interestRatePercent > 0.0 && entry.principalAmount > 0.0) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp),
              ) {
                Text(
                  text = "${entry.interestCalcType.label} Interest · ${entry.interestRatePercent}% / ${entry.ratePeriod.label.lowercase()}",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Elapsed: ${interestSummary.elapsedDays}d (${interestSummary.elapsedMonths} mo) · Total now: ${LedgerMathCalculator.formatAmount(interestSummary.totalWithInterest, symbol)}",
                  style = MaterialTheme.typography.bodySmall,
                )
                Text(
                  text = "Projected at due (${entry.dueDateKey}): ${LedgerMathCalculator.formatAmount(interestSummary.projectedDueTotal, symbol)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val rows: List<LedgerInterestPeriodRow> = if (scheduleTab == 0) {
                  interestSummary.monthlySchedule
                } else {
                  interestSummary.yearlySchedule
                }
                if (interestSummary.monthlySchedule.isNotEmpty() || interestSummary.yearlySchedule.isNotEmpty()) {
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                      selected = scheduleTab == 0,
                      onClick = { scheduleTab = 0 },
                      label = { Text("Monthly (${interestSummary.monthlySchedule.size})") },
                    )
                    FilterChip(
                      selected = scheduleTab == 1,
                      onClick = { scheduleTab = 1 },
                      label = { Text("Yearly (${interestSummary.yearlySchedule.size})") },
                    )
                  }
                  rows.take(12).forEach { row ->
                    Row(
                      horizontalArrangement = Arrangement.SpaceBetween,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text = row.label + if (row.isPartial) " *" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                      )
                      Text(
                        text = "+${LedgerMathCalculator.formatAmount(row.interestAmount, symbol)} → ${LedgerMathCalculator.formatAmount(row.closingBalance, symbol)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                      )
                    }
                  }
                  if (rows.size > 12) {
                    Text(
                      text = "Showing first 12 of ${rows.size} periods.",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (!entry.isReturned) {
              OutlinedButton(
                onClick = onRequestMarkReturned,
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Returned")
              }
            } else {
              OutlinedButton(
                onClick = onReopen,
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reopen")
              }
            }
            IconButton(onClick = onEdit) {
              Icon(Icons.Outlined.Edit, contentDescription = "Edit ledger entry")
            }
            IconButton(onClick = onDelete) {
              Icon(
                Icons.Outlined.DeleteOutline,
                contentDescription = "Delete ledger entry",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }
    }
  }
}
