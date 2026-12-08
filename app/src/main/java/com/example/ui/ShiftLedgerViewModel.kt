package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.JobColorPalette
import com.example.data.JobEntity
import com.example.data.PayrollSettings
import com.example.data.SettingsDataStore
import com.example.data.ShiftEntity
import com.example.domain.MonthlyLedger
import com.example.domain.ShiftCalculator
import com.example.export.ExportHelper
import com.example.firebase.FirestoreShiftRepository
import com.example.firebase.ParsedShiftDraft
import com.example.firebase.ShiftAiService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LedgerDisplayMode {
  AUTO,
  CARDS,
  TABLE,
}

sealed interface CloudStreamResult<out T> {
  data object Loading : CloudStreamResult<Nothing>
  data class Success<T>(val data: T) : CloudStreamResult<T>
  data class Error(val message: String) : CloudStreamResult<Nothing>
}

sealed interface AiCoachUiState {
  data object Idle : AiCoachUiState
  data object Loading : AiCoachUiState
  data class Streaming(val text: String) : AiCoachUiState
  data class Success(val text: String) : AiCoachUiState
  data class Error(val message: String) : AiCoachUiState
}

data class AiChatMessage(
  val id: Long,
  val isUser: Boolean,
  val text: String,
)

sealed interface AiParseUiState {
  data object Idle : AiParseUiState
  data object Loading : AiParseUiState
  data class Success(val draft: ParsedShiftDraft) : AiParseUiState
  data class Error(val message: String) : AiParseUiState
}

data class ShiftLedgerUiState(
  val selectedYear: Int = ShiftCalculator.currentYearMonth().first,
  val selectedMonth: Int = ShiftCalculator.currentYearMonth().second,
  val settings: PayrollSettings = PayrollSettings(),
  val jobs: List<JobEntity> = emptyList(),
  val selectedJobId: Long? = null,
  val activeJobFilterName: String = "All Jobs",
  val shiftCountsByJob: Map<Long, Int> = emptyMap(),
  val ledger: MonthlyLedger = MonthlyLedger(),
  val totalAllShiftsCount: Int = 0,
  val availableYears: List<Int> = emptyList(),
  val displayMode: LedgerDisplayMode = LedgerDisplayMode.AUTO,
  val statusMessage: String? = null,
  val isLoadingCloud: Boolean = true,
  val cloudError: String? = null,
  val userEmail: String? = null,
  val userName: String? = null,
)

