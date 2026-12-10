package com.kartik.studentorganizer

import com.kartik.studentorganizer.feature.courses.CourseValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class CourseValidationTest {

    @Test
    fun `code is required and length bounded`() {
        assertNotNull(CourseValidation.codeError(""))
        assertNotNull(CourseValidation.codeError("   "))
        assertNotNull(CourseValidation.codeError("A"))
        assertNotNull(CourseValidation.codeError("ABCDEFGHIJKLM"))
        assertNull(CourseValidation.codeError("CS301"))
        assertNull(CourseValidation.codeError("CS 301"))
        assertNull(CourseValidation.codeError("MATH-2"));
    }

    @Test
    fun `code rejects symbols that would break the unique index`() {
        assertNotNull(CourseValidation.codeError("CS#301"))
        assertNotNull(CourseValidation.codeError("-CS301"))
    }

    @Test
    fun `code is trimmed and uppercased for storage`() {
        assertEquals("CS301", CourseValidation.normalizeCode("  cs301 "))
        assertEquals("B.TECH 2", CourseValidation.normalizeCode("b.tech 2"))
    }

    @Test
    fun `name is required and bounded`() {
        assertNotNull(CourseValidation.nameError(""))
        assertNotNull(CourseValidation.nameError("A"))
        assertNotNull(CourseValidation.nameError("x".repeat(CourseValidation.MAX_NAME_LENGTH + 1)))
        assertNull(CourseValidation.nameError("Data Structures"))
    }

    @Test
    fun `instructor is optional but bounded`() {
        assertNull(CourseValidation.instructorError(""))
        assertNull(CourseValidation.instructorError("Dr. Rao"))
        assertNotNull(
            CourseValidation.instructorError("x".repeat(CourseValidation.MAX_INSTRUCTOR_LENGTH + 1)),
        )
    }
}
