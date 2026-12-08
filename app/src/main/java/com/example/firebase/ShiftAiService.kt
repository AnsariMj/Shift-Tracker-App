package com.example.firebase

import android.util.Log
import com.example.data.JobEntity
import com.example.data.PayrollSettings
import com.example.domain.MonthlyLedger
import com.example.domain.ShiftCalculator
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class ParsedShiftDraft(
  val dateIso: String,
  val startMinutes: Int,
  val endMinutes: Int,
  val breakMinutes: Int,
  val jobId: Long,
  val note: String,
)

class ShiftAiService {

  private val coachSystemInstruction: Content by lazy {
    content {
      text(
        """
        You are Shift Tracker AI, a concise and practical payroll and schedule assistant inside the Shift Tracker Android app.
        Answer using ONLY the user's real shift ledger, job rates, and payroll settings provided in the context.
        Be accurate with hours, overtime, overnight shifts, break deductions, and earnings math.
        Never invent shifts or totals not present in the context. Format responses cleanly with short bullet points and clear numbers.
        """.trimIndent()
      )
    }
  }

  private fun createCoachModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          maxOutputTokens = 2048
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
      systemInstruction = coachSystemInstruction,
    )

  private val primaryCoachModel: GenerativeModel by lazy {
    // gemini-4-hydrogen rejects ThinkingLevel.MINIMAL with HTTP 400; use LOW.
    createCoachModel(modelName = PRIMARY_MODEL, level = ThinkingLevel.LOW)
  }

  private val fallbackCoachModel: GenerativeModel by lazy {
    createCoachModel(modelName = FALLBACK_MODEL, level = ThinkingLevel.MINIMAL)
  }

  private val shiftParseSchema: Schema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "dateIso" to Schema.string(description = "Shift start date in YYYY-MM-DD format"),
          "startMinutes" to
            Schema.integer(description = "Start time in minutes since midnight, 0 to 1439"),
          "endMinutes" to
            Schema.integer(description = "End time in minutes since midnight, 0 to 1439"),
          "breakMinutes" to
            Schema.integer(description = "Unpaid break duration in minutes, 0 to 1440"),
          "jobId" to
            Schema.integer(description = "Matching numeric jobId from the provided jobs list"),
          "note" to
            Schema.string(description = "Short shift tag or note (max 80 characters)"),
        )
    )
  }

  private val parserSystemInstruction: Content by lazy {
    content {
      text(
        """
        Extract work shift parameters from the user's natural language text into the strict JSON schema.
        If the shift crosses midnight (for example 10:30 PM to 6:00 AM), represent startMinutes and endMinutes within 0..1439 on the 24-hour clock (startMinutes > endMinutes).
        If break duration is not mentioned, return 0.
        Pick the closest matching jobId from the provided jobs list, or the default jobId if none is mentioned.
        If no date is mentioned, use the provided reference default date.
        """.trimIndent()
      )
    }
  }

  private fun createParserModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = shiftParseSchema
          maxOutputTokens = 4096
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
      systemInstruction = parserSystemInstruction,
    )

  private val primaryParserModel: GenerativeModel by lazy {
    createParserModel(modelName = PRIMARY_MODEL, level = ThinkingLevel.LOW)
  }

  private val fallbackParserModel: GenerativeModel by lazy {
    createParserModel(modelName = FALLBACK_MODEL, level = ThinkingLevel.MINIMAL)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun streamCoachReply(
    userPrompt: String,
    ledgerContext: String,
    priorHistory: List<Pair<Boolean, String>>,
    onStreamChunk: (String) -> Unit,
  ): String {
    val historyContent =
      buildList {
        add(content("user") { text("Current Shift Tracker context:\n$ledgerContext") })
        add(
          content("model") {
            text("Understood. I have your Shift Tracker ledger, job rates, and settings ready.")
          }
        )
        priorHistory.takeLast(10).forEach { (isUser, message) ->
          add(content(if (isUser) "user" else "model") { text(message) })
        }
      }

    return runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
      val chat = model.startChat(history = historyContent)
      val accumulated = StringBuilder()
      chat.sendMessageStream(userPrompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          onStreamChunk(accumulated.toString())
        }
      }
      accumulated.toString()
    }
  }

  suspend fun parseNaturalShift(
    description: String,
    jobs: List<JobEntity>,
    defaultDateIso: String,
    todayIso: String,
  ): ParsedShiftDraft {
    val fallbackJobId = jobs.firstOrNull { it.isDefault }?.id ?: jobs.firstOrNull()?.id ?: 1L
    val jobsListing =
      if (jobs.isEmpty()) "jobId=1, name=\"Main Job\" (default)"
      else
        jobs.joinToString("\n") { job ->
          "- jobId=${job.id}, name=\"${job.name}\", rate=${job.hourlyRate}${if (job.isDefault) " (default)" else ""}"
        }

    val prompt =
      """
      Today is $todayIso (${ShiftCalculator.dayOfWeekShort(todayIso)}).
      If the user does not specify a date, default to $defaultDateIso.
      Available Jobs / Clients:
      $jobsListing

      Parse this shift description into JSON:
      "$description"
      """.trimIndent()

    val jsonString =
      runWithFallback(primaryParserModel, fallbackParserModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
      }

    require(jsonString.isNotBlank()) { "Gemini returned an empty response." }

    val obj = JSONObject(jsonString)
    val rawDate = obj.optString("dateIso", defaultDateIso).trim()
    val validDate =
      if (ShiftCalculator.parseDateIso(rawDate) != null) rawDate else defaultDateIso
    val startMins = obj.optInt("startMinutes", 9 * 60).coerceIn(0, 1439)
    var endMins = obj.optInt("endMinutes", 17 * 60).coerceIn(0, 1439)
    if (endMins == startMins) {
      endMins = (startMins + 480) % 1440
    }
    val breakMins = obj.optInt("breakMinutes", 0).coerceIn(0, 1440)
    val parsedJobId = obj.optLong("jobId", fallbackJobId)
    val resolvedJobId =
      if (jobs.any { it.id == parsedJobId }) parsedJobId else fallbackJobId
    val note = obj.optString("note", "").trim().take(80)

    return ParsedShiftDraft(
      dateIso = validDate,
      startMinutes = startMins,
      endMinutes = endMins,
      breakMinutes = breakMins,
      jobId = resolvedJobId,
      note = note,
    )
  }

  fun buildLedgerContext(
    year: Int,
    month: Int,
    ledger: MonthlyLedger,
    jobs: List<JobEntity>,
    settings: PayrollSettings,
    activeJobFilterName: String,
    totalAllShiftsCount: Int,
  ): String {
    val monthTitle = "${ShiftCalculator.monthDisplayName(month)} $year"
    val currency = settings.currencySymbol
    val overtimeSummary =
      if (!settings.overtimeEnabled) "Disabled"
      else
        "${settings.overtimeMode.name} above ${settings.overtimeThresholdHours}h at ${settings.overtimeMultiplier}x"

    val jobsText =
      if (jobs.isEmpty()) "None"
      else
        jobs.joinToString("; ") { job ->
          "${job.name} ($currency${ShiftCalculator.formatHours(job.hourlyRate)}/hr${if (job.isDefault) ", default" else ""})"
        }

    val entriesText =
      if (ledger.entries.isEmpty()) {
        "No shifts logged for $monthTitle under filter '$activeJobFilterName'."
      } else {
        ledger.entries.joinToString("\n") { e ->
          val start = ShiftCalculator.formatTime(e.shift.startMinutes, settings.use24HourTime)
          val end = ShiftCalculator.formatTime(e.shift.endMinutes, settings.use24HourTime)
          "- ${e.shift.dateIso} (${e.dayShort}): $start-$end${if (e.isOvernight) " [Overnight]" else ""}, break ${e.shift.breakMinutes}m, net ${ShiftCalculator.formatHours(e.dailyHours)}h (reg ${ShiftCalculator.formatHours(e.regularHours)}h, OT ${ShiftCalculator.formatHours(e.overtimeHours)}h), job=${e.jobName} @ $currency${ShiftCalculator.formatHours(e.hourlyRateUsed)}/h, earned=$currency${ShiftCalculator.formatHours(e.earnedPay)}, runningHrs=${ShiftCalculator.formatHours(e.runningTotalHours)}h, runningEarned=$currency${ShiftCalculator.formatHours(e.runningTotalEarned)}${if (e.shift.note.isNotBlank()) ", note=\"${e.shift.note}\"" else ""}"
        }
      }

    return """
      Selected Period: $monthTitle
      Active Job Filter: $activeJobFilterName
      Today: ${ShiftCalculator.todayIso()}
      Currency: $currency
      Default Hourly Rate: $currency${ShiftCalculator.formatHours(settings.hourlyRate)}
      Overtime Rule: $overtimeSummary
      Jobs / Clients: $jobsText
      Total Shifts Across All Months: $totalAllShiftsCount

      Monthly Summary ($monthTitle):
      - Total Shifts: ${ledger.summary.totalShifts}
      - Total Net Hours: ${ShiftCalculator.formatHours(ledger.summary.totalHours)}h (Regular: ${ShiftCalculator.formatHours(ledger.summary.regularHours)}h, Overtime: ${ShiftCalculator.formatHours(ledger.summary.overtimeHours)}h)
      - Estimated Gross Pay: ${ShiftCalculator.formatCurrency(ledger.summary.estimatedGrossPay, currency)}
      - Average Hours/Shift: ${ShiftCalculator.formatHours(ledger.summary.averageHoursPerShift)}h

      Shifts in $monthTitle:
      $entriesText
    """.trimIndent()
  }

  private companion object {
    const val TAG = "ShiftAiService"
    const val PRIMARY_MODEL = "gemini-4-hydrogen"
    const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L

    val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    val TRANSIENT_SERVER_ERROR_PHRASES =
      listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
      )
  }
}