class ShiftLedgerViewModel(
  private val firestoreRepository: FirestoreShiftRepository,
  private val legacyDatabase: AppDatabase,
  private val settingsDataStore: SettingsDataStore,
  private val currentUserId: String,
  private val currentUserEmail: String?,
  private val currentUserName: String?,
  private val aiService: ShiftAiService = ShiftAiService(),
) : ViewModel() {

  private val initialYm = ShiftCalculator.currentYearMonth()
  private val selectedYearFlow = MutableStateFlow(initialYm.first)
  private val selectedMonthFlow = MutableStateFlow(initialYm.second)
  private val selectedJobIdFlow = MutableStateFlow<Long?>(null)
  private val displayModeFlow = MutableStateFlow(LedgerDisplayMode.AUTO)
  private val statusMessageFlow = MutableStateFlow<String?>(null)

  private val _aiCoachState = MutableStateFlow<AiCoachUiState>(AiCoachUiState.Idle)
  val aiCoachState: StateFlow<AiCoachUiState> = _aiCoachState.asStateFlow()

  private val _aiChatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
  val aiChatMessages: StateFlow<List<AiChatMessage>> = _aiChatMessages.asStateFlow()

  private val _aiParseState = MutableStateFlow<AiParseUiState>(AiParseUiState.Idle)
  val aiParseState: StateFlow<AiParseUiState> = _aiParseState.asStateFlow()

  private var aiCoachJob: Job? = null
  private var aiParseJob: Job? = null
  private var aiMessageCounter = 0L

  init {
    viewModelScope.launch {
      val alreadyMigrated = settingsDataStore.isLegacyMigrationDone()
      val localSettings =
        if (!alreadyMigrated) settingsDataStore.settingsFlow.first() else PayrollSettings()
      val legacyJobs =
        if (!alreadyMigrated) {
          withContext(Dispatchers.IO) { legacyDatabase.jobDao().getAllJobsOnce() }
        } else {
          emptyList()
        }
      val legacyShifts =
        if (!alreadyMigrated) {
          withContext(Dispatchers.IO) { legacyDatabase.shiftDao().getAllShiftsOnce() }
        } else {
          emptyList()
        }
      val initResult =
        firestoreRepository.initializeUserWorkspaceIfNeeded(
          userId = currentUserId,
          displayName = currentUserName,
          email = currentUserEmail,
          fallbackSettings = localSettings,
          legacyJobs = legacyJobs,
          legacyShifts = legacyShifts,
        )
      initResult.onSuccess { migratedLegacy ->
        if (!alreadyMigrated) {
          settingsDataStore.markLegacyMigrationDone(currentUserId)
          withContext(Dispatchers.IO) { legacyDatabase.clearAllTables() }
        }
        if (migratedLegacy) {
          statusMessageFlow.value =
            "Synced ${legacyShifts.size} existing shifts to your Google cloud workspace"
        }
      }
      initResult.onFailure { err ->
        statusMessageFlow.value =
          "Cloud setup issue: ${err.localizedMessage ?: "Unable to initialize workspace"}"
      }
    }
  }

  private fun <T> Flow<T>.asCloudStream(label: String): Flow<CloudStreamResult<T>> =
    map<T, CloudStreamResult<T>> { CloudStreamResult.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        emit(CloudStreamResult.Error(rootError.localizedMessage ?: "Failed to sync $label"))
      }

  private val shiftsStream =
    firestoreRepository
      .observeShifts(currentUserId)
      .asCloudStream("shifts")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudStreamResult.Loading,
      )

  private val jobsStream =
    firestoreRepository
      .observeJobs(currentUserId)
      .asCloudStream("jobs")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudStreamResult.Loading,
      )

  private val cloudSettingsStream =
    firestoreRepository
      .observeUserSettings(currentUserId)
      .asCloudStream("settings")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudStreamResult.Loading,
      )

  val uiState: StateFlow<ShiftLedgerUiState> =
    combine(
        shiftsStream,
        jobsStream,
        cloudSettingsStream,
        settingsDataStore.settingsFlow,
        selectedYearFlow,
        selectedMonthFlow,
        selectedJobIdFlow,
        displayModeFlow,
        statusMessageFlow,
      ) { values ->
        @Suppress("UNCHECKED_CAST") val shiftsState = values[0] as CloudStreamResult<List<ShiftEntity>>
        @Suppress("UNCHECKED_CAST") val jobsState = values[1] as CloudStreamResult<List<JobEntity>>
        @Suppress("UNCHECKED_CAST") val cloudSettingsState = values[2] as CloudStreamResult<PayrollSettings?>
        val localSettings = values[3] as PayrollSettings
        val year = values[4] as Int
        val month = values[5] as Int
        val requestedJobId = values[6] as Long?
        val mode = values[7] as LedgerDisplayMode
        val message = values[8] as String?

        val allShifts = (shiftsState as? CloudStreamResult.Success)?.data ?: emptyList()
        val jobs = (jobsState as? CloudStreamResult.Success)?.data ?: emptyList()
        val cloudSettings = (cloudSettingsState as? CloudStreamResult.Success)?.data
        val activeSettings = cloudSettings ?: localSettings

        val firstError =
          listOf(shiftsState, jobsState, cloudSettingsState)
            .filterIsInstance<CloudStreamResult.Error>()
            .firstOrNull()
            ?.message

        val stillLoading =
          firstError == null &&
            (shiftsState is CloudStreamResult.Loading || jobsState is CloudStreamResult.Loading)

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
            settings = activeSettings,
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
          settings = activeSettings,
          jobs = jobs,
          selectedJobId = validSelectedJobId,
          activeJobFilterName = activeJobFilterName,
          shiftCountsByJob = countsByJob,
          ledger = ledger,
          totalAllShiftsCount = allShifts.size,
          availableYears = years,
          displayMode = mode,
          statusMessage = message,
          isLoadingCloud = stillLoading,
          cloudError = firstError,
          userEmail = currentUserEmail,
          userName = currentUserName,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue =
          ShiftLedgerUiState(
            userEmail = currentUserEmail,
            userName = currentUserName,
          ),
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
        if (jobId > 0L) {
          jobId
        } else {
          firestoreRepository
            .ensureDefaultJob(currentUserId, uiState.value.settings.hourlyRate)
            .getOrElse { err ->
              statusMessageFlow.value =
                "Failed to prepare default job: ${err.localizedMessage ?: "Unknown error"}"
              return@launch
            }
        }
      val result =
        firestoreRepository.saveShift(
          currentUserId,
          ShiftEntity(
            id = id,
            dateIso = dateIso,
            startMinutes = startMinutes,
            endMinutes = endMinutes,
            breakMinutes = breakMinutes.coerceAtLeast(0),
            note = note.trim(),
            jobId = resolvedJobId,
          ),
        )
      result.onSuccess {
        ShiftCalculator.parseDateIso(dateIso)?.let { (y, m, _) ->
          selectedYearFlow.value = y
          selectedMonthFlow.value = m
        }
        statusMessageFlow.value = if (id == 0L) "Shift logged" else "Shift updated"
      }
      result.onFailure { err ->
        statusMessageFlow.value =
          "Save shift failed: ${err.localizedMessage ?: "Check connection & inputs"}"
      }
    }
  }

  fun deleteShift(shift: ShiftEntity) {
    viewModelScope.launch {
      val result = firestoreRepository.deleteShift(currentUserId, shift.id)
      result.onSuccess { statusMessageFlow.value = "Shift deleted" }
      result.onFailure { err ->
        statusMessageFlow.value =
          "Delete failed: ${err.localizedMessage ?: "Unknown error"}"
      }
    }
  }

  fun restoreDeletedShift(shift: ShiftEntity) {
    viewModelScope.launch {
      val result = firestoreRepository.saveShift(currentUserId, shift.copy(id = 0L))
      result.onSuccess { statusMessageFlow.value = "Shift restored" }
      result.onFailure { err ->
        statusMessageFlow.value =
          "Restore failed: ${err.localizedMessage ?: "Unknown error"}"
      }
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
      val result =
        firestoreRepository.saveJob(
          currentUserId,
          JobEntity(
            id = id,
            name = cleanName,
            hourlyRate = hourlyRate.coerceAtLeast(0.0),
            colorHex = colorHex,
            isDefault = isDefault,
          ),
        )
      result.onSuccess {
        statusMessageFlow.value = if (id == 0L) "Added $cleanName" else "Updated $cleanName"
      }
      result.onFailure { err ->
        statusMessageFlow.value =
          "Failed to save job: ${err.localizedMessage ?: "Unknown error"}"
      }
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
      val result = firestoreRepository.deleteJobReassigningShifts(currentUserId, jobId)
      result.onSuccess { statusMessageFlow.value = "Job removed (shifts reassigned)" }
      result.onFailure { err ->
        statusMessageFlow.value =
          "Remove job failed: ${err.localizedMessage ?: "Unknown error"}"
      }
    }
  }

  fun loadSampleDataForSelectedMonth() {
    viewModelScope.launch {
      val defaultId =
        firestoreRepository
          .ensureDefaultJob(currentUserId, uiState.value.settings.hourlyRate)
          .getOrElse { err ->
            statusMessageFlow.value =
              "Unable to load sample data: ${err.localizedMessage ?: "Unknown error"}"
            return@launch
          }
      val currentJobs = uiState.value.jobs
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
      val result = firestoreRepository.insertShifts(currentUserId, samples)
      result.onSuccess {
        statusMessageFlow.value =
          "Loaded ${samples.size} sample shifts for ${ShiftCalculator.monthDisplayName(selectedMonthFlow.value)}"
      }
      result.onFailure { err ->
        statusMessageFlow.value =
          "Sample load failed: ${err.localizedMessage ?: "Unknown error"}"
      }
    }
  }

  fun updateSettings(settings: PayrollSettings) {
    viewModelScope.launch {
      settingsDataStore.updateSettings(settings)
      val result =
        firestoreRepository.saveSettings(
          userId = currentUserId,
          settings = settings,
          displayName = currentUserName,
          email = currentUserEmail,
        )
      result.onSuccess { statusMessageFlow.value = "Payroll settings saved" }
      result.onFailure { err ->
        statusMessageFlow.value =
          "Cloud settings sync failed: ${err.localizedMessage ?: "Unknown error"}"
      }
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
            val state = uiState.value
            val allShifts = state.ledger.entries.map { it.shift }.ifEmpty {
              (shiftsStream.value as? CloudStreamResult.Success)?.data ?: emptyList()
            }
            val allCloudShifts =
              (shiftsStream.value as? CloudStreamResult.Success)?.data ?: allShifts
            val allJobs = state.jobs
            val json =
              ExportHelper.serializeBackupJson(allCloudShifts, state.settings, allJobs)
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open backup file")
            allCloudShifts.size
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
      val payloadResult =
        withContext(Dispatchers.IO) {
          runCatching {
            val json =
              context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
              } ?: error("Unable to read backup file")
            ExportHelper.deserializeBackupJson(json)
          }
        }
      payloadResult.fold(
        onSuccess = { payload ->
          settingsDataStore.updateSettings(payload.settings)
          val cloudResult =
            firestoreRepository.restoreBackupData(
              userId = currentUserId,
              shifts = payload.shifts,
              jobs = payload.jobs,
              settings = payload.settings,
              replaceExisting = replaceExisting,
              displayName = currentUserName,
              email = currentUserEmail,
            )
          statusMessageFlow.value =
            cloudResult.fold(
              onSuccess = { count -> "Restored $count shifts & payroll settings to cloud" },
              onFailure = { err ->
                "Restore failed: ${err.localizedMessage ?: "Cloud write error"}"
              },
            )
        },
        onFailure = { err ->
          statusMessageFlow.value =
            "Restore failed: ${err.localizedMessage ?: "Invalid JSON file"}"
        },
      )
    }
  }

  fun clearMessage() {
    statusMessageFlow.value = null
  }

  fun askAiCoach(question: String) {
    val cleanPrompt = question.trim()
    if (cleanPrompt.isEmpty()) return

    aiCoachJob?.cancel()
    val historySnapshot = _aiChatMessages.value.map { it.isUser to it.text }
    _aiChatMessages.value =
      _aiChatMessages.value + AiChatMessage(id = ++aiMessageCounter, isUser = true, text = cleanPrompt)
    _aiCoachState.value = AiCoachUiState.Loading

    val state = uiState.value
    val ledgerContext =
      aiService.buildLedgerContext(
        year = state.selectedYear,
        month = state.selectedMonth,
        ledger = state.ledger,
        jobs = state.jobs,
        settings = state.settings,
        activeJobFilterName = state.activeJobFilterName,
        totalAllShiftsCount = state.totalAllShiftsCount,
      )

    aiCoachJob =
      viewModelScope.launch {
        try {
          val reply =
            aiService.streamCoachReply(
              userPrompt = cleanPrompt,
              ledgerContext = ledgerContext,
              priorHistory = historySnapshot,
              onStreamChunk = { partialText ->
                _aiCoachState.value = AiCoachUiState.Streaming(partialText)
              },
            )
          if (reply.isNotBlank()) {
            _aiChatMessages.value =
              _aiChatMessages.value +
                AiChatMessage(id = ++aiMessageCounter, isUser = false, text = reply)
            _aiCoachState.value = AiCoachUiState.Success(reply)
          } else {
            _aiCoachState.value = AiCoachUiState.Error("Gemini returned an empty response.")
          }
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "AI Coach streaming timed out after fallback attempt", e)
          _aiCoachState.value =
            AiCoachUiState.Error("AI analysis timed out. Please try again.")
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "AI Coach generation failed", e)
          _aiCoachState.value =
            AiCoachUiState.Error(e.localizedMessage ?: "Failed to reach Gemini AI.")
        }
      }
  }

  fun clearAiChat() {
    aiCoachJob?.cancel()
    _aiChatMessages.value = emptyList()
    _aiCoachState.value = AiCoachUiState.Idle
  }

  fun parseShiftWithAi(description: String, defaultDateIso: String) {
    val cleanDescription = description.trim()
    if (cleanDescription.isEmpty()) return

    aiParseJob?.cancel()
    _aiParseState.value = AiParseUiState.Loading
    val jobsSnapshot = uiState.value.jobs
    val todayIso = ShiftCalculator.todayIso()

    aiParseJob =
      viewModelScope.launch {
        try {
          val draft =
            aiService.parseNaturalShift(
              description = cleanDescription,
              jobs = jobsSnapshot,
              defaultDateIso = defaultDateIso,
              todayIso = todayIso,
            )
          _aiParseState.value = AiParseUiState.Success(draft)
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "Shift AI parsing timed out after fallback attempt", e)
          _aiParseState.value =
            AiParseUiState.Error("Quick-fill timed out. Please check details or fill manually.")
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "Shift AI parsing failed", e)
          _aiParseState.value =
            AiParseUiState.Error(e.localizedMessage ?: "Could not parse shift description.")
        }
      }
  }

  fun clearAiParseState() {
    aiParseJob?.cancel()
    _aiParseState.value = AiParseUiState.Idle
  }

  private companion object {
    const val TAG = "ShiftLedgerVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
