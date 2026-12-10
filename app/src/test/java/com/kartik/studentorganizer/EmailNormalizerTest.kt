package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.security.EmailNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailNormalizerTest {

    @Test
    fun `normalize trims and lowercases`() {
        assertEquals("ada@example.com", EmailNormalizer.normalize("  Ada@Example.COM "))
    }

    @Test
    fun `isValid accepts ordinary addresses`() {
        assertTrue(EmailNormalizer.isValid("ada@example.com"))
        assertTrue(EmailNormalizer.isValid("  ADA@EXAMPLE.COM "))
        assertTrue(EmailNormalizer.isValid("student.one+notes@school.edu"))
    }

    @Test
    fun `isValid rejects broken addresses`() {
        assertFalse(EmailNormalizer.isValid(""))
        assertFalse(EmailNormalizer.isValid("ada"))
        assertFalse(EmailNormalizer.isValid("ada@example"))
        assertFalse(EmailNormalizer.isValid("ada @example.com"))
        assertFalse(EmailNormalizer.isValid("@example.com"))
        assertFalse(EmailNormalizer.isValid("ada@.com"))
    }
}
