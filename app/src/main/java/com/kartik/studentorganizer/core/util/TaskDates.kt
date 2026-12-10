package com.kartik.studentorganizer.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Task due dates are stored as local midnight, so every screen agrees on which
 * calendar day a task belongs to. The Material date picker however reports
 * UTC-midnight millis, which is why [pickerMillis] and [fromPickerMillis] exist.
 */
object TaskDates {

    enum class Bucket(val label: String) {
        OVERDUE("Overdue"),
        TODAY("Today"),
        TOMORROW("Tomorrow"),
        THIS_WEEK("This week"),
        LATER("Later"),
        COMPLETED("Completed"),
    }

    val openBuckets: List<Bucket> = listOf(
        Bucket.OVERDUE,
        Bucket.TODAY,
        Bucket.TOMORROW,
        Bucket.THIS_WEEK,
        Bucket.LATER,
    )

    fun localDate(dueAt: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(dueAt).atZone(zone).toLocalDate()

    fun startOfDay(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun pickerMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun fromPickerMillis(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    fun bucket(
        dueAt: Long,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Bucket {
        val days = ChronoUnit.DAYS.between(today, localDate(dueAt, zone))
        return when {
            days < 0L -> Bucket.OVERDUE
            days == 0L -> Bucket.TODAY
            days == 1L -> Bucket.TOMORROW
            days <= 7L -> Bucket.THIS_WEEK
            else -> Bucket.LATER
        }
    }

    fun label(
        dueAt: Long,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val date = localDate(dueAt, zone)
        val days = ChronoUnit.DAYS.between(today, date)
        return when {
            days < 0L -> {
                val overdueDays = -days
                "Overdue by $overdueDays ${if (overdueDays == 1L) "day" else "days"}"
            }

            days == 0L -> "Due today"
            days == 1L -> "Due tomorrow"
            days <= 7L -> "Due in $days days"
            else -> "Due ${format(date)}"
        }
    }

    fun format(date: LocalDate): String = date.format(SHORT_DATE)

    private val SHORT_DATE: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
}
