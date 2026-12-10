package com.kartik.studentorganizer.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kartik.studentorganizer.core.model.AssignmentStatus
import com.kartik.studentorganizer.core.model.TaskPriority

@Entity(
    tableName = "assignments",
    foreignKeys = [
        ForeignKey(
            entity = Course::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [
        Index(value = ["courseId"]),
        Index(value = ["dueAt"]),
    ],
)
data class Assignment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subject: String = "",
    val description: String = "",
    val dueAt: Long,
    val status: AssignmentStatus = AssignmentStatus.PENDING,
    @ColumnInfo(defaultValue = "NORMAL")
    val priority: TaskPriority = TaskPriority.NORMAL,
    val courseId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)
