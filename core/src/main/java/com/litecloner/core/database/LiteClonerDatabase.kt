package com.litecloner.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.litecloner.core.model.ActivityLogEntry
import com.litecloner.core.model.CloneRecord

@Database(
    entities = [CloneRecord::class, ActivityLogEntry::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(LiteClonerConverters::class)
abstract class LiteClonerDatabase : RoomDatabase() {
    abstract fun cloneDao(): CloneDao
    abstract fun activityLogDao(): ActivityLogDao

    companion object {
        private const val DB_NAME = "litecloner.db"

        @Volatile
        private var instance: LiteClonerDatabase? = null

        fun getInstance(context: Context): LiteClonerDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LiteClonerDatabase::class.java,
                    DB_NAME
                ).build().also { instance = it }
            }
        }
    }
}
