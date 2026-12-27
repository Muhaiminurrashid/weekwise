package com.weekwise.app.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.BalanceHeroCard
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.components.TransactionRow
import com.weekwise.app.presentation.cycles.EditBudgetCycleDialog
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.cardContainerColor
import com.weekwise.app.presentation.theme.screenContainerColor
import com.weekwise.app.presentation.theme.weekWiseCardColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onViewAllTransactions: () -> Unit,
    onTransactionClick: (Long) -> Unit,
    onManageCycles: () -> Unit,
    onStartNewCycle: (Long?) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current

    val activeMetrics = state.metrics
    LaunchedEffect(activeMetrics == null) {
        if (activeMetrics == null) {
            if (state.editSavingsDialog.isOpen) viewModel.dismissEditSavingsDialog()
            if (state.editCycleDialog.isOpen) viewModel.dismissEditCycleDialog()
        }
    }

    if (state.editSavingsDialog.isOpen && activeMetrics != null) {
        EditCycleSavingsDialog(
            currentSavingsMinor = activeMetrics.plannedSavingsMinor,
            totalIncomeMinor = activeMetrics.totalIncomeMinor,
            currencyCode = state.preferences.currencyCode,
            isSaving = state.editSavingsDialog.isSaving,
            serverError = state.editSavingsDialog.errorMessage,
            onClearServerError = viewModel::clearEditSavingsError,
            onDismiss = viewModel::dismissEditSavingsDialog,
            onSave = { amountText ->
                viewModel.updateCycleSavings(activeMetrics.cycle.id, amountText)
            }
        )
    }

    if (state.editCycleDialog.isOpen && activeMetrics != null) {
        EditBudgetCycleDialog(
            cycle = activeMetrics.cycle,
            currencyCode = state.preferences.currencyCode,
            isSaving = state.editCycleDialog.isSaving,
            serverError = state.editCycleDialog.errorMessage,
            onDismiss = viewModel::dismissEditCycleDialog,
            onSave = { start, end, income, savings, carry, status ->
                viewModel.updateActiveCycle(
                    cycleId = activeMetrics.cycle.id,
                    startDateEpochDay = start,
                    endDateEpochDay = end,
                    totalIncomeMinor = income,
                    savingsAllocationMinor = savings,
                    carryForwardMinor = carry,
                    status = status
                )
            }
        )
    }

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = containerColor
                ),
                title = {
                    Column {
                        val greeting = if (state.preferences.userName.isNotBlank()) {
                            "Hi, ${state.preferences.userName}"
                        } else {
                            "WeekWise"
                        }
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        state.metrics?.let { m ->
                            Text(
                                text = DateUtils.formatDateRange(
                                    m.cycle.startDateEpochDay,
                                    m.cycle.endDateEpochDay
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .clickable(
                                        onClickLabel = "Edit cycle",
                                        role = Role.Button
                                    ) { viewModel.openEditCycleDialog() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onManageCycles) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Budget Cycles"
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    CircularProgressIndicator()
                }
            }
            state.metrics == null -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "No Active Budget Cycle",
                        subtitle = "Create a weekly budget cycle to start tracking your daily spending limit.",
                        action = {
                            Button(onClick = { onStartNewCycle(null) }) {
                                Text("Start Weekly Cycle")
                            }
                        }
                    )
                }
            }
            else -> {
                val metrics = state.metrics!!
                val currency = state.preferences.currencyCode

                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 4.dp,
                        bottom = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    if (metrics.isCycleEnded) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = extra.warningContainer.copy(alpha = 0.90f)
                                ),
                                border = BorderStroke(0.75.dp, cardBorderColor()),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Week Completed!",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Review leftover funds & start your next cycle.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(onClick = { onStartNewCycle(metrics.cycle.id) }) {
                                        Text("New Week")
                                    }
                                }
                            }
                        }
                    }

                    // 1. Current Balance & Daily Budget Card
                    item {
                        BalanceHeroCard(
                            metrics = metrics,
                            currencyCode = currency,
                            onEditSavings = viewModel::openEditSavingsDialog
                        )
                    }

                    // 2. Quick Actions
                    item {
                        QuickActionsRow(
                            onAddExpense = onAddExpense,
                            onAddIncome = onAddIncome,
                            onEditWeek = viewModel::openEditCycleDialog
                        )
                    }

                    // 3. Recent Transactions
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Transactions",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = onViewAllTransactions) {
                                Text("View All")
                            }
                        }
                    }

                    if (state.recentTransactions.isEmpty()) {
                        item {
                            Card(
                                colors = weekWiseCardColors(),
                                border = BorderStroke(0.75.dp, cardBorderColor()),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                EmptyStateView(
                                    icon = Icons.Rounded.ReceiptLong,
                                    title = "No transactions yet",
                                    subtitle = "Tap + Expense or + Income above to record your first entry."
                                )
                            }
                        }
                    } else {
                        items(
                            items = state.recentTransactions,
                            key = { it.transaction.id }
                        ) { item ->
                            TransactionRow(
                                item = item,
                                currencyCode = currency,
                                onClick = { onTransactionClick(item.transaction.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionsRow(
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onEditWeek: () -> Unit
) {
    val extra = LocalExtraColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickActionButton(
            icon = Icons.Rounded.Add,
            label = "Expense",
            tint = extra.danger,
            onClick = onAddExpense,
            modifier = Modifier.weight(1f)
        )
        QuickActionButton(
            icon = Icons.Rounded.Payments,
            label = "Income",
            tint = extra.success,
            onClick = onAddIncome,
            modifier = Modifier.weight(1f)
        )
        QuickActionButton(
            icon = Icons.Rounded.EditCalendar,
            label = "Edit",
            tint = MaterialTheme.colorScheme.secondary,
            onClick = onEditWeek,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun EditCycleSavingsDialog(
    currentSavingsMinor: Long,
    totalIncomeMinor: Long,
    currencyCode: String,
    isSaving: Boolean,
    serverError: String?,
    onClearServerError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var savingsText by remember(currentSavingsMinor) {
        mutableStateOf(
            if (currentSavingsMinor == 0L) "0"
            else CurrencyFormatter.minorToEditableString(currentSavingsMinor)
        )
    }
    val parsed = CurrencyFormatter.parseToMinorUnits(savingsText)
    val validationError = when {
        savingsText.isBlank() -> "Enter an amount"
        parsed == null -> "Enter a valid amount"
        parsed > totalIncomeMinor ->
            "Enter an amount up to ${CurrencyFormatter.format(totalIncomeMinor, currencyCode)}"
        else -> null
    }
    val isValid = parsed != null && parsed <= totalIncomeMinor
    val isUnchanged = parsed == currentSavingsMinor
    val displayedError = serverError ?: validationError
    val newSpendingBudget = if (isValid && parsed != null) {
        (totalIncomeMinor - parsed).coerceAtLeast(0L)
    } else null

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Change Weekly Savings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AmountInputField(
                    value = savingsText,
                    onValueChange = {
                        savingsText = it
                        if (serverError != null) onClearServerError()
                    },
                    label = "Savings Allocation",
                    currencySymbol = CurrencyFormatter.symbolFor(currencyCode),
                    isError = displayedError != null,
                    supportingText = displayedError
                )
                if (newSpendingBudget != null) {
                    Text(
                        text = "Remaining spending budget: ${CurrencyFormatter.format(newSpendingBudget, currencyCode)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(savingsText) },
                enabled = isValid && !isUnchanged && !isSaving
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = cardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(0.75.dp, cardBorderColor()),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp, horizontal = 6.dp)
        ) {
            Surface(
                color = tint.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier = Modifier.size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}
