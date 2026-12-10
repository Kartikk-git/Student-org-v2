package com.kartik.studentorganizer.feature.courses

import java.util.Locale

/**
 * Pure, testable rules for the course editor. The repository repeats the
 * normalisation on write so these rules cannot be bypassed by an import path.
 */
object CourseValidation {
    const val MAX_CODE_LENGTH = 12
    const val MAX_NAME_LENGTH = 80
    const val MAX_INSTRUCTOR_LENGTH = 60

    private val CODE_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9 ._-]*$")

    fun codeError(input: String): String? {
        val code = input.trim()
        return when {
            code.isEmpty() -> "Course code is required."
            code.length < 2 -> "Use at least 2 characters."
            code.length > MAX_CODE_LENGTH -> "Keep it to $MAX_CODE_LENGTH characters or fewer."
            !CODE_PATTERN.matches(code) -> "Use letters, numbers, spaces, dots or hyphens."
            else -> null
        }
    }

    fun nameError(input: String): String? {
        val name = input.trim()
        return when {
            name.isEmpty() -> "Course name is required."
            name.length < 2 -> "Use at least 2 characters."
            name.length > MAX_NAME_LENGTH -> "Keep the name to $MAX_NAME_LENGTH characters or fewer."
            else -> null
        }
    }

    fun instructorError(input: String): String? {
        val instructor = input.trim()
        return if (instructor.length > MAX_INSTRUCTOR_LENGTH) {
            "Keep the name to $MAX_INSTRUCTOR_LENGTH characters or fewer."
        } else {
            null
        }
    }

    fun normalizeCode(input: String): String = input.trim().uppercase(Locale.ROOT)
}
