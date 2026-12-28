package com.weekwise.app.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.BalanceHeroCard
import com.weekwise.app.presentation.components.BentoActionTile
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoRow
import com.weekwise.app.presentation.components.BentoSectionHeader
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.components.TransactionRow
import com.weekwise.app.presentation.cycles.EditBudgetCycleDialog
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.bentoTintedSurfaceColor
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.cardContainerColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor
import kotlin.math.roundToInt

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
    listState: LazyListState = rememberLazyListState(),
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val editSavingsDialog by viewModel.editSavingsDialog.collectAsStateWithLifecycle()
    val editCycleDialog by viewModel.editCycleDialog.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current

    val activeMetrics = state.metrics
    LaunchedEffect(activeMetrics == null) {
        if (activeMetrics == null) {
            if (editSavingsDialog.isOpen) viewModel.dismissEditSavingsDialog()
            if (editCycleDialog.isOpen) viewModel.dismissEditCycleDialog()
        }
    }

    if (editSavingsDialog.isOpen && activeMetrics != null) {
        EditCycleSavingsDialog(
            currentSavingsMinor = activeMetrics.plannedSavingsMinor,
            totalIncomeMinor = activeMetrics.totalIncomeMinor,
            currencyCode = state.preferences.currencyCode,
            isSaving = editSavingsDialog.isSaving,
            serverError = editSavingsDialog.errorMessage,
            onClearServerError = viewModel::clearEditSavingsError,
            onDismiss = viewModel::dismissEditSavingsDialog,
            onSave = { amountText ->
                viewModel.updateCycleSavings(activeMetrics.cycle.id, amountText)
            }
        )
    }

    if (editCycleDialog.isOpen && activeMetrics != null) {
        EditBudgetCycleDialog(
            cycle = activeMetrics.cycle,
            currencyCode = state.preferences.currencyCode,
            isSaving = editCycleDialog.isSaving,
            serverError = editCycleDialog.errorMessage,
            onClearServerError = viewModel::clearEditCycleError,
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
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val greeting = if (state.preferences.userName.isNotBlank()) {
                            "Hi, ${state.preferences.userName}"
                        } else {
                            "WeekWise"
                        }
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        state.metrics?.let { m ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(
                                        onClickLabel = "Edit cycle",
                                        role = Role.Button
                                    ) { viewModel.openEditCycleDialog() }
                                    .padding(vertical = 1.dp)
                            ) {
                                Text(
                                    text = DateUtils.formatDateRange(
                                        m.cycle.startDateEpochDay,
                                        m.cycle.endDateEpochDay
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        HeaderIconPill(
                            icon = Icons.Rounded.CalendarMonth,
                            contentDescription = "Budget Cycles",
                            onClick = onManageCycles
                        )
                        HeaderIconPill(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            onClick = onOpenSettings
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
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }
            }
            state.metrics == null -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(16.dp)
                ) {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStateView(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "No Active Budget Cycle",
                            subtitle = "Create a weekly budget cycle to start tracking your daily spending limit.",
                            action = {
                                Button(
                                    onClick = { onStartNewCycle(null) },
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Text("Start Weekly Cycle")
                                }
                            }
                        )
                    }
                }
            }
            else -> {
                val metrics = state.metrics!!
                val currency = state.preferences.currencyCode

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 4.dp,
                        bottom = 14.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    // Cycle Completed Banner
                    if (metrics.isCycleEnded) {
                        item {
                            BentoCard(
                                containerColor = bentoTintedSurfaceColor(extra.warningContainer),
                                borderColor = extra.warning.copy(alpha = 0.28f),
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        BentoEyebrow(
                                            text = "Cycle Complete",
                                            color = extra.warning
                                        )
                                        Text(
                                            text = "Review leftover funds & start next week.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Button(
                                        onClick = { onStartNewCycle(metrics.cycle.id) },
                                        shape = MaterialTheme.shapes.medium
                                    ) {
                                        Text("New Week")
                                    }
                                }
                            }
                        }
                    }

                    // Bento Block 1: Hero Balance Card
                    item {
                        BalanceHeroCard(
                            metrics = metrics,
                            currencyCode = currency,
                            onEditSavings = viewModel::openEditSavingsDialog
                        )
                    }

                    // Bento Block 2: Asymmetric 2-Column Pace & Savings Row
                    item {
                        BentoRow(spacing = 8.dp) {
                            // Daily Pace Tile (wider)
                            BentoCard(
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier
                                    .weight(1.18f)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxHeight(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    BentoEyebrow(
                                        text = "Daily Pace",
                                        dotColor = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = CurrencyFormatter.format(
                                                metrics.recommendedDailyBudgetMinor,
                                                currency
                                            ),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (metrics.isCycleEnded) {
                                                "Cycle ended"
                                            } else {
                                                "Today left: ${
                                                    CurrencyFormatter.format(
                                                        metrics.todaySuggestedSpendingMinor,
                                                        currency
                                                    )
                                                }"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Weekly Savings Tile (tappable to edit)
                            BentoCard(
                                onClick = viewModel::openEditSavingsDialog,
                                containerColor = bentoTintedSurfaceColor(
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                ),
                                borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier
                                    .weight(0.82f)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxHeight(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    BentoEyebrow(
                                        text = "Saved",
                                        color = MaterialTheme.colorScheme.secondary,
                                        trailingIcon = Icons.Rounded.Edit,
                                        trailingTint = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${metrics.savingsRatePercentage.roundToInt()}%",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = CurrencyFormatter.format(
                                                metrics.plannedSavingsMinor,
                                                currency
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bento Block 3: Tactile Quick Actions
                    item {
                        QuickActionsBentoRow(
                            onAddExpense = onAddExpense,
                            onAddIncome = onAddIncome,
                            onEditWeek = viewModel::openEditCycleDialog
                        )
                    }

                    // Bento Block 4: Recent Activity Grouped Card
                    item {
                        Spacer(modifier = Modifier.height(2.dp))
                        BentoSectionHeader(
                            title = "Recent Activity",
                            actionLabel = "View All",
                            onActionClick = onViewAllTransactions
                        )
                    }

                    item {
                        if (state.recentTransactions.isEmpty()) {
                            BentoCard(modifier = Modifier.fillMaxWidth()) {
                                EmptyStateView(
                                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                    title = "No transactions yet",
                                    subtitle = "Tap Expense or Income above to record your first entry."
                                )
                            }
                        } else {
                            BentoCard(
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                state.recentTransactions.forEachIndexed { index, item ->
                                    TransactionRow(
                                        item = item,
                                        currencyCode = currency,
                                        inGroup = true,
                                        onClick = { onTransactionClick(item.transaction.id) }
                                    )
                                    if (index < state.recentTransactions.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = hairlineDividerColor(),
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = cardContainerColor(),
        border = BorderStroke(0.75.dp, cardBorderColor()),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun QuickActionsBentoRow(
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onEditWeek: () -> Unit
) {
    val extra = LocalExtraColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BentoActionTile(
            icon = Icons.Rounded.Add,
            label = "Expense",
            tint = extra.danger,
            onClick = onAddExpense,
            modifier = Modifier.weight(1.1f)
        )
        BentoActionTile(
            icon = Icons.Rounded.Payments,
            label = "Income",
            tint = extra.success,
            onClick = onAddIncome,
            modifier = Modifier.weight(1.1f)
        )
        BentoActionTile(
            icon = Icons.Rounded.EditCalendar,
            label = "Cycle",
            tint = MaterialTheme.colorScheme.secondary,
            onClick = onEditWeek,
            modifier = Modifier.weight(0.85f)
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
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                text = "Change Weekly Savings",
                style = MaterialTheme.typography.titleLarge
            )
        },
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
                if (totalIncomeMinor > 0L) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 20, 30).forEach { pct ->
                            SuggestionChip(
                                onClick = {
                                    val targetMinor = (totalIncomeMinor * pct) / 100L
                                    savingsText = if (targetMinor == 0L) "0" else CurrencyFormatter.minorToEditableString(targetMinor)
                                    if (serverError != null) onClearServerError()
                                },
                                label = { Text("$pct%") }
                            )
                        }
                    }
                }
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
