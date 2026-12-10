package com.kartik.studentorganizer.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kartik.studentorganizer.core.model.AttendanceStatus

@Entity(
    tableName = "attendance_records",
    indices = [Index(value = ["dateEpochDay"], unique = true)],
)
data class AttendanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Date stored as a LocalDate epoch-day so time zones can never corrupt it. */
    val dateEpochDay: Long,
    val status: AttendanceStatus,
    val note: String? = null,
    val recordedAt: Long = System.currentTimeMillis(),
)
