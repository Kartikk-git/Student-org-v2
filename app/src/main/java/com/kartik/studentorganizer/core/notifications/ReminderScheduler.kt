package com.kartik.studentorganizer.core.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kartik.studentorganizer.R
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.util.TaskDates
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Schedules deadline and check-in reminders with AlarmManager and posts them
 * through [ReminderReceiver].
 *
 * [resync] is the single entry point: it cancels every alarm it previously
 * scheduled (tracked by task id in its own prefs file), then schedules the
 * current set from the repository + preference Flows. It is idempotent, so app
 * start, boot, settings changes and task edits can all call it freely.
 * Without the notification permission nothing is scheduled.
 */
class ReminderScheduler(
    private val context: Context,
    private val repository: OrganizerRepository,
    private val preferences: AppPreferences,
) {
    private val appContext: Context = context.applicationContext
    private val alarmManager: AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val statePrefs = appContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)

    suspend fun resync() = withContext(Dispatchers.IO) {
        ensureChannels(appContext)
        cancelCheckIn()
        cancelTasks(scheduledTaskIds())

        if (!hasPermission(appContext)) {
            saveScheduledTaskIds(emptySet())
            return@withContext
        }

        if (preferences.checkInReminderEnabled.value) {
            scheduleCheckIn()
        }

        val scheduled = mutableSetOf<Int>()
        if (preferences.taskRemindersEnabled.value) {
            val now = Instant.now()
            repository.assignments.first()
                .filter { it.status != AssignmentStatus.COMPLETED }
                .forEach { assignment ->
                    val dueDate = TaskDates.localDate(assignment.dueAt)
                    val instant = ReminderTimes.taskInstant(dueDate, preferences.reminderLead.value)
                    if (instant.isAfter(now)) {
                        scheduleTask(
                            taskId = assignment.id,
                            title = assignment.title,
                            body = dueBody(assignment.title, dueDate.toString()),
                            instant = instant,
                        )
                        scheduled += assignment.id.toInt()
                    }
                }
        }
        saveScheduledTaskIds(scheduled)
    }

    private fun dueBody(title: String, dueDateText: String): String = "$title · Due $dueDateText"

    private fun scheduleCheckIn() {
        val instant = ReminderTimes.nextCheckInInstant(Instant.now())
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_CHECK_IN
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            CHECK_IN_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(instant.toEpochMilli(), pending)
    }

    private fun scheduleTask(taskId: Long, title: String, body: String, instant: Instant) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_TASK
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(instant.toEpochMilli(), pending)
    }

    private fun setAlarm(triggerAtMillis: Long, pending: PendingIntent) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pending,
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pending,
            )
        }
    }

    private fun cancelCheckIn() {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_CHECK_IN
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            CHECK_IN_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pending)
        pending.cancel()
    }

    private fun cancelTasks(ids: Set<Int>) {
        ids.forEach { id ->
            val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                action = ACTION_TASK
            }
            val pending = PendingIntent.getBroadcast(
                appContext,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    private fun scheduledTaskIds(): Set<Int> =
        statePrefs.getStringSet(KEY_SCHEDULED_IDS, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            .orEmpty()

    private fun saveScheduledTaskIds(ids: Set<Int>) {
        statePrefs.edit()
            .putStringSet(KEY_SCHEDULED_IDS, ids.map { it.toString() }.toSet())
            .apply()
    }

    companion object {
        const val ACTION_TASK = "com.kartik.studentorganizer.action.TASK_REMINDER"
        const val ACTION_CHECK_IN = "com.kartik.studentorganizer.action.CHECK_IN_REMINDER"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"

        const val CHANNEL_TASKS = "task_reminders"
        const val CHANNEL_CHECK_IN = "daily_check_ins"
        const val CHECK_IN_REQUEST_CODE = 77

        private const val STATE_PREFS = "reminder_state"
        private const val KEY_SCHEDULED_IDS = "scheduled_task_ids"

        fun hasPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED

        fun ensureChannels(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_TASKS,
                    context.getString(R.string.reminder_channel_tasks),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = context.getString(R.string.reminder_channel_tasks_desc) },
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_CHECK_IN,
                    context.getString(R.string.reminder_channel_checkin),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = context.getString(R.string.reminder_channel_checkin_desc) },
            )
        }

        /** Builds and posts the notification for a fired alarm intent. */
        fun postFromIntent(context: Context, intent: Intent) {
            if (!hasPermission(context)) return
            val isCheckIn = intent.action == ACTION_CHECK_IN
            val title = if (isCheckIn) {
                context.getString(R.string.notification_checkin_title)
            } else {
                intent.getStringExtra(EXTRA_TITLE)
                    ?: context.getString(R.string.notification_task_title)
            }
            val body = if (isCheckIn) {
                context.getString(R.string.notification_checkin_body)
            } else {
                intent.getStringExtra(EXTRA_BODY).orEmpty()
            }
            val channelId = if (isCheckIn) CHANNEL_CHECK_IN else CHANNEL_TASKS
            val notificationId = if (isCheckIn) {
                CHECK_IN_REQUEST_CODE
            } else {
                intent.getLongExtra(EXTRA_TASK_ID, 0L).toInt() * 31 + 7
            }

            val launchIntent = Intent(context, com.kartik.studentorganizer.MainActivity::class.java)
                .apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
            val contentIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_reminder)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build()
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(notificationId, notification)
        }
    }
}
