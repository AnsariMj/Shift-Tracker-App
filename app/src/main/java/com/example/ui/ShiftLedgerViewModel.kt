package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.JobColorPalette
import com.example.data.JobEntity
import com.example.data.PayrollSettings
import com.example.data.SettingsDataStore
import com.example.data.ShiftEntity
import com.example.data.ShiftRepository
import com.example.domain.MonthlyLedger
import com.example.domain.ShiftCalculator
import com.example.export.ExportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LedgerDisplayMode {
  AUTO,
  CARDS,
  TABLE,
}

data class ShiftLedgerUiState(
  val selectedYear: Int = ShiftCalculator.currentYearMonth().first,
  val selectedMonth: Int = ShiftCalculator.currentYearMonth().second,
  val settings: PayrollSettings = PayrollSettings(),
  val jobs: List<JobEntity> = emptyList(),
  val selectedJobId: Long? = null, // null = All Jobs
  val activeJobFilterName: String = "All Jobs",
  val shiftCountsByJob: Map<Long, Int> = emptyMap(),
  val ledger: MonthlyLedger = MonthlyLedger(),
  val totalAllShiftsCount: Int = 0,
  val availableYears: List<Int> = emptyList(),
  val displayMode: LedgerDisplayMode = LedgerDisplayMode.AUTO,
  val statusMessage: String? = null,
)

class ShiftLedgerViewModel(application: Application) : AndroidViewModel(application) {
  private val repository: ShiftRepository by lazy {
    val db = AppDatabase.getInstance(application)
    ShiftRepository(db.shiftDao(), db.jobDao(), SettingsDataStore(application))
  }

  private val initialYm = ShiftCalculator.currentYearMonth()
  private val selectedYearFlow = MutableStateFlow(initialYm.first)
  private val selectedMonthFlow = MutableStateFlow(initialYm.second)
  private val selectedJobIdFlow = MutableStateFlow<Long?>(null)
  private val displayModeFlow = MutableStateFlow(LedgerDisplayMode.AUTO)
  private val statusMessageFlow = MutableStateFlow<String?>(null)

  init {
    viewModelScope.launch {
      val currentSettings = repository.settings.first()
      repository.ensureDefaultJob(currentSettings.hourlyRate)
    }
  }

