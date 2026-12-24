package com.example.data

import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Unified data source contract shared by Cloud (Firestore) and Guest (Local DataStore) modes.
 */
interface PayrollDataSource {
    fun observeSettings(userId: String): Flow<SalarySettings>
    fun observeAttendance(userId: String): Flow<Map<String, AttendanceRecord>>

    suspend fun saveSettings(
        userId: String,
        basicSalary: Double,
        otherAllowance: Double,
        convRate: Double,
        otMultiplier: Double = 1.5,
        gosiPercent: Double = 0.0,
        otherDeduction: Double = 0.0,
        bonus: Double = 0.0
    ): Result<Unit>

    suspend fun saveDayAttendance(
        userId: String,
        dateKey: String,
        status: AttendanceStatus,
        otHours: Double,
        note: String
    ): Result<Unit>

    suspend fun forceRefresh(userId: String): Result<Unit>

    fun exportBackupJson(
        settings: SalarySettings,
        attendance: Map<String, AttendanceRecord>
    ): String = PayrollJsonCodec.exportBackupJson(settings, attendance)

    suspend fun importBackupJson(userId: String, jsonContent: String): Result<Int>

    suspend fun resetAllUserData(userId: String): Result<Unit>
}

data class ParsedBackup(
    val basicSalary: Double,
    val otherAllowance: Double,
    val convRate: Double,
    val otMultiplier: Double,
    val gosiPercent: Double,
    val otherDeduction: Double,
    val bonus: Double,
    val records: List<AttendanceRecord>
)

object PayrollJsonCodec {

    fun exportBackupJson(
        settings: SalarySettings,
        attendance: Map<String, AttendanceRecord>
    ): String {
        val root = JSONObject()
        root.put("version", 5)
        root.put("otCycleRule", "16th-current-to-15th-next")
        root.put("basicSalary", settings.basicSalary)
        root.put("otherAllowance", settings.otherAllowance)
        root.put("convRate", settings.convRate)
        root.put("otMultiplier", settings.otMultiplier)
        root.put("gosiPercent", settings.gosiPercent)
        root.put("otherDeduction", settings.otherDeduction)
        root.put("bonus", settings.bonus)
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())
        root.put("updatedAt", iso)

        // Grouped by monthKey for compatibility with legacy HTML v4 backups
        val attObj = JSONObject()
        attendance.values.sortedBy { it.dateKey }.forEach { rec ->
            if (rec.dateKey.length == 10) {
                val monthKey = rec.monthKey.ifBlank { rec.dateKey.substring(0, 7) }
                val dayStr = rec.dateKey.substring(8, 10)
                val monthObj = attObj.optJSONObject(monthKey)
                    ?: JSONObject().also { attObj.put(monthKey, it) }
                val dayObj = JSONObject().apply {
                    put("status", rec.status)
                    put("ot", rec.otHours)
                    if (!rec.note.isNullOrBlank()) put("note", rec.note)
                }
                monthObj.put(dayStr, dayObj)
            }
        }
        root.put("attendance", attObj)
        return root.toString(2)
    }

    /**
     * Parses BOTH My Tools Pro Android v5 backups AND legacy HTML v4 backups (`{ status, ot }`).
     */
    fun parseBackupJson(jsonContent: String, userId: String): ParsedBackup {
        val root = JSONObject(jsonContent)
        // Accept both flat Android/HTML backups and backups with a nested settings object.
        val settings = root.optJSONObject("settings") ?: root

        fun finiteSetting(key: String, fallback: Double, min: Double, max: Double): Double {
            val value = settings.optDouble(key, fallback)
            return if (value.isFinite()) value.coerceIn(min, max) else fallback
        }

        val basic = finiteSetting("basicSalary", 1050.0, 0.0, 500_000.0)
        val allow = finiteSetting("otherAllowance", 350.0, 0.0, 500_000.0)
        val rateValue = settings.optDouble("convRate", 74.0)
        val rate = if (rateValue.isFinite() && rateValue > 0.0 && rateValue <= 10_000.0) rateValue else 74.0
        val mult = finiteSetting("otMultiplier", 1.5, 1.0, 3.0)
        val gosi = finiteSetting("gosiPercent", 0.0, 0.0, 30.0)
        val otherDed = finiteSetting("otherDeduction", 0.0, 0.0, 500_000.0)
        val bonus = finiteSetting("bonus", 0.0, 0.0, 500_000.0)

        val recordsByDate = linkedMapOf<String, AttendanceRecord>()
        fun addRecord(dateKey: String, entry: JSONObject) {
            if (!SaudiPayrollCalculator.isValidDateKey(dateKey)) return
            val status = AttendanceStatus.fromRaw(entry.optString("status", ""))
            val rawOt = entry.optDouble("otHours", entry.optDouble("ot", 0.0))
            val ot = if (rawOt.isFinite()) rawOt.coerceIn(0.0, 24.0) else 0.0
            val note = entry.optString("note", "").trim().take(160)
            if (status != AttendanceStatus.NONE || ot > 0.0 || note.isNotEmpty()) {
                recordsByDate[dateKey] = AttendanceRecord(
                    id = dateKey,
                    userId = userId,
                    dateKey = dateKey,
                    monthKey = dateKey.substring(0, 7),
                    day = dateKey.substring(8, 10).toInt(),
                    status = status.raw,
                    otHours = ot,
                    note = note.ifEmpty { null }
                )
            }
        }

        // Grouped format: attendance -> yyyy-MM -> dd -> {status, ot}
        val attObj = root.optJSONObject("attendance") ?: JSONObject()
        val monthKeys = attObj.keys()
        while (monthKeys.hasNext()) {
            val monthKey = monthKeys.next()
            val daysObj = attObj.optJSONObject(monthKey) ?: continue
            val dayKeys = daysObj.keys()
            while (dayKeys.hasNext()) {
                val rawDay = dayKeys.next()
                val dayInt = rawDay.toIntOrNull() ?: continue
                val entry = daysObj.optJSONObject(rawDay) ?: continue
                addRecord(
                    "$monthKey-${String.format(Locale.US, "%02d", dayInt)}",
                    entry
                )
            }
        }

        // Flat format used by some exports: records -> [{dateKey, status, otHours}]
        val recordsArray = root.optJSONArray("records")
        if (recordsArray != null) {
            for (i in 0 until recordsArray.length()) {
                val entry = recordsArray.optJSONObject(i) ?: continue
                addRecord(entry.optString("dateKey", ""), entry)
            }
        }

        return ParsedBackup(
            basicSalary = basic,
            otherAllowance = allow,
            convRate = rate,
            otMultiplier = mult,
            gosiPercent = gosi,
            otherDeduction = otherDed,
            bonus = bonus,
            records = recordsByDate.values.sortedBy { it.dateKey }
        )
    }
}
