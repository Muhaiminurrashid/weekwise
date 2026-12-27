package com.weekwise.app.presentation.cycles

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.weekwise.app.presentation.theme.screenContainerColor
import com.weekwise.app.presentation.theme.cardContainerColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.domain.model.RolloverOption
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.WeekWiseDatePickerDialog
import com.weekwise.app.presentation.theme.LocalExtraColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewBudgetCycleSetupScreen(
    previousCycleId: Long?,
    onBack: () -> Unit,
    onCreated: () -> Unit,
    viewModel: CyclesViewModel = hiltViewModel()
) {
    val form by viewModel.newCycleForm.collectAsStateWithLifecycle()
    val savingsAccounts by viewModel.savingsAccounts.collectAsStateWithLifecycle()
    val currencyCode by viewModel.currencyCode.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    var showStartDatePicker by remember { mutableStateOf(false) }
    var customDurationSelected by remember { mutableStateOf(false) }

    LaunchedEffect(previousCycleId) {
        viewModel.loadSetup(previousCycleId)
    }

    if (showStartDatePicker) {
        WeekWiseDatePickerDialog(
            initialEpochDay = form.startDateEpochDay,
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
                title = { Text("New Budget Cycle") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            form.previousMetrics?.let { prev ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                    border = BorderStroke(1.dp, extra.cardBorder),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Previous Week Summary",
                            style = MaterialTheme.typography.titleMedium
                        )
                        SummaryLine("Income", CurrencyFormatter.format(prev.totalIncomeMinor, currencyCode))
                        SummaryLine("Planned Savings", CurrencyFormatter.format(prev.plannedSavingsMinor, currencyCode))
                        SummaryLine("Total Expenses", CurrencyFormatter.format(prev.totalExpensesMinor, currencyCode))
                        HorizontalDivider(color = extra.cardBorder)
                        SummaryLine(
                            "Leftover Spending Money",
                            CurrencyFormatter.format(form.leftoverMinor, currencyCode),
                            bold = true
                        )
                    }
                }

                if (form.leftoverMinor > 0L) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                        border = BorderStroke(1.dp, extra.cardBorder),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "How should we handle leftover money?",
                                style = MaterialTheme.typography.titleSmall
                            )
                            RolloverChoiceRow(
                                selected = form.rolloverOption == RolloverOption.CARRY_FORWARD,
                                title = "Carry Forward",
                                subtitle = "Add to next week's spending budget",
                                onClick = { viewModel.updateRolloverOption(RolloverOption.CARRY_FORWARD) }
                            )
                            RolloverChoiceRow(
                                selected = form.rolloverOption == RolloverOption.ADD_TO_SAVINGS,
                                title = "Add to Savings",
                                subtitle = "Transfer leftover into accumulated savings",
                                onClick = { viewModel.updateRolloverOption(RolloverOption.ADD_TO_SAVINGS) }
                            )
                            RolloverChoiceRow(
                                selected = form.rolloverOption == RolloverOption.KEEP_SEPARATE,
                                title = "Keep Separate",
                                subtitle = "Leave outside next week's budget",
                                onClick = { viewModel.updateRolloverOption(RolloverOption.KEEP_SEPARATE) }
                            )

                            if (form.rolloverOption == RolloverOption.ADD_TO_SAVINGS && savingsAccounts.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    savingsAccounts.forEach { acc ->
                                        FilterChip(
                                            selected = (form.targetSavingsAccountId ?: savingsAccounts.first().id) == acc.id,
                                            onClick = { viewModel.updateTargetSavingsAccount(acc.id) },
                                            label = { Text(acc.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AmountInputField(
                value = form.incomeText,
                onValueChange = viewModel::updateIncomeText,
                label = "New Cycle Income",
                currencySymbol = CurrencyFormatter.symbolFor(currencyCode)
            )

            AmountInputField(
                value = form.savingsText,
                onValueChange = viewModel::updateSavingsText,
                label = "Planned Savings Allocation",
                currencySymbol = CurrencyFormatter.symbolFor(currencyCode)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Start Date & Duration", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(
                    onClick = { showStartDatePicker = true },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Starts: ${DateUtils.formatRelativeDate(form.startDateEpochDay)}")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 14, 30).forEach { days ->
                        FilterChip(
                            selected = !customDurationSelected && form.durationDays == days,
                            onClick = {
                                customDurationSelected = false
                                viewModel.updateDuration(days)
                            },
                            label = { Text("$days days") }
                        )
                    }
                    FilterChip(
                        selected = customDurationSelected || form.durationDays !in listOf(7, 14, 30),
                        onClick = {
                            customDurationSelected = true
                        },
                        label = { Text("Custom") }
                    )
                }
                if (customDurationSelected || form.durationDays !in listOf(7, 14, 30)) {
                    val parsedDuration = form.durationText.toIntOrNull()
                    val isDurationInvalid = parsedDuration == null || parsedDuration !in 1..365
                    OutlinedTextField(
                        value = form.durationText,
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
                val previewDays = form.durationText.toIntOrNull()?.takeIf { it in 1..365 }
                Text(
                    text = if (previewDays != null) {
                        "Cycle dates: ${
                            DateUtils.formatDateRange(
                                form.startDateEpochDay,
                                form.startDateEpochDay + previewDays - 1
                            )
                        }"
                    } else {
                        "Cycle dates: Enter a valid duration (1–365 days)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (previewDays != null) MaterialTheme.colorScheme.onSurfaceVariant else extra.danger
                )
            }

            if (form.errorMessage != null) {
                Text(
                    text = form.errorMessage!!,
                    color = extra.danger,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = { viewModel.startNewCycle(onSuccess = onCreated) },
                enabled = !form.isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Start New Cycle", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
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

@Composable
private fun RolloverChoiceRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
