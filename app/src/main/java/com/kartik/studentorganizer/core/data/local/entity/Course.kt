package com.kartik.studentorganizer.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "courses",
    indices = [Index(value = ["code"], unique = true)],
)
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val instructor: String? = null,
    /** ARGB colour chosen by the student for this course. */
    val colorArgb: Int = 0xFF8A6D00.toInt(),
    val createdAt: Long = System.currentTimeMillis(),
)
