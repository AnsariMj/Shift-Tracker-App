package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PayrollSettings
import com.example.domain.DailyWorkloadPoint
import com.example.domain.ShiftCalculator
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoCellStyle
import kotlin.math.ceil
import kotlin.math.max

@Composable
fun WorkloadBarChartCard(
  dailyPoints: List<DailyWorkloadPoint>,
  year: Int,
  month: Int,
  settings: PayrollSettings,
  modifier: Modifier = Modifier,
) {
  if (dailyPoints.isEmpty()) return

  val ledgerColors = LocalLedgerColors.current
  val peakPoint = remember(dailyPoints) { dailyPoints.maxByOrNull { it.totalHours } }
  val defaultSelectedDay =
    remember(dailyPoints) {
      peakPoint?.takeIf { it.totalHours > 0.0 }?.dayOfMonth ?: dailyPoints.first().dayOfMonth
    }
  var selectedDay by remember(year, month, dailyPoints) { mutableStateOf(defaultSelectedDay) }
  val selectedPoint = dailyPoints.firstOrNull { it.dayOfMonth == selectedDay } ?: dailyPoints.first()

  val maxHoursRaw = dailyPoints.maxOfOrNull { it.totalHours } ?: 8.0
  val yAxisMax = remember(maxHoursRaw) {
    val padded = max(8.0, maxHoursRaw)
    (ceil(padded / 4.0) * 4.0).coerceAtLeast(8.0)
  }

  val primaryColor = MaterialTheme.colorScheme.primary
  val overtimeColor = ledgerColors.overtimeAccent
  val mutedTrackColor = MaterialTheme.colorScheme.surfaceVariant
  val gridLineColor = ledgerColors.cardBorder
  val selectedHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)

  Surface(
    modifier = modifier.fillMaxWidth().testTag("dashboard_workload_chart"),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      // Header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Icon(
              imageVector = Icons.Outlined.BarChart,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(6.dp).size(18.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "Daily Workload",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Hours per day · ${ShiftCalculator.monthDisplayName(month)} $year",
              style = MaterialTheme.typography.bodySmall,
              color = ledgerColors.subtleText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (peakPoint != null && peakPoint.totalHours > 0.0) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text =
                "Peak ${ShiftCalculator.formatHours(peakPoint.totalHours)}h (Day ${peakPoint.dayOfMonth})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Selected day inspection bar
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        AnimatedContent(targetState = selectedPoint, label = "selected_day_detail") { point ->
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text =
                "${point.dayShort}, ${ShiftCalculator.shortMonthName(month)} ${point.dayOfMonth}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (point.totalHours > 0.0) {
              Text(
                text =
                  "${ShiftCalculator.formatHours(point.totalHours)} hrs · ${
                    ShiftCalculator.formatCurrency(point.earnedPay, settings.currencySymbol)
                  }",
                style = MonoCellStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
            } else {
              Text(
                text = "Off / No shift logged",
                style = MaterialTheme.typography.bodySmall,
                color = ledgerColors.subtleText,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Bar chart with Y-axis labels + interactive Canvas
      Row(
        modifier = Modifier.fillMaxWidth().height(156.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        // Y-axis ticks
        Column(
          modifier = Modifier.width(34.dp).height(156.dp),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          val steps = listOf(yAxisMax, yAxisMax * 0.5, 0.0)
          steps.forEach { tick ->
            Text(
              text = "${tick.toInt()}h",
              style = MaterialTheme.typography.labelSmall,
              color = ledgerColors.subtleText,
              textAlign = TextAlign.End,
              modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
            )
          }
        }

        // Bars Canvas
        Box(
          modifier =
            Modifier.weight(1f)
              .height(156.dp)
              .pointerInput(dailyPoints) {
                detectTapGestures { offset ->
                  if (size.width > 0 && dailyPoints.isNotEmpty()) {
                    val slotWidth = size.width.toFloat() / dailyPoints.size
                    val index = (offset.x / slotWidth).toInt().coerceIn(0, dailyPoints.lastIndex)
                    selectedDay = dailyPoints[index].dayOfMonth
                  }
                }
              }
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val count = dailyPoints.size
            if (count == 0) return@Canvas

            val chartHeight = size.height
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.62f).coerceIn(4.dp.toPx(), 18.dp.toPx())
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

            // Horizontal gridlines (0%, 50%, 100%)
            listOf(0f, 0.5f, 1f).forEach { fraction ->
              val y = chartHeight * fraction
              drawLine(
                color = gridLineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (fraction < 1f) dashEffect else null,
              )
            }

            dailyPoints.forEachIndexed { index, point ->
              val slotLeft = index * slotWidth
              val barLeft = slotLeft + (slotWidth - barWidth) / 2f

              // Selection highlight column
              if (point.dayOfMonth == selectedDay) {
                drawRoundRect(
                  color = selectedHighlightColor,
                  topLeft = Offset(slotLeft, 0f),
                  size = Size(slotWidth, chartHeight),
                  cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
              }

              // Subtle background slot dot for zero-hour days
              if (point.totalHours <= 0.0) {
                val trackHeight = 3.dp.toPx()
                drawRoundRect(
                  color = mutedTrackColor,
                  topLeft = Offset(barLeft, chartHeight - trackHeight),
                  size = Size(barWidth, trackHeight),
                  cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
              } else {
                val totalFraction = (point.totalHours / yAxisMax).toFloat().coerceIn(0.04f, 1f)
                val totalBarHeight = chartHeight * totalFraction
                val topY = chartHeight - totalBarHeight
                val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                if (point.overtimeHours > 0.0 && settings.overtimeEnabled) {
                  val otFraction =
                    (point.overtimeHours / point.totalHours).toFloat().coerceIn(0f, 1f)
                  val otHeight = totalBarHeight * otFraction
                  val regHeight = totalBarHeight - otHeight

                  // Regular portion
                  if (regHeight > 0f) {
                    drawRoundRect(
                      color = primaryColor,
                      topLeft = Offset(barLeft, topY + otHeight),
                      size = Size(barWidth, regHeight),
                      cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                  }
                  // Overtime top cap
                  drawRoundRect(
                    color = overtimeColor,
                    topLeft = Offset(barLeft, topY),
                    size = Size(barWidth, otHeight.coerceAtLeast(3.dp.toPx())),
                    cornerRadius = radius,
                  )
                } else {
                  drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(barLeft, topY),
                    size = Size(barWidth, totalBarHeight),
                    cornerRadius = radius,
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // X-axis day markers (1, 5, 10, 15, 20, 25, end)
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 34.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val lastDay = dailyPoints.last().dayOfMonth
        val labels = listOf(1, 5, 10, 15, 20, 25, lastDay).distinct()
        labels.forEach { day ->
          Text(
            text = day.toString(),
            style = MaterialTheme.typography.labelSmall,
            color =
              if (day == selectedDay) MaterialTheme.colorScheme.primary
              else ledgerColors.subtleText,
          )
        }
      }

      if (settings.overtimeEnabled) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LegendDot(color = primaryColor, label = "Regular hours")
          LegendDot(color = overtimeColor, label = "Overtime (${settings.overtimeMultiplier}x)")
        }
      }
    }
  }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Surface(
      shape = CircleShape,
      color = color,
      modifier = Modifier.size(8.dp),
    ) {}
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = LocalLedgerColors.current.subtleText,
    )
  }
}
