package com.kartik.studentorganizer

import com.kartik.studentorganizer.feature.auth.AuthValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidationTest {

    @Test
    fun `name is required and must be meaningful`() {
        assertNotNull(AuthValidation.nameError(""))
        assertNotNull(AuthValidation.nameError("   "))
        assertNotNull(AuthValidation.nameError("A"))
        assertNull(AuthValidation.nameError("Kartik"))
        assertNull(AuthValidation.nameError("  Ada Lovelace "))
    }

    @Test
    fun `email is required and must look like an address`() {
        assertNotNull(AuthValidation.emailError(""))
        assertNotNull(AuthValidation.emailError("not-an-email"))
        assertNotNull(AuthValidation.emailError("a@b"))
        assertNull(AuthValidation.emailError("ada@example.com"))
    }

    @Test
    fun `password requires at least eight characters`() {
        assertNotNull(AuthValidation.passwordError(""))
        assertNotNull(AuthValidation.passwordError("short"))
        assertNotNull(AuthValidation.passwordError("1234567"))
        assertNull(AuthValidation.passwordError("12345678"))
    }

    @Test
    fun `confirmation must match the password`() {
        assertNotNull(AuthValidation.confirmPasswordError("password1", ""))
        assertNotNull(AuthValidation.confirmPasswordError("password1", "password2"))
        assertNull(AuthValidation.confirmPasswordError("password1", "password1"))
    }

    @Test
    fun `minimum length constant stays in sync with messaging`() {
        assertEquals(8, AuthValidation.MIN_PASSWORD_LENGTH)
    }
}
