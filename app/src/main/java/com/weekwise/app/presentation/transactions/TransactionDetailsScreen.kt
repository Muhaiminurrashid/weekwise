package com.weekwise.app.presentation.transactions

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.entity.TransactionWithCategory
import kotlinx.coroutines.flow.map
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoRow
import com.weekwise.app.presentation.components.BentoStatTile
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.components.SquircleIconBadge
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailsScreen(
    transactionId: Long,
    onBack: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onEditIncome: (Long) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val detailStateFlow = remember(transactionId) {
        viewModel.observeTransactionDetails(transactionId).map { tx -> Pair(false, tx) }
    }
    val detailState by detailStateFlow.collectAsStateWithLifecycle(
        initialValue = Pair(true, null as TransactionWithCategory?)
    )
    val isLoading = detailState.first
    val item = detailState.second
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
                title = {
                    Text(
                        text = "Transaction",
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
                    if (item != null) {
                        IconButton(
                            onClick = {
                                viewModel.duplicateTransaction(
                                    transactionId = transactionId,
                                    onDuplicated = onBack,
                                    onError = { deleteError = it }
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate")
                        }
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
        if (isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                CircularProgressIndicator()
            }
        } else if (txWithCat == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Text(
                    text = "Transaction not found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Hero Receipt Bento Card
                BentoCard(
                    shape = MaterialTheme.shapes.large,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SquircleIconBadge(
                            icon = CategoryIconMapper.iconFor(cat.iconKey),
                            tint = catColor,
                            size = 46.dp,
                            iconSize = 22.dp,
                            contentDescription = cat.name
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = if (isIncome) extra.successContainer else extra.dangerContainer,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                0.5.dp,
                                (if (isIncome) extra.success else extra.danger).copy(alpha = 0.22f)
                            )
                        ) {
                            Text(
                                text = if (isIncome) "INCOME" else "EXPENSE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isIncome) extra.success else extra.danger,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isIncome) {
                                CurrencyFormatter.format(tx.amountMinor, currencyCode, showPlusSign = true)
                            } else {
                                "-${CurrencyFormatter.format(tx.amountMinor, currencyCode)}"
                            },
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isIncome) extra.success else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tx.title.ifBlank { cat.name },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 2-Column Metadata Bento Row
                BentoRow(spacing = 8.dp) {
                    BentoStatTile(
                        eyebrow = "Category",
                        value = cat.name,
                        accentColor = catColor,
                        modifier = Modifier.weight(1f)
                    )
                    BentoStatTile(
                        eyebrow = "Date",
                        value = DateUtils.formatShortDate(tx.transactionDateEpochDay),
                        sublabel = DateUtils.formatRelativeDate(tx.transactionDateEpochDay),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Additional Metadata Bento Card
                if (tx.paymentMethod.isNotBlank() || tx.description.isNotBlank() || tx.notes.isNotBlank()) {
                    BentoCard(
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoEyebrow(text = "Details")
                            if (tx.paymentMethod.isNotBlank()) {
                                DetailRow("Payment Method", tx.paymentMethod)
                            }
                            if (tx.description.isNotBlank()) {
                                if (tx.paymentMethod.isNotBlank()) {
                                    HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())
                                }
                                DetailRow("Description", tx.description)
                            }
                            if (tx.notes.isNotBlank()) {
                                if (tx.paymentMethod.isNotBlank() || tx.description.isNotBlank()) {
                                    HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())
                                }
                                DetailRow("Notes", tx.notes)
                            }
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
