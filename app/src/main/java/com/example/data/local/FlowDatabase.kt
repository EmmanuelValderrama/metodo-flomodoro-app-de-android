package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FlowSessionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class FlowDatabase : RoomDatabase() {
    abstract fun flowSessionDao(): FlowSessionDao

    companion object {
        @Volatile
        private var INSTANCE: FlowDatabase? = null

        fun getInstance(context: Context): FlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FlowDatabase::class.java,
                    "flowmodoro_local.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
