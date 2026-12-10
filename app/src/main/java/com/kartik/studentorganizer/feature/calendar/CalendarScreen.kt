package com.kartik.studentorganizer.feature.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.component.GlassIconButton
import com.kartik.studentorganizer.core.designsystem.component.SectionHeader
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.core.model.TaskPriority
import com.kartik.studentorganizer.core.util.rememberHaptics
import com.kartik.studentorganizer.feature.courses.courseTint
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

private const val CENTER_PAGE = 1200
private const val PAGE_COUNT = CENTER_PAGE * 2 + 1

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarScreen(
    repository: OrganizerRepository,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: CalendarViewModel = viewModel(
        factory = CalendarViewModel.factory(repository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    val anchorMonth = remember { YearMonth.now() }
    val pagerState = rememberPagerState(initialPage = CENTER_PAGE) { PAGE_COUNT }
    fun monthForPage(page: Int): YearMonth = anchorMonth.plusMonths((page - CENTER_PAGE).toLong())

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CalendarEvent.Message -> onMessage(event.text)
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            viewModel.onVisibleMonth(monthForPage(page))
        }
    }

    var pendingClearDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val today = LocalDate.now()
    val showingToday = state.visibleMonth == YearMonth.from(today) &&
        state.selectedDate == today

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Calendar",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Days, deadlines and showing up.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.streakDays > 0) {
                    StreakPill(state.streakDays)
                }
            }
        }

        item {
            GlassCard(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = CalendarMath.monthLabel(state.visibleMonth),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous month",
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    GlassIconButton(
                        icon = Icons.Rounded.ChevronRight,
                        contentDescription = "Next month",
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { day ->
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                ) { page ->
                    MonthGrid(
                        month = monthForPage(page),
                        selectedDate = state.selectedDate,
                        today = today,
                        attendanceByDay = state.attendanceByDay,
                        taskCountsByDay = state.taskCountsByDay,
                        onSelect = viewModel::selectDate,
                        onLongPressClear = { date -> pendingClearDay = date.toEpochDay() },
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Present ${state.monthPresent} · Absent ${state.monthAbsent}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LegendDot(color = MaterialTheme.organizerColors.success, label = "Present")
                        LegendDot(color = MaterialTheme.organizerColors.danger, label = "Absent")
                        LegendDot(color = MaterialTheme.colorScheme.primary, label = "Task due")
                    }
                    if (!showingToday) {
                        Spacer(Modifier.width(6.dp))
                        TextButton(
                            onClick = {
                                haptics.tap()
                                viewModel.goToToday()
                                scope.launch { pagerState.animateScrollToPage(CENTER_PAGE) }
                            },
                        ) {
                            Text("Today")
                        }
                    }
                }
            }
        }

        item {
            SelectedDayCard(
                date = state.selectedDate,
                attendance = state.selectedAttendance,
                onCycle = {
                    haptics.confirm()
                    viewModel.cycleSelectedAttendance()
                },
            )
        }

        when {
            state.isLoading -> item { LoadingCard("Loading your calendar…") }

            else -> {
                item {
                    SectionHeader(title = "Agenda · ${state.agenda.size}")
                }
                if (state.agenda.isEmpty()) {
                    item { EmptyAgendaCard() }
                } else {
                    items(state.agenda, key = { it.id }) { task ->
                        AgendaTaskRow(task = task)
                    }
                }
                item {
                    Text(
                        text = "Swipe the month to move around. Tap the attendance button " +
                            "to cycle Present → Absent → clear; long-press a marked day " +
                            "to clear it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }

    pendingClearDay?.let { epochDay ->
        val date = LocalDate.ofEpochDay(epochDay)
        AlertDialog(
            onDismissRequest = { pendingClearDay = null },
            title = { Text("Clear attendance?") },
            text = {
                Text("This removes the attendance mark for ${CalendarMath.dayLabel(date)}.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingClearDay = null
                        viewModel.clearAttendance(date)
                        onMessage("Attendance cleared.")
                    },
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearDay = null }) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    attendanceByDay: Map<Long, AttendanceStatus>,
    taskCountsByDay: Map<Long, Int>,
    onSelect: (LocalDate) -> Unit,
    onLongPressClear: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val haptics = rememberHaptics()
    val cells = CalendarMath.cells(month)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    if (date == null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                        )
                    } else {
                        val attendance = attendanceByDay[date.toEpochDay()]
                        val taskCount = taskCountsByDay[date.toEpochDay()] ?: 0
                        val isSelected = date == selectedDate
                        val isToday = date == today

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = {
                                        haptics.tap()
                                        onSelect(date)
                                    },
                                    onLongClick = {
                                        if (attendance != null) {
                                            haptics.confirm()
                                            onLongPressClear(date)
                                        } else {
                                            haptics.tap()
                                            onSelect(date)
                                        }
                                    },
                                )
                                .semantics {
                                    contentDescription = buildString {
                                        append(CalendarMath.dayLabel(date))
                                        when (attendance) {
                                            AttendanceStatus.PRESENT -> append(", present")
                                            AttendanceStatus.ABSENT -> append(", absent")
                                            null -> Unit
                                        }
                                        if (taskCount > 0) {
                                            append(
                                                if (taskCount == 1) ", 1 task due"
                                                else ", $taskCount tasks due",
                                            )
                                        }
                                        if (isToday) append(", today")
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .then(
                                            when {
                                                isSelected -> Modifier.background(
                                                    MaterialTheme.colorScheme.primary,
                                                )

                                                isToday -> Modifier.border(
                                                    width = 1.5.dp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = CircleShape,
                                                )

                                                else -> Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onBackground
                                        },
                                        fontWeight = if (isSelected || isToday) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        },
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.height(6.dp),
                                ) {
                                    if (attendance != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (attendance == AttendanceStatus.PRESENT) {
                                                        colors.success
                                                    } else {
                                                        colors.danger
                                                    },
                                                ),
                                        )
                                    }
                                    if (taskCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StreakPill(days: Int) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Whatshot,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = if (days == 1) "1-day streak" else "$days-day streak",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun SelectedDayCard(
    date: LocalDate,
    attendance: AttendanceStatus?,
    onCycle: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors

    GlassCard(contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = CalendarMath.dayLabel(date),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = when (attendance) {
                        AttendanceStatus.PRESENT -> "Marked present"
                        AttendanceStatus.ABSENT -> "Marked absent"
                        null -> "Not marked yet"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (attendance) {
                        AttendanceStatus.PRESENT -> colors.success
                        AttendanceStatus.ABSENT -> colors.danger
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            AttendanceCycleButton(attendance = attendance, onClick = onCycle)
        }
    }
}

@Composable
private fun AttendanceCycleButton(
    attendance: AttendanceStatus?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val haptics = rememberHaptics()
    val (label, icon, background, foreground) = when (attendance) {
        null -> Quad(
            "Mark present",
            Icons.Rounded.Check,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )

        AttendanceStatus.PRESENT -> Quad(
            "Mark absent",
            Icons.Rounded.Close,
            colors.success.copy(alpha = 0.16f),
            colors.success,
        )

        AttendanceStatus.ABSENT -> Quad(
            "Clear mark",
            Icons.Rounded.Check,
            colors.danger.copy(alpha = 0.12f),
            colors.danger,
        )
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .combinedClickable(onClick = {
                haptics.tap()
                onClick()
            })
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = foreground,
        )
    }
}

private data class Quad(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val background: Color,
    val foreground: Color,
)

@Composable
private fun EmptyAgendaCard() {
    GlassCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.EventBusy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "No tasks due this day",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Deadlines from the Tasks tab will show up here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AgendaTaskRow(task: AgendaTaskUi) {
    val colors = MaterialTheme.organizerColors
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val assignment = task.assignment
    val (tint, label, icon) = when (assignment.status) {
        AssignmentStatus.PENDING -> Triple(colors.warning, "Pending", Icons.Rounded.Schedule)
        AssignmentStatus.IN_PROGRESS -> Triple(colors.info, "In progress", Icons.Rounded.Autorenew)
        AssignmentStatus.COMPLETED -> Triple(colors.success, "Done", Icons.Rounded.CheckCircle)
    }

    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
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
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (task.courseCode != null && task.courseColorArgb != null) {
                        CourseTag(
                            code = task.courseCode,
                            color = courseTint(task.courseColorArgb, isDark = dark),
                        )
                    }
                    Text(
                        text = task.dueLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (task.completed) {
                            colors.success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            if (assignment.priority == TaskPriority.HIGH) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "High priority",
                    tint = colors.danger,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
            )
        }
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
private fun LoadingCard(message: String) {
    GlassCard(contentPadding = PaddingValues(20.dp)) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
