package com.kartik.studentorganizer.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.util.MotionPrefs

/**
 * Slow-moving warm glows behind every screen - a lamp over paper rather than a
 * neon aurora. It is intentionally cheap: one Canvas with three radial
 * gradients, animated by two floats at very low opacity.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val background = MaterialTheme.colorScheme.background
    val context = LocalContext.current
    val reducedMotion = remember { MotionPrefs.isReducedMotion(context) }

    val transition = rememberInfiniteTransition(label = "aurora")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "auroraDrift",
    )
    val driftTwo by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 31_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "auroraDriftTwo",
    )

    // With system animations off the glows stay at a fixed, calm position.
    val effectiveDrift = if (reducedMotion) 0.5f else drift
    val effectiveDriftTwo = if (reducedMotion) 0.5f else driftTwo

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawGlow(
                center = Offset(
                    x = size.width * (0.10f + 0.28f * effectiveDrift),
                    y = size.height * (0.12f + 0.10f * effectiveDrift),
                ),
                radius = size.minDimension * 0.78f,
                color = colors.glow,
                alpha = 0.16f,
            )
            drawGlow(
                center = Offset(
                    x = size.width * (0.92f - 0.22f * effectiveDriftTwo),
                    y = size.height * (0.34f + 0.08f * effectiveDriftTwo),
                ),
                radius = size.minDimension * 0.62f,
                color = colors.gradientEnd,
                alpha = 0.10f,
            )
            drawGlow(
                center = Offset(
                    x = size.width * (0.48f + 0.18f * effectiveDriftTwo),
                    y = size.height * (0.94f - 0.10f * effectiveDrift),
                ),
                radius = size.minDimension * 0.58f,
                color = colors.gradientStart,
                alpha = 0.08f,
            )
        }

        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1.0f to background.copy(alpha = 0.82f),
                    )
                )
        )

        content()
    }
}

private fun DrawScope.drawGlow(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
