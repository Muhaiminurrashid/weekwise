package com.weekwise.app.presentation.insights

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.components.HealthBadge
import com.weekwise.app.presentation.components.WeeklySpendingBarChart
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardContainerColor
import com.weekwise.app.presentation.theme.screenContainerColor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsDashboardScreen(
    onOpenWeeklyReport: (Long?) -> Unit,
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    val snapshot = state.snapshot
    val metrics = snapshot.metrics

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = containerColor
                ),
                title = { Text("Smart Insights", fontWeight = FontWeight.Bold) },
                actions = {
                    if (metrics != null) {
                        IconButton(onClick = { onOpenWeeklyReport(metrics.cycle.id) }) {
                            Icon(Icons.Rounded.Assessment, contentDescription = "Weekly Report")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (metrics == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                EmptyStateView(
                    icon = Icons.Rounded.Insights,
                    title = "No insights yet",
                    subtitle = "Start a weekly budget cycle and record expenses to unlock smart insights."
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                        border = BorderStroke(0.5.dp, extra.cardBorder),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Budget Health", style = MaterialTheme.typography.titleMedium)
                                HealthBadge(health = metrics.budgetHealth)
                            }
                            Text(
                                text = metrics.healthAdvice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(
                            label = "Avg Daily Spend",
                            value = CurrencyFormatter.format(metrics.averageDailySpendingMinor, state.currencyCode),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Projected Spend",
                            value = CurrencyFormatter.format(metrics.projectedWeeklySpendingMinor, state.currencyCode),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(
                            label = "Savings Rate",
                            value = "${metrics.savingsRatePercentage.roundToInt()}%",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Highest Day",
                            value = snapshot.highestSpendingDay?.let {
                                "${it.dayLabel}: ${CurrencyFormatter.format(it.amountMinor, state.currencyCode)}"
                            } ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (snapshot.expenseDeltaPercentage != null) {
                    item {
                        val delta = snapshot.expenseDeltaPercentage
                        val sign = if (delta >= 0) "+" else ""
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                            border = BorderStroke(0.5.dp, extra.cardBorder),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "vs. Previous Week Spending",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "$sign${delta.roundToInt()}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (delta > 0) extra.danger else extra.success
                                )
                            }
                        }
                    }
                }

                item {
                    WeeklySpendingBarChart(
                        dailySpending = snapshot.dailySpending,
                        currencyCode = state.currencyCode
                    )
                }

                if (snapshot.categoryBreakdowns.isNotEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                            border = BorderStroke(0.5.dp, extra.cardBorder),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Spending by Category", style = MaterialTheme.typography.titleMedium)
                                snapshot.categoryBreakdowns.forEach { cat ->
                                    val color = CategoryIconMapper.colorFor(
                                        cat.category.colorHex,
                                        MaterialTheme.colorScheme.primary
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${cat.category.name} (${cat.transactionCount})",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "${CurrencyFormatter.format(cat.totalAmountMinor, state.currencyCode)} (${cat.percentage.roundToInt()}%)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (cat.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                            color = color,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(50))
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
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val extra = LocalExtraColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
        border = BorderStroke(0.5.dp, extra.cardBorder),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
