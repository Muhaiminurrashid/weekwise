package com.weekwise.app.presentation.insights

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoProgressBar
import com.weekwise.app.presentation.components.BentoRow
import com.weekwise.app.presentation.components.BentoStatTile
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.EmptyStateView
import com.weekwise.app.presentation.components.HealthBadge
import com.weekwise.app.presentation.components.SquircleIconBadge
import com.weekwise.app.presentation.components.WeeklySpendingBarChart
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.bentoTintedSurfaceColor
import com.weekwise.app.presentation.theme.cardBorderColor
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
                title = {
                    Text(
                        text = "Insights",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    if (metrics != null) {
                        Surface(
                            onClick = { onOpenWeeklyReport(metrics.cycle.id) },
                            shape = RoundedCornerShape(50),
                            color = cardContainerColor(),
                            border = BorderStroke(0.75.dp, cardBorderColor()),
                            modifier = Modifier.padding(end = 14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Assessment,
                                    contentDescription = "Weekly Report",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Report",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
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
                    .padding(16.dp)
            ) {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Insights,
                        title = "No insights yet",
                        subtitle = "Start a weekly budget cycle and record expenses to unlock smart insights."
                    )
                }
            }
        } else {
            val currency = state.currencyCode
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Bento Row 1: Editorial Budget Health Card
                item {
                    BentoCard(
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BentoEyebrow(
                                    text = "Budget Health · Day ${metrics.elapsedDays} of ${metrics.totalDays}"
                                )
                                HealthBadge(health = metrics.budgetHealth)
                            }
                            Text(
                                text = metrics.healthAdvice,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val timeFraction = if (metrics.totalDays > 0) {
                                metrics.elapsedDays.toFloat() / metrics.totalDays.toFloat()
                            } else 1f
                            BentoProgressBar(
                                progress = timeFraction,
                                color = MaterialTheme.colorScheme.primary,
                                height = 5.dp
                            )
                        }
                    }
                }

                // Bento Row 2: Asymmetric Projected Spend (1.22f) + Savings Rate (0.78f)
                item {
                    BentoRow(spacing = 10.dp) {
                        BentoStatTile(
                            eyebrow = "Projected Spend",
                            value = CurrencyFormatter.format(
                                metrics.projectedWeeklySpendingMinor,
                                currency
                            ),
                            sublabel = "Avg ${
                                CurrencyFormatter.format(metrics.averageDailySpendingMinor, currency)
                            }/day",
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1.22f)
                        )
                        BentoCard(
                            containerColor = bentoTintedSurfaceColor(
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.52f)
                            ),
                            borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier
                                .weight(0.78f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                BentoEyebrow(
                                    text = "Saved",
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${metrics.savingsRatePercentage.roundToInt()}%",
                                        style = MaterialTheme.typography.displaySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Savings rate",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Bento Row 3: Peak Day + Week-over-Week Delta (or Today's Allowance)
                item {
                    BentoRow(spacing = 10.dp) {
                        val peak = snapshot.highestSpendingDay
                        BentoStatTile(
                            eyebrow = "Highest Day",
                            value = peak?.let {
                                CurrencyFormatter.format(it.amountMinor, currency)
                            } ?: "—",
                            sublabel = peak?.dayLabel ?: "No spend yet",
                            accentColor = extra.warning,
                            modifier = Modifier.weight(1f)
                        )

                        val delta = snapshot.expenseDeltaPercentage
                        if (delta != null) {
                            val sign = if (delta >= 0) "+" else ""
                            BentoStatTile(
                                eyebrow = "vs. Last Week",
                                value = "$sign${delta.roundToInt()}%",
                                sublabel = if (delta > 0) "Higher spending" else "Lower spending",
                                accentColor = if (delta > 0) extra.danger else extra.success,
                                valueColor = if (delta > 0) extra.danger else extra.success,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            BentoStatTile(
                                eyebrow = "Today Left",
                                value = CurrencyFormatter.format(
                                    metrics.todaySuggestedSpendingMinor,
                                    currency
                                ),
                                sublabel = "${metrics.remainingDays}d left in cycle",
                                accentColor = extra.success,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Bento Row 4: Weekly Spending Bar Chart
                item {
                    WeeklySpendingBarChart(
                        dailySpending = snapshot.dailySpending,
                        currencyCode = currency
                    )
                }

                // Bento Row 5: Category Breakdown
                if (snapshot.categoryBreakdowns.isNotEmpty()) {
                    item {
                        BentoCard(
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    BentoEyebrow(text = "Distribution")
                                    Text(
                                        text = "Spending by Category",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                snapshot.categoryBreakdowns.forEach { cat ->
                                    val color = CategoryIconMapper.colorFor(
                                        cat.category.colorHex,
                                        MaterialTheme.colorScheme.primary
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SquircleIconBadge(
                                                icon = CategoryIconMapper.iconFor(cat.category.iconKey),
                                                tint = color,
                                                size = 32.dp,
                                                iconSize = 16.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cat.category.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${cat.transactionCount} ${if (cat.transactionCount == 1) "entry" else "entries"} · ${cat.percentage.roundToInt()}%",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = CurrencyFormatter.format(
                                                    cat.totalAmountMinor,
                                                    currency
                                                ),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        BentoProgressBar(
                                            progress = (cat.percentage / 100.0).toFloat(),
                                            color = color,
                                            height = 5.dp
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
