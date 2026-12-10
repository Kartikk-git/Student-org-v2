package com.kartik.studentorganizer.feature.assignments

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.TaskPriority
import com.kartik.studentorganizer.core.notifications.ReminderScheduler
import com.kartik.studentorganizer.core.util.TaskDates
import java.time.LocalDate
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

enum class TaskFilter(val label: String) {
    ALL("All"),
    OPEN("Open"),
    DONE("Done"),
}

@Immutable
data class TaskCourseOption(
    val id: Long,
    val code: String,
    val colorArgb: Int,
)

@Immutable
data class TaskRowUi(
    val assignment: Assignment,
    val courseCode: String?,
    val courseColorArgb: Int?,
    val dueLabel: String,
    val bucket: TaskDates.Bucket,
) {
    val id: Long get() = assignment.id
    val title: String get() = assignment.title
    val completed: Boolean get() = assignment.status == AssignmentStatus.COMPLETED
}

@Immutable
data class TaskSectionUi(
    val key: String,
    val title: String,
    val tasks: List<TaskRowUi>,
)

@Immutable
data class TaskEditorState(
    val isVisible: Boolean = false,
    val taskId: Long = 0L,
    val title: String = "",
    val description: String = "",
    val dueDate: LocalDate? = null,
    val courseId: Long? = null,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val status: AssignmentStatus = AssignmentStatus.PENDING,
    val createdAt: Long = 0L,
    val completedAt: Long? = null,
    val titleError: String? = null,
    val descriptionError: String? = null,
    val formError: String? = null,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
) {
    val isEditing: Boolean get() = taskId != 0L
    val isBusy: Boolean get() = isSaving || isDeleting
}

@Immutable
data class AssignmentsUiState(
    val sections: List<TaskSectionUi> = emptyList(),
    val filter: TaskFilter = TaskFilter.ALL,
    val totalCount: Int = 0,
    val openCount: Int = 0,
    val doneCount: Int = 0,
    val overdueCount: Int = 0,
    val courses: List<TaskCourseOption> = emptyList(),
    val isLoading: Boolean = true,
    val editor: TaskEditorState = TaskEditorState(),
)

sealed interface TaskEvent {
    data class Message(val text: String) : TaskEvent
}

/**
 * Owns the task list, the All/Open/Done filter and the add/edit sheet. Grouping
 * happens from Room Flows only, so completing a task on this screen also updates
 * the home dashboard immediately.
 */
