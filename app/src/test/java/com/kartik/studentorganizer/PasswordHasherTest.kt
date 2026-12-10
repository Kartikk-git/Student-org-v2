package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.security.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks down the password storage contract: no plaintext is ever persisted, the
 * same password produces different hashes, and malformed rows fail closed.
 */
class PasswordHasherTest {

    @Test
    fun `hash uses the expected pbkdf2 format and a random salt`() {
        val first = PasswordHasher.hash("correct horse")
        val second = PasswordHasher.hash("correct horse")

        val parts = first.split(":")
        assertEquals(4, parts.size)
        assertEquals("pbkdf2", parts[0])
        assertEquals("120000", parts[1])
        assertTrue(PasswordHasher.isHashed(first))
        assertNotEquals(first, second)
    }

    @Test
    fun `verify accepts the right password and rejects the wrong one`() {
        val stored = PasswordHasher.hash("Tr0ub4dor&3")

        assertTrue(PasswordHasher.verify("Tr0ub4dor&3", stored))
        assertFalse(PasswordHasher.verify("tr0ub4dor&3", stored))
        assertFalse(PasswordHasher.verify("", stored))
    }

    @Test
    fun `verify fails closed on malformed stored values`() {
        assertFalse(PasswordHasher.verify("x", ""))
        assertFalse(PasswordHasher.verify("x", "pbkdf2:notanumber:aa:bb"))
        assertFalse(PasswordHasher.verify("x", "pbkdf2:120000:abc:bb"))
        assertFalse(PasswordHasher.verify("x", "pbkdf2:120000:zz:bb"))
        assertFalse(PasswordHasher.verify("x", "pbkdf2:0:aa:bb"))
        assertFalse(PasswordHasher.verify("x", "pbkdf2:120000:aa"))
    }

    @Test
    fun `legacy plaintext values still verify and are detected as unhashed`() {
        assertTrue(PasswordHasher.verify("legacy123", "legacy123"))
        assertFalse(PasswordHasher.verify("other", "legacy123"))
        assertFalse(PasswordHasher.isHashed("legacy123"))
    }
}
