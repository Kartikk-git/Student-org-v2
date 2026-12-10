package com.kartik.studentorganizer.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.designsystem.component.Avatar
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.component.SectionHeader
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.core.model.TaskPriority
import com.kartik.studentorganizer.core.util.TaskDates
import com.kartik.studentorganizer.feature.courses.courseTint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    displayName: String,
    repository: OrganizerRepository,
    onOpenProfile: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.factory(repository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    val firstName = displayName.trim().substringBefore(' ').ifBlank { "Student" }
    val colors = MaterialTheme.organizerColors

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = modifier.fillMaxSize(),
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${state.greeting},",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = firstName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.todayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Avatar(name = firstName, size = 44.dp, onClick = onOpenProfile)
            }
        }

        item {
            OverviewCard(
                courseCount = state.courseCount,
                taskCount = state.openTaskCount,
                noteCount = state.notesCount,
            )
        }

        item {
            SectionHeader(
                title = "Your courses",
                actionLabel = if (state.courseCount > 0) "See all" else null,
                onAction = onOpenCourses,
            )
        }

        if (state.courses.isEmpty()) {
            item {
                EmptyCoursesCard(onOpenCourses)
            }
        } else {
            items(state.courses, key = { it.id }) { course ->
                HomeCourseRow(course = course, onClick = onOpenCourses)
            }
        }

        item {
            SectionHeader(
                title = "Up next",
                actionLabel = if (state.openTaskCount > 0) "Open tasks" else null,
                onAction = onOpenTasks,
            )
        }

        if (state.upcoming.isEmpty()) {
            item {
                SimpleEmptyCard(
                    title = "Nothing on your plate",
                    text = "Add a task in the Tasks tab and its deadline will appear here.",
                    onClick = onOpenTasks,
                )
            }
        } else {
            item(key = "next-task") {
                NextTaskCard(
                    task = state.upcoming.first(),
                    overdueCount = state.overdueCount,
                    dueTodayCount = state.dueTodayCount,
                    onClick = onOpenTasks,
                )
            }
            items(state.upcoming.drop(1), key = { it.id }) { task ->
                UpcomingTaskRow(task = task, onClick = onOpenTasks)
            }
        }

        item {
            AttendanceCard(
                present = state.presentDays,
                absent = state.absentDays,
                percentage = state.attendancePercentage,
                todayAttendance = state.todayAttendance,
                streak = state.streakDays,
                onClick = onOpenCalendar,
            )
        }

        item {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.glass)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Everything on this screen comes from data stored on this device. " +
                        "Empty sections stay empty until you add something.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    }
}

@Composable
private fun OverviewCard(courseCount: Int, taskCount: Int, noteCount: Int) {
    GlassCard(contentPadding = PaddingValues(vertical = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            OverviewStat(courseCount, "Courses", Modifier.weight(1f))
            OverviewDivider()
            OverviewStat(taskCount, "Open tasks", Modifier.weight(1f))
            OverviewDivider()
            OverviewStat(noteCount, "Notes", Modifier.weight(1f))
        }
    }
}

