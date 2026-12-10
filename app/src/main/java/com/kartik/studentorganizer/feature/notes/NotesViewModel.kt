package com.kartik.studentorganizer.feature.notes

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentStore
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.util.DateUtils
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
data class NoteCourseOption(
    val id: Long,
    val code: String,
    val colorArgb: Int,
)

@Immutable
data class NoteCardUi(
    val note: Note,
    val courseCode: String?,
    val courseColorArgb: Int?,
    val snippet: String,
    val updatedLabel: String,
) {
    val id: Long get() = note.id
    val title: String get() = note.title
    val pinned: Boolean get() = note.pinned
    val hasAttachment: Boolean get() = note.attachmentUri != null
}

@Immutable
data class NoteEditorState(
    val isVisible: Boolean = false,
    val noteId: Long = 0L,
    val title: String = "",
    val content: String = "",
    val courseId: Long? = null,
    val pinned: Boolean = false,
    val attachmentPath: String? = null,
    val attachmentName: String? = null,
    val attachmentType: String? = null,
    val originalAttachmentPath: String? = null,
    val createdAt: Long = 0L,
    val titleError: String? = null,
    val contentError: String? = null,
    val formError: String? = null,
    val isSaving: Boolean = false,
    val isImporting: Boolean = false,
) {
    val isEditing: Boolean get() = noteId != 0L
    val isBusy: Boolean get() = isSaving || isImporting
    val hasAttachment: Boolean get() = attachmentPath != null

    /** A file copied during this editing session that is not saved yet. */
    val stagedAttachment: String?
        get() = attachmentPath?.takeIf { it != originalAttachmentPath }
}

@Immutable
data class NotesUiState(
    val pinned: List<NoteCardUi> = emptyList(),
    val others: List<NoteCardUi> = emptyList(),
    val courses: List<NoteCourseOption> = emptyList(),
    val query: String = "",
    val courseFilter: Long? = null,
    val totalCount: Int = 0,
    val matchCount: Int = 0,
    val isLoading: Boolean = true,
    val editor: NoteEditorState = NoteEditorState(),
)

sealed interface NoteEvent {
    data class Message(val text: String) : NoteEvent
}

/**
 * Owns the notes list, search/course filters and the add/edit sheet. Copied
 * attachments are tracked so cancelling the sheet never leaves orphan files.
 */
