# Shift Tracker

**Shift Tracker** is a modern, offline-first Android application built with Kotlin and Jetpack Compose for tracking daily work shifts, calculating payroll, and maintaining a chronological shift notebook with running cumulative totals.

Inspired by a traditional paper daily shift ledger (`Date`, `Day`, `Start – End`, `Daily Hours`, `Running Hours`, `Earned`, and `Running Earned`), Shift Tracker automates overnight calculations, break deductions, multi-job billing rates, overtime rules, and monthly reporting.

---

## Screenshots

| Dashboard & Daily Workload (Light) | Quick Shift Entry & Overnight (Dark) |
| :---: | :---: |
| <img src="docs/screenshots/dashboard_light.png" alt="Dashboard and Daily Workload in Light Mode" width="280" /> | <img src="docs/screenshots/shift_entry_dark.png" alt="Log Work Shift Sheet in Dark Mode" width="280" /> |

### Tablet / Wide Ledger Table View
<p align="center">
  <img src="docs/screenshots/ledger_table_tablet.png" alt="Wide Ledger Table View on Tablet" width="760" />
</p>

---

## Features

### 1. Quick Shift Entry & Smart Calculations
- **Date & Day Display:** Interactive Material 3 date picker defaulting to today with automatic day-of-week display (`Mon`, `Tue`, etc.).
- **12-Hour & 24-Hour Support:** Seamless toggle between `AM/PM` and `24:00` time formats across shift inputs and the ledger.
- **Smart Overnight Shift Detection:** Automatically handles shifts that cross midnight (e.g., `10:30 PM` to `12:30 AM` calculates as `2.00 hrs` with a `+1d` overnight badge).
- **Break Deductions & Shift Tags:** Quick preset chips (`0m`, `15m`, `30m`, `45m`, `60m`) or custom break minutes, plus shift tags (`Regular`, `Overtime`, `Extra Shift`, `Weekend`, `Night Shift`) or custom notes.
- **Live Shift Preview:** Real-time calculation of net hours and estimated base pay before saving.

### 2. Multiple Jobs & Clients
- **Job/Client Profiles:** Create and manage multiple employers or freelance clients, each with its own **name**, **hourly rate**, **color tag**, and **default** status.
- **Dashboard Filter Bar:** Switch instantly between **All Jobs** (combined ledger and totals) or an individual job/client to isolate hours, earnings, charts, and exports.
- **Safe Reassignment:** Deleting a job automatically reassigns its historical shifts to the remaining default job so no shift data is lost.

### 3. Dashboard, Analytics & Notebook Ledger
- **Live Summary Cards:** Displays **Total Hours**, **Estimated Gross Pay**, **Total Shifts**, and **Average Hours per Shift** for the selected month and job filter.
- **Interactive Daily Workload Bar Chart:** Native Compose bar chart visualizing total hours worked per day across the selected month, highlighting regular vs. overtime hours and letting you tap any day to inspect its exact hours and earnings.
- **Dual Ledger Views:**
  - **Mobile Card View:** Touch-friendly notebook cards displaying daily hours, running cumulative hours (`Σ`), daily earned, and running cumulative earned (`Σ`).
  - **Wide Table View:** Classic ledger columns (`Date & Day`, `Time`, `Daily Hrs`, `Running Hrs`, `Earned`, `Running Earned`, `Actions`) with a monthly grand total footer.
- **Month & Year Filtering:** Navigate month-by-month or jump directly via the period dropdown, with an empty-state illustration and a **Load Sample Data** action for quick testing.

### 4. Payroll Configuration & Theming
- **Currency & Overtime Rules:** Customize the currency symbol (`£`, `$`, `€`, `₹`, `¥`, etc.), fallback hourly rate, and optional **Overtime Multiplier** (supporting both **Per Shift** and **Monthly Total** hour thresholds).
- **Light, Dark & System Themes:** One-tap Sun/Moon toggle in the top bar plus **System / Light / Dark** selection in Settings, persisted across sessions.

