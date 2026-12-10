package com.kartik.studentorganizer.feature.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kartik.studentorganizer.BuildConfig
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import kotlinx.coroutines.delay

/** "1.0.0" -> "1.0" for the splash footer; the full version lives in Profile → About. */
private fun shortVersion(): String =
    BuildConfig.VERSION_NAME.split('.').take(2).joinToString(".")

@Composable
fun SplashScreen(onFinished: suspend () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1700)
        onFinished()
    }

    val colors = MaterialTheme.organizerColors
    val transition = rememberInfiniteTransition(label = "splash")
    val pulse by transition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "splashPulse",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "splashSpin",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(152.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val thin = 1.5.dp.toPx()
                    drawCircle(
                        color = colors.glassBorder,
                        radius = size.minDimension / 2f - thin,
                        style = Stroke(width = thin),
                    )
                    rotate(spin) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(
                                    colors.gradientStart,
                                    colors.gradientEnd,
                                    Color.Transparent,
                                )
                            ),
                            startAngle = 0f,
                            sweepAngle = 250f,
                            useCenter = false,
                            style = Stroke(width = thin * 1.8f, cap = StrokeCap.Round),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .graphicsLayer {
                            scaleX = pulse
                            scaleY = pulse
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.gradientStart,
                                    colors.gradientMiddle,
                                    colors.gradientEnd,
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = colors.onGradient,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }

            Spacer(Modifier.height(30.dp))

            Text(
                text = "Student",
                style = MaterialTheme.typography.displaySmall.copy(
                    brush = Brush.linearGradient(
                        listOf(colors.gradientStart, colors.gradientMiddle)
                    )
                ),
            )
            Text(
                text = "Organizer",
                style = MaterialTheme.typography.displaySmall.copy(
                    brush = Brush.linearGradient(
                        listOf(colors.gradientEnd, colors.gradientStart)
                    )
                ),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Plan. Track. Thrive.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                colors.gradientStart.copy(alpha = 0.35f + index * 0.2f)
                            ),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "v${shortVersion()} · on-device",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
