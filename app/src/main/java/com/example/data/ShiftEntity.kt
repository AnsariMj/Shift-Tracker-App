package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shifts")
data class ShiftEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val dateIso: String, // YYYY-MM-DD
  val startMinutes: Int, // 0..1439
  val endMinutes: Int, // 0..1439
  val breakMinutes: Int = 0,
  val note: String = "",
  val jobId: Long = 1L,
  val createdAt: Long = System.currentTimeMillis(),
)
