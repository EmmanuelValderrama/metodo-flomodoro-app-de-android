package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FlowSessionEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class FlowDatabase : RoomDatabase() {
    abstract fun flowSessionDao(): FlowSessionDao

    companion object {
        @Volatile
        private var INSTANCE: FlowDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE flow_sessions ADD COLUMN remoteId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE flow_sessions ADD COLUMN ownerUserId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE flow_sessions ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING_UPLOAD'")
                db.execSQL("UPDATE flow_sessions SET remoteId = 'legacy_' || id || '_' || startedAtMillis WHERE remoteId = ''")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_flow_sessions_remoteId ON flow_sessions(remoteId)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE flow_sessions ADD COLUMN location TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): FlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FlowDatabase::class.java,
                    "flowmodoro_local.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
