package com.weekwise.app.presentation.cycles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.BudgetCycleEntity
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.WeekWiseDatePickerDialog
import com.weekwise.app.presentation.theme.LocalExtraColors

@Composable
fun EditBudgetCycleDialog(
    cycle: BudgetCycleEntity,
    currencyCode: String,
    isSaving: Boolean,
    serverError: String?,
    onClearServerError: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        startDateEpochDay: Long,
        endDateEpochDay: Long,
        totalIncomeMinor: Long,
        savingsAllocationMinor: Long,
        carryForwardMinor: Long,
        status: CycleStatus
    ) -> Unit
) {
    val extra = LocalExtraColors.current
    val symbol = CurrencyFormatter.symbolFor(currencyCode)

    var startEpochDay by remember(cycle.id) { mutableLongStateOf(cycle.startDateEpochDay) }
    var endEpochDay by remember(cycle.id) { mutableLongStateOf(cycle.endDateEpochDay) }
    var incomeText by remember(cycle.id) {
        mutableStateOf(CurrencyFormatter.minorToEditableString(cycle.totalIncomeMinor))
    }
    var savingsText by remember(cycle.id) {
        mutableStateOf(CurrencyFormatter.minorToEditableString(cycle.savingsAllocationMinor))
    }
    var carryForwardText by remember(cycle.id) {
        mutableStateOf(CurrencyFormatter.minorToEditableString(cycle.carryForwardMinor))
    }
    var status by remember(cycle.id) { mutableStateOf(cycle.status) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    if (pickingStartDate) {
        WeekWiseDatePickerDialog(
            initialEpochDay = startEpochDay,
            onDateSelected = { picked ->
                onClearServerError()
                startEpochDay = picked
                if (endEpochDay < picked) {
                    endEpochDay = picked + 6
                }
            },
            onDismiss = { pickingStartDate = false }
        )
    }

    if (pickingEndDate) {
        WeekWiseDatePickerDialog(
            initialEpochDay = endEpochDay,
            onDateSelected = { picked ->
                onClearServerError()
                endEpochDay = picked
            },
            onDismiss = { pickingEndDate = false }
        )
    }

    val incomeMinor = CurrencyFormatter.parseToMinorUnits(incomeText)
    val savingsMinor = if (savingsText.isBlank()) 0L else CurrencyFormatter.parseToMinorUnits(savingsText)
    val carryMinor = if (carryForwardText.isBlank()) 0L else CurrencyFormatter.parseToMinorUnits(carryForwardText)
    val durationDays = (endEpochDay - startEpochDay + 1).coerceAtLeast(0L)

    val validationError = when {
        endEpochDay < startEpochDay -> "End date cannot be before start date"
        incomeMinor == null || incomeMinor < 0L -> "Enter a valid income amount"
        savingsMinor == null || savingsMinor < 0L -> "Enter a valid savings amount"
        savingsMinor > incomeMinor -> "Savings cannot exceed total income"
        carryMinor == null || carryMinor < 0L -> "Enter a valid carry forward amount"
        else -> null
    }
    val displayedError = serverError ?: validationError

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                text = "Edit Budget Cycle",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Start",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { pickingStartDate = true },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(DateUtils.formatShortDate(startEpochDay), maxLines = 1)
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "End",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { pickingEndDate = true },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(DateUtils.formatShortDate(endEpochDay), maxLines = 1)
                        }
                    }
                }
                Text(
                    text = "Duration: $durationDays day${if (durationDays == 1L) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AmountInputField(
                    value = incomeText,
                    onValueChange = {
                        onClearServerError()
                        incomeText = it
                    },
                    label = "Total Income / Allowance",
                    currencySymbol = symbol
                )

                AmountInputField(
                    value = savingsText,
                    onValueChange = {
                        onClearServerError()
                        savingsText = it
                    },
                    label = "Savings Allocation",
                    currencySymbol = symbol
                )

                AmountInputField(
                    value = carryForwardText,
                    onValueChange = {
                        onClearServerError()
                        carryForwardText = it
                    },
                    label = "Carry Forward",
                    currencySymbol = symbol
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Cycle Status", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = status == CycleStatus.ACTIVE,
                            onClick = {
                                onClearServerError()
                                status = CycleStatus.ACTIVE
                            },
                            label = { Text("Active") }
                        )
                        FilterChip(
                            selected = status == CycleStatus.COMPLETED,
                            onClick = {
                                onClearServerError()
                                status = CycleStatus.COMPLETED
                            },
                            label = { Text("Completed") }
                        )
                    }
                }

                if (displayedError != null) {
                    Text(
                        text = displayedError,
                        color = extra.danger,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (incomeMinor != null && savingsMinor != null && carryMinor != null) {
                        onSave(startEpochDay, endEpochDay, incomeMinor, savingsMinor, carryMinor, status)
                    }
                },
                enabled = validationError == null && !isSaving
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}
