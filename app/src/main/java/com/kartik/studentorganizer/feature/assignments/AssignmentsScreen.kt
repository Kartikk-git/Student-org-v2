package com.kartik.studentorganizer.feature.assignments

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.notifications.ReminderScheduler
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.component.SectionHeader
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.TaskPriority
import com.kartik.studentorganizer.core.util.TaskDates
import com.kartik.studentorganizer.core.util.rememberHaptics
import com.kartik.studentorganizer.feature.courses.courseTint

@Composable
fun AssignmentsScreen(
    repository: OrganizerRepository,
    reminderScheduler: ReminderScheduler,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: AssignmentsViewModel = viewModel(
        factory = AssignmentsViewModel.factory(repository, reminderScheduler),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is TaskEvent.Message -> onMessage(event.text)
            }
        }
    }

    AssignmentsContent(
        state = state,
        onFilterChange = viewModel::setFilter,
        onAdd = viewModel::openCreate,
        onEdit = { viewModel.openEdit(it.assignment) },
        onToggle = viewModel::toggleStatus,
        modifier = modifier,
    )

    if (state.editor.isVisible) {
        TaskEditorSheet(
            editor = state.editor,
            courses = state.courses,
            onTitleChange = viewModel::onTitleChange,
            onDescriptionChange = viewModel::onDescriptionChange,
            onDueDateChange = viewModel::onDueDateChange,
            onCourseChange = viewModel::onCourseChange,
            onPriorityChange = viewModel::onPriorityChange,
            onDismiss = viewModel::dismissEditor,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
        )
    }
}

