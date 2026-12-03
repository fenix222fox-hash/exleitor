package com.buddyapps.ehreader.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Placeholder de carregamento próprio (sem biblioteca de terceiros).
 * Usado no rodapé de paginação e nos cards enquanto as capas carregam.
 */
fun Modifier.placeholderShimmer(
    visible: Boolean,
    shape: Shape = RoundedCornerShape(12.dp),
    color: Color = Color.Gray
): Modifier = composed {
    if (!visible) return@composed this

    val transition = rememberInfiniteTransition(label = "placeholder")
    val alpha by transition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "placeholderAlpha"
    )

    drawBehind {
        drawPlaceholder(shape = shape, color = color.copy(alpha = alpha))
    }
}

private fun DrawScope.drawPlaceholder(shape: Shape, color: Color) {
    drawOutline(
        outline = shape.createOutline(
            size = Size(size.width, size.height),
            layoutDirection = LayoutDirection.Ltr,
            density = this
        ),
        color = color
    )
}
