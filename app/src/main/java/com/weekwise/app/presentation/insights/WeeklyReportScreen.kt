package com.weekwise.app.presentation.insights

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.domain.model.WeeklyReportData
import kotlinx.coroutines.flow.map
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoProgressBar
import com.weekwise.app.presentation.components.BentoRow
import com.weekwise.app.presentation.components.BentoStatTile
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.HealthBadge
import com.weekwise.app.presentation.components.SquircleIconBadge
import com.weekwise.app.presentation.components.WeeklySpendingBarChart
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.LocalHasCustomBackground
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReportScreen(
    cycleId: Long?,
    onBack: () -> Unit,
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val reportFlow = remember(cycleId) {
        viewModel.observeWeeklyReport(cycleId).map { (r, cur) -> Triple(false, r, cur) }
    }
    val reportState by reportFlow.collectAsStateWithLifecycle(
        initialValue = Triple(true, null as WeeklyReportData?, "BDT")
    )
    val isLoading = reportState.first
    val report = reportState.second
    val currency = reportState.third
    val extra = LocalExtraColors.current
    val hasCustomBg = LocalHasCustomBackground.current
    val context = LocalContext.current

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
                title = {
                    Text(
                        text = "Weekly Report",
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
                    if (report != null) {
                        IconButton(
                            onClick = {
                                val text = viewModel.formatShareableReport(report, currency)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "WeekWise Weekly Report")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Weekly Report"))
                            }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share Report")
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
        } else if (report == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Text(
                    text = "No budget cycle report available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val m = report.metrics
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Hero Summary Bento
                item {
                    BentoCard(
                        containerColor = extra.heroStart.copy(alpha = if (hasCustomBg) 0.90f else 1f),
                        contentColor = Color.White,
                        borderColor = Color.White.copy(alpha = 0.12f),
                        shape = MaterialTheme.shapes.large,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BentoEyebrow(
                                    text = DateUtils.formatDateRange(
                                        m.cycle.startDateEpochDay,
                                        m.cycle.endDateEpochDay
                                    ),
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                HealthBadge(health = m.budgetHealth)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = CurrencyFormatter.format(
                                        m.remainingSpendingBudgetMinor,
                                        currency
                                    ),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Remaining spending balance · ${m.spentPercentage.roundToInt()}% spent",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.74f)
                                )
                            }
                            BentoProgressBar(
                                progress = (m.spentPercentage / 100.0).toFloat(),
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                height = 6.dp
                            )
                        }
                    }
                }

                // 2x2 Bento Metrics
                item {
                    BentoRow(spacing = 8.dp) {
                        BentoStatTile(
                            eyebrow = "Total Income",
                            value = CurrencyFormatter.format(m.totalIncomeMinor, currency),
                            accentColor = extra.success,
                            modifier = Modifier.weight(1f)
                        )
                        BentoStatTile(
                            eyebrow = "Total Expenses",
                            value = CurrencyFormatter.format(m.totalExpensesMinor, currency),
                            accentColor = extra.danger,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    BentoRow(spacing = 8.dp) {
                        BentoStatTile(
                            eyebrow = "Planned Savings",
                            value = CurrencyFormatter.format(m.plannedSavingsMinor, currency),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        BentoStatTile(
                            eyebrow = "Extra Savings",
                            value = CurrencyFormatter.format(report.extraSavingsMinor, currency),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Detailed Breakdown Bento
                item {
                    BentoCard(
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            BentoEyebrow(text = "Pace Summary")
                            ReportRow(
                                label = "Average Daily Spend",
                                value = CurrencyFormatter.format(m.averageDailySpendingMinor, currency)
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())
                            ReportRow(
                                label = "Savings Rate",
                                value = "${m.savingsRatePercentage.roundToInt()}%"
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())
                            ReportRow(
                                label = "Remaining Balance",
                                value = CurrencyFormatter.format(m.remainingSpendingBudgetMinor, currency),
                                bold = true
                            )
                        }
                    }
                }

                item {
                    WeeklySpendingBarChart(
                        dailySpending = report.dailySpending,
                        currencyCode = currency
                    )
                }

                if (report.categoryBreakdowns.isNotEmpty()) {
                    item {
                        BentoCard(
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                BentoEyebrow(text = "Category Breakdown")
                                report.categoryBreakdowns.forEach { cat ->
                                    val color = CategoryIconMapper.colorFor(
                                        cat.category.colorHex,
                                        MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SquircleIconBadge(
                                            icon = CategoryIconMapper.iconFor(cat.category.iconKey),
                                            tint = color,
                                            size = 32.dp,
                                            iconSize = 15.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "${cat.category.name} (${cat.transactionCount})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = CurrencyFormatter.format(cat.totalAmountMinor, currency),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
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
private fun ReportRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
