package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PayrollSettings
import com.example.data.ShiftEntity
import com.example.domain.LedgerEntry
import com.example.domain.MonthlyLedger
import com.example.domain.ShiftCalculator
import com.example.ui.LedgerDisplayMode
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoCellStyle
import com.example.ui.theme.MonoMetricStyle

@Composable
fun LedgerSectionHeader(
  entryCount: Int,
  effectiveTableMode: Boolean,
  onToggleMode: (LedgerDisplayMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column {
      Text(
        text = "Shift Ledger",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text =
          if (entryCount == 0) "Chronological notebook view"
          else "$entryCount ${if (entryCount == 1) "entry" else "entries"} · Oldest to newest",
        style = MaterialTheme.typography.bodySmall,
        color = ledgerColors.subtleText,
      )
    }

    SingleChoiceSegmentedButtonRow {
      SegmentedButton(
        selected = !effectiveTableMode,
        onClick = { onToggleMode(LedgerDisplayMode.CARDS) },
        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
        modifier = Modifier.testTag("mode_cards_button"),
        icon = {},
      ) {
        Icon(
          imageVector = Icons.Outlined.ViewAgenda,
          contentDescription = "Card view",
          modifier = Modifier.size(16.dp),
        )
      }
      SegmentedButton(
        selected = effectiveTableMode,
        onClick = { onToggleMode(LedgerDisplayMode.TABLE) },
        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
        modifier = Modifier.testTag("mode_table_button"),
        icon = {},
      ) {
        Icon(
          imageVector = Icons.Outlined.TableRows,
          contentDescription = "Table view",
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
fun EmptyMonthLedgerCard(
  year: Int,
  month: Int,
  onAddShift: () -> Unit,
  onLoadSampleData: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_shifts_1796737877812),
        contentDescription = "Empty shift notebook illustration",
        modifier =
          Modifier.fillMaxWidth(0.78f)
            .height(170.dp)
            .clip(RoundedCornerShape(16.dp)),
        contentScale = ContentScale.Crop,
      )
      Spacer(modifier = Modifier.height(18.dp))
      Text(
        text = "No shifts in ${ShiftCalculator.monthDisplayName(month)} $year",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = stringResource(id = R.string.empty_shifts_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = ledgerColors.subtleText,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(20.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
      ) {
        Button(
          onClick = onAddShift,
          modifier = Modifier.height(48.dp).testTag("empty_log_shift_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(id = R.string.action_log_shift))
        }
        OutlinedButton(
          onClick = onLoadSampleData,
          modifier = Modifier.height(48.dp).testTag("load_sample_data_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            Icons.Outlined.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(id = R.string.action_load_sample))
        }
      }
    }
  }
}

@Composable
fun LedgerCardRow(
  entry: LedgerEntry,
  settings: PayrollSettings,
  onEdit: (ShiftEntity) -> Unit,
  onDelete: (ShiftEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val shift = entry.shift
  val timeRange =
    "${ShiftCalculator.formatTime(shift.startMinutes, settings.use24HourTime)} – ${
      ShiftCalculator.formatTime(shift.endMinutes, settings.use24HourTime)
    }"

  Surface(
    modifier = modifier.fillMaxWidth().testTag("shift_card_${shift.id}"),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Date & Day notebook badge
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.width(56.dp),
        ) {
          Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = entry.dayShort.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = entry.dayOfMonth,
              style = MonoMetricStyle,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Time, overnight, break & note
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = timeRange,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (entry.isOvernight) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = ledgerColors.overnightContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.NightsStay,
                    contentDescription = "Overnight shift",
                    tint = ledgerColors.overnightBadge,
                    modifier = Modifier.size(11.dp),
                  )
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = "+1d",
                    style = MaterialTheme.typography.labelSmall,
                    color = ledgerColors.overnightBadge,
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(4.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val jobColor = Color(entry.jobColorHex)
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = jobColor.copy(alpha = 0.14f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier.size(6.dp).clip(CircleShape).background(jobColor)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = entry.jobName,
                  style = MaterialTheme.typography.labelSmall,
                  color = jobColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (shift.note.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = shift.note,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (shift.breakMinutes > 0) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Outlined.Coffee,
                  contentDescription = null,
                  tint = ledgerColors.subtleText,
                  modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = "${shift.breakMinutes}m",
                  style = MaterialTheme.typography.bodySmall,
                  color = ledgerColors.subtleText,
                )
              }
            }
          }
        }

        // Actions
        Row {
          IconButton(
            onClick = { onEdit(shift) },
            modifier = Modifier.size(48.dp).testTag("edit_shift_${shift.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit shift",
              tint = ledgerColors.subtleText,
              modifier = Modifier.size(19.dp),
            )
          }
          IconButton(
            onClick = { onDelete(shift) },
            modifier = Modifier.size(48.dp).testTag("delete_shift_${shift.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete shift",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = ledgerColors.cardBorder)
      Spacer(modifier = Modifier.height(10.dp))

      // Bottom ledger metrics strip: Daily & Running Hours + Daily & Running Earned
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "DAILY HOURS",
              style = MaterialTheme.typography.labelSmall,
              color = ledgerColors.subtleText,
            )
            Text(
              text = "${ShiftCalculator.formatHours(entry.dailyHours)} hrs",
              style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = "RUNNING HOURS",
              style = MaterialTheme.typography.labelSmall,
              color = ledgerColors.subtleText,
            )
            Text(
              text = "Σ ${ShiftCalculator.formatHours(entry.runningTotalHours)} hrs",
              style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "EARNED",
              style = MaterialTheme.typography.labelSmall,
              color = ledgerColors.subtleText,
            )
            Text(
              text = ShiftCalculator.formatCurrency(entry.earnedPay, settings.currencySymbol),
              style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
              color = ledgerColors.payPositive,
            )
          }

          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = "RUNNING EARNED",
              style = MaterialTheme.typography.labelSmall,
              color = ledgerColors.subtleText,
            )
            Text(
              text =
                "Σ ${ShiftCalculator.formatCurrency(entry.runningTotalEarned, settings.currencySymbol)}",
              style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
              color = ledgerColors.payPositive,
            )
          }
        }
      }
    }
  }
}

