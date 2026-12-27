package com.weekwise.app.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.weekwise.app.data.entity.CategoryEntity
import com.weekwise.app.data.entity.IncomeSourceEntity
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.CategoryIconMapper
import com.weekwise.app.presentation.components.ConfirmDialog
import com.weekwise.app.presentation.components.SquircleIconBadge
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.hairlineDividerColor
import com.weekwise.app.presentation.theme.screenContainerColor

private val categoryColorOptions = listOf(
    "#2563EB",
    "#0D9488",
    "#16A34A",
    "#EA580C",
    "#DC2626",
    "#9333EA",
    "#DB2777",
    "#475569"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagementScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val incomeSources by viewModel.incomeSources.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var deletingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showAddSourceDialog by remember { mutableStateOf(false) }
    var deletingSource by remember { mutableStateOf<IncomeSourceEntity?>(null) }

    deletingCategory?.let { cat ->
        ConfirmDialog(
            title = "Delete Category",
            message = "Delete custom category \"${cat.name}\"?",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteCategory(cat)
                deletingCategory = null
            },
            onDismiss = { deletingCategory = null }
        )
    }

    deletingSource?.let { src ->
        ConfirmDialog(
            title = "Delete Income Source",
            message = "Delete custom income source \"${src.name}\"?",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteIncomeSource(src)
                deletingSource = null
            },
            onDismiss = { deletingSource = null }
        )
    }

    LaunchedEffect(statusMsg) {
        if (statusMsg != null) {
            snackbarHostState.showSnackbar(statusMsg!!)
            viewModel.clearStatusMessage()
        }
    }

    if (showAddCategoryDialog) {
        var dialogError by remember { mutableStateOf<String?>(null) }
        CategoryFormDialog(
            initialCategory = null,
            errorMessage = dialogError,
            onClearError = { dialogError = null },
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name, icon, color, type ->
                viewModel.addCustomCategory(
                    name = name,
                    iconKey = icon,
                    colorHex = color,
                    type = type,
                    onSuccess = { showAddCategoryDialog = false },
                    onError = { dialogError = it }
                )
            }
        )
    }

    editingCategory?.let { cat ->
        var dialogError by remember(cat.id) { mutableStateOf<String?>(null) }
        CategoryFormDialog(
            initialCategory = cat,
            errorMessage = dialogError,
            onClearError = { dialogError = null },
            onDismiss = { editingCategory = null },
            onSave = { name, icon, color, type ->
                viewModel.updateCustomCategory(
                    category = cat,
                    name = name,
                    iconKey = icon,
                    colorHex = color,
                    type = type,
                    onSuccess = { editingCategory = null },
                    onError = { dialogError = it }
                )
            }
        )
    }

    if (showAddSourceDialog) {
        var sourceName by remember { mutableStateOf("") }
        var sourceError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddSourceDialog = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("New Income Source", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sourceName,
                        onValueChange = {
                            sourceName = it
                            sourceError = null
                        },
                        label = { Text("Source Name (e.g. Allowance, Bonus)") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = cardBorderColor()),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (sourceError != null) {
                        Text(
                            text = sourceError!!,
                            color = extra.danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addIncomeSource(
                            name = sourceName,
                            onSuccess = { showAddSourceDialog = false },
                            onError = { sourceError = it }
                        )
                    },
                    enabled = sourceName.isNotBlank()
                ) { Text("Add", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddSourceDialog = false }) { Text("Cancel") }
            }
        )
    }

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
                title = {
                    Text(
                        text = "Categories & Sources",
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
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showAddCategoryDialog = true
                    else showAddSourceDialog = true
                },
                shape = MaterialTheme.shapes.medium,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 1.dp,
                    pressedElevation = 2.dp
                ),
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = if (selectedTab == 0) "Add Category" else "Add Income Source"
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Categories")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Income Sources")
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (selectedTab == 0) {
                    item {
                        BentoCard(
                            contentPadding = PaddingValues(vertical = 4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            categories.forEachIndexed { idx, cat ->
                                val tint = CategoryIconMapper.colorFor(cat.colorHex, MaterialTheme.colorScheme.primary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SquircleIconBadge(
                                        icon = CategoryIconMapper.iconFor(cat.iconKey),
                                        tint = tint,
                                        size = 32.dp,
                                        iconSize = 16.dp,
                                        contentDescription = cat.name
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${cat.type.name.lowercase().replaceFirstChar { it.uppercase() }} · ${if (cat.isCustom) "Custom" else "Default"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (cat.isCustom) {
                                        IconButton(onClick = { editingCategory = cat }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                                        }
                                        IconButton(onClick = { deletingCategory = cat }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = extra.danger)
                                        }
                                    }
                                }
                                if (idx < categories.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = hairlineDividerColor(),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        BentoCard(
                            contentPadding = PaddingValues(vertical = 4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            incomeSources.forEachIndexed { idx, source ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SquircleIconBadge(
                                        icon = Icons.Rounded.Payments,
                                        tint = extra.success,
                                        size = 32.dp,
                                        iconSize = 16.dp,
                                        contentDescription = source.name
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = source.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (source.isDefault) "Default" else "Custom",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!source.isDefault) {
                                        IconButton(onClick = { deletingSource = source }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = extra.danger)
                                        }
                                    }
                                }
                                if (idx < incomeSources.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = hairlineDividerColor(),
                                        modifier = Modifier.padding(horizontal = 14.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryFormDialog(
    initialCategory: CategoryEntity?,
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorHex: String, type: TransactionType) -> Unit
) {
    val extra = LocalExtraColors.current
    var name by remember(initialCategory?.id) { mutableStateOf(initialCategory?.name ?: "") }
    var selectedType by remember(initialCategory?.id) {
        mutableStateOf(initialCategory?.type ?: TransactionType.EXPENSE)
    }
    var selectedIcon by remember(initialCategory?.id) {
        mutableStateOf(initialCategory?.iconKey ?: "category")
    }
    var selectedColor by remember(initialCategory?.id) {
        mutableStateOf(initialCategory?.colorHex ?: categoryColorOptions.first())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                text = if (initialCategory == null) "New Custom Category" else "Edit Category",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onClearError()
                    },
                    label = { Text("Category Name") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = cardBorderColor()),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == TransactionType.EXPENSE,
                        onClick = {
                            selectedType = TransactionType.EXPENSE
                            onClearError()
                        },
                        label = { Text("Expense") }
                    )
                    FilterChip(
                        selected = selectedType == TransactionType.INCOME,
                        onClick = {
                            selectedType = TransactionType.INCOME
                            onClearError()
                        },
                        label = { Text("Income") }
                    )
                }
                Text("Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categoryColorOptions.forEach { hex ->
                        val color = CategoryIconMapper.colorFor(hex, MaterialTheme.colorScheme.primary)
                        val isSelected = selectedColor.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
                Text("Icon", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryIconMapper.availableIcons.forEach { (key, _) ->
                        FilterChip(
                            selected = selectedIcon == key,
                            onClick = { selectedIcon = key },
                            label = {
                                Icon(
                                    imageVector = CategoryIconMapper.iconFor(key),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = extra.danger,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, selectedIcon, selectedColor, selectedType) },
                enabled = name.isNotBlank()
            ) {
                Text(if (initialCategory == null) "Add" else "Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