class NotesViewModel(
    private val repository: OrganizerRepository,
    private val attachments: NoteAttachmentStore,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val courseFilter = MutableStateFlow<Long?>(null)
    private val editor = MutableStateFlow(NoteEditorState())

    private val _events = Channel<NoteEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<NotesUiState> = combine(
        repository.notes,
        repository.courses,
        query,
        courseFilter,
        editor,
    ) { notes, courses, currentQuery, currentCourse, editing ->
        val courseById = courses.associateBy { it.id }
        val cards = notes.map { note ->
            val course = note.courseId?.let(courseById::get)
            NoteCardUi(
                note = note,
                courseCode = course?.code,
                courseColorArgb = course?.colorArgb,
                snippet = note.content
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(160),
                updatedLabel = "Updated ${DateUtils.formatShortDate(note.updatedAt)}",
            )
        }
        val visible = cards.filter { card ->
            (currentCourse == null || card.note.courseId == currentCourse) &&
                NoteSearch.matches(card.note, card.courseCode, currentQuery)
        }

        NotesUiState(
            pinned = visible.filter { it.pinned },
            others = visible.filterNot { it.pinned },
            courses = courses.map {
                NoteCourseOption(id = it.id, code = it.code, colorArgb = it.colorArgb)
            },
            query = currentQuery,
            courseFilter = currentCourse,
            totalCount = notes.size,
            matchCount = visible.size,
            isLoading = false,
            editor = editing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotesUiState(),
    )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onCourseFilterChange(courseId: Long?) {
        courseFilter.value = courseId
    }

    fun openCreate() {
        if (editor.value.isBusy) return
        editor.value = NoteEditorState(
            isVisible = true,
            courseId = courseFilter.value,
        )
    }

    fun openEdit(note: Note) {
        if (editor.value.isBusy) return
        editor.value = NoteEditorState(
            isVisible = true,
            noteId = note.id,
            title = note.title,
            content = note.content,
            courseId = note.courseId,
            pinned = note.pinned,
            attachmentPath = note.attachmentUri,
            attachmentName = note.attachmentName,
            attachmentType = note.attachmentType,
            originalAttachmentPath = note.attachmentUri,
            createdAt = note.createdAt,
        )
    }

    fun onTitleChange(value: String) = editor.update {
        it.copy(title = value, titleError = null, formError = null)
    }

    fun onContentChange(value: String) = editor.update {
        it.copy(content = value, contentError = null, formError = null)
    }

    fun onCourseChange(value: Long?) = editor.update {
        it.copy(courseId = value, formError = null)
    }

    fun onPinnedChange(value: Boolean) = editor.update {
        it.copy(pinned = value, formError = null)
    }

    fun attachFile(uri: Uri) {
        val current = editor.value
        if (!current.isVisible || current.isBusy) return
        editor.update { it.copy(isImporting = true, formError = null) }

        viewModelScope.launch {
            try {
                val stored = attachments.copyIn(uri)
                if (!editor.value.isVisible) {
                    // The sheet closed while the copy was running.
                    attachments.delete(stored.path)
                    return@launch
                }
                val previousStaged = editor.value.stagedAttachment
                editor.update {
                    it.copy(
                        attachmentPath = stored.path,
                        attachmentName = stored.name,
                        attachmentType = stored.mimeType,
                        isImporting = false,
                    )
                }
                previousStaged?.let { attachments.delete(it) }
                _events.send(NoteEvent.Message("Attachment added."))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                editor.update {
                    it.copy(
                        isImporting = false,
                        formError = "Couldn't copy that file. Try choosing another one.",
                    )
                }
            }
        }
    }

    fun removeAttachment() {
        val current = editor.value
        if (current.isBusy || !current.hasAttachment) return
        val staged = current.stagedAttachment
        editor.update {
            it.copy(
                attachmentPath = null,
                attachmentName = null,
                attachmentType = null,
                formError = null,
            )
        }
        staged?.let { path ->
            viewModelScope.launch { attachments.delete(path) }
        }
    }

    fun dismissEditor() {
        val current = editor.value
        if (current.isBusy) return
        editor.value = NoteEditorState()
        current.stagedAttachment?.let { path ->
            viewModelScope.launch { attachments.delete(path) }
        }
    }

    fun save() {
        val current = editor.value
        if (!current.isVisible || current.isBusy) return

        val titleError = NoteValidation.titleError(current.title)
        val contentError = NoteValidation.contentError(current.content)
        if (titleError != null || contentError != null) {
            editor.update {
                it.copy(titleError = titleError, contentError = contentError)
            }
            return
        }

        editor.update { it.copy(isSaving = true, formError = null) }

        viewModelScope.launch {
            try {
                repository.saveNote(
                    Note(
                        id = current.noteId,
                        title = current.title,
                        content = current.content,
                        courseId = current.courseId,
                        attachmentUri = current.attachmentPath,
                        attachmentName = current.attachmentName,
                        attachmentType = current.attachmentType,
                        pinned = current.pinned,
                        createdAt = current.createdAt.takeIf { it > 0L }
                            ?: System.currentTimeMillis(),
                    ),
                )
                editor.value = NoteEditorState()
                _events.send(
                    NoteEvent.Message(
                        if (current.isEditing) "Note updated." else "Note added.",
                    ),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                editor.update {
                    it.copy(
                        isSaving = false,
                        formError = "Couldn't save this note. The linked course may have " +
                            "been removed.",
                    )
                }
            }
        }
    }

    fun togglePinned(note: Note) {
        viewModelScope.launch {
            runCatching { repository.toggleNotePinned(note.id) }
                .onFailure {
                    _events.send(NoteEvent.Message("Couldn't update this pin."))
                }
        }
    }

    companion object {
        fun factory(
            repository: OrganizerRepository,
            attachments: NoteAttachmentStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { NotesViewModel(repository, attachments) }
        }
    }
}
