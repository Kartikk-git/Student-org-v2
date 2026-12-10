package com.kartik.studentorganizer.feature.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.util.rememberHaptics
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val chips: List<Pair<String, ImageVector>>,
    val accent: Color,
    val gradient: List<Color>,
)

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val colors = MaterialTheme.organizerColors
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()

    val pages = listOf(
        OnboardingPage(
            title = "Everything in\none calm place",
            subtitle = "Courses, notes, tasks and attendance — no more jumping between five apps.",
            icon = Icons.Rounded.School,
            chips = listOf(
                "Courses" to Icons.Rounded.School,
                "Notes" to Icons.Rounded.EditNote,
            ),
            accent = colors.gradientStart,
            gradient = listOf(colors.gradientStart, colors.gradientMiddle),
        ),
        OnboardingPage(
            title = "See your week\nbefore it starts",
            subtitle = "A calendar that turns classes, deadlines and events into a clear plan.",
            icon = Icons.Rounded.CalendarMonth,
            chips = listOf(
                "Calendar" to Icons.Rounded.CalendarMonth,
                "Deadlines" to Icons.Rounded.TaskAlt,
            ),
            accent = colors.gradientEnd,
            gradient = listOf(colors.gradientEnd, colors.gradientStart),
        ),
        OnboardingPage(
            title = "Build momentum,\none day at a time",
            subtitle = "Tiny check-ins, visual progress and gentle nudges keep the semester moving.",
            icon = Icons.Rounded.AutoAwesome,
            chips = listOf(
                "Attendance" to Icons.Rounded.CheckCircle,
                "Progress" to Icons.Rounded.AutoAwesome,
            ),
            accent = colors.warning,
            gradient = listOf(colors.warning, colors.gradientMiddle),
        ),
    )

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val isLastPage = pagerState.currentPage == pages.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = {
                    haptics.tap()
                    onFinished()
                },
            ) {
                Text(
                    text = "Skip",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 22.dp),
            pageSpacing = 16.dp,
        ) { index ->
            OnboardingPageContent(page = pages[index])
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pages.indices.forEach { index ->
                val selected = pagerState.currentPage == index
                val width by animateDpAsState(
                    targetValue = if (selected) 28.dp else 8.dp,
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    label = "indicatorWidth",
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(width)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) {
                                Brush.horizontalGradient(
                                    listOf(colors.gradientStart, colors.gradientEnd)
                                )
                            } else {
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                                    )
                                )
                            }
                        ),
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 22.dp),
        ) {
            GradientButton(
                text = if (isLastPage) "Get started" else "Continue",
                onClick = {
                    haptics.confirm()
                    if (isLastPage) {
                        onFinished()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
            )
            TextButton(
                onClick = {
                    haptics.tap()
                    onFinished()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "I already have an account",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun OnboardingPageContent(page: OnboardingPage) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        OnboardingArtwork(
            page = page,
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp),
        )

        Spacer(Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            page.chips.forEach { (label, icon) ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.organizerColors.glass)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.organizerColors.glassBorder,
                            shape = RoundedCornerShape(50),
                        )
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = page.accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = page.subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OnboardingArtwork(
    page: OnboardingPage,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.organizerColors
    val transition = rememberInfiniteTransition(label = "onboardingArt")
    val float by transition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "artFloat",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val centerPoint = center
            val maxRadius = size.minDimension * 0.43f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(page.accent.copy(alpha = 0.24f), Color.Transparent),
                    center = centerPoint,
                    radius = maxRadius,
                ),
                radius = maxRadius,
                center = centerPoint,
            )
            drawCircle(
                color = page.accent.copy(alpha = 0.32f),
                radius = size.minDimension * 0.32f,
                center = centerPoint,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = page.accent.copy(alpha = 0.12f),
                radius = size.minDimension * 0.40f,
                center = centerPoint,
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        Box(
            modifier = Modifier
                .size(116.dp)
                .graphicsLayer { translationY = float }
                .clip(CircleShape)
                .background(Brush.linearGradient(page.gradient)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                tint = colors.onGradient,
                modifier = Modifier.size(52.dp),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 14.dp, y = 34.dp)
                .graphicsLayer { translationY = float * 0.6f }
                .clip(RoundedCornerShape(50))
                .background(colors.glassStrong)
                .border(1.dp, colors.glassBorder, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = colors.success,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "On track",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-14).dp, y = (-34).dp)
                .graphicsLayer { translationY = -float * 0.6f }
                .clip(RoundedCornerShape(50))
                .background(colors.glassStrong)
                .border(1.dp, colors.glassBorder, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = colors.info,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "This week",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}
