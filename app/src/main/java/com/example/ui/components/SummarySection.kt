package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.JobEntity
import com.example.data.PayrollSettings
import com.example.domain.MonthlySummary
import com.example.domain.ShiftCalculator
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoMetricStyle

@Composable
fun PeriodAndRateHeader(
  selectedYear: Int,
  selectedMonth: Int,
  availableYears: List<Int>,
  settings: PayrollSettings,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onSelectMonthYear: (Int, Int) -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  var showPeriodMenu by remember { mutableStateOf(false) }

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Month & Year selector pill
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, ledgerColors.cardBorder),
      tonalElevation = 1.dp,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onPreviousMonth,
          modifier = Modifier.size(48.dp).testTag("prev_month_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = "Previous month",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }

        Box {
          Row(
            modifier =
              Modifier.clickable { showPeriodMenu = true }
                .padding(horizontal = 8.dp, vertical = 12.dp)
                .testTag("month_year_dropdown_trigger"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.CalendarMonth,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "${ShiftCalculator.monthDisplayName(selectedMonth)} $selectedYear",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
              imageVector = Icons.Outlined.KeyboardArrowDown,
              contentDescription = "Select month and year",
              tint = ledgerColors.subtleText,
              modifier = Modifier.size(18.dp),
            )
          }

          DropdownMenu(
            expanded = showPeriodMenu,
            onDismissRequest = { showPeriodMenu = false },
            modifier = Modifier.height(340.dp),
          ) {
            availableYears.forEach { year ->
              Text(
                text = year.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
              (1..12).forEach { month ->
                val isSelected = year == selectedYear && month == selectedMonth
                DropdownMenuItem(
                  text = {
                    Text(
                      text = "${ShiftCalculator.monthDisplayName(month)} $year",
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                    )
                  },
                  onClick = {
                    onSelectMonthYear(year, month)
                    showPeriodMenu = false
                  },
                )
              }
              HorizontalDivider(color = ledgerColors.cardBorder)
            }
          }
        }

        IconButton(
          onClick = onNextMonth,
          modifier = Modifier.size(48.dp).testTag("next_month_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Next month",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(8.dp))

    // Quick Hourly Rate Pill (opens Settings)
    Surface(
      onClick = onOpenSettings,
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.primaryContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
      modifier = Modifier.testTag("quick_rate_button"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Outlined.Tune,
          contentDescription = "Edit hourly rate",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text =
            "${ShiftCalculator.formatCurrency(settings.hourlyRate, settings.currencySymbol)}/hr",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
fun JobFilterRow(
  jobs: List<JobEntity>,
  selectedJobId: Long?,
  settings: PayrollSettings,
  onSelectJob: (Long?) -> Unit,
  onManageJobs: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  LazyRow(
    modifier = modifier.fillMaxWidth().testTag("job_filter_row"),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item(key = "all_jobs") {
      val selected = selectedJobId == null
      Surface(
        onClick = { onSelectJob(null) },
        shape = RoundedCornerShape(12.dp),
        color =
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.surface,
        border =
          BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else ledgerColors.cardBorder,
          ),
        modifier = Modifier.height(40.dp).testTag("job_chip_all"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "All Jobs",
            style = MaterialTheme.typography.labelLarge,
            color =
              if (selected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    items(jobs, key = { it.id }) { job ->
      val selected = selectedJobId == job.id
      val jobColor = Color(job.colorHex)
      Surface(
        onClick = { onSelectJob(job.id) },
        shape = RoundedCornerShape(12.dp),
        color =
          if (selected) jobColor.copy(alpha = 0.16f)
          else MaterialTheme.colorScheme.surface,
        border =
          BorderStroke(
            1.dp,
            if (selected) jobColor else ledgerColors.cardBorder,
          ),
        modifier = Modifier.height(40.dp).testTag("job_chip_${job.id}"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.size(9.dp).clip(CircleShape).background(jobColor)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              "${job.name} · ${ShiftCalculator.formatCurrency(job.hourlyRate, settings.currencySymbol)}/h",
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) jobColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
          )
        }
      }
    }

    item(key = "manage_jobs") {
      Surface(
        onClick = onManageJobs,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, ledgerColors.cardBorder),
        modifier = Modifier.height(40.dp).testTag("manage_jobs_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.WorkOutline,
            contentDescription = "Manage jobs and clients",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Manage Jobs",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
fun SummaryCardsGrid(
  summary: MonthlySummary,
  settings: PayrollSettings,
  isWideScreen: Boolean,
  selectedJob: JobEntity? = null,
  totalJobsCount: Int = 1,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val hoursSubtitle =
    if (settings.overtimeEnabled && summary.overtimeHours > 0.0) {
      "${ShiftCalculator.formatHours(summary.regularHours)}h reg · ${ShiftCalculator.formatHours(summary.overtimeHours)}h OT"
    } else {
      "Cumulative period hours"
    }
  val paySubtitle =
    when {
      settings.overtimeEnabled -> "${settings.overtimeMultiplier}x OT enabled"
      selectedJob != null ->
        "${selectedJob.name} @ ${ShiftCalculator.formatCurrency(selectedJob.hourlyRate, settings.currencySymbol)}/hr"
      totalJobsCount > 1 -> "Across $totalJobsCount jobs/clients"
      else -> "@ ${ShiftCalculator.formatCurrency(settings.hourlyRate, settings.currencySymbol)}/hr"
    }

  if (isWideScreen) {
    Row(
      modifier = modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SummaryMetricCard(
        title = "Total Hours",
        value = "${ShiftCalculator.formatHours(summary.totalHours)}h",
        subtitle = hoursSubtitle,
        icon = Icons.Outlined.AccessTime,
        accentColor = MaterialTheme.colorScheme.primary,
        accentContainer = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.weight(1f).testTag("summary_total_hours"),
      )
      SummaryMetricCard(
        title = "Est. Gross Pay",
        value = ShiftCalculator.formatCurrency(summary.estimatedGrossPay, settings.currencySymbol),
        subtitle = paySubtitle,
        icon = Icons.Outlined.AccountBalanceWallet,
        accentColor = ledgerColors.payPositive,
        accentContainer = ledgerColors.payPositiveContainer,
        valueColor = ledgerColors.payPositive,
        modifier = Modifier.weight(1f).testTag("summary_gross_pay"),
      )
      SummaryMetricCard(
        title = "Total Shifts",
        value = summary.totalShifts.toString(),
        subtitle = if (summary.totalShifts == 1) "1 shift logged" else "${summary.totalShifts} shifts logged",
        icon = Icons.Outlined.EventAvailable,
        accentColor = MaterialTheme.colorScheme.primary,
        accentContainer = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.weight(1f).testTag("summary_total_shifts"),
      )
      SummaryMetricCard(
        title = "Avg / Shift",
        value = "${ShiftCalculator.formatHours(summary.averageHoursPerShift)}h",
        subtitle = "Net paid average",
        icon = Icons.Outlined.TrendingUp,
        accentColor = ledgerColors.overtimeAccent,
        accentContainer = ledgerColors.overtimeContainer,
        modifier = Modifier.weight(1f).testTag("summary_avg_hours"),
      )
    }
  } else {
    Column(
      modifier = modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SummaryMetricCard(
          title = "Total Hours",
          value = "${ShiftCalculator.formatHours(summary.totalHours)}h",
          subtitle = hoursSubtitle,
          icon = Icons.Outlined.AccessTime,
          accentColor = MaterialTheme.colorScheme.primary,
          accentContainer = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.weight(1f).testTag("summary_total_hours"),
        )
        SummaryMetricCard(
          title = "Est. Gross Pay",
          value =
            ShiftCalculator.formatCurrency(summary.estimatedGrossPay, settings.currencySymbol),
          subtitle = paySubtitle,
          icon = Icons.Outlined.AccountBalanceWallet,
          accentColor = ledgerColors.payPositive,
          accentContainer = ledgerColors.payPositiveContainer,
          valueColor = ledgerColors.payPositive,
          modifier = Modifier.weight(1f).testTag("summary_gross_pay"),
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SummaryMetricCard(
          title = "Total Shifts",
          value = summary.totalShifts.toString(),
          subtitle = if (summary.totalShifts == 1) "1 logged entry" else "Logged entries",
          icon = Icons.Outlined.EventAvailable,
          accentColor = MaterialTheme.colorScheme.primary,
          accentContainer = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.weight(1f).testTag("summary_total_shifts"),
        )
        SummaryMetricCard(
          title = "Avg / Shift",
          value = "${ShiftCalculator.formatHours(summary.averageHoursPerShift)}h",
          subtitle = "Net paid average",
          icon = Icons.Outlined.TrendingUp,
          accentColor = ledgerColors.overtimeAccent,
          accentContainer = ledgerColors.overtimeContainer,
          modifier = Modifier.weight(1f).testTag("summary_avg_hours"),
        )
      }
    }
  }
}

@Composable
private fun SummaryMetricCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  accentContainer: Color,
  modifier: Modifier = Modifier,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  val ledgerColors = LocalLedgerColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = ledgerColors.subtleText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = accentContainer,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.padding(6.dp).size(16.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = value,
        style = MonoMetricStyle,
        color = valueColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = ledgerColors.subtleText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
