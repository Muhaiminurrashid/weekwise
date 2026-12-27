package com.weekwise.app.presentation.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardContainerColor
import com.weekwise.app.presentation.theme.screenContainerColor
import java.time.DayOfWeek

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenThemeSelection: () -> Unit,
    onDataReset: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showProfileDialog by remember { mutableStateOf(false) }
    var showBudgetDefaultsDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateNotifications(
            enabled = granted,
            daily = prefs.dailyReminderEnabled,
            warning = prefs.spendingWarningEnabled,
            weekly = prefs.weeklyReportEnabled
        )
    }

    LaunchedEffect(statusMsg) {
        if (statusMsg != null) {
            snackbarHostState.showSnackbar(statusMsg!!)
            viewModel.clearStatusMessage()
        }
    }

    if (showProfileDialog) {
        var name by remember { mutableStateOf(prefs.userName) }
        var currency by remember { mutableStateOf(prefs.currencyCode) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Profile & Currency") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Preferred Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CurrencyFormatter.supportedCurrencies.forEach { c ->
                            FilterChip(
                                selected = currency == c.code,
                                onClick = { currency = c.code },
                                label = { Text("${c.symbol} ${c.code}") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateProfile(name, currency)
                    showProfileDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showBudgetDefaultsDialog) {
        var income by remember { mutableStateOf(CurrencyFormatter.minorToEditableString(prefs.defaultWeeklyIncomeMinor)) }
        var savings by remember { mutableStateOf(CurrencyFormatter.minorToEditableString(prefs.defaultSavingsMinor)) }
        var startDay by remember { mutableStateOf(prefs.cycleStartDay) }
        var durationText by remember { mutableStateOf(prefs.defaultCycleDurationDays.toString()) }
        AlertDialog(
            onDismissRequest = { showBudgetDefaultsDialog = false },
            title = { Text("Default Weekly Budget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AmountInputField(
                        value = income,
                        onValueChange = { income = it },
                        label = "Default Weekly Income",
                        currencySymbol = CurrencyFormatter.symbolFor(prefs.currencyCode)
                    )
                    AmountInputField(
                        value = savings,
                        onValueChange = { savings = it },
                        label = "Default Savings Allocation",
                        currencySymbol = CurrencyFormatter.symbolFor(prefs.currencyCode)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Default Cycle Duration (days)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.entries.forEach { d ->
                            FilterChip(
                                selected = startDay == d,
                                onClick = { startDay = d },
                                label = { Text(DateUtils.dayOfWeekDisplayName(d).take(3)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val days = durationText.toIntOrNull() ?: prefs.defaultCycleDurationDays
                    viewModel.updateBudgetDefaults(income, savings, startDay, days)
                    showBudgetDefaultsDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetDefaultsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRestoreDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Backup (JSON)") },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste exported WeekWise JSON") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.restoreBackup(jsonInput)
                    showRestoreDialog = false
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetConfirm) {
        ConfirmDialog(
            title = "Reset All Data",
            message = "This will permanently delete all cycles, transactions, savings goals, custom categories, and appearance preferences (including any custom background). This action cannot be undone.",
            confirmText = "Reset Everything",
            isDestructive = true,
            onConfirm = {
                showResetConfirm = false
                viewModel.resetAllData(onResetDone = onDataReset)
            },
            onDismiss = { showResetConfirm = false }
        )
    }

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = containerColor
                ),
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                    Column {
                        SettingsActionRow(
                            title = "Profile & Currency",
                            subtitle = "${prefs.userName.ifBlank { "Guest" }} • ${prefs.currencyCode}",
                            onClick = { showProfileDialog = true }
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        SettingsActionRow(
                            title = "Weekly Budget Defaults",
                            subtitle = "Starts ${DateUtils.dayOfWeekDisplayName(prefs.cycleStartDay)} • ${
                                CurrencyFormatter.format(prefs.defaultWeeklyIncomeMinor, prefs.currencyCode)
                            }",
                            onClick = { showBudgetDefaultsDialog = true }
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        SettingsActionRow(
                            title = "Appearance & Theme",
                            subtitle = buildString {
                                append("${prefs.themePalette.displayName} · ${prefs.themeMode.displayName}")
                                if (prefs.customBackgroundEnabled && prefs.customBackgroundFileName != null) {
                                    append(" · Custom BG")
                                }
                            },
                            icon = Icons.Rounded.Palette,
                            onClick = onOpenThemeSelection
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        SettingsActionRow(
                            title = "Manage Categories & Sources",
                            subtitle = "Add or remove custom categories",
                            icon = Icons.Rounded.Category,
                            onClick = onOpenCategories
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                    border = BorderStroke(0.5.dp, extra.cardBorder),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Notifications", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Local Reminders", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = prefs.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.updateNotifications(
                                            enabled = enabled,
                                            daily = prefs.dailyReminderEnabled,
                                            warning = prefs.spendingWarningEnabled,
                                            weekly = prefs.weeklyReportEnabled
                                        )
                                    }
                                }
                            )
                        }
                        if (prefs.notificationsEnabled) {
                            HorizontalDivider(color = extra.cardBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Daily Check-in Reminder", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = prefs.dailyReminderEnabled,
                                    onCheckedChange = { daily ->
                                        viewModel.updateNotifications(true, daily, prefs.spendingWarningEnabled, prefs.weeklyReportEnabled)
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Overspending Alerts", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = prefs.spendingWarningEnabled,
                                    onCheckedChange = { warning ->
                                        viewModel.updateNotifications(true, prefs.dailyReminderEnabled, warning, prefs.weeklyReportEnabled)
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Weekly Report Summary", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = prefs.weeklyReportEnabled,
                                    onCheckedChange = { weekly ->
                                        viewModel.updateNotifications(true, prefs.dailyReminderEnabled, prefs.spendingWarningEnabled, weekly)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
                    border = BorderStroke(0.5.dp, extra.cardBorder),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column {
                        SettingsActionRow(
                            title = "Export Data Backup",
                            subtitle = "Share your local data as JSON",
                            icon = Icons.Rounded.Backup,
                            onClick = {
                                viewModel.exportBackup { json ->
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_SUBJECT, "WeekWise Backup")
                                        putExtra(Intent.EXTRA_TEXT, json)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Export WeekWise Backup"))
                                }
                            }
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        SettingsActionRow(
                            title = "Restore Data Backup",
                            subtitle = "Import from JSON backup",
                            icon = Icons.Rounded.Restore,
                            onClick = { showRestoreDialog = true }
                        )
                        HorizontalDivider(color = extra.cardBorder)
                        SettingsActionRow(
                            title = "Reset Application Data",
                            subtitle = "Erase all local records and start fresh",
                            icon = Icons.Rounded.DeleteForever,
                            isDestructive = true,
                            onClick = { showResetConfirm = true }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val extra = LocalExtraColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) extra.danger else MaterialTheme.colorScheme.primary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) extra.danger else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
