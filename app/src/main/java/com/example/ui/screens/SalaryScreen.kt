package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EsbExitType
import com.example.data.SaudiPayrollCalculator
import com.example.ui.PayrollDashboardState
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionCard
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoValue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SalaryScreen(
    state: PayrollDashboardState,
    onSelectMonth: (String) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onSaveSettings: (
        basicSalary: Double,
        otherAllowance: Double,
        convRate: Double,
        otMultiplier: Double,
        gosiPercent: Double,
        otherDeduction: Double,
        bonus: Double
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = AppTheme.semantic
    val settings = state.settings
    val stats = state.cycleStats

    var basicText by remember(settings.basicSalary) { mutableStateOf(formatInput(settings.basicSalary)) }
    var allowText by remember(settings.otherAllowance) { mutableStateOf(formatInput(settings.otherAllowance)) }
    var gosiText by remember(settings.gosiPercent) { mutableStateOf(formatInput(settings.gosiPercent)) }
    var bonusText by remember(settings.bonus) { mutableStateOf(formatInput(settings.bonus)) }
    var otherDedText by remember(settings.otherDeduction) { mutableStateOf(formatInput(settings.otherDeduction)) }
    var otMultiplier by remember(settings.otMultiplier) { mutableStateOf(settings.otMultiplier) }

    // Calendar-synced by default; user can temporarily test "what-if" numbers
    var isManualOverride by remember(state.selectedMonthKey) { mutableStateOf(false) }
    // Keyed by month only: keying by the stats values would silently discard a
    // manual what-if edit whenever the underlying calendar data changed.
    var absentText by remember(state.selectedMonthKey) {
        mutableStateOf(stats.absentDays.toString())
    }
    var otText by remember(state.selectedMonthKey) {
        mutableStateOf(SaudiPayrollCalculator.formatHours(stats.totalOtHours))
    }

    LaunchedEffect(stats.absentDays, stats.totalOtHours, isManualOverride) {
        if (!isManualOverride) {
            absentText = stats.absentDays.toString()
            otText = SaudiPayrollCalculator.formatHours(stats.totalOtHours)
        }
    }

    var showAdjustments by remember { mutableStateOf(false) }
    var showEsb by remember { mutableStateOf(false) }
    var esbYearsText by remember { mutableStateOf("2") }
    var esbExitType by remember { mutableStateOf(EsbExitType.TERMINATION) }

    val basicVal = basicText.toDoubleOrNull() ?: 0.0
    val allowVal = allowText.toDoubleOrNull() ?: 0.0
    val absentVal = (absentText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, stats.daysInMonth.toDouble())
    val otVal = (otText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val gosiVal = (gosiText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 30.0)
    val bonusVal = (bonusText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val otherDedVal = (otherDedText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)

    val liveBreakdown = remember(basicVal, allowVal, absentVal, otVal, settings.convRate, otMultiplier, gosiVal, bonusVal, otherDedVal) {
        SaudiPayrollCalculator.calculateSalary(
            basicSalary = basicVal,
            otherAllowance = allowVal,
            absentDays = absentVal,
            otHours = otVal,
            convRate = settings.convRate,
            otMultiplier = otMultiplier,
            gosiPercent = gosiVal,
            bonus = bonusVal,
            otherDeduction = otherDedVal
        )
    }

    val esbEstimate = remember(liveBreakdown.grossSalary, esbYearsText, esbExitType) {
        SaudiPayrollCalculator.calculateEndOfService(
            monthlyGrossWage = liveBreakdown.grossSalary,
            yearsOfService = esbYearsText.toDoubleOrNull() ?: 0.0,
            exitType = esbExitType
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
                    selectedMonthKey = state.selectedMonthKey,
                    onSelectMonth = onSelectMonth,
                    onShiftMonth = onShiftMonth,
                    subtitle = "Auto OT: ${stats.otRangeLabel}"
                )
            }

            // Inputs Card
            item {
                SectionCard(
                    title = "Salary Inputs",
                    badge = if (isManualOverride) "What-If Mode" else "Synced 16–15",
                    icon = Icons.Rounded.Calculate
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = basicText,
                            onValueChange = { if (isDecimalInput(it)) basicText = it },
                            label = { Text("Basic (SAR)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("basic_salary_input")
                        )
                        OutlinedTextField(
                            value = allowText,
                            onValueChange = { if (isDecimalInput(it)) allowText = it },
                            label = { Text("Allowances (SAR)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("allowances_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = absentText,
                            onValueChange = {
                                if (isDecimalInput(it)) {
                                    absentText = it
                                    isManualOverride = true
                                }
                            },
                            label = { Text("Absent (0–${stats.daysInMonth}d)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("absent_days_input")
                        )
                        OutlinedTextField(
                            value = otText,
                            onValueChange = {
                                if (isDecimalInput(it)) {
                                    otText = it
                                    isManualOverride = true
                                }
                            },
                            label = { Text("OT Hours (${stats.otRangeLabel})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("salary_ot_hours_input")
                        )
                    }

                    if (!isManualOverride) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "OT split: ${stats.partALabel} (${SaudiPayrollCalculator.formatHours(stats.partAOtHours)}h) + ${stats.partBLabel} (${SaudiPayrollCalculator.formatHours(stats.partBOtHours)}h) • Present: ${stats.presentDays}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Previewing custom numbers (not changing calendar).",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    isManualOverride = false
                                    absentText = stats.absentDays.toString()
                                    otText = SaudiPayrollCalculator.formatHours(stats.totalOtHours)
                                }
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset to calendar", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Collapsible Optional Adjustments (all default to 0 / 1.5x so original formula is unchanged)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdjustments = !showAdjustments }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Optional Adjustments (OT Rate, GOSI, Bonus)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = if (showAdjustments) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle optional adjustments"
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAdjustments) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "OT Multiplier (Saudi Art. 107 default is 1.5x)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1.5 to "1.5x Standard", 2.0 to "2.0x Holiday").forEach { (m, label) ->
                                    FilterChip(
                                        selected = otMultiplier == m,
                                        onClick = { otMultiplier = m },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = gosiText,
                                    onValueChange = { if (isDecimalInput(it)) gosiText = it },
                                    label = { Text("GOSI % (0% Expat)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = bonusText,
                                    onValueChange = { if (isDecimalInput(it)) bonusText = it },
                                    label = { Text("Bonus (SAR)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = otherDedText,
                                onValueChange = { if (isDecimalInput(it)) otherDedText = it },
                                label = { Text("Advance / Other Deduction (SAR)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            onSaveSettings(
                                basicVal,
                                allowVal,
                                settings.convRate,
                                otMultiplier,
                                gosiVal,
                                otherDedVal,
                                bonusVal
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_salary_settings_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Base Salary & Sync")
                    }
                }
            }

            // Salary Slip Summary Card
            item {
                SectionCard(
                    title = "Salary Summary",
                    badge = SaudiPayrollCalculator.formatMonthLabel(state.selectedMonthKey)
                ) {
                    SlipRow("Basic Salary", "${SaudiPayrollCalculator.formatSar(liveBreakdown.basicSalary)} SAR")
                    SlipRow("Other Allowances", "${SaudiPayrollCalculator.formatSar(liveBreakdown.otherAllowance)} SAR")
                    SlipRow("Gross Salary", "${SaudiPayrollCalculator.formatSar(liveBreakdown.grossSalary)} SAR", bold = true)
                    SlipRow(
                        "OT Hourly Rate (${SaudiPayrollCalculator.formatHours(liveBreakdown.otMultiplier)}x)",
                        "${SaudiPayrollCalculator.formatSar(liveBreakdown.otHourlyRate)} SAR/h"
                    )
                    SlipRow(
                        "Overtime Pay (${SaudiPayrollCalculator.formatHours(liveBreakdown.otHours)} hrs)",
                        "+${SaudiPayrollCalculator.formatSar(liveBreakdown.otPay)} SAR",
                        valueColor = semantic.success
                    )
                    if (liveBreakdown.bonus > 0.0) {
                        SlipRow(
                            "Bonus / Addition",
                            "+${SaudiPayrollCalculator.formatSar(liveBreakdown.bonus)} SAR",
                            valueColor = semantic.success
                        )
                    }
                    SlipRow(
                        "Absence Deduction (${SaudiPayrollCalculator.formatHours(liveBreakdown.absentDays)} d)",
                        "-${SaudiPayrollCalculator.formatSar(liveBreakdown.absenceDeduction)} SAR",
                        valueColor = MaterialTheme.colorScheme.error
                    )
                    if (liveBreakdown.gosiDeduction > 0.0) {
                        SlipRow(
                            "GOSI (${SaudiPayrollCalculator.formatHours(liveBreakdown.gosiPercent)}%)",
                            "-${SaudiPayrollCalculator.formatSar(liveBreakdown.gosiDeduction)} SAR",
                            valueColor = MaterialTheme.colorScheme.error
                        )
                    }
                    if (liveBreakdown.otherDeduction > 0.0) {
                        SlipRow(
                            "Advance / Other Deduction",
                            "-${SaudiPayrollCalculator.formatSar(liveBreakdown.otherDeduction)} SAR",
                            valueColor = MaterialTheme.colorScheme.error
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        thickness = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Net Salary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${SaudiPayrollCalculator.formatSar(liveBreakdown.netSalarySar)} SAR",
                            style = MonoMetricMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PKR Equivalent (@ ${SaudiPayrollCalculator.formatSar(liveBreakdown.convRate)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${SaudiPayrollCalculator.formatPkr(liveBreakdown.netSalaryPkr)} PKR",
                                style = MonoValue,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            // Keep the shared slip consistent with the previewed
                            // (possibly what-if) absent/OT numbers on screen.
                            val slipStats = if (isManualOverride) {
                                stats.copy(
                                    absentDays = liveBreakdown.absentDays.toInt(),
                                    totalOtHours = liveBreakdown.otHours
                                )
                            } else stats
                            val slipText = SaudiPayrollCalculator.buildSalarySlipText(
                                monthKey = state.selectedMonthKey,
                                stats = slipStats,
                                breakdown = liveBreakdown
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Salary Slip — ${SaudiPayrollCalculator.formatMonthLabel(state.selectedMonthKey)}")
                                putExtra(Intent.EXTRA_TEXT, slipText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Salary Slip"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_salary_slip_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Salary Slip")
                    }
                }
            }

            // Bonus Utility: Saudi End of Service Benefit (ESB) Estimator
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showEsb = !showEsb },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WorkHistory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "End of Service (ESB) Estimator",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Saudi Labor Law Art. 84 & 85 (Optional Tool)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showEsb) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle ESB estimator"
                            )
                        }

                        AnimatedVisibility(visible = showEsb) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = esbYearsText,
                                    onValueChange = { if (isDecimalInput(it)) esbYearsText = it },
                                    label = { Text("Years of Service") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    EsbExitType.entries.forEach { type ->
                                        FilterChip(
                                            selected = esbExitType == type,
                                            onClick = { esbExitType = type },
                                            label = {
                                                Text(
                                                    if (type == EsbExitType.TERMINATION) "Contract End / Term (100%)"
                                                    else "Resignation (Art. 85)"
                                                )
                                            }
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        SlipRow("Gross Wage Used", "${SaudiPayrollCalculator.formatSar(esbEstimate.wageUsed)} SAR")
                                        SlipRow("Share Applied", "${kotlin.math.round(esbEstimate.ratioApplied * 100).toInt()}%")
                                        SlipRow(
                                            "Estimated ESB",
                                            "${SaudiPayrollCalculator.formatSar(esbEstimate.payableAmount)} SAR",
                                            bold = true,
                                            valueColor = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "≈ ${SaudiPayrollCalculator.formatPkr(esbEstimate.payableAmount * settings.convRate)} PKR",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun SlipRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoValue,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}

private fun formatInput(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else value.toString()

private fun isDecimalInput(text: String): Boolean =
    text.isEmpty() || text.matches(Regex("^\\d{0,7}(\\.\\d{0,2})?$"))
