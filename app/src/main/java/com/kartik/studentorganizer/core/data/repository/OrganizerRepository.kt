package com.kartik.studentorganizer.core.data.repository

import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentStore
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.local.entity.AttendanceRecord
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.AttendanceStatus
import kotlinx.coroutines.flow.Flow

/**
 * Single owner of app data. Screens will never touch a DAO directly.
 */
class OrganizerRepository(
    database: AppDatabase,
    private val attachments: NoteAttachmentStore? = null,
) {
    private val courseDao = database.courseDao()
    private val assignmentDao = database.assignmentDao()
    private val noteDao = database.noteDao()
    private val attendanceDao = database.attendanceDao()

    val courses: Flow<List<Course>> = courseDao.observeAll()
    val assignments: Flow<List<Assignment>> = assignmentDao.observeAll()
    val notes: Flow<List<Note>> = noteDao.observeAll()
    val attendance: Flow<List<AttendanceRecord>> = attendanceDao.observeAll()
    val presentCount: Flow<Int> = attendanceDao.observePresentCount()
    val absentCount: Flow<Int> = attendanceDao.observeAbsentCount()

    fun assignmentsForCourse(courseId: Long): Flow<List<Assignment>> =
        assignmentDao.observeForCourse(courseId)

    fun notesForCourse(courseId: Long): Flow<List<Note>> =
        noteDao.observeForCourse(courseId)

    fun observeNote(id: Long): Flow<Note?> = noteDao.observeById(id)

    fun observeCourse(id: Long): Flow<Course?> = courseDao.observeById(id)

    suspend fun getCourse(id: Long): Course? = courseDao.getById(id)

    suspend fun findCourseByCode(code: String): Course? =
        courseDao.findByCode(code.trim().uppercase())

    suspend fun saveCourse(course: Course): Long {
        // Normalise at the single write point so the case-sensitive unique index
        // can never be defeated by "cs301" vs "CS301".
        val normalized = course.copy(
            code = course.code.trim().uppercase(),
            name = course.name.trim(),
            instructor = course.instructor?.trim()?.ifBlank { null },
        )
        return if (normalized.id == 0L) {
            courseDao.insert(normalized)
        } else {
            courseDao.update(normalized)
            normalized.id
        }
    }

    suspend fun deleteCourse(id: Long) {
        // Notes are removed by the foreign-key cascade, so collect their copied
        // files first or they would be orphaned on disk.
        val attachmentPaths = noteDao.getForCourse(id).mapNotNull { it.attachmentUri }
        courseDao.deleteById(id)
        attachmentPaths.forEach { attachments?.delete(it) }
    }

    suspend fun saveAssignment(assignment: Assignment): Long {
        // Trim at the single write point; screens validate before calling this.
        val normalized = assignment.copy(
            title = assignment.title.trim(),
            subject = assignment.subject.trim(),
            description = assignment.description.trim(),
        )
        return if (normalized.id == 0L) {
            assignmentDao.insert(normalized)
        } else {
            assignmentDao.update(normalized)
            normalized.id
        }
    }

    suspend fun setAssignmentStatus(id: Long, status: AssignmentStatus) {
        val current = assignmentDao.getById(id) ?: return
        assignmentDao.update(
            current.copy(
                status = status,
                completedAt = if (status == AssignmentStatus.COMPLETED) {
                    System.currentTimeMillis()
                } else {
                    null
                },
            )
        )
    }

    suspend fun deleteAssignment(id: Long) = assignmentDao.deleteById(id)

    suspend fun saveNote(note: Note): Long {
        val normalized = note.copy(
            title = note.title.trim(),
            subject = note.subject.trim(),
            content = note.content.trim(),
            attachmentName = note.attachmentName?.trim()?.ifBlank { null },
            attachmentType = note.attachmentType?.trim()?.ifBlank { null },
        )
        val existing = if (normalized.id != 0L) noteDao.getById(normalized.id) else null
        val now = System.currentTimeMillis()
        val id = if (normalized.id == 0L) {
            noteDao.insert(normalized.copy(updatedAt = now))
        } else {
            noteDao.update(normalized.copy(updatedAt = now))
            normalized.id
        }

        // A replaced or removed attachment is only cleaned up after the row saved.
        existing?.attachmentUri
            ?.takeIf { it != normalized.attachmentUri }
            ?.let { attachments?.delete(it) }
        return id
    }

    suspend fun toggleNotePinned(id: Long) {
        val current = noteDao.getById(id) ?: return
        noteDao.update(current.copy(pinned = !current.pinned))
    }

    suspend fun deleteNote(id: Long) {
        val existing = noteDao.getById(id)
        noteDao.deleteById(id)
        existing?.attachmentUri?.let { attachments?.delete(it) }
    }

    suspend fun setAttendance(dateEpochDay: Long, status: AttendanceStatus) {
        attendanceDao.upsert(
            AttendanceRecord(
                dateEpochDay = dateEpochDay,
                status = status,
            )
        )
    }

    suspend fun clearAttendance(dateEpochDay: Long) =
        attendanceDao.deleteByDate(dateEpochDay)
}
