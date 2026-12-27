package com.kartik.studentorganizer.core.notifications

import com.kartik.studentorganizer.core.model.ReminderLead
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** What [ReminderScheduler] should do for one open task during a resync. */
sealed interface TaskReminderAction {
    /** The reminder time is still ahead: arm an alarm for [instant]. */
    data class Schedule(val instant: Instant) : TaskReminderAction

    /** The reminder time already passed but the task is still current: post now. */
    data class NotifyNow(val instant: Instant) : TaskReminderAction

    /** Nothing to do: the task is overdue, or this reminder was already delivered. */
    data object Skip : TaskReminderAction
}

/**
 * Pure reminder-time rules. Task due dates are stored as local-midnight millis,
 * so "due" starts at 00:00 on the due day: Day before = previous day 18:00,
 * Morning of = due day 08:00, Hour before = one hour before that midnight.
 * The daily check-in reminder fires at 18:00.
 */
object ReminderTimes {

    val CHECK_IN_TIME: LocalTime = LocalTime.of(18, 0)

    fun taskInstant(
        dueDate: LocalDate,
        lead: ReminderLead,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Instant = when (lead) {
        ReminderLead.DAY_BEFORE -> dueDate.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
        ReminderLead.MORNING_OF -> dueDate.atTime(8, 0).atZone(zone).toInstant()
        ReminderLead.HOUR_BEFORE -> dueDate.atStartOfDay(zone).minusHours(1).toInstant()
    }

    /**
     * Stable delivery key for one task reminder. A change to the due date, lead
     * choice or title produces a new key, so the updated reminder can be sent.
     */
    fun taskReminderSignature(
        taskId: Long,
        dueDate: LocalDate,
        lead: ReminderLead,
        title: String,
    ): String = "$taskId:$dueDate:${lead.name}:${title.trim().hashCode()}"

    /**
     * Decides whether a task reminder is armed, delivered immediately, or
     * skipped. A reminder that fired while the app was not running (or before
     * notification permission was granted) is caught up as long as the task is
     * due today or later; overdue tasks are never notified late.
     */
    fun taskReminderAction(
        triggerAt: Instant,
        dueDate: LocalDate,
        now: Instant,
        today: LocalDate,
        alreadyNotified: Boolean,
    ): TaskReminderAction = when {
        triggerAt.isAfter(now) -> TaskReminderAction.Schedule(triggerAt)
        alreadyNotified -> TaskReminderAction.Skip
        dueDate.isBefore(today) -> TaskReminderAction.Skip
        else -> TaskReminderAction.NotifyNow(triggerAt)
    }

    /** Next 18:00 strictly after [now]. */
    fun nextCheckIn(now: LocalDateTime): LocalDateTime {
        val today = now.toLocalDate().atTime(CHECK_IN_TIME)
        return if (now.isBefore(today)) today else today.plusDays(1)
    }

    fun nextCheckInInstant(
        now: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Instant = nextCheckIn(LocalDateTime.ofInstant(now, zone)).atZone(zone).toInstant()
}
