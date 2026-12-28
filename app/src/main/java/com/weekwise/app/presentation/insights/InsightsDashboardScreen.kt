package com.weekwise.app.presentation.insights

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.weekwise.app.presentation.components.WeekWiseMotion
import com.weekwise.app.presentation.components.rememberReducedMotion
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
    listState: LazyListState = rememberLazyListState(),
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
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Bento Row 1: Editorial Budget Health Card
                item {
                    BentoCard(
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    BentoRow(spacing = 8.dp) {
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
                            contentPadding = PaddingValues(11.dp),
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
                    BentoRow(spacing = 8.dp) {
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
                        val prevExpenses = snapshot.previousCycleExpensesMinor
                        if (delta != null) {
                            val sign = if (delta >= 0) "+" else ""
                            BentoStatTile(
                                eyebrow = "vs. Last Week",
                                value = "$sign${delta.roundToInt()}%",
                                sublabel = prevExpenses?.let {
                                    "Prev: ${CurrencyFormatter.format(it, currency)}"
                                } ?: if (delta > 0) "Higher spending" else "Lower spending",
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

                // Bento Row 3b: Lowest Day + Top Category
                if (snapshot.lowestSpendingDay != null || snapshot.topCategory != null) {
                    item(key = "insights_highlights") {
                        BentoRow(spacing = 8.dp) {
                            snapshot.lowestSpendingDay?.let { low ->
                                BentoStatTile(
                                    eyebrow = "Lowest Day",
                                    value = CurrencyFormatter.format(low.amountMinor, currency),
                                    sublabel = low.dayLabel,
                                    accentColor = extra.success,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            snapshot.topCategory?.let { top ->
                                val topColor = CategoryIconMapper.colorFor(
                                    top.category.colorHex,
                                    MaterialTheme.colorScheme.primary
                                )
                                BentoStatTile(
                                    eyebrow = "Top Category",
                                    value = top.category.name,
                                    sublabel = "${top.percentage.roundToInt()}% · ${
                                        CurrencyFormatter.format(top.totalAmountMinor, currency)
                                    }",
                                    accentColor = topColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Bento Row 4: Weekly Spending Bar Chart
                item(key = "insights_bar_chart") {
                    WeeklySpendingBarChart(
                        dailySpending = snapshot.dailySpending,
                        currencyCode = currency,
                        dailyTargetMinor = metrics.recommendedDailyBudgetMinor
                    )
                }

                // Bento Row 5: Category Breakdown + Animated Donut Chart
                if (snapshot.categoryBreakdowns.isNotEmpty()) {
                    item(key = "insights_category_breakdown") {
                        val reducedMotion = rememberReducedMotion()
                        var selectedCatId by remember(snapshot.categoryBreakdowns) {
                            mutableStateOf<Long?>(null)
                        }
                        var donutEntered by remember(snapshot.categoryBreakdowns) {
                            mutableStateOf(reducedMotion)
                        }
                        LaunchedEffect(snapshot.categoryBreakdowns, reducedMotion) {
                            donutEntered = true
                        }
                        val donutSweepProgress by animateFloatAsState(
                            targetValue = if (donutEntered) 1f else 0f,
                            animationSpec = if (reducedMotion) tween(0) else tween(
                                durationMillis = WeekWiseMotion.RING_MS,
                                easing = FastOutSlowInEasing
                            ),
                            label = "categoryDonutSweep"
                        )
                        val fallbackPrimary = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        val selectedBreakdown = remember(selectedCatId, snapshot.categoryBreakdowns) {
                            snapshot.categoryBreakdowns.firstOrNull { it.category.id == selectedCatId }
                        }

                        BentoCard(
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        BentoEyebrow(text = "Distribution")
                                        Text(
                                            text = "Spending by Category",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(64.dp)
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val strokePx = 9.dp.toPx()
                                            val inset = strokePx / 2f
                                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                            val topLeft = Offset(inset, inset)
                                            drawArc(
                                                color = trackColor,
                                                startAngle = 0f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                            )
                                            var startAngle = -90f
                                            val totalSweep = 360f * donutSweepProgress
                                            snapshot.categoryBreakdowns.forEach { cat ->
                                                val slice = (cat.percentage / 100.0).toFloat() * totalSweep
                                                if (slice > 0.5f) {
                                                    val c = CategoryIconMapper.colorFor(cat.category.colorHex, fallbackPrimary)
                                                    val isHighlighted = selectedCatId == null || selectedCatId == cat.category.id
                                                    drawArc(
                                                        color = if (isHighlighted) c else c.copy(alpha = 0.25f),
                                                        startAngle = startAngle,
                                                        sweepAngle = (slice - 1.5f).coerceAtLeast(0.5f),
                                                        useCenter = false,
                                                        topLeft = topLeft,
                                                        size = arcSize,
                                                        style = Stroke(
                                                            width = if (selectedCatId == cat.category.id) strokePx * 1.18f else strokePx,
                                                            cap = StrokeCap.Butt
                                                        )
                                                    )
                                                }
                                                startAngle += slice
                                            }
                                        }
                                        Text(
                                            text = selectedBreakdown?.let { "${it.percentage.roundToInt()}%" }
                                                ?: "${snapshot.categoryBreakdowns.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                snapshot.categoryBreakdowns.forEach { cat ->
                                    val color = CategoryIconMapper.colorFor(
                                        cat.category.colorHex,
                                        MaterialTheme.colorScheme.primary
                                    )
                                    val isSelected = selectedCatId == cat.category.id
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedCatId = if (isSelected) null else cat.category.id
                                            }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SquircleIconBadge(
                                                icon = CategoryIconMapper.iconFor(cat.category.iconKey),
                                                tint = color,
                                                size = 28.dp,
                                                iconSize = 14.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cat.category.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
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
