package com.weekwise.app.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.IncomeAllocation
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.theme.LocalExtraColors
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddIncomeScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val form by viewModel.incomeForm.collectAsStateWithLifecycle()
    val sources by viewModel.incomeSources.collectAsStateWithLifecycle()
    val categories by viewModel.incomeCategories.collectAsStateWithLifecycle()
    val savingsAccounts by viewModel.savingsAccounts.collectAsStateWithLifecycle()
    val currencyCode by viewModel.currencyCode.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(categories, form.selectedCategoryId) {
        if (form.selectedCategoryId == null && categories.isNotEmpty()) {
            viewModel.updateIncomeCategory(categories.first().id)
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = form.dateEpochDay * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val epochDay = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        viewModel.updateIncomeDate(epochDay)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Income") },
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
            AmountInputField(
                value = form.amountText,
                onValueChange = viewModel::updateIncomeAmount,
                label = "Income Amount",
                currencySymbol = CurrencyFormatter.symbolFor(currencyCode)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Income Source", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sources.forEach { source ->
                        FilterChip(
                            selected = form.selectedSourceName == source.name,
                            onClick = { viewModel.updateIncomeSource(source.name) },
                            label = { Text(source.name) }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Date: ${DateUtils.formatRelativeDate(form.dateEpochDay)}")
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Where should this income go?", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = form.allocation == IncomeAllocation.SPENDING,
                        onClick = { viewModel.updateIncomeAllocation(IncomeAllocation.SPENDING) },
                        label = { Text("Spending Budget") }
                    )
                    FilterChip(
                        selected = form.allocation == IncomeAllocation.SAVINGS,
                        onClick = { viewModel.updateIncomeAllocation(IncomeAllocation.SAVINGS) },
                        label = { Text("Savings") }
                    )
                    FilterChip(
                        selected = form.allocation == IncomeAllocation.SPLIT,
                        onClick = { viewModel.updateIncomeAllocation(IncomeAllocation.SPLIT) },
                        label = { Text("Split") }
                    )
                }
            }

            if (form.allocation == IncomeAllocation.SPLIT) {
                AmountInputField(
                    value = form.splitSavingsText,
                    onValueChange = viewModel::updateSplitSavingsText,
                    label = "Portion to Savings (rest goes to spending)",
                    currencySymbol = CurrencyFormatter.symbolFor(currencyCode)
                )
            }

            if ((form.allocation == IncomeAllocation.SAVINGS || form.allocation == IncomeAllocation.SPLIT) &&
                savingsAccounts.isNotEmpty()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Target Savings Goal", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        savingsAccounts.forEach { acc ->
                            FilterChip(
                                selected = (form.selectedSavingsAccountId ?: savingsAccounts.first().id) == acc.id,
                                onClick = { viewModel.updateIncomeSavingsAccount(acc.id) },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = form.description,
                onValueChange = viewModel::updateIncomeDescription,
                label = { Text("Description (optional)") },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            )

            if (form.errorMessage != null) {
                Text(
                    text = form.errorMessage!!,
                    color = extra.danger,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = { viewModel.submitIncome(onSuccess = onSaved) },
                enabled = !form.isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Record Income", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
