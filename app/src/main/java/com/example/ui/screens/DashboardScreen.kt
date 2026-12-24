package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SaudiPayrollCalculator
import com.example.ui.PayrollDashboardState
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionCard
import com.example.ui.components.StatMetricCard
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoValue

@Composable
fun DashboardScreen(
    state: PayrollDashboardState,
    onSelectMonth: (String) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onNavigateAttendance: () -> Unit,
    onNavigateSalary: () -> Unit,
    onNavigateConverter: () -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stats = state.cycleStats
    val breakdown = state.salaryBreakdown
    val semantic = AppTheme.semantic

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
                    subtitle = "OT Cycle: ${stats.otRangeLabel}"
                )
            }

            // Hero Estimated Net Salary Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(semantic.heroStart, semantic.heroEnd)
                            )
                        )
                ) {
                    // Decorative soft orbs for depth (purely visual)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 46.dp, y = (-58).dp)
                            .size(168.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (-38).dp, y = 52.dp)
                            .size(128.dp)
                            .clip(CircleShape)
                            .background(semantic.heroAccent.copy(alpha = 0.16f))
                    )
                    Column(modifier = Modifier.padding(22.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Estimated Net Salary",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = SaudiPayrollCalculator.formatMonthLabel(state.selectedMonthKey),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = SaudiPayrollCalculator.formatSar(breakdown.netSalarySar),
                                style = MonoMetricLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SAR",
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.heroAccent,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "≈ ${SaudiPayrollCalculator.formatPkr(breakdown.netSalaryPkr)} PKR  (@ ${SaudiPayrollCalculator.formatSar(breakdown.convRate)})",
                            style = MonoValue,
                            color = Color.White.copy(alpha = 0.82f)
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HeroMiniStat("Gross", "${SaudiPayrollCalculator.formatSar(breakdown.grossSalary, 0)} SAR")
                            HeroMiniStat("OT Pay", "+${SaudiPayrollCalculator.formatSar(breakdown.otPay, 0)} SAR", Color(0xFF6EE7B7))
                            HeroMiniStat(
                                "Absence",
                                "-${SaudiPayrollCalculator.formatSar(breakdown.absenceDeduction, 0)} SAR",
                                Color(0xFFFCA5A5)
                            )
                        }
                    }
                }
            }

            // Explicit Saudi Cycle Rule Banner (highlights FIXED 16th-current to 15th-next rule!)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "Overtime cycle rule",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Timesheet Cycle Breakdown",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CyclePillBox(
                                title = "Duty Days",
                                value = stats.dutyRangeLabel,
                                detail = "${stats.presentDays}P / ${stats.absentDays}A / ${stats.leaveDays}L",
                                modifier = Modifier.weight(1f)
                            )
                            CyclePillBox(
                                title = "Overtime Cycle",
                                value = stats.otRangeLabel,
                                detail = "${stats.partALabel} (${SaudiPayrollCalculator.formatHours(stats.partAOtHours)}h) + ${stats.partBLabel} (${SaudiPayrollCalculator.formatHours(stats.partBOtHours)}h)",
                                modifier = Modifier.weight(1.35f)
                            )
                        }
                    }
                }
            }

            // 2x2 Stats Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            icon = Icons.Rounded.CheckCircle,
                            iconBg = semantic.successContainer,
                            iconTint = semantic.success,
                            value = stats.presentDays.toString(),
                            label = "Present Days",
                            sublabel = stats.dutyRangeLabel,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            icon = Icons.Rounded.Cancel,
                            iconBg = semantic.dangerContainer,
                            iconTint = MaterialTheme.colorScheme.error,
                            value = stats.absentDays.toString(),
                            label = "Absent Days",
                            sublabel = "-${SaudiPayrollCalculator.formatSar(breakdown.absenceDeduction, 0)} SAR",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            icon = Icons.Rounded.Schedule,
                            iconBg = semantic.warningContainer,
                            iconTint = semantic.warning,
                            value = "${SaudiPayrollCalculator.formatHours(stats.totalOtHours)} h",
                            label = "Cycle Overtime",
                            sublabel = stats.otRangeLabel,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            icon = Icons.Rounded.EventBusy,
                            iconBg = semantic.leaveContainer,
                            iconTint = semantic.leave,
                            value = stats.leaveDays.toString(),
                            label = "Leave / Off",
                            sublabel = "No deduction",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions Card
            item {
                SectionCard(title = "Quick Actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onNavigateAttendance,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("quick_attendance_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Attendance")
                        }
                        OutlinedButton(
                            onClick = onNavigateSalary,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("quick_salary_button")
                        ) {
                            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salary Slip")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onNavigateConverter,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("quick_converter_button")
                        ) {
                            Icon(Icons.Rounded.CurrencyExchange, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SAR ⇄ PKR")
                        }
                        OutlinedButton(
                            onClick = onSyncNow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("quick_sync_button")
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Cloud")
                        }
                    }
                }
            }

            // Saudi Labor Law Reference Card
            item {
                SectionCard(
                    title = "Saudi Labor Law Rules",
                    badge = "Art. 107",
                    icon = Icons.Rounded.Gavel
                ) {
                    LawRuleRow("Duty / Attendance", "1st to end of selected month (${stats.dutyRangeLabel}).")
                    Spacer(modifier = Modifier.height(8.dp))
                    LawRuleRow("Overtime Closing", "16th of selected month to 15th of next month (${stats.otRangeLabel}).")
                    Spacer(modifier = Modifier.height(8.dp))
                    LawRuleRow("OT Formula (1.5x)", "(Basic ÷ 30 ÷ 8) × 1.5 = ${SaudiPayrollCalculator.formatSar(breakdown.otHourlyRate)} SAR/h")
                    Spacer(modifier = Modifier.height(8.dp))
                    LawRuleRow("Absence Deduction", "(Basic + Allowances) ÷ 30 × Absent Days")
                    Spacer(modifier = Modifier.height(8.dp))
                    LawRuleRow("Working Hours Note", "Standard: 8h/day (48h/wk). Ramadan: 6h/day (Muslim employees). Weekly rest: Friday.")
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    valueColor: Color = Color.White
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.10f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
            Text(
                text = value,
                style = MonoValue,
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CyclePillBox(
    title: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LawRuleRow(title: String, body: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