class AssignmentsViewModel(
    private val repository: OrganizerRepository,
    private val reminders: ReminderScheduler,
) : ViewModel() {

    private val filter = MutableStateFlow(TaskFilter.ALL)
    private val editor = MutableStateFlow(TaskEditorState())

    private val _events = Channel<TaskEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<AssignmentsUiState> = combine(
        repository.assignments,
        repository.courses,
        filter,
        editor,
    ) { assignments, courses, currentFilter, editing ->
        val today = LocalDate.now()
        val courseById = courses.associateBy { it.id }

        val rows = assignments.map { assignment ->
            val course = assignment.courseId?.let(courseById::get)
            val completed = assignment.status == AssignmentStatus.COMPLETED
            TaskRowUi(
                assignment = assignment,
                courseCode = course?.code,
                courseColorArgb = course?.colorArgb,
                dueLabel = if (completed) {
                    assignment.completedAt
                        ?.let { "Completed ${TaskDates.format(TaskDates.localDate(it))}" }
                        ?: "Completed"
                } else {
                    TaskDates.label(assignment.dueAt, today)
                },
                bucket = if (completed) {
                    TaskDates.Bucket.COMPLETED
                } else {
                    TaskDates.bucket(assignment.dueAt, today)
                },
            )
        }

        val open = rows.filter { !it.completed }
        val done = rows.filter { it.completed }
        val visibleOpen = if (currentFilter == TaskFilter.DONE) emptyList() else open
        val visibleDone = if (currentFilter == TaskFilter.OPEN) emptyList() else done

        val sections = buildList {
            TaskDates.openBuckets.forEach { bucket ->
                val tasks = visibleOpen.filter { it.bucket == bucket }
                if (tasks.isNotEmpty()) {
                    add(TaskSectionUi(key = bucket.name, title = bucket.label, tasks = tasks))
                }
            }
            if (visibleDone.isNotEmpty()) {
                add(TaskSectionUi(key = "COMPLETED", title = "Completed", tasks = visibleDone))
            }
        }

        AssignmentsUiState(
            sections = sections,
            filter = currentFilter,
            totalCount = rows.size,
            openCount = open.size,
            doneCount = done.size,
            overdueCount = open.count { it.bucket == TaskDates.Bucket.OVERDUE },
            courses = courses.map { it.toOption() },
            isLoading = false,
            editor = editing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AssignmentsUiState(),
    )

    fun setFilter(value: TaskFilter) {
        filter.value = value
    }

    fun openCreate() {
        if (editor.value.isBusy) return
        editor.value = TaskEditorState(
            isVisible = true,
            dueDate = LocalDate.now(),
        )
    }

    fun openEdit(assignment: Assignment) {
        if (editor.value.isBusy) return
        editor.value = TaskEditorState(
            isVisible = true,
            taskId = assignment.id,
            title = assignment.title,
            description = assignment.description,
            dueDate = TaskDates.localDate(assignment.dueAt),
            courseId = assignment.courseId,
            priority = assignment.priority,
            status = assignment.status,
            createdAt = assignment.createdAt,
            completedAt = assignment.completedAt,
        )
    }

    fun onTitleChange(value: String) = editor.update {
        it.copy(title = value, titleError = null, formError = null)
    }

    fun onDescriptionChange(value: String) = editor.update {
        it.copy(description = value, descriptionError = null, formError = null)
    }

    fun onDueDateChange(value: LocalDate) = editor.update {
        it.copy(dueDate = value, formError = null)
    }

    fun onCourseChange(value: Long?) = editor.update {
        it.copy(courseId = value, formError = null)
    }

    fun onPriorityChange(value: TaskPriority) = editor.update {
        it.copy(priority = value, formError = null)
    }

    fun dismissEditor() {
        if (editor.value.isBusy) return
        editor.value = TaskEditorState()
    }

    fun save() {
        val current = editor.value
        if (!current.isVisible || current.isBusy) return

        val titleError = TaskValidation.titleError(current.title)
        val descriptionError = TaskValidation.descriptionError(current.description)
        if (titleError != null || descriptionError != null) {
            editor.update {
                it.copy(titleError = titleError, descriptionError = descriptionError)
            }
            return
        }
        val dueDate = current.dueDate
        if (dueDate == null) {
            editor.update { it.copy(formError = "Choose a due date for this task.") }
            return
        }

        editor.update { it.copy(isSaving = true, formError = null) }

        viewModelScope.launch {
            try {
                repository.saveAssignment(
                    Assignment(
                        id = current.taskId,
                        title = current.title,
                        description = current.description,
                        dueAt = TaskDates.startOfDay(dueDate),
                        status = current.status,
                        priority = current.priority,
                        courseId = current.courseId,
                        createdAt = current.createdAt.takeIf { it > 0L }
                            ?: System.currentTimeMillis(),
                        completedAt = current.completedAt,
                    ),
                )

                reminders.resync()
                editor.value = TaskEditorState()
                _events.send(
                    TaskEvent.Message(
                        if (current.isEditing) "Task updated." else "Task added.",
                    ),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                editor.update {
                    it.copy(
                        isSaving = false,
                        formError = "Couldn't save this task. The linked course may have " +
                            "been removed.",
                    )
                }
            }
        }
    }

    fun toggleStatus(row: TaskRowUi) {
        viewModelScope.launch {
            val next = if (row.completed) {
                AssignmentStatus.PENDING
            } else {
                AssignmentStatus.COMPLETED
            }
            runCatching { repository.setAssignmentStatus(row.id, next) }
            reminders.resync()
        }
    }

    fun delete() {
        val current = editor.value
        if (!current.isEditing || current.isBusy) return
        editor.update { it.copy(isDeleting = true, formError = null) }
        viewModelScope.launch {
            try {
                repository.deleteAssignment(current.taskId)
                reminders.resync()
                editor.value = TaskEditorState()
                _events.send(TaskEvent.Message("Task deleted."))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                editor.update {
                    it.copy(
                        isDeleting = false,
                        formError = "Couldn't delete this task. Please try again.",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(
            repository: OrganizerRepository,
            reminders: ReminderScheduler,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { AssignmentsViewModel(repository, reminders) }
        }
    }
}

private fun Course.toOption(): TaskCourseOption = TaskCourseOption(
    id = id,
    code = code,
    colorArgb = colorArgb,
)
