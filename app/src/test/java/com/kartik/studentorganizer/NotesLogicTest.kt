package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentPaths
import com.kartik.studentorganizer.feature.notes.NoteSearch
import com.kartik.studentorganizer.feature.notes.NoteValidation
import com.kartik.studentorganizer.core.data.local.entity.Note
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteSearchTest {

    private val note = Note(
        title = "Normalisation and 3NF",
        content = "A table is in third normal form when...",
        subject = "Databases",
    )

    @Test
    fun `blank query matches everything`() {
        assertTrue(NoteSearch.matches(note, "CS301", ""))
        assertTrue(NoteSearch.matches(note, "CS301", "   "))
    }

    @Test
    fun `every token must appear somewhere`() {
        assertTrue(NoteSearch.matches(note, "CS301", "normalisation third"))
        assertTrue(NoteSearch.matches(note, "CS301", "NORMALISATION"))
        assertTrue(NoteSearch.matches(note, "CS301", "databases"))
        assertTrue(NoteSearch.matches(note, "CS301", "cs301"))
        assertFalse(NoteSearch.matches(note, "CS301", "normalisation graphs"))
    }

    @Test
    fun `null course code is tolerated`() {
        assertTrue(NoteSearch.matches(note, null, "3nf"))
        assertFalse(NoteSearch.matches(note, null, "cs301"))
    }
}

class NoteValidationTest {

    @Test
    fun `title is required and bounded`() {
        assertNotNull(NoteValidation.titleError(""))
        assertNotNull(NoteValidation.titleError("   "))
        assertNotNull(NoteValidation.titleError("x".repeat(NoteValidation.MAX_TITLE_LENGTH + 1)))
        assertNull(NoteValidation.titleError("Big-O notation"))
        assertNull(NoteValidation.titleError("x".repeat(NoteValidation.MAX_TITLE_LENGTH)))
    }

    @Test
    fun `body is optional and bounded`() {
        assertNull(NoteValidation.contentError(""))
        assertNull(NoteValidation.contentError("short"))
        assertNull(NoteValidation.contentError("x".repeat(NoteValidation.MAX_CONTENT_LENGTH)))
        assertNotNull(NoteValidation.contentError("x".repeat(NoteValidation.MAX_CONTENT_LENGTH + 1)))
    }
}

class NoteAttachmentPathsTest {

    @Test
    fun `display names are sanitised for storage`() {
        assertEquals("my report.pdf", NoteAttachmentPaths.sanitizeFileName("/storage/DCIM/my report.pdf"))
        assertEquals("a_b_.txt", NoteAttachmentPaths.sanitizeFileName("C:\\docs\\a:b?.txt"))
        assertEquals("attachment", NoteAttachmentPaths.sanitizeFileName("..."))
    }

    @Test
    fun `only files truly inside the store folder count as inside`() {
        val root = Files.createTempDirectory("note-attach-test").toFile()
        try {
            val dir = File(root, "note_attachments").apply { mkdirs() }
            val inside = File(dir, "a.pdf").apply { writeText("x") }
            val siblingPrefix = File(root, "note_attachments_old").apply { mkdirs() }
            val sneaky = File(siblingPrefix, "b.pdf").apply { writeText("x") }
            val traversal = File(dir, "../note_attachments_old/b.pdf")

            assertTrue(NoteAttachmentPaths.isInside(inside, dir))
            assertFalse(NoteAttachmentPaths.isInside(sneaky, dir))
            assertFalse(NoteAttachmentPaths.isInside(traversal, dir))
        } finally {
            root.deleteRecursively()
        }
    }
}
