package com.kartik.studentorganizer.feature.calendar

import com.kartik.studentorganizer.core.data.local.entity.AttendanceRecord
import com.kartik.studentorganizer.core.model.AttendanceStatus
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MonthAttendanceSummary(
    val present: Int = 0,
    val absent: Int = 0,
) {
    val marked: Int get() = present + absent
}

/**
 * Pure calendar rules: Monday-first month grids, the one-tap attendance cycle,
 * month summaries and the present-streak calculation.
 */
object CalendarMath {

    const val GRID_CELLS = 42

    private val MONTH_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val DAY_FORMATTER = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())

    /** Full month grid (6 weeks × 7 days, Monday first); padding days are null. */
    fun cells(month: YearMonth): List<LocalDate?> {
        val first = month.atDay(1)
        // Monday = 0 .. Sunday = 6
        val offset = first.dayOfWeek.value - 1
        return List(GRID_CELLS) { index ->
            val day = index - offset + 1
            if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
        }
    }

    fun monthLabel(month: YearMonth): String = month.format(MONTH_FORMATTER)

    fun dayLabel(date: LocalDate): String = date.format(DAY_FORMATTER)

    /** One-tap cycle: unmarked → Present → Absent → unmarked. */
    fun cycle(current: AttendanceStatus?): AttendanceStatus? = when (current) {
        null -> AttendanceStatus.PRESENT
        AttendanceStatus.PRESENT -> AttendanceStatus.ABSENT
        AttendanceStatus.ABSENT -> null
    }

    fun summary(records: List<AttendanceRecord>, month: YearMonth): MonthAttendanceSummary {
        var present = 0
        var absent = 0
        records.forEach { record ->
            val date = LocalDate.ofEpochDay(record.dateEpochDay)
            if (YearMonth.from(date) == month) {
                when (record.status) {
                    AttendanceStatus.PRESENT -> present++
                    AttendanceStatus.ABSENT -> absent++
                }
            }
        }
        return MonthAttendanceSummary(present = present, absent = absent)
    }

    /**
     * Consecutive present days. An unmarked today does not break the streak yet
     * (it counts back from yesterday), but an explicit absence today ends it.
     */
    fun streak(records: List<AttendanceRecord>, today: LocalDate): Int {
        val byDay = records.associate { it.dateEpochDay to it.status }
        return when (byDay[today.toEpochDay()]) {
            AttendanceStatus.PRESENT -> countBack(byDay, today)
            AttendanceStatus.ABSENT -> 0
            null -> countBack(byDay, today.minusDays(1))
        }
    }

    private fun countBack(
        byDay: Map<Long, AttendanceStatus>,
        start: LocalDate,
    ): Int {
        var days = 0
        var cursor = start
        while (byDay[cursor.toEpochDay()] == AttendanceStatus.PRESENT) {
            days++
            cursor = cursor.minusDays(1)
        }
        return days
    }
}
