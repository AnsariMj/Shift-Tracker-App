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
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeMode
import com.example.data.OvertimeMode
import com.example.data.PayrollSettings
import com.example.ui.theme.LocalLedgerColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PayrollSettingsSheet(
  currentSettings: PayrollSettings,
  userEmail: String? = null,
  userName: String? = null,
  onSignOut: (() -> Unit)? = null,
  onSave: (PayrollSettings) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ledgerColors = LocalLedgerColors.current

  var currency by remember(currentSettings) { mutableStateOf(currentSettings.currencySymbol) }
  var rateText by remember(currentSettings) {
    mutableStateOf(String.format(Locale.US, "%.2f", currentSettings.hourlyRate))
  }
  var use24Hour by remember(currentSettings) { mutableStateOf(currentSettings.use24HourTime) }
  var themeMode by remember(currentSettings) { mutableStateOf(currentSettings.themeMode) }
  var overtimeEnabled by remember(currentSettings) {
    mutableStateOf(currentSettings.overtimeEnabled)
  }
  var overtimeMode by remember(currentSettings) { mutableStateOf(currentSettings.overtimeMode) }
  var thresholdText by remember(currentSettings) {
    mutableStateOf(currentSettings.overtimeThresholdHours.toString())
  }
  var multiplierText by remember(currentSettings) {
    mutableStateOf(currentSettings.overtimeMultiplier.toString())
  }

  val parsedRate = rateText.toDoubleOrNull()
  val parsedThreshold = thresholdText.toDoubleOrNull()
  val parsedMultiplier = multiplierText.toDoubleOrNull()
  val isValid =
    currency.isNotBlank() &&
      parsedRate != null &&
      parsedRate >= 0.0 &&
      (!overtimeEnabled ||
        (parsedThreshold != null &&
          parsedThreshold > 0.0 &&
          parsedMultiplier != null &&
          parsedMultiplier >= 1.0))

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
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Column {
        Text(
          text = "Payroll & Display Settings",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Synced across your devices and applied across your shift ledger",
          style = MaterialTheme.typography.bodySmall,
          color = ledgerColors.subtleText,
        )
      }

      if (onSignOut != null) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, ledgerColors.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.AccountCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = userName?.takeIf { it.isNotBlank() } ?: "Google Cloud Sync Active",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!userEmail.isNullOrBlank()) {
                Text(
                  text = userEmail,
                  style = MaterialTheme.typography.bodySmall,
                  color = ledgerColors.subtleText,
                )
              }
            }
            TextButton(
              onClick = {
                onDismiss()
                onSignOut()
              },
              modifier = Modifier.testTag("sign_out_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Logout,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Sign Out")
            }
          }
        }
      }

      // Currency Symbol
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Currency Symbol",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf("£", "$", "€", "₹", "¥", "A$", "C$").forEach { sym ->
            FilterChip(
              selected = currency == sym,
              onClick = { currency = sym },
              label = { Text(sym) },
            )
          }
        }
        OutlinedTextField(
          value = currency,
          onValueChange = { if (it.length <= 4) currency = it },
          label = { Text("Custom currency symbol") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("settings_currency_input"),
        )
      }

      // Hourly Rate
      OutlinedTextField(
        value = rateText,
        onValueChange = { rateText = it },
        label = { Text("Standard Hourly Rate") },
        prefix = { Text(currency.ifBlank { "£" }) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_rate_input"),
      )

      // Time Format
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Time Format",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (use24Hour) "24-hour (e.g., 22:30)" else "12-hour (e.g., 10:30 PM)",
            style = MaterialTheme.typography.bodySmall,
            color = ledgerColors.subtleText,
          )
        }
        SingleChoiceSegmentedButtonRow {
          SegmentedButton(
            selected = !use24Hour,
            onClick = { use24Hour = false },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            icon = {},
          ) {
            Text("12h")
          }
          SegmentedButton(
            selected = use24Hour,
            onClick = { use24Hour = true },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            icon = {},
          ) {
            Text("24h")
          }
        }
      }

      // Theme Mode (System / Light / Dark)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "App Theme",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        SingleChoiceSegmentedButtonRow(
          modifier = Modifier.fillMaxWidth().testTag("settings_theme_selector")
        ) {
          AppThemeMode.entries.forEachIndexed { index, mode ->
            val label =
              when (mode) {
                AppThemeMode.SYSTEM -> "System"
                AppThemeMode.LIGHT -> "Light"
                AppThemeMode.DARK -> "Dark"
              }
            SegmentedButton(
              selected = themeMode == mode,
              onClick = { themeMode = mode },
              shape =
                SegmentedButtonDefaults.itemShape(
                  index = index,
                  count = AppThemeMode.entries.size,
                ),
              modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}"),
              icon = {},
            ) {
              Text(label)
            }
          }
        }
      }

      HorizontalDivider(color = ledgerColors.cardBorder)

      // Overtime Multiplier Configuration
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Overtime Multiplier",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Apply higher pay rate after threshold hours",
            style = MaterialTheme.typography.bodySmall,
            color = ledgerColors.subtleText,
          )
        }
        Switch(
          checked = overtimeEnabled,
          onCheckedChange = { overtimeEnabled = it },
          modifier = Modifier.testTag("settings_overtime_switch"),
        )
      }

      AnimatedVisibility(visible = overtimeEnabled) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
              selected = overtimeMode == OvertimeMode.PER_SHIFT,
              onClick = {
                overtimeMode = OvertimeMode.PER_SHIFT
                if (thresholdText == "160.0" || thresholdText == "160") thresholdText = "8.0"
              },
              shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
              icon = {},
            ) {
              Text("Per Shift")
            }
            SegmentedButton(
              selected = overtimeMode == OvertimeMode.MONTHLY_TOTAL,
              onClick = {
                overtimeMode = OvertimeMode.MONTHLY_TOTAL
                if (thresholdText == "8.0" || thresholdText == "8") thresholdText = "160.0"
              },
              shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
              icon = {},
            ) {
              Text("Monthly Total")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = thresholdText,
              onValueChange = { thresholdText = it },
              label = {
                Text(
                  if (overtimeMode == OvertimeMode.PER_SHIFT) "After hrs / shift"
                  else "After hrs / month"
                )
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = multiplierText,
              onValueChange = { multiplierText = it },
              label = { Text("Multiplier (e.g. 1.5)") },
              suffix = { Text("x") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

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
              PayrollSettings(
                currencySymbol = currency.trim().ifBlank { "£" },
                hourlyRate = parsedRate ?: 12.0,
                overtimeEnabled = overtimeEnabled,
                overtimeMode = overtimeMode,
                overtimeThresholdHours = parsedThreshold ?: 8.0,
                overtimeMultiplier = parsedMultiplier ?: 1.5,
                use24HourTime = use24Hour,
                themeMode = themeMode,
              )
            )
          },
          enabled = isValid,
          modifier = Modifier.weight(1.4f).height(50.dp).testTag("save_settings_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text("Save Settings")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportAndBackupSheet(
  monthTitle: String,
  hasShiftsInMonth: Boolean,
  totalStoredShifts: Int,
  onExportCsv: () -> Unit,
  onPrintPdf: () -> Unit,
  onBackupJson: () -> Unit,
  onRestoreJson: () -> Unit,
  onLoadSampleData: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ledgerColors = LocalLedgerColors.current

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column {
        Text(
          text = "Export, Print & Backup",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "$monthTitle · $totalStoredShifts total shifts synced to cloud",
          style = MaterialTheme.typography.bodySmall,
          color = ledgerColors.subtleText,
        )
      }

      ActionTile(
        icon = Icons.Outlined.Description,
        title = "Export to CSV / Excel",
        subtitle =
          if (hasShiftsInMonth) "Download $monthTitle timesheet as .csv"
          else "Log or load shifts in $monthTitle to export",
        enabled = hasShiftsInMonth,
        onClick = {
          onDismiss()
          onExportCsv()
        },
        modifier = Modifier.testTag("export_csv_button"),
      )

      ActionTile(
        icon = Icons.Outlined.Print,
        title = "Print / Save as PDF",
        subtitle =
          if (hasShiftsInMonth) "Clean employer-ready ledger report"
          else "Log or load shifts in $monthTitle to print",
        enabled = hasShiftsInMonth,
        onClick = {
          onDismiss()
          onPrintPdf()
        },
        modifier = Modifier.testTag("print_pdf_button"),
      )

      HorizontalDivider(color = ledgerColors.cardBorder)

      ActionTile(
        icon = Icons.Outlined.Backup,
        title = "Backup All Data (JSON)",
        subtitle = "Save all shifts & payroll settings to transfer between devices",
        enabled = true,
        onClick = {
          onDismiss()
          onBackupJson()
        },
        modifier = Modifier.testTag("backup_json_button"),
      )

      ActionTile(
        icon = Icons.Outlined.Restore,
        title = "Restore from JSON Backup",
        subtitle = "Import shifts and payroll settings from a backup file",
        enabled = true,
        onClick = {
          onDismiss()
          onRestoreJson()
        },
        modifier = Modifier.testTag("restore_json_button"),
      )

      if (!hasShiftsInMonth) {
        OutlinedButton(
          onClick = {
            onDismiss()
            onLoadSampleData()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text("Load Sample Shifts for $monthTitle")
        }
      }
    }
  }
}

@Composable
private fun ActionTile(
  icon: ImageVector,
  title: String,
  subtitle: String,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(14.dp),
    color =
      if (enabled) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color =
          if (enabled) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceVariant,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint =
            if (enabled) MaterialTheme.colorScheme.primary
            else ledgerColors.subtleText,
          modifier = Modifier.padding(10.dp).size(20.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color =
            if (enabled) MaterialTheme.colorScheme.onSurface
            else ledgerColors.subtleText,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = ledgerColors.subtleText,
        )
      }
    }
  }
}
