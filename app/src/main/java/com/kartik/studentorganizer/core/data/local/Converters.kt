package com.kartik.studentorganizer.core.data.local

import androidx.room.TypeConverter
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.AttendanceStatus
import com.kartik.studentorganizer.core.model.TaskPriority
import com.kartik.studentorganizer.core.model.UserRole

class Converters {
    @TypeConverter
    fun assignmentStatusToString(value: AssignmentStatus): String = value.name

    @TypeConverter
    fun stringToAssignmentStatus(value: String): AssignmentStatus =
        runCatching { AssignmentStatus.valueOf(value) }.getOrDefault(AssignmentStatus.PENDING)

    @TypeConverter
    fun taskPriorityToString(value: TaskPriority): String = value.name

    @TypeConverter
    fun stringToTaskPriority(value: String): TaskPriority =
        runCatching { TaskPriority.valueOf(value) }.getOrDefault(TaskPriority.NORMAL)

    @TypeConverter
    fun attendanceStatusToString(value: AttendanceStatus): String = value.name

    @TypeConverter
    fun stringToAttendanceStatus(value: String): AttendanceStatus =
        runCatching { AttendanceStatus.valueOf(value) }.getOrDefault(AttendanceStatus.PRESENT)

    @TypeConverter
    fun userRoleToString(value: UserRole): String = value.name

    @TypeConverter
    fun stringToUserRole(value: String): UserRole =
        runCatching { UserRole.valueOf(value) }.getOrDefault(UserRole.STUDENT)
}
