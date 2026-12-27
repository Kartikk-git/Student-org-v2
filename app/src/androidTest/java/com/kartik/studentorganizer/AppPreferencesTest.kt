package com.kartik.studentorganizer

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.model.AppMode
import com.kartik.studentorganizer.core.model.ReminderLead
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppPreferencesTest {

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private val names = mutableListOf<String>()

    private fun freshPreferences(): Pair<AppPreferences, String> {
        val name = "test_prefs_${UUID.randomUUID()}"
        names += name
        return AppPreferences(context, name) to name
    }

    @After
    fun tearDown() {
        names.forEach { context.deleteSharedPreferences(it) }
    }

    @Test
    fun reminderDefaultsAreTasksOnDayBeforeAndCheckInOff() {
        val (prefs, _) = freshPreferences()

        assertTrue(prefs.taskRemindersEnabled.value)
        assertEquals(ReminderLead.DAY_BEFORE, prefs.reminderLead.value)
        assertFalse(prefs.checkInReminderEnabled.value)
    }

    @Test
    fun reminderChoicesPersistAcrossInstances() {
        val (prefs, name) = freshPreferences()
        prefs.setTaskRemindersEnabled(false)
        prefs.setReminderLead(ReminderLead.HOUR_BEFORE)
        prefs.setCheckInReminderEnabled(true)

        val reloaded = AppPreferences(context, name)
        assertFalse(reloaded.taskRemindersEnabled.value)
        assertEquals(ReminderLead.HOUR_BEFORE, reloaded.reminderLead.value)
        assertTrue(reloaded.checkInReminderEnabled.value)
    }

    @Test
    fun reminderChoicesSurviveSignOutWhileIdentityClears() {
        val (prefs, name) = freshPreferences()
        prefs.signIn(userId = 7L, displayName = "Kartik", email = "kartik@example.com")
        prefs.setTaskRemindersEnabled(false)
        prefs.setReminderLead(ReminderLead.MORNING_OF)
        prefs.setCheckInReminderEnabled(true)

        prefs.signOut()

        assertFalse(prefs.isLoggedIn.value)
        assertEquals("", prefs.displayName.value)
        val reloaded = AppPreferences(context, name)
        assertFalse(reloaded.taskRemindersEnabled.value)
        assertEquals(ReminderLead.MORNING_OF, reloaded.reminderLead.value)
        assertTrue(reloaded.checkInReminderEnabled.value)
    }

    @Test
    fun newInstallHasNoModeBeforeOnboardingFinishes() {
        val (prefs, _) = freshPreferences()

        assertFalse(prefs.onboardingCompleted.value)
        assertNull(prefs.appMode.value)
    }

    @Test
    fun finishingOnboardingLeavesModeUndecidedUntilChosen() {
        val (prefs, name) = freshPreferences()

        prefs.completeOnboarding()

        assertTrue(prefs.onboardingCompleted.value)
        assertNull(prefs.appMode.value)
        val reloaded = AppPreferences(context, name)
        assertTrue(reloaded.onboardingCompleted.value)
        assertNull(reloaded.appMode.value)
    }

    @Test
    fun chosenModePersistsAndSurvivesSignOut() {
        val (prefs, name) = freshPreferences()
        prefs.completeOnboarding()

        prefs.setAppMode(AppMode.ORGANIZATION)
        assertEquals(AppMode.ORGANIZATION, AppPreferences(context, name).appMode.value)

        prefs.signOut()
        assertFalse(prefs.isLoggedIn.value)
        assertEquals(AppMode.ORGANIZATION, prefs.appMode.value)

        prefs.setAppMode(AppMode.SELF)
        assertEquals(AppMode.SELF, AppPreferences(context, name).appMode.value)
    }

    @Test
    fun legacyCompletedInstallDefaultsToSelf() {
        // Simulates an install that finished onboarding before modes existed:
        // onboarding flag is set, but no app_mode key was ever written.
        val name = "test_prefs_${UUID.randomUUID()}"
        names += name
        context.getSharedPreferences(name, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("onboarding_completed", true)
            .commit()

        val prefs = AppPreferences(context, name)

        assertTrue(prefs.onboardingCompleted.value)
        assertEquals(AppMode.SELF, prefs.appMode.value)
        // The default is persisted so later reads are stable.
        assertEquals(AppMode.SELF, AppPreferences(context, name).appMode.value)
    }

    @Test
    fun completingOnboardingAgainResetsModeChoice() {
        val (prefs, name) = freshPreferences()
        prefs.completeOnboarding()
        prefs.setAppMode(AppMode.SELF)

        prefs.completeOnboarding()

        assertNull(prefs.appMode.value)
        assertNull(AppPreferences(context, name).appMode.value)
    }
}
