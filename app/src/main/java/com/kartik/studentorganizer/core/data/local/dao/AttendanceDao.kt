package com.kartik.studentorganizer.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kartik.studentorganizer.core.data.local.entity.AttendanceRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance_records ORDER BY dateEpochDay DESC")
    fun observeAll(): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM attendance_records WHERE dateEpochDay = :dateEpochDay LIMIT 1")
    suspend fun getByDate(dateEpochDay: Long): AttendanceRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: AttendanceRecord): Long

    @Query("DELETE FROM attendance_records WHERE dateEpochDay = :dateEpochDay")
    suspend fun deleteByDate(dateEpochDay: Long): Int

    @Query("SELECT COUNT(*) FROM attendance_records WHERE status = 'PRESENT'")
    fun observePresentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM attendance_records WHERE status = 'ABSENT'")
    fun observeAbsentCount(): Flow<Int>
}
