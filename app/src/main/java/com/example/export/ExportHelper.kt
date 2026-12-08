package com.example.export

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.AppThemeMode
import com.example.data.JobColorPalette
import com.example.data.JobEntity
import com.example.data.OvertimeMode
import com.example.data.PayrollSettings
import com.example.data.ShiftEntity
import com.example.domain.MonthlyLedger
import com.example.domain.ShiftCalculator
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
  val shifts: List<ShiftEntity>,
  val settings: PayrollSettings,
  val jobs: List<JobEntity> = emptyList(),
)

object ExportHelper {

  private fun csvEscape(value: String): String {
    val needsQuotes =
      value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
    return if (needsQuotes) {
      "\"${value.replace("\"", "\"\"")}\""
    } else {
      value
    }
  }

  private fun htmlEscape(value: String): String =
    value
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")

  fun buildCsvContent(
    ledger: MonthlyLedger,
    year: Int,
    month: Int,
    settings: PayrollSettings,
    activeJobFilterName: String = "All Jobs",
  ): String {
    val sb = StringBuilder()
    sb.append('\uFEFF')
    sb.appendLine(
      "Shift Tracker Timesheet - ${ShiftCalculator.monthDisplayName(month)} $year ($activeJobFilterName)"
    )
    sb.appendLine(
      "Filter,${csvEscape(activeJobFilterName)},Overtime,${
        if (settings.overtimeEnabled) "${settings.overtimeMultiplier}x after ${ShiftCalculator.formatHours(settings.overtimeThresholdHours)}h (${settings.overtimeMode.name})" else "Disabled"
      }"
    )
    sb.appendLine()
    sb.appendLine(
      listOf(
          "Date",
          "Day",
          "Job / Client",
          "Rate (${settings.currencySymbol}/hr)",
          "Start Time",
          "End Time",
          "Overnight",
          "Break (mins)",
          "Notes / Tag",
          "Daily Hours",
          "Running Total Hours",
          "Earned (${settings.currencySymbol})",
          "Running Total Earned (${settings.currencySymbol})",
        )
        .joinToString(",") { csvEscape(it) }
    )

    for (entry in ledger.entries) {
      val s = entry.shift
      val row =
        listOf(
            s.dateIso,
            entry.dayShort,
            entry.jobName,
            String.format(Locale.US, "%.2f", entry.hourlyRateUsed),
            ShiftCalculator.formatTime(s.startMinutes, settings.use24HourTime),
            ShiftCalculator.formatTime(s.endMinutes, settings.use24HourTime),
            if (entry.isOvernight) "Yes (+1d)" else "No",
            s.breakMinutes.toString(),
            s.note,
            ShiftCalculator.formatHours(entry.dailyHours),
            ShiftCalculator.formatHours(entry.runningTotalHours),
            String.format(Locale.US, "%.2f", entry.earnedPay),
            String.format(Locale.US, "%.2f", entry.runningTotalEarned),
          )
          .joinToString(",") { csvEscape(it) }
      sb.appendLine(row)
    }

    sb.appendLine()
    sb.appendLine(
      listOf(
          "TOTAL",
          "${ledger.summary.totalShifts} shifts",
          activeJobFilterName,
          "",
          "",
          "",
          "",
          "",
          "Avg ${ShiftCalculator.formatHours(ledger.summary.averageHoursPerShift)} h/shift",
          ShiftCalculator.formatHours(ledger.summary.totalHours),
          ShiftCalculator.formatHours(ledger.summary.totalHours),
          String.format(Locale.US, "%.2f", ledger.summary.estimatedGrossPay),
          String.format(Locale.US, "%.2f", ledger.summary.estimatedGrossPay),
        )
        .joinToString(",") { csvEscape(it) }
    )

    return sb.toString()
  }

  fun buildPrintableHtml(
    ledger: MonthlyLedger,
    year: Int,
    month: Int,
    settings: PayrollSettings,
    activeJobFilterName: String = "All Jobs",
  ): String {
    val monthTitle = "${ShiftCalculator.monthDisplayName(month)} $year"
    val grossStr =
      ShiftCalculator.formatCurrency(ledger.summary.estimatedGrossPay, settings.currencySymbol)
    val totalHrsStr = ShiftCalculator.formatHours(ledger.summary.totalHours)
    val avgHrsStr = ShiftCalculator.formatHours(ledger.summary.averageHoursPerShift)

    val rowsHtml =
      ledger.entries.joinToString("\n") { entry ->
        val s = entry.shift
        val timeRange =
          "${ShiftCalculator.formatTime(s.startMinutes, settings.use24HourTime)} - ${ShiftCalculator.formatTime(s.endMinutes, settings.use24HourTime)}" +
            (if (entry.isOvernight) " <span class='badge'>+1d</span>" else "")
        val breakText = if (s.breakMinutes > 0) "${s.breakMinutes}m break" else ""
        val rateText =
          "${ShiftCalculator.formatCurrency(entry.hourlyRateUsed, settings.currencySymbol)}/hr"
        val noteText =
          listOfNotNull(
              htmlEscape(entry.jobName),
              rateText,
              s.note.takeIf { it.isNotBlank() }?.let { htmlEscape(it) },
              breakText.takeIf { it.isNotBlank() },
            )
            .joinToString(" &middot; ")

        """
        <tr>
          <td><strong>${htmlEscape(entry.formattedDate)}</strong> <span class='muted'>(${htmlEscape(entry.dayShort)})</span></td>
          <td>$timeRange<div class='sub'>$noteText</div></td>
          <td class='num'>${ShiftCalculator.formatHours(entry.dailyHours)} hrs</td>
          <td class='num running'>${ShiftCalculator.formatHours(entry.runningTotalHours)} hrs</td>
          <td class='num'>${htmlEscape(ShiftCalculator.formatCurrency(entry.earnedPay, settings.currencySymbol))}</td>
          <td class='num earned'>${htmlEscape(ShiftCalculator.formatCurrency(entry.runningTotalEarned, settings.currencySymbol))}</td>
        </tr>
        """
          .trimIndent()
      }

    return """
      <!DOCTYPE html>
      <html>
      <head>
        <meta charset="utf-8" />
        <style>
          body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; color: #0F172A; margin: 24px; }
          .header { display: flex; justify-content: space-between; align-items: flex-end; border-bottom: 2px solid #4F46E5; padding-bottom: 12px; margin-bottom: 18px; }
          .brand { font-size: 20px; font-weight: 700; color: #4F46E5; }
          .period { font-size: 16px; font-weight: 600; color: #0F172A; margin-top: 2px; }
          .rate { font-size: 12px; color: #475569; text-align: right; }
          .cards { display: flex; gap: 12px; margin-bottom: 20px; }
          .card { flex: 1; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 10px 12px; }
          .card-label { font-size: 11px; text-transform: uppercase; letter-spacing: 0.04em; color: #64748B; }
          .card-val { font-size: 17px; font-weight: 700; margin-top: 4px; color: #0F172A; }
          .card-val.pay { color: #059669; }
          table { width: 100%; border-collapse: collapse; font-size: 12.5px; }
          th { text-align: left; padding: 9px 8px; background: #F1F5F9; color: #334155; font-weight: 600; border-bottom: 1px solid #CBD5E1; }
          th.num, td.num { text-align: right; font-variant-numeric: tabular-nums; }
          td { padding: 9px 8px; border-bottom: 1px solid #E2E8F0; vertical-align: top; }
          .muted { color: #64748B; font-size: 11.5px; }
          .sub { color: #64748B; font-size: 11px; margin-top: 2px; }
          .badge { background: #EEF2FF; color: #4338CA; border-radius: 4px; padding: 1px 5px; font-size: 10px; font-weight: 600; }
          .running { color: #4F46E5; font-weight: 600; }
          .earned { color: #059669; font-weight: 600; }
          tfoot td { background: #EEF2FF; font-weight: 700; border-top: 2px solid #4F46E5; border-bottom: none; padding: 10px 8px; }
        </style>
      </head>
      <body>
        <div class="header">
          <div>
            <div class="brand">Shift Tracker Timesheet</div>
            <div class="period">${htmlEscape(monthTitle)} &middot; ${htmlEscape(activeJobFilterName)}</div>
          </div>
          <div class="rate">
            ${if (settings.overtimeEnabled) "Overtime: ${settings.overtimeMultiplier}x after ${ShiftCalculator.formatHours(settings.overtimeThresholdHours)}h" else "Standard Rate Applied"}
          </div>
        </div>
        <div class="cards">
          <div class="card"><div class="card-label">Total Hours</div><div class="card-val">$totalHrsStr hrs</div></div>
          <div class="card"><div class="card-label">Estimated Gross Pay</div><div class="card-val pay">${htmlEscape(grossStr)}</div></div>
          <div class="card"><div class="card-label">Total Shifts</div><div class="card-val">${ledger.summary.totalShifts}</div></div>
          <div class="card"><div class="card-label">Avg / Shift</div><div class="card-val">$avgHrsStr hrs</div></div>
        </div>
        <table>
          <thead>
            <tr>
              <th>Date &amp; Day</th>
              <th>Time, Job &amp; Notes</th>
              <th class="num">Daily Hours</th>
              <th class="num">Running Hrs</th>
              <th class="num">Earned</th>
              <th class="num">Running Earned</th>
            </tr>
          </thead>
          <tbody>
            $rowsHtml
          </tbody>
          <tfoot>
            <tr>
              <td>Month Total</td>
              <td>${ledger.summary.totalShifts} shifts logged</td>
              <td class="num">$totalHrsStr hrs</td>
              <td class="num running">$totalHrsStr hrs</td>
              <td class="num">${htmlEscape(grossStr)}</td>
              <td class="num earned">${htmlEscape(grossStr)}</td>
            </tr>
          </tfoot>
        </table>
      </body>
      </html>
    """
      .trimIndent()
  }

  private var activePrintWebView: WebView? = null

  fun printLedgerAsPdf(
    context: Context,
    ledger: MonthlyLedger,
    year: Int,
    month: Int,
    settings: PayrollSettings,
    activeJobFilterName: String = "All Jobs",
  ) {
    val html = buildPrintableHtml(ledger, year, month, settings, activeJobFilterName)
    val webView = WebView(context)
    activePrintWebView = webView
    val jobName = "ShiftTracker_${ShiftCalculator.monthPrefix(year, month)}"
    webView.webViewClient =
      object : WebViewClient() {
        override fun onPageFinished(view: WebView?, url: String?) {
          val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
          if (printManager != null && view != null) {
            val adapter = view.createPrintDocumentAdapter(jobName)
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
          }
          activePrintWebView = null
        }
      }
    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
  }

  fun serializeBackupJson(
    shifts: List<ShiftEntity>,
    settings: PayrollSettings,
    jobs: List<JobEntity> = emptyList(),
  ): String {
    val root = JSONObject()
    root.put("version", 2)
    root.put("exportedAt", System.currentTimeMillis())

    val settingsObj =
      JSONObject().apply {
        put("currencySymbol", settings.currencySymbol)
        put("hourlyRate", settings.hourlyRate)
        put("overtimeEnabled", settings.overtimeEnabled)
        put("overtimeMode", settings.overtimeMode.name)
        put("overtimeThresholdHours", settings.overtimeThresholdHours)
        put("overtimeMultiplier", settings.overtimeMultiplier)
        put("use24HourTime", settings.use24HourTime)
        put("themeMode", settings.themeMode.name)
      }
    root.put("settings", settingsObj)

    val jobsArr = JSONArray()
    for (j in jobs) {
      jobsArr.put(
        JSONObject().apply {
          put("id", j.id)
          put("name", j.name)
          put("hourlyRate", j.hourlyRate)
          put("colorHex", j.colorHex)
          put("isDefault", j.isDefault)
          put("createdAt", j.createdAt)
        }
      )
    }
    root.put("jobs", jobsArr)

    val shiftsArr = JSONArray()
    for (s in shifts) {
      shiftsArr.put(
        JSONObject().apply {
          put("dateIso", s.dateIso)
          put("startMinutes", s.startMinutes)
          put("endMinutes", s.endMinutes)
          put("breakMinutes", s.breakMinutes)
          put("note", s.note)
          put("jobId", s.jobId)
          put("createdAt", s.createdAt)
        }
      )
    }
    root.put("shifts", shiftsArr)
    return root.toString(2)
  }

  fun deserializeBackupJson(json: String): BackupPayload {
    val root = JSONObject(json)
    val settingsObj = root.optJSONObject("settings")
    val settings =
      if (settingsObj != null) {
        val modeName = settingsObj.optString("overtimeMode", OvertimeMode.PER_SHIFT.name)
        val mode =
          runCatching { OvertimeMode.valueOf(modeName) }.getOrDefault(OvertimeMode.PER_SHIFT)
        val themeName = settingsObj.optString("themeMode", AppThemeMode.SYSTEM.name)
        val themeMode =
          runCatching { AppThemeMode.valueOf(themeName) }.getOrDefault(AppThemeMode.SYSTEM)
        PayrollSettings(
          currencySymbol = settingsObj.optString("currencySymbol", "£").ifBlank { "£" },
          hourlyRate = settingsObj.optDouble("hourlyRate", 12.0).coerceAtLeast(0.0),
          overtimeEnabled = settingsObj.optBoolean("overtimeEnabled", false),
          overtimeMode = mode,
          overtimeThresholdHours =
            settingsObj.optDouble("overtimeThresholdHours", 8.0).coerceAtLeast(0.5),
          overtimeMultiplier =
            settingsObj.optDouble("overtimeMultiplier", 1.5).coerceAtLeast(1.0),
          use24HourTime = settingsObj.optBoolean("use24HourTime", false),
          themeMode = themeMode,
        )
      } else {
        PayrollSettings()
      }

    val jobsArr = root.optJSONArray("jobs") ?: JSONArray()
    val jobs = mutableListOf<JobEntity>()
    for (i in 0 until jobsArr.length()) {
      val obj = jobsArr.optJSONObject(i) ?: continue
      val id = obj.optLong("id", 0L)
      val name = obj.optString("name", "").trim()
      if (name.isEmpty()) continue
      val rate = obj.optDouble("hourlyRate", settings.hourlyRate).coerceAtLeast(0.0)
      val colorHex = obj.optLong("colorHex", JobColorPalette.colors.first())
      val isDefault = obj.optBoolean("isDefault", i == 0)
      val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
      jobs.add(
        JobEntity(
          id = id,
          name = name,
          hourlyRate = rate,
          colorHex = colorHex,
          isDefault = isDefault,
          createdAt = createdAt,
        )
      )
    }

    val shiftsArr = root.optJSONArray("shifts") ?: JSONArray()
    val shifts = mutableListOf<ShiftEntity>()
    for (i in 0 until shiftsArr.length()) {
      val obj = shiftsArr.optJSONObject(i) ?: continue
      val dateIso = obj.optString("dateIso", "")
      if (ShiftCalculator.parseDateIso(dateIso) == null) continue
      val start = obj.optInt("startMinutes", -1)
      val end = obj.optInt("endMinutes", -1)
      if (start !in 0..1439 || end !in 0..1439 || start == end) continue
      val breakMins = obj.optInt("breakMinutes", 0).coerceAtLeast(0)
      val note = obj.optString("note", "")
      val jobId = obj.optLong("jobId", 1L).coerceAtLeast(1L)
      val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
      shifts.add(
        ShiftEntity(
          dateIso = dateIso,
          startMinutes = start,
          endMinutes = end,
          breakMinutes = breakMins,
          note = note,
          jobId = jobId,
          createdAt = createdAt,
        )
      )
    }
    return BackupPayload(shifts = shifts, settings = settings, jobs = jobs)
  }
}
