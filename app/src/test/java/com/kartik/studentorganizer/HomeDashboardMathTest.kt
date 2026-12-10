package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.local.entity.AttendanceRecord
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.core.model.TaskPriority
import com.kartik.studentorganizer.feature.home.HomeDashboardMath
import com.kartik.studentorganizer.core.util.TaskDates
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeDashboardMathTest {

    private val today = LocalDate.of(2026, 12, 11)

    private fun due(date: LocalDate): Long = TaskDates.startOfDay(date)

    private fun task(
        title: String,
        date: LocalDate,
        status: AssignmentStatus = AssignmentStatus.PENDING,
        priority: TaskPriority = TaskPriority.NORMAL,
        courseId: Long? = null,
    ): Assignment = Assignment(
        title = title,
        dueAt = due(date),
        status = status,
        priority = priority,
        courseId = courseId,
    )

    @Test
    fun `attendance percentage is null with nothing marked`() {
        assertNull(HomeDashboardMath.attendancePercentage(0, 0))
        assertEquals(100, HomeDashboardMath.attendancePercentage(3, 0))
        assertEquals(0, HomeDashboardMath.attendancePercentage(0, 2))
    }

    @Test
    fun `attendance percentage rounds to nearest whole percent`() {
        assertEquals(67, HomeDashboardMath.attendancePercentage(2, 1))
        assertEquals(33, HomeDashboardMath.attendancePercentage(1, 2))
        assertEquals(13, HomeDashboardMath.attendancePercentage(1, 7))
    }

    @Test
    fun `today status reads the stored mark`() {
        val records = listOf(
            AttendanceRecord(
                dateEpochDay = today.toEpochDay(),
                status = AttendanceStatus.PRESENT,
            ),
        )

        assertEquals(
            AttendanceStatus.PRESENT,
            HomeDashboardMath.todayStatus(records, today),
        )
        assertNull(HomeDashboardMath.todayStatus(records, today.plusDays(1)))
        assertNull(HomeDashboardMath.todayStatus(emptyList(), today))
    }

    @Test
    fun `next agenda counts overdue and today and picks earliest open task`() {
        val tasks = listOf(
            task("Future", today.plusDays(3)),
            task("Today low", today, priority = TaskPriority.LOW),
            task("Yesterday", today.minusDays(1)),
            task("Done yesterday", today.minusDays(1), status = AssignmentStatus.COMPLETED),
            task("Today high", today, priority = TaskPriority.HIGH),
        )

        val agenda = HomeDashboardMath.nextAgenda(tasks, today)

        assertEquals(1, agenda.overdueCount)
        assertEquals(2, agenda.dueTodayCount)
        assertEquals("Yesterday", agenda.nextTask?.title)
    }

    @Test
    fun `next agenda breaks same day ties by high priority first`() {
        val tasks = listOf(
            task("Today low", today, priority = TaskPriority.LOW),
            task("Today high", today, priority = TaskPriority.HIGH),
        )

        assertEquals(
            "Today high",
            HomeDashboardMath.nextAgenda(tasks, today).nextTask?.title,
        )
        assertEquals(
            listOf("Today high", "Today low"),
            HomeDashboardMath.openTasksSorted(tasks).map { it.title },
        )
    }

    @Test
    fun `course summaries count open done and notes with next open task`() {
        val cs = Course(id = 1, code = "CS301", name = "Data Structures")
        val math = Course(id = 2, code = "MA201", name = "Algebra")
        val tasks = listOf(
            task("Lab 1", today.plusDays(2), courseId = 1),
            task("Lab 0", today.minusDays(1), status = AssignmentStatus.COMPLETED, courseId = 1),
            task("Other course task", today, courseId = 2),
            task("Unlinked", today),
        )
        val notes = listOf(
            Note(title = "Trees", courseId = 1),
            Note(title = "Graphs", courseId = 1),
            Note(title = "Loose", courseId = null),
        )

        val summaries = HomeDashboardMath.courseSummaries(listOf(cs, math), tasks, notes)

        assertEquals(2, summaries.size)
        assertEquals(1, summaries[0].openTaskCount)
        assertEquals(1, summaries[0].doneTaskCount)
        assertEquals(2, summaries[0].noteCount)
        assertEquals("Lab 1", summaries[0].nextTask?.title)
        assertEquals(1, summaries[1].openTaskCount)
        assertEquals(0, summaries[1].noteCount)
    }

    @Test
    fun `empty inputs summarize to empty not invented`() {
        val course = Course(id = 9, code = "PH101", name = "Physics")

        val summary = HomeDashboardMath.courseSummaries(listOf(course), emptyList(), emptyList())
            .single()

        assertEquals(0, summary.openTaskCount)
        assertEquals(0, summary.doneTaskCount)
        assertEquals(0, summary.noteCount)
        assertNull(summary.nextTask)

        val agenda = HomeDashboardMath.nextAgenda(emptyList(), today)
        assertNull(agenda.nextTask)
        assertEquals(0, agenda.overdueCount)
        assertEquals(0, agenda.dueTodayCount)
    }
}
