package com.kartik.studentorganizer.core.data.prefs

import android.content.Context
import com.kartik.studentorganizer.core.designsystem.theme.ThemeMode
import com.kartik.studentorganizer.core.model.AppMode
import com.kartik.studentorganizer.core.model.ReminderLead
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight app + session preferences.
 *
 * Kept behind this class so screens never know whether storage is SharedPreferences
 * or (later) DataStore. Only the session identity lives here - passwords stay in
 * Room as PBKDF2 hashes and profile details live in their own table.
 */
class AppPreferences(
    context: Context,
    prefsName: String = PREFS_NAME,
) {
    private val prefs = context.applicationContext
        .getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private val _onboardingCompleted =
        MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false))
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    // New installs finish onboarding with an explicit UNDECIDED marker so they
    // always see the Organization/Self choice, even after process death. An
    // install from before modes existed has no stored key and keeps its local
    // Self account by default.
    private val _appMode = MutableStateFlow(initialAppMode())
    val appMode: StateFlow<AppMode?> = _appMode.asStateFlow()

    private fun initialAppMode(): AppMode? {
        val stored = prefs.getString(KEY_APP_MODE, null)
        if (stored != null) {
            return if (stored == MODE_UNDECIDED) null else AppMode.fromStorage(stored)
        }
        if (!prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)) return null
        prefs.edit().putString(KEY_APP_MODE, AppMode.SELF.storageValue).apply()
        return AppMode.SELF
    }

    private val _themeMode =
        MutableStateFlow(ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null)))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(prefs.getBoolean(KEY_LOGGED_IN, false))
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _userId = MutableStateFlow(prefs.getLong(KEY_USER_ID, NO_USER))
    val userId: StateFlow<Long> = _userId.asStateFlow()

    private val _displayName = MutableStateFlow(prefs.getString(KEY_DISPLAY_NAME, null).orEmpty())
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _email = MutableStateFlow(prefs.getString(KEY_EMAIL, null).orEmpty())
    val email: StateFlow<String> = _email.asStateFlow()

    // Reminder choices are device-level settings: they persist across sign-out
    // (only identity fields are cleared there) and are read by the notifications
    // step when alert delivery lands.
    private val _taskRemindersEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_TASK_REMINDERS_ENABLED, true))
    val taskRemindersEnabled: StateFlow<Boolean> = _taskRemindersEnabled.asStateFlow()

    private val _reminderLead =
        MutableStateFlow(ReminderLead.fromStorage(prefs.getString(KEY_REMINDER_LEAD, null)))
    val reminderLead: StateFlow<ReminderLead> = _reminderLead.asStateFlow()

    private val _checkInReminderEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_CHECKIN_REMINDER_ENABLED, false))
    val checkInReminderEnabled: StateFlow<Boolean> = _checkInReminderEnabled.asStateFlow()

    fun completeOnboarding() {
        prefs.edit()
            .putBoolean(KEY_ONBOARDING_COMPLETED, true)
            .putString(KEY_APP_MODE, MODE_UNDECIDED)
            .apply()
        _onboardingCompleted.value = true
        _appMode.value = null
    }

    fun setAppMode(mode: AppMode) {
        prefs.edit().putString(KEY_APP_MODE, mode.storageValue).apply()
        _appMode.value = mode
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
        _themeMode.value = mode
    }

    fun setTaskRemindersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TASK_REMINDERS_ENABLED, enabled).apply()
        _taskRemindersEnabled.value = enabled
    }

    fun setReminderLead(lead: ReminderLead) {
        prefs.edit().putString(KEY_REMINDER_LEAD, lead.name).apply()
        _reminderLead.value = lead
    }

    fun setCheckInReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHECKIN_REMINDER_ENABLED, enabled).apply()
        _checkInReminderEnabled.value = enabled
    }

    fun signIn(
        userId: Long,
        displayName: String,
        email: String,
    ) {
        val cleanName = displayName.trim().ifBlank { "Student" }
        val cleanEmail = email.trim().lowercase()
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putLong(KEY_USER_ID, userId)
            .putString(KEY_DISPLAY_NAME, cleanName)
            .putString(KEY_EMAIL, cleanEmail)
            .apply()
        _isLoggedIn.value = true
        _userId.value = userId
        _displayName.value = cleanName
        _email.value = cleanEmail
    }

    /** Refreshes identity fields after the account row was re-read on launch. */
    fun updateSession(userId: Long, displayName: String, email: String) {
        val cleanName = displayName.trim().ifBlank { "Student" }
        val cleanEmail = email.trim().lowercase()
        prefs.edit()
            .putLong(KEY_USER_ID, userId)
            .putString(KEY_DISPLAY_NAME, cleanName)
            .putString(KEY_EMAIL, cleanEmail)
            .apply()
        _userId.value = userId
        _displayName.value = cleanName
        _email.value = cleanEmail
    }

    fun signOut() {
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, false)
            .putLong(KEY_USER_ID, NO_USER)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_EMAIL)
            .apply()
        _isLoggedIn.value = false
        _userId.value = NO_USER
        _displayName.value = ""
        _email.value = ""
    }

    private companion object {
        const val PREFS_NAME = "student_organizer_prefs"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_APP_MODE = "app_mode"
        const val MODE_UNDECIDED = "UNDECIDED"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_LOGGED_IN = "logged_in"
        const val KEY_USER_ID = "user_id"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_EMAIL = "email"
        const val KEY_TASK_REMINDERS_ENABLED = "task_reminders_enabled"
        const val KEY_REMINDER_LEAD = "reminder_lead"
        const val KEY_CHECKIN_REMINDER_ENABLED = "checkin_reminder_enabled"
        const val NO_USER = 0L
    }
}