### 5. Local Persistence, Exports & Backups
- **Offline Storage:** Shifts and jobs are stored locally in **Room (SQLite)** (`version 2` with `MIGRATION_1_2`); preferences are saved in **Jetpack DataStore**.
- **Export to CSV (Excel-Ready):** Exports the filtered monthly timesheet with UTF-8 BOM encoding, job/rate details, running hours, and running earnings via Android's Storage Access Framework (no storage permissions required).
- **Print / Save as PDF:** Renders a clean, employer-ready ledger report via Android's native `PrintManager`.
- **JSON Backup & Restore:** Full portable export and import (with **Replace All** or **Merge** options) for shifts, jobs, and payroll settings.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin |
| **UI Framework** | Jetpack Compose + Material Design 3 (`androidx.compose.material3`) |
| **Architecture** | MVVM (`AndroidViewModel` + `StateFlow` / `collectAsStateWithLifecycle`) + Repository Pattern |
| **Local Database** | Room (`androidx.room`) with KSP code generation |
| **Preferences** | Jetpack DataStore Preferences (`androidx.datastore.preferences`) |
| **Typography** | Bundled Google Fonts (`Plus Jakarta Sans` & `JetBrains Mono` with tabular numerals) |
| **Exports & Printing** | Android Storage Access Framework (CSV/JSON), `org.json`, Android `PrintManager` + `WebView` |
| **Testing** | JUnit 4 + Robolectric (`sdk = 36`) |

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # Edge-to-edge host, dynamic Light/Dark/System theme wiring
├── data/
│   ├── AppDatabase.kt                   # Room database (v2) with MIGRATION_1_2
│   ├── JobDao.kt                        # DAO for jobs/clients CRUD
│   ├── JobEntity.kt                     # Job entity & curated color palette
│   ├── PayrollSettings.kt               # Payroll, overtime, time format, and theme models
│   ├── SettingsDataStore.kt             # DataStore persistence for app preferences
│   ├── ShiftDao.kt                      # DAO for shifts CRUD & job reassignment
│   ├── ShiftEntity.kt                   # Shift entity (date, start/end minutes, break, note, jobId)
│   └── ShiftRepository.kt               # Unified repository over Room & DataStore
├── domain/
│   └── ShiftCalculator.kt               # Overnight math, running totals, overtime & workload aggregation
├── export/
│   └── ExportHelper.kt                  # CSV builder, printable HTML/PDF generator, JSON backup/restore
└── ui/
    ├── ShiftLedgerScreen.kt             # Main adaptive dashboard & ledger screen
    ├── ShiftLedgerViewModel.kt          # Reactive UI state & action handlers
    ├── components/
    │   ├── SummarySection.kt            # Period selector, job filter row & summary metric cards
    │   ├── TimesheetLedger.kt           # Mobile ledger cards, wide table & empty state
    │   └── WorkloadBarChartCard.kt      # Interactive daily workload bar chart
    ├── sheets/
    │   ├── JobsManagerSheet.kt          # Modal sheet & dialog to manage jobs/clients
    │   ├── SettingsAndExportSheets.kt   # Payroll/theme settings & export/backup sheets
    │   └── ShiftEntrySheet.kt           # Add/edit shift sheet with Date & Time pickers
    └── theme/
        ├── Color.kt                     # Slate, Indigo, Emerald & Amber palette tokens
        ├── Theme.kt                     # Material 3 Light/Dark schemes & semantic ledger tokens
        └── Type.kt                      # Plus Jakarta Sans & JetBrains Mono typography
```

---

## Getting Started

### Prerequisites
- **Android Studio** (Meerkat / Ladybug or newer recommended)
- **JDK 11** or higher
- **Android SDK** (`compileSdk 36`, `minSdk 24`, `targetSdk 36`)

### Build & Run
1. Clone the repository:
   ```bash
   git clone https://github.com/<your-username>/<your-repo-name>.git
   cd <your-repo-name>
   ```
2. Open the project in Android Studio and let Gradle sync, or build from the command line:
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. Run on an Android device or emulator (API 24+):
   ```bash
   ./gradlew :app:installDebug
   ```

### Run Unit & Robolectric Tests
```bash
./gradlew :app:testDebugUnitTest
```
The test suite (`ShiftCalculatorAndExportTest.kt` and `ExampleRobolectricTest.kt`) verifies overnight shift duration math, chronological running hours and running earned totals, per-shift and monthly overtime rules, multi-job filtering, daily workload aggregation, CSV escaping, and JSON backup/restore round-trips.

---

## Permissions & Privacy
Shift Tracker runs **100% offline** and requires **zero dangerous runtime permissions**. File exports and JSON backups/restores use Android's built-in Storage Access Framework (`CreateDocument` / `OpenDocument`).

---

## License
This project is open source and available under the [MIT License](LICENSE).
