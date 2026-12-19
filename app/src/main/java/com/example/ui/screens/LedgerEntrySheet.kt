package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerInterestPeriod
import com.example.data.model.LedgerInterestType
import com.example.data.model.LedgerItemKind
import com.example.data.model.LedgerMathCalculator
import com.example.data.model.LedgerPaymentCycle
import com.example.data.model.LedgerStatus
import com.example.data.repository.LedgerEntryDraft
import java.util.Calendar
import java.util.TimeZone

private enum class LedgerDatePickerTarget {
  START,
  DUE,
  RETURNED,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LedgerEntrySheet(
  editingEntry: LedgerEntryItem?,
  defaultCurrencySymbol: String,
  onDismiss: () -> Unit,
  onSave: (LedgerEntryDraft) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val todayKey = remember { LedgerMathCalculator.todayDayKey() }
  val defaultDueKey = remember(todayKey) { LedgerMathCalculator.shiftDayKey(todayKey, 30) }

  var type by remember(editingEntry) { mutableStateOf(editingEntry?.entryType ?: LedgerEntryType.LEND) }
  var itemKind by remember(editingEntry) { mutableStateOf(editingEntry?.kind ?: LedgerItemKind.MONEY) }
  var title by remember(editingEntry) { mutableStateOf(editingEntry?.title.orEmpty()) }
  var counterparty by remember(editingEntry) { mutableStateOf(editingEntry?.counterparty.orEmpty()) }
  var amountText by remember(editingEntry) {
    mutableStateOf(
      editingEntry?.principalAmount?.takeIf { it > 0.0 }?.let {
        if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
      }.orEmpty(),
    )
  }
  var currencyOverride by remember(editingEntry) { mutableStateOf(editingEntry?.currencySymbol.orEmpty()) }
  var startDateKey by remember(editingEntry) { mutableStateOf(editingEntry?.startDateKey?.ifBlank { todayKey } ?: todayKey) }
  var dueDateKey by remember(editingEntry) { mutableStateOf(editingEntry?.dueDateKey?.ifBlank { defaultDueKey } ?: defaultDueKey) }
  var dueTimeMinutes by remember(editingEntry) { mutableStateOf(editingEntry?.dueTimeMinutes) }
  var status by remember(editingEntry) { mutableStateOf(editingEntry?.entryStatus ?: LedgerStatus.ACTIVE) }
  var returnedDateKey by remember(editingEntry) { mutableStateOf(editingEntry?.returnedDateKey ?: todayKey) }
  var paymentCycle by remember(editingEntry) { mutableStateOf(editingEntry?.cycle ?: LedgerPaymentCycle.ONE_TIME) }
  var interestEnabled by remember(editingEntry) { mutableStateOf(editingEntry?.interestEnabled ?: false) }
  var interestType by remember(editingEntry) { mutableStateOf(editingEntry?.interestCalcType ?: LedgerInterestType.SIMPLE) }
  var interestRateText by remember(editingEntry) {
    mutableStateOf(
      editingEntry?.interestRatePercent?.takeIf { it > 0.0 }?.let {
        if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
      }.orEmpty(),
    )
  }
  var interestRatePeriod by remember(editingEntry) { mutableStateOf(editingEntry?.ratePeriod ?: LedgerInterestPeriod.MONTHLY) }
  var compoundFrequency by remember(editingEntry) { mutableStateOf(editingEntry?.compoundPeriod ?: LedgerInterestPeriod.MONTHLY) }
  var reminderEnabled by remember(editingEntry) { mutableStateOf(editingEntry?.reminderEnabled ?: true) }
  var notes by remember(editingEntry) { mutableStateOf(editingEntry?.notes.orEmpty()) }

  var validationError by remember { mutableStateOf<String?>(null) }
  var activeDateTarget by remember { mutableStateOf<LedgerDatePickerTarget?>(null) }
  var showTimePicker by remember { mutableStateOf(false) }
  var showDiscardConfirm by remember { mutableStateOf(false) }

  val isDirty = remember(
    type, itemKind, title, counterparty, amountText, currencyOverride, startDateKey,
    dueDateKey, dueTimeMinutes, status, paymentCycle, interestEnabled, interestType,
    interestRateText, interestRatePeriod, compoundFrequency, reminderEnabled, notes, editingEntry,
  ) {
    if (editingEntry == null) {
      title.isNotBlank() || counterparty.isNotBlank() || amountText.isNotBlank() || notes.isNotBlank()
    } else {
      title != editingEntry.title ||
        counterparty != editingEntry.counterparty ||
        type != editingEntry.entryType ||
        itemKind != editingEntry.kind ||
        notes != editingEntry.notes ||
        startDateKey != editingEntry.startDateKey ||
        dueDateKey != editingEntry.dueDateKey ||
        dueTimeMinutes != editingEntry.dueTimeMinutes ||
        status != editingEntry.entryStatus ||
        paymentCycle != editingEntry.cycle ||
        interestEnabled != editingEntry.interestEnabled ||
        interestType != editingEntry.interestCalcType ||
        interestRatePeriod != editingEntry.ratePeriod ||
        compoundFrequency != editingEntry.compoundPeriod ||
        reminderEnabled != editingEntry.reminderEnabled ||
        currencyOverride != editingEntry.currencySymbol.orEmpty() ||
        (amountText.toDoubleOrNull() ?: 0.0) != editingEntry.principalAmount ||
        (interestRateText.toDoubleOrNull() ?: 0.0) != editingEntry.interestRatePercent
    }
  }

  val resolvedSymbol = remember(currencyOverride, defaultCurrencySymbol) {
    LedgerMathCalculator.resolveCurrencySymbol(currencyOverride, defaultCurrencySymbol)
  }
  val parsedAmount = amountText.toDoubleOrNull()?.coerceIn(0.0, LedgerEntryItem.MAX_PRINCIPAL_AMOUNT) ?: 0.0
  val parsedRate = interestRateText.toDoubleOrNull()?.coerceIn(0.0, LedgerEntryItem.MAX_INTEREST_RATE) ?: 0.0

  val previewSummary = remember(
    interestEnabled, parsedAmount, parsedRate, interestType, interestRatePeriod,
    compoundFrequency, startDateKey, dueDateKey, status, returnedDateKey,
  ) {
    val mock = LedgerEntryItem(
      principalAmount = parsedAmount,
      startDateKey = startDateKey,
      dueDateKey = dueDateKey,
      returnedDateKey = if (status == LedgerStatus.RETURNED) returnedDateKey else null,
      status = status.name,
      interestEnabled = interestEnabled,
      interestType = interestType.name,
      interestRatePercent = parsedRate,
      interestRatePeriod = interestRatePeriod.name,
      compoundFrequency = compoundFrequency.name,
    )
    LedgerMathCalculator.computeInterestSchedule(mock, asOfDateKey = dueDateKey)
  }

  ModalBottomSheet(
    onDismissRequest = { if (isDirty) showDiscardConfirm = true else onDismiss() },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
      Text(
        text = if (editingEntry == null) "New ledger entry" else "Edit ledger entry",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )

      // Type segmented buttons
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        LedgerEntryType.entries.forEachIndexed { idx, entryType ->
          SegmentedButton(
            selected = type == entryType,
            onClick = { type = entryType },
            shape = SegmentedButtonDefaults.itemShape(idx, LedgerEntryType.entries.size),
            modifier = Modifier.testTag("ledger_type_${entryType.name.lowercase()}"),
          ) {
            Text(entryType.label, maxLines = 1)
          }
        }
      }

      // Kind chips
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LedgerItemKind.entries.forEach { kind ->
          FilterChip(
            selected = itemKind == kind,
            onClick = { itemKind = kind },
            label = { Text(kind.label) },
            modifier = Modifier.testTag("ledger_kind_${kind.name.lowercase()}"),
          )
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = {
          title = it.take(LedgerEntryItem.MAX_TITLE_LENGTH)
          validationError = null
        },
        label = { Text(if (itemKind == LedgerItemKind.MONEY) "Purpose / title" else "Item name / title") },
        placeholder = { Text(if (itemKind == LedgerItemKind.MONEY) "e.g. Emergency loan" else "e.g. Studio camera") },
        isError = validationError != null,
        supportingText = validationError?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("ledger_title_input"),
      )

      OutlinedTextField(
        value = counterparty,
        onValueChange = { counterparty = it.take(LedgerEntryItem.MAX_COUNTERPARTY_LENGTH) },
        label = { Text(type.counterpartyLabel) },
        placeholder = { Text("Person or organization") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("ledger_counterparty_input"),
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedTextField(
          value = amountText,
          onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() || it == '.' }
            if (filtered.count { it == '.' } <= 1) amountText = filtered
          },
          label = { Text(if (itemKind == LedgerItemKind.MONEY) "Principal amount" else "Estimated value") },
          placeholder = { Text("0") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier
            .weight(1.6f)
            .testTag("ledger_amount_input"),
        )
        OutlinedTextField(
          value = currencyOverride,
          onValueChange = { currencyOverride = it.take(LedgerEntryItem.MAX_CURRENCY_LENGTH) },
          label = { Text("Symbol") },
          placeholder = { Text(defaultCurrencySymbol.ifBlank { "Plain" }) },
          singleLine = true,
          modifier = Modifier
            .weight(0.9f)
            .testTag("ledger_currency_input"),
        )
      }

      // Dates
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = { activeDateTarget = LedgerDatePickerTarget.START },
          modifier = Modifier
            .weight(1f)
            .testTag("ledger_start_date_button"),
        ) {
          Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Start: $startDateKey", maxLines = 1)
        }
        OutlinedButton(
          onClick = { activeDateTarget = LedgerDatePickerTarget.DUE },
          modifier = Modifier
            .weight(1f)
            .testTag("ledger_due_date_button"),
        ) {
          Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Due: $dueDateKey", maxLines = 1)
        }
      }

      // Optional due time (defaults to 11:59 PM)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = { showTimePicker = true },
          modifier = Modifier
            .weight(1f)
            .testTag("ledger_due_time_button"),
        ) {
          Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (dueTimeMinutes != null) {
              "Due time: ${LedgerMathCalculator.minutesToTimeLabel(dueTimeMinutes)}"
            } else {
              "Due time: 11:59 PM (default)"
            },
            maxLines = 1,
          )
        }
        if (dueTimeMinutes != null) {
          IconButton(onClick = { dueTimeMinutes = null }) {
            Icon(Icons.Outlined.Clear, contentDescription = "Reset due time to end of day")
          }
        }
      }

      // Payment cycle
      Text("Payment cycle", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LedgerPaymentCycle.entries.forEach { cycle ->
          FilterChip(
            selected = paymentCycle == cycle,
            onClick = { paymentCycle = cycle },
            label = { Text(cycle.label) },
            modifier = Modifier.testTag("ledger_cycle_${cycle.name.lowercase()}"),
          )
        }
      }

      // Status (only when editing)
      if (editingEntry != null) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          LedgerStatus.entries.forEach { s ->
            FilterChip(
              selected = status == s,
              onClick = { status = s },
              label = { Text(s.label) },
            )
          }
          if (status == LedgerStatus.RETURNED) {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = { activeDateTarget = LedgerDatePickerTarget.RETURNED }) {
              Text("On $returnedDateKey")
            }
          }
        }
      }

      // Interest calculator section
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Interest calculation", style = MaterialTheme.typography.titleSmall)
          Text(
            "Track simple or compound interest schedules",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = interestEnabled,
          onCheckedChange = { interestEnabled = it },
          modifier = Modifier.testTag("ledger_interest_switch"),
        )
      }

      AnimatedVisibility(visible = interestEnabled) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            LedgerInterestType.entries.forEachIndexed { idx, itype ->
              SegmentedButton(
                selected = interestType == itype,
                onClick = { interestType = itype },
                shape = SegmentedButtonDefaults.itemShape(idx, LedgerInterestType.entries.size),
              ) {
                Text(itype.label)
              }
            }
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = interestRateText,
              onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() || it == '.' }
                if (filtered.count { it == '.' } <= 1) interestRateText = filtered
              },
              label = { Text("Rate (%)") },
              placeholder = { Text("2.0") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier
                .weight(1f)
                .testTag("ledger_rate_input"),
            )
            LedgerInterestPeriod.entries.forEach { period ->
              FilterChip(
                selected = interestRatePeriod == period,
                onClick = { interestRatePeriod = period },
                label = { Text("/ ${period.label.lowercase()}") },
              )
            }
          }
          if (interestType == LedgerInterestType.COMPOUND) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text("Compounded:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              LedgerInterestPeriod.entries.forEach { period ->
                FilterChip(
                  selected = compoundFrequency == period,
                  onClick = { compoundFrequency = period },
                  label = { Text(period.label) },
                )
              }
            }
          }
          if (parsedAmount > 0.0 && parsedRate > 0.0) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(12.dp),
              ) {
                Text(
                  text = "PROJECTED AT DUE DATE ($dueDateKey)",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                  text = "Interest: ${LedgerMathCalculator.formatAmount(previewSummary.projectedDueInterest, resolvedSymbol)} · Total: ${LedgerMathCalculator.formatAmount(previewSummary.projectedDueTotal, resolvedSymbol)}",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }

      // Reminder toggle
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.NotificationsActive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Column {
            Text("Due & payment reminders", style = MaterialTheme.typography.titleSmall)
            Text(
              "7d, 3d, 1d, 12h, and due day checkpoints",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Switch(
          checked = reminderEnabled,
          onCheckedChange = { reminderEnabled = it },
          modifier = Modifier.testTag("ledger_reminder_switch"),
        )
      }

      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it.take(LedgerEntryItem.MAX_NOTES_LENGTH) },
        label = { Text("Notes (optional)") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("ledger_notes_input"),
      )

      Spacer(modifier = Modifier.height(4.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = { if (isDirty) showDiscardConfirm = true else onDismiss() },
          modifier = Modifier.weight(1f),
        ) {
          Text("Cancel")
        }
        Button(
          onClick = {
            if (title.trim().isEmpty()) {
              validationError = "Please enter a title."
              return@Button
            }
            onSave(
              LedgerEntryDraft(
                type = type,
                itemKind = itemKind,
                title = title.trim(),
                counterparty = counterparty.trim(),
                notes = notes.trim(),
                principalAmount = parsedAmount,
                currencySymbol = currencyOverride.trim().ifEmpty { null },
                startDateKey = startDateKey,
                dueDateKey = dueDateKey,
                dueTimeMinutes = dueTimeMinutes,
                returnedDateKey = if (status == LedgerStatus.RETURNED) returnedDateKey else null,
                status = status,
                paymentCycle = paymentCycle,
                interestEnabled = interestEnabled,
                interestType = interestType,
                interestRatePercent = parsedRate,
                interestRatePeriod = interestRatePeriod,
                compoundFrequency = compoundFrequency,
                reminderEnabled = reminderEnabled,
              ),
            )
          },
          modifier = Modifier
            .weight(1.4f)
            .testTag("ledger_save_button"),
        ) {
          Text(if (editingEntry == null) "Save entry" else "Update entry")
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }

  activeDateTarget?.let { target ->
    val initialKey = when (target) {
      LedgerDatePickerTarget.START -> startDateKey
      LedgerDatePickerTarget.DUE -> dueDateKey
      LedgerDatePickerTarget.RETURNED -> returnedDateKey
    }
    val initialUtcMillis = remember(initialKey) {
      val parsed = LedgerMathCalculator.parseDayKey(initialKey)
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        if (parsed != null) set(parsed.first, parsed.second, parsed.third)
      }.timeInMillis
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
    DatePickerDialog(
      onDismissRequest = { activeDateTarget = null },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
              val dk = LedgerMathCalculator.formatDayKey(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH),
              )
              when (target) {
                LedgerDatePickerTarget.START -> {
                  startDateKey = dk
                  if (dueDateKey < dk) dueDateKey = dk
                }
                LedgerDatePickerTarget.DUE -> dueDateKey = dk
                LedgerDatePickerTarget.RETURNED -> returnedDateKey = dk
              }
            }
            activeDateTarget = null
          },
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { activeDateTarget = null }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }

  if (showTimePicker) {
    val initMin = dueTimeMinutes ?: LedgerEntryItem.DEFAULT_DEADLINE_MINUTE
    val tpState = rememberTimePickerState(
      initialHour = initMin / 60,
      initialMinute = initMin % 60,
      is24Hour = false,
    )
    AlertDialog(
      onDismissRequest = { showTimePicker = false },
      title = { Text("Select due time") },
      text = { TimePicker(state = tpState) },
      confirmButton = {
        TextButton(
          onClick = {
            dueTimeMinutes = tpState.hour * 60 + tpState.minute
            showTimePicker = false
          },
        ) { Text("Set time") }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
      },
    )
  }

  if (showDiscardConfirm) {
    AlertDialog(
      onDismissRequest = { showDiscardConfirm = false },
      title = { Text("Discard changes?") },
      text = { Text("You have unsaved edits in this ledger entry.") },
      confirmButton = {
        TextButton(
          onClick = {
            showDiscardConfirm = false
            onDismiss()
          },
        ) { Text("Discard") }
      },
      dismissButton = {
        TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep editing") }
      },
    )
  }
}
