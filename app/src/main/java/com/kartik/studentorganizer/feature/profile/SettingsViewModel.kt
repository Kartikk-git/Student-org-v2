package com.kartik.studentorganizer.feature.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.model.ReminderLead
import com.kartik.studentorganizer.core.notifications.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class ReminderSettingsUiState(
    val taskRemindersEnabled: Boolean = true,
    val lead: ReminderLead = ReminderLead.DAY_BEFORE,
    val checkInEnabled: Boolean = false,
)

/**
 * Owns the reminder choices on the Profile screen. Every change is written
 * straight to [AppPreferences] (the real store the notifications step will
 * read); there is no local-only copy that could drift.
 */
class SettingsViewModel(
    private val preferences: AppPreferences,
    private val reminders: ReminderScheduler,
) : ViewModel() {

    val uiState: StateFlow<ReminderSettingsUiState> = combine(
        preferences.taskRemindersEnabled,
        preferences.reminderLead,
        preferences.checkInReminderEnabled,
    ) { taskEnabled, lead, checkInEnabled ->
        ReminderSettingsUiState(
            taskRemindersEnabled = taskEnabled,
            lead = lead,
            checkInEnabled = checkInEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReminderSettingsUiState(),
    )

    fun setTaskRemindersEnabled(enabled: Boolean) {
        preferences.setTaskRemindersEnabled(enabled)
        resync()
    }

    fun setLead(lead: ReminderLead) {
        preferences.setReminderLead(lead)
        resync()
    }

    fun setCheckInEnabled(enabled: Boolean) {
        preferences.setCheckInReminderEnabled(enabled)
        resync()
    }

    private fun resync() {
        viewModelScope.launch { reminders.resync() }
    }

    companion object {
        fun factory(
            preferences: AppPreferences,
            reminders: ReminderScheduler,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(preferences, reminders) }
        }
    }
}
