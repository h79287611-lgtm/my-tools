package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.MonthCycleStats
import com.example.data.PayrollDataSource
import com.example.data.SalaryBreakdown
import com.example.data.SalarySettings
import com.example.data.SaudiPayrollCalculator
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PayrollDashboardState(
    val selectedMonthKey: String,
    val settings: SalarySettings,
    val attendanceByDate: Map<String, AttendanceRecord>,
    val cycleStats: MonthCycleStats,
    val salaryBreakdown: SalaryBreakdown
)

sealed interface SnackbarMessage {
    data class Success(val text: String) : SnackbarMessage
    data class Error(val text: String) : SnackbarMessage
    data class Info(val text: String) : SnackbarMessage
}

class PayrollViewModel(
    private val repository: PayrollDataSource,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(SaudiPayrollCalculator.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _messages = MutableSharedFlow<SnackbarMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackbarMessage> = _messages.asSharedFlow()

    val settingsState: StateFlow<UiState<SalarySettings>> =
        repository.observeSettings(currentUserId)
            .map<SalarySettings, UiState<SalarySettings>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing settings", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load salary settings"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val attendanceState: StateFlow<UiState<Map<String, AttendanceRecord>>> =
        repository.observeAttendance(currentUserId)
            .map<Map<String, AttendanceRecord>, UiState<Map<String, AttendanceRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing attendance", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load attendance records"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val dashboardState: StateFlow<UiState<PayrollDashboardState>> = combine(
        _selectedMonthKey,
        settingsState,
        attendanceState
    ) { monthKey, settingsUi, attendanceUi ->
        when {
            settingsUi is UiState.Error -> UiState.Error(settingsUi.message)
            attendanceUi is UiState.Error -> UiState.Error(attendanceUi.message)
            settingsUi is UiState.Loading || attendanceUi is UiState.Loading -> UiState.Loading
            settingsUi is UiState.Success && attendanceUi is UiState.Success -> {
                val settings = settingsUi.data
                val records = attendanceUi.data
                val stats = SaudiPayrollCalculator.computeCycleStats(monthKey, records)
                val breakdown = SaudiPayrollCalculator.calculateSalary(
                    basicSalary = settings.basicSalary,
                    otherAllowance = settings.otherAllowance,
                    absentDays = stats.absentDays.toDouble(),
                    otHours = stats.totalOtHours,
                    convRate = settings.convRate,
                    otMultiplier = settings.otMultiplier,
                    gosiPercent = settings.gosiPercent,
                    bonus = settings.bonus,
                    otherDeduction = settings.otherDeduction
                )
                UiState.Success(
                    PayrollDashboardState(
                        selectedMonthKey = monthKey,
                        settings = settings,
                        attendanceByDate = records,
                        cycleStats = stats,
                        salaryBreakdown = breakdown
                    )
                )
            }
            else -> UiState.Loading
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    fun selectMonth(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun shiftMonth(offset: Int) {
        _selectedMonthKey.value = SaudiPayrollCalculator.shiftMonthKey(_selectedMonthKey.value, offset)
    }

    fun saveDayAttendance(
        dateKey: String,
        status: AttendanceStatus,
        otHours: Double,
        note: String
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.saveDayAttendance(
                userId = currentUserId,
                dateKey = dateKey,
                status = status,
                otHours = otHours,
                note = note
            )
            _isSyncing.value = false
            result.onSuccess {
                val (y, m, d) = parseDateParts(dateKey)
                val monthKey = SaudiPayrollCalculator.formatMonthKey(y, m)
                val otTargetMonth = SaudiPayrollCalculator.otPayrollMonthKeyForDate(monthKey, d)
                val msg = if (otHours > 0.0) {
                    "Saved! OT (${SaudiPayrollCalculator.formatHours(otHours)}h) counts in ${SaudiPayrollCalculator.shortMonthName(otTargetMonth)} cycle."
                } else {
                    "Attendance saved and synced."
                }
                _messages.emit(SnackbarMessage.Success(msg))
            }.onFailure { err ->
                _messages.emit(SnackbarMessage.Error(err.localizedMessage ?: "Failed to save attendance."))
            }
        }
    }

    fun saveSalarySettings(
        basicSalary: Double,
        otherAllowance: Double,
        convRate: Double,
        otMultiplier: Double,
        gosiPercent: Double,
        otherDeduction: Double,
        bonus: Double,
        successMessage: String = "Salary settings saved & synced!"
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.saveSettings(
                userId = currentUserId,
                basicSalary = basicSalary,
                otherAllowance = otherAllowance,
                convRate = convRate,
                otMultiplier = otMultiplier,
                gosiPercent = gosiPercent,
                otherDeduction = otherDeduction,
                bonus = bonus
            )
            _isSyncing.value = false
            result.onSuccess {
                _messages.emit(SnackbarMessage.Success(successMessage))
            }.onFailure { err ->
                _messages.emit(SnackbarMessage.Error(err.localizedMessage ?: "Failed to save settings."))
            }
        }
    }

    fun saveConvRate(newRate: Double) {
        val current = (settingsState.value as? UiState.Success)?.data ?: SalarySettings(userId = currentUserId)
        if (newRate <= 0.0 || newRate > 10_000.0) {
            _messages.tryEmit(SnackbarMessage.Error("Please enter a valid exchange rate (0.01 – 10,000)."))
            return
        }
        saveSalarySettings(
            basicSalary = current.basicSalary,
            otherAllowance = current.otherAllowance,
            convRate = newRate,
            otMultiplier = current.otMultiplier,
            gosiPercent = current.gosiPercent,
            otherDeduction = current.otherDeduction,
            bonus = current.bonus,
            successMessage = "Exchange rate updated (${SaudiPayrollCalculator.formatSar(newRate)} PKR)."
        )
    }

    fun syncNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.forceRefresh(currentUserId)
            _isSyncing.value = false
            result.onSuccess {
                _messages.emit(SnackbarMessage.Success("Cloud data is up to date."))
            }.onFailure { err ->
                _messages.emit(SnackbarMessage.Error(err.localizedMessage ?: "Sync failed. Check connection."))
            }
        }
    }

    fun buildExportJson(): String? {
        val state = (dashboardState.value as? UiState.Success)?.data ?: return null
        return repository.exportBackupJson(state.settings, state.attendanceByDate)
    }

    fun importBackupJson(jsonContent: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.importBackupJson(currentUserId, jsonContent)
            _isSyncing.value = false
            result.onSuccess { count ->
                _messages.emit(SnackbarMessage.Success("Imported settings & $count attendance days!"))
            }.onFailure { err ->
                _messages.emit(SnackbarMessage.Error(err.localizedMessage ?: "Invalid backup JSON file."))
            }
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.resetAllUserData(currentUserId)
            _isSyncing.value = false
            result.onSuccess {
                _messages.emit(SnackbarMessage.Info("All data reset to defaults."))
            }.onFailure { err ->
                _messages.emit(SnackbarMessage.Error(err.localizedMessage ?: "Failed to reset data."))
            }
        }
    }

    private fun parseDateParts(dateKey: String): Triple<Int, Int, Int> {
        val parts = dateKey.split("-")
        return Triple(
            parts.getOrNull(0)?.toIntOrNull() ?: 2026,
            parts.getOrNull(1)?.toIntOrNull() ?: 1,
            parts.getOrNull(2)?.toIntOrNull() ?: 1
        )
    }

    private companion object {
        const val TAG = "PayrollVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
