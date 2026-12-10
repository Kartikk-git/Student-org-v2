package com.kartik.studentorganizer.core.security

/**
 * Single place that decides how an email is stored and compared.
 *
 * Emails are trimmed and lower-cased before they touch the database, so
 * `Ada@Example.com` and `ada@example.com` are the same account. The Room column is
 * also declared `NOCASE` as a second line of defence.
 */
object EmailNormalizer {

    private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun normalize(raw: String): String = raw.trim().lowercase()

    fun isValid(raw: String): Boolean = EMAIL_PATTERN.matches(normalize(raw))
}
