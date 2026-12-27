package com.weekwise.app.presentation.transactions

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.components.WeekWiseDatePickerDialog
import com.weekwise.app.presentation.theme.LocalExtraColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddExpenseScreen(
    transactionId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val form by viewModel.expenseForm.collectAsStateWithLifecycle()
    val categories by viewModel.expenseCategories.collectAsStateWithLifecycle()
    val cycles by viewModel.cycles.collectAsStateWithLifecycle()
    val currencyCode by viewModel.currencyCode.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(transactionId) {
        viewModel.loadExpenseForEdit(transactionId)
    }

    LaunchedEffect(categories, form.selectedCategoryId) {
        if (form.selectedCategoryId == null && categories.isNotEmpty()) {
            viewModel.updateExpenseCategory(categories.first().id)
        }
    }

    LaunchedEffect(cycles, form.selectedCycleId) {
        if (form.selectedCycleId == null && cycles.isNotEmpty()) {
            val defaultCycle = cycles.firstOrNull { it.status == CycleStatus.ACTIVE } ?: cycles.first()
            viewModel.updateExpenseCycle(defaultCycle.id)
        }
    }

    if (form.showOverspendWarning) {
        ConfirmDialog(
            title = "Exceeds Remaining Balance",
            message = "This expense is larger than your remaining spending balance (${form.overspendAmountFormatted}). Do you want to record it anyway?",
            confirmText = "Record Anyway",
            isDestructive = true,
            onConfirm = { viewModel.submitExpense(forceConfirmOverspend = true, onSuccess = onSaved) },
            onDismiss = viewModel::dismissOverspendWarning
        )
    }

    if (showDatePicker) {
        WeekWiseDatePickerDialog(
            initialEpochDay = form.dateEpochDay,
            onDateSelected = viewModel::updateExpenseDate,
            onDismiss = { showDatePicker = false }
        )
    }

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
                title = { Text(if (transactionId != null) "Edit Expense" else "Add Expense") },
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
                onValueChange = viewModel::updateExpenseAmount,
                label = "Amount",
                currencySymbol = CurrencyFormatter.symbolFor(currencyCode)
            )

            OutlinedTextField(
                value = form.title,
                onValueChange = viewModel::updateExpenseTitle,
                label = { Text("Title (e.g. Lunch, Bus Fare)") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Category", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { category ->
                        FilterChip(
                            selected = form.selectedCategoryId == category.id,
                            onClick = { viewModel.updateExpenseCategory(category.id) },
                            leadingIcon = {
                                Icon(
                                    imageVector = CategoryIconMapper.iconFor(category.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(category.name) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(DateUtils.formatRelativeDate(form.dateEpochDay))
                }
            }

            if (cycles.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Budget Cycle", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        cycles.forEach { cycle ->
                            val label = DateUtils.formatDateRange(cycle.startDateEpochDay, cycle.endDateEpochDay)
                            FilterChip(
                                selected = form.selectedCycleId == cycle.id,
                                onClick = { viewModel.updateExpenseCycle(cycle.id) },
                                label = {
                                    Text(if (cycle.status == CycleStatus.ACTIVE) "$label (Active)" else label)
                                }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Payment Method", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Cash", "bKash/MFS", "Card", "Bank").forEach { method ->
                        FilterChip(
                            selected = form.paymentMethod == method,
                            onClick = { viewModel.updateExpensePaymentMethod(method) },
                            label = { Text(method) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = form.description,
                onValueChange = viewModel::updateExpenseDescription,
                label = { Text("Description (optional)") },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = form.notes,
                onValueChange = viewModel::updateExpenseNotes,
                label = { Text("Notes (optional)") },
                minLines = 2,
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
                onClick = { viewModel.submitExpense(onSuccess = onSaved) },
                enabled = !form.isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (transactionId != null) "Update Expense" else "Save Expense",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
