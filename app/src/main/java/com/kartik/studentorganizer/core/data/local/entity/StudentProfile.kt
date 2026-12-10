package com.kartik.studentorganizer.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Student-specific details collected once after registration. Kept out of [User]
 * so teacher/admin accounts can share the same identity table without half-filled
 * student fields.
 */
@Entity(
    tableName = "student_profiles",
    foreignKeys = [
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["userId"], unique = true)],
)
data class StudentProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val rollNumber: String,
    /** Degree / programme, e.g. B.Tech. */
    val programme: String,
    val branch: String,
    val year: Int,
    val semester: Int,
    val section: String,
    /** Stored as UTC midnight millis; used later for ID cards. */
    val dateOfBirth: Long? = null,
    @ColumnInfo(name = "phone") val phone: String,
    val guardianPhone: String? = null,
    val address: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
