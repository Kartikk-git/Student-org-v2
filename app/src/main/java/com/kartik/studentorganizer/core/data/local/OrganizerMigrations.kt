package com.kartik.studentorganizer.core.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Room migrations. The v2 upgrade adds account roles and the student profile
 * table; existing accounts are kept and are routed through profile setup on their
 * next launch because they have no profile row yet. The v3 upgrade adds task
 * priority without touching existing tasks. The v4 upgrade adds note pinning.
 */
object OrganizerMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE `users` ADD COLUMN `role` TEXT NOT NULL DEFAULT 'STUDENT'",
            )
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `student_profiles` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `userId` INTEGER NOT NULL,
                    `rollNumber` TEXT NOT NULL,
                    `programme` TEXT NOT NULL,
                    `branch` TEXT NOT NULL,
                    `year` INTEGER NOT NULL,
                    `semester` INTEGER NOT NULL,
                    `section` TEXT NOT NULL,
                    `dateOfBirth` INTEGER,
                    `phone` TEXT NOT NULL,
                    `guardianPhone` TEXT,
                    `address` TEXT,
                    `updatedAt` INTEGER NOT NULL,
                    FOREIGN KEY(`userId`) REFERENCES `users`(`id`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            database.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_student_profiles_userId` " +
                    "ON `student_profiles` (`userId`)",
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE `assignments` ADD COLUMN `priority` TEXT NOT NULL DEFAULT 'NORMAL'",
            )
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "ALTER TABLE `notes` ADD COLUMN `pinned` INTEGER NOT NULL DEFAULT 0",
            )
        }
    }
}
