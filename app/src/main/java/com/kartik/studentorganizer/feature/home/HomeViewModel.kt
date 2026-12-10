package com.kartik.studentorganizer.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.core.model.TaskPriority
import com.kartik.studentorganizer.core.util.DateUtils
import com.kartik.studentorganizer.feature.calendar.CalendarMath
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class HomeCourse(
    val id: Long,
    val code: String,
    val name: String,
    val colorArgb: Int,
    val openTaskCount: Int,
    val noteCount: Int,
    val nextTaskTitle: String?,
    val nextDueAt: Long?,
)

@Immutable
data class HomeTask(
    val id: Long,
    val title: String,
    val courseLabel: String,
    val dueAt: Long,
    val priority: TaskPriority,
)

@Immutable
data class HomeUiState(
    val greeting: String = "",
    val todayLabel: String = "",
    val courses: List<HomeCourse> = emptyList(),
    val upcoming: List<HomeTask> = emptyList(),
    val nextTask: HomeTask? = null,
    val overdueCount: Int = 0,
    val dueTodayCount: Int = 0,
    val courseCount: Int = 0,
    val openTaskCount: Int = 0,
    val notesCount: Int = 0,
    val presentDays: Int = 0,
    val absentDays: Int = 0,
    val attendancePercentage: Int? = null,
    val todayAttendance: AttendanceStatus? = null,
    val streakDays: Int = 0,
    val isLoading: Boolean = true,
)

/**
 * The home dashboard reads only what is actually stored. Until a feature has rows,
 * its section shows a real empty state instead of sample numbers.
 *
 * The same four Room Flows feed every section, so a change made in another tab
 * appears here as soon as the user returns — no extra queries are issued.
 * Pull-to-refresh only bumps [refreshTick], which recomputes the same cached
 * emissions (this is what rolls the greeting/today/streak over at midnight).
 */
class HomeViewModel(
    repository: OrganizerRepository,
) : ViewModel() {

    private val refreshTick = MutableStateFlow(0)
    private val refreshing = MutableStateFlow(false)

    /** True only while a user-initiated pull-to-refresh recompute is running. */
    val isRefreshing: StateFlow<Boolean> = refreshing.asStateFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.courses,
        repository.assignments,
        repository.notes,
        repository.attendance,
        refreshTick,
    ) { courses, assignments, notes, attendance, _ ->
        val today = LocalDate.now()
        val courseCodes = courses.associate { it.id to it.code }
        val openSorted = HomeDashboardMath.openTasksSorted(assignments)
        val agenda = HomeDashboardMath.nextAgenda(assignments, today)
        val present = attendance.count { it.status == AttendanceStatus.PRESENT }
        val absent = attendance.count { it.status == AttendanceStatus.ABSENT }

        fun Assignment.toHomeTask(): HomeTask = HomeTask(
            id = id,
            title = title,
            courseLabel = courseId?.let(courseCodes::get) ?: subject,
            dueAt = dueAt,
            priority = priority,
        )

        val upcoming = openSorted.take(4).map { it.toHomeTask() }

        HomeUiState(
            greeting = DateUtils.greeting(),
            todayLabel = DateUtils.todayLabel(),
            courses = HomeDashboardMath.courseSummaries(courses, assignments, notes)
                .take(3)
                .map { summary ->
                    HomeCourse(
                        id = summary.course.id,
                        code = summary.course.code,
                        name = summary.course.name,
                        colorArgb = summary.course.colorArgb,
                        openTaskCount = summary.openTaskCount,
                        noteCount = summary.noteCount,
                        nextTaskTitle = summary.nextTask?.title,
                        nextDueAt = summary.nextTask?.dueAt,
                    )
                },
            upcoming = upcoming,
            nextTask = upcoming.firstOrNull(),
            overdueCount = agenda.overdueCount,
            dueTodayCount = agenda.dueTodayCount,
            courseCount = courses.size,
            openTaskCount = openSorted.size,
            notesCount = notes.size,
            presentDays = present,
            absentDays = absent,
            attendancePercentage = HomeDashboardMath.attendancePercentage(present, absent),
            todayAttendance = HomeDashboardMath.todayStatus(attendance, today),
            streakDays = CalendarMath.streak(attendance, today),
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun refresh() {
        if (refreshing.value) return
        refreshing.value = true
        viewModelScope.launch {
            try {
                refreshTick.update { it + 1 }
                delay(350)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } finally {
                refreshing.value = false
            }
        }
    }

    companion object {
        fun factory(repository: OrganizerRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { HomeViewModel(repository) }
            }
    }
}
