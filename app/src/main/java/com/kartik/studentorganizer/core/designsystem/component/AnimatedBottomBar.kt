package com.kartik.studentorganizer.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.util.MotionPrefs
import com.kartik.studentorganizer.core.util.rememberHaptics

@Immutable
data class BottomBarItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun AnimatedBottomBar(
    items: List<BottomBarItem>,
    currentRoute: String?,
    onSelect: (BottomBarItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.organizerColors
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val reducedMotion = remember { MotionPrefs.isReducedMotion(context) }
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 0.dp,
        shadowElevation = 22.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.glassBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                val interaction = remember(item.route) { MutableInteractionSource() }
                val iconScale by animateFloatAsState(
                    targetValue = if (selected || reducedMotion) 1f else 0.9f,
                    animationSpec = if (reducedMotion) snap() else spring(),
                    label = "bottomIconScale",
                )
                val pillColor by animateColorAsState(
                    targetValue = if (selected) colors.gradientStart.copy(alpha = 0.20f) else Color.Transparent,
                    animationSpec = if (reducedMotion) snap() else spring(),
                    label = "bottomPill",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = if (reducedMotion) snap() else spring(),
                    label = "bottomContent",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                        ) {
                            if (!selected) {
                                haptics.tap()
                                onSelect(item)
                            }
                        }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.label,
                        color = contentColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
