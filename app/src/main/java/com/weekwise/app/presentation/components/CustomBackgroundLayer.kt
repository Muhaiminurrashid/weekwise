package com.weekwise.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File

@Composable
fun CustomBackgroundLayer(
    backgroundFile: File,
    dimAlpha: Float,
    modifier: Modifier = Modifier
) {
    val bgColor = MaterialTheme.colorScheme.background
    val context = LocalContext.current
    val request = remember(backgroundFile, context) {
        ImageRequest.Builder(context)
            .data(backgroundFile)
            .crossfade(250)
            .build()
    }
    val topScrim = remember(bgColor) {
        Brush.verticalGradient(colors = listOf(bgColor.copy(alpha = 0.55f), Color.Transparent))
    }
    val bottomScrim = remember(bgColor) {
        Brush.verticalGradient(colors = listOf(Color.Transparent, bgColor.copy(alpha = 0.45f)))
    }

    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(color = bgColor.copy(alpha = dimAlpha.coerceIn(0.15f, 0.90f)))
                }
        )
        // Subtle top and bottom scrims so system bar icons remain legible at low dim settings.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .align(Alignment.TopCenter)
                .background(topScrim)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                .align(Alignment.BottomCenter)
                .background(bottomScrim)
        )
    }
}