@Composable
private fun AssignmentsContent(
    state: AssignmentsUiState,
    onFilterChange: (TaskFilter) -> Unit,
    onAdd: () -> Unit,
    onEdit: (TaskRowUi) -> Unit,
    onToggle: (TaskRowUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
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
                            text = "Tasks",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Deadlines, without the dread.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.totalCount > 0) {
                        OpenCountPill(state.openCount)
                    }
                }
            }

            item {
                FilterRow(
                    selected = state.filter,
                    allCount = state.totalCount,
                    openCount = state.openCount,
                    doneCount = state.doneCount,
                    onSelect = onFilterChange,
                )
            }

            when {
                state.isLoading -> item { LoadingCard("Loading your tasks…") }

                state.totalCount == 0 -> item { EmptyTasksCard(onAdd = onAdd) }

                else -> {
                    if (state.overdueCount > 0 && state.filter != TaskFilter.DONE) {
                        item { OverdueBanner(count = state.overdueCount) }
                    }

                    if (state.sections.isEmpty()) {
                        item { FilterEmptyCard(filter = state.filter) }
                    } else {
                        state.sections.forEach { section ->
                            item(key = "section-${section.key}") {
                                SectionHeader(
                                    title = "${section.title} · ${section.tasks.size}",
                                )
                            }
                            items(section.tasks, key = { it.id }) { task ->
                                TaskCard(
                                    row = task,
                                    onToggle = { onToggle(task) },
                                    onEdit = { onEdit(task) },
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Tap a task to edit it. Completed tasks collect at the bottom.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }

        if (!state.isLoading && state.totalCount > 0) {
            AddTaskButton(
                onClick = onAdd,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 22.dp),
            )
        }
    }
}

@Composable
private fun OpenCountPill(count: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text = if (count == 1) "1 open" else "$count open",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun FilterRow(
    selected: TaskFilter,
    allCount: Int,
    openCount: Int,
    doneCount: Int,
    onSelect: (TaskFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TaskFilter.entries.forEach { filter ->
            val count = when (filter) {
                TaskFilter.ALL -> allCount
                TaskFilter.OPEN -> openCount
                TaskFilter.DONE -> doneCount
            }
            FilterPill(
                text = "${filter.label} · $count",
                selected = selected == filter,
                onClick = { onSelect(filter) },
            )
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()

    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(50),
            )
            .clickable {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun OverdueBanner(count: Int) {
    val colors = MaterialTheme.organizerColors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.danger.copy(alpha = 0.09f))
            .border(
                width = 1.dp,
                color = colors.danger.copy(alpha = 0.28f),
                shape = RoundedCornerShape(16.dp),
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = colors.danger,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = if (count == 1) "1 task is overdue" else "$count tasks are overdue",
                style = MaterialTheme.typography.titleSmall,
                color = colors.danger,
            )
            Text(
                text = "They stay at the top until you mark them done.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TaskCard(
    row: TaskRowUi,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val titleAlpha by animateFloatAsState(
        targetValue = if (row.completed) 0.5f else 1f,
        animationSpec = spring(stiffness = 700f),
        label = "taskTitleAlpha",
    )
    val dueColor = when {
        row.completed -> colors.success
        row.bucket == TaskDates.Bucket.OVERDUE -> colors.danger
        row.bucket == TaskDates.Bucket.TODAY -> colors.warning
        row.bucket == TaskDates.Bucket.TOMORROW -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    GlassCard(
        onClick = onEdit,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TaskCheck(
                completed = row.completed,
                onToggle = onToggle,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = titleAlpha),
                        textDecoration = if (row.completed) {
                            TextDecoration.LineThrough
                        } else {
                            null
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (row.assignment.priority != TaskPriority.NORMAL) {
                        Spacer(Modifier.width(8.dp))
                        PriorityPill(priority = row.assignment.priority)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (row.courseCode != null && row.courseColorArgb != null) {
                        CourseTag(
                            code = row.courseCode,
                            color = courseTint(row.courseColorArgb, isDark = dark),
                        )
                    }
                    Text(
                        text = row.dueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = dueColor,
                    )
                }
                if (!row.completed && row.assignment.description.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = row.assignment.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PriorityPill(priority: TaskPriority) {
    val color = when (priority) {
        TaskPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
        TaskPriority.NORMAL -> MaterialTheme.colorScheme.primary
        TaskPriority.HIGH -> MaterialTheme.organizerColors.danger
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Flag,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(10.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (priority == TaskPriority.HIGH) "High" else "Low",
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
private fun CourseTag(code: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (code.length > 1) 0.6.sp else 0.sp,
        )
    }
}

@Composable
private fun TaskCheck(
    completed: Boolean,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val checkColor = if (dark) Color(0xFF161616) else Color.White
    val success = colors.success
    val ringColor = if (completed) {
        success
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }
    val progress by animateFloatAsState(
        targetValue = if (completed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "taskCheck",
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                haptics.confirm()
                onToggle()
            }
            .semantics {
                contentDescription = if (completed) {
                    "Mark task as not done"
                } else {
                    "Mark task as done"
                }
                role = Role.Checkbox
                stateDescription = if (completed) "Completed" else "Not completed"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(26.dp)) {
            val stroke = 2.dp.toPx()
            val radius = size.minDimension / 2 - stroke / 2
            drawCircle(
                color = ringColor,
                radius = radius,
                style = Stroke(width = stroke),
            )

            if (progress > 0.01f) {
                drawCircle(
                    color = success,
                    radius = radius * progress,
                )

                val start = Offset(size.width * 0.27f, size.height * 0.52f)
                val elbow = Offset(size.width * 0.44f, size.height * 0.69f)
                val end = Offset(size.width * 0.75f, size.height * 0.33f)
                val checkStroke = 2.4.dp.toPx()

                if (progress < 0.5f) {
                    val fraction = progress / 0.5f
                    drawLine(
                        color = checkColor,
                        start = start,
                        end = Offset(
                            lerp(start.x, elbow.x, fraction),
                            lerp(start.y, elbow.y, fraction),
                        ),
                        strokeWidth = checkStroke,
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawLine(
                        color = checkColor,
                        start = start,
                        end = elbow,
                        strokeWidth = checkStroke,
                        cap = StrokeCap.Round,
                    )
                    val fraction = (progress - 0.5f) / 0.5f
                    drawLine(
                        color = checkColor,
                        start = elbow,
                        end = Offset(
                            lerp(elbow.x, end.x, fraction),
                            lerp(elbow.y, end.y, fraction),
                        ),
                        strokeWidth = checkStroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTasksCard(onAdd: () -> Unit) {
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
                imageVector = Icons.AutoMirrored.Rounded.Assignment,
                contentDescription = null,
                tint = colors.onGradient,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Start with a task",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Add the first thing you need to finish. Give it a due date, link a " +
                "course if you like, and it will show up here and on Home.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        GradientButton(
            text = "Add your first task",
            onClick = onAdd,
            leadingIcon = Icons.Rounded.Add,
        )
    }
}

@Composable
private fun FilterEmptyCard(filter: TaskFilter) {
    val (title, text) = when (filter) {
        TaskFilter.OPEN -> "Nothing left to do" to
            "Every task is done. Add a new one when something comes up."

        TaskFilter.DONE -> "No completed tasks yet" to
            "Tick a task off and it will collect here."

        TaskFilter.ALL -> "No tasks yet" to
            "Add a task to see it grouped by its due date."
    }

    GlassCard(contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.organizerColors.success,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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
private fun AddTaskButton(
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
            contentDescription = "Add task",
            tint = colors.onGradient,
            modifier = Modifier.size(26.dp),
        )
    }
}
