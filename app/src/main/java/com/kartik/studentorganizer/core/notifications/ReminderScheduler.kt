package com.kartik.studentorganizer.core.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kartik.studentorganizer.R
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.util.TaskDates
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Schedules deadline and check-in reminders with AlarmManager and posts them
 * through [ReminderReceiver].
 *
 * [resync] is the single entry point: it cancels every alarm it previously
 * scheduled (tracked by task id in its own prefs file), then schedules the
 * current set from the repository + preference Flows. A reminder time that
 * already passed for a task due today or later is posted immediately once,
 * keyed by [ReminderTimes.taskReminderSignature], so enabling notifications
 * catches up on today's tasks without re-posting on every app resume.
 * It is idempotent, so app start, boot, settings changes and task edits can
 * all call it freely. Without the notification permission nothing is posted
 * or scheduled.
 */
class ReminderScheduler(
    private val context: Context,
    private val repository: OrganizerRepository,
    private val preferences: AppPreferences,
    statePrefsName: String = STATE_PREFS,
) {
    private val appContext: Context = context.applicationContext
    private val alarmManager: AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val statePrefs: SharedPreferences =
        appContext.getSharedPreferences(statePrefsName, Context.MODE_PRIVATE)

    /**
     * Never lets a scheduling failure crash the app. Callers run on the main
     * thread (app resume, settings toggles, task save), so exceptions from
     * AlarmManager or Room must stay inside this boundary.
     */
    suspend fun resync() = withContext(Dispatchers.IO) {
        resyncMutex.withLock {
            try {
                resyncInternal()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.e(TAG, "Could not sync reminders", error)
            }
        }
    }

    private suspend fun resyncInternal() {
        ensureChannels(appContext)
        cancelCheckIn()
        cancelTasks(readScheduledTaskIds(statePrefs))

        if (!preferences.taskRemindersEnabled.value) {
            // Turning task reminders off forgets what was delivered, so
            // enabling them again catches up on today's tasks.
            writeNotifiedSignatures(statePrefs, emptySet())
        }

        if (!hasPermission(appContext)) {
            writeScheduledTaskIds(statePrefs, emptySet())
            return
        }

        if (preferences.checkInReminderEnabled.value) {
            scheduleCheckIn()
        }

        if (!preferences.taskRemindersEnabled.value) {
            writeScheduledTaskIds(statePrefs, emptySet())
            return
        }

        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val today = LocalDate.now(zone)
        val lead = preferences.reminderLead.value
        val notified = readNotifiedSignatures(statePrefs).toMutableSet()
        val scheduled = mutableSetOf<Int>()

        repository.assignments.first()
            .filter { it.status != AssignmentStatus.COMPLETED }
            .forEach { assignment ->
                val dueDate = TaskDates.localDate(assignment.dueAt, zone)
                val triggerAt = ReminderTimes.taskInstant(dueDate, lead, zone)
                val signature = ReminderTimes.taskReminderSignature(
                    taskId = assignment.id,
                    dueDate = dueDate,
                    lead = lead,
                    title = assignment.title,
                )
                when (
                    ReminderTimes.taskReminderAction(
                        triggerAt = triggerAt,
                        dueDate = dueDate,
                        now = now,
                        today = today,
                        alreadyNotified = signature in notified,
                    )
                ) {
                    is TaskReminderAction.Schedule -> {
                        scheduleTask(
                            taskId = assignment.id,
                            title = assignment.title,
                            body = dueBody(assignment.title, dueDate.toString()),
                            instant = triggerAt,
                            signature = signature,
                        )
                        scheduled += assignment.id.toInt()
                    }

                    is TaskReminderAction.NotifyNow -> {
                        if (
                            postTaskNotification(
                                taskId = assignment.id,
                                title = assignment.title,
                                body = dueBody(assignment.title, dueDate.toString()),
                                signature = signature,
                            )
                        ) {
                            notified += signature
                        }
                    }

                    TaskReminderAction.Skip -> Unit
                }
            }
        writeScheduledTaskIds(statePrefs, scheduled)
    }

    private fun dueBody(title: String, dueDateText: String): String =
        "$title · Due $dueDateText"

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

    private fun scheduleTask(
        taskId: Long,
        title: String,
        body: String,
        instant: Instant,
        signature: String,
    ) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_TASK
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_SIGNATURE, signature)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(instant.toEpochMilli(), pending)
    }

    /**
     * Prefers an exact alarm, but exact-alarm access can be revoked or absent
     * (Android 12+ denies it by default for most apps). Fall back to an
     * inexact alarm instead of letting a SecurityException crash the process.
     */
    private fun setAlarm(triggerAtMillis: Long, pending: PendingIntent) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        if (canExact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending,
                )
                return
            } catch (denied: SecurityException) {
                Log.w(TAG, "Exact alarm denied; falling back to an inexact alarm", denied)
            }
        }
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pending,
            )
        } catch (denied: SecurityException) {
            Log.w(TAG, "Could not schedule reminder alarm", denied)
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
        runCatching { alarmManager.cancel(pending) }
            .onFailure { Log.w(TAG, "Could not cancel check-in reminder", it) }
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
            runCatching { alarmManager.cancel(pending) }
                .onFailure { Log.w(TAG, "Could not cancel task reminder $id", it) }
            pending.cancel()
        }
    }

    private fun postTaskNotification(
        taskId: Long,
        title: String,
        body: String,
        signature: String,
    ): Boolean {
        if (!hasPermission(appContext)) return false
        val posted = postNotification(
            context = appContext,
            channelId = CHANNEL_TASKS,
            notificationId = taskNotificationId(taskId),
            title = title,
            body = body,
        )
        if (posted) addNotifiedSignature(statePrefs, signature)
        return posted
    }

    companion object {
        private const val TAG = "ReminderScheduler"

        const val ACTION_TASK = "com.kartik.studentorganizer.action.TASK_REMINDER"
        const val ACTION_CHECK_IN = "com.kartik.studentorganizer.action.CHECK_IN_REMINDER"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val EXTRA_SIGNATURE = "signature"

        const val CHANNEL_TASKS = "task_reminders"
        const val CHANNEL_CHECK_IN = "daily_check_ins"
        const val CHECK_IN_REQUEST_CODE = 77

        private const val STATE_PREFS = "reminder_state"
        private const val KEY_SCHEDULED_IDS = "scheduled_task_ids"
        private const val KEY_NOTIFIED_SIGNATURES = "notified_task_signatures"
        private const val MAX_NOTIFIED_SIGNATURES = 200

        private val stateLock = Any()
        private val resyncMutex = Mutex()

        private fun defaultStatePreferences(context: Context): SharedPreferences =
            context.applicationContext
                .getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)

        private fun taskNotificationId(taskId: Long): Int = taskId.toInt() * 31 + 7

        private fun readScheduledTaskIds(prefs: SharedPreferences): Set<Int> =
            synchronized(stateLock) {
                prefs.getStringSet(KEY_SCHEDULED_IDS, emptySet())
                    ?.mapNotNull { it.toIntOrNull() }
                    ?.toSet()
                    .orEmpty()
            }

        private fun writeScheduledTaskIds(prefs: SharedPreferences, ids: Set<Int>) {
            synchronized(stateLock) {
                prefs.edit()
                    .putStringSet(KEY_SCHEDULED_IDS, ids.map { it.toString() }.toSet())
                    .apply()
            }
        }

        private fun readNotifiedSignatures(prefs: SharedPreferences): Set<String> =
            synchronized(stateLock) {
                prefs.getStringSet(KEY_NOTIFIED_SIGNATURES, emptySet())
                    ?.toSet()
                    .orEmpty()
            }

        private fun writeNotifiedSignatures(prefs: SharedPreferences, signatures: Set<String>) {
            synchronized(stateLock) {
                prefs.edit()
                    .putStringSet(
                        KEY_NOTIFIED_SIGNATURES,
                        signatures.take(MAX_NOTIFIED_SIGNATURES).toSet(),
                    )
                    .apply()
            }
        }

        private fun addNotifiedSignature(prefs: SharedPreferences, signature: String) {
            synchronized(stateLock) {
                val next = readNotifiedSignatures(prefs)
                    .minus(signature)
                    .plus(signature)
                writeNotifiedSignatures(prefs, next)
            }
        }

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

        /**
         * Builds and posts the notification for a fired alarm intent. Returns
         * true when Android accepted it. A delivered task reminder is recorded
         * here so the resync that follows does not post the same reminder again.
         */
        fun postFromIntent(context: Context, intent: Intent): Boolean {
            if (!hasPermission(context)) return false
            return try {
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
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
                val notificationId = if (isCheckIn) {
                    CHECK_IN_REQUEST_CODE
                } else {
                    taskNotificationId(taskId)
                }

                val posted = postNotification(
                    context = context,
                    channelId = channelId,
                    notificationId = notificationId,
                    title = title,
                    body = body,
                )
                if (posted && !isCheckIn) {
                    intent.getStringExtra(EXTRA_SIGNATURE)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { addNotifiedSignature(defaultStatePreferences(context), it) }
                }
                posted
            } catch (error: Exception) {
                Log.e(TAG, "Could not post reminder notification", error)
                false
            }
        }

        private fun postNotification(
            context: Context,
            channelId: String,
            notificationId: Int,
            title: String,
            body: String,
        ): Boolean = try {
            ensureChannels(context)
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
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(notificationId, notification)
            true
        } catch (error: Exception) {
            Log.e(TAG, "Could not post reminder notification", error)
            false
        }
    }
}
