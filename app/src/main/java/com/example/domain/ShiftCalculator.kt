package com.example.domain

import com.example.data.JobColorPalette
import com.example.data.JobEntity
import com.example.data.OvertimeMode
import com.example.data.PayrollSettings
import com.example.data.ShiftEntity
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class LedgerEntry(
  val shift: ShiftEntity,
  val dayShort: String,
  val dayOfMonth: String,
  val formattedDate: String,
  val isOvernight: Boolean,
  val rawMinutes: Int,
  val netMinutes: Int,
  val dailyHours: Double,
  val regularHours: Double,
  val overtimeHours: Double,
  val runningTotalHours: Double,
  val earnedPay: Double,
  val runningTotalEarned: Double,
  val jobName: String = "Main Job",
  val jobColorHex: Long = 0xFF4F46E5L,
  val hourlyRateUsed: Double = 0.0,
)

data class MonthlySummary(
  val totalHours: Double = 0.0,
  val regularHours: Double = 0.0,
  val overtimeHours: Double = 0.0,
  val estimatedGrossPay: Double = 0.0,
  val totalShifts: Int = 0,
  val averageHoursPerShift: Double = 0.0,
)

data class DailyWorkloadPoint(
  val dayOfMonth: Int,
  val dateIso: String,
  val dayShort: String,
  val totalHours: Double,
  val regularHours: Double,
  val overtimeHours: Double,
  val earnedPay: Double,
  val shiftCount: Int,
)

data class MonthlyLedger(
  val entries: List<LedgerEntry> = emptyList(),
  val summary: MonthlySummary = MonthlySummary(),
)

object ShiftCalculator {
  private val dayNames = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
  private val monthNames =
    arrayOf(
      "January",
      "February",
      "March",
      "April",
      "May",
      "June",
      "July",
      "August",
      "September",
      "October",
      "November",
      "December",
    )
  private val shortMonthNames =
    arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

