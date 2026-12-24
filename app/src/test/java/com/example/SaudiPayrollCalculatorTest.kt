package com.example

import com.example.data.AttendanceRecord
import com.example.data.EsbExitType
import com.example.data.SaudiPayrollCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class SaudiPayrollCalculatorTest {

    @Test
    fun novemberOtCycleIncludes16NovTo15DecOnly() {
        val records = mapOf(
            "2026-10-20" to AttendanceRecord(dateKey = "2026-10-20", monthKey = "2026-10", day = 20, status = "present", otHours = 10.0), // Oct cycle
            "2026-11-05" to AttendanceRecord(dateKey = "2026-11-05", monthKey = "2026-11", day = 5, status = "present", otHours = 3.0),   // Oct cycle (1-15 Nov)
            "2026-11-15" to AttendanceRecord(dateKey = "2026-11-15", monthKey = "2026-11", day = 15, status = "present", otHours = 4.0),  // Oct cycle
            "2026-11-16" to AttendanceRecord(dateKey = "2026-11-16", monthKey = "2026-11", day = 16, status = "present", otHours = 2.0),  // Nov cycle (Part A)
            "2026-11-30" to AttendanceRecord(dateKey = "2026-11-30", monthKey = "2026-11", day = 30, status = "absent", otHours = 1.5),   // Nov cycle (Part A) + Absent
            "2026-12-01" to AttendanceRecord(dateKey = "2026-12-01", monthKey = "2026-12", day = 1, status = "present", otHours = 2.5),   // Nov cycle (Part B)
            "2026-12-15" to AttendanceRecord(dateKey = "2026-12-15", monthKey = "2026-12", day = 15, status = "present", otHours = 3.0),  // Nov cycle (Part B)
            "2026-12-16" to AttendanceRecord(dateKey = "2026-12-16", monthKey = "2026-12", day = 16, status = "present", otHours = 5.0),  // Dec cycle
            "2026-11-22" to AttendanceRecord(dateKey = "2026-11-22", monthKey = "2026-11", day = 22, status = "leave", otHours = 0.0)     // Leave
        )

        val novStats = SaudiPayrollCalculator.computeCycleStats("2026-11", records)
        assertEquals(3, novStats.presentDays) // Nov 5, 15, 16 = 3 present days
        assertEquals(1, novStats.absentDays)
        assertEquals(1, novStats.leaveDays)
        assertEquals(3.5, novStats.partAOtHours, 0.001)
        assertEquals(5.5, novStats.partBOtHours, 0.001)
        assertEquals(9.0, novStats.totalOtHours, 0.001)
        assertEquals("16 Nov – 15 Dec", novStats.otRangeLabel)
        assertEquals("1–30 Nov", novStats.dutyRangeLabel)
    }

    @Test
    fun decemberOtCycleRollsOverToJanuaryNextYear() {
        val records = mapOf(
            "2026-12-20" to AttendanceRecord(dateKey = "2026-12-20", monthKey = "2026-12", day = 20, status = "present", otHours = 4.0),
            "2027-01-10" to AttendanceRecord(dateKey = "2027-01-10", monthKey = "2027-01", day = 10, status = "present", otHours = 6.0),
            "2027-01-16" to AttendanceRecord(dateKey = "2027-01-16", monthKey = "2027-01", day = 16, status = "present", otHours = 8.0)
        )

        val decStats = SaudiPayrollCalculator.computeCycleStats("2026-12", records)
        assertEquals("16 Dec – 15 Jan", decStats.otRangeLabel)
        assertEquals(4.0, decStats.partAOtHours, 0.001)
        assertEquals(6.0, decStats.partBOtHours, 0.001)
        assertEquals(10.0, decStats.totalOtHours, 0.001)
    }

    @Test
    fun salaryFormulaMatchesExactSaudiCalculation() {
        val b = SaudiPayrollCalculator.calculateSalary(
            basicSalary = 1050.0,
            otherAllowance = 350.0,
            absentDays = 2.0,
            otHours = 10.0,
            convRate = 74.0
        )
        assertEquals(1400.0, b.grossSalary, 0.001)
        assertEquals(6.5625, b.otHourlyRate, 0.0001)
        assertEquals(65.625, b.otPay, 0.001)
        assertEquals(93.3333, b.absenceDeduction, 0.001)
        assertEquals(1372.2917, b.netSalarySar, 0.001)
        assertEquals(b.netSalarySar * 74.0, b.netSalaryPkr, 0.01)
    }

    @Test
    fun invalidInputsNeverProduceNaNResults() {
        val b = SaudiPayrollCalculator.calculateSalary(
            basicSalary = Double.NaN,
            otherAllowance = Double.POSITIVE_INFINITY,
            absentDays = Double.NaN,
            otHours = Double.POSITIVE_INFINITY,
            convRate = Double.NaN,
            otMultiplier = Double.NaN,
            gosiPercent = Double.NaN,
            bonus = Double.NaN,
            otherDeduction = Double.NaN
        )
        assertEquals(0.0, b.netSalarySar, 0.001)
        assertEquals(74.0, b.convRate, 0.001)
        assertEquals(1.5, b.otMultiplier, 0.001)

        val esb = SaudiPayrollCalculator.calculateEndOfService(
            Double.NaN, Double.POSITIVE_INFINITY, EsbExitType.TERMINATION
        )
        assertEquals(0.0, esb.payableAmount, 0.001)
    }

    @Test
    fun dateKeyValidationRejectsImpossibleDates() {
        assertEquals(true, SaudiPayrollCalculator.isValidDateKey("2026-02-28"))
        assertEquals(true, SaudiPayrollCalculator.isValidDateKey("2028-02-29"))
        assertEquals(false, SaudiPayrollCalculator.isValidDateKey("2026-02-29"))
        assertEquals(false, SaudiPayrollCalculator.isValidDateKey("2026-02-31"))
        assertEquals(false, SaudiPayrollCalculator.isValidDateKey("2026-13-01"))
        assertEquals(false, SaudiPayrollCalculator.isValidDateKey("not-a-date"))
    }

    @Test
    fun endOfServiceCalculationsMatchArticles84And85() {
        val term = SaudiPayrollCalculator.calculateEndOfService(3000.0, 6.0, EsbExitType.TERMINATION)
        // 5 * 1500 + 1 * 3000 = 10500
        assertEquals(10500.0, term.payableAmount, 0.001)

        val resign3y = SaudiPayrollCalculator.calculateEndOfService(3000.0, 3.0, EsbExitType.RESIGNATION)
        // 3 * 1500 = 4500 * (1/3) = 1500
        assertEquals(1500.0, resign3y.payableAmount, 0.001)
    }
}
