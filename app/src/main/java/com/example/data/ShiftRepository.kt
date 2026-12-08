package com.example.data

import kotlinx.coroutines.flow.Flow

class ShiftRepository(
  private val shiftDao: ShiftDao,
  private val jobDao: JobDao,
  private val settingsDataStore: SettingsDataStore,
) {
  val allShifts: Flow<List<ShiftEntity>> = shiftDao.observeAllShifts()
  val allJobs: Flow<List<JobEntity>> = jobDao.observeAllJobs()
  val settings: Flow<PayrollSettings> = settingsDataStore.settingsFlow

  suspend fun getAllShiftsOnce(): List<ShiftEntity> = shiftDao.getAllShiftsOnce()

  suspend fun getAllJobsOnce(): List<JobEntity> = jobDao.getAllJobsOnce()

  suspend fun ensureDefaultJob(defaultHourlyRate: Double): Long {
    val existing = jobDao.getAllJobsOnce()
    if (existing.isNotEmpty()) {
      return existing.firstOrNull { it.isDefault }?.id ?: existing.first().id
    }
    return jobDao.insertJob(
      JobEntity(
        id = 1L,
        name = "Main Job",
        hourlyRate = defaultHourlyRate,
        colorHex = JobColorPalette.colors.first(),
        isDefault = true,
      )
    )
  }

  suspend fun saveShift(shift: ShiftEntity) {
    if (shift.id == 0L) {
      shiftDao.insertShift(shift)
    } else {
      shiftDao.updateShift(shift)
    }
  }

  suspend fun insertShifts(shifts: List<ShiftEntity>) {
    shiftDao.insertAll(shifts)
  }

  suspend fun replaceAllShifts(shifts: List<ShiftEntity>) {
    shiftDao.replaceAllShifts(shifts)
  }

  suspend fun deleteShift(id: Long) {
    shiftDao.deleteShiftById(id)
  }

  suspend fun saveJob(job: JobEntity): Long {
    val id =
      if (job.id == 0L) {
        jobDao.insertJob(job)
      } else {
        jobDao.updateJob(job)
        job.id
      }
    if (job.isDefault) {
      jobDao.setDefaultJob(id)
    }
    return id
  }

  suspend fun deleteJobReassigningShifts(jobId: Long) {
    val all = jobDao.getAllJobsOnce()
    if (all.size <= 1) return
    val fallback = all.firstOrNull { it.id != jobId && it.isDefault } ?: all.first { it.id != jobId }
    shiftDao.reassignShiftsJob(oldJobId = jobId, newJobId = fallback.id)
    jobDao.deleteJobById(jobId)
    if (all.firstOrNull { it.id == jobId }?.isDefault == true) {
      jobDao.setDefaultJob(fallback.id)
    }
  }

  suspend fun replaceAllData(shifts: List<ShiftEntity>, jobs: List<JobEntity>) {
    if (jobs.isNotEmpty()) {
      jobDao.replaceAllJobs(jobs)
    }
    shiftDao.replaceAllShifts(shifts)
  }

  suspend fun insertJobsAndShifts(shifts: List<ShiftEntity>, jobs: List<JobEntity>) {
    if (jobs.isNotEmpty()) {
      jobDao.insertAllJobs(jobs)
    }
    if (shifts.isNotEmpty()) {
      shiftDao.insertAll(shifts)
    }
  }

  suspend fun updateSettings(settings: PayrollSettings) {
    settingsDataStore.updateSettings(settings)
  }
}
