package com.weekwise.app.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.components.TransactionRow
import com.weekwise.app.presentation.theme.screenContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryScreen(
    onTransactionClick: (Long) -> Unit,
    onAddExpense: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.historyUiState.collectAsStateWithLifecycle()

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = containerColor
                ),
                title = { Text("Transactions", fontWeight = FontWeight.Bold) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddExpense,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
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
                placeholder = { Text("Search transactions or categories...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    modifier = Modifier.fillMaxSize()
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.ReceiptLong,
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
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    state.groupedByDate.forEach { (epochDay, dayTransactions) ->
                        item(key = "header_$epochDay") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = DateUtils.formatRelativeDate(epochDay),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${dayTransactions.size} ${if (dayTransactions.size == 1) "item" else "items"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(
                            items = dayTransactions,
                            key = { it.transaction.id }
                        ) { item ->
                            TransactionRow(
                                item = item,
                                currencyCode = state.currencyCode,
                                onClick = { onTransactionClick(item.transaction.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
