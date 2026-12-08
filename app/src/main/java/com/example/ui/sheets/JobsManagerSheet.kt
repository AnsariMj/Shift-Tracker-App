package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.JobColorPalette
import com.example.data.JobEntity
import com.example.data.PayrollSettings
import com.example.domain.ShiftCalculator
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoCellStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsManagerSheet(
  jobs: List<JobEntity>,
  shiftCountsByJob: Map<Long, Int>,
  settings: PayrollSettings,
  onSaveJob: (id: Long, name: String, hourlyRate: Double, colorHex: Long, isDefault: Boolean) -> Unit,
  onDeleteJob: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ledgerColors = LocalLedgerColors.current

  var editingJob by remember { mutableStateOf<JobEntity?>(null) }
  var showEditorDialog by remember { mutableStateOf(false) }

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
          .padding(bottom = 28.dp)
          .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Jobs & Clients",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Set a separate hourly rate & color tag per employer or client",
            style = MaterialTheme.typography.bodySmall,
            color = ledgerColors.subtleText,
          )
        }
      }

      jobs.forEach { job ->
        val count = shiftCountsByJob[job.id] ?: 0
        val jobColor = Color(job.colorHex)
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, ledgerColors.cardBorder),
          modifier = Modifier.fillMaxWidth().testTag("job_item_${job.id}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier.size(14.dp).clip(CircleShape).background(jobColor)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = job.name,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (job.isDefault) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                  ) {
                    Text(
                      text = "Default",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text =
                  "${ShiftCalculator.formatCurrency(job.hourlyRate, settings.currencySymbol)}/hr · $count ${if (count == 1) "shift" else "shifts"}",
                style = MonoCellStyle,
                color = ledgerColors.subtleText,
              )
            }

            IconButton(
              onClick = {
                editingJob = job
                showEditorDialog = true
              },
              modifier = Modifier.size(48.dp).testTag("edit_job_${job.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = "Edit ${job.name}",
                tint = ledgerColors.subtleText,
                modifier = Modifier.size(19.dp),
              )
            }

            IconButton(
              onClick = { onDeleteJob(job.id) },
              enabled = jobs.size > 1,
              modifier = Modifier.size(48.dp).testTag("delete_job_${job.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete ${job.name}",
                tint =
                  if (jobs.size > 1) MaterialTheme.colorScheme.error
                  else ledgerColors.subtleText.copy(alpha = 0.35f),
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier.weight(1f).height(50.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text("Done")
        }
        Button(
          onClick = {
            editingJob = null
            showEditorDialog = true
          },
          modifier = Modifier.weight(1.4f).height(50.dp).testTag("add_job_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Add Job / Client")
        }
      }
    }
  }

  if (showEditorDialog) {
    JobEditorDialog(
      editingJob = editingJob,
      defaultRate = settings.hourlyRate,
      currencySymbol = settings.currencySymbol,
      onSave = { name, rate, colorHex, isDefault ->
        onSaveJob(editingJob?.id ?: 0L, name, rate, colorHex, isDefault)
        showEditorDialog = false
        editingJob = null
      },
      onDismiss = {
        showEditorDialog = false
        editingJob = null
      },
    )
  }
}

@Composable
private fun JobEditorDialog(
  editingJob: JobEntity?,
  defaultRate: Double,
  currencySymbol: String,
  onSave: (name: String, rate: Double, colorHex: Long, isDefault: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var nameText by remember(editingJob) { mutableStateOf(editingJob?.name ?: "") }
  var rateText by remember(editingJob) {
    mutableStateOf(
      String.format(Locale.US, "%.2f", editingJob?.hourlyRate ?: defaultRate)
    )
  }
  var selectedColor by remember(editingJob) {
    mutableLongStateOf(editingJob?.colorHex ?: JobColorPalette.colors.first())
  }
  var isDefault by remember(editingJob) { mutableStateOf(editingJob?.isDefault ?: false) }

  val parsedRate = rateText.toDoubleOrNull()
  val isValid = nameText.trim().isNotEmpty() && parsedRate != null && parsedRate >= 0.0

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (editingJob == null) "Add Job / Client" else "Edit Job / Client")
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = nameText,
          onValueChange = { nameText = it },
          label = { Text("Job or Client Name") },
          placeholder = { Text("e.g., Main Job, Freelance, Cafe") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("job_name_input"),
        )
        OutlinedTextField(
          value = rateText,
          onValueChange = { rateText = it },
          label = { Text("Hourly Rate") },
          prefix = { Text(currencySymbol) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("job_rate_input"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Color Tag",
            style = MaterialTheme.typography.labelLarge,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            JobColorPalette.colors.forEach { hex ->
              val isSelected = selectedColor == hex
              Box(
                modifier =
                  Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .then(
                      if (isSelected) {
                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                      } else {
                        Modifier
                      }
                    )
                    .clickable { selectedColor = hex },
                contentAlignment = Alignment.Center,
              ) {
                if (isSelected) {
                  Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Selected color",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }

        Row(
          modifier =
            Modifier.fillMaxWidth().clickable { isDefault = !isDefault }.padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(checked = isDefault, onCheckedChange = { isDefault = it })
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Use as default job for new shifts",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(nameText.trim(), parsedRate ?: defaultRate, selectedColor, isDefault) },
        enabled = isValid,
        modifier = Modifier.testTag("save_job_dialog_button"),
      ) {
        Text(if (editingJob == null) "Add" else "Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
