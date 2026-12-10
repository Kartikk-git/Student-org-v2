package com.kartik.studentorganizer

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.local.OrganizerMigrations
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves the committed v1 schema really upgrades to v2 in place: existing accounts
 * gain the STUDENT role and survive, and the new profile table accepts a row.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val databaseName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun migration1To2KeepsAccountsAndAddsProfileTable() {
        helper.createDatabase(databaseName, 1).use { database ->
            database.execSQL(
                "INSERT INTO users (name, email, passwordHash, createdAt) " +
                    "VALUES ('Ada Lovelace', 'ada@example.com', 'pbkdf2:test', 0)",
            )
        }

        helper.runMigrationsAndValidate(
            databaseName,
            2,
            true,
            OrganizerMigrations.MIGRATION_1_2,
        ).use { database ->
            database.query("SELECT role FROM users WHERE email = 'ada@example.com'").use {
                assertEquals(true, it.moveToFirst())
                assertEquals("STUDENT", it.getString(0))
            }

            database.execSQL(
                "INSERT INTO student_profiles " +
                    "(userId, rollNumber, programme, branch, year, semester, section, phone, updatedAt) " +
                    "VALUES (1, 'CS22B1042', 'B.Tech', 'Computer Science', 2, 3, 'A', '9876543210', 0)",
            )
            database.query("SELECT COUNT(*) FROM student_profiles").use {
                assertEquals(true, it.moveToFirst())
                assertEquals(1, it.getInt(0))
            }
        }
    }

    @Test
    fun migration2To3AddsPriorityToExistingTasks() {
        helper.createDatabase(databaseName, 2).use { database ->
            database.execSQL(
                "INSERT INTO assignments " +
                    "(title, subject, description, dueAt, status, createdAt) " +
                    "VALUES ('Lab 1', '', '', 1000, 'PENDING', 0)",
            )
        }

        helper.runMigrationsAndValidate(
            databaseName,
            3,
            true,
            OrganizerMigrations.MIGRATION_2_3,
        ).use { database ->
            database.query("SELECT priority FROM assignments").use {
                assertEquals(true, it.moveToFirst())
                assertEquals("NORMAL", it.getString(0))
            }

            database.execSQL("UPDATE assignments SET priority = 'HIGH'")
            database.query("SELECT priority FROM assignments").use {
                assertEquals(true, it.moveToFirst())
                assertEquals("HIGH", it.getString(0))
            }
        }
    }

    @Test
    fun migration3To4AddsPinnedToExistingNotes() {
        helper.createDatabase(databaseName, 3).use { database ->
            database.execSQL(
                "INSERT INTO notes (title, subject, content, createdAt, updatedAt) " +
                    "VALUES ('Big-O', '', 'Linear scans.', 0, 0)",
            )
        }

        helper.runMigrationsAndValidate(
            databaseName,
            4,
            true,
            OrganizerMigrations.MIGRATION_3_4,
        ).use { database ->
            database.query("SELECT pinned FROM notes").use {
                assertEquals(true, it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }

            database.execSQL("UPDATE notes SET pinned = 1")
            database.query("SELECT pinned FROM notes").use {
                assertEquals(true, it.moveToFirst())
                assertEquals(1, it.getInt(0))
            }
        }
    }
}
