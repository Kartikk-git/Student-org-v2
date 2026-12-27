package com.kartik.studentorganizer.core.model

/**
 * How this installation is being used. The choice is made once after onboarding
 * and stored in [com.kartik.studentorganizer.core.data.prefs.AppPreferences].
 *
 * Older installs that finished onboarding before modes existed fall back to
 * [SELF] so their local account and data keep working untouched.
 */
enum class AppMode(val storageValue: String) {
    SELF("SELF"),
    ORGANIZATION("ORGANIZATION");

    companion object {
        fun fromStorage(value: String?): AppMode? =
            entries.firstOrNull { it.storageValue == value }
    }
}
