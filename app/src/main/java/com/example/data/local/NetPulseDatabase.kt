package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.CheckHistoryEntity
import com.example.data.model.IncidentLogEntity
import com.example.data.model.ServerTargetEntity

@Database(
    entities = [
        ServerTargetEntity::class,
        CheckHistoryEntity::class,
        IncidentLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(NetPulseConverters::class)
abstract class NetPulseDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao

    companion object {
        @Volatile
        private var INSTANCE: NetPulseDatabase? = null

        fun getInstance(context: Context): NetPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NetPulseDatabase::class.java,
                    "netpulse_monitor.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
