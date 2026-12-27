package com.weekwise.app.presentation.transactions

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.historyUiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current

    val (filteredExpenseMinor, filteredIncomeMinor) = remember(state.groupedByDate) {
        var exp = 0L
        var inc = 0L
        state.groupedByDate.values.forEach { list ->
            list.forEach { item ->
                if (item.transaction.type == TransactionType.EXPENSE) {
                    exp += item.transaction.amountMinor
                } else {
                    inc += item.transaction.amountMinor
                }
            }
        }
        exp to inc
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
                        text = "Transactions",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddExpense,
                shape = MaterialTheme.shapes.medium,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 1.dp,
                    pressedElevation = 2.dp
                ),
                modifier = Modifier.size(46.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Expense")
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
                state.filter.categoryIdFilter != null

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
                        item(key = "group_$epochDay") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

                                BentoCard(
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    dayTransactions.forEachIndexed { idx, item ->
                                        TransactionRow(
                                            item = item,
                                            currencyCode = state.currencyCode,
                                            inGroup = true,
                                            onClick = { onTransactionClick(item.transaction.id) }
                                        )
                                        if (idx < dayTransactions.lastIndex) {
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

                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }
    }
}