  private val hoursFormat = DecimalFormat("0.00", DecimalFormatSymbols(Locale.US))
  private val currencyFormat = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))

  fun currentYearMonth(): Pair<Int, Int> {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
  }

  fun todayIso(): String {
    val cal = Calendar.getInstance()
    return formatDateIso(
      cal.get(Calendar.YEAR),
      cal.get(Calendar.MONTH) + 1,
      cal.get(Calendar.DAY_OF_MONTH),
    )
  }

  fun formatDateIso(year: Int, month: Int, day: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

  fun parseDateIso(dateIso: String): Triple<Int, Int, Int>? {
    val parts = dateIso.split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null
    return Triple(y, m, d)
  }

  fun monthPrefix(year: Int, month: Int): String =
    String.format(Locale.US, "%04d-%02d", year, month)

  fun monthDisplayName(month: Int): String =
    monthNames.getOrElse(month - 1) { "Month $month" }

  fun shortMonthName(month: Int): String =
    shortMonthNames.getOrElse(month - 1) { "$month" }

  fun dayOfWeekShort(dateIso: String): String {
    val (y, m, d) = parseDateIso(dateIso) ?: return "---"
    val cal =
      Calendar.getInstance().apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, d)
      }
    val dow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
    return dayNames.getOrElse(dow - 1) { "---" }
  }

  fun formatDisplayDate(dateIso: String): String {
    val (_, m, d) = parseDateIso(dateIso) ?: return dateIso
    return "${shortMonthName(m)} $d"
  }

  fun daysInMonth(year: Int, month: Int): Int {
    val cal =
      Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
      }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  }

  fun isOvernight(startMinutes: Int, endMinutes: Int): Boolean = endMinutes < startMinutes

  fun rawDurationMinutes(startMinutes: Int, endMinutes: Int): Int {
    if (startMinutes == endMinutes) return 0
    return if (endMinutes > startMinutes) {
      endMinutes - startMinutes
    } else {
      (1440 - startMinutes) + endMinutes
    }
  }

  fun netDurationMinutes(startMinutes: Int, endMinutes: Int, breakMinutes: Int): Int {
    val raw = rawDurationMinutes(startMinutes, endMinutes)
    return max(0, raw - max(0, breakMinutes))
  }

  fun formatTime(minutes: Int, use24Hour: Boolean): String {
    val clamped = ((minutes % 1440) + 1440) % 1440
    val h = clamped / 60
    val m = clamped % 60
    return if (use24Hour) {
      String.format(Locale.US, "%02d:%02d", h, m)
    } else {
      val period = if (h < 12) "AM" else "PM"
      val h12 =
        when {
          h == 0 -> 12
          h > 12 -> h - 12
          else -> h
        }
      String.format(Locale.US, "%d:%02d %s", h12, m, period)
    }
  }

  fun formatHours(hours: Double): String = hoursFormat.format(hours)

  fun formatCurrency(amount: Double, symbol: String): String =
    "${symbol}${currencyFormat.format(amount)}"

  fun computeMonthlyLedger(
    allShifts: List<ShiftEntity>,
    year: Int,
    month: Int,
    settings: PayrollSettings,
    jobs: List<JobEntity> = emptyList(),
    selectedJobId: Long? = null,
  ): MonthlyLedger {
    val prefix = monthPrefix(year, month)
    val jobsById = jobs.associateBy { it.id }
    val defaultJob = jobs.firstOrNull { it.isDefault } ?: jobs.firstOrNull()
    val sorted =
      allShifts
        .filter { shift ->
          shift.dateIso.startsWith(prefix) &&
            (selectedJobId == null || shift.jobId == selectedJobId)
        }
        .sortedWith(
          compareBy<ShiftEntity>({ it.dateIso }, { it.startMinutes }, { it.id })
        )

    if (sorted.isEmpty()) return MonthlyLedger()

    var runningHours = 0.0
    var totalRegular = 0.0
    var totalOvertime = 0.0
    var totalPay = 0.0

    val entries =
      sorted.map { shift ->
        val raw = rawDurationMinutes(shift.startMinutes, shift.endMinutes)
        val net = netDurationMinutes(shift.startMinutes, shift.endMinutes, shift.breakMinutes)
        val dailyHours = net / 60.0
        val prevRunning = runningHours
        runningHours += dailyHours

        val (regHours, otHours) =
          if (!settings.overtimeEnabled) {
            dailyHours to 0.0
          } else {
            when (settings.overtimeMode) {
              OvertimeMode.PER_SHIFT -> {
                val threshold = settings.overtimeThresholdHours.coerceAtLeast(0.0)
                val reg = min(dailyHours, threshold)
                val ot = max(0.0, dailyHours - threshold)
                reg to ot
              }
              OvertimeMode.MONTHLY_TOTAL -> {
                val threshold = settings.overtimeThresholdHours.coerceAtLeast(0.0)
                val regBefore = min(prevRunning, threshold)
                val regAfter = min(runningHours, threshold)
                val reg = max(0.0, regAfter - regBefore)
                val ot = max(0.0, dailyHours - reg)
                reg to ot
              }
            }
          }

        val matchedJob = jobsById[shift.jobId] ?: defaultJob
        val effectiveRate = matchedJob?.hourlyRate ?: settings.hourlyRate
        val earned =
          (regHours * effectiveRate) +
            (otHours * effectiveRate * settings.overtimeMultiplier)

        totalRegular += regHours
        totalOvertime += otHours
        totalPay += earned

        val parsed = parseDateIso(shift.dateIso)
        val dayNum = parsed?.third?.toString()?.padStart(2, '0') ?: "--"

        LedgerEntry(
          shift = shift,
          dayShort = dayOfWeekShort(shift.dateIso),
          dayOfMonth = dayNum,
          formattedDate = formatDisplayDate(shift.dateIso),
          isOvernight = isOvernight(shift.startMinutes, shift.endMinutes),
          rawMinutes = raw,
          netMinutes = net,
          dailyHours = dailyHours,
          regularHours = regHours,
          overtimeHours = otHours,
          runningTotalHours = runningHours,
          earnedPay = earned,
          runningTotalEarned = totalPay,
          jobName = matchedJob?.name ?: "Main Job",
          jobColorHex = matchedJob?.colorHex ?: JobColorPalette.colors.first(),
          hourlyRateUsed = effectiveRate,
        )
      }

    val summary =
      MonthlySummary(
        totalHours = runningHours,
        regularHours = totalRegular,
        overtimeHours = totalOvertime,
        estimatedGrossPay = totalPay,
        totalShifts = entries.size,
        averageHoursPerShift = if (entries.isNotEmpty()) runningHours / entries.size else 0.0,
      )

    return MonthlyLedger(entries = entries, summary = summary)
  }

  fun computeDailyWorkloadForMonth(
    ledger: MonthlyLedger,
    year: Int,
    month: Int,
  ): List<DailyWorkloadPoint> {
    val totalDays = daysInMonth(year, month)
    val byDay = ledger.entries.groupBy { parseDateIso(it.shift.dateIso)?.third ?: -1 }
    return (1..totalDays).map { day ->
      val dateIso = formatDateIso(year, month, day)
      val dayEntries = byDay[day].orEmpty()
      DailyWorkloadPoint(
        dayOfMonth = day,
        dateIso = dateIso,
        dayShort = dayOfWeekShort(dateIso),
        totalHours = dayEntries.sumOf { it.dailyHours },
        regularHours = dayEntries.sumOf { it.regularHours },
        overtimeHours = dayEntries.sumOf { it.overtimeHours },
        earnedPay = dayEntries.sumOf { it.earnedPay },
        shiftCount = dayEntries.size,
      )
    }
  }

  fun createSampleShiftsForMonth(
    year: Int,
    month: Int,
    jobIds: List<Long> = listOf(1L),
  ): List<ShiftEntity> {
    val maxDay = daysInMonth(year, month)
    val safeJobIds = jobIds.ifEmpty { listOf(1L) }
    val templates =
      listOf(
        Triple(2, 9 * 60 to 17 * 60 + 30, 30 to "Regular"),
        Triple(3, 9 * 60 to 17 * 60, 30 to "Regular"),
        Triple(5, 13 * 60 to 21 * 60 + 30, 30 to "Regular"),
        Triple(6, 22 * 60 + 30 to 0 * 60 + 30, 0 to "Overnight"),
        Triple(9, 8 * 60 + 30 to 18 * 60, 30 to "Overtime"),
        Triple(11, 9 * 60 to 17 * 60, 30 to "Regular"),
        Triple(14, 10 * 60 to 16 * 60, 0 to "Extra Shift"),
        Triple(17, 22 * 60 to 6 * 60, 30 to "Night Shift"),
      )
    return templates
      .filter { it.first <= maxDay }
      .mapIndexed { index, (day, times, breakAndNote) ->
        ShiftEntity(
          dateIso = formatDateIso(year, month, day),
          startMinutes = times.first,
          endMinutes = times.second,
          breakMinutes = breakAndNote.first,
          note = breakAndNote.second,
          jobId = safeJobIds[index % safeJobIds.size],
        )
      }
  }
}
