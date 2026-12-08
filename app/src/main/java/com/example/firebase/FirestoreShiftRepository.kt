package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.JobColorPalette
import com.example.data.JobEntity
import com.example.data.PayrollSettings
import com.example.data.ShiftEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreShiftRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private val idCounter = AtomicLong(System.currentTimeMillis() * 10L)

  private fun nextPositiveId(): Long {
    val nowFloor = System.currentTimeMillis() * 10L
    return idCounter.updateAndGet { prev -> maxOf(prev + 1L, nowFloor) }
  }

  private fun requireUserId(expectedUserId: String): String {
    val uid =
      auth.currentUser?.uid
        ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user Firestore operation." }
    return uid
  }

  private fun userDocRef(uid: String) = db.collection("users").document(uid)

  private fun jobsCollection(uid: String) = userDocRef(uid).collection("jobs")

  private fun shiftsCollection(uid: String) = userDocRef(uid).collection("shifts")

  fun observeUserSettings(userId: String): Flow<PayrollSettings?> = flow {
    requireUserId(userId)
    val path = "users/$userId"
    emitAll(
      userDocRef(userId)
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) {
            null
          } else {
            snapshot
              .toObject(
                CloudUserSettings::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
              ?.toPayrollSettings()
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeJobs(userId: String): Flow<List<JobEntity>> = flow {
    requireUserId(userId)
    val path = "users/$userId/jobs"
    emitAll(
      jobsCollection(userId)
        .snapshots()
        .map { snapshot ->
          val cloudJobs =
            snapshot.toObjects(
              CloudJob::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          cloudJobs
            .sortedWith(
              compareBy<CloudJob>({ it.createdAt ?: Timestamp(0, 0) }, { it.jobId })
            )
            .map { it.toJobEntity() }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeShifts(userId: String): Flow<List<ShiftEntity>> = flow {
    requireUserId(userId)
    val path = "users/$userId/shifts"
    emitAll(
      shiftsCollection(userId)
        .snapshots()
        .map { snapshot ->
          val cloudShifts =
            snapshot.toObjects(
              CloudShift::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          cloudShifts
            .map { it.toShiftEntity() }
            .sortedWith(compareBy<ShiftEntity>({ it.dateIso }, { it.startMinutes }, { it.id }))
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun initializeUserWorkspaceIfNeeded(
    userId: String,
    displayName: String?,
    email: String?,
    fallbackSettings: PayrollSettings,
    legacyJobs: List<JobEntity>,
    legacyShifts: List<ShiftEntity>,
  ): Result<Boolean> {
    var path = "users/$userId"
    return try {
      val uid = requireUserId(userId)
      val userSnap = userDocRef(uid).get().await()
      if (!userSnap.exists()) {
        val settingsPayload =
          buildSettingsCreateMap(uid, fallbackSettings, displayName, email)
        userDocRef(uid).set(settingsPayload).await()
      }

      path = "users/$uid/jobs"
      val existingJobs = jobsCollection(uid).get().await()
      if (existingJobs.isEmpty) {
        val batch = db.batch()
        val jobsToSeed =
          if (legacyJobs.isNotEmpty()) {
            legacyJobs.mapIndexed { index, job ->
              val validId = if (job.id > 0L) job.id else (index + 1L)
              job.copy(id = validId)
            }
          } else {
            listOf(
              JobEntity(
                id = 1L,
                name = "Main Job",
                hourlyRate = fallbackSettings.hourlyRate.coerceIn(0.0, 100000.0),
                colorHex = JobColorPalette.colors.first(),
                isDefault = true,
              )
            )
          }
        val validJobIds = jobsToSeed.map { it.id }.toSet()
        val fallbackJobId =
          jobsToSeed.firstOrNull { it.isDefault }?.id ?: jobsToSeed.first().id

        jobsToSeed.forEach { job ->
          val jobRef = jobsCollection(uid).document("job_${job.id}")
          batch.set(jobRef, buildJobCreateMap(uid, job.id, job))
        }

        val migratedLegacy = legacyShifts.isNotEmpty()
        legacyShifts.take(400).forEach { shift ->
          val sid = if (shift.id > 0L) shift.id else nextPositiveId()
          val targetJobId = if (shift.jobId in validJobIds) shift.jobId else fallbackJobId
          if (shift.startMinutes != shift.endMinutes && shift.dateIso.length == 10) {
            val shiftRef = shiftsCollection(uid).document("shift_$sid")
            batch.set(
              shiftRef,
              buildShiftCreateMap(uid, sid, shift.copy(id = sid, jobId = targetJobId)),
            )
          }
        }
        batch.commit().await()
        Result.success(migratedLegacy)
      } else {
        Result.success(false)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveSettings(
    userId: String,
    settings: PayrollSettings,
    displayName: String?,
    email: String?,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId(userId)
      validateSettings(settings)
      val docRef = userDocRef(uid)
      val snapshot = docRef.get().await()
      if (snapshot.exists()) {
        docRef.update(buildSettingsUpdateMap(settings, displayName, email)).await()
      } else {
        docRef.set(buildSettingsCreateMap(uid, settings, displayName, email)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun ensureDefaultJob(userId: String, defaultHourlyRate: Double): Result<Long> {
    val path = "users/$userId/jobs"
    return try {
      val uid = requireUserId(userId)
      val snap = jobsCollection(uid).get().await()
      val existing =
        snap.toObjects(CloudJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      if (existing.isNotEmpty()) {
        val defaultJob = existing.firstOrNull { it.defaultJob } ?: existing.first()
        Result.success(defaultJob.jobId)
      } else {
        val newJob =
          JobEntity(
            id = 1L,
            name = "Main Job",
            hourlyRate = defaultHourlyRate.coerceIn(0.0, 100000.0),
            colorHex = JobColorPalette.colors.first(),
            isDefault = true,
          )
        jobsCollection(uid).document("job_1").set(buildJobCreateMap(uid, 1L, newJob)).await()
        Result.success(1L)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveShift(userId: String, shift: ShiftEntity): Result<Long> {
    val isCreate = shift.id <= 0L
    val resolvedId = if (isCreate) nextPositiveId() else shift.id
    val docId = "shift_$resolvedId"
    val path = "users/$userId/shifts/$docId"
    return try {
      val uid = requireUserId(userId)
      val sanitized = sanitizeShift(shift)
      validateShift(sanitized)

      val docRef = shiftsCollection(uid).document(docId)
      if (isCreate) {
        docRef.set(buildShiftCreateMap(uid, resolvedId, sanitized)).await()
      } else {
        val existingSnap = docRef.get().await()
        if (existingSnap.exists()) {
          docRef.update(buildShiftUpdateMap(sanitized)).await()
        } else {
          docRef.set(buildShiftCreateMap(uid, resolvedId, sanitized)).await()
        }
      }
      Result.success(resolvedId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun insertShifts(userId: String, shifts: List<ShiftEntity>): Result<Unit> {
    val path = "users/$userId/shifts"
    return try {
      val uid = requireUserId(userId)
      if (shifts.isEmpty()) return Result.success(Unit)
      shifts.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { rawShift ->
          val sanitized = sanitizeShift(rawShift)
          validateShift(sanitized)
          val sid = if (sanitized.id > 0L) sanitized.id else nextPositiveId()
          val docRef = shiftsCollection(uid).document("shift_$sid")
          batch.set(docRef, buildShiftCreateMap(uid, sid, sanitized))
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteShift(userId: String, shiftId: Long): Result<Unit> {
    val docId = "shift_$shiftId"
    val path = "users/$userId/shifts/$docId"
    return try {
      val uid = requireUserId(userId)
      require(shiftId > 0L) { "Invalid shift ID for delete" }
      shiftsCollection(uid).document(docId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveJob(userId: String, job: JobEntity): Result<Long> {
    val isCreate = job.id <= 0L
    val resolvedId = if (isCreate) nextPositiveId() else job.id
    val docId = "job_$resolvedId"
    val path = "users/$userId/jobs/$docId"
    return try {
      val uid = requireUserId(userId)
      val cleanName = job.name.trim().take(80)
      require(cleanName.isNotEmpty()) { "Job name cannot be blank" }
      val cleanRate = job.hourlyRate.coerceIn(0.0, 100000.0)
      val sanitized = job.copy(id = resolvedId, name = cleanName, hourlyRate = cleanRate)

      val existingJobs =
        jobsCollection(uid)
          .get()
          .await()
          .toObjects(CloudJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

      val batch = db.batch()
      val targetRef = jobsCollection(uid).document(docId)
      val existsInCloud = existingJobs.any { it.jobId == resolvedId }
      if (!existsInCloud) {
        batch.set(targetRef, buildJobCreateMap(uid, resolvedId, sanitized))
      } else {
        batch.update(targetRef, buildJobUpdateMap(sanitized))
      }

      if (sanitized.isDefault) {
        existingJobs
          .filter { it.jobId != resolvedId && it.defaultJob }
          .forEach { other ->
            batch.update(
              jobsCollection(uid).document("job_${other.jobId}"),
              mapOf("defaultJob" to false, "updatedAt" to FieldValue.serverTimestamp()),
            )
          }
      }

      batch.commit().await()
      Result.success(resolvedId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteJobReassigningShifts(userId: String, jobId: Long): Result<Unit> {
    val path = "users/$userId/jobs/job_$jobId"
    return try {
      val uid = requireUserId(userId)
      val allJobs =
        jobsCollection(uid)
          .get()
          .await()
          .toObjects(CloudJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      if (allJobs.size <= 1) {
        return Result.failure(IllegalStateException("At least one job is required"))
      }

      val targetJob = allJobs.firstOrNull { it.jobId == jobId } ?: return Result.success(Unit)
      val fallback =
        allJobs.firstOrNull { it.jobId != jobId && it.defaultJob }
          ?: allJobs.first { it.jobId != jobId }

      val affectedShifts =
        shiftsCollection(uid)
          .get()
          .await()
          .toObjects(CloudShift::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .filter { it.jobId == jobId }

      val batch = db.batch()
      affectedShifts.forEach { shift ->
        batch.update(
          shiftsCollection(uid).document(shift.docId),
          mapOf(
            "jobId" to fallback.jobId,
            "jobDocId" to "job_${fallback.jobId}",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      if (targetJob.defaultJob) {
        batch.update(
          jobsCollection(uid).document("job_${fallback.jobId}"),
          mapOf("defaultJob" to true, "updatedAt" to FieldValue.serverTimestamp()),
        )
      }
      batch.delete(jobsCollection(uid).document("job_$jobId"))
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun restoreBackupData(
    userId: String,
    shifts: List<ShiftEntity>,
    jobs: List<JobEntity>,
    settings: PayrollSettings,
    replaceExisting: Boolean,
    displayName: String?,
    email: String?,
  ): Result<Int> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId(userId)
      validateSettings(settings)

      val existingJobsSnap = jobsCollection(uid).get().await()
      val existingShiftsSnap = shiftsCollection(uid).get().await()

      if (replaceExisting) {
        // Delete existing shifts first (respecting job existence checks) then existing jobs
        existingShiftsSnap.documents.chunked(400).forEach { chunk ->
          val delShiftBatch = db.batch()
          chunk.forEach { delShiftBatch.delete(it.reference) }
          delShiftBatch.commit().await()
        }
        existingJobsSnap.documents.chunked(400).forEach { chunk ->
          val delJobBatch = db.batch()
          chunk.forEach { delJobBatch.delete(it.reference) }
          delJobBatch.commit().await()
        }
      }

      val normalizedJobs =
        if (jobs.isNotEmpty()) {
          jobs.mapIndexed { idx, j ->
            val jid = if (j.id > 0L) j.id else (idx + 1L)
            j.copy(
              id = jid,
              name = j.name.trim().ifBlank { "Job $jid" }.take(80),
              hourlyRate = j.hourlyRate.coerceIn(0.0, 100000.0),
            )
          }
        } else if (!replaceExisting && !existingJobsSnap.isEmpty) {
          existingJobsSnap
            .toObjects(CloudJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.toJobEntity() }
        } else {
          listOf(
            JobEntity(
              id = 1L,
              name = "Main Job",
              hourlyRate = settings.hourlyRate.coerceIn(0.0, 100000.0),
              colorHex = JobColorPalette.colors.first(),
              isDefault = true,
            )
          )
        }

      // Write settings + jobs before shifts so job documents exist in Firestore
      saveSettings(uid, settings, displayName, email).getOrThrow()

      val existingJobIds =
        if (replaceExisting) emptySet()
        else existingJobsSnap.documents.mapNotNull { it.getLong("jobId") }.toSet()

      val jobIdSet = (normalizedJobs.map { it.id } + existingJobIds).toSet()
      val fallbackJobId =
        normalizedJobs.firstOrNull { it.isDefault }?.id ?: normalizedJobs.first().id

      normalizedJobs.chunked(400).forEach { chunk ->
        val jobBatch = db.batch()
        chunk.forEach { job ->
          val ref = jobsCollection(uid).document("job_${job.id}")
          if (job.id in existingJobIds) {
            jobBatch.update(ref, buildJobUpdateMap(job))
          } else {
            jobBatch.set(ref, buildJobCreateMap(uid, job.id, job))
          }
        }
        jobBatch.commit().await()
      }

      val validShifts =
        shifts
          .map { s ->
            val sanitized = sanitizeShift(s)
            val resolvedJobId = if (sanitized.jobId in jobIdSet) sanitized.jobId else fallbackJobId
            val sid = if (replaceExisting && sanitized.id > 0L) sanitized.id else nextPositiveId()
            sanitized.copy(id = sid, jobId = resolvedJobId)
          }
          .filter { it.startMinutes != it.endMinutes && it.dateIso.length == 10 }

      validShifts.chunked(400).forEach { chunk ->
        val shiftBatch = db.batch()
        chunk.forEach { s ->
          val ref = shiftsCollection(uid).document("shift_${s.id}")
          shiftBatch.set(ref, buildShiftCreateMap(uid, s.id, s))
        }
        shiftBatch.commit().await()
      }

      Result.success(validShifts.size)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private fun sanitizeShift(shift: ShiftEntity): ShiftEntity =
    shift.copy(
      startMinutes = shift.startMinutes.coerceIn(0, 1439),
      endMinutes = shift.endMinutes.coerceIn(0, 1439),
      breakMinutes = shift.breakMinutes.coerceIn(0, 1440),
      note = shift.note.trim().take(200),
      jobId = if (shift.jobId > 0L) shift.jobId else 1L,
    )

  private fun validateShift(shift: ShiftEntity) {
    require(DATE_ISO_REGEX.matches(shift.dateIso)) { "Date must use YYYY-MM-DD format" }
    require(shift.startMinutes in 0..1439 && shift.endMinutes in 0..1439) {
      "Shift start and end times must be valid minutes of the day"
    }
    require(shift.startMinutes != shift.endMinutes) {
      "Start and end time must be different"
    }
    require(shift.breakMinutes in 0..1440) { "Break duration must be 0..1440 minutes" }
    require(shift.note.length <= 200) { "Note cannot exceed 200 characters" }
    require(shift.jobId > 0L) { "Shift must belong to a valid job" }
  }

  private fun validateSettings(settings: PayrollSettings) {
    require(settings.currencySymbol.trim().length in 1..4) {
      "Currency symbol must be 1 to 4 characters"
    }
    require(settings.hourlyRate in 0.0..100000.0) {
      "Hourly rate must be between 0 and 100,000"
    }
    require(settings.overtimeThresholdHours > 0.0 && settings.overtimeThresholdHours <= 744.0) {
      "Overtime threshold must be between 0 and 744 hours"
    }
    require(settings.overtimeMultiplier in 1.0..10.0) {
      "Overtime multiplier must be between 1.0 and 10.0"
    }
  }

  private fun buildSettingsCreateMap(
    uid: String,
    settings: PayrollSettings,
    displayName: String?,
    email: String?,
  ): Map<String, Any> =
    buildMap {
      put("userId", uid)
      put("currencySymbol", settings.currencySymbol.trim().ifBlank { "£" }.take(4))
      put("hourlyRate", settings.hourlyRate.coerceIn(0.0, 100000.0))
      put("overtimeEnabled", settings.overtimeEnabled)
      put("overtimeMode", settings.overtimeMode.name)
      put("overtimeThresholdHours", settings.overtimeThresholdHours.coerceIn(0.5, 744.0))
      put("overtimeMultiplier", settings.overtimeMultiplier.coerceIn(1.0, 10.0))
      put("use24HourTime", settings.use24HourTime)
      put("themeMode", settings.themeMode.name)
      displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("displayName", it.take(120)) }
      email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(200)) }
      put("createdAt", FieldValue.serverTimestamp())
      put("updatedAt", FieldValue.serverTimestamp())
    }

  private fun buildSettingsUpdateMap(
    settings: PayrollSettings,
    displayName: String?,
    email: String?,
  ): Map<String, Any> =
    buildMap {
      put("currencySymbol", settings.currencySymbol.trim().ifBlank { "£" }.take(4))
      put("hourlyRate", settings.hourlyRate.coerceIn(0.0, 100000.0))
      put("overtimeEnabled", settings.overtimeEnabled)
      put("overtimeMode", settings.overtimeMode.name)
      put("overtimeThresholdHours", settings.overtimeThresholdHours.coerceIn(0.5, 744.0))
      put("overtimeMultiplier", settings.overtimeMultiplier.coerceIn(1.0, 10.0))
      put("use24HourTime", settings.use24HourTime)
      put("themeMode", settings.themeMode.name)
      displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("displayName", it.take(120)) }
      email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(200)) }
      put("updatedAt", FieldValue.serverTimestamp())
    }

  private fun buildJobCreateMap(uid: String, jobId: Long, job: JobEntity): Map<String, Any> =
    mapOf(
      "userId" to uid,
      "jobId" to jobId,
      "name" to job.name.trim().ifBlank { "Main Job" }.take(80),
      "hourlyRate" to job.hourlyRate.coerceIn(0.0, 100000.0),
      "colorHex" to job.colorHex,
      "defaultJob" to job.isDefault,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  private fun buildJobUpdateMap(job: JobEntity): Map<String, Any> =
    mapOf(
      "name" to job.name.trim().ifBlank { "Main Job" }.take(80),
      "hourlyRate" to job.hourlyRate.coerceIn(0.0, 100000.0),
      "colorHex" to job.colorHex,
      "defaultJob" to job.isDefault,
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  private fun buildShiftCreateMap(uid: String, shiftId: Long, shift: ShiftEntity): Map<String, Any> =
    mapOf(
      "userId" to uid,
      "shiftId" to shiftId,
      "dateIso" to shift.dateIso,
      "startMinutes" to shift.startMinutes,
      "endMinutes" to shift.endMinutes,
      "breakMinutes" to shift.breakMinutes,
      "note" to shift.note,
      "jobId" to shift.jobId,
      "jobDocId" to "job_${shift.jobId}",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  private fun buildShiftUpdateMap(shift: ShiftEntity): Map<String, Any> =
    mapOf(
      "dateIso" to shift.dateIso,
      "startMinutes" to shift.startMinutes,
      "endMinutes" to shift.endMinutes,
      "breakMinutes" to shift.breakMinutes,
      "note" to shift.note,
      "jobId" to shift.jobId,
      "jobDocId" to "job_${shift.jobId}",
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  private companion object {
    val DATE_ISO_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
  }
}
