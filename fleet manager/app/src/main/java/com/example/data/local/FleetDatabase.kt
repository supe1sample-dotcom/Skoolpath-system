package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BusEntity::class,
        ConductorEntity::class,
        TripEntity::class,
        TripRecordEntity::class,
        AlertEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FleetDatabase : RoomDatabase() {
    abstract fun busDao(): BusDao
    abstract fun conductorDao(): ConductorDao
    abstract fun tripDao(): TripDao
    abstract fun tripRecordDao(): TripRecordDao
    abstract fun alertDao(): AlertDao

    companion object {
        @Volatile
        private var INSTANCE: FleetDatabase? = null

        fun getInstance(context: Context): FleetDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FleetDatabase::class.java,
                    "fleet_manager_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
