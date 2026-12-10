package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.util.PhoneNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {

    @Test
    fun `normalize keeps digits and a leading plus`() {
        assertEquals("+919876543210", PhoneNumbers.normalize(" +91 98765-43210 "))
        assertEquals("9876543210", PhoneNumbers.normalize("(987) 654 3210"))
    }

    @Test
    fun `validity is based on the normalized digits`() {
        assertTrue(PhoneNumbers.isValid("+91 98765 43210"))
        assertTrue(PhoneNumbers.isValid("9876543210"))
        assertFalse(PhoneNumbers.isValid("12345"))
        assertFalse(PhoneNumbers.isValid("+91 98765 43210 9999"))
        assertFalse(PhoneNumbers.isValid(""))
    }
}
