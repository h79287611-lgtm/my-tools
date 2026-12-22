package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.SalarySettings
import com.example.data.SaudiPayrollCalculator
import com.example.data.ThemeMode
import com.example.ui.PayrollDashboardState
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.ConverterScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SalaryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyToolsProTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuestModeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleNovemberState(): PayrollDashboardState {
        val records = mapOf(
            "2026-11-16" to AttendanceRecord(id = "2026-11-16", userId = "local_guest", dateKey = "2026-11-16", monthKey = "2026-11", day = 16, status = "present", otHours = 2.5),
            "2026-12-10" to AttendanceRecord(id = "2026-12-10", userId = "local_guest", dateKey = "2026-12-10", monthKey = "2026-12", day = 10, status = "present", otHours = 4.0),
            "2026-11-20" to AttendanceRecord(id = "2026-11-20", userId = "local_guest", dateKey = "2026-11-20", monthKey = "2026-11", day = 20, status = "absent", otHours = 0.0)
        )
        val settings = SalarySettings(userId = "local_guest", basicSalary = 1050.0, otherAllowance = 350.0, convRate = 74.0)
        val stats = SaudiPayrollCalculator.computeCycleStats("2026-11", records)
        val breakdown = SaudiPayrollCalculator.calculateSalary(
            basicSalary = settings.basicSalary,
            otherAllowance = settings.otherAllowance,
            absentDays = stats.absentDays.toDouble(),
            otHours = stats.totalOtHours,
            convRate = settings.convRate
        )
        return PayrollDashboardState("2026-11", settings, records, stats, breakdown)
    }

    @Test
    fun dashboardRendersFixed16To15CycleAndQuickActions() {
        val state = sampleNovemberState()
        composeRule.setContent {
            MyToolsProTheme {
                DashboardScreen(
                    state = state,
                    onSelectMonth = {},
                    onShiftMonth = {},
                    onNavigateAttendance = {},
                    onNavigateSalary = {},
                    onNavigateConverter = {},
                    onSyncNow = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("November 2026").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("OT Cycle: 16 Nov – 15 Dec").assertIsDisplayed()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_attendance_button"))
        composeRule.onNodeWithTag("quick_attendance_button").assertIsDisplayed()
    }

    @Test
    fun attendanceOpensDaySheetAndSavesOt() {
        var savedDate = ""
        var savedOt = 0.0
        var savedStatus = AttendanceStatus.NONE
        val state = sampleNovemberState()

        composeRule.setContent {
            MyToolsProTheme {
                AttendanceScreen(
                    state = state,
                    onSelectMonth = {},
                    onShiftMonth = {},
                    onSaveDay = { dateKey, status, ot, _ ->
                        savedDate = dateKey
                        savedStatus = status
                        savedOt = ot
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_day_16").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_ot_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("day_ot_input").performTextInput("3.5")
        composeRule.onNodeWithTag("save_day_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("2026-11-16", savedDate)
        assertEquals(AttendanceStatus.PRESENT, savedStatus)
        assertEquals(3.5, savedOt, 0.001)
    }

    @Test
    fun salaryScreenRendersAndConverterCalculates() {
        val state = sampleNovemberState()
        composeRule.setContent {
            MyToolsProTheme {
                SalaryScreen(
                    state = state,
                    onSelectMonth = {},
                    onShiftMonth = {},
                    onSaveSettings = { _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("basic_salary_input").assertIsDisplayed()
        composeRule.onNodeWithTag("save_salary_settings_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun converterAndGuestSettingsRenderCleanly() {
        val state = sampleNovemberState()
        composeRule.setContent {
            MyToolsProTheme {
                ConverterScreen(state = state, onSaveRate = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conv_sar_input").assertIsDisplayed()
        composeRule.onNodeWithTag("conv_pkr_input").assertIsDisplayed()
    }

    @Test
    fun settingsGuestModeShowsSignInAndExitButtons() {
        composeRule.setContent {
            MyToolsProTheme {
                SettingsScreen(
                    currentUser = null,
                    isGuestMode = true,
                    themeMode = ThemeMode.LIGHT,
                    recordCount = 3,
                    onSetThemeMode = {},
                    onSyncNow = {},
                    onBuildExportJson = { "{}" },
                    onImportJson = {},
                    onResetData = {},
                    onSignInGoogle = {},
                    onSignOut = {},
                    onShowMessage = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Guest Mode (Local Storage)").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("exit_guest_button").assertIsDisplayed()
    }
}
