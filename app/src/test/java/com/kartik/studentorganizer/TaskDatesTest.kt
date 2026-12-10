package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.util.TaskDates
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TaskDatesTest {

    private lateinit var originalLocale: Locale

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 10)

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun due(date: LocalDate): Long =
        TaskDates.startOfDay(date, zone)

    @Test
    fun `bucket sorts tasks from overdue to later`() {
        assertEquals(
            TaskDates.Bucket.OVERDUE,
            TaskDates.bucket(due(today.minusDays(1)), today, zone),
        )
        assertEquals(TaskDates.Bucket.TODAY, TaskDates.bucket(due(today), today, zone))
        assertEquals(
            TaskDates.Bucket.TOMORROW,
            TaskDates.bucket(due(today.plusDays(1)), today, zone),
        )
        assertEquals(
            TaskDates.Bucket.THIS_WEEK,
            TaskDates.bucket(due(today.plusDays(3)), today, zone),
        )
        assertEquals(
            TaskDates.Bucket.LATER,
            TaskDates.bucket(due(today.plusDays(8)), today, zone),
        )
    }

    @Test
    fun `label reads naturally for each bucket`() {
        assertEquals(
            "Overdue by 1 day",
            TaskDates.label(due(today.minusDays(1)), today, zone),
        )
        assertEquals(
            "Overdue by 4 days",
            TaskDates.label(due(today.minusDays(4)), today, zone),
        )
        assertEquals("Due today", TaskDates.label(due(today), today, zone))
        assertEquals("Due tomorrow", TaskDates.label(due(today.plusDays(1)), today, zone))
        assertEquals("Due in 3 days", TaskDates.label(due(today.plusDays(3)), today, zone))
        assertEquals("Due 18 Dec", TaskDates.label(due(today.plusDays(8)), today, zone))
    }

    @Test
    fun `stored millis round trip back to the same local day`() {
        val date = LocalDate.of(2026, 12, 31)
        val stored = TaskDates.startOfDay(date, zone)

        assertEquals(date, TaskDates.localDate(stored, zone))
        assertEquals(stored, TaskDates.startOfDay(TaskDates.localDate(stored, zone), zone))
    }

    @Test
    fun `date picker utc millis convert without shifting a day`() {
        val date = LocalDate.of(2026, 12, 10)

        val picker = TaskDates.pickerMillis(date)

        assertEquals(date, TaskDates.fromPickerMillis(picker))
    }
}
