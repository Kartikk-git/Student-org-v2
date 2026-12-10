package com.kartik.studentorganizer.feature.courses

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.util.DateUtils
import com.kartik.studentorganizer.core.util.rememberHaptics

private object CourseRoutes {
    const val List = "courses/list"
    const val DetailPattern = "courses/detail/{courseId}"
    const val CourseIdArg = "courseId"

    fun detail(courseId: Long): String = "courses/detail/$courseId"
}

@Composable
fun CoursesScreen(
    repository: OrganizerRepository,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val viewModel: CoursesViewModel = viewModel(
        factory = CoursesViewModel.factory(repository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CourseEvent.Message -> onMessage(event.text)
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = CourseRoutes.List,
        modifier = modifier.fillMaxSize(),
        enterTransition = { fadeIn(animationSpec = tween(220)) },
        exitTransition = { fadeOut(animationSpec = tween(140)) },
        popEnterTransition = { fadeIn(animationSpec = tween(220)) },
        popExitTransition = { fadeOut(animationSpec = tween(140)) },
    ) {
        composable(CourseRoutes.List) {
            CourseListScreen(
                state = state,
                onAdd = viewModel::openCreate,
                onOpen = { courseId ->
                    navController.navigate(CourseRoutes.detail(courseId))
                },
            )
        }

        composable(
            route = CourseRoutes.DetailPattern,
            arguments = listOf(
                navArgument(CourseRoutes.CourseIdArg) { type = NavType.LongType },
            ),
        ) { entry ->
            val courseId = entry.arguments?.getLong(CourseRoutes.CourseIdArg) ?: 0L
            val detailViewModel: CourseDetailViewModel = viewModel(
                factory = CourseDetailViewModel.factory(repository, courseId),
            )
            val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(detailViewModel) {
                detailViewModel.events.collect { event ->
                    when (event) {
                        CourseDetailEvent.Deleted -> {
                            onMessage("Course deleted.")
                            navController.popBackStack()
                        }

                        CourseDetailEvent.DeleteFailed -> onMessage(
                            "Couldn't delete this course. Please try again.",
                        )
                    }
                }
            }

            CourseDetailScreen(
                state = detailState,
                onBack = { navController.popBackStack() },
                onEdit = viewModel::openEdit,
                onDelete = detailViewModel::delete,
            )
        }
    }

    if (state.editor.isVisible) {
        CourseEditorSheet(
            editor = state.editor,
            onCodeChange = viewModel::onCodeChange,
            onNameChange = viewModel::onNameChange,
            onInstructorChange = viewModel::onInstructorChange,
            onColorChange = viewModel::onColorChange,
            onDismiss = viewModel::dismissEditor,
            onSave = viewModel::save,
        )
    }
}

@Composable
private fun CourseListScreen(
    state: CoursesUiState,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = 110.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Courses",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Your subjects, in one place.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.courseCount > 0) {
                        CountPill(state.courseCount)
                    }
                }
            }

            if (state.isLoading) {
                item { LoadingCard("Loading your courses…") }
            } else if (state.cards.isEmpty()) {
                item {
                    EmptyCoursesCard(onAdd = onAdd)
                }
            } else {
                item {
                    SummaryCard(
                        courseCount = state.courseCount,
                        taskCount = state.taskCount,
                        noteCount = state.noteCount,
                    )
                }

                items(state.cards, key = { it.id }) { card ->
                    CourseCard(card = card, onClick = { onOpen(card.id) })
                }

                item {
                    Text(
                        text = "Tap a course to see its tasks and notes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }

        if (!state.isLoading && state.cards.isNotEmpty()) {
            AddCourseButton(
                onClick = onAdd,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 22.dp),
            )
        }
    }
}

@Composable
private fun CountPill(count: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text = if (count == 1) "1 subject" else "$count subjects",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun SummaryCard(
    courseCount: Int,
    taskCount: Int,
    noteCount: Int,
) {
    GlassCard(contentPadding = PaddingValues(vertical = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            SummaryStat(courseCount, "Courses", Modifier.weight(1f))
            SummaryDivider()
            SummaryStat(taskCount, "Tasks", Modifier.weight(1f))
            SummaryDivider()
            SummaryStat(noteCount, "Notes", Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryStat(value: Int, label: String, modifier: Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SummaryDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun CourseCard(
    card: CourseCardUi,
    onClick: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val tint = courseTint(card.colorArgb, isDark = dark)

    GlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(tint),
            )
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = card.code,
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = card.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!card.instructor.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = card.instructor,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (card.taskCount > 0) {
                        MetaPill(
                            icon = Icons.AutoMirrored.Rounded.Assignment,
                            text = plural(card.taskCount, "task"),
                        )
                    }
                    if (card.noteCount > 0) {
                        MetaPill(
                            icon = Icons.Rounded.EditNote,
                            text = plural(card.noteCount, "note"),
                        )
                    }
                    if (card.taskCount == 0 && card.noteCount == 0) {
                        Text(
                            text = "No links yet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Added ${DateUtils.formatShortDate(card.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaPill(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyCoursesCard(onAdd: () -> Unit) {
    val colors = MaterialTheme.organizerColors

    GlassCard(contentPadding = PaddingValues(24.dp)) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(colors.gradientStart, colors.gradientMiddle, colors.gradientEnd),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = colors.onGradient,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Start with a course",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Add the subjects you're studying this semester. " +
                "Tasks and notes will attach to them.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        GradientButton(
            text = "Add your first course",
            onClick = onAdd,
            leadingIcon = Icons.Rounded.Add,
        )
    }
}

@Composable
private fun LoadingCard(message: String) {
    GlassCard(contentPadding = PaddingValues(20.dp)) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AddCourseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.organizerColors
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(60.dp)
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(colors.gradientStart, colors.gradientEnd),
                ),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                haptics.confirm()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Add course",
            tint = colors.onGradient,
            modifier = Modifier.size(26.dp),
        )
    }
}

internal fun plural(count: Int, singular: String): String =
    if (count == 1) "1 $singular" else "$count ${singular}s"
