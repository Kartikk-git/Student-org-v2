package com.kartik.studentorganizer.feature.setup

import com.kartik.studentorganizer.core.util.PhoneNumbers
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Pure rules for the student profile wizard. Kept free of Android/Room types so the
 * same checks are unit-tested and reused by the ViewModel step-by-step.
 */
object StudentProfileValidation {
    const val MAX_NAME_LENGTH = 60
    const val MAX_ROLL_LENGTH = 24
    const val MAX_PROGRAMME_LENGTH = 60
    const val MAX_BRANCH_LENGTH = 60
    const val MAX_SECTION_LENGTH = 4
    const val MAX_ADDRESS_LENGTH = 200

    private val ROLL_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9/_.-]*$")
    private val SECTION_PATTERN = Regex("^[A-Za-z0-9-]+$")
    private val MIN_DOB_MILLIS = LocalDate.of(1900, 1, 1)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    fun nameError(input: String): String? {
        val name = input.trim()
        return when {
            name.isEmpty() -> "Your name is required."
            name.length < 2 -> "Use at least 2 characters."
            name.length > MAX_NAME_LENGTH -> "Keep it to $MAX_NAME_LENGTH characters or fewer."
            else -> null
        }
    }

    fun rollNumberError(input: String): String? {
        val roll = input.trim()
        return when {
            roll.isEmpty() -> "Roll or enrollment number is required."
            roll.length < 2 -> "Use at least 2 characters."
            roll.length > MAX_ROLL_LENGTH -> "Keep it to $MAX_ROLL_LENGTH characters or fewer."
            !ROLL_PATTERN.matches(roll) -> "Use letters, numbers, dots, slashes or hyphens."
            else -> null
        }
    }

    fun programmeError(input: String): String? {
        val programme = input.trim()
        return when {
            programme.isEmpty() -> "Course or programme is required."
            programme.length < 2 -> "Use at least 2 characters."
            programme.length > MAX_PROGRAMME_LENGTH -> "Keep it to $MAX_PROGRAMME_LENGTH characters."
            else -> null
        }
    }

    fun branchError(input: String): String? {
        val branch = input.trim()
        return when {
            branch.isEmpty() -> "Branch or department is required."
            branch.length < 2 -> "Use at least 2 characters."
            branch.length > MAX_BRANCH_LENGTH -> "Keep it to $MAX_BRANCH_LENGTH characters."
            else -> null
        }
    }

    fun sectionError(input: String): String? {
        val section = input.trim()
        return when {
            section.isEmpty() -> "Section is required."
            section.length > MAX_SECTION_LENGTH -> "Keep it to $MAX_SECTION_LENGTH characters."
            !SECTION_PATTERN.matches(section) -> "Use letters, numbers or a hyphen."
            else -> null
        }
    }

    fun phoneError(input: String): String? = when {
        input.isBlank() -> "Phone number is required."
        !PhoneNumbers.isValid(input) -> "Enter a valid phone number (7–15 digits)."
        else -> null
    }

    fun guardianPhoneError(input: String): String? = when {
        input.isBlank() -> null
        !PhoneNumbers.isValid(input) -> "Enter a valid phone number (7–15 digits)."
        else -> null
    }

    fun addressError(input: String): String? =
        if (input.trim().length > MAX_ADDRESS_LENGTH) {
            "Keep the address to $MAX_ADDRESS_LENGTH characters."
        } else {
            null
        }

    fun dateOfBirthError(millis: Long?, now: Long = System.currentTimeMillis()): String? = when {
        millis == null -> null
        millis > now -> "Date of birth can't be in the future."
        millis < MIN_DOB_MILLIS -> "Check the year."
        else -> null
    }
}
