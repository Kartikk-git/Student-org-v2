package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.data.local.entity.AttendanceRecord
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.feature.calendar.CalendarMath
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class CalendarLogicTest {

    private lateinit var originalLocale: Locale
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

    private fun record(date: LocalDate, status: AttendanceStatus): AttendanceRecord =
        AttendanceRecord(dateEpochDay = date.toEpochDay(), status = status)

    @Test
    fun `month grid is monday first with six rows`() {
        // 1 Dec 2026 is a Tuesday, so Monday-first padding is a single cell.
        val cells = CalendarMath.cells(YearMonth.of(2026, 12))

        assertEquals(42, cells.size)
        assertNull(cells[0])
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
        assertEquals(LocalDate.of(2026, 12, 31), cells[31])
        assertNull(cells[32])
        assertEquals(31, cells.count { it != null })
    }

    @Test
    fun `february grid contains exactly its days`() {
        val cells = CalendarMath.cells(YearMonth.of(2026, 2))

        assertEquals(28, cells.count { it != null })
        assertEquals(LocalDate.of(2026, 2, 1), cells.first { it != null })
        assertEquals(LocalDate.of(2026, 2, 28), cells.last { it != null })
    }

    @Test
    fun `labels read naturally`() {
        assertEquals("December 2026", CalendarMath.monthLabel(YearMonth.of(2026, 12)))
        assertEquals("Thursday, 10 December", CalendarMath.dayLabel(today))
    }

    @Test
    fun `attendance cycle goes unmarked present absent unmarked`() {
        assertEquals(AttendanceStatus.PRESENT, CalendarMath.cycle(null))
        assertEquals(AttendanceStatus.ABSENT, CalendarMath.cycle(AttendanceStatus.PRESENT))
        assertNull(CalendarMath.cycle(AttendanceStatus.ABSENT))
    }

    @Test
    fun `month summary counts only that month`() {
        val records = listOf(
            record(LocalDate.of(2026, 12, 1), AttendanceStatus.PRESENT),
            record(LocalDate.of(2026, 12, 2), AttendanceStatus.PRESENT),
            record(LocalDate.of(2026, 12, 3), AttendanceStatus.ABSENT),
            record(LocalDate.of(2026, 11, 30), AttendanceStatus.PRESENT),
        )

        val december = CalendarMath.summary(records, YearMonth.of(2026, 12))
        assertEquals(2, december.present)
        assertEquals(1, december.absent)
        assertEquals(3, december.marked)
    }

    @Test
    fun `streak counts consecutive present days ending today`() {
        val records = listOf(
            record(today, AttendanceStatus.PRESENT),
            record(today.minusDays(1), AttendanceStatus.PRESENT),
            record(today.minusDays(2), AttendanceStatus.PRESENT),
            record(today.minusDays(3), AttendanceStatus.ABSENT),
        )

        assertEquals(3, CalendarMath.streak(records, today))
    }

    @Test
    fun `unmarked today keeps yesterday streak alive`() {
        val records = listOf(
            record(today.minusDays(1), AttendanceStatus.PRESENT),
            record(today.minusDays(2), AttendanceStatus.PRESENT),
        )

        assertEquals(2, CalendarMath.streak(records, today))
    }

    @Test
    fun `absent today ends the streak`() {
        val records = listOf(
            record(today, AttendanceStatus.ABSENT),
            record(today.minusDays(1), AttendanceStatus.PRESENT),
        )

        assertEquals(0, CalendarMath.streak(records, today))
        assertEquals(0, CalendarMath.streak(emptyList(), today))
    }
}
