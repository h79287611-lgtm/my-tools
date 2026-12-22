package com.example.data

import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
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
        val basic = root.optDouble("basicSalary", 1050.0).coerceIn(0.0, 500_000.0)
        val allow = root.optDouble("otherAllowance", 350.0).coerceIn(0.0, 500_000.0)
        val rate = root.optDouble("convRate", 74.0)
            .let { if (it > 0.0 && it <= 10_000.0) it else 74.0 }
        val mult = root.optDouble("otMultiplier", 1.5).coerceIn(1.0, 3.0)
        val gosi = root.optDouble("gosiPercent", 0.0).coerceIn(0.0, 30.0)
        val otherDed = root.optDouble("otherDeduction", 0.0).coerceIn(0.0, 500_000.0)
        val bonus = root.optDouble("bonus", 0.0).coerceIn(0.0, 500_000.0)

        val records = mutableListOf<AttendanceRecord>()
        val attObj = root.optJSONObject("attendance") ?: JSONObject()
        val monthKeys = attObj.keys()
        while (monthKeys.hasNext()) {
            val monthKey = monthKeys.next()
            if (!Regex("^[0-9]{4}-[0-9]{2}$").matches(monthKey)) continue
            val daysObj = attObj.optJSONObject(monthKey) ?: continue
            val dayKeys = daysObj.keys()
            while (dayKeys.hasNext()) {
                val rawDay = dayKeys.next()
                val dayInt = rawDay.toIntOrNull() ?: continue
                if (dayInt !in 1..31) continue
                val dayPadded = String.format(Locale.US, "%02d", dayInt)
                val dateKey = "$monthKey-$dayPadded"
                val entry = daysObj.optJSONObject(rawDay) ?: continue
                val status = AttendanceStatus.fromRaw(entry.optString("status", ""))
                val ot = entry.optDouble("otHours", entry.optDouble("ot", 0.0)).coerceIn(0.0, 24.0)
                val note = entry.optString("note", "").trim().take(160)
                if (status != AttendanceStatus.NONE || ot > 0.0 || note.isNotEmpty()) {
                    records.add(
                        AttendanceRecord(
                            id = dateKey,
                            userId = userId,
                            dateKey = dateKey,
                            monthKey = monthKey,
                            day = dayInt,
                            status = status.raw,
                            otHours = ot,
                            note = note.ifEmpty { null }
                        )
                    )
                }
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
            records = records
        )
    }
}
