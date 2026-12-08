package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "jobs")
data class JobEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val hourlyRate: Double,
  val colorHex: Long = 0xFF4F46E5L,
  val isDefault: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

object JobColorPalette {
  val colors: List<Long> =
    listOf(
      0xFF4F46E5L, // Indigo
      0xFF059669L, // Emerald
      0xFFD97706L, // Amber
      0xFFE11D48L, // Rose
      0xFF0284C7L, // Sky
      0xFF7C3AEDL, // Violet
    )
}
