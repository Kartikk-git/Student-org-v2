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
import com.kartik.studentorganizer.core.notifications.ReminderScheduler
import com.kartik.studentorganizer.core.util.TaskDates
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderSchedulerTest {

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private val prefsName = "test_scheduler_${UUID.randomUUID()}"
    private val db: AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val repository = OrganizerRepository(db)
    private val preferences = AppPreferences(context, prefsName)
    private val scheduler = ReminderScheduler(context, repository, preferences)

    @After
    fun tearDown() {
        db.close()
        context.deleteSharedPreferences(prefsName)
    }

    @Test
    fun ensureChannelsCreatesBothChannels() {
        ReminderScheduler.ensureChannels(context)

        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(manager.getNotificationChannel(ReminderScheduler.CHANNEL_TASKS))
        assertNotNull(manager.getNotificationChannel(ReminderScheduler.CHANNEL_CHECK_IN))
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
        runCatching {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(
                    context.packageName,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
        }
        assumeTrue(ReminderScheduler.hasPermission(context))

        ReminderScheduler.ensureChannels(context)
        ReminderScheduler.postFromIntent(
            context,
            Intent().setAction(ReminderScheduler.ACTION_CHECK_IN),
        )

        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val posted = manager.activeNotifications.any {
            it.id == ReminderScheduler.CHECK_IN_REQUEST_CODE
        }
        manager.cancel(ReminderScheduler.CHECK_IN_REQUEST_CODE)
        org.junit.Assert.assertTrue(posted)
    }
}
