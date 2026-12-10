package com.kartik.studentorganizer.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.kartik.studentorganizer.core.data.local.dao.AssignmentDao
import com.kartik.studentorganizer.core.data.local.dao.AttendanceDao
import com.kartik.studentorganizer.core.data.local.dao.CourseDao
import com.kartik.studentorganizer.core.data.local.dao.NoteDao
import com.kartik.studentorganizer.core.data.local.dao.StudentProfileDao
import com.kartik.studentorganizer.core.data.local.dao.UserDao
import com.kartik.studentorganizer.core.data.local.entity.Assignment
import com.kartik.studentorganizer.core.data.local.entity.AttendanceRecord
import com.kartik.studentorganizer.core.data.local.entity.Course
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.data.local.entity.StudentProfile
import com.kartik.studentorganizer.core.data.local.entity.User

@Database(
    entities = [
        User::class,
        StudentProfile::class,
        Course::class,
        Assignment::class,
        Note::class,
        AttendanceRecord::class,
    ],
    version = 4,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun studentProfileDao(): StudentProfileDao
    abstract fun courseDao(): CourseDao
    abstract fun assignmentDao(): AssignmentDao
    abstract fun noteDao(): NoteDao
    abstract fun attendanceDao(): AttendanceDao

    companion object {
        private const val DATABASE_NAME = "student_organizer_v2.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(
                        OrganizerMigrations.MIGRATION_1_2,
                        OrganizerMigrations.MIGRATION_2_3,
                        OrganizerMigrations.MIGRATION_3_4,
                    )
                    .build()
                    .also { instance = it }
            }
    }
}
