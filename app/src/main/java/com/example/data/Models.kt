package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AttendanceStatus(val raw: String, val label: String, val shortCode: String) {
    PRESENT("present", "Present", "P"),
    ABSENT("absent", "Absent", "A"),
    LEAVE("leave", "Leave / Off", "L"),
    NONE("", "Clear", "");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class SalarySettings(
    val userId: String = "",
    val basicSalary: Double = 1050.0,
    val otherAllowance: Double = 350.0,
    val convRate: Double = 74.0,
    val otMultiplier: Double = 1.5,
    val gosiPercent: Double = 0.0,
    val otherDeduction: Double = 0.0,
    val bonus: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val day: Int = 0,
    val status: String = "",
    val otHours: Double = 0.0,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AttendanceStatus
        get() = AttendanceStatus.fromRaw(status)
}

/**
 * Result of computing the Saudi timesheet rule for a selected month M (e.g. November 2026):
 * - Duty / Attendance Cycle: 1st to last day of M (e.g. 1 Nov – 30 Nov)
 * - Overtime (OT) Cycle: 16th to last day of M + 1st to 15th of M+1 (e.g. 16 Nov – 15 Dec)
 */
data class MonthCycleStats(
    val monthKey: String,
    val nextMonthKey: String,
    val daysInMonth: Int,
    val presentDays: Int,
    val absentDays: Int,
    val leaveDays: Int,
    val partAOtHours: Double,   // 16th..end of selected month M
    val partBOtHours: Double,   // 1st..15th of next month M+1
    val totalOtHours: Double,   // partA + partB
    val otRangeLabel: String,   // e.g. "16 Nov – 15 Dec"
    val partALabel: String,     // e.g. "16–30 Nov"
    val partBLabel: String,     // e.g. "1–15 Dec"
    val dutyRangeLabel: String  // e.g. "1–30 Nov"
)

data class SalaryBreakdown(
    val basicSalary: Double,
    val otherAllowance: Double,
    val grossSalary: Double,
    val otMultiplier: Double,
    val otHourlyRate: Double,
    val otHours: Double,
    val otPay: Double,
    val absentDays: Double,
    val absenceDeduction: Double,
    val gosiPercent: Double,
    val gosiDeduction: Double,
    val bonus: Double,
    val otherDeduction: Double,
    val netSalarySar: Double,
    val convRate: Double,
    val netSalaryPkr: Double
)

enum class EsbExitType(val label: String) {
    TERMINATION("Employer Termination / Contract End (Art. 84)"),
    RESIGNATION("Employee Resignation (Art. 85)")
}

data class EndOfServiceEstimate(
    val yearsOfService: Double,
    val wageUsed: Double,
    val fullBenefit: Double,
    val payableAmount: Double,
    val ratioApplied: Double,
    val exitType: EsbExitType
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

/**
 * Pure Kotlin Saudi Labor Law cycle & payroll calculator.
 *
 * CRITICAL FIX vs legacy HTML:
 * Legacy HTML mistakenly summed OT from 16th of (M-1) to 15th of M.
 * Per user's actual Saudi timesheet rule:
 *   For month M (e.g. November):
 *   - Duty Days: 1 Nov to 30 Nov (full month M)
 *   - Overtime Cycle: 16 Nov to 15 Dec (16th..end of M + 1st..15th of M+1)
 */
object SaudiPayrollCalculator {

    private val MONTH_NAMES_FULL = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    private val MONTH_NAMES_SHORT = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        return formatMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthKey(year: Int, month1Based: Int): String =
        String.format(Locale.US, "%04d-%02d", year, month1Based)

    fun formatDateKey(year: Int, month1Based: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)

    fun parseMonthKey(monthKey: String): Pair<Int, Int> {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1))
            .coerceIn(1, 12)
        return year to month
    }

    fun shiftMonthKey(monthKey: String, offsetMonths: Int): String {
        val (year, month) = parseMonthKey(monthKey)
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, offsetMonths)
        }
        return formatMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun daysInMonth(monthKey: String): Int {
        val (year, month) = parseMonthKey(monthKey)
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** Sunday = 0 .. Saturday = 6 */
    fun firstDayOfWeekIndex(monthKey: String): Int {
        val (year, month) = parseMonthKey(monthKey)
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.get(Calendar.DAY_OF_WEEK) - 1
    }

    fun formatMonthLabel(monthKey: String): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${MONTH_NAMES_FULL[month - 1]} $year"
    }

    fun shortMonthName(monthKey: String): String {
        val (_, month) = parseMonthKey(monthKey)
        return MONTH_NAMES_SHORT[month - 1]
    }

    fun fullMonthName(monthKey: String): String {
        val (_, month) = parseMonthKey(monthKey)
        return MONTH_NAMES_FULL[month - 1]
    }

    /**
     * Tells the user which payroll month a given date's overtime counts toward!
     * - Days 1..15 of M -> counts toward (M - 1)'s salary OT cycle (16 M-1 .. 15 M)
     * - Days 16..end of M -> counts toward M's salary OT cycle (16 M .. 15 M+1)
     */
    fun otPayrollMonthKeyForDate(monthKey: String, day: Int): String =
        if (day <= 15) shiftMonthKey(monthKey, -1) else monthKey

    fun otRangeLabelForMonth(monthKey: String): String {
        val nextKey = shiftMonthKey(monthKey, 1)
        return "16 ${shortMonthName(monthKey)} – 15 ${shortMonthName(nextKey)}"
    }

    fun generateMonthOptions(centerMonthKey: String = currentMonthKey(), past: Int = 12, future: Int = 12): List<String> =
        (-past..future).map { shiftMonthKey(centerMonthKey, it) }

    fun computeCycleStats(
        monthKey: String,
        recordsByDateKey: Map<String, AttendanceRecord>
    ): MonthCycleStats {
        val (year, month) = parseMonthKey(monthKey)
        val daysCount = daysInMonth(monthKey)
        val nextKey = shiftMonthKey(monthKey, 1)
        val (nextYear, nextMonth) = parseMonthKey(nextKey)

        var present = 0
        var absent = 0
        var leave = 0
        var partAOt = 0.0

        for (day in 1..daysCount) {
            val dateKey = formatDateKey(year, month, day)
            val rec = recordsByDateKey[dateKey] ?: continue
            when (rec.parsedStatus) {
                AttendanceStatus.PRESENT -> present++
                AttendanceStatus.ABSENT -> absent++
                AttendanceStatus.LEAVE -> leave++
                AttendanceStatus.NONE -> Unit
            }
            // Part A: 16th to end of selected month M
            if (day >= 16 && rec.otHours > 0.0) {
                partAOt += rec.otHours
            }
        }

        // Part B: 1st to 15th of next month M+1
        var partBOt = 0.0
        for (day in 1..15) {
            val dateKey = formatDateKey(nextYear, nextMonth, day)
            val rec = recordsByDateKey[dateKey] ?: continue
            if (rec.otHours > 0.0) {
                partBOt += rec.otHours
            }
        }

        val curShort = shortMonthName(monthKey)
        val nextShort = shortMonthName(nextKey)

        return MonthCycleStats(
            monthKey = monthKey,
            nextMonthKey = nextKey,
            daysInMonth = daysCount,
            presentDays = present,
            absentDays = absent,
            leaveDays = leave,
            partAOtHours = partAOt,
            partBOtHours = partBOt,
            totalOtHours = partAOt + partBOt,
            otRangeLabel = "16 $curShort – 15 $nextShort",
            partALabel = "16–$daysCount $curShort",
            partBLabel = "1–15 $nextShort",
            dutyRangeLabel = "1–$daysCount $curShort"
        )
    }

    /**
     * Exact user formula (unchanged defaults):
     * - Gross = Basic + Other Allowances
     * - OT Hourly Rate = (Basic / 30 / 8) * otMultiplier  (default 1.5x per Art. 107)
     * - OT Pay = OT Hourly Rate * OT Hours
     * - Absence Deduction = (Gross / 30) * Absent Days
     * - Optional Bonus / GOSI / Other Deduction default to 0.0
     * - Net = max(0, Gross + OT Pay + Bonus - Absence Deduction - GOSI - Other Deduction)
     */
    fun calculateSalary(
        basicSalary: Double,
        otherAllowance: Double,
        absentDays: Double,
        otHours: Double,
        convRate: Double,
        otMultiplier: Double = 1.5,
        gosiPercent: Double = 0.0,
        bonus: Double = 0.0,
        otherDeduction: Double = 0.0
    ): SalaryBreakdown {
        val safeBasic = max(0.0, basicSalary)
        val safeAllow = max(0.0, otherAllowance)
        val safeAbsent = max(0.0, absentDays)
        val safeOt = max(0.0, otHours)
        val safeRate = if (convRate > 0.0) convRate else 74.0
        val safeMult = otMultiplier.coerceIn(1.0, 3.0)
        val safeGosiPct = gosiPercent.coerceIn(0.0, 30.0)
        val safeBonus = max(0.0, bonus)
        val safeOtherDed = max(0.0, otherDeduction)

        val gross = safeBasic + safeAllow
        val otHourlyRate = (safeBasic / 30.0 / 8.0) * safeMult
        val otPay = otHourlyRate * safeOt
        val absenceDeduction = (gross / 30.0) * safeAbsent
        val gosiDeduction = gross * (safeGosiPct / 100.0)
        val net = max(0.0, gross + otPay + safeBonus - absenceDeduction - gosiDeduction - safeOtherDed)

        return SalaryBreakdown(
            basicSalary = safeBasic,
            otherAllowance = safeAllow,
            grossSalary = gross,
            otMultiplier = safeMult,
            otHourlyRate = otHourlyRate,
            otHours = safeOt,
            otPay = otPay,
            absentDays = safeAbsent,
            absenceDeduction = absenceDeduction,
            gosiPercent = safeGosiPct,
            gosiDeduction = gosiDeduction,
            bonus = safeBonus,
            otherDeduction = safeOtherDed,
            netSalarySar = net,
            convRate = safeRate,
            netSalaryPkr = net * safeRate
        )
    }

    /**
     * Saudi Labor Law Articles 84 & 85 End of Service Benefit (ESB) estimator.
     */
    fun calculateEndOfService(
        monthlyGrossWage: Double,
        yearsOfService: Double,
        exitType: EsbExitType
    ): EndOfServiceEstimate {
        val wage = max(0.0, monthlyGrossWage)
        val years = max(0.0, yearsOfService)
        val firstFive = minOf(years, 5.0)
        val beyondFive = max(0.0, years - 5.0)
        val fullBenefit = (firstFive * wage * 0.5) + (beyondFive * wage)

        val ratio = when (exitType) {
            EsbExitType.TERMINATION -> 1.0
            EsbExitType.RESIGNATION -> when {
                years < 2.0 -> 0.0
                years < 5.0 -> 1.0 / 3.0
                years < 10.0 -> 2.0 / 3.0
                else -> 1.0
            }
        }

        return EndOfServiceEstimate(
            yearsOfService = years,
            wageUsed = wage,
            fullBenefit = fullBenefit,
            payableAmount = fullBenefit * ratio,
            ratioApplied = ratio,
            exitType = exitType
        )
    }

    fun formatSar(value: Double, decimals: Int = 2): String =
        String.format(Locale.US, "%,.${decimals}f", value)

    fun formatPkr(value: Double): String =
        String.format(Locale.US, "%,.0f", value)

    fun formatHours(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString()
        else String.format(Locale.US, "%.1f", value)

    fun buildSalarySlipText(
        monthKey: String,
        stats: MonthCycleStats,
        breakdown: SalaryBreakdown
    ): String = buildString {
        appendLine("My Tools Pro — Salary Slip")
        appendLine("Month: ${formatMonthLabel(monthKey)}")
        appendLine("Attendance Cycle: ${stats.dutyRangeLabel}")
        appendLine("Overtime Cycle: ${stats.otRangeLabel}")
        appendLine("--------------------------------")
        appendLine("Present: ${stats.presentDays} | Absent: ${stats.absentDays} | Leave: ${stats.leaveDays}")
        appendLine("OT Split: ${stats.partALabel} (${formatHours(stats.partAOtHours)}h) + ${stats.partBLabel} (${formatHours(stats.partBOtHours)}h)")
        appendLine("--------------------------------")
        appendLine("Basic Salary: ${formatSar(breakdown.basicSalary)} SAR")
        appendLine("Allowances: ${formatSar(breakdown.otherAllowance)} SAR")
        appendLine("Gross Salary: ${formatSar(breakdown.grossSalary)} SAR")
        appendLine("OT Rate (${formatHours(breakdown.otMultiplier)}x): ${formatSar(breakdown.otHourlyRate)} SAR/h")
        appendLine("Overtime Pay (${formatHours(breakdown.otHours)}h): +${formatSar(breakdown.otPay)} SAR")
        if (breakdown.bonus > 0.0) appendLine("Bonus / Addition: +${formatSar(breakdown.bonus)} SAR")
        appendLine("Absence Deduction (${formatHours(breakdown.absentDays)}d): -${formatSar(breakdown.absenceDeduction)} SAR")
        if (breakdown.gosiDeduction > 0.0) appendLine("GOSI (${formatHours(breakdown.gosiPercent)}%): -${formatSar(breakdown.gosiDeduction)} SAR")
        if (breakdown.otherDeduction > 0.0) appendLine("Other Deduction: -${formatSar(breakdown.otherDeduction)} SAR")
        appendLine("--------------------------------")
        appendLine("Net Salary: ${formatSar(breakdown.netSalarySar)} SAR")
        appendLine("PKR Equivalent (@ ${formatSar(breakdown.convRate)}): ${formatPkr(breakdown.netSalaryPkr)} PKR")
    }
}
