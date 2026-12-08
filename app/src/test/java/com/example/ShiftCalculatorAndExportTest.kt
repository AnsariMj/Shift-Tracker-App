package com.example

import com.example.data.AppThemeMode
import com.example.data.JobEntity
import com.example.data.OvertimeMode
import com.example.data.PayrollSettings
import com.example.data.ShiftEntity
import com.example.domain.ShiftCalculator
import com.example.export.ExportHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShiftCalculatorAndExportTest {

  @Test
  fun overnightShiftCalculationHandlesMidnightCrossingAndBreak() {
    val start = 22 * 60 + 30 // 10:30 PM
    val end = 0 * 60 + 30 // 12:30 AM
    assertTrue(ShiftCalculator.isOvernight(start, end))
    assertEquals(120, ShiftCalculator.rawDurationMinutes(start, end))
    assertEquals(120, ShiftCalculator.netDurationMinutes(start, end, 0))
    assertEquals(90, ShiftCalculator.netDurationMinutes(start, end, 30))
  }

  @Test
  fun monthlyLedgerComputesChronologicalRunningTotalsAndOvertime() {
    val shifts =
      listOf(
        ShiftEntity(
          id = 2,
          dateIso = "2026-12-05",
          startMinutes = 9 * 60,
          endMinutes = 19 * 60, // 10h gross
          breakMinutes = 0,
          note = "Long day",
        ),
        ShiftEntity(
          id = 1,
          dateIso = "2026-12-02",
          startMinutes = 9 * 60,
          endMinutes = 17 * 60 + 30, // 8.5h gross
          breakMinutes = 30, // 8.0h net
          note = "Regular",
        ),
      )

    val settings =
      PayrollSettings(
        currencySymbol = "£",
        hourlyRate = 10.0,
        overtimeEnabled = true,
        overtimeMode = OvertimeMode.PER_SHIFT,
        overtimeThresholdHours = 8.0,
        overtimeMultiplier = 1.5,
      )

    val ledger = ShiftCalculator.computeMonthlyLedger(shifts, 2026, 12, settings)
    assertEquals(2, ledger.entries.size)
    // First chronologically is Dec 02
    assertEquals("2026-12-02", ledger.entries[0].shift.dateIso)
    assertEquals(8.0, ledger.entries[0].dailyHours, 0.001)
    assertEquals(8.0, ledger.entries[0].runningTotalHours, 0.001)
    assertEquals(80.0, ledger.entries[0].earnedPay, 0.001)
    assertEquals(80.0, ledger.entries[0].runningTotalEarned, 0.001)

    // Second chronologically is Dec 05 (8h * 10 + 2h * 15 = 110)
    assertEquals("2026-12-05", ledger.entries[1].shift.dateIso)
    assertEquals(10.0, ledger.entries[1].dailyHours, 0.001)
    assertEquals(18.0, ledger.entries[1].runningTotalHours, 0.001)
    assertEquals(110.0, ledger.entries[1].earnedPay, 0.001)
    assertEquals(190.0, ledger.entries[1].runningTotalEarned, 0.001)

    assertEquals(18.0, ledger.summary.totalHours, 0.001)
    assertEquals(190.0, ledger.summary.estimatedGrossPay, 0.001)
    assertEquals(9.0, ledger.summary.averageHoursPerShift, 0.001)
  }

  @Test
  fun backupJsonRoundTripPreservesShiftsAndSettings() {
    val shifts = ShiftCalculator.createSampleShiftsForMonth(2026, 12)
    val settings =
      PayrollSettings(
        currencySymbol = "$",
        hourlyRate = 24.5,
        overtimeEnabled = true,
        overtimeMode = OvertimeMode.MONTHLY_TOTAL,
        overtimeThresholdHours = 160.0,
        overtimeMultiplier = 1.5,
        use24HourTime = true,
        themeMode = AppThemeMode.DARK,
      )

    val jobs =
      listOf(
        JobEntity(id = 1L, name = "Main Job", hourlyRate = 24.5, isDefault = true),
        JobEntity(id = 2L, name = "Freelance", hourlyRate = 40.0),
      )

    val json = ExportHelper.serializeBackupJson(shifts, settings, jobs)
    val restored = ExportHelper.deserializeBackupJson(json)

    assertEquals(shifts.size, restored.shifts.size)
    assertEquals(2, restored.jobs.size)
    assertEquals("Freelance", restored.jobs[1].name)
    assertEquals(40.0, restored.jobs[1].hourlyRate, 0.001)
    assertEquals("$", restored.settings.currencySymbol)
    assertEquals(24.5, restored.settings.hourlyRate, 0.001)
    assertTrue(restored.settings.use24HourTime)
    assertEquals(OvertimeMode.MONTHLY_TOTAL, restored.settings.overtimeMode)
    assertEquals(AppThemeMode.DARK, restored.settings.themeMode)
  }

  @Test
  fun csvExportIncludesHeaderRowsAndRunningTotal() {
    val shifts =
      listOf(
        ShiftEntity(
          id = 1,
          dateIso = "2026-12-01",
          startMinutes = 22 * 60 + 30,
          endMinutes = 30,
          breakMinutes = 0,
          note = "Night, Cover",
        )
      )
    val settings = PayrollSettings(currencySymbol = "£", hourlyRate = 12.0)
    val ledger = ShiftCalculator.computeMonthlyLedger(shifts, 2026, 12, settings)
    val csv = ExportHelper.buildCsvContent(ledger, 2026, 12, settings)

    assertTrue(csv.contains("\"Night, Cover\""))
    assertTrue(csv.contains("Yes (+1d)"))
    assertTrue(csv.contains("2.00"))
    assertTrue(csv.contains("24.00"))
    assertFalse(csv.isBlank())
  }

  @Test
  fun computeDailyWorkloadForMonthAggregatesSameDayShifts() {
    val shifts =
      listOf(
        ShiftEntity(
          id = 1,
          dateIso = "2026-12-08",
          startMinutes = 9 * 60,
          endMinutes = 13 * 60,
          breakMinutes = 0,
        ),
        ShiftEntity(
          id = 2,
          dateIso = "2026-12-08",
          startMinutes = 14 * 60,
          endMinutes = 18 * 60,
          breakMinutes = 30,
        ),
      )
    val settings = PayrollSettings(hourlyRate = 10.0)
    val ledger = ShiftCalculator.computeMonthlyLedger(shifts, 2026, 12, settings)
    val points = ShiftCalculator.computeDailyWorkloadForMonth(ledger, 2026, 12)

    assertEquals(31, points.size)
    val dec8 = points[7]
    assertEquals(8, dec8.dayOfMonth)
    assertEquals(2, dec8.shiftCount)
    assertEquals(7.5, dec8.totalHours, 0.001)
    assertEquals(75.0, dec8.earnedPay, 0.001)
    assertEquals(0.0, points[0].totalHours, 0.001)
  }

  @Test
  fun multiJobLedgerAppliesPerJobRatesAndFiltersCleanly() {
    val jobs =
      listOf(
        JobEntity(id = 1L, name = "Main Job", hourlyRate = 10.0, isDefault = true),
        JobEntity(id = 2L, name = "Client X", hourlyRate = 25.0),
      )
    val shifts =
      listOf(
        ShiftEntity(
          id = 1L,
          dateIso = "2026-12-01",
          startMinutes = 9 * 60,
          endMinutes = 13 * 60, // 4h @ 10 = 40
          jobId = 1L,
        ),
        ShiftEntity(
          id = 2L,
          dateIso = "2026-12-02",
          startMinutes = 14 * 60,
          endMinutes = 18 * 60, // 4h @ 25 = 100
          jobId = 2L,
        ),
      )
    val settings = PayrollSettings(hourlyRate = 10.0)

    val combined = ShiftCalculator.computeMonthlyLedger(shifts, 2026, 12, settings, jobs, null)
    assertEquals(2, combined.entries.size)
    assertEquals(40.0, combined.entries[0].runningTotalEarned, 0.001)
    assertEquals(140.0, combined.entries[1].runningTotalEarned, 0.001)
    assertEquals("Client X", combined.entries[1].jobName)

    val filteredClient = ShiftCalculator.computeMonthlyLedger(shifts, 2026, 12, settings, jobs, 2L)
    assertEquals(1, filteredClient.entries.size)
    assertEquals(100.0, filteredClient.summary.estimatedGrossPay, 0.001)
  }
}
