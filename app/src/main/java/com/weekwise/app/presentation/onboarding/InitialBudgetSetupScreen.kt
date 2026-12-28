package com.weekwise.app.presentation.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.AnimatedCurrencyText
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoDropdownField
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.WeekWiseDatePickerDialog
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.bentoTintedSurfaceColor
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor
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
                title = {
                    Text(
                        text = "First Week Setup",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Bento Card 1: Income & Savings
            BentoCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    BentoEyebrow(text = "Income & Savings", dotColor = extra.success)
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
                    val parsedIncome = CurrencyFormatter.parseToMinorUnits(state.weeklyIncomeText) ?: 0L
                    val parsedSavings = CurrencyFormatter.parseToMinorUnits(state.savingsTargetText) ?: 0L
                    if (parsedIncome > 0L) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 20, 30).forEach { pct ->
                                val targetMinor = (parsedIncome * pct) / 100L
                                val isPresetActive = parsedSavings == targetMinor && targetMinor > 0L
                                SuggestionChip(
                                    onClick = {
                                        viewModel.updateSavingsTarget(
                                            if (targetMinor == 0L) "0" else CurrencyFormatter.minorToEditableString(targetMinor)
                                        )
                                    },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = if (isPresetActive) {
                                            extra.successContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        labelColor = if (isPresetActive) {
                                            extra.success
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    ),
                                    label = {
                                        Text(
                                            text = "$pct%",
                                            fontWeight = if (isPresetActive) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Bento Card 2: Schedule & Duration
            BentoCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    BentoEyebrow(
                        text = "Cycle Schedule",
                        dotColor = MaterialTheme.colorScheme.tertiary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BentoDropdownField(
                            label = "Start Day",
                            items = DayOfWeek.entries,
                            selectedItem = state.cycleStartDay,
                            onItemSelected = viewModel::updateCycleStartDay,
                            itemLabel = DateUtils::dayOfWeekDisplayName,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Event,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        OutlinedButton(
                            onClick = { showStartDatePicker = true },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Starts: ${DateUtils.formatRelativeDate(state.startDateEpochDay)}")
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val selectedDurationOption = when {
                            customDurationSelected || state.durationDays !in listOf(7, 14, 30) -> BudgetDurationOption.CUSTOM
                            state.durationDays == 7 -> BudgetDurationOption.ONE_WEEK
                            state.durationDays == 14 -> BudgetDurationOption.TWO_WEEKS
                            else -> BudgetDurationOption.ONE_MONTH
                        }
                        BentoDropdownField(
                            label = "Budget Duration",
                            items = BudgetDurationOption.entries,
                            selectedItem = selectedDurationOption,
                            onItemSelected = { option ->
                                if (option.days != null) {
                                    customDurationSelected = false
                                    viewModel.updateDurationDays(option.days)
                                } else {
                                    customDurationSelected = true
                                }
                            },
                            itemLabel = { it.label },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        AnimatedVisibility(
                            visible = customDurationSelected || state.durationDays !in listOf(7, 14, 30),
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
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
                                shape = MaterialTheme.shapes.medium,
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = cardBorderColor()
                                ),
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
                }
            }

            // Bento Card 3: Live Confirmation Summary
            BentoCard(
                containerColor = bentoTintedSurfaceColor(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
                ),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BentoEyebrow(
                        text = state.validDurationDays?.let { "Initial Daily Budget · $it Days" }
                            ?: "Initial Daily Budget",
                        dotColor = MaterialTheme.colorScheme.primary,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (state.validDurationDays != null) {
                        AnimatedCurrencyText(
                            amountMinor = state.dailyBudgetMinor,
                            currencyCode = state.currencyCode,
                            showDecimalsIfWhole = true,
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = "—",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    )
                    SummaryRow(
                        label = "Weekly Income",
                        value = CurrencyFormatter.format(state.incomeMinor, state.currencyCode),
                        valueColor = extra.success
                    )
                    SummaryRow(
                        label = "Savings Allocation",
                        value = "- ${CurrencyFormatter.format(state.savingsMinor, state.currencyCode)}",
                        valueColor = MaterialTheme.colorScheme.tertiary
                    )
                    SummaryRow(
                        label = "Available Spending Budget",
                        value = CurrencyFormatter.format(state.spendingBudgetMinor, state.currencyCode),
                        bold = true,
                        valueColor = if (state.spendingBudgetMinor > 0L) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            extra.danger
                        }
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

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = { viewModel.completeSetup(onSetupCompleted) },
                enabled = !state.isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = "Confirm & Start First Week",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private enum class BudgetDurationOption(val days: Int?, val label: String) {
    ONE_WEEK(7, "7 days"),
    TWO_WEEKS(14, "14 days"),
    ONE_MONTH(30, "30 days"),
    CUSTOM(null, "Custom")
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color = Color.Unspecified
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
