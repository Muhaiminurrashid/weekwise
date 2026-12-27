package com.weekwise.app.presentation.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.weekwise.app.BuildConfig
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.presentation.components.AmountInputField
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.components.SquircleIconBadge
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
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

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(context.contentResolver, uri)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsvToUri(context.contentResolver, uri)
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreBackupFromUri(context.contentResolver, uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.statusMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (showProfileDialog) {
        var name by remember { mutableStateOf(prefs.userName) }
        var currency by remember { mutableStateOf(prefs.currencyCode) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("Profile & Currency", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Preferred Name") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = cardBorderColor()),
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
                }) { Text("Save", fontWeight = FontWeight.SemiBold) }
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
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("Default Weekly Budget", style = MaterialTheme.typography.titleLarge) },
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
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = cardBorderColor()),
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
                }) { Text("Save", fontWeight = FontWeight.SemiBold) }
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
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("Restore Backup (JSON)", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste exported WeekWise JSON") },
                    minLines = 4,
                    maxLines = 8,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = cardBorderColor()),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.restoreBackup(jsonInput)
                    showRestoreDialog = false
                }) { Text("Restore", fontWeight = FontWeight.SemiBold) }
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
                title = {
                    Text(
                        text = "Settings",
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
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BentoEyebrow(
                        text = "Preferences",
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    BentoCard(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingsActionRow(
                            title = "Profile & Currency",
                            subtitle = "${prefs.userName.ifBlank { "Guest" }} · ${prefs.currencyCode}",
                            icon = Icons.Rounded.Person,
                            onClick = { showProfileDialog = true }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = hairlineDividerColor(),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SettingsActionRow(
                            title = "Weekly Budget Defaults",
                            subtitle = "Starts ${DateUtils.dayOfWeekDisplayName(prefs.cycleStartDay)} · ${
                                CurrencyFormatter.format(prefs.defaultWeeklyIncomeMinor, prefs.currencyCode)
                            }",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            onClick = { showBudgetDefaultsDialog = true }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = hairlineDividerColor(),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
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
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = hairlineDividerColor(),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SettingsActionRow(
                            title = "Categories & Sources",
                            subtitle = "Manage expense categories and income sources",
                            icon = Icons.Rounded.Category,
                            onClick = onOpenCategories
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BentoEyebrow(
                        text = "Notifications",
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Local Reminders",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Stay on top of daily check-ins & alerts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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
                            AnimatedVisibility(
                                visible = prefs.notificationsEnabled,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column {
                                    HorizontalDivider(thickness = 0.5.dp, color = hairlineDividerColor())
                                    ToggleRow(
                                        label = "Daily Check-in Reminder",
                                        checked = prefs.dailyReminderEnabled,
                                        onCheckedChange = { daily ->
                                            viewModel.updateNotifications(true, daily, prefs.spendingWarningEnabled, prefs.weeklyReportEnabled)
                                        }
                                    )
                                    ToggleRow(
                                        label = "Overspending Alerts",
                                        checked = prefs.spendingWarningEnabled,
                                        onCheckedChange = { warning ->
                                            viewModel.updateNotifications(true, prefs.dailyReminderEnabled, warning, prefs.weeklyReportEnabled)
                                        }
                                    )
                                    ToggleRow(
                                        label = "Weekly Report Summary",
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
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BentoEyebrow(
                        text = "Data & Backup",
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    BentoCard(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingsActionRow(
                            title = "Export Data Backup",
                            subtitle = "Save a local JSON backup file",
                            icon = Icons.Rounded.Backup,
                            onClick = { exportBackupLauncher.launch("weekwise-backup.json") }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = hairlineDividerColor(),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SettingsActionRow(
                            title = "Export Transactions CSV",
                            subtitle = "Save all transactions as a spreadsheet",
                            icon = Icons.Rounded.TableChart,
                            onClick = { exportCsvLauncher.launch("weekwise-transactions.csv") }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = hairlineDividerColor(),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SettingsActionRow(
                            title = "Restore Data Backup",
                            subtitle = "Import from a JSON backup file",
                            icon = Icons.Rounded.Restore,
                            onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain")) }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = hairlineDividerColor(),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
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

            item(key = "about_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BentoEyebrow(
                        text = "About",
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    BentoCard(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Rounded.Info,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 32.dp,
                                iconSize = 16.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "WeekWise",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Version ${BuildConfig.VERSION_NAME} · Offline-first weekly budget manager",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val extra = LocalExtraColors.current
    val tint = if (isDestructive) extra.danger else MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SquircleIconBadge(
            icon = icon,
            tint = tint,
            size = 32.dp,
            iconSize = 16.dp
        )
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
