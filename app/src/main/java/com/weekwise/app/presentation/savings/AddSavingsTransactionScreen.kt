package com.weekwise.app.presentation.savings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.WeekWiseDatePickerDialog
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.screenContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSavingsTransactionScreen(
    accountId: Long,
    isWithdrawal: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: SavingsViewModel = hiltViewModel()
) {
    val form by viewModel.txForm.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(accountId, isWithdrawal) {
        viewModel.initTxForm(accountId, isWithdrawal)
    }

    if (showDatePicker) {
        WeekWiseDatePickerDialog(
            initialEpochDay = form.dateEpochDay,
            onDateSelected = viewModel::updateTxDate,
            onDismiss = { showDatePicker = false }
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
                        text = if (form.isWithdrawal) "Withdraw Savings" else "Add to Savings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val currentGoal = uiState.accounts.firstOrNull { it.id == accountId }
            BentoCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BentoEyebrow(
                            text = if (form.isWithdrawal) "Withdrawal" else "Deposit",
                            dotColor = if (form.isWithdrawal) extra.danger else extra.success
                        )
                        if (currentGoal != null) {
                            Text(
                                text = "${currentGoal.name} · ${
                                    CurrencyFormatter.format(currentGoal.currentBalanceMinor, uiState.currencyCode)
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !form.isWithdrawal,
                            onClick = { viewModel.updateTxIsWithdrawal(false) },
                            label = { Text("Deposit") }
                        )
                        FilterChip(
                            selected = form.isWithdrawal,
                            onClick = { viewModel.updateTxIsWithdrawal(true) },
                            label = { Text("Withdraw") }
                        )
                        if (form.isWithdrawal && currentGoal != null && currentGoal.currentBalanceMinor > 0L) {
                            SuggestionChip(
                                onClick = {
                                    viewModel.updateTxAmount(
                                        CurrencyFormatter.minorToEditableString(currentGoal.currentBalanceMinor)
                                    )
                                },
                                label = { Text("Withdraw All") }
                            )
                        }
                    }

                    AmountInputField(
                        value = form.amountText,
                        onValueChange = viewModel::updateTxAmount,
                        label = "Amount",
                        currencySymbol = CurrencyFormatter.symbolFor(uiState.currencyCode)
                    )
                }
            }

            BentoCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BentoEyebrow(text = "Details")
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Date: ${DateUtils.formatRelativeDate(form.dateEpochDay)}")
                    }

                    OutlinedTextField(
                        value = form.description,
                        onValueChange = viewModel::updateTxDescription,
                        label = { Text("Description (optional)") },
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = cardBorderColor()
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (form.errorMessage != null) {
                Text(
                    text = form.errorMessage!!,
                    color = extra.danger,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = { viewModel.submitSavingsTransaction(onSuccess = onSaved) },
                enabled = !form.isSaving,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text(
                    text = if (form.isWithdrawal) "Confirm Withdrawal" else "Confirm Deposit",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
