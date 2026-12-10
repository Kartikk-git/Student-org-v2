package com.kartik.studentorganizer

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentStore
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.core.model.TaskPriority
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.io.File
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OrganizerRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: OrganizerRepository
    private lateinit var context: Context
    private lateinit var attachmentStore: NoteAttachmentStore

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        attachmentStore = NoteAttachmentStore(context)
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = OrganizerRepository(db, attachmentStore)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun savingCourseNormalizesCodeNameAndBlankInstructor() = runBlocking {
        repository.saveCourse(
            Course(
                code = " cs301 ",
                name = "  Data Structures  ",
                instructor = "   ",
            ),
        )

        val stored = repository.findCourseByCode("CS301")
        assertEquals("CS301", stored?.code)
        assertEquals("Data Structures", stored?.name)
        assertNull(stored?.instructor)
    }

    @Test
    fun courseCodesAreUniqueRegardlessOfCase() = runBlocking {
        repository.saveCourse(Course(code = "cs301", name = "Data Structures"))

        val duplicate = runCatching {
            repository.saveCourse(Course(code = "CS301", name = "Algorithms"))
        }

        assertTrue(duplicate.isFailure)
        assertEquals(1, repository.courses.first().size)
    }

    @Test
    fun deletingCourseCascadesToTasksAndNotes() = runBlocking {
        val courseId = repository.saveCourse(
            Course(code = "CS301", name = "Data Structures"),
        )
        repository.saveAssignment(
            Assignment(title = "Lab 1", dueAt = System.currentTimeMillis(), courseId = courseId),
        )
        repository.saveNote(
            Note(title = "Big-O", content = "Notes", courseId = courseId),
        )

        repository.deleteCourse(courseId)

        assertTrue(repository.courses.first().isEmpty())
        assertTrue(repository.assignments.first().isEmpty())
        assertTrue(repository.notes.first().isEmpty())
    }

    @Test
    fun savingAssignmentTrimsFieldsAndKeepsPriority() = runBlocking {
        repository.saveAssignment(
            Assignment(
                title = "  Lab 1  ",
                description = "  bring graph paper  ",
                dueAt = 1234L,
                priority = TaskPriority.HIGH,
            ),
        )

        val stored = repository.assignments.first().single()
        assertEquals("Lab 1", stored.title)
        assertEquals("bring graph paper", stored.description)
        assertEquals(TaskPriority.HIGH, stored.priority)
        assertEquals(1234L, stored.dueAt)
    }

    @Test
    fun assignmentPriorityDefaultsToNormal() = runBlocking {
        repository.saveAssignment(Assignment(title = "Read chapter 2", dueAt = 0L))

        assertEquals(
            TaskPriority.NORMAL,
            repository.assignments.first().single().priority,
        )
    }

    @Test
    fun completingAndReopeningAssignmentMaintainsCompletedAt() = runBlocking {
        val id = repository.saveAssignment(
            Assignment(title = "Lab 1", dueAt = 1_000L),
        )

        repository.setAssignmentStatus(id, AssignmentStatus.COMPLETED)
        val completed = repository.assignments.first().single()
        assertEquals(AssignmentStatus.COMPLETED, completed.status)
        assertNotNull(completed.completedAt)

        repository.setAssignmentStatus(id, AssignmentStatus.PENDING)
        val reopened = repository.assignments.first().single()
        assertEquals(AssignmentStatus.PENDING, reopened.status)
        assertNull(reopened.completedAt)
    }

    @Test
    fun deletingAssignmentRemovesIt() = runBlocking {
        val id = repository.saveAssignment(
            Assignment(title = "Lab 1", dueAt = 1_000L),
        )
        repository.saveAssignment(Assignment(title = "Lab 2", dueAt = 2_000L))

        repository.deleteAssignment(id)

        val remaining = repository.assignments.first()
        assertEquals(1, remaining.size)
        assertEquals("Lab 2", remaining.single().title)
    }

    @Test
    fun savingNoteTrimsFieldsAndTogglingPinKeepsContent() = runBlocking {
        val id = repository.saveNote(
            Note(title = "  Big-O  ", content = "  Linear scans.  "),
        )

        val stored = repository.notes.first().single()
        assertEquals("Big-O", stored.title)
        assertEquals("Linear scans.", stored.content)
        assertFalse(stored.pinned)

        repository.toggleNotePinned(id)
        assertTrue(repository.notes.first().single().pinned)

        repository.toggleNotePinned(id)
        assertFalse(repository.notes.first().single().pinned)
    }

    @Test
    fun deletingNoteRemovesRowAndCopiedAttachmentOnly() = runBlocking {
        val dir = File(context.filesDir, "note_attachments").apply { mkdirs() }
        val copied = File(dir, "test-deleted.pdf").apply { writeText("data") }
        val outside = File(context.filesDir, "test-keep.txt").apply { writeText("keep") }
        val id = repository.saveNote(
            Note(
                title = "With file",
                attachmentUri = copied.absolutePath,
                attachmentName = "test-deleted.pdf",
            ),
        )
        // A path outside the attachment folder must never be deleted by the store.
        attachmentStore.delete(outside.absolutePath)
        assertTrue(outside.exists())

        repository.deleteNote(id)

        assertTrue(repository.notes.first().isEmpty())
        assertFalse(copied.exists())
        assertTrue(outside.exists())
        outside.delete()
        Unit
    }

    @Test
    fun replacingAttachmentOnSaveDeletesTheOldCopyOnly() = runBlocking {
        val dir = File(context.filesDir, "note_attachments").apply { mkdirs() }
        val oldFile = File(dir, "test-old.pdf").apply { writeText("old") }
        val newFile = File(dir, "test-new.pdf").apply { writeText("new") }
        val id = repository.saveNote(
            Note(
                title = "Swap file",
                attachmentUri = oldFile.absolutePath,
                attachmentName = "test-old.pdf",
            ),
        )

        repository.saveNote(
            Note(
                id = id,
                title = "Swap file",
                attachmentUri = newFile.absolutePath,
                attachmentName = "test-new.pdf",
            ),
        )

        assertEquals(newFile.absolutePath, repository.notes.first().single().attachmentUri)
        assertFalse(oldFile.exists())
        assertTrue(newFile.exists())
        newFile.delete()
        Unit
    }

    @Test
    fun attendanceUpsertOverwritesSameDayAndClearRemovesIt() = runBlocking {
        val day = 20_000L

        repository.setAttendance(day, AttendanceStatus.PRESENT)
        assertEquals(1, repository.presentCount.first())
        assertEquals(0, repository.absentCount.first())

        repository.setAttendance(day, AttendanceStatus.ABSENT)
        assertEquals(0, repository.presentCount.first())
        assertEquals(1, repository.absentCount.first())
        assertEquals(1, repository.attendance.first().size)

        repository.clearAttendance(day)
        assertTrue(repository.attendance.first().isEmpty())
        assertEquals(0, repository.absentCount.first())
    }
}
