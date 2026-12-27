package com.weekwise.app.presentation.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.weekwise.app.domain.model.AppThemePalette
import com.weekwise.app.domain.model.CornerStyle
import com.weekwise.app.domain.model.FontStyle
import com.weekwise.app.domain.model.ThemeCategory
import com.weekwise.app.domain.model.ThemeMode
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoProgressBar
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.cardContainerColor
import com.weekwise.app.presentation.theme.fontFamilyFor
import com.weekwise.app.presentation.theme.previewColors
import com.weekwise.app.presentation.theme.screenContainerColor
import com.weekwise.app.presentation.theme.weekWiseCardColors
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSelectionScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val extra = LocalExtraColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedCategory by remember { mutableStateOf<ThemeCategory?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val isDarkActive = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val backgroundPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setCustomBackground(uri)
        }
    }

    val context = LocalContext.current
    val backgroundFile = remember(prefs.customBackgroundFileName) {
        prefs.customBackgroundFileName?.let { name ->
            File(File(context.filesDir, "backgrounds"), name).takeIf { it.exists() && it.isFile }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.statusMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val filteredPalettes = remember(selectedCategory) {
        if (selectedCategory == null) {
            AppThemePalette.entries
        } else {
            AppThemePalette.entries.filter { it.category == selectedCategory }
        }
    }

    val palettePairs = remember(filteredPalettes) {
        filteredPalettes.chunked(2)
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("Reset appearance?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text("This will restore Ocean Blue, System brightness, Balanced corners, Modern Sans typography, and remove any custom background.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetAppearanceDefaults()
                    }
                ) {
                    Text("Reset", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val containerColor = screenContainerColor()
    Scaffold(
        containerColor = containerColor,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
                title = {
                    Text(
                        text = "Appearance",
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
                    TextButton(onClick = { showResetDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LiveThemePreviewCard(
                    paletteName = prefs.themePalette.displayName,
                    modeLabel = prefs.themeMode.displayName
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Color Theme",
                        subtitle = "Pick a palette that matches your style"
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "cat_all") {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("All (${AppThemePalette.entries.size})") }
                            )
                        }
                        items(
                            items = ThemeCategory.entries,
                            key = { it.name }
                        ) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    selectedCategory = if (selectedCategory == category) null else category
                                },
                                label = { Text(category.label) }
                            )
                        }
                    }
                }
            }

            items(
                items = palettePairs,
                key = { pair -> pair.joinToString("_") { it.name } }
            ) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { palette ->
                        ThemePaletteCard(
                            palette = palette,
                            selected = prefs.themePalette == palette,
                            borderColor = cardBorderColor(),
                            onClick = { viewModel.setThemePalette(palette) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Brightness Mode",
                        subtitle = "Choose light, dark, or follow your device"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val icon: ImageVector = when (mode) {
                                ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                ThemeMode.DARK -> Icons.Rounded.DarkMode
                            }
                            ModeChoiceCard(
                                title = mode.displayName,
                                icon = icon,
                                selected = prefs.themeMode == mode,
                                borderColor = cardBorderColor(),
                                onClick = { viewModel.setThemeMode(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    BentoCard(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isDarkActive) 1f else 0.55f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = isDarkActive) {
                                    viewModel.setUseAmoledBlack(!prefs.useAmoledBlack)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "AMOLED Pure Black",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isDarkActive) {
                                        "True #000000 background in dark mode for OLED screens"
                                    } else {
                                        "Available when dark mode is active"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.useAmoledBlack,
                                enabled = isDarkActive,
                                onCheckedChange = { viewModel.setUseAmoledBlack(it) }
                            )
                        }
                    }
                }
            }

            item {
                CustomBackgroundCard(
                    backgroundFile = backgroundFile,
                    enabled = prefs.customBackgroundEnabled,
                    dimAlpha = prefs.customBackgroundDimAlpha,
                    borderColor = cardBorderColor(),
                    onPickBackground = {
                        backgroundPicker.launch(
                            arrayOf("image/png", "image/gif", "image/jpeg", "image/webp")
                        )
                    },
                    onToggleEnabled = viewModel::setCustomBackgroundEnabled,
                    onDimAlphaChange = viewModel::setCustomBackgroundDimAlpha,
                    onClearBackground = viewModel::clearCustomBackground
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Corner Roundness",
                        subtitle = "Customize Bento card and button shapes"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CornerStyle.entries.forEach { style ->
                            CornerStyleCard(
                                style = style,
                                selected = prefs.cornerStyle == style,
                                borderColor = cardBorderColor(),
                                onClick = { viewModel.setCornerStyle(style) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Typography Style",
                        subtitle = "Choose how numbers and headings feel"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FontStyle.entries.forEach { style ->
                            FontStyleCard(
                                style = style,
                                selected = prefs.fontStyle == style,
                                borderColor = cardBorderColor(),
                                onClick = { viewModel.setFontStyle(style) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LiveThemePreviewCard(
    paletteName: String,
    modeLabel: String
) {
    val extra = LocalExtraColors.current
    val heroBg by animateColorAsState(targetValue = extra.heroStart, label = "heroBg")

    BentoCard(
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BentoEyebrow(
                    text = "Live Preview",
                    dotColor = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$paletteName · $modeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Matte Bento Hero Preview
            Surface(
                color = heroBg,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BentoEyebrow(
                        text = "Remaining Weekly Budget",
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    Text(
                        text = "4,250.00",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    BentoProgressBar(
                        progress = 0.42f,
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        height = 5.dp
                    )
                }
            }

            // Asymmetric Bento Mini Preview Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, cardBorderColor()),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1.15f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        BentoEyebrow(text = "Daily Pace")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "607.14 / day",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(0.85f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        BentoEyebrow(text = "Saved", color = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "+1,500",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePaletteCard(
    palette: AppThemePalette,
    selected: Boolean,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preview = palette.previewColors()
    val animatedBorderWidth by animateDpAsState(
        targetValue = if (selected) 1.75.dp else 0.75.dp,
        animationSpec = tween(200),
        label = "themeBorderWidth"
    )
    val animatedBorderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else borderColor,
        animationSpec = tween(200),
        label = "themeBorderColor"
    )
    Card(
        colors = weekWiseCardColors(),
        border = BorderStroke(
            width = animatedBorderWidth,
            color = animatedBorderColor
        ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .semantics { this.selected = selected }
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Minimalist split color swatch (no flashy gradients)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(MaterialTheme.shapes.small),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxSize()
                        .background(preview.heroEnd)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(preview.primary),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = selected,
                        enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                        exit = scaleOut(tween(140)) + fadeOut(tween(140))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(0.6f)
                        .fillMaxSize()
                        .background(preview.secondary)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = palette.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = palette.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ModeChoiceCard(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                cardContainerColor()
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.75.dp else 0.75.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else borderColor
        ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .semantics { this.selected = selected }
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CornerStyleCard(
    style: CornerStyle,
    selected: Boolean,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(style.mediumDp.dp)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                cardContainerColor()
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.75.dp else 0.75.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else borderColor
        ),
        shape = cardShape,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .clip(cardShape)
            .semantics { this.selected = selected }
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 30.dp, height = 20.dp)
                    .border(
                        width = 1.75.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = RoundedCornerShape((style.mediumDp / 2).coerceAtLeast(2).dp)
                    )
            )
            Text(
                text = style.displayName,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FontStyleCard(
    style: FontStyle,
    selected: Boolean,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                cardContainerColor()
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.75.dp else 0.75.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else borderColor
        ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .semantics { this.selected = selected }
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = style.sampleText,
                fontFamily = fontFamilyFor(style),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = style.displayName,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CustomBackgroundCard(
    backgroundFile: File?,
    enabled: Boolean,
    dimAlpha: Float,
    borderColor: Color,
    onPickBackground: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDimAlphaChange: (Float) -> Unit,
    onClearBackground: () -> Unit
) {
    val hasFile = backgroundFile != null
    var draftDim by remember(dimAlpha) { mutableStateOf(dimAlpha) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Custom Background",
            subtitle = "Use a PNG, GIF, JPG, or WebP across the app"
        )
        BentoCard(
            borderColor = borderColor,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (hasFile) {
                                Modifier.toggleable(
                                    value = enabled,
                                    role = Role.Switch,
                                    onValueChange = onToggleEnabled
                                )
                            } else {
                                Modifier
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(MaterialTheme.shapes.small)
                            .border(0.75.dp, borderColor, MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasFile) {
                            AsyncImage(
                                model = backgroundFile,
                                contentDescription = "Custom background preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                !hasFile -> "No background selected"
                                enabled -> "Custom background active"
                                else -> "Custom background paused"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (hasFile) {
                                if (backgroundFile!!.extension.equals("gif", ignoreCase = true)) {
                                    "Animated GIF · Saved locally"
                                } else {
                                    "Static image · Saved locally"
                                }
                            } else {
                                "Supports animated GIF and PNG/JPG/WebP"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (hasFile) {
                        Switch(
                            checked = enabled,
                            onCheckedChange = null
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasFile) {
                        OutlinedButton(
                            onClick = onPickBackground,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Change PNG / GIF")
                        }
                        TextButton(onClick = onClearBackground) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove")
                        }
                    } else {
                        Button(
                            onClick = onPickBackground,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Choose PNG / GIF")
                        }
                    }
                }

                if (hasFile) {
                    val dimPercent = (draftDim * 100).roundToInt()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Background Dimming",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "$dimPercent%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = draftDim,
                            onValueChange = { draftDim = it },
                            onValueChangeFinished = { onDimAlphaChange(draftDim) },
                            valueRange = 0.15f..0.90f,
                            modifier = Modifier.semantics {
                                contentDescription = "Background dimming"
                                stateDescription = "$dimPercent percent"
                            }
                        )
                    }
                }
            }
        }
    }
}
