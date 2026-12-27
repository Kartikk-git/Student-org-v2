package com.kartik.studentorganizer

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.notifications.ReminderReceiver
import com.kartik.studentorganizer.core.notifications.ReminderScheduler
import com.kartik.studentorganizer.core.notifications.ReminderTimes
import com.kartik.studentorganizer.core.util.TaskDates
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderSchedulerTest {

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private val prefsName = "test_scheduler_${UUID.randomUUID()}"
    private val statePrefsName = "test_reminder_state_${UUID.randomUUID()}"
    private val db: AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val repository = OrganizerRepository(db)
    private val preferences = AppPreferences(context, prefsName)
    private val scheduler =
        ReminderScheduler(context, repository, preferences, statePrefsName)
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @After
    fun tearDown() {
        db.close()
        context.deleteSharedPreferences(prefsName)
        context.deleteSharedPreferences(statePrefsName)
    }

    private fun notificationId(taskId: Long): Int = taskId.toInt() * 31 + 7

    private fun grantNotificationPermission() {
        runCatching {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(
                    context.packageName,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
        }
        assumeTrue(ReminderScheduler.hasPermission(context))
    }

    @Test
    fun ensureChannelsCreatesBothChannels() {
        ReminderScheduler.ensureChannels(context)

        assertNotNull(notificationManager.getNotificationChannel(ReminderScheduler.CHANNEL_TASKS))
        assertNotNull(
            notificationManager.getNotificationChannel(ReminderScheduler.CHANNEL_CHECK_IN),
        )
    }

    @Test
    fun resyncCompletesWithEnabledRemindersAndFutureTask() = runBlocking {
        preferences.setTaskRemindersEnabled(true)
        preferences.setCheckInReminderEnabled(true)
        repository.saveAssignment(
            Assignment(
                title = "Future lab",
                dueAt = TaskDates.startOfDay(LocalDate.now().plusDays(2)),
            ),
        )

        scheduler.resync()
        Unit
    }

    @Test
    fun checkInIntentPostsNotificationWhenPermissionGranted() {
        grantNotificationPermission()

        ReminderScheduler.ensureChannels(context)
        ReminderScheduler.postFromIntent(
            context,
            Intent().setAction(ReminderScheduler.ACTION_CHECK_IN),
        )

        val posted = notificationManager.activeNotifications.any {
            it.id == ReminderScheduler.CHECK_IN_REQUEST_CODE
        }
        notificationManager.cancel(ReminderScheduler.CHECK_IN_REQUEST_CODE)
        assertTrue(posted)
    }

    @Test
    fun resyncPostsTaskDueTodayOnceAndAgainAfterReEnabling() = runBlocking {
        grantNotificationPermission()
        preferences.setTaskRemindersEnabled(true)
        val taskId = repository.saveAssignment(
            Assignment(
                title = "Today lab",
                dueAt = TaskDates.startOfDay(LocalDate.now()),
            ),
        )
        val id = notificationId(taskId)

        scheduler.resync()
        assertTrue(
            "Task due today should be posted immediately",
            notificationManager.activeNotifications.any { it.id == id },
        )

        // A second resync (for example on app resume) does not re-post it.
        notificationManager.cancel(id)
        scheduler.resync()
        assertFalse(
            "Delivered reminder should not be posted again on the next resync",
            notificationManager.activeNotifications.any { it.id == id },
        )

        // Turning reminders off and on again catches up on today's task again.
        preferences.setTaskRemindersEnabled(false)
        scheduler.resync()
        preferences.setTaskRemindersEnabled(true)
        scheduler.resync()
        val reposted = notificationManager.activeNotifications.any { it.id == id }
        notificationManager.cancel(id)
        assertTrue("Re-enabling reminders should catch up on today's task", reposted)
    }

    @Test
    fun overdueTaskIsNotPostedOnResync() = runBlocking {
        grantNotificationPermission()
        preferences.setTaskRemindersEnabled(true)
        val taskId = repository.saveAssignment(
            Assignment(
                title = "Yesterday lab",
                dueAt = TaskDates.startOfDay(LocalDate.now().minusDays(1)),
            ),
        )

        scheduler.resync()
        assertFalse(
            notificationManager.activeNotifications.any { it.id == notificationId(taskId) },
        )
    }

    @Test
    fun firedTaskAlarmRecordsDeliverySoResyncDoesNotDuplicate() = runBlocking {
        grantNotificationPermission()
        preferences.setTaskRemindersEnabled(true)
        val taskId = repository.saveAssignment(
            Assignment(
                title = "Today lab",
                dueAt = TaskDates.startOfDay(LocalDate.now()),
            ),
        )
        val id = notificationId(taskId)
        notificationManager.cancel(id)
        // Simulate the alarm firing while the app was in the background. The
        // default state prefs are the ones the real receiver writes to, so
        // match the scheduler to them for this assertion.
        val defaultStateName = "reminder_state"
        context.deleteSharedPreferences(defaultStateName)
        ReminderScheduler.postFromIntent(
            context,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_TASK
                putExtra(ReminderScheduler.EXTRA_TASK_ID, taskId)
                putExtra(ReminderScheduler.EXTRA_TITLE, "Today lab")
                putExtra(ReminderScheduler.EXTRA_BODY, "Today lab · Due today")
                putExtra(
                    ReminderScheduler.EXTRA_SIGNATURE,
                    ReminderTimes.taskReminderSignature(
                        taskId = taskId,
                        dueDate = LocalDate.now(),
                        lead = preferences.reminderLead.value,
                        title = "Today lab",
                    ),
                )
            },
        )
        assertTrue(notificationManager.activeNotifications.any { it.id == id })

        notificationManager.cancel(id)
        val productionScheduler =
            ReminderScheduler(context, repository, preferences, defaultStateName)
        productionScheduler.resync()
        assertFalse(
            notificationManager.activeNotifications.any { it.id == id },
        )
        context.deleteSharedPreferences(defaultStateName)
        Unit
    }
}
