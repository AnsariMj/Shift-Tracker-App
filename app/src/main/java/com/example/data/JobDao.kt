package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JobDao {
  @Query("SELECT * FROM jobs ORDER BY isDefault DESC, createdAt ASC, id ASC")
  fun observeAllJobs(): Flow<List<JobEntity>>

  @Query("SELECT * FROM jobs ORDER BY isDefault DESC, createdAt ASC, id ASC")
  suspend fun getAllJobsOnce(): List<JobEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertJob(job: JobEntity): Long

  @Update
  suspend fun updateJob(job: JobEntity)

  @Query("DELETE FROM jobs WHERE id = :id")
  suspend fun deleteJobById(id: Long)

  @Query("DELETE FROM jobs")
  suspend fun clearAllJobs()

  @Query("UPDATE jobs SET isDefault = (id = :defaultId)")
  suspend fun setDefaultJob(defaultId: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAllJobs(jobs: List<JobEntity>)

  @Transaction
  suspend fun replaceAllJobs(jobs: List<JobEntity>) {
    clearAllJobs()
    if (jobs.isNotEmpty()) {
      insertAllJobs(jobs)
    }
  }
}
