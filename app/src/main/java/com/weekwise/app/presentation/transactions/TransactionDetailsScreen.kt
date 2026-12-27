package com.weekwise.app.presentation.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.theme.LocalExtraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailsScreen(
    transactionId: Long,
    onBack: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onEditIncome: (Long) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val item by viewModel.observeTransactionDetails(transactionId)
        .collectAsStateWithLifecycle(initialValue = null)
    val currencyCode by viewModel.currencyCode.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    if (showDeleteDialog) {
        ConfirmDialog(
            title = "Delete Transaction",
            message = "Are you sure you want to delete this transaction? Your remaining weekly and daily budgets will recalculate immediately.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteTransaction(
                    transactionId = transactionId,
                    onDeleted = onBack,
                    onError = { deleteError = it }
                )
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (deleteError != null) {
        ConfirmDialog(
            title = "Cannot Delete Transaction",
            message = deleteError!!,
            confirmText = "OK",
            dismissText = "",
            onConfirm = { deleteError = null },
            onDismiss = { deleteError = null }
        )
    }

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
                title = { Text("Transaction Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (item != null) {
                        IconButton(
                            onClick = {
                                if (item?.transaction?.type == TransactionType.INCOME) {
                                    onEditIncome(transactionId)
                                } else {
                                    onEditExpense(transactionId)
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete",
                                tint = extra.danger
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        val txWithCat = item
        if (txWithCat == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Text("Transaction not found.")
            }
        } else {
            val tx = txWithCat.transaction
            val cat = txWithCat.category
            val catColor = CategoryIconMapper.colorFor(cat.colorHex, MaterialTheme.colorScheme.primary)
            val isIncome = tx.type == TransactionType.INCOME

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                    border = BorderStroke(1.dp, extra.cardBorder),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(catColor.copy(alpha = 0.15f))
                        ) {
                            Icon(
                                imageVector = CategoryIconMapper.iconFor(cat.iconKey),
                                contentDescription = cat.name,
                                tint = catColor,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = CurrencyFormatter.format(
                                tx.amountMinor,
                                currencyCode,
                                showPlusSign = isIncome
                            ),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isIncome) extra.success else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tx.title.ifBlank { cat.name },
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                    border = BorderStroke(1.dp, extra.cardBorder),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DetailRow("Type", if (isIncome) "Income" else "Expense")
                        HorizontalDivider(color = extra.cardBorder)
                        DetailRow("Category", cat.name)
                        HorizontalDivider(color = extra.cardBorder)
                        DetailRow("Date", DateUtils.formatShortDate(tx.transactionDateEpochDay))
                        if (tx.paymentMethod.isNotBlank()) {
                            HorizontalDivider(color = extra.cardBorder)
                            DetailRow("Payment Method", tx.paymentMethod)
                        }
                        if (tx.description.isNotBlank()) {
                            HorizontalDivider(color = extra.cardBorder)
                            DetailRow("Description", tx.description)
                        }
                        if (tx.notes.isNotBlank()) {
                            HorizontalDivider(color = extra.cardBorder)
                            DetailRow("Notes", tx.notes)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
