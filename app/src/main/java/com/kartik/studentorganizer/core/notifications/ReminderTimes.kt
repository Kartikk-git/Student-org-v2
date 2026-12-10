package com.kartik.studentorganizer.core.notifications

import com.kartik.studentorganizer.core.model.ReminderLead
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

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
