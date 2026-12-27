package com.weekwise.app.presentation.savings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.SavingsAccountSummary
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.LocalHasCustomBackground
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.cardContainerColor
import com.weekwise.app.presentation.theme.weekWiseCardColors
import com.weekwise.app.presentation.theme.screenContainerColor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsDashboardScreen(
    onGoalClick: (Long) -> Unit,
    onAddSavingsTransaction: (Long, Boolean) -> Unit,
    viewModel: SavingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    var showNewGoalDialog by remember { mutableStateOf(false) }

    if (showNewGoalDialog) {
        NewSavingsGoalDialog(
            currencySymbol = CurrencyFormatter.symbolFor(state.currencyCode),
            onDismiss = { showNewGoalDialog = false },
            onCreate = { name, target ->
                viewModel.createGoal(name, target, "savings") {
                    showNewGoalDialog = false
                }
            }
        )
    }

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = containerColor
                ),
                title = { Text("Savings", fontWeight = FontWeight.Bold) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewGoalDialog = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New Savings Goal")
            }
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                val hasCustomBg = LocalHasCustomBackground.current
                val heroAlpha = if (hasCustomBg) 0.92f else 1f
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = if (hasCustomBg) 0.24f else 0.12f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (hasCustomBg) 0.dp else 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        extra.heroStart.copy(alpha = heroAlpha),
                                        extra.heroEnd.copy(alpha = heroAlpha)
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Total Accumulated Savings",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = CurrencyFormatter.format(state.totalSavingsMinor, state.currencyCode),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "This Week's Allocation",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                    Text(
                                        text = CurrencyFormatter.format(
                                            state.currentWeekAllocationMinor,
                                            state.currencyCode
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Extra & Rollover",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                    Text(
                                        text = CurrencyFormatter.format(
                                            state.extraSavingsMinor,
                                            state.currencyCode
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Savings Goals", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showNewGoalDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Goal")
                    }
                }
            }

            if (state.accounts.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.Savings,
                        title = "No savings goals yet",
                        subtitle = "Create a goal like Emergency Fund or New Laptop."
                    )
                }
            } else {
                items(state.accounts, key = { it.id }) { goal ->
                    SavingsGoalCard(
                        goal = goal,
                        currencyCode = state.currencyCode,
                        onClick = { onGoalClick(goal.id) },
                        onDeposit = { onAddSavingsTransaction(goal.id, false) }
                    )
                }
            }

            if (state.recentTransactions.isNotEmpty()) {
                item {
                    Text("Recent Savings History", style = MaterialTheme.typography.titleMedium)
                }
                items(state.recentTransactions.take(8), key = { it.id }) { tx ->
                    SavingsTransactionRow(tx = tx, currencyCode = state.currencyCode)
                }
            }
        }
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsAccountSummary,
    currencyCode: String,
    onClick: () -> Unit,
    onDeposit: () -> Unit
) {
    val extra = LocalExtraColors.current
    val progress = if (goal.targetAmountMinor <= 0L) 0f
    else (goal.currentBalanceMinor.toFloat() / goal.targetAmountMinor.toFloat()).coerceIn(0f, 1f)
    val pct = (progress * 100f).roundToInt()

    Card(
        onClick = onClick,
        colors = weekWiseCardColors(),
        border = BorderStroke(0.75.dp, cardBorderColor()),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = CategoryIconMapper.iconFor(goal.iconKey),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(text = goal.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${CurrencyFormatter.format(goal.currentBalanceMinor, currencyCode)} of ${
                                CurrencyFormatter.format(goal.targetAmountMinor, currencyCode)
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onDeposit) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )

            Text(
                text = "$pct% of goal reached",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
fun SavingsTransactionRow(
    tx: SavingsTransactionEntity,
    currencyCode: String,
    onDelete: (() -> Unit)? = null
) {
    val extra = LocalExtraColors.current
    val isWithdrawal = tx.type == SavingsTransactionType.WITHDRAWAL
    Surface(
        color = cardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(0.75.dp, cardBorderColor()),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description.ifBlank { tx.type.name.lowercase().replaceFirstChar { it.uppercase() } },
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = DateUtils.formatRelativeDate(tx.dateEpochDay),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (isWithdrawal) {
                    "-${CurrencyFormatter.format(tx.amountMinor, currencyCode)}"
                } else {
                    CurrencyFormatter.format(tx.amountMinor, currencyCode, showPlusSign = true)
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isWithdrawal) extra.danger else extra.success
            )
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete transaction",
                        tint = extra.danger,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NewSavingsGoalDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Savings Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Goal Name (e.g. New Laptop)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AmountInputField(
                    value = target,
                    onValueChange = { target = it },
                    label = "Target Amount",
                    currencySymbol = currencySymbol
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name, target) }) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
