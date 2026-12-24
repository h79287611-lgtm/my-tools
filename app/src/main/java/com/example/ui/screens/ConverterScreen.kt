package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.SaudiPayrollCalculator
import com.example.ui.PayrollDashboardState
import com.example.ui.components.SectionCard
import com.example.ui.theme.MonoMetricMedium
import java.util.Locale

private val QUICK_SAR_AMOUNTS = listOf(100.0, 500.0, 1000.0, 1400.0, 2500.0, 5000.0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConverterScreen(
    state: PayrollDashboardState,
    onSaveRate: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val savedRate = state.settings.convRate
    val netSalary = state.salaryBreakdown.netSalarySar

    var rateText by remember(savedRate) {
        mutableStateOf(
            if (savedRate % 1.0 == 0.0) savedRate.toInt().toString()
            else String.format(Locale.US, "%.2f", savedRate)
        )
    }
    var sarText by remember(netSalary) {
        mutableStateOf(String.format(Locale.US, "%.2f", netSalary))
    }
    var pkrText by remember(netSalary, savedRate) {
        mutableStateOf(String.format(Locale.US, "%.2f", netSalary * savedRate))
    }
    val parsedRate = rateText.toDoubleOrNull()
    val rateError = when {
        rateText.isBlank() -> "Enter an exchange rate"
        parsedRate == null || parsedRate <= 0.0 -> "Rate must be greater than 0"
        parsedRate > 10_000.0 -> "Rate must be 10,000 or less"
        else -> null
    }

    val activeRate = rateText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: savedRate
    val activeSar = sarText.toDoubleOrNull() ?: 0.0
    val activePkr = pkrText.toDoubleOrNull() ?: 0.0

    fun updateFromSar(input: String) {
        sarText = input
        val v = input.toDoubleOrNull()
        pkrText = if (v != null && activeRate > 0.0) {
            String.format(Locale.US, "%.2f", v * activeRate)
        } else ""
    }

    fun updateFromPkr(input: String) {
        pkrText = input
        val v = input.toDoubleOrNull()
        sarText = if (v != null && activeRate > 0.0) {
            String.format(Locale.US, "%.2f", v / activeRate)
        } else ""
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionCard(
                    title = "SAR ⇄ PKR Converter",
                    badge = "Offline Ready",
                    icon = Icons.Rounded.CurrencyExchange
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { raw ->
                                if (raw.isEmpty() || raw.matches(Regex("^\\d{0,5}(\\.\\d{0,4})?$"))) {
                                    rateText = raw
                                    val r = raw.toDoubleOrNull()
                                    val s = sarText.toDoubleOrNull()
                                    if (r != null && r > 0.0 && s != null) {
                                        pkrText = String.format(Locale.US, "%.2f", s * r)
                                    }
                                }
                            },
                            label = { Text("1 SAR in PKR") },
                            isError = rateError != null,
                            supportingText = {
                                if (rateError != null) Text(rateError)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("conv_rate_input")
                        )
                        Button(
                            onClick = {
                                val r = rateText.toDoubleOrNull()
                                if (r != null && rateError == null) onSaveRate(r)
                            },
                            enabled = rateError == null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("save_rate_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save exchange rate", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = sarText,
                        onValueChange = { raw ->
                            if (raw.isEmpty() || raw.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) {
                                updateFromSar(raw)
                            }
                        },
                        label = { Text("Saudi Riyal (SAR)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conv_sar_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        AssistChip(
                            onClick = {
                                val oldSar = sarText
                                val oldPkr = pkrText
                                if (oldSar.isNotBlank()) {
                                    updateFromPkr(oldSar)
                                } else if (oldPkr.isNotBlank()) {
                                    updateFromSar(oldPkr)
                                }
                            },
                            label = { Text("Swap Amount") },
                            leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                    }

                    OutlinedTextField(
                        value = pkrText,
                        onValueChange = { raw ->
                            if (raw.isEmpty() || raw.matches(Regex("^\\d{0,11}(\\.\\d{0,2})?$"))) {
                                updateFromPkr(raw)
                            }
                        },
                        label = { Text("Pakistani Rupee (PKR)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conv_pkr_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Quick Amounts (SAR)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = { updateFromSar(String.format(Locale.US, "%.2f", netSalary)) },
                            label = { Text("My Net Salary") }
                        )
                        QUICK_SAR_AMOUNTS.forEach { amt ->
                            AssistChip(
                                onClick = { updateFromSar(amt.toInt().toString()) },
                                label = { Text("${amt.toInt()} SAR") }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Live Result (@ ${SaudiPayrollCalculator.formatSar(activeRate)} PKR)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${SaudiPayrollCalculator.formatSar(activeSar)} SAR = ${SaudiPayrollCalculator.formatPkr(activePkr)} PKR",
                                style = MonoMetricMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
