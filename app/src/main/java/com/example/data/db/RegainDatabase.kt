package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AppLimitEntity::class,
        FocusScheduleEntity::class,
        FocusSessionEntity::class,
        StudyChannelEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RegainDatabase : RoomDatabase() {
    abstract fun regainDao(): RegainDao

    companion object {
        @Volatile
        private var INSTANCE: RegainDatabase? = null

        fun getInstance(context: Context): RegainDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RegainDatabase::class.java,
                    "regain_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
