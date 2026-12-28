package com.weekwise.app.presentation.savings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.SavingsAccountSummary
import com.weekwise.app.data.entity.SavingsTransactionEntity
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.AnimatedCurrencyText
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoProgressBar
import com.weekwise.app.presentation.components.BentoRow
import com.weekwise.app.presentation.components.BentoSectionHeader
import com.weekwise.app.presentation.components.BentoStatTile
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.components.SquircleIconBadge
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.LocalHasCustomBackground
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.cardContainerColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsDashboardScreen(
    onGoalClick: (Long) -> Unit,
    onAddSavingsTransaction: (Long, Boolean) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    viewModel: SavingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    val hasCustomBg = LocalHasCustomBackground.current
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
                title = {
                    Text(
                        text = "Savings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewGoalDialog = true },
                shape = MaterialTheme.shapes.medium,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 1.dp,
                    pressedElevation = 2.dp
                ),
                modifier = Modifier.size(46.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New Savings Goal")
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Bento Block 1: Matte Total Savings Hero Card
            item {
                BentoCard(
                    containerColor = extra.heroStart.copy(alpha = if (hasCustomBg) 0.90f else 1f),
                    contentColor = Color.White,
                    borderColor = Color.White.copy(alpha = if (hasCustomBg) 0.22f else 0.10f),
                    shape = MaterialTheme.shapes.large,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BentoEyebrow(
                                text = "Total Accumulated Savings",
                                color = Color.White.copy(alpha = 0.70f)
                            )
                            SquircleIconBadge(
                                icon = Icons.Rounded.Savings,
                                tint = Color.White,
                                containerColor = Color.White.copy(alpha = 0.14f),
                                size = 28.dp,
                                iconSize = 15.dp
                            )
                        }
                        AnimatedCurrencyText(
                            amountMinor = state.totalSavingsMinor,
                            currencyCode = state.currencyCode,
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${state.accounts.size} active savings ${if (state.accounts.size == 1) "goal" else "goals"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            // Bento Block 2: Asymmetric Allocation & Rollover Row
            item {
                BentoRow(spacing = 8.dp) {
                    BentoStatTile(
                        eyebrow = "This Week",
                        value = CurrencyFormatter.format(
                            state.currentWeekAllocationMinor,
                            state.currencyCode
                        ),
                        sublabel = "Cycle allocation",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1.05f)
                    )
                    BentoStatTile(
                        eyebrow = "Extra & Rollover",
                        value = CurrencyFormatter.format(
                            state.extraSavingsMinor,
                            state.currencyCode
                        ),
                        sublabel = "Deposits & sweeps",
                        accentColor = extra.success,
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }

            // Bento Block 3: Savings Goals
            item {
                Spacer(modifier = Modifier.height(2.dp))
                BentoSectionHeader(
                    title = "Savings Goals",
                    actionLabel = "New Goal",
                    actionIcon = Icons.Rounded.Add,
                    onActionClick = { showNewGoalDialog = true }
                )
            }

            if (state.accounts.isEmpty()) {
                item {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStateView(
                            icon = Icons.Rounded.Savings,
                            title = "No savings goals yet",
                            subtitle = "Create a goal like Emergency Fund or New Laptop."
                        )
                    }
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

            // Bento Block 4: Unified Recent Savings History
            if (state.recentTransactions.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(2.dp))
                    BentoSectionHeader(title = "Recent History")
                }
                item {
                    val itemsToShow = state.recentTransactions.take(8)
                    BentoCard(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsToShow.forEachIndexed { idx, tx ->
                            SavingsTransactionRow(
                                tx = tx,
                                currencyCode = state.currencyCode,
                                inGroup = true
                            )
                            if (idx < itemsToShow.lastIndex) {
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

@Composable
private fun SavingsGoalCard(
    goal: SavingsAccountSummary,
    currencyCode: String,
    onClick: () -> Unit,
    onDeposit: () -> Unit
) {
    val progress = if (goal.targetAmountMinor <= 0L) 0f
    else (goal.currentBalanceMinor.toFloat() / goal.targetAmountMinor.toFloat()).coerceIn(0f, 1f)
    val pct = (progress * 100f).roundToInt()

    BentoCard(
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    SquircleIconBadge(
                        icon = CategoryIconMapper.iconFor(goal.iconKey),
                        tint = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        size = 36.dp,
                        iconSize = 17.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = goal.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${CurrencyFormatter.format(goal.currentBalanceMinor, currencyCode)} of ${
                                CurrencyFormatter.format(goal.targetAmountMinor, currencyCode)
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = onDeposit,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            BentoProgressBar(
                progress = progress,
                color = MaterialTheme.colorScheme.secondary,
                height = 7.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$pct% of goal reached",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                val remaining = (goal.targetAmountMinor - goal.currentBalanceMinor).coerceAtLeast(0L)
                if (remaining > 0L) {
                    Text(
                        text = "${CurrencyFormatter.format(remaining, currencyCode)} to go",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SavingsTransactionRow(
    tx: SavingsTransactionEntity,
    currencyCode: String,
    onDelete: (() -> Unit)? = null,
    inGroup: Boolean = false
) {
    val extra = LocalExtraColors.current
    val isWithdrawal = tx.type == SavingsTransactionType.WITHDRAWAL

    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description.ifBlank { tx.type.name.lowercase().replaceFirstChar { it.uppercase() } },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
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
                Spacer(modifier = Modifier.width(6.dp))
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

    if (inGroup) {
        content()
    } else {
        Surface(
            color = cardContainerColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(0.75.dp, cardBorderColor()),
            modifier = Modifier.fillMaxWidth()
        ) {
            content()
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
    var attemptedSubmit by remember { mutableStateOf(false) }
    val nameError = if (attemptedSubmit && name.isBlank()) "Enter a goal name" else null
    val parsedTarget = CurrencyFormatter.parseToMinorUnits(target)
    val targetError = if (attemptedSubmit && (parsedTarget == null || parsedTarget <= 0L)) {
        "Enter a target amount greater than zero"
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                text = "New Savings Goal",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Goal Name (e.g. New Laptop)") },
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = cardBorderColor()
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                AmountInputField(
                    value = target,
                    onValueChange = { target = it },
                    label = "Target Amount",
                    currencySymbol = currencySymbol,
                    isError = targetError != null,
                    supportingText = targetError
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                attemptedSubmit = true
                val validTarget = CurrencyFormatter.parseToMinorUnits(target)
                if (name.isNotBlank() && validTarget != null && validTarget > 0L) {
                    onCreate(name, target)
                }
            }) {
                Text("Create", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
