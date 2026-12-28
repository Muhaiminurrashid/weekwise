package com.weekwise.app.presentation.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoRow
import com.weekwise.app.presentation.components.BentoStatTile
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.components.TransactionRow
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.cardContainerColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryScreen(
    onTransactionClick: (Long) -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.historyUiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    val filteredExpenseMinor = state.filteredExpenseMinor
    val filteredIncomeMinor = state.filteredIncomeMinor
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var fabExpanded by remember { mutableStateOf(false) }
    val fabRotation by animateFloatAsState(
        targetValue = if (fabExpanded) 45f else 0f,
        animationSpec = tween(200),
        label = "fabRotate"
    )

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = containerColor
                ),
                title = {
                    Text(
                        text = "Transactions",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = fabExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp
                            ) {
                                Text(
                                    text = "Income",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            SmallFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    onAddIncome()
                                },
                                containerColor = extra.successContainer,
                                contentColor = extra.success
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Add Income")
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp
                            ) {
                                Text(
                                    text = "Expense",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            SmallFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    onAddExpense()
                                },
                                containerColor = extra.dangerContainer,
                                contentColor = extra.danger
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Add Expense")
                            }
                        }
                    }
                }
                FloatingActionButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        fabExpanded = !fabExpanded
                    },
                    shape = MaterialTheme.shapes.medium,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 1.dp,
                        pressedElevation = 2.dp
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (fabExpanded) "Close actions" else "Add transaction",
                        modifier = Modifier.graphicsLayer { rotationZ = fabRotation }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = state.filter.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = {
                    Text(
                        text = "Search transactions or categories...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = cardContainerColor(),
                    unfocusedContainerColor = cardContainerColor(),
                    unfocusedBorderColor = cardBorderColor(),
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = state.filter.typeFilter == null,
                        onClick = { viewModel.updateTypeFilter(null) },
                        label = { Text("All") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter.typeFilter == TransactionType.EXPENSE,
                        onClick = {
                            viewModel.updateTypeFilter(
                                if (state.filter.typeFilter == TransactionType.EXPENSE) null
                                else TransactionType.EXPENSE
                            )
                        },
                        label = { Text("Expenses") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.filter.typeFilter == TransactionType.INCOME,
                        onClick = {
                            viewModel.updateTypeFilter(
                                if (state.filter.typeFilter == TransactionType.INCOME) null
                                else TransactionType.INCOME
                            )
                        },
                        label = { Text("Income") }
                    )
                }
                item(key = "filter_sort") {
                    FilterChip(
                        selected = state.filter.sortOrder != TransactionSortOrder.NEWEST,
                        onClick = {
                            val next = if (state.filter.sortOrder == TransactionSortOrder.NEWEST) {
                                TransactionSortOrder.HIGHEST_AMOUNT
                            } else {
                                TransactionSortOrder.NEWEST
                            }
                            viewModel.updateSortOrder(next)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(state.filter.sortOrder.label) }
                    )
                }
                item(key = "filter_date_7d") {
                    val today = DateUtils.todayEpochDay()
                    val is7d = state.filter.startDateEpochDay == today - 6L
                    FilterChip(
                        selected = is7d,
                        onClick = {
                            if (is7d) viewModel.updateDateRange(null, null)
                            else viewModel.updateDateRange(today - 6L, today)
                        },
                        label = { Text("Last 7d") }
                    )
                }
                item(key = "filter_date_30d") {
                    val today = DateUtils.todayEpochDay()
                    val is30d = state.filter.startDateEpochDay == today - 29L
                    FilterChip(
                        selected = is30d,
                        onClick = {
                            if (is30d) viewModel.updateDateRange(null, null)
                            else viewModel.updateDateRange(today - 29L, today)
                        },
                        label = { Text("Last 30d") }
                    )
                }
                items(state.categories, key = { it.id }) { category ->
                    FilterChip(
                        selected = state.filter.categoryIdFilter == category.id,
                        onClick = {
                            viewModel.updateCategoryFilter(
                                if (state.filter.categoryIdFilter == category.id) null else category.id
                            )
                        },
                        label = { Text(category.name) }
                    )
                }
            }

            val hasActiveFilters = state.filter.searchQuery.isNotBlank() ||
                state.filter.typeFilter != null ||
                state.filter.categoryIdFilter != null ||
                state.filter.startDateEpochDay != null ||
                state.filter.sortOrder != TransactionSortOrder.NEWEST

            if (state.groupedByDate.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    BentoCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStateView(
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            title = "No matching transactions",
                            subtitle = if (hasActiveFilters) {
                                "Adjust your search or filters to see transactions."
                            } else {
                                "Tap + to record your first expense."
                            },
                            action = if (hasActiveFilters) {
                                {
                                    TextButton(onClick = viewModel::clearFilters) {
                                        Text("Clear Filters")
                                    }
                                }
                            } else null
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Compact Bento Summary Strip
                    item(key = "summary_strip") {
                        BentoRow(spacing = 8.dp) {
                            BentoStatTile(
                                eyebrow = "Total Outflow",
                                value = CurrencyFormatter.format(filteredExpenseMinor, state.currencyCode),
                                accentColor = extra.danger,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatTile(
                                eyebrow = "Total Inflow",
                                value = CurrencyFormatter.format(filteredIncomeMinor, state.currencyCode),
                                accentColor = extra.success,
                                valueColor = if (filteredIncomeMinor > 0L) extra.success else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    state.groupedByDate.forEach { (epochDay, dayTransactions) ->
                        item(key = "header_$epochDay") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BentoEyebrow(text = DateUtils.formatRelativeDate(epochDay))
                                Text(
                                    text = "${dayTransactions.size} ${if (dayTransactions.size == 1) "item" else "items"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(
                            items = dayTransactions,
                            key = { "tx_${it.transaction.id}" }
                        ) { item ->
                            if (item.transaction.type == TransactionType.EXPENSE) {
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        if (value == SwipeToDismissBoxValue.EndToStart) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.deleteExpenseWithUndo(
                                                transactionId = item.transaction.id,
                                                onDeleted = { deletedTx ->
                                                    scope.launch {
                                                        val res = snackbarHostState.showSnackbar(
                                                            message = "Deleted \"${deletedTx.title}\"",
                                                            actionLabel = "Undo",
                                                            duration = SnackbarDuration.Short
                                                        )
                                                        if (res == SnackbarResult.ActionPerformed) {
                                                            viewModel.restoreDeletedExpense(deletedTx)
                                                        }
                                                    }
                                                },
                                                onError = { err ->
                                                    scope.launch { snackbarHostState.showSnackbar(err) }
                                                }
                                            )
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = false,
                                    modifier = Modifier.animateItem(),
                                    backgroundContent = {
                                        Box(
                                            contentAlignment = Alignment.CenterEnd,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(MaterialTheme.shapes.large)
                                                .background(extra.dangerContainer)
                                                .padding(horizontal = 20.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Delete",
                                                tint = extra.danger
                                            )
                                        }
                                    }
                                ) {
                                    TransactionRow(
                                        item = item,
                                        currencyCode = state.currencyCode,
                                        inGroup = false,
                                        onClick = { onTransactionClick(item.transaction.id) }
                                    )
                                }
                            } else {
                                TransactionRow(
                                    item = item,
                                    currencyCode = state.currencyCode,
                                    inGroup = false,
                                    onClick = { onTransactionClick(item.transaction.id) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }

                    item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }
    }
}
