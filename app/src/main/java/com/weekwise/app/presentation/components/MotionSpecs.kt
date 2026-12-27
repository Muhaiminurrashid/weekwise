package com.weekwise.app.presentation.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.weekwise.app.core.util.CurrencyFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

object WeekWiseMotion {
    const val TAB_FADE_MS = 180
    const val DRILL_MS = 250
    const val MODAL_MS = 270
    const val COUNT_MS = 460
    const val RING_MS = 650
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Smoothly animates between monetary values in minor units with tabular numerals.
 */
@Composable
fun AnimatedCurrencyText(
    amountMinor: Long,
    currencyCode: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    showDecimalsIfWhole: Boolean = false,
    showPlusSign: Boolean = false,
    maxLines: Int = 1
) {
    val reducedMotion = rememberReducedMotion()
    val animatable = remember { Animatable(amountMinor.toFloat()) }

    LaunchedEffect(amountMinor, reducedMotion) {
        if (reducedMotion) {
            animatable.snapTo(amountMinor.toFloat())
        } else {
            animatable.animateTo(
                targetValue = amountMinor.toFloat(),
                animationSpec = tween(
                    durationMillis = WeekWiseMotion.COUNT_MS,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val displayMinor = if (animatable.isRunning) {
        animatable.value.roundToLong()
    } else {
        amountMinor
    }

    Text(
        text = CurrencyFormatter.format(
            amountMinor = displayMinor,
            currencyCode = currencyCode,
            showDecimalsIfWhole = showDecimalsIfWhole,
            showPlusSign = showPlusSign
        ),
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Smooth Canvas circular progress ring with 0 -> target entrance animation.
 */
@Composable
fun AnimatedCircularProgressRing(
    progress: Float,
    color: Color,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    strokeWidth: Dp = 8.dp,
    modifier: Modifier = Modifier,
    centerContent: @Composable () -> Unit = {}
) {
    val reducedMotion = rememberReducedMotion()
    val clamped = progress.coerceIn(0f, 1f)
    var entered by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { entered = true }

    val animatedProgress by animateFloatAsState(
        targetValue = if (entered) clamped else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(WeekWiseMotion.RING_MS, easing = FastOutSlowInEasing),
        label = "circularProgressRing"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        centerContent()
    }
}

/**
 * Lightweight radial sparkle burst drawn on Canvas when a savings goal hits 100%.
 */
@Composable
fun GoalCelebrationOverlay(
    trigger: Boolean,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    if (!trigger || reducedMotion || colors.isEmpty()) return

    val progress = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
        )
    }

    if (progress.value >= 1f) return

    Canvas(modifier = modifier) {
        val t = progress.value
        val alpha = (1f - t).coerceIn(0f, 1f)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxRadius = minOf(size.width, size.height) * 0.48f
        val count = 14
        for (i in 0 until count) {
            val angle = (2.0 * PI * i) / count
            val r = maxRadius * (0.25f + 0.75f * t)
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            val dotRadius = (5.dp.toPx() * (1f - t * 0.6f)).coerceAtLeast(1.5f)
            drawCircle(
                color = colors[i % colors.size].copy(alpha = alpha),
                radius = dotRadius,
                center = Offset(x, y)
            )
        }
    }
}
