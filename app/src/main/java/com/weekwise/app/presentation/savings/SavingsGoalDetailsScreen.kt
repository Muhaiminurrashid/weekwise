package com.weekwise.app.presentation.savings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.presentation.components.AnimatedCircularProgressRing
import com.weekwise.app.presentation.components.AnimatedCurrencyText
import com.weekwise.app.presentation.components.GoalCelebrationOverlay
import kotlinx.coroutines.flow.map
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoProgressBar
import com.weekwise.app.presentation.components.BentoSectionHeader
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalDetailsScreen(
    accountId: Long,
    onBack: () -> Unit,
    onAddTransaction: (Long, Boolean) -> Unit,
    viewModel: SavingsViewModel = hiltViewModel()
) {
    val goalStateFlow = remember(accountId) {
        viewModel.observeGoal(accountId).map { loadedGoal -> false to loadedGoal }
    }
    val goalTransactionsFlow = remember(accountId) {
        viewModel.observeGoalTransactions(accountId)
    }
    val goalState by goalStateFlow.collectAsStateWithLifecycle(initialValue = true to null)
    val isLoading = goalState.first
    val currentGoal = goalState.second
    val transactions by goalTransactionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteGoalDialog by remember { mutableStateOf(false) }
    var deletingTx by remember { mutableStateOf<SavingsTransactionEntity?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    if (showDeleteGoalDialog) {
        ConfirmDialog(
            title = "Delete Savings Goal",
            message = "Delete \"${currentGoal?.name ?: "this goal"}\" and all of its savings history?",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteGoalDialog = false
                viewModel.deleteGoal(
                    accountId = accountId,
                    onDone = onBack,
                    onError = { actionError = it }
                )
            },
            onDismiss = { showDeleteGoalDialog = false }
        )
    }

    deletingTx?.let { tx ->
        ConfirmDialog(
            title = "Delete Savings Entry",
            message = "Remove this ${CurrencyFormatter.format(tx.amountMinor, uiState.currencyCode)} savings transaction?",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteSavingsTransaction(
                    transactionId = tx.id,
                    onError = { actionError = it }
                )
                deletingTx = null
            },
            onDismiss = { deletingTx = null }
        )
    }

    if (actionError != null) {
        ConfirmDialog(
            title = "Action Not Allowed",
            message = actionError!!,
            confirmText = "OK",
            dismissText = "",
            onConfirm = { actionError = null },
            onDismiss = { actionError = null }
        )
    }

    if (showEditDialog && currentGoal != null) {
        var name by remember { mutableStateOf(currentGoal.name) }
        var target by remember { mutableStateOf(CurrencyFormatter.minorToEditableString(currentGoal.targetAmountMinor)) }
        var editError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = {
                Text(
                    text = "Edit Savings Goal",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            editError = null
                        },
                        label = { Text("Goal Name") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = cardBorderColor()
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    AmountInputField(
                        value = target,
                        onValueChange = {
                            target = it
                            editError = null
                        },
                        label = "Target Amount",
                        currencySymbol = CurrencyFormatter.symbolFor(uiState.currencyCode)
                    )
                    if (editError != null) {
                        Text(
                            text = editError!!,
                            color = extra.danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateGoalTarget(
                        account = currentGoal,
                        newName = name,
                        newTargetText = target,
                        onSuccess = { showEditDialog = false },
                        onError = { editError = it }
                    )
                }) { Text("Save", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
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
                        text = currentGoal?.name ?: "Savings Goal",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (currentGoal != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Goal")
                        }
                        IconButton(onClick = { showDeleteGoalDialog = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Goal", tint = extra.danger)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                CircularProgressIndicator()
            }
        } else if (currentGoal == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Text(
                    text = "Savings goal not found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val progress = if (currentGoal.targetAmountMinor <= 0L) 0f
            else (currentGoal.currentBalanceMinor.toFloat() / currentGoal.targetAmountMinor.toFloat()).coerceIn(0f, 1f)

            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                item(key = "goal_hero") {
                    val isGoalReached = currentGoal.targetAmountMinor > 0L &&
                        currentGoal.currentBalanceMinor >= currentGoal.targetAmountMinor
                    BentoCard(
                        shape = MaterialTheme.shapes.large,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        BentoEyebrow(
                                            text = "Current Balance",
                                            dotColor = MaterialTheme.colorScheme.secondary
                                        )
                                        AnimatedCurrencyText(
                                            amountMinor = currentGoal.currentBalanceMinor,
                                            currencyCode = uiState.currencyCode,
                                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            text = "${(progress * 100f).roundToInt()}% of ${
                                                CurrencyFormatter.format(currentGoal.targetAmountMinor, uiState.currencyCode)
                                            } target",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    AnimatedCircularProgressRing(
                                        progress = progress,
                                        color = if (isGoalReached) extra.success else MaterialTheme.colorScheme.secondary,
                                        strokeWidth = 7.dp,
                                        modifier = Modifier.size(64.dp)
                                    ) {
                                        Text(
                                            text = "${(progress * 100f).roundToInt()}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isGoalReached) extra.success else MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                BentoProgressBar(
                                    progress = progress,
                                    color = if (isGoalReached) extra.success else MaterialTheme.colorScheme.secondary,
                                    height = 8.dp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onAddTransaction(accountId, false) },
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                    ) { Text("Deposit", fontWeight = FontWeight.SemiBold) }
                                    OutlinedButton(
                                        onClick = { onAddTransaction(accountId, true) },
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                    ) { Text("Withdraw", fontWeight = FontWeight.SemiBold) }
                                }
                            }
                            GoalCelebrationOverlay(
                                trigger = isGoalReached,
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary,
                                    extra.success,
                                    extra.warning
                                ),
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                }

                item(key = "history_header") {
                    BentoSectionHeader(title = "History")
                }

                if (transactions.isEmpty()) {
                    item(key = "history_empty") {
                        BentoCard(
                            contentPadding = PaddingValues(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No transactions for this goal yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(
                        items = transactions,
                        key = { "stx_${it.id}" }
                    ) { tx ->
                        val isUserDeletable = tx.type != SavingsTransactionType.ALLOCATION &&
                            tx.type != SavingsTransactionType.ROLLOVER &&
                            tx.sourceTransactionId == null &&
                            tx.budgetCycleId == null
                        Box(modifier = Modifier.animateItem()) {
                            SavingsTransactionRow(
                                tx = tx,
                                currencyCode = uiState.currencyCode,
                                inGroup = false,
                                onDelete = if (isUserDeletable) {
                                    { deletingTx = tx }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }
}
