package com.kartik.studentorganizer.feature.courses

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class CourseCardUi(
    val id: Long,
    val code: String,
    val name: String,
    val instructor: String?,
    val colorArgb: Int,
    val createdAt: Long,
    val taskCount: Int,
    val noteCount: Int,
)

@Immutable
data class CourseEditorState(
    val isVisible: Boolean = false,
    val courseId: Long = 0L,
    val code: String = "",
    val name: String = "",
    val instructor: String = "",
    val colorArgb: Int = DefaultCourseColor,
    val createdAt: Long = 0L,
    val codeError: String? = null,
    val nameError: String? = null,
    val instructorError: String? = null,
    val formError: String? = null,
    val isSaving: Boolean = false,
) {
    val isEditing: Boolean get() = courseId != 0L
}

@Immutable
data class CoursesUiState(
    val cards: List<CourseCardUi> = emptyList(),
    val courseCount: Int = 0,
    val taskCount: Int = 0,
    val noteCount: Int = 0,
    val isLoading: Boolean = true,
    val editor: CourseEditorState = CourseEditorState(),
)

sealed interface CourseEvent {
    data class Message(val text: String) : CourseEvent
}

private data class CourseContent(
    val cards: List<CourseCardUi>,
    val courseCount: Int,
    val taskCount: Int,
    val noteCount: Int,
)

/**
 * Owns the course list and the add/edit sheet. Course rows keep live counts of
 * linked tasks and notes, so the detail screen and list never drift apart.
 */
class CoursesViewModel(
    private val repository: OrganizerRepository,
) : ViewModel() {

    private val editor = MutableStateFlow(CourseEditorState())

    private val content = combine(
        repository.courses,
        repository.assignments,
        repository.notes,
    ) { courses, assignments, notes ->
        val tasksByCourse = assignments.groupingBy { it.courseId }.eachCount()
        val notesByCourse = notes.groupingBy { it.courseId }.eachCount()
        CourseContent(
            cards = courses.map { course ->
                CourseCardUi(
                    id = course.id,
                    code = course.code,
                    name = course.name,
                    instructor = course.instructor,
                    colorArgb = course.colorArgb,
                    createdAt = course.createdAt,
                    taskCount = tasksByCourse[course.id] ?: 0,
                    noteCount = notesByCourse[course.id] ?: 0,
                )
            },
            courseCount = courses.size,
            taskCount = assignments.size,
            noteCount = notes.size,
        )
    }

    val uiState: StateFlow<CoursesUiState> = combine(content, editor) { data, editing ->
        CoursesUiState(
            cards = data.cards,
            courseCount = data.courseCount,
            taskCount = data.taskCount,
            noteCount = data.noteCount,
            isLoading = false,
            editor = editing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CoursesUiState(),
    )

    private val _events = Channel<CourseEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun openCreate() {
        if (editor.value.isSaving) return
        editor.value = CourseEditorState(isVisible = true)
    }

    fun openEdit(course: Course) {
        if (editor.value.isSaving) return
        editor.value = CourseEditorState(
            isVisible = true,
            courseId = course.id,
            code = course.code,
            name = course.name,
            instructor = course.instructor.orEmpty(),
            colorArgb = course.colorArgb,
            createdAt = course.createdAt,
        )
    }

    fun onCodeChange(value: String) = editor.update {
        it.copy(code = value, codeError = null, formError = null)
    }

    fun onNameChange(value: String) = editor.update {
        it.copy(name = value, nameError = null, formError = null)
    }

    fun onInstructorChange(value: String) = editor.update {
        it.copy(instructor = value, instructorError = null, formError = null)
    }

    fun onColorChange(argb: Int) = editor.update {
        it.copy(colorArgb = argb, formError = null)
    }

    fun dismissEditor() {
        if (editor.value.isSaving) return
        editor.value = CourseEditorState()
    }

    fun save() {
        val current = editor.value
        if (!current.isVisible || current.isSaving) return

        val codeError = CourseValidation.codeError(current.code)
        val nameError = CourseValidation.nameError(current.name)
        val instructorError = CourseValidation.instructorError(current.instructor)

        if (codeError != null || nameError != null || instructorError != null) {
            editor.update {
                it.copy(
                    codeError = codeError,
                    nameError = nameError,
                    instructorError = instructorError,
                )
            }
            return
        }

        editor.update { it.copy(isSaving = true, formError = null) }

        viewModelScope.launch {
            try {
                val normalizedCode = CourseValidation.normalizeCode(current.code)
                val existing = repository.findCourseByCode(normalizedCode)
                if (existing != null && existing.id != current.courseId) {
                    editor.update {
                        it.copy(
                            isSaving = false,
                            codeError = "$normalizedCode is already on your course list.",
                        )
                    }
                    return@launch
                }

                repository.saveCourse(
                    Course(
                        id = current.courseId,
                        code = normalizedCode,
                        name = current.name.trim(),
                        instructor = current.instructor.trim().ifBlank { null },
                        colorArgb = current.colorArgb,
                        createdAt = current.createdAt.takeIf { it > 0L }
                            ?: System.currentTimeMillis(),
                    ),
                )

                editor.value = CourseEditorState()
                _events.send(
                    CourseEvent.Message(
                        if (current.isEditing) "Course updated." else "Course added.",
                    ),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                editor.update {
                    it.copy(
                        isSaving = false,
                        formError = "Couldn't save this course. Check the code and try again.",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(repository: OrganizerRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CoursesViewModel(repository) }
            }
    }
}
