package com.weekwise.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import com.weekwise.app.domain.model.CornerStyle

fun shapesFor(cornerStyle: CornerStyle): Shapes = Shapes(
    extraSmall = RoundedCornerShape(cornerStyle.extraSmallDp.dp),
    small = RoundedCornerShape(cornerStyle.smallDp.dp),
    medium = RoundedCornerShape(cornerStyle.mediumDp.dp),
    large = RoundedCornerShape(cornerStyle.largeDp.dp),
    extraLarge = RoundedCornerShape(cornerStyle.extraLargeDp.dp)
)

val WeekWiseShapes = shapesFor(CornerStyle.BALANCED)
