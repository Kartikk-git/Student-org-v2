package com.kartik.studentorganizer.core.util

/** Normalises and validates phone numbers without assuming a country code. */
object PhoneNumbers {
    private val PATTERN = Regex("^\\+?\\d{7,15}$")

    fun normalize(input: String): String {
        val trimmed = input.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        return if (hasPlus) "+$digits" else digits
    }

    fun isValid(input: String): Boolean = PATTERN.matches(normalize(input))
}