@Composable
private fun OverviewStat(value: Int, label: String, modifier: Modifier) {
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
private fun OverviewDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun HomeCourseRow(course: HomeCourse, onClick: () -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val tint = courseTint(course.colorArgb, isDark = dark)

    GlassCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = course.code,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = course.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = courseSummaryLine(course),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun EmptyCoursesCard(onOpenCourses: () -> Unit) {
    val colors = MaterialTheme.organizerColors
    GlassCard(contentPadding = PaddingValues(20.dp)) {
        Box(
            modifier = Modifier
                .size(60.dp)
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
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Add your first course",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Your subjects anchor tasks, notes and attendance.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        GradientButton(
            text = "Open courses",
            onClick = onOpenCourses,
            leadingIcon = Icons.AutoMirrored.Rounded.MenuBook,
        )
    }
}

private fun courseSummaryLine(course: HomeCourse): String {
    val parts = mutableListOf<String>()
    if (course.openTaskCount > 0) {
        parts += if (course.openTaskCount == 1) "1 open task" else "${course.openTaskCount} open tasks"
    }
    if (course.noteCount > 0) {
        parts += if (course.noteCount == 1) "1 note" else "${course.noteCount} notes"
    }
    val nextDueAt = course.nextDueAt
    if (nextDueAt != null) {
        parts += TaskDates.label(nextDueAt)
    }
    return if (parts.isEmpty()) "No tasks or notes yet" else parts.joinToString(" · ")
}

@Composable
private fun NextTaskCard(
    task: HomeTask,
    overdueCount: Int,
    dueTodayCount: Int,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val bucket = TaskDates.bucket(task.dueAt)
    val tint = when (bucket) {
        TaskDates.Bucket.OVERDUE -> colors.danger
        TaskDates.Bucket.TODAY -> colors.warning
        else -> MaterialTheme.colorScheme.primary
    }

    GlassCard(onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "NEXT UP",
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.weight(1f))
            if (task.priority == TaskPriority.HIGH) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "High priority",
                    tint = colors.danger,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = task.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        val label = if (task.courseLabel.isBlank()) {
            TaskDates.label(task.dueAt)
        } else {
            "${task.courseLabel} · ${TaskDates.label(task.dueAt)}"
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (bucket == TaskDates.Bucket.OVERDUE) {
                colors.danger
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        if (overdueCount > 0 || dueTodayCount > 0) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (overdueCount > 0) {
                    AgendaCountPill(
                        text = if (overdueCount == 1) "1 overdue" else "$overdueCount overdue",
                        color = colors.danger,
                    )
                }
                if (dueTodayCount > 0) {
                    AgendaCountPill(
                        text = if (dueTodayCount == 1) "1 due today" else "$dueTodayCount due today",
                        color = colors.warning,
                    )
                }
            }
        }
    }
}

@Composable
private fun AgendaCountPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
private fun UpcomingTaskRow(task: HomeTask, onClick: () -> Unit) {
    val colors = MaterialTheme.organizerColors
    val bucket = TaskDates.bucket(task.dueAt)
    val tint = when (bucket) {
        TaskDates.Bucket.OVERDUE -> colors.danger
        TaskDates.Bucket.TODAY -> colors.warning
        else -> MaterialTheme.colorScheme.primary
    }
    GlassCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Assignment,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val label = if (task.courseLabel.isBlank()) {
                    TaskDates.label(task.dueAt)
                } else {
                    "${task.courseLabel} · ${TaskDates.label(task.dueAt)}"
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (bucket == TaskDates.Bucket.OVERDUE) {
                        colors.danger
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (task.priority == TaskPriority.HIGH) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "High priority",
                    tint = colors.danger,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SimpleEmptyCard(title: String, text: String, onClick: () -> Unit) {
    GlassCard(onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AttendanceCard(
    present: Int,
    absent: Int,
    percentage: Int?,
    todayAttendance: AttendanceStatus?,
    streak: Int,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val hasRecords = percentage != null

    GlassCard(onClick = onClick, contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "ATTENDANCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (hasRecords) "$percentage% present" else "Nothing recorded yet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = when (todayAttendance) {
                        AttendanceStatus.PRESENT -> "Today: present"
                        AttendanceStatus.ABSENT -> "Today: absent"
                        null -> "Today: not marked yet"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (todayAttendance) {
                        AttendanceStatus.PRESENT -> colors.success
                        AttendanceStatus.ABSENT -> colors.danger
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (hasRecords) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    AttendanceStat("Present", present, colors.success)
                    AttendanceStat("Absent", absent, colors.danger)
                }
            }
        }
        if (hasRecords) {
            Spacer(Modifier.height(14.dp))
            AttendanceBar(present = present, absent = absent)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = when {
                !hasRecords -> "Open Calendar and tap a day to mark attendance."
                streak > 0 -> (if (streak == 1) "1-day present streak going. " else
                    "$streak-day present streak going. ") +
                    "Keep it going from the Calendar tab."
                else -> "Mark today in Calendar to start a present streak."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AttendanceBar(present: Int, absent: Int) {
    val colors = MaterialTheme.organizerColors
    val marked = present + absent
    val fraction = if (marked == 0) 0f else present.toFloat() / marked.toFloat()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.danger.copy(alpha = 0.35f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(colors.success),
        )
    }
}

@Composable
private fun AttendanceStat(label: String, value: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleLarge,
            color = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
