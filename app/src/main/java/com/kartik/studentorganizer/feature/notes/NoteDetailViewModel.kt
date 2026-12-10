package com.kartik.studentorganizer.feature.notes

import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentStore
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class NoteDetailUiState(
    val note: Note? = null,
    val courseCode: String? = null,
    val courseColorArgb: Int? = null,
    val isLoading: Boolean = true,
    val isDeleting: Boolean = false,
)

sealed interface NoteDetailEvent {
    data object Deleted : NoteDetailEvent
    data object DeleteFailed : NoteDetailEvent
    data class OpenAttachment(val intent: Intent) : NoteDetailEvent
    data class Message(val text: String) : NoteDetailEvent
}

class NoteDetailViewModel(
    private val repository: OrganizerRepository,
    private val attachments: NoteAttachmentStore,
    private val noteId: Long,
) : ViewModel() {

    private var currentNote: Note? = null
    private var deleting = false

    private val _events = Channel<NoteDetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<NoteDetailUiState> = combine(
        repository.observeNote(noteId),
        repository.courses,
    ) { note, courses ->
        currentNote = note
        val course = note?.courseId?.let { id -> courses.firstOrNull { it.id == id } }
        NoteDetailUiState(
            note = note,
            courseCode = course?.code,
            courseColorArgb = course?.colorArgb,
            isLoading = false,
            isDeleting = deleting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NoteDetailUiState(),
    )

    fun togglePinned() {
        val note = currentNote ?: return
        viewModelScope.launch {
            runCatching { repository.toggleNotePinned(note.id) }
                .onFailure {
                    _events.send(NoteDetailEvent.Message("Couldn't update this pin."))
                }
        }
    }

    fun openAttachment() {
        val note = currentNote ?: return
        val intent = attachments.viewIntent(note.attachmentUri, note.attachmentType)
        if (intent == null) {
            viewModelScope.launch {
                _events.send(NoteDetailEvent.Message("This attachment is no longer available."))
            }
        } else {
            viewModelScope.launch { _events.send(NoteDetailEvent.OpenAttachment(intent)) }
        }
    }

    fun delete() {
        if (deleting) return
        deleting = true
        viewModelScope.launch {
            try {
                repository.deleteNote(noteId)
                _events.send(NoteDetailEvent.Deleted)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _events.send(NoteDetailEvent.DeleteFailed)
            } finally {
                deleting = false
            }
        }
    }

    companion object {
        fun factory(
            repository: OrganizerRepository,
            attachments: NoteAttachmentStore,
            noteId: Long,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { NoteDetailViewModel(repository, attachments, noteId) }
        }
    }
}
