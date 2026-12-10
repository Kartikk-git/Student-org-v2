package com.kartik.studentorganizer.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.kartik.studentorganizer.core.data.local.entity.Course
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY code COLLATE NOCASE")
    fun observeAll(): Flow<List<Course>>

    @Query("SELECT * FROM courses WHERE id = :id")
    fun observeById(id: Long): Flow<Course?>

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getById(id: Long): Course?

    @Query("SELECT * FROM courses WHERE code = :code COLLATE NOCASE LIMIT 1")
    suspend fun findByCode(code: String): Course?

    @Insert
    suspend fun insert(course: Course): Long

    @Update
    suspend fun update(course: Course)

    @Query("DELETE FROM courses WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM courses")
    suspend fun deleteAll()
}