@Composable
fun NotebookTimesheetTable(
  ledger: MonthlyLedger,
  settings: PayrollSettings,
  isWideScreen: Boolean,
  onEdit: (ShiftEntity) -> Unit,
  onDelete: (ShiftEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val scrollState = rememberScrollState()

  Surface(
    modifier = modifier.fillMaxWidth().testTag("timesheet_table"),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
  ) {
    Box(
      modifier =
        if (isWideScreen) Modifier.fillMaxWidth()
        else Modifier.fillMaxWidth().horizontalScroll(scrollState)
    ) {
      Column(
        modifier = if (isWideScreen) Modifier.fillMaxWidth() else Modifier.width(860.dp)
      ) {
        // Table Header
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(ledgerColors.tableHeaderBg)
              .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TableHeaderCell("Date & Day", Modifier.weight(1.05f))
          TableHeaderCell("Time (Start - End)", Modifier.weight(1.65f))
          TableHeaderCell("Daily Hrs", Modifier.weight(0.9f), TextAlign.End)
          TableHeaderCell("Running Hrs", Modifier.weight(1.0f), TextAlign.End)
          TableHeaderCell("Earned", Modifier.weight(0.95f), TextAlign.End)
          TableHeaderCell("Running Earned", Modifier.weight(1.1f), TextAlign.End)
          TableHeaderCell("Actions", Modifier.width(96.dp), TextAlign.Center)
        }

        HorizontalDivider(color = ledgerColors.cardBorder)

        ledger.entries.forEachIndexed { index, entry ->
          val s = entry.shift
          val rowBg =
            if (index % 2 == 1) ledgerColors.tableStripeBg else MaterialTheme.colorScheme.surface
          val timeRange =
            "${ShiftCalculator.formatTime(s.startMinutes, settings.use24HourTime)} - ${
              ShiftCalculator.formatTime(s.endMinutes, settings.use24HourTime)
            }"

          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(rowBg)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // Date & Day
            Column(modifier = Modifier.weight(1.05f)) {
              Text(
                text = entry.formattedDate,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = entry.dayShort,
                style = MaterialTheme.typography.bodySmall,
                color = ledgerColors.subtleText,
              )
            }

            // Time & tags
            Column(modifier = Modifier.weight(1.65f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = timeRange,
                  style = MonoCellStyle,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                )
                if (entry.isOvernight) {
                  Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = ledgerColors.overnightContainer,
                  ) {
                    Text(
                      text = "+1d",
                      style = MaterialTheme.typography.labelSmall,
                      color = ledgerColors.overnightBadge,
                      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                  }
                }
              }
              val subParts =
                listOfNotNull(
                  entry.jobName,
                  s.note.takeIf { it.isNotBlank() },
                  if (s.breakMinutes > 0) "${s.breakMinutes}m break" else null,
                )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(7.dp)
                      .clip(CircleShape)
                      .background(Color(entry.jobColorHex))
                )
                Text(
                  text = subParts.joinToString(" · "),
                  style = MaterialTheme.typography.bodySmall,
                  color = ledgerColors.subtleText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            // Daily Hours
            Text(
              text = "${ShiftCalculator.formatHours(entry.dailyHours)}h",
              style = MonoCellStyle,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.End,
              modifier = Modifier.weight(0.9f),
            )

            // Running Total Hours
            Text(
              text = "${ShiftCalculator.formatHours(entry.runningTotalHours)}h",
              style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.End,
              modifier = Modifier.weight(1.0f),
            )

            // Earned
            Text(
              text = ShiftCalculator.formatCurrency(entry.earnedPay, settings.currencySymbol),
              style = MonoCellStyle,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.End,
              modifier = Modifier.weight(0.95f),
            )

            // Running Earned Total
            Text(
              text =
                ShiftCalculator.formatCurrency(entry.runningTotalEarned, settings.currencySymbol),
              style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
              color = ledgerColors.payPositive,
              textAlign = TextAlign.End,
              modifier = Modifier.weight(1.1f),
            )

            // Actions
            Row(
              modifier = Modifier.width(96.dp),
              horizontalArrangement = Arrangement.Center,
            ) {
              IconButton(
                onClick = { onEdit(s) },
                modifier = Modifier.size(48.dp).testTag("table_edit_shift_${s.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Edit,
                  contentDescription = "Edit shift",
                  tint = ledgerColors.subtleText,
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(
                onClick = { onDelete(s) },
                modifier = Modifier.size(48.dp).testTag("table_delete_shift_${s.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteOutline,
                  contentDescription = "Delete shift",
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
          HorizontalDivider(color = ledgerColors.cardBorder.copy(alpha = 0.6f))
        }

        // Grand Total Footer
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
              .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "TOTAL",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1.05f),
          )
          Text(
            text = "${ledger.summary.totalShifts} shifts",
            style = MaterialTheme.typography.bodySmall,
            color = ledgerColors.subtleText,
            modifier = Modifier.weight(1.65f),
          )
          Text(
            text = "${ShiftCalculator.formatHours(ledger.summary.totalHours)}h",
            style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.9f),
          )
          Text(
            text = "${ShiftCalculator.formatHours(ledger.summary.totalHours)}h",
            style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.0f),
          )
          Text(
            text =
              ShiftCalculator.formatCurrency(
                ledger.summary.estimatedGrossPay,
                settings.currencySymbol,
              ),
            style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.95f),
          )
          Text(
            text =
              ShiftCalculator.formatCurrency(
                ledger.summary.estimatedGrossPay,
                settings.currencySymbol,
              ),
            style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
            color = ledgerColors.payPositive,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.1f),
          )
          Spacer(modifier = Modifier.width(96.dp))
        }
      }
    }
  }
}

@Composable
private fun TableHeaderCell(
  text: String,
  modifier: Modifier = Modifier,
  align: TextAlign = TextAlign.Start,
) {
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = LocalLedgerColors.current.subtleText,
    textAlign = align,
    modifier = modifier,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}