  val uiState: StateFlow<ShiftLedgerUiState> =
    combine(
        repository.allShifts,
        repository.allJobs,
        repository.settings,
        selectedYearFlow,
        selectedMonthFlow,
        selectedJobIdFlow,
        displayModeFlow,
        statusMessageFlow,
      ) { values ->
        @Suppress("UNCHECKED_CAST") val allShifts = values[0] as List<ShiftEntity>
        @Suppress("UNCHECKED_CAST") val jobs = values[1] as List<JobEntity>
        val settings = values[2] as PayrollSettings
        val year = values[3] as Int
        val month = values[4] as Int
        val requestedJobId = values[5] as Long?
        val mode = values[6] as LedgerDisplayMode
        val message = values[7] as String?

        val validSelectedJobId =
          if (requestedJobId != null && jobs.any { it.id == requestedJobId }) requestedJobId
          else null
        val selectedJob = jobs.firstOrNull { it.id == validSelectedJobId }
        val activeJobFilterName = selectedJob?.name ?: "All Jobs"

        val ledger =
          ShiftCalculator.computeMonthlyLedger(
            allShifts = allShifts,
            year = year,
            month = month,
            settings = settings,
            jobs = jobs,
            selectedJobId = validSelectedJobId,
          )

        val years =
          (allShifts.mapNotNull { ShiftCalculator.parseDateIso(it.dateIso)?.first } +
              listOf(initialYm.first - 1, initialYm.first, initialYm.first + 1, year))
            .distinct()
            .sorted()

        val countsByJob = allShifts.groupingBy { it.jobId }.eachCount()

        ShiftLedgerUiState(
          selectedYear = year,
          selectedMonth = month,
          settings = settings,
          jobs = jobs,
          selectedJobId = validSelectedJobId,
          activeJobFilterName = activeJobFilterName,
          shiftCountsByJob = countsByJob,
          ledger = ledger,
          totalAllShiftsCount = allShifts.size,
          availableYears = years,
          displayMode = mode,
          statusMessage = message,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ShiftLedgerUiState(),
      )

  fun selectMonthYear(year: Int, month: Int) {
    selectedYearFlow.value = year
    selectedMonthFlow.value = month.coerceIn(1, 12)
  }

  fun previousMonth() {
    val y = selectedYearFlow.value
    val m = selectedMonthFlow.value
    if (m == 1) {
      selectedYearFlow.value = y - 1
      selectedMonthFlow.value = 12
    } else {
      selectedMonthFlow.value = m - 1
    }
  }

  fun nextMonth() {
    val y = selectedYearFlow.value
    val m = selectedMonthFlow.value
    if (m == 12) {
      selectedYearFlow.value = y + 1
      selectedMonthFlow.value = 1
    } else {
      selectedMonthFlow.value = m + 1
    }
  }

  fun selectJobFilter(jobId: Long?) {
    selectedJobIdFlow.value = jobId
  }

  fun setDisplayMode(mode: LedgerDisplayMode) {
    displayModeFlow.value = mode
  }

  fun saveShift(
    id: Long = 0L,
    dateIso: String,
    startMinutes: Int,
    endMinutes: Int,
    breakMinutes: Int,
    note: String,
    jobId: Long,
  ) {
    viewModelScope.launch {
      val resolvedJobId =
        if (jobId > 0L) jobId
        else repository.ensureDefaultJob(uiState.value.settings.hourlyRate)
      repository.saveShift(
        ShiftEntity(
          id = id,
          dateIso = dateIso,
          startMinutes = startMinutes,
          endMinutes = endMinutes,
          breakMinutes = breakMinutes.coerceAtLeast(0),
          note = note.trim(),
          jobId = resolvedJobId,
        )
      )
      ShiftCalculator.parseDateIso(dateIso)?.let { (y, m, _) ->
        selectedYearFlow.value = y
        selectedMonthFlow.value = m
      }
      statusMessageFlow.value = if (id == 0L) "Shift logged" else "Shift updated"
    }
  }

  fun deleteShift(shift: ShiftEntity) {
    viewModelScope.launch {
      repository.deleteShift(shift.id)
      statusMessageFlow.value = "Shift deleted"
    }
  }

  fun restoreDeletedShift(shift: ShiftEntity) {
    viewModelScope.launch {
      repository.saveShift(shift.copy(id = 0L))
      statusMessageFlow.value = "Shift restored"
    }
  }

  fun saveJob(
    id: Long = 0L,
    name: String,
    hourlyRate: Double,
    colorHex: Long = JobColorPalette.colors.first(),
    isDefault: Boolean = false,
  ) {
    viewModelScope.launch {
      val cleanName = name.trim()
      if (cleanName.isEmpty()) return@launch
      repository.saveJob(
        JobEntity(
          id = id,
          name = cleanName,
          hourlyRate = hourlyRate.coerceAtLeast(0.0),
          colorHex = colorHex,
          isDefault = isDefault,
        )
      )
      statusMessageFlow.value = if (id == 0L) "Added $cleanName" else "Updated $cleanName"
    }
  }

  fun deleteJob(jobId: Long) {
    viewModelScope.launch {
      if (uiState.value.jobs.size <= 1) {
        statusMessageFlow.value = "At least one job is required"
        return@launch
      }
      if (selectedJobIdFlow.value == jobId) {
        selectedJobIdFlow.value = null
      }
      repository.deleteJobReassigningShifts(jobId)
      statusMessageFlow.value = "Job removed (shifts reassigned)"
    }
  }

  fun loadSampleDataForSelectedMonth() {
    viewModelScope.launch {
      val defaultId = repository.ensureDefaultJob(uiState.value.settings.hourlyRate)
      val currentJobs = repository.getAllJobsOnce()
      val jobIds =
        when {
          selectedJobIdFlow.value != null -> listOf(selectedJobIdFlow.value!!)
          currentJobs.isNotEmpty() -> currentJobs.map { it.id }
          else -> listOf(defaultId)
        }
      val samples =
        ShiftCalculator.createSampleShiftsForMonth(
          year = selectedYearFlow.value,
          month = selectedMonthFlow.value,
          jobIds = jobIds,
        )
      repository.insertShifts(samples)
      statusMessageFlow.value =
        "Loaded ${samples.size} sample shifts for ${ShiftCalculator.monthDisplayName(selectedMonthFlow.value)}"
    }
  }

  fun updateSettings(settings: PayrollSettings) {
    viewModelScope.launch {
      repository.updateSettings(settings)
      statusMessageFlow.value = "Payroll settings saved"
    }
  }

  fun exportCsvToUri(context: Context, uri: Uri) {
    viewModelScope.launch {
      val state = uiState.value
      val csv =
        ExportHelper.buildCsvContent(
          ledger = state.ledger,
          year = state.selectedYear,
          month = state.selectedMonth,
          settings = state.settings,
          activeJobFilterName = state.activeJobFilterName,
        )
      val result =
        withContext(Dispatchers.IO) {
          runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(csv.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file")
          }
        }
      statusMessageFlow.value =
        if (result.isSuccess) {
          "Exported CSV timesheet"
        } else {
          "CSV export failed: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}"
        }
    }
  }

  fun exportBackupJsonToUri(context: Context, uri: Uri) {
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          runCatching {
            val allShifts = repository.getAllShiftsOnce()
            val allJobs = repository.getAllJobsOnce()
            val settings = uiState.value.settings
            val json = ExportHelper.serializeBackupJson(allShifts, settings, allJobs)
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open backup file")
            allShifts.size
          }
        }
      statusMessageFlow.value =
        result.fold(
          onSuccess = { count -> "Backed up $count shifts to JSON" },
          onFailure = { err -> "Backup failed: ${err.localizedMessage ?: "Unknown error"}" },
        )
    }
  }

  fun restoreBackupJsonFromUri(context: Context, uri: Uri, replaceExisting: Boolean = true) {
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          runCatching {
            val json =
              context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
              } ?: error("Unable to read backup file")
            val payload = ExportHelper.deserializeBackupJson(json)
            if (replaceExisting) {
              repository.replaceAllData(payload.shifts, payload.jobs)
            } else {
              repository.insertJobsAndShifts(payload.shifts, payload.jobs)
            }
            repository.updateSettings(payload.settings)
            repository.ensureDefaultJob(payload.settings.hourlyRate)
            payload.shifts.size
          }
        }
      statusMessageFlow.value =
        result.fold(
          onSuccess = { count -> "Restored $count shifts & payroll settings" },
          onFailure = { err -> "Restore failed: ${err.localizedMessage ?: "Invalid JSON file"}" },
        )
    }
  }

  fun clearMessage() {
    statusMessageFlow.value = null
  }
}
