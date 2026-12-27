package com.weekwise.app.presentation.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.weekwise.app.presentation.theme.screenContainerColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.WeekWiseDatePickerDialog
import com.weekwise.app.presentation.theme.LocalExtraColors
import java.time.DayOfWeek

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InitialBudgetSetupScreen(
    viewModel: OnboardingViewModel,
    onBack: () -> Unit,
    onSetupCompleted: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    val symbol = CurrencyFormatter.symbolFor(state.currencyCode)
    var showStartDatePicker by remember { mutableStateOf(false) }
    var customDurationSelected by remember { mutableStateOf(false) }

    if (showStartDatePicker) {
        WeekWiseDatePickerDialog(
            initialEpochDay = state.startDateEpochDay,
            onDateSelected = viewModel::updateStartDate,
            onDismiss = { showStartDatePicker = false }
        )
    }

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
                title = { Text("Initial Budget Setup") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            AmountInputField(
                value = state.weeklyIncomeText,
                onValueChange = viewModel::updateWeeklyIncome,
                label = "Weekly Income",
                currencySymbol = symbol
            )

            AmountInputField(
                value = state.savingsTargetText,
                onValueChange = viewModel::updateSavingsTarget,
                label = "Preferred Savings Allocation",
                currencySymbol = symbol
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Cycle Start Date",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = state.cycleStartDay == day,
                            onClick = { viewModel.updateCycleStartDay(day) },
                            label = { Text(DateUtils.dayOfWeekDisplayName(day).take(3)) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showStartDatePicker = true },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Starts: ${DateUtils.formatRelativeDate(state.startDateEpochDay)}")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Budget Duration",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 14, 30).forEach { days ->
                        FilterChip(
                            selected = !customDurationSelected && state.durationDays == days,
                            onClick = {
                                customDurationSelected = false
                                viewModel.updateDurationDays(days)
                            },
                            label = { Text("$days days") }
                        )
                    }
                    FilterChip(
                        selected = customDurationSelected || state.durationDays !in listOf(7, 14, 30),
                        onClick = {
                            customDurationSelected = true
                        },
                        label = { Text("Custom") }
                    )
                }
                if (customDurationSelected || state.durationDays !in listOf(7, 14, 30)) {
                    val parsedDuration = state.durationText.toIntOrNull()
                    val isDurationInvalid = parsedDuration == null || parsedDuration !in 1..365
                    OutlinedTextField(
                        value = state.durationText,
                        onValueChange = viewModel::updateDurationText,
                        label = { Text("Custom days (1–365)") },
                        isError = isDurationInvalid,
                        supportingText = if (isDurationInvalid) {
                            { Text("Enter a number from 1 to 365") }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val previewDays = state.validDurationDays
                Text(
                    text = if (previewDays != null) {
                        "Cycle dates: ${
                            DateUtils.formatDateRange(
                                state.startDateEpochDay,
                                state.startDateEpochDay + previewDays - 1
                            )
                        }"
                    } else {
                        "Cycle dates: Enter a valid duration (1–365 days)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (previewDays != null) MaterialTheme.colorScheme.onSurfaceVariant else extra.danger
                )
            }

            // Live Confirmation Summary Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "First Week Summary",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    SummaryRow(
                        label = "Weekly Income",
                        value = CurrencyFormatter.format(state.incomeMinor, state.currencyCode)
                    )
                    SummaryRow(
                        label = "Savings Allocation",
                        value = "- ${CurrencyFormatter.format(state.savingsMinor, state.currencyCode)}"
                    )
                    HorizontalDivider(color = extra.cardBorder)
                    SummaryRow(
                        label = "Available Spending Budget",
                        value = CurrencyFormatter.format(state.spendingBudgetMinor, state.currencyCode),
                        bold = true
                    )
                    SummaryRow(
                        label = state.validDurationDays?.let { "Initial Daily Budget ($it days)" }
                            ?: "Initial Daily Budget",
                        value = if (state.validDurationDays != null) {
                            CurrencyFormatter.format(
                                state.dailyBudgetMinor,
                                state.currencyCode,
                                showDecimalsIfWhole = true
                            )
                        } else {
                            "—"
                        },
                        bold = true
                    )
                }
            }

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage!!,
                    color = extra.danger,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = { viewModel.completeSetup(onSetupCompleted) },
                enabled = !state.isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Confirm & Start First Week", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
