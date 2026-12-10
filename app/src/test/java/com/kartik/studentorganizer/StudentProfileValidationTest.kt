package com.kartik.studentorganizer

import com.kartik.studentorganizer.feature.setup.StudentProfileValidation
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StudentProfileValidationTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `name follows the account rule`() {
        assertNotNull(StudentProfileValidation.nameError(""))
        assertNotNull(StudentProfileValidation.nameError("A"))
        assertNull(StudentProfileValidation.nameError("Ada Lovelace"))
    }

    @Test
    fun `roll number is required and safe`() {
        assertNotNull(StudentProfileValidation.rollNumberError(""))
        assertNotNull(StudentProfileValidation.rollNumberError("A"))
        assertNotNull(StudentProfileValidation.rollNumberError("CS 22"))
        assertNull(StudentProfileValidation.rollNumberError("CS22B1042"))
        assertNull(StudentProfileValidation.rollNumberError("2022/CS/1042"))
    }

    @Test
    fun `programme branch and section are required`() {
        assertNotNull(StudentProfileValidation.programmeError(""))
        assertNull(StudentProfileValidation.programmeError("B.Tech"))
        assertNotNull(StudentProfileValidation.branchError(""))
        assertNull(StudentProfileValidation.branchError("Computer Science"))
        assertNotNull(StudentProfileValidation.sectionError(""))
        assertNotNull(StudentProfileValidation.sectionError("A B"))
        assertNull(StudentProfileValidation.sectionError("A"))
    }

    @Test
    fun `phone accepts common formats and rejects junk`() {
        assertNull(StudentProfileValidation.phoneError("+91 98765 43210"))
        assertNull(StudentProfileValidation.phoneError("9876543210"))
        assertNotNull(StudentProfileValidation.phoneError(""))
        assertNotNull(StudentProfileValidation.phoneError("12345"))
        assertNotNull(StudentProfileValidation.phoneError("call me"))
    }

    @Test
    fun `guardian phone stays optional`() {
        assertNull(StudentProfileValidation.guardianPhoneError(""))
        assertNull(StudentProfileValidation.guardianPhoneError("9876543210"))
        assertNotNull(StudentProfileValidation.guardianPhoneError("12"))
    }

    @Test
    fun `address is optional but bounded`() {
        assertNull(StudentProfileValidation.addressError(""))
        assertNotNull(
            StudentProfileValidation.addressError(
                "x".repeat(StudentProfileValidation.MAX_ADDRESS_LENGTH + 1),
            ),
        )
    }

    @Test
    fun `date of birth is optional but cannot be future or absurd`() {
        assertNull(StudentProfileValidation.dateOfBirthError(null, now))
        assertNull(StudentProfileValidation.dateOfBirthError(now - 86_400_000L, now))
        assertNotNull(StudentProfileValidation.dateOfBirthError(now + 86_400_000L, now))
        assertNotNull(StudentProfileValidation.dateOfBirthError(-3_000_000_000_000L, now))
    }
}
