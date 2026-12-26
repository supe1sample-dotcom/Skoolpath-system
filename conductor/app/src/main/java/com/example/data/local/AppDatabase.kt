package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TripEntity::class,
        StudentEntity::class,
        AttendanceEntity::class,
        SyncEventEntity::class,
        TripLogEntity::class,
        RoutePathEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun studentDao(): StudentDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun syncEventDao(): SyncEventDao
    abstract fun tripLogDao(): TripLogDao
    abstract fun routePathDao(): RoutePathDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "skoolpath_conductor.db"
                ).build().also { instance = it }
            }
        }
    }
}
