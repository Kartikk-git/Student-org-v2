package com.kartik.studentorganizer.feature.calendar

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.core.util.TaskDates
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class AgendaTaskUi(
    val assignment: Assignment,
    val courseCode: String?,
    val courseColorArgb: Int?,
    val dueLabel: String,
) {
    val id: Long get() = assignment.id
    val completed: Boolean get() = assignment.status == AssignmentStatus.COMPLETED
}

@Immutable
data class CalendarUiState(
    val visibleMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val attendanceByDay: Map<Long, AttendanceStatus> = emptyMap(),
    val taskCountsByDay: Map<Long, Int> = emptyMap(),
    val agenda: List<AgendaTaskUi> = emptyList(),
    val selectedAttendance: AttendanceStatus? = null,
    val monthPresent: Int = 0,
    val monthAbsent: Int = 0,
    val streakDays: Int = 0,
    val isLoading: Boolean = true,
)

sealed interface CalendarEvent {
    data class Message(val text: String) : CalendarEvent
}

/**
 * Owns the visible month, the selected day and its agenda. Attendance and tasks
 * come only from Room Flows, so marking a day updates Home and the grid at once.
 * Selection lives here (not in the screen), so rotation keeps the same day.
 */
class CalendarViewModel(
    private val repository: OrganizerRepository,
) : ViewModel() {

    private val visibleMonth = MutableStateFlow(YearMonth.now())
    private val selectedDate = MutableStateFlow(LocalDate.now())

    private val _events = Channel<CalendarEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<CalendarUiState> = combine(
        repository.attendance,
        repository.assignments,
        repository.courses,
        visibleMonth,
        selectedDate,
    ) { records, assignments, courses, month, selected ->
        val today = LocalDate.now()
        val courseById = courses.associateBy { it.id }
        val attendanceByDay = records.associate { it.dateEpochDay to it.status }
        val tasksByDay = assignments.groupBy { TaskDates.localDate(it.dueAt).toEpochDay() }
        val summary = CalendarMath.summary(records, month)
        val agenda = tasksByDay[selected.toEpochDay()].orEmpty()
            .sortedWith(compareBy({ it.dueAt }, { it.title.lowercase() }))
            .map { assignment ->
                val course = assignment.courseId?.let(courseById::get)
                AgendaTaskUi(
                    assignment = assignment,
                    courseCode = course?.code,
                    courseColorArgb = course?.colorArgb,
                    dueLabel = if (assignment.status == AssignmentStatus.COMPLETED) {
                        assignment.completedAt
                            ?.let { "Completed ${TaskDates.format(TaskDates.localDate(it))}" }
                            ?: "Completed"
                    } else {
                        TaskDates.label(assignment.dueAt, today)
                    },
                )
            }

        CalendarUiState(
            visibleMonth = month,
            selectedDate = selected,
            attendanceByDay = attendanceByDay,
            taskCountsByDay = tasksByDay.mapValues { it.value.size },
            agenda = agenda,
            selectedAttendance = attendanceByDay[selected.toEpochDay()],
            monthPresent = summary.present,
            monthAbsent = summary.absent,
            streakDays = CalendarMath.streak(records, today),
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(),
    )

    fun onVisibleMonth(month: YearMonth) {
        if (visibleMonth.value != month) visibleMonth.value = month
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        val month = YearMonth.from(date)
        if (visibleMonth.value != month) visibleMonth.value = month
    }

    fun goToToday() {
        val today = LocalDate.now()
        selectedDate.value = today
        visibleMonth.value = YearMonth.from(today)
    }

    /** One tap on the selected day's attendance advances Present → Absent → clear. */
    fun cycleSelectedAttendance() {
        val date = selectedDate.value
        val current = uiState.value.attendanceByDay[date.toEpochDay()]
        when (val next = CalendarMath.cycle(current)) {
            null -> clearAttendance(date)
            else -> setAttendance(date, next)
        }
    }

    fun clearAttendance(date: LocalDate) {
        viewModelScope.launch {
            try {
                repository.clearAttendance(date.toEpochDay())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.send(CalendarEvent.Message("Couldn't clear this day."))
            }
        }
    }

    private fun setAttendance(date: LocalDate, status: AttendanceStatus) {
        viewModelScope.launch {
            try {
                repository.setAttendance(date.toEpochDay(), status)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.send(CalendarEvent.Message("Couldn't save attendance."))
            }
        }
    }

    companion object {
        fun factory(repository: OrganizerRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CalendarViewModel(repository) }
            }
    }
}
