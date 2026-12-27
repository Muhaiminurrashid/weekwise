package com.weekwise.app.presentation.insights

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.weekwise.app.presentation.theme.screenContainerColor
import com.weekwise.app.presentation.theme.cardContainerColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.presentation.components.WeeklySpendingBarChart
import com.weekwise.app.presentation.theme.LocalExtraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReportScreen(
    cycleId: Long?,
    onBack: () -> Unit,
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val reportPair by viewModel.observeWeeklyReport(cycleId)
        .collectAsStateWithLifecycle(initialValue = null to "BDT")
    val report = reportPair.first
    val currency = reportPair.second
    val extra = LocalExtraColors.current
    val context = LocalContext.current

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
                title = { Text("Weekly Report") },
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
        if (report == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Text("No budget cycle report available.")
            }
        } else {
            val m = report.metrics
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                        border = BorderStroke(1.dp, extra.cardBorder),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = DateUtils.formatDateRange(m.cycle.startDateEpochDay, m.cycle.endDateEpochDay),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            ReportRow("Total Income", CurrencyFormatter.format(m.totalIncomeMinor, currency))
                            ReportRow("Planned Savings", CurrencyFormatter.format(m.plannedSavingsMinor, currency))
                            ReportRow("Extra Savings", CurrencyFormatter.format(report.extraSavingsMinor, currency))
                            ReportRow("Total Expenses", CurrencyFormatter.format(m.totalExpensesMinor, currency))
                            ReportRow("Average Daily Spend", CurrencyFormatter.format(m.averageDailySpendingMinor, currency))
                            HorizontalDivider(color = extra.cardBorder)
                            ReportRow(
                                "Remaining Spending Balance",
                                CurrencyFormatter.format(m.remainingSpendingBudgetMinor, currency),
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
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                            border = BorderStroke(1.dp, extra.cardBorder),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Category Breakdown", style = MaterialTheme.typography.titleMedium)
                                report.categoryBreakdowns.forEach { cat ->
                                    ReportRow(
                                        label = "${cat.category.name} (${cat.transactionCount})",
                                        value = CurrencyFormatter.format(cat.totalAmountMinor, currency)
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

@Composable
private fun ReportRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
