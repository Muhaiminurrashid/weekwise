package com.weekwise.app.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.core.util.DateUtils
import com.weekwise.app.data.entity.TransactionType
import com.weekwise.app.data.entity.TransactionWithCategory
import com.weekwise.app.domain.model.BudgetHealth
import com.weekwise.app.domain.model.CycleMetrics
import com.weekwise.app.domain.model.DailySpendingPoint
import com.weekwise.app.presentation.theme.LocalExtraColors
import com.weekwise.app.presentation.theme.LocalHasCustomBackground
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.cardContainerColor
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun HealthBadge(
    health: BudgetHealth,
    modifier: Modifier = Modifier
) {
    val extra = LocalExtraColors.current
    val reducedMotion = rememberReducedMotion()
    val (targetBg, targetFg, label) = when (health) {
        BudgetHealth.HEALTHY -> Triple(
            extra.successContainer,
            extra.success,
            "On Track"
        )
        BudgetHealth.WARNING -> Triple(
            extra.warningContainer,
            extra.warning,
            "Watch Pace"
        )
        BudgetHealth.OVERSPENDING -> Triple(
            extra.dangerContainer,
            extra.danger,
            "Over Budget"
        )
    }

    val bg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (reducedMotion) tween(0) else tween(260),
        label = "healthBg"
    )
    val fg by animateColorAsState(
        targetValue = targetFg,
        animationSpec = if (reducedMotion) tween(0) else tween(260),
        label = "healthFg"
    )

    val dotScale = if (health == BudgetHealth.OVERSPENDING && !reducedMotion) {
        val pulse = rememberInfiniteTransition(label = "overspendPulse")
        val scale by pulse.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dotScale"
        )
        scale
    } else {
        1f
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.5.dp, fg.copy(alpha = 0.22f)),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Budget status: $label"
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .clip(CircleShape)
                    .background(fg)
            )
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                },
                label = "healthLabel"
            ) { text ->
                Text(
                    text = text.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Minimalist Matte Bento Hero Card for remaining spending balance.
 * Replaces loud multi-color gradients with calm editorial typography and clean progress geometry.
 */
@Composable
fun BalanceHeroCard(
    metrics: CycleMetrics,
    currencyCode: String,
    onEditSavings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalExtraColors.current
    val hasCustomBg = LocalHasCustomBackground.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val heroBg = extra.heroStart.copy(alpha = if (hasCustomBg) 0.90f else 1f)
    val rawFraction = (metrics.spentPercentage / 100.0).toFloat().coerceIn(0f, 1f)
    val spentPct = metrics.spentPercentage.roundToInt().coerceIn(0, 999)

    val targetProgressBarColor = when (metrics.budgetHealth) {
        BudgetHealth.HEALTHY -> Color.White
        BudgetHealth.WARNING -> extra.warning
        BudgetHealth.OVERSPENDING -> extra.danger
    }
    val progressBarColor by animateColorAsState(
        targetValue = targetProgressBarColor,
        animationSpec = if (reducedMotion) tween(0) else tween(300),
        label = "heroProgressColor"
    )

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = heroBg,
        contentColor = Color.White,
        borderColor = Color.White.copy(alpha = if (hasCustomBg) 0.22f else 0.10f),
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BentoEyebrow(
                    text = "Remaining Spending Budget",
                    color = Color.White.copy(alpha = 0.68f)
                )
                HealthBadge(health = metrics.budgetHealth)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AnimatedCurrencyText(
                    amountMinor = metrics.remainingSpendingBudgetMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White
                )
                Text(
                    text = if (metrics.isCycleEnded) {
                        "Cycle completed · $spentPct% of budget spent"
                    } else {
                        "${metrics.remainingDays} day${if (metrics.remainingDays == 1) "" else "s"} left · $spentPct% of budget used"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            BentoProgressBar(
                progress = rawFraction,
                color = progressBarColor,
                trackColor = Color.White.copy(alpha = 0.16f),
                height = 4.dp
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = Color.White.copy(alpha = 0.14f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroFooterMetric(
                    label = "INCOME",
                    amountMinor = metrics.totalIncomeMinor,
                    currencyCode = currencyCode
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Edit planned savings",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEditSavings()
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "SAVINGS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    AnimatedCurrencyText(
                        amountMinor = metrics.plannedSavingsMinor,
                        currencyCode = currencyCode,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
                HeroFooterMetric(
                    label = "SPENT",
                    amountMinor = metrics.totalExpensesMinor,
                    currencyCode = currencyCode,
                    alignment = Alignment.End
                )
            }
        }
    }
}

@Composable
private fun HeroFooterMetric(
    label: String,
    amountMinor: Long,
    currencyCode: String,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.68f)
        )
        Spacer(modifier = Modifier.height(2.dp))
        AnimatedCurrencyText(
            amountMinor = amountMinor,
            currencyCode = currencyCode,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White
        )
    }
}

@Composable
fun WeeklySpendingBarChart(
    dailySpending: List<DailySpendingPoint>,
    currencyCode: String,
    modifier: Modifier = Modifier,
    dailyTargetMinor: Long? = null
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val maxAmount = remember(dailySpending, dailyTargetMinor) {
        max(1L, maxOf(dailySpending.maxOfOrNull { it.amountMinor } ?: 1L, dailyTargetMinor ?: 0L))
    }
    val today = remember { DateUtils.todayEpochDay() }
    val weekTotal = remember(dailySpending) { dailySpending.sumOf { it.amountMinor } }
    var selectedEpochDay by remember(dailySpending) { mutableStateOf<Long?>(null) }
    val selectedPoint = remember(selectedEpochDay, dailySpending) {
        dailySpending.firstOrNull { it.epochDay == selectedEpochDay }
    }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BentoEyebrow(text = "Weekly Rhythm")
                    Text(
                        text = "Daily Spending",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(50)
                ) {
                    AnimatedCurrencyText(
                        amountMinor = weekTotal,
                        currencyCode = currencyCode,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            AnimatedVisibility(visible = selectedPoint != null) {
                selectedPoint?.let { pt ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateUtils.formatRelativeDate(pt.epochDay),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = CurrencyFormatter.format(pt.amountMinor, currencyCode),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            val primaryColor = MaterialTheme.colorScheme.primary
            val mutedBarColor = primaryColor.copy(alpha = 0.34f)
            val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
            val targetLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
            val targetRatio = dailyTargetMinor?.takeIf { it > 0L }?.let {
                (it.toFloat() / maxAmount.toFloat()).coerceIn(0.05f, 1f)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
            ) {
                if (dailySpending.size > 7) {
                    LazyRow(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        itemsIndexed(
                            items = dailySpending,
                            key = { _, p -> p.epochDay }
                        ) { index, point ->
                            DailySpendingBarItem(
                                index = index,
                                point = point,
                                maxAmount = maxAmount,
                                isToday = point.epochDay == today,
                                isSelected = point.epochDay == selectedEpochDay,
                                currencyCode = currencyCode,
                                primaryColor = primaryColor,
                                mutedBarColor = mutedBarColor,
                                emptyBarColor = emptyBarColor,
                                targetRatio = targetRatio,
                                targetLineColor = targetLineColor,
                                reducedMotion = reducedMotion,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedEpochDay = if (selectedEpochDay == point.epochDay) null else point.epochDay
                                },
                                modifier = Modifier
                                    .width(42.dp)
                                    .fillMaxHeight()
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        dailySpending.forEachIndexed { index, point ->
                            DailySpendingBarItem(
                                index = index,
                                point = point,
                                maxAmount = maxAmount,
                                isToday = point.epochDay == today,
                                isSelected = point.epochDay == selectedEpochDay,
                                currencyCode = currencyCode,
                                primaryColor = primaryColor,
                                mutedBarColor = mutedBarColor,
                                emptyBarColor = emptyBarColor,
                                targetRatio = targetRatio,
                                targetLineColor = targetLineColor,
                                reducedMotion = reducedMotion,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedEpochDay = if (selectedEpochDay == point.epochDay) null else point.epochDay
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailySpendingBarItem(
    index: Int,
    point: DailySpendingPoint,
    maxAmount: Long,
    isToday: Boolean,
    isSelected: Boolean,
    currencyCode: String,
    primaryColor: Color,
    mutedBarColor: Color,
    emptyBarColor: Color,
    targetRatio: Float?,
    targetLineColor: Color,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetBarRatio = (point.amountMinor.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f)
    var entered by remember(point.epochDay) { mutableStateOf(reducedMotion) }
    LaunchedEffect(point.epochDay, reducedMotion) {
        if (!reducedMotion && !entered) {
            delay((index.coerceAtMost(10)) * 35L)
            entered = true
        }
    }
    val animatedRatio by animateFloatAsState(
        targetValue = if (entered) max(0.05f, targetBarRatio) else 0.05f,
        animationSpec = if (reducedMotion) tween(0) else tween(durationMillis = 440, easing = FastOutSlowInEasing),
        label = "bar_${point.epochDay}"
    )
    val barColor by animateColorAsState(
        targetValue = when {
            isSelected || isToday -> primaryColor
            point.amountMinor > 0L -> mutedBarColor
            else -> emptyBarColor
        },
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "barColor_${point.epochDay}"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Inspect ${point.dayLabel} spending",
                onClick = onClick
            )
    ) {
        if (point.amountMinor > 0L) {
            Text(
                text = CurrencyFormatter.formatCompact(point.amountMinor, currencyCode),
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected || isToday) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Spacer(modifier = Modifier.height(14.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(0.62f)
        ) {
            if (targetRatio != null) {
                val y = size.height * (1f - targetRatio)
                drawLine(
                    color = targetLineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
            }
            val barHeight = size.height * animatedRatio
            val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            drawRoundRect(
                color = barColor,
                topLeft = Offset(0f, size.height - barHeight),
                size = Size(size.width, barHeight),
                cornerRadius = corner
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = point.dayLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected || isToday) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (isToday) primaryColor else Color.Transparent)
        )
    }
}

@Composable
fun TransactionRow(
    item: TransactionWithCategory,
    currencyCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    inGroup: Boolean = false
) {
    val extra = LocalExtraColors.current
    val tx = item.transaction
    val cat = item.category
    val catColor = CategoryIconMapper.colorFor(cat.colorHex, MaterialTheme.colorScheme.primary)
    val isIncome = tx.type == TransactionType.INCOME

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SquircleIconBadge(
                icon = CategoryIconMapper.iconFor(cat.iconKey),
                tint = catColor,
                size = 34.dp,
                iconSize = 16.dp,
                contentDescription = cat.name
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title.ifBlank { cat.name },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${cat.name} · ${DateUtils.formatRelativeDate(tx.transactionDateEpochDay)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isIncome) {
                    CurrencyFormatter.format(tx.amountMinor, currencyCode, showPlusSign = true)
                } else {
                    "-${CurrencyFormatter.format(tx.amountMinor, currencyCode)}"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) extra.success else MaterialTheme.colorScheme.onSurface
            )
        }
    }

    if (inGroup) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
        ) {
            rowContent()
        }
    } else {
        Surface(
            onClick = onClick,
            color = cardContainerColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(0.75.dp, cardBorderColor()),
            modifier = modifier.fillMaxWidth()
        ) {
            rowContent()
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        SquircleIconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            size = 42.dp,
            iconSize = 20.dp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(modifier = Modifier.height(18.dp))
            action()
        }
    }
}

@Composable
fun AmountInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    supportingText: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            val filtered = input.filter { it.isDigit() || it == '.' }
            if (filtered.count { it == '.' } <= 1) {
                val dotIdx = filtered.indexOf('.')
                val capped = if (dotIdx >= 0 && filtered.length - dotIdx - 1 > 2) {
                    filtered.substring(0, dotIdx + 3)
                } else {
                    filtered
                }
                onValueChange(capped)
            }
        },
        label = { Text(label) },
        prefix = {
            Text(
                text = "$currencySymbol ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },
        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        singleLine = true,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = imeAction
        ),
        keyboardActions = keyboardActions,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = cardBorderColor(),
            focusedBorderColor = MaterialTheme.colorScheme.primary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "Confirm",
    dismissText: String = "Cancel",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val extra = LocalExtraColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            SquircleIconBadge(
                icon = if (isDestructive) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
                tint = if (isDestructive) extra.danger else MaterialTheme.colorScheme.primary,
                size = 44.dp,
                iconSize = 22.dp
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (isDestructive) extra.danger else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(confirmText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = if (dismissText.isNotBlank()) {
            {
                TextButton(onClick = onDismiss) {
                    Text(dismissText)
                }
            }
        } else null
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekWiseDatePickerDialog(
    initialEpochDay: Long,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialEpochDay * 86_400_000L)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val epochDay = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .toEpochDay()
                        onDateSelected(epochDay)
                    }
                    onDismiss()
                }
            ) { Text("OK", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = pickerState)
    }
}
