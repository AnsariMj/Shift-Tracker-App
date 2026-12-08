package com.example.data

enum class OvertimeMode {
  PER_SHIFT,
  MONTHLY_TOTAL,
}

enum class AppThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
}

data class PayrollSettings(
  val currencySymbol: String = "£",
  val hourlyRate: Double = 12.00,
  val overtimeEnabled: Boolean = false,
  val overtimeMode: OvertimeMode = OvertimeMode.PER_SHIFT,
  val overtimeThresholdHours: Double = 8.0,
  val overtimeMultiplier: Double = 1.5,
  val use24HourTime: Boolean = false,
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
)
