package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "shift_ledger_settings")

class SettingsDataStore(private val context: Context) {
  private object Keys {
    val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
    val HOURLY_RATE = doublePreferencesKey("hourly_rate")
    val OVERTIME_ENABLED = booleanPreferencesKey("overtime_enabled")
    val OVERTIME_MODE = stringPreferencesKey("overtime_mode")
    val OVERTIME_THRESHOLD_HOURS = doublePreferencesKey("overtime_threshold_hours")
    val OVERTIME_MULTIPLIER = doublePreferencesKey("overtime_multiplier")
    val USE_24_HOUR_TIME = booleanPreferencesKey("use_24_hour_time")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val LEGACY_MIGRATED_UID = stringPreferencesKey("legacy_migrated_uid")
  }

  val settingsFlow: Flow<PayrollSettings> =
    context.settingsDataStore.data.map { prefs ->
      val modeName = prefs[Keys.OVERTIME_MODE] ?: OvertimeMode.PER_SHIFT.name
      val mode =
        runCatching { OvertimeMode.valueOf(modeName) }.getOrDefault(OvertimeMode.PER_SHIFT)
      val themeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
      val themeMode =
        runCatching { AppThemeMode.valueOf(themeName) }.getOrDefault(AppThemeMode.SYSTEM)
      PayrollSettings(
        currencySymbol = prefs[Keys.CURRENCY_SYMBOL]?.ifBlank { "£" } ?: "£",
        hourlyRate = prefs[Keys.HOURLY_RATE] ?: 12.00,
        overtimeEnabled = prefs[Keys.OVERTIME_ENABLED] ?: false,
        overtimeMode = mode,
        overtimeThresholdHours = prefs[Keys.OVERTIME_THRESHOLD_HOURS] ?: 8.0,
        overtimeMultiplier = prefs[Keys.OVERTIME_MULTIPLIER] ?: 1.5,
        use24HourTime = prefs[Keys.USE_24_HOUR_TIME] ?: false,
        themeMode = themeMode,
      )
    }

  suspend fun isLegacyMigrationDone(): Boolean {
    val prefs = context.settingsDataStore.data.first()
    return !prefs[Keys.LEGACY_MIGRATED_UID].isNullOrBlank()
  }

  suspend fun markLegacyMigrationDone(userId: String) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.LEGACY_MIGRATED_UID] = userId
    }
  }

  suspend fun updateSettings(settings: PayrollSettings) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.CURRENCY_SYMBOL] = settings.currencySymbol.ifBlank { "£" }
      prefs[Keys.HOURLY_RATE] = settings.hourlyRate.coerceAtLeast(0.0)
      prefs[Keys.OVERTIME_ENABLED] = settings.overtimeEnabled
      prefs[Keys.OVERTIME_MODE] = settings.overtimeMode.name
      prefs[Keys.OVERTIME_THRESHOLD_HOURS] = settings.overtimeThresholdHours.coerceAtLeast(0.5)
      prefs[Keys.OVERTIME_MULTIPLIER] = settings.overtimeMultiplier.coerceAtLeast(1.0)
      prefs[Keys.USE_24_HOUR_TIME] = settings.use24HourTime
      prefs[Keys.THEME_MODE] = settings.themeMode.name
    }
  }
}
