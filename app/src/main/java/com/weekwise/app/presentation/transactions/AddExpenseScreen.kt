package com.weekwise.app.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoDropdownField
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.components.WeekWiseDatePickerDialog
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor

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
                title = {
                    Text(
                        text = if (transactionId != null) "Edit Expense" else "Add Expense",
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
            // Bento Card 1: Core Amount & Title
            BentoCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    BentoEyebrow(text = "Expense Entry", dotColor = extra.danger)
                    AmountInputField(
                        value = form.amountText,
                        onValueChange = viewModel::updateExpenseAmount,
                        label = "Amount",
                        currencySymbol = CurrencyFormatter.symbolFor(currencyCode)
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val symbol = CurrencyFormatter.symbolFor(currencyCode)
                        listOf(50L, 100L, 500L).forEach { preset ->
                            SuggestionChip(
                                onClick = {
                                    val currentMinor = CurrencyFormatter.parseToMinorUnits(form.amountText) ?: 0L
                                    val updated = currentMinor + (preset * 100L)
                                    viewModel.updateExpenseAmount(CurrencyFormatter.minorToEditableString(updated))
                                },
                                label = { Text("+$symbol$preset") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = form.title,
                        onValueChange = viewModel::updateExpenseTitle,
                        label = { Text("Title (e.g. Lunch, Bus Fare)") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = cardBorderColor()
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Bento Card 2: Category Selection
            BentoCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BentoEyebrow(text = "Category")
                    val selectedCategory = categories.find { it.id == form.selectedCategoryId }
                    BentoDropdownField(
                        label = "Expense Category",
                        items = categories,
                        selectedItem = selectedCategory,
                        onItemSelected = { viewModel.updateExpenseCategory(it.id) },
                        itemLabel = { it.name },
                        leadingIcon = { category ->
                            Icon(
                                imageVector = CategoryIconMapper.iconFor(category.iconKey),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            // Bento Card 3: Date, Cycle & Payment Method
            BentoCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BentoEyebrow(text = "Date & Method")
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(DateUtils.formatRelativeDate(form.dateEpochDay))
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Payment Method",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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

                    if (cycles.size > 1) {
                        HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Budget Cycle",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                }
            }

            // Bento Card 4: Optional Notes
            BentoCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BentoEyebrow(text = "Additional Details")
                    OutlinedTextField(
                        value = form.description,
                        onValueChange = viewModel::updateExpenseDescription,
                        label = { Text("Description (optional)") },
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = cardBorderColor()
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = form.notes,
                        onValueChange = viewModel::updateExpenseNotes,
                        label = { Text("Notes (optional)") },
                        minLines = 2,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = cardBorderColor()
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (form.errorMessage != null) {
                Text(
                    text = form.errorMessage!!,
                    color = extra.danger,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = { viewModel.submitExpense(onSuccess = onSaved) },
                enabled = !form.isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                if (form.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = if (transactionId != null) "Update Expense" else "Save Expense",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
