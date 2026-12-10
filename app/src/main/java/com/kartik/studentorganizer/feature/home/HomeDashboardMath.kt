package com.kartik.studentorganizer.feature.home

import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.local.entity.AttendanceRecord
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.core.model.TaskPriority
import com.kartik.studentorganizer.core.util.TaskDates
import java.time.LocalDate

data class CourseSummaryData(
    val course: Course,
    val openTaskCount: Int,
    val doneTaskCount: Int,
    val noteCount: Int,
    val nextTask: Assignment?,
)

data class NextAgendaData(
    val nextTask: Assignment?,
    val overdueCount: Int,
    val dueTodayCount: Int,
)

/**
 * Pure derivations behind the home dashboard. Everything here is computed from
 * rows that are actually stored; empty inputs produce empty summaries, never
 * invented values.
 */
object HomeDashboardMath {

    /** Share of marked days that were present, rounded; null when nothing is marked. */
    fun attendancePercentage(present: Int, absent: Int): Int? {
        val marked = present + absent
        if (marked <= 0) return null
        return (present * 100.0 / marked).roundToIntCompat()
    }

    fun todayStatus(
        records: List<AttendanceRecord>,
        today: LocalDate,
    ): AttendanceStatus? =
        records.firstOrNull { it.dateEpochDay == today.toEpochDay() }?.status

    fun openTasksSorted(assignments: List<Assignment>): List<Assignment> =
        assignments
            .filter { it.status != AssignmentStatus.COMPLETED }
            .sortedWith(
                compareBy<Assignment> { it.dueAt }
                    .thenBy { priorityRank(it.priority) }
                    .thenBy { it.title.lowercase() },
            )

    fun nextAgenda(
        assignments: List<Assignment>,
        today: LocalDate,
    ): NextAgendaData {
        val open = openTasksSorted(assignments)
        var overdue = 0
        var dueToday = 0
        open.forEach { assignment ->
            val date = TaskDates.localDate(assignment.dueAt)
            when {
                date.isBefore(today) -> overdue++
                date == today -> dueToday++
            }
        }
        return NextAgendaData(
            nextTask = open.firstOrNull(),
            overdueCount = overdue,
            dueTodayCount = dueToday,
        )
    }

    fun courseSummaries(
        courses: List<Course>,
        assignments: List<Assignment>,
        notes: List<Note>,
    ): List<CourseSummaryData> =
        courses.map { course ->
            val courseTasks = assignments.filter { it.courseId == course.id }
            CourseSummaryData(
                course = course,
                openTaskCount = courseTasks.count {
                    it.status != AssignmentStatus.COMPLETED
                },
                doneTaskCount = courseTasks.count {
                    it.status == AssignmentStatus.COMPLETED
                },
                noteCount = notes.count { it.courseId == course.id },
                nextTask = openTasksSorted(courseTasks).firstOrNull(),
            )
        }

    private fun priorityRank(priority: TaskPriority): Int = when (priority) {
        TaskPriority.HIGH -> 0
        TaskPriority.NORMAL -> 1
        TaskPriority.LOW -> 2
    }
}

/** Half-up rounding for display percentages (12.5% shows as 13%). */
private fun Double.roundToIntCompat(): Int = (this + 0.5).toInt()
