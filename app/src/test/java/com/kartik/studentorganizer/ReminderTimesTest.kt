package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.model.ReminderLead
import com.kartik.studentorganizer.core.notifications.ReminderTimes
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderTimesTest {

    private val utc = ZoneOffset.UTC
    private val due = LocalDate.of(2026, 12, 12)

    @Test
    fun `day before fires previous day at 6pm`() {
        assertEquals(
            Instant.parse("2026-12-11T18:00:00Z"),
            ReminderTimes.taskInstant(due, ReminderLead.DAY_BEFORE, utc),
        )
    }

    @Test
    fun `morning of fires due day at 8am`() {
        assertEquals(
            Instant.parse("2026-12-12T08:00:00Z"),
            ReminderTimes.taskInstant(due, ReminderLead.MORNING_OF, utc),
        )
    }

    @Test
    fun `hour before fires one hour before due day starts`() {
        assertEquals(
            Instant.parse("2026-12-11T23:00:00Z"),
            ReminderTimes.taskInstant(due, ReminderLead.HOUR_BEFORE, utc),
        )
    }

    @Test
    fun `check in is today at 6pm when still ahead`() {
        assertEquals(
            LocalDateTime.of(2026, 12, 11, 18, 0),
            ReminderTimes.nextCheckIn(LocalDateTime.of(2026, 12, 11, 9, 30)),
        )
    }

    @Test
    fun `check in rolls to tomorrow at or after 6pm`() {
        assertEquals(
            LocalDateTime.of(2026, 12, 12, 18, 0),
            ReminderTimes.nextCheckIn(LocalDateTime.of(2026, 12, 11, 18, 0)),
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 12, 18, 0),
            ReminderTimes.nextCheckIn(LocalDateTime.of(2026, 12, 11, 23, 59)),
        )
    }
}
