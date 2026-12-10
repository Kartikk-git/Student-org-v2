package com.kartik.studentorganizer.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kartik.studentorganizer.core.model.UserRole

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)],
)
data class User(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val email: String,
    val passwordHash: String,
    @ColumnInfo(defaultValue = "STUDENT") val role: UserRole = UserRole.STUDENT,
    val createdAt: Long = System.currentTimeMillis(),
)
