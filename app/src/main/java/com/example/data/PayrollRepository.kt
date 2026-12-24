package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PayrollRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : PayrollDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your data.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in account changed; refusing cross-user access.")
        }
        return uid
    }

    private fun settingsDoc(uid: String) =
        db.collection("users").document(uid).collection("profile").document("settings")

    private fun attendanceCollection(uid: String) =
        db.collection("users").document(uid).collection("attendance")

    override fun observeSettings(userId: String): Flow<SalarySettings> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/profile/settings"
        emitAll(
            settingsDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SalarySettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: SalarySettings(userId = uid)
                    } else {
                        SalarySettings(userId = uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeAttendance(userId: String): Flow<Map<String, AttendanceRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/attendance"
        emitAll(
            attendanceCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { it.dateKey.ifBlank { it.id } }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveSettings(
        userId: String,
        basicSalary: Double,
        otherAllowance: Double,
        convRate: Double,
        otMultiplier: Double,
        gosiPercent: Double,
        otherDeduction: Double,
        bonus: Double
    ): Result<Unit> {
        var docPath = "users/$userId/profile/settings"
        return try {
            val uid = requireUserId(userId)
            val safeBasic = (if (basicSalary.isFinite()) basicSalary else 0.0).coerceIn(0.0, 500_000.0)
            val safeAllow = (if (otherAllowance.isFinite()) otherAllowance else 0.0).coerceIn(0.0, 500_000.0)
            val safeRate = convRate.takeIf { it > 0.0 && it <= 10_000.0 }
                ?: return Result.failure(IllegalArgumentException("Exchange rate must be between 0.01 and 10,000."))
            val safeMult = (if (otMultiplier.isFinite()) otMultiplier else 0.0).coerceIn(1.0, 3.0)
            val safeGosi = (if (gosiPercent.isFinite()) gosiPercent else 0.0).coerceIn(0.0, 30.0)
            val safeOtherDed = (if (otherDeduction.isFinite()) otherDeduction else 0.0).coerceIn(0.0, 500_000.0)
            val safeBonus = (if (bonus.isFinite()) bonus else 0.0).coerceIn(0.0, 500_000.0)

            val docRef = settingsDoc(uid)
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "basicSalary" to safeBasic,
                        "otherAllowance" to safeAllow,
                        "convRate" to safeRate,
                        "otMultiplier" to safeMult,
                        "gosiPercent" to safeGosi,
                        "otherDeduction" to safeOtherDed,
                        "bonus" to safeBonus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "basicSalary" to safeBasic,
                        "otherAllowance" to safeAllow,
                        "convRate" to safeRate,
                        "otMultiplier" to safeMult,
                        "gosiPercent" to safeGosi,
                        "otherDeduction" to safeOtherDed,
                        "bonus" to safeBonus,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveDayAttendance(
        userId: String,
        dateKey: String,
        status: AttendanceStatus,
        otHours: Double,
        note: String
    ): Result<Unit> {
        var docPath = "users/$userId/attendance/$dateKey"
        return try {
            val uid = requireUserId(userId)
            require(SaudiPayrollCalculator.isValidDateKey(dateKey)) {
                "Invalid calendar date."
            }
            val safeOt = if (otHours.isFinite()) otHours.coerceIn(0.0, 24.0) else 0.0
            val safeNote = note.trim().take(160)
            val monthKey = dateKey.substring(0, 7)
            val day = dateKey.substring(8, 10).toIntOrNull()
                ?: return Result.failure(IllegalArgumentException("Invalid day in date key."))
            require(day in 1..31) { "Day must be between 1 and 31." }

            val docRef = attendanceCollection(uid).document(dateKey)
            docPath = docRef.path

            // Delete document when fully cleared (avoids ghost entries in Firestore)
            if (status == AttendanceStatus.NONE && safeOt == 0.0 && safeNote.isEmpty()) {
                docRef.delete().await()
                return Result.success(Unit)
            }

            val exists = docRef.get().await().exists()
            if (exists) {
                val updateMap = mutableMapOf<String, Any>(
                    "status" to status.raw,
                    "otHours" to safeOt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeNote.isNotEmpty()) {
                    updateMap["note"] = safeNote
                } else {
                    updateMap["note"] = FieldValue.delete()
                }
                docRef.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "monthKey" to monthKey,
                    "day" to day,
                    "status" to status.raw,
                    "otHours" to safeOt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeNote.isNotEmpty()) {
                    createMap["note"] = safeNote
                }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun forceRefresh(userId: String): Result<Unit> {
        var path = "users/$userId/profile/settings"
        return try {
            val uid = requireUserId(userId)
            settingsDoc(uid).get().await()
            path = "users/$uid/attendance"
            attendanceCollection(uid).get().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override fun exportBackupJson(
        settings: SalarySettings,
        attendance: Map<String, AttendanceRecord>
    ): String = PayrollJsonCodec.exportBackupJson(settings, attendance)

    override suspend fun importBackupJson(userId: String, jsonContent: String): Result<Int> {
        var path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val parsed = PayrollJsonCodec.parseBackupJson(jsonContent, uid)
            saveSettings(
                userId = uid,
                basicSalary = parsed.basicSalary,
                otherAllowance = parsed.otherAllowance,
                convRate = parsed.convRate,
                otMultiplier = parsed.otMultiplier,
                gosiPercent = parsed.gosiPercent,
                otherDeduction = parsed.otherDeduction,
                bonus = parsed.bonus
            ).getOrThrow()

            parsed.records.forEach { rec ->
                path = "users/$uid/attendance/${rec.dateKey}"
                saveDayAttendance(uid, rec.dateKey, rec.parsedStatus, rec.otHours, rec.note.orEmpty()).getOrThrow()
            }
            Result.success(parsed.records.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun resetAllUserData(userId: String): Result<Unit> {
        var path = "users/$userId/attendance"
        return try {
            val uid = requireUserId(userId)
            val docs = attendanceCollection(uid).get().await().documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            path = "users/$uid/profile/settings"
            saveSettings(
                userId = uid,
                basicSalary = 1050.0,
                otherAllowance = 350.0,
                convRate = 74.0,
                otMultiplier = 1.5,
                gosiPercent = 0.0,
                otherDeduction = 0.0,
                bonus = 0.0
            ).getOrThrow()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
