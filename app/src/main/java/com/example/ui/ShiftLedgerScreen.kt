package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppThemeMode
import com.example.data.ShiftEntity
import com.example.domain.ShiftCalculator
import com.example.export.ExportHelper
import com.example.ui.components.EmptyMonthLedgerCard
import com.example.ui.components.JobFilterRow
import com.example.ui.components.LedgerCardRow
import com.example.ui.components.LedgerSectionHeader
import com.example.ui.components.NotebookTimesheetTable
import com.example.ui.components.PeriodAndRateHeader
import com.example.ui.components.SummaryCardsGrid
import com.example.ui.components.WorkloadBarChartCard
import com.example.ui.sheets.AiCoachSheet
import com.example.ui.sheets.ExportAndBackupSheet
import com.example.ui.sheets.JobsManagerSheet
import com.example.ui.sheets.PayrollSettingsSheet
import com.example.ui.sheets.ShiftEntrySheet
import com.example.ui.theme.LocalLedgerColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftLedgerScreen(
  viewModel: ShiftLedgerViewModel,
  isDarkTheme: Boolean = false,
  onSignOut: (() -> Unit)? = null,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val aiCoachState by viewModel.aiCoachState.collectAsStateWithLifecycle()
  val aiMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
  val aiParseState by viewModel.aiParseState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current

  var showShiftSheet by remember { mutableStateOf(false) }
  var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }
  var showSettingsSheet by remember { mutableStateOf(false) }
  var showExportSheet by remember { mutableStateOf(false) }
  var showJobsSheet by remember { mutableStateOf(false) }
  var showAiCoachSheet by remember { mutableStateOf(false) }
  var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

  // SAF Launchers (Zero storage permission required)
  val csvExportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      uri?.let { viewModel.exportCsvToUri(context, it) }
    }

  val jsonBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
      uri ->
      uri?.let { viewModel.exportBackupJsonToUri(context, it) }
    }

  val jsonRestoreLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        pendingRestoreUri = uri
      }
    }

  LaunchedEffect(uiState.statusMessage) {
    val msg = uiState.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
      viewModel.clearMessage()
    }
  }

  val monthTitle =
    "${ShiftCalculator.monthDisplayName(uiState.selectedMonth)} ${uiState.selectedYear}"

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
          ),
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primary,
            ) {
              Icon(
                imageVector = Icons.Outlined.Book,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(7.dp).size(18.dp),
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
              )
              Text(
                text = stringResource(id = R.string.subtitle_notebook),
                style = MaterialTheme.typography.labelMedium,
                color = ledgerColors.subtleText,
              )
            }
          }
        },
        actions = {
          IconButton(
            onClick = { showAiCoachSheet = true },
            modifier = Modifier.size(48.dp).testTag("open_ai_coach_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.AutoAwesome,
              contentDescription = "Open Shift Tracker AI",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = {
              val nextMode = if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
              viewModel.updateSettings(uiState.settings.copy(themeMode = nextMode))
            },
            modifier = Modifier.size(48.dp).testTag("theme_toggle_button"),
          ) {
            Icon(
              imageVector =
                if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
              contentDescription =
                if (isDarkTheme) "Switch to light theme" else "Switch to dark theme",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          IconButton(
            onClick = { showExportSheet = true },
            modifier = Modifier.size(48.dp).testTag("open_export_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.IosShare,
              contentDescription = "Export, print or backup",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          IconButton(
            onClick = { showSettingsSheet = true },
            modifier = Modifier.size(48.dp).testTag("open_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Settings,
              contentDescription = "Payroll settings",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        },
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = {
          editingShift = null
          showShiftSheet = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("fab_log_shift"),
        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
        text = { Text(stringResource(id = R.string.action_log_shift)) },
      )
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
      contentAlignment = Alignment.TopCenter,
    ) {
      val isWideScreen = maxWidth >= 700.dp
      val effectiveTableMode =
        when (uiState.displayMode) {
          LedgerDisplayMode.AUTO -> isWideScreen
          LedgerDisplayMode.TABLE -> true
          LedgerDisplayMode.CARDS -> false
        }

      LazyColumn(
        modifier = Modifier.widthIn(max = 1080.dp).fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = if (isWideScreen) 24.dp else 16.dp,
            end = if (isWideScreen) 24.dp else 16.dp,
            top = 14.dp,
            bottom = 96.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (uiState.isLoadingCloud) {
          item(key = "cloud_loading") {
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth().testTag("cloud_sync_loading")
            )
          }
        }

        uiState.cloudError?.let { errorMsg ->
          item(key = "cloud_error") {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth().testTag("cloud_sync_error"),
            ) {
              Text(
                text = "Cloud sync error: $errorMsg",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        item(key = "period_header") {
          PeriodAndRateHeader(
            selectedYear = uiState.selectedYear,
            selectedMonth = uiState.selectedMonth,
            availableYears = uiState.availableYears,
            settings = uiState.settings,
            onPreviousMonth = viewModel::previousMonth,
            onNextMonth = viewModel::nextMonth,
            onSelectMonthYear = viewModel::selectMonthYear,
            onOpenSettings = { showSettingsSheet = true },
          )
        }

        item(key = "job_filter") {
          JobFilterRow(
            jobs = uiState.jobs,
            selectedJobId = uiState.selectedJobId,
            settings = uiState.settings,
            onSelectJob = viewModel::selectJobFilter,
            onManageJobs = { showJobsSheet = true },
          )
        }

        item(key = "summary_cards") {
          val selectedJob = uiState.jobs.firstOrNull { it.id == uiState.selectedJobId }
          SummaryCardsGrid(
            summary = uiState.ledger.summary,
            settings = uiState.settings,
            isWideScreen = isWideScreen,
            selectedJob = selectedJob,
            totalJobsCount = uiState.jobs.size,
          )
        }

        if (uiState.ledger.entries.isNotEmpty()) {
          item(key = "workload_chart") {
            val dailyPoints =
              remember(uiState.ledger, uiState.selectedYear, uiState.selectedMonth) {
                ShiftCalculator.computeDailyWorkloadForMonth(
                  uiState.ledger,
                  uiState.selectedYear,
                  uiState.selectedMonth,
                )
              }
            WorkloadBarChartCard(
              dailyPoints = dailyPoints,
              year = uiState.selectedYear,
              month = uiState.selectedMonth,
              settings = uiState.settings,
            )
          }
        }

        item(key = "ledger_header") {
          LedgerSectionHeader(
            entryCount = uiState.ledger.entries.size,
            effectiveTableMode = effectiveTableMode,
            onToggleMode = viewModel::setDisplayMode,
          )
        }

        if (uiState.ledger.entries.isEmpty()) {
          item(key = "empty_state") {
            EmptyMonthLedgerCard(
              year = uiState.selectedYear,
              month = uiState.selectedMonth,
              onAddShift = {
                editingShift = null
                showShiftSheet = true
              },
              onLoadSampleData = viewModel::loadSampleDataForSelectedMonth,
            )
          }
        } else if (effectiveTableMode) {
          item(key = "ledger_table") {
            NotebookTimesheetTable(
              ledger = uiState.ledger,
              settings = uiState.settings,
              isWideScreen = isWideScreen,
              onEdit = { shift ->
                editingShift = shift
                showShiftSheet = true
              },
              onDelete = { shift ->
                viewModel.deleteShift(shift)
                scope.launch {
                  val res =
                    snackbarHostState.showSnackbar(
                      message = "Shift removed",
                      actionLabel = "Undo",
                      duration = SnackbarDuration.Short,
                    )
                  if (res == SnackbarResult.ActionPerformed) {
                    viewModel.restoreDeletedShift(shift)
                  }
                }
              },
            )
          }
        } else {
          items(
            items = uiState.ledger.entries,
            key = { it.shift.id },
          ) { entry ->
            LedgerCardRow(
              entry = entry,
              settings = uiState.settings,
              onEdit = { shift ->
                editingShift = shift
                showShiftSheet = true
              },
              onDelete = { shift ->
                viewModel.deleteShift(shift)
                scope.launch {
                  val res =
                    snackbarHostState.showSnackbar(
                      message = "Shift removed",
                      actionLabel = "Undo",
                      duration = SnackbarDuration.Short,
                    )
                  if (res == SnackbarResult.ActionPerformed) {
                    viewModel.restoreDeletedShift(shift)
                  }
                }
              },
            )
          }
        }

        item(key = "bottom_spacer") {
          Spacer(modifier = Modifier.height(8.dp))
        }
      }
    }
  }

  // Quick Shift Entry / Edit Sheet
  if (showShiftSheet) {
    val defaultJobId =
      uiState.selectedJobId
        ?: uiState.jobs.firstOrNull { it.isDefault }?.id
        ?: uiState.jobs.firstOrNull()?.id
        ?: 1L
    ShiftEntrySheet(
      editingShift = editingShift,
      defaultYear = uiState.selectedYear,
      defaultMonth = uiState.selectedMonth,
      settings = uiState.settings,
      jobs = uiState.jobs,
      initialJobId = editingShift?.jobId ?: defaultJobId,
      aiParseState = aiParseState,
      onParseWithAi = viewModel::parseShiftWithAi,
      onClearAiParse = viewModel::clearAiParseState,
      onManageJobs = {
        showShiftSheet = false
        showJobsSheet = true
      },
      onToggleTimeFormat = { use24 ->
        viewModel.updateSettings(uiState.settings.copy(use24HourTime = use24))
      },
      onSave = { id, dateIso, startMins, endMins, breakMins, note, jobId ->
        viewModel.saveShift(id, dateIso, startMins, endMins, breakMins, note, jobId)
        showShiftSheet = false
        editingShift = null
      },
      onDismiss = {
        showShiftSheet = false
        editingShift = null
      },
    )
  }

  // Shift Tracker AI Coach Sheet
  if (showAiCoachSheet) {
    AiCoachSheet(
      monthTitle = monthTitle,
      activeJobFilterName = uiState.activeJobFilterName,
      summary = uiState.ledger.summary,
      settings = uiState.settings,
      coachState = aiCoachState,
      messages = aiMessages,
      onAskQuestion = viewModel::askAiCoach,
      onClearChat = viewModel::clearAiChat,
      onDismiss = { showAiCoachSheet = false },
    )
  }

  // Jobs & Clients Manager Sheet
  if (showJobsSheet) {
    JobsManagerSheet(
      jobs = uiState.jobs,
      shiftCountsByJob = uiState.shiftCountsByJob,
      settings = uiState.settings,
      onSaveJob = viewModel::saveJob,
      onDeleteJob = viewModel::deleteJob,
      onDismiss = { showJobsSheet = false },
    )
  }

  // Payroll & Display Settings Sheet
  if (showSettingsSheet) {
    PayrollSettingsSheet(
      currentSettings = uiState.settings,
      userEmail = uiState.userEmail,
      userName = uiState.userName,
      onSignOut = onSignOut,
      onSave = { updated ->
        viewModel.updateSettings(updated)
        showSettingsSheet = false
      },
      onDismiss = { showSettingsSheet = false },
    )
  }

  // Export, Print/PDF & Backup Sheet
  if (showExportSheet) {
    ExportAndBackupSheet(
      monthTitle = monthTitle,
      hasShiftsInMonth = uiState.ledger.entries.isNotEmpty(),
      totalStoredShifts = uiState.totalAllShiftsCount,
      onExportCsv = {
        val filename =
          "ShiftTracker_${ShiftCalculator.monthPrefix(uiState.selectedYear, uiState.selectedMonth)}.csv"
        csvExportLauncher.launch(filename)
      },
      onPrintPdf = {
        ExportHelper.printLedgerAsPdf(
          context = context,
          ledger = uiState.ledger,
          year = uiState.selectedYear,
          month = uiState.selectedMonth,
          settings = uiState.settings,
          activeJobFilterName = uiState.activeJobFilterName,
        )
      },
      onBackupJson = {
        val filename = "ShiftTracker_Backup_${ShiftCalculator.todayIso()}.json"
        jsonBackupLauncher.launch(filename)
      },
      onRestoreJson = {
        jsonRestoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
      },
      onLoadSampleData = viewModel::loadSampleDataForSelectedMonth,
      onDismiss = { showExportSheet = false },
    )
  }

  // JSON Restore Confirmation Dialog (Replace vs Merge)
  pendingRestoreUri?.let { uri ->
    AlertDialog(
      onDismissRequest = { pendingRestoreUri = null },
      title = { Text("Restore JSON Backup") },
      text = {
        Text(
          "Would you like to replace your existing shifts with this backup, or merge the backup shifts with your current data?"
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.restoreBackupJsonFromUri(context, uri, replaceExisting = true)
            pendingRestoreUri = null
          }
        ) {
          Text("Replace All")
        }
      },
      dismissButton = {
        Row {
          TextButton(onClick = { pendingRestoreUri = null }) {
            Text("Cancel")
          }
          TextButton(
            onClick = {
              viewModel.restoreBackupJsonFromUri(context, uri, replaceExisting = false)
              pendingRestoreUri = null
            }
          ) {
            Text("Merge")
          }
        }
      },
    )
  }
}
