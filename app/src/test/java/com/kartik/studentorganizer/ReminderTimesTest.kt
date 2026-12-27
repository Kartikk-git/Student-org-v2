package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.model.ReminderLead
import com.kartik.studentorganizer.core.notifications.ReminderTimes
import com.kartik.studentorganizer.core.notifications.TaskReminderAction
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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

    @Test
    fun `future reminder is scheduled`() {
        val due = LocalDate.of(2026, 12, 20)
        val trigger = Instant.parse("2026-12-19T18:00:00Z")
        val action = ReminderTimes.taskReminderAction(
            triggerAt = trigger,
            dueDate = due,
            now = Instant.parse("2026-12-19T09:00:00Z"),
            today = LocalDate.of(2026, 12, 19),
            alreadyNotified = false,
        )
        assertEquals(TaskReminderAction.Schedule(trigger), action)
    }

    @Test
    fun `task due today catches up when its reminder time has passed`() {
        val due = LocalDate.of(2026, 12, 27)
        val trigger = Instant.parse("2026-12-27T08:00:00Z")
        val action = ReminderTimes.taskReminderAction(
            triggerAt = trigger,
            dueDate = due,
            now = Instant.parse("2026-12-27T10:00:00Z"),
            today = due,
            alreadyNotified = false,
        )
        assertEquals(TaskReminderAction.NotifyNow(trigger), action)
    }

    @Test
    fun `reminder firing exactly now also notifies`() {
        val trigger = Instant.parse("2026-12-27T08:00:00Z")
        val action = ReminderTimes.taskReminderAction(
            triggerAt = trigger,
            dueDate = LocalDate.of(2026, 12, 27),
            now = trigger,
            today = LocalDate.of(2026, 12, 27),
            alreadyNotified = false,
        )
        assertEquals(TaskReminderAction.NotifyNow(trigger), action)
    }

    @Test
    fun `already notified reminder is skipped`() {
        val action = ReminderTimes.taskReminderAction(
            triggerAt = Instant.parse("2026-12-27T08:00:00Z"),
            dueDate = LocalDate.of(2026, 12, 27),
            now = Instant.parse("2026-12-27T10:00:00Z"),
            today = LocalDate.of(2026, 12, 27),
            alreadyNotified = true,
        )
        assertEquals(TaskReminderAction.Skip, action)
    }

    @Test
    fun `overdue task is never notified late`() {
        val action = ReminderTimes.taskReminderAction(
            triggerAt = Instant.parse("2026-12-26T08:00:00Z"),
            dueDate = LocalDate.of(2026, 12, 26),
            now = Instant.parse("2026-12-27T10:00:00Z"),
            today = LocalDate.of(2026, 12, 27),
            alreadyNotified = false,
        )
        assertEquals(TaskReminderAction.Skip, action)
    }

    @Test
    fun `reminder signature changes when the plan changes`() {
        val due = LocalDate.of(2026, 12, 27)
        val base = ReminderTimes.taskReminderSignature(4, due, ReminderLead.DAY_BEFORE, "Lab")
        assertEquals(
            base,
            ReminderTimes.taskReminderSignature(4, due, ReminderLead.DAY_BEFORE, "  Lab  "),
        )
        assertNotEquals(
            base,
            ReminderTimes.taskReminderSignature(5, due, ReminderLead.DAY_BEFORE, "Lab"),
        )
        assertNotEquals(
            base,
            ReminderTimes.taskReminderSignature(4, due, ReminderLead.MORNING_OF, "Lab"),
        )
        assertNotEquals(
            base,
            ReminderTimes.taskReminderSignature(4, due, ReminderLead.DAY_BEFORE, "Lab 2"),
        )
    }
}
