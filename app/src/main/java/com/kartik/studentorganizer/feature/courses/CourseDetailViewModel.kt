package com.kartik.studentorganizer.feature.courses

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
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
data class CourseDetailUiState(
    val course: Course? = null,
    val assignments: List<Assignment> = emptyList(),
    val notes: List<Note> = emptyList(),
    val isLoading: Boolean = true,
    val isDeleting: Boolean = false,
)

sealed interface CourseDetailEvent {
    data object Deleted : CourseDetailEvent
    data object DeleteFailed : CourseDetailEvent
}

class CourseDetailViewModel(
    private val repository: OrganizerRepository,
    private val courseId: Long,
) : ViewModel() {

    private val deleting = MutableStateFlow(false)

    private val _events = Channel<CourseDetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<CourseDetailUiState> = combine(
        repository.observeCourse(courseId),
        repository.assignmentsForCourse(courseId),
        repository.notesForCourse(courseId),
        deleting,
    ) { course, assignments, notes, isDeleting ->
        CourseDetailUiState(
            course = course,
            assignments = assignments,
            notes = notes,
            isLoading = false,
            isDeleting = isDeleting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CourseDetailUiState(),
    )

    fun delete() {
        if (deleting.value) return
        deleting.value = true
        viewModelScope.launch {
            try {
                repository.deleteCourse(courseId)
                _events.send(CourseDetailEvent.Deleted)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.send(CourseDetailEvent.DeleteFailed)
            } finally {
                deleting.value = false
            }
        }
    }

    companion object {
        fun factory(
            repository: OrganizerRepository,
            courseId: Long,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { CourseDetailViewModel(repository, courseId) }
        }
    }
}
