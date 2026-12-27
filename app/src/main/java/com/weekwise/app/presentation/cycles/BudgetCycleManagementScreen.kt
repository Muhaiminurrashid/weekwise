package com.weekwise.app.presentation.cycles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetCycleManagementScreen(
    onBack: () -> Unit,
    onCycleClick: (Long) -> Unit,
    onStartNewCycle: (Long?) -> Unit,
    viewModel: CyclesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isEditing by viewModel.isEditingCycle.collectAsStateWithLifecycle()
    val editError by viewModel.editCycleError.collectAsStateWithLifecycle()
    val deleteError by viewModel.deleteCycleError.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current

    var editingCycle by remember { mutableStateOf<BudgetCycleEntity?>(null) }
    var deletingCycle by remember { mutableStateOf<BudgetCycleEntity?>(null) }

    editingCycle?.let { cycle ->
        EditBudgetCycleDialog(
            cycle = cycle,
            currencyCode = state.currencyCode,
            isSaving = isEditing,
            serverError = editError,
            onClearServerError = viewModel::clearEditCycleError,
            onDismiss = {
                viewModel.clearEditCycleError()
                editingCycle = null
            },
            onSave = { start, end, income, savings, carry, status ->
                viewModel.updateCycleDetails(
                    cycleId = cycle.id,
                    startDateEpochDay = start,
                    endDateEpochDay = end,
                    totalIncomeMinor = income,
                    savingsAllocationMinor = savings,
                    carryForwardMinor = carry,
                    status = status,
                    onSuccess = { editingCycle = null }
                )
            }
        )
    }

    deletingCycle?.let { cycle ->
        ConfirmDialog(
            title = "Delete Budget Cycle",
            message = "Delete ${DateUtils.formatDateRange(cycle.startDateEpochDay, cycle.endDateEpochDay)} and all income/expense transactions inside it? Your savings history and balances will be preserved. This cannot be undone.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteCycle(cycle.id)
                deletingCycle = null
            },
            onDismiss = { deletingCycle = null }
        )
    }

    if (deleteError != null) {
        ConfirmDialog(
            title = "Cannot Delete Cycle",
            message = deleteError!!,
            confirmText = "OK",
            dismissText = "",
            onConfirm = { viewModel.clearDeleteCycleError() },
            onDismiss = { viewModel.clearDeleteCycleError() }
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
                        text = "Budget Cycles",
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
        },
        floatingActionButton = {
            val activeId = state.cycles.firstOrNull { it.cycle.status == CycleStatus.ACTIVE }?.cycle?.id
            FloatingActionButton(
                onClick = { onStartNewCycle(activeId) },
                shape = MaterialTheme.shapes.medium,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 1.dp,
                    pressedElevation = 2.dp
                ),
                modifier = Modifier.size(46.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New Cycle")
            }
        }
    ) { padding ->
        if (state.cycles.isEmpty()) {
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
                        title = "No Budget Cycles",
                        subtitle = "Create a budget cycle to start tracking your spending and savings.",
                        action = {
                            Button(
                                onClick = { onStartNewCycle(null) },
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text("Start New Cycle")
                            }
                        }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(state.cycles, key = { it.cycle.id }) { item ->
                    val isActive = item.cycle.status == CycleStatus.ACTIVE
                    BentoCard(
                        onClick = { onCycleClick(item.cycle.id) },
                        borderColor = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else cardBorderColor(),
                        borderWidth = if (isActive) 1.25.dp else 0.75.dp,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        color = if (isActive) extra.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(
                                            0.5.dp,
                                            (if (isActive) extra.success else MaterialTheme.colorScheme.outline).copy(alpha = 0.25f)
                                        )
                                    ) {
                                        Text(
                                            text = if (isActive) "ACTIVE CYCLE" else "COMPLETED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) extra.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = DateUtils.formatDateRange(
                                            item.cycle.startDateEpochDay,
                                            item.cycle.endDateEpochDay
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { editingCycle = item.cycle },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit cycle",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (!isActive) {
                                        IconButton(
                                            onClick = { deletingCycle = item.cycle },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Delete cycle",
                                                tint = extra.danger,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                CycleMiniMetric(
                                    label = "INCOME",
                                    value = CurrencyFormatter.format(item.cycle.totalIncomeMinor, state.currencyCode)
                                )
                                CycleMiniMetric(
                                    label = "SPENT",
                                    value = CurrencyFormatter.format(item.totalExpensesMinor, state.currencyCode),
                                    alignment = Alignment.CenterHorizontally
                                )
                                CycleMiniMetric(
                                    label = "LEFT",
                                    value = CurrencyFormatter.format(item.remainingMinor, state.currencyCode),
                                    bold = true,
                                    alignment = Alignment.End
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleMiniMetric(
    label: String,
    value: String,
    bold: Boolean = false,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
