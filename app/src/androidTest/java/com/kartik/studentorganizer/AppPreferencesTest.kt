package com.kartik.studentorganizer

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.model.ReminderLead
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
