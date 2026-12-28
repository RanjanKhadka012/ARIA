package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConnectedGoogleAccountEntity::class,
        TaskEntity::class,
        ReminderEntity::class,
        CalendarEventEntity::class,
        GoogleCalendarEventEntity::class,
        ActionHistoryEntity::class,
        CanvasAssignmentEntity::class,
        EmailContactEntity::class,
        FollowUpEntity::class,
        RoutineEntity::class,
        MemoryNoteEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AriaDatabase : RoomDatabase() {
    abstract fun ariaDao(): AriaDao

    companion object {
        @Volatile
        private var INSTANCE: AriaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `canvas_assignments` (
                        `assignmentId` INTEGER NOT NULL,
                        `courseId` INTEGER NOT NULL,
                        `courseName` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `dueDateIso` TEXT,
                        `dueTime24h` TEXT,
                        `dueDisplay` TEXT NOT NULL,
                        `pointsPossible` REAL,
                        `submitted` INTEGER NOT NULL,
                        `htmlUrl` TEXT NOT NULL,
                        `syncedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`assignmentId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `calendar_events` ADD COLUMN `googleEventId` TEXT")
                db.execSQL("ALTER TABLE `calendar_events` ADD COLUMN `isAllDay` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `google_calendar_events` (
                        `googleEventId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `startTime24h` TEXT NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `location` TEXT NOT NULL,
                        `htmlLink` TEXT NOT NULL,
                        `isAllDay` INTEGER NOT NULL,
                        `syncedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`googleEventId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `connected_google_accounts` (
                        `email` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `grantedScopesCsv` TEXT NOT NULL,
                        `addedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`email`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `email_contacts` (
                        `email` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `sentCount` INTEGER NOT NULL,
                        `lastEmailedMillis` INTEGER NOT NULL,
                        `organization` TEXT NOT NULL,
                        `accountEmail` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`email`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `connected_google_accounts` ADD COLUMN `label` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `connected_google_accounts` ADD COLUMN `lastUsedAtMillis` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `recurrence` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `streakCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `lastCompletedDateIso` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `follow_ups` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `recipientName` TEXT NOT NULL,
                        `recipientEmail` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `threadId` TEXT NOT NULL,
                        `accountEmail` TEXT NOT NULL,
                        `checkAfterMillis` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routines` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `triggerPhrase` TEXT NOT NULL,
                        `commandsCsv` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `lastRunMillis` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `memory_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AriaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AriaDatabase::class.java,
                    "aria_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
