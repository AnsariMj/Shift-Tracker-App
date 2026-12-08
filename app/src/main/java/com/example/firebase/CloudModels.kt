package com.example.firebase

import androidx.annotation.Keep
import com.example.data.AppThemeMode
import com.example.data.JobColorPalette
import com.example.data.JobEntity
import com.example.data.OvertimeMode
import com.example.data.PayrollSettings
import com.example.data.ShiftEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserSettings(
  val userId: String = "",
  val currencySymbol: String = "£",
  val hourlyRate: Double = 12.00,
  val overtimeEnabled: Boolean = false,
  val overtimeMode: String = OvertimeMode.PER_SHIFT.name,
  val overtimeThresholdHours: Double = 8.0,
  val overtimeMultiplier: Double = 1.5,
  val use24HourTime: Boolean = false,
  val themeMode: String = AppThemeMode.SYSTEM.name,
  val displayName: String? = null,
  val email: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toPayrollSettings(): PayrollSettings {
    val safeOtMode =
      OvertimeMode.entries.firstOrNull { it.name == overtimeMode } ?: OvertimeMode.PER_SHIFT
    val safeThemeMode =
      AppThemeMode.entries.firstOrNull { it.name == themeMode } ?: AppThemeMode.SYSTEM
    return PayrollSettings(
      currencySymbol = currencySymbol.ifBlank { "£" },
      hourlyRate = hourlyRate.coerceAtLeast(0.0),
      overtimeEnabled = overtimeEnabled,
      overtimeMode = safeOtMode,
      overtimeThresholdHours = overtimeThresholdHours.coerceAtLeast(0.5),
      overtimeMultiplier = overtimeMultiplier.coerceAtLeast(1.0),
      use24HourTime = use24HourTime,
      themeMode = safeThemeMode,
    )
  }
}

@Keep
@IgnoreExtraProperties
data class CloudJob(
  @DocumentId val docId: String = "",
  val userId: String = "",
  val jobId: Long = 0L,
  val name: String = "",
  val hourlyRate: Double = 12.0,
  val colorHex: Long = JobColorPalette.colors.first(),
  val defaultJob: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toJobEntity(): JobEntity {
    val resolvedId = if (jobId > 0L) jobId else docId.removePrefix("job_").toLongOrNull() ?: 1L
    return JobEntity(
      id = resolvedId,
      name = name.ifBlank { "Main Job" },
      hourlyRate = hourlyRate.coerceAtLeast(0.0),
      colorHex = colorHex,
      isDefault = defaultJob,
      createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class CloudShift(
  @DocumentId val docId: String = "",
  val userId: String = "",
  val shiftId: Long = 0L,
  val dateIso: String = "",
  val startMinutes: Int = 540,
  val endMinutes: Int = 1020,
  val breakMinutes: Int = 0,
  val note: String = "",
  val jobId: Long = 1L,
  val jobDocId: String = "job_1",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toShiftEntity(): ShiftEntity {
    val resolvedId = if (shiftId > 0L) shiftId else docId.removePrefix("shift_").toLongOrNull() ?: 0L
    val resolvedJobId = if (jobId > 0L) jobId else jobDocId.removePrefix("job_").toLongOrNull() ?: 1L
    return ShiftEntity(
      id = resolvedId,
      dateIso = dateIso,
      startMinutes = startMinutes.coerceIn(0, 1439),
      endMinutes = endMinutes.coerceIn(0, 1439),
      breakMinutes = breakMinutes.coerceIn(0, 1440),
      note = note,
      jobId = resolvedJobId,
      createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
  }
}
