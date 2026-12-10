package com.kartik.studentorganizer.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.kartik.studentorganizer.core.data.local.entity.StudentProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentProfileDao {
    @Query("SELECT * FROM student_profiles WHERE userId = :userId LIMIT 1")
    fun observeForUser(userId: Long): Flow<StudentProfile?>

    @Query("SELECT * FROM student_profiles WHERE userId = :userId LIMIT 1")
    suspend fun findForUser(userId: Long): StudentProfile?

    @Insert
    suspend fun insert(profile: StudentProfile): Long

    @Update
    suspend fun update(profile: StudentProfile)

    @Query("DELETE FROM student_profiles WHERE userId = :userId")
    suspend fun deleteForUser(userId: Long): Int
}
