package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Task::class,
        CategoryEntity::class,
        RoutineHistoryEntity::class,
        RoutineCommentEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun categoryDao(): CategoryDao
    abstract fun routineHistoryDao(): RoutineHistoryDao

    companion object {
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_history` (
                        `dateStr` TEXT NOT NULL,
                        `routineName` TEXT NOT NULL,
                        `count` INTEGER NOT NULL,
                        PRIMARY KEY(`dateStr`, `routineName`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_history_dateStr` ON `routine_history` (`dateStr`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_history_routineName` ON `routine_history` (`routineName`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_comments` (
                        `dateStr` TEXT NOT NULL,
                        `routineName` TEXT NOT NULL,
                        `comment` TEXT NOT NULL,
                        PRIMARY KEY(`dateStr`, `routineName`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_comments_dateStr` ON `routine_comments` (`dateStr`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_comments_routineName` ON `routine_comments` (`routineName`)")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "planner_database"
                )
                    .addMigrations(MIGRATION_6_7)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
