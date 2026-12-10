package com.kartik.studentorganizer.feature.courses

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.component.GlassIconButton
import com.kartik.studentorganizer.core.designsystem.component.SectionHeader
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.util.DateUtils
import com.kartik.studentorganizer.core.util.TaskDates

@Composable
fun CourseDetailScreen(
    state: CourseDetailUiState,
    onBack: () -> Unit,
    onEdit: (Course) -> Unit,
    onDelete: () -> Unit,
) {
    val course = state.course
    if (course == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (state.isLoading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }

    val colors = MaterialTheme.organizerColors
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
                Spacer(Modifier.weight(1f))
                GlassIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = "Edit course",
                    onClick = { onEdit(course) },
                )
                Spacer(Modifier.width(10.dp))
                GlassIconButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Delete course",
                    tint = colors.danger,
                    onClick = { if (!state.isDeleting) confirmDelete = true },
                )
            }
        }

        item {
            CourseHero(course = course)
        }

        item {
            GlassCard(contentPadding = PaddingValues(vertical = 16.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    DetailStat(
                        value = state.assignments.size.toString(),
                        label = "Tasks",
                        modifier = Modifier.weight(1f),
                    )
                    DetailDivider()
                    DetailStat(
                        value = state.notes.size.toString(),
                        label = "Notes",
                        modifier = Modifier.weight(1f),
                    )
                    DetailDivider()
                    DetailStat(
                        value = DateUtils.formatShortDate(course.createdAt),
                        label = "Added",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Tasks (${state.assignments.size})")
        }

        if (state.assignments.isEmpty()) {
            item {
                EmptySection(
                    icon = Icons.AutoMirrored.Rounded.Assignment,
                    title = "No tasks linked yet",
                    text = "Add a task from the Tasks tab and link it to this course.",
                )
            }
        } else {
            items(state.assignments, key = { it.id }) { assignment ->
                AssignmentRow(assignment)
            }
        }

        item {
            SectionHeader(title = "Notes (${state.notes.size})")
        }

        if (state.notes.isEmpty()) {
            item {
                EmptySection(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    title = "No notes linked yet",
                    text = "Add a note from the Notes tab and link it to this course.",
                )
            }
        } else {
            items(state.notes, key = { it.id }) { note ->
                NoteRow(note)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this course?") },
            text = {
                Text(
                    "The course and any tasks or notes linked to it will be removed " +
                        "from this device. This can't be undone.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text(text = "Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(text = "Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun CourseHero(course: Course) {
    val base = Color(course.colorArgb)
    val deep = lerp(base, Color.Black, 0.3f)
    val white = Color.White

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(base, deep)))
                .padding(22.dp),
        ) {
            Column {
                Text(
                    text = "COURSE",
                    style = MaterialTheme.typography.labelSmall,
                    color = white.copy(alpha = 0.72f),
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = course.code,
                    style = MaterialTheme.typography.labelLarge,
                    color = white.copy(alpha = 0.86f),
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = course.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = white,
                )
                if (!course.instructor.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = course.instructor,
                        style = MaterialTheme.typography.bodyMedium,
                        color = white.copy(alpha = 0.82f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailStat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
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
private fun DetailDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun AssignmentRow(assignment: Assignment) {
    val colors = MaterialTheme.organizerColors
    val statusColor = when (assignment.status) {
        AssignmentStatus.PENDING -> colors.warning
        AssignmentStatus.IN_PROGRESS -> colors.info
        AssignmentStatus.COMPLETED -> colors.success
    }
    val statusLabel = when (assignment.status) {
        AssignmentStatus.PENDING -> "Pending"
        AssignmentStatus.IN_PROGRESS -> "In progress"
        AssignmentStatus.COMPLETED -> "Done"
    }
    val statusIcon = when (assignment.status) {
        AssignmentStatus.PENDING -> Icons.Rounded.Schedule
        AssignmentStatus.IN_PROGRESS -> Icons.Rounded.Autorenew
        AssignmentStatus.COMPLETED -> Icons.Rounded.CheckCircle
    }

    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = assignment.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (assignment.status == AssignmentStatus.COMPLETED) {
                        assignment.completedAt
                            ?.let { "Completed ${DateUtils.formatShortDate(it)}" }
                            ?: "Completed"
                    } else {
                        TaskDates.label(assignment.dueAt)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
            )
        }
    }
}

@Composable
private fun NoteRow(note: Note) {
    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note.content.isNotBlank()) {
                    Text(
                        text = note.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = buildString {
                        if (note.pinned) append("Pinned · ")
                        if (note.attachmentUri != null) append("File · ")
                        append("Updated ${DateUtils.formatShortDate(note.updatedAt)}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptySection(icon: ImageVector, title: String, text: String) {
    val colors = MaterialTheme.organizerColors
    GlassCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.glassBorder.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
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
