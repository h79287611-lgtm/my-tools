package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.guestDataStore by preferencesDataStore(name = "guest_payroll_prefs")

/**
 * 100% local on-device repository for Guest Mode testing.
 * Never touches Firebase Auth or Firestore — data stays privately on device until cleared.
 */
class GuestPayrollRepository(context: Context) : PayrollDataSource {

    private val appContext = context.applicationContext
    private val settingsJsonKey = stringPreferencesKey("guest_settings_json")
    private val attendanceJsonKey = stringPreferencesKey("guest_attendance_json")

    override fun observeSettings(userId: String): Flow<SalarySettings> =
        appContext.guestDataStore.data.map { prefs ->
            decodeSettings(prefs[settingsJsonKey], userId)
        }

    override fun observeAttendance(userId: String): Flow<Map<String, AttendanceRecord>> =
        appContext.guestDataStore.data.map { prefs ->
            decodeAttendanceMap(prefs[attendanceJsonKey], userId)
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
    ): Result<Unit> = try {
        val safeRate = convRate.takeIf { it > 0.0 && it <= 10_000.0 }
            ?: return Result.failure(IllegalArgumentException("Exchange rate must be between 0.01 and 10,000."))
        val json = JSONObject().apply {
            put("basicSalary", basicSalary.coerceIn(0.0, 500_000.0))
            put("otherAllowance", otherAllowance.coerceIn(0.0, 500_000.0))
            put("convRate", safeRate)
            put("otMultiplier", otMultiplier.coerceIn(1.0, 3.0))
            put("gosiPercent", gosiPercent.coerceIn(0.0, 30.0))
            put("otherDeduction", otherDeduction.coerceIn(0.0, 500_000.0))
            put("bonus", bonus.coerceIn(0.0, 500_000.0))
        }.toString()
        appContext.guestDataStore.edit { prefs ->
            prefs[settingsJsonKey] = json
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun saveDayAttendance(
        userId: String,
        dateKey: String,
        status: AttendanceStatus,
        otHours: Double,
        note: String
    ): Result<Unit> = try {
        require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) {
            "Invalid date key format."
        }
        val safeOt = otHours.coerceIn(0.0, 24.0)
        val safeNote = note.trim().take(160)
        val monthKey = dateKey.substring(0, 7)
        val day = dateKey.substring(8, 10).toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid day in date key."))
        require(day in 1..31) { "Day must be between 1 and 31." }

        appContext.guestDataStore.edit { prefs ->
            val root = try {
                JSONObject(prefs[attendanceJsonKey] ?: "{}")
            } catch (_: Exception) {
                JSONObject()
            }
            if (status == AttendanceStatus.NONE && safeOt == 0.0 && safeNote.isEmpty()) {
                root.remove(dateKey)
            } else {
                val entry = JSONObject().apply {
                    put("dateKey", dateKey)
                    put("monthKey", monthKey)
                    put("day", day)
                    put("status", status.raw)
                    put("otHours", safeOt)
                    if (safeNote.isNotEmpty()) put("note", safeNote)
                }
                root.put(dateKey, entry)
            }
            prefs[attendanceJsonKey] = root.toString()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun forceRefresh(userId: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun importBackupJson(userId: String, jsonContent: String): Result<Int> = try {
        val parsed = PayrollJsonCodec.parseBackupJson(jsonContent, userId)
        saveSettings(
            userId = userId,
            basicSalary = parsed.basicSalary,
            otherAllowance = parsed.otherAllowance,
            convRate = parsed.convRate,
            otMultiplier = parsed.otMultiplier,
            gosiPercent = parsed.gosiPercent,
            otherDeduction = parsed.otherDeduction,
            bonus = parsed.bonus
        ).getOrThrow()

        appContext.guestDataStore.edit { prefs ->
            val root = try {
                JSONObject(prefs[attendanceJsonKey] ?: "{}")
            } catch (_: Exception) {
                JSONObject()
            }
            parsed.records.forEach { rec ->
                val entry = JSONObject().apply {
                    put("dateKey", rec.dateKey)
                    put("monthKey", rec.monthKey)
                    put("day", rec.day)
                    put("status", rec.status)
                    put("otHours", rec.otHours)
                    if (!rec.note.isNullOrBlank()) put("note", rec.note)
                }
                root.put(rec.dateKey, entry)
            }
            prefs[attendanceJsonKey] = root.toString()
        }
        Result.success(parsed.records.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun resetAllUserData(userId: String): Result<Unit> = try {
        appContext.guestDataStore.edit { prefs ->
            prefs.remove(attendanceJsonKey)
            prefs.remove(settingsJsonKey)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun decodeSettings(raw: String?, userId: String): SalarySettings {
        if (raw.isNullOrBlank()) return SalarySettings(userId = userId)
        return try {
            val obj = JSONObject(raw)
            SalarySettings(
                userId = userId,
                basicSalary = obj.optDouble("basicSalary", 1050.0),
                otherAllowance = obj.optDouble("otherAllowance", 350.0),
                convRate = obj.optDouble("convRate", 74.0).let { if (it > 0.0) it else 74.0 },
                otMultiplier = obj.optDouble("otMultiplier", 1.5).coerceIn(1.0, 3.0),
                gosiPercent = obj.optDouble("gosiPercent", 0.0).coerceIn(0.0, 30.0),
                otherDeduction = obj.optDouble("otherDeduction", 0.0).coerceAtLeast(0.0),
                bonus = obj.optDouble("bonus", 0.0).coerceAtLeast(0.0)
            )
        } catch (_: Exception) {
            SalarySettings(userId = userId)
        }
    }

    private fun decodeAttendanceMap(raw: String?, userId: String): Map<String, AttendanceRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, AttendanceRecord>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val dateKey = keys.next()
                val obj = root.optJSONObject(dateKey) ?: continue
                val monthKey = obj.optString("monthKey", dateKey.take(7))
                val day = obj.optInt("day", dateKey.takeLast(2).toIntOrNull() ?: 1)
                val status = obj.optString("status", "")
                val ot = obj.optDouble("otHours", 0.0).coerceIn(0.0, 24.0)
                val note = obj.optString("note", "").takeIf { it.isNotBlank() }
                result[dateKey] = AttendanceRecord(
                    id = dateKey,
                    userId = userId,
                    dateKey = dateKey,
                    monthKey = monthKey,
                    day = day,
                    status = status,
                    otHours = ot,
                    note = note
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    companion object {
        const val GUEST_USER_ID = "local_guest"
    }
}
