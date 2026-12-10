package com.kartik.studentorganizer.feature.auth

import com.kartik.studentorganizer.core.security.EmailNormalizer

/**
 * Pure, testable form rules. The ViewModel owns *when* these run; this object only
 * decides what is wrong. Keeping it free of Android/Compose types means the rules
 * are covered by fast JVM unit tests.
 */
object AuthValidation {

    const val MIN_PASSWORD_LENGTH = 8

    fun nameError(raw: String): String? = when {
        raw.isBlank() -> "Enter your name."
        raw.trim().length < 2 -> "That name looks too short."
        else -> null
    }

    fun emailError(raw: String): String? = when {
        raw.isBlank() -> "Enter your email address."
        !EmailNormalizer.isValid(raw) -> "That email address doesn't look right."
        else -> null
    }

    fun passwordError(raw: String): String? = when {
        raw.isEmpty() -> "Enter a password."
        raw.length < MIN_PASSWORD_LENGTH -> "Use at least $MIN_PASSWORD_LENGTH characters."
        else -> null
    }

    fun confirmPasswordError(password: String, confirm: String): String? = when {
        confirm.isEmpty() -> "Repeat your password."
        confirm != password -> "Those passwords don't match."
        else -> null
    }
}
