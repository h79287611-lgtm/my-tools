package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.SaudiPayrollCalculator
import com.example.ui.PayrollDashboardState
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AppTheme
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

private val WEEK_DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val OT_PRESETS = listOf(0.0, 1.0, 2.0, 3.0, 4.0, 6.0, 8.0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    state: PayrollDashboardState,
    onSelectMonth: (String) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onSaveDay: (dateKey: String, status: AttendanceStatus, otHours: Double, note: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = AppTheme.semantic
    val monthKey = state.selectedMonthKey
    val stats = state.cycleStats
    val (year, month) = remember(monthKey) { SaudiPayrollCalculator.parseMonthKey(monthKey) }
    val firstDayOffset = remember(monthKey) { SaudiPayrollCalculator.firstDayOfWeekIndex(monthKey) }
    val daysCount = stats.daysInMonth
    val prevMonthShort = remember(monthKey) {
        SaudiPayrollCalculator.shortMonthName(SaudiPayrollCalculator.shiftMonthKey(monthKey, -1))
    }
    val curMonthShort = remember(monthKey) { SaudiPayrollCalculator.shortMonthName(monthKey) }

    var editingDay by remember { mutableStateOf<Int?>(null) }
    val todayDateKey = remember {
        val now = java.util.Calendar.getInstance()
        SaudiPayrollCalculator.formatDateKey(
            now.get(java.util.Calendar.YEAR),
            now.get(java.util.Calendar.MONTH) + 1,
            now.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                MonthSelectorBar(
                    selectedMonthKey = monthKey,
                    onSelectMonth = onSelectMonth,
                    onShiftMonth = onShiftMonth,
                    subtitle = "Duty: ${stats.dutyRangeLabel}  •  OT: ${stats.otRangeLabel}"
                )
            }

            // Summary strip
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = "${stats.presentDays} P",
                            containerColor = semantic.successContainer,
                            contentColor = semantic.onSuccessContainer
                        )
                        StatusPill(
                            text = "${stats.absentDays} A",
                            containerColor = semantic.dangerContainer,
                            contentColor = semantic.onDangerContainer
                        )
                        StatusPill(
                            text = "${stats.leaveDays} L",
                            containerColor = semantic.leaveContainer,
                            contentColor = semantic.onLeaveContainer
                        )
                        StatusPill(
                            text = "${SaudiPayrollCalculator.formatHours(stats.totalOtHours)}h OT",
                            containerColor = semantic.warningContainer,
                            contentColor = semantic.onWarningContainer
                        )
                    }
                }
            }

            // Calendar Grid Card
            item {
                SectionCard {
                    // Weekday header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WEEK_DAYS.forEachIndexed { idx, dayName ->
                            val isFriday = idx == 5
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isFriday) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(bottom = 6.dp)
                            )
                        }
                    }

                    // Calendar weeks
                    val totalCells = firstDayOffset + daysCount
                    val rows = (totalCells + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (row in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (col in 0..6) {
                                    val cellIndex = row * 7 + col
                                    val day = cellIndex - firstDayOffset + 1
                                    if (day < 1 || day > daysCount) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    } else {
                                        val dateKey = SaudiPayrollCalculator.formatDateKey(year, month, day)
                                        val record = state.attendanceByDate[dateKey]
                                        val isCurrentCycleOt = day >= 16
                                        CalendarDayCell(
                                            day = day,
                                            record = record,
                                            isToday = dateKey == todayDateKey,
                                            isFriday = col == 5,
                                            isCurrentMonthOtCycle = isCurrentCycleOt,
                                            onClick = { editingDay = day },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("calendar_day_$day")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Cycle indicator legend
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 16.dp, height = 4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(semantic.warning)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Days 1–15: OT counts in $prevMonthShort salary cycle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 16.dp, height = 4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Days 16–$daysCount: OT counts in $curMonthShort salary cycle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // OT Cycle Split Card
            item {
                SectionCard(
                    title = "$curMonthShort Overtime Split",
                    badge = stats.otRangeLabel,
                    icon = Icons.Rounded.Info
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Part A (${stats.partALabel})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${SaudiPayrollCalculator.formatHours(stats.partAOtHours)} h",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = semantic.warningContainer.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Part B (${stats.partBLabel})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onWarningContainer
                                )
                                Text(
                                    text = "${SaudiPayrollCalculator.formatHours(stats.partBOtHours)} h",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMono,
                                    color = semantic.onWarningContainer
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap any day above to mark Present, Absent, Leave/Off, and Overtime Hours (up to 24h).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    val dayToEdit = editingDay
    if (dayToEdit != null) {
        val dateKey = SaudiPayrollCalculator.formatDateKey(year, month, dayToEdit)
        val existing = state.attendanceByDate[dateKey]
        val otTargetMonthKey = SaudiPayrollCalculator.otPayrollMonthKeyForDate(monthKey, dayToEdit)
        val otTargetLabel = SaudiPayrollCalculator.formatMonthLabel(otTargetMonthKey)
        val otTargetRange = SaudiPayrollCalculator.otRangeLabelForMonth(otTargetMonthKey)

        DayEditBottomSheet(
            dateKey = dateKey,
            day = dayToEdit,
            otTargetInfo = "OT on this date counts toward $otTargetLabel ($otTargetRange).",
            initialStatus = existing?.parsedStatus ?: AttendanceStatus.PRESENT,
            initialOt = existing?.otHours ?: 0.0,
            initialNote = existing?.note.orEmpty(),
            onDismiss = { editingDay = null },
            onSave = { status, ot, note ->
                onSaveDay(dateKey, status, ot, note)
                editingDay = null
            }
        )
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    record: AttendanceRecord?,
    isToday: Boolean,
    isFriday: Boolean,
    isCurrentMonthOtCycle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = AppTheme.semantic
    val status = record?.parsedStatus ?: AttendanceStatus.NONE
    val ot = record?.otHours ?: 0.0

    val bgColor = when (status) {
        AttendanceStatus.PRESENT -> semantic.successContainer
        AttendanceStatus.ABSENT -> semantic.dangerContainer
        AttendanceStatus.LEAVE -> semantic.leaveContainer
        AttendanceStatus.NONE -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    val borderColor = if (isToday) {
        MaterialTheme.colorScheme.primary
    } else when (status) {
        AttendanceStatus.PRESENT -> semantic.success.copy(alpha = 0.55f)
        AttendanceStatus.ABSENT -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        AttendanceStatus.LEAVE -> semantic.leave.copy(alpha = 0.55f)
        AttendanceStatus.NONE -> MaterialTheme.colorScheme.outlineVariant
    }

    val textColor = when (status) {
        AttendanceStatus.PRESENT -> semantic.onSuccessContainer
        AttendanceStatus.ABSENT -> semantic.onDangerContainer
        AttendanceStatus.LEAVE -> semantic.onLeaveContainer
        AttendanceStatus.NONE -> if (isFriday) semantic.warning else MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = modifier
            .aspectRatio(0.84f)
            .clip(RoundedCornerShape(14.dp))
            .semantics {
                role = Role.Button
                contentDescription = buildString {
                    append("Day $day")
                    if (isToday) append(", today")
                    append(
                        when (status) {
                            AttendanceStatus.PRESENT -> ", present"
                            AttendanceStatus.ABSENT -> ", absent"
                            AttendanceStatus.LEAVE -> ", leave"
                            AttendanceStatus.NONE -> ", not marked"
                        }
                    )
                    if (ot > 0.0) append(", ${SaudiPayrollCalculator.formatHours(ot)} hours overtime")
                }
            }
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (isToday) 2.dp else 1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 4.dp, bottom = 7.dp, start = 2.dp, end = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = day.toString(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMono,
                    color = textColor,
                    lineHeight = 14.sp
                )
                if (ot > 0.0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "${SaudiPayrollCalculator.formatHours(ot)}h",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            lineHeight = 10.sp
                        )
                    }
                } else if (status != AttendanceStatus.NONE) {
                    Text(
                        text = status.shortCode,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor.copy(alpha = 0.78f),
                        lineHeight = 11.sp
                    )
                }
            }

            // Bottom thin cycle indicator strip (Amber = 1-15 prev month OT, Teal = 16-end current month OT)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(
                        if (isCurrentMonthOtCycle) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        else semantic.warning.copy(alpha = 0.65f)
                    )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DayEditBottomSheet(
    dateKey: String,
    day: Int,
    otTargetInfo: String,
    initialStatus: AttendanceStatus,
    initialOt: Double,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (AttendanceStatus, Double, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedStatus by remember(dateKey) { mutableStateOf(initialStatus) }
    var otText by remember(dateKey) {
        mutableStateOf(if (initialOt == 0.0) "" else SaudiPayrollCalculator.formatHours(initialOt))
    }
    var noteText by remember(dateKey) { mutableStateOf(initialNote) }
    var errorText by remember(dateKey) { mutableStateOf<String?>(null) }

    val parsedOt = otText.toDoubleOrNull() ?: 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Edit $dateKey",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = otTargetInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // Status selection chips
            Text(
                text = "Attendance Status",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AttendanceStatus.entries.forEach { st ->
                    val selected = selectedStatus == st
                    FilterChip(
                        selected = selected,
                        onClick = { selectedStatus = st },
                        label = { Text(st.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("status_chip_${st.name.lowercase(Locale.US)}")
                    )
                }
            }

            // Overtime stepper & input
            Text(
                text = "Overtime Hours (0 – 24h)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        val next = (parsedOt - 0.5).coerceAtLeast(0.0)
                        otText = if (next == 0.0) "" else SaudiPayrollCalculator.formatHours(next)
                        errorText = null
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease OT by 0.5 hour")
                }

                OutlinedTextField(
                    value = otText,
                    onValueChange = { raw ->
                        if (raw.isEmpty() || raw.matches(Regex("^\\d{0,2}(\\.\\d{0,2})?$"))) {
                            otText = raw
                            errorText = null
                        }
                    },
                    label = { Text("Hours") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("day_ot_input")
                )

                IconButton(
                    onClick = {
                        val next = (parsedOt + 0.5).coerceAtMost(24.0)
                        otText = SaudiPayrollCalculator.formatHours(next)
                        errorText = null
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase OT by 0.5 hour")
                }
            }

            // Quick OT presets
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OT_PRESETS.forEach { preset ->
                    val label = if (preset == 0.0) "0h" else "${SaudiPayrollCalculator.formatHours(preset)}h"
                    FilterChip(
                        selected = parsedOt == preset,
                        onClick = {
                            otText = if (preset == 0.0) "" else SaudiPayrollCalculator.formatHours(preset)
                            errorText = null
                        },
                        label = { Text(label) }
                    )
                }
            }

            // Optional note
            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 160) noteText = it },
                label = { Text("Optional Note (max 160 chars)") },
                placeholder = { Text("e.g., Night shift, holiday duty") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("day_note_input")
            )

            val liveOtError = when {
                otText.isNotBlank() && otText.toDoubleOrNull() == null ->
                    "Enter overtime as a number, e.g. 2.5"
                parsedOt > 24.0 -> "Overtime must be between 0 and 24 hours."
                else -> errorText
            }
            if (liveOtError != null) {
                Text(
                    text = liveOtError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val finalOt = otText.toDoubleOrNull() ?: 0.0
                        if (otText.isNotBlank() && otText.toDoubleOrNull() == null) {
                            errorText = "Enter overtime as a number, e.g. 2.5"
                            return@Button
                        }
                        if (finalOt < 0.0 || finalOt > 24.0) {
                            errorText = "Overtime must be between 0 and 24 hours."
                            return@Button
                        }
                        if (selectedStatus == AttendanceStatus.NONE) {
                            // "Clear" removes the whole day entry on save.
                            onSave(selectedStatus, 0.0, "")
                        } else {
                            onSave(selectedStatus, finalOt, noteText.trim())
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_day_button")
                ) {
                    Text("Save Day $day")
                }
            }
        }
    }
}
