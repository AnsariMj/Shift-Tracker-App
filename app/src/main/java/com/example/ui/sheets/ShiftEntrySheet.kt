package com.example.ui.sheets

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.JobEntity
import com.example.data.PayrollSettings
import com.example.data.ShiftEntity
import com.example.domain.ShiftCalculator
import com.example.ui.AiParseUiState
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoCellStyle
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShiftEntrySheet(
  editingShift: ShiftEntity?,
  defaultYear: Int,
  defaultMonth: Int,
  settings: PayrollSettings,
  jobs: List<JobEntity>,
  initialJobId: Long,
  aiParseState: AiParseUiState = AiParseUiState.Idle,
  onParseWithAi: (description: String, defaultDateIso: String) -> Unit = { _, _ -> },
  onClearAiParse: () -> Unit = {},
  onManageJobs: () -> Unit,
  onToggleTimeFormat: (Boolean) -> Unit,
  onSave: (id: Long, dateIso: String, startMinutes: Int, endMinutes: Int, breakMinutes: Int, note: String, jobId: Long) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ledgerColors = LocalLedgerColors.current

  val initialDate =
    remember(editingShift, defaultYear, defaultMonth) {
      if (editingShift != null) {
        editingShift.dateIso
      } else {
        val today = ShiftCalculator.todayIso()
        if (today.startsWith(ShiftCalculator.monthPrefix(defaultYear, defaultMonth))) today
        else ShiftCalculator.formatDateIso(defaultYear, defaultMonth, 1)
      }
    }

  var selectedJobId by remember(editingShift, initialJobId) {
    mutableStateOf(editingShift?.jobId ?: initialJobId)
  }
  var dateIso by remember { mutableStateOf(initialDate) }
  var startMinutes by remember { mutableIntStateOf(editingShift?.startMinutes ?: 9 * 60) }
  var endMinutes by remember { mutableIntStateOf(editingShift?.endMinutes ?: 17 * 60) }
  var breakText by remember { mutableStateOf((editingShift?.breakMinutes ?: 0).toString()) }
  var noteText by remember { mutableStateOf(editingShift?.note ?: "") }
  var use24Hour by remember(settings.use24HourTime) { mutableStateOf(settings.use24HourTime) }
  var aiPromptText by remember { mutableStateOf("") }

  var showDatePicker by remember { mutableStateOf(false) }
  var pickingStartTime by remember { mutableStateOf<Boolean?>(null) }

  DisposableEffect(Unit) { onDispose { onClearAiParse() } }

  LaunchedEffect(aiParseState) {
    if (aiParseState is AiParseUiState.Success) {
      val draft = aiParseState.draft
      dateIso = draft.dateIso
      startMinutes = draft.startMinutes
      endMinutes = draft.endMinutes
      breakText = draft.breakMinutes.toString()
      selectedJobId = draft.jobId
      if (draft.note.isNotBlank()) {
        noteText = draft.note
      }
      onClearAiParse()
    }
  }

  val selectedJob = jobs.firstOrNull { it.id == selectedJobId } ?: jobs.firstOrNull()
  val activeHourlyRate = selectedJob?.hourlyRate ?: settings.hourlyRate

  val breakMinutes = breakText.toIntOrNull()?.coerceAtLeast(0) ?: 0
  val isOvernight = ShiftCalculator.isOvernight(startMinutes, endMinutes)
  val rawMins = ShiftCalculator.rawDurationMinutes(startMinutes, endMinutes)
  val netMins = ShiftCalculator.netDurationMinutes(startMinutes, endMinutes, breakMinutes)
  val netHours = netMins / 60.0
  val estimatedPay = netHours * activeHourlyRate
  val isValid = startMinutes != endMinutes && netMins > 0

  val dayName = ShiftCalculator.dayOfWeekShort(dateIso)
  val displayDate = ShiftCalculator.formatDisplayDate(dateIso)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
          .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header + 12h/24h Toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = if (editingShift == null) "Log Work Shift" else "Edit Shift",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Overnight & break deductions calculate automatically",
            style = MaterialTheme.typography.bodySmall,
            color = ledgerColors.subtleText,
          )
        }

        SingleChoiceSegmentedButtonRow {
          SegmentedButton(
            selected = !use24Hour,
            onClick = {
              use24Hour = false
              onToggleTimeFormat(false)
            },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            icon = {},
          ) {
            Text("12h", style = MaterialTheme.typography.labelMedium)
          }
          SegmentedButton(
            selected = use24Hour,
            onClick = {
              use24Hour = true
              onToggleTimeFormat(true)
            },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            icon = {},
          ) {
            Text("24h", style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      // Gemini Quick Fill Card
      if (editingShift == null) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Quick Fill with Gemini AI",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = aiPromptText,
                onValueChange = { aiPromptText = it },
                placeholder = { Text("e.g. 9am to 5:30pm 30m break") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("ai_shift_parse_input"),
              )
              FilledTonalButton(
                onClick = { onParseWithAi(aiPromptText, dateIso) },
                enabled = aiPromptText.isNotBlank() && aiParseState !is AiParseUiState.Loading,
                modifier = Modifier.height(48.dp).testTag("ai_shift_parse_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                if (aiParseState is AiParseUiState.Loading) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Text("Fill")
                }
              }
            }
            if (aiParseState is AiParseUiState.Error) {
              Text(
                text = aiParseState.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }

      // Job / Client Selector
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Job / Client",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          TextButton(onClick = onManageJobs) {
            Text("+ Manage Jobs")
          }
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          jobs.forEach { job ->
            val jobColor = Color(job.colorHex)
            FilterChip(
              selected = (selectedJob?.id == job.id),
              onClick = { selectedJobId = job.id },
              leadingIcon = {
                androidx.compose.foundation.layout.Box(
                  modifier =
                    Modifier.size(8.dp)
                      .clip(CircleShape)
                      .background(jobColor)
                )
              },
              label = {
                Text(
                  "${job.name} (${ShiftCalculator.formatCurrency(job.hourlyRate, settings.currencySymbol)}/h)"
                )
              },
              modifier = Modifier.testTag("entry_job_chip_${job.id}"),
            )
          }
        }
      }

      // Date Row with automatic Day of Week display
      Surface(
        onClick = { showDatePicker = true },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, ledgerColors.cardBorder),
        modifier = Modifier.fillMaxWidth().testTag("shift_date_picker_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.CalendarToday,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "DATE",
                style = MaterialTheme.typography.labelSmall,
                color = ledgerColors.subtleText,
              )
              Text(
                text = "$displayDate ($dateIso)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = dayName,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      // Start & End Time Cards
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TimeSelectorCard(
          label = "START TIME",
          formattedTime = ShiftCalculator.formatTime(startMinutes, use24Hour),
          onClick = { pickingStartTime = true },
          modifier = Modifier.weight(1f).testTag("shift_start_time_button"),
        )
        TimeSelectorCard(
          label = "END TIME",
          formattedTime = ShiftCalculator.formatTime(endMinutes, use24Hour),
          onClick = { pickingStartTime = false },
          modifier = Modifier.weight(1f).testTag("shift_end_time_button"),
        )
      }

      // Smart Overnight Shift Indicator
      AnimatedVisibility(visible = isOvernight) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = ledgerColors.overnightContainer,
          border = BorderStroke(1.dp, ledgerColors.overnightBadge.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.NightsStay,
              contentDescription = null,
              tint = ledgerColors.overnightBadge,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                "Overnight shift detected (+1 day) · Gross ${rawMins / 60}h ${rawMins % 60}m",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = ledgerColors.overnightBadge,
            )
          }
        }
      }

      // Break Duration
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Unpaid Break (minutes)",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(0, 15, 30, 45, 60).forEach { preset ->
            FilterChip(
              selected = breakMinutes == preset,
              onClick = { breakText = preset.toString() },
              label = { Text("${preset}m") },
            )
          }
        }
        OutlinedTextField(
          value = breakText,
          onValueChange = { input ->
            if (input.length <= 3 && input.all { it.isDigit() }) {
              breakText = input
            }
          },
          label = { Text("Custom break minutes") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("shift_break_input"),
        )
      }

      // Notes / Shift Tag
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Notes / Shift Tag (optional)",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf("Regular", "Overtime", "Extra Shift", "Weekend", "Night Shift").forEach { tag ->
            FilterChip(
              selected = noteText.equals(tag, ignoreCase = true),
              onClick = { noteText = if (noteText == tag) "" else tag },
              label = { Text(tag) },
            )
          }
        }
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          label = { Text("Custom note or shift tag") },
          placeholder = { Text("e.g., Regular, Cover for Alex") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("shift_note_input"),
        )
      }

      // Live Preview Banner
      Surface(
        shape = RoundedCornerShape(14.dp),
        color =
          if (isValid) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
          else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (isValid) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "NET SHIFT HOURS",
                style = MaterialTheme.typography.labelSmall,
                color = ledgerColors.subtleText,
              )
              Text(
                text = "${ShiftCalculator.formatHours(netHours)} hrs (${netMins / 60}h ${netMins % 60}m)",
                style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = "BASE ESTIMATE",
                style = MaterialTheme.typography.labelSmall,
                color = ledgerColors.subtleText,
              )
              Text(
                text = ShiftCalculator.formatCurrency(estimatedPay, settings.currencySymbol),
                style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
                color = ledgerColors.payPositive,
              )
            }
          }
        } else {
          Text(
            text =
              if (startMinutes == endMinutes) "Start and end time must be different."
              else "Break duration cannot exceed total shift length.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(14.dp),
          )
        }
      }

      // Actions
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier.weight(1f).height(50.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text("Cancel")
        }
        Button(
          onClick = {
            onSave(
              editingShift?.id ?: 0L,
              dateIso,
              startMinutes,
              endMinutes,
              breakMinutes,
              noteText,
              selectedJob?.id ?: selectedJobId,
            )
          },
          enabled = isValid,
          modifier = Modifier.weight(1.4f).height(50.dp).testTag("save_shift_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text(if (editingShift == null) "Save Shift" else "Update Shift")
        }
      }
    }
  }

  // Date Picker Dialog
  if (showDatePicker) {
    val initialMillis = remember(dateIso) { isoToUtcMillis(dateIso) }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              dateIso = utcMillisToIso(millis)
            }
            showDatePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }

  // Time Picker Dialog
  pickingStartTime?.let { isStart ->
    val currentMinutes = if (isStart) startMinutes else endMinutes
    val timeState =
      rememberTimePickerState(
        initialHour = currentMinutes / 60,
        initialMinute = currentMinutes % 60,
        is24Hour = use24Hour,
      )
    AlertDialog(
      onDismissRequest = { pickingStartTime = null },
      title = { Text(if (isStart) "Select Start Time" else "Select End Time") },
      text = { TimePicker(state = timeState) },
      confirmButton = {
        TextButton(
          onClick = {
            val totalMins = timeState.hour * 60 + timeState.minute
            if (isStart) startMinutes = totalMins else endMinutes = totalMins
            pickingStartTime = null
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { pickingStartTime = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun TimeSelectorCard(
  label: String,
  formattedTime: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Outlined.Schedule,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = ledgerColors.subtleText,
        )
        Text(
          text = formattedTime,
          style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

private fun isoToUtcMillis(dateIso: String): Long {
  val (y, m, d) = ShiftCalculator.parseDateIso(dateIso) ?: return System.currentTimeMillis()
  val cal =
    Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(Calendar.YEAR, y)
      set(Calendar.MONTH, m - 1)
      set(Calendar.DAY_OF_MONTH, d)
    }
  return cal.timeInMillis
}

private fun utcMillisToIso(millis: Long): String {
  val cal =
    Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      timeInMillis = millis
    }
  return ShiftCalculator.formatDateIso(
    cal.get(Calendar.YEAR),
    cal.get(Calendar.MONTH) + 1,
    cal.get(Calendar.DAY_OF_MONTH),
  )
}
