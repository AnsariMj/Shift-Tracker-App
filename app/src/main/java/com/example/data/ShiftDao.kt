package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftDao {
  @Query("SELECT * FROM shifts ORDER BY dateIso ASC, startMinutes ASC, id ASC")
  fun observeAllShifts(): Flow<List<ShiftEntity>>

  @Query("SELECT * FROM shifts ORDER BY dateIso ASC, startMinutes ASC, id ASC")
  suspend fun getAllShiftsOnce(): List<ShiftEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertShift(shift: ShiftEntity): Long

  @Update
  suspend fun updateShift(shift: ShiftEntity)

  @Query("DELETE FROM shifts WHERE id = :id")
  suspend fun deleteShiftById(id: Long)

  @Query("UPDATE shifts SET jobId = :newJobId WHERE jobId = :oldJobId")
  suspend fun reassignShiftsJob(oldJobId: Long, newJobId: Long)

  @Query("DELETE FROM shifts")
  suspend fun clearAllShifts()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(shifts: List<ShiftEntity>)

  @Transaction
  suspend fun replaceAllShifts(shifts: List<ShiftEntity>) {
    clearAllShifts()
    if (shifts.isNotEmpty()) {
      insertAll(shifts)
    }
  }
}
