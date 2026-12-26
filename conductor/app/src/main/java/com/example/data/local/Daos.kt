package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM trips WHERE schoolId = :schoolId AND conductorId = :conductorId ORDER BY displayOrder ASC")
    fun observeTrips(schoolId: String, conductorId: String): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1")
    suspend fun getTripById(tripId: String): TripEntity?

    @Query("SELECT * FROM trips WHERE busNumber = :busNumber AND status = 'Running'")
    suspend fun getRunningTripsForBus(busNumber: String): List<TripEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(trips: List<TripEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(trip: TripEntity)

    @Query("DELETE FROM trips")
    suspend fun clearAll()
}

@Dao
interface StudentDao {
    @Query("SELECT * FROM students WHERE schoolId = :schoolId ORDER BY orderIndex ASC")
    fun observeStudents(schoolId: String): Flow<List<StudentEntity>>

    @Query("SELECT COUNT(*) FROM students")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(students: List<StudentEntity>)

    @Query("DELETE FROM students")
    suspend fun clearAll()
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance_records WHERE schoolId = :schoolId")
    fun observeAllAttendance(schoolId: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance_records WHERE tripId = :tripId AND studentId = :studentId LIMIT 1")
    suspend fun getRecord(tripId: String, studentId: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<AttendanceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: AttendanceEntity)

    @Query("DELETE FROM attendance_records")
    suspend fun clearAll()
}

@Dao
interface SyncEventDao {
    @Query("SELECT * FROM sync_events ORDER BY createdAtMillis DESC")
    fun observeAllEvents(): Flow<List<SyncEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<SyncEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: SyncEventEntity)

    @Query("DELETE FROM sync_events")
    suspend fun clearAll()
}

@Dao
interface TripLogDao {
    @Query("SELECT * FROM trip_logs ORDER BY createdAtMillis DESC")
    fun observeAllLogs(): Flow<List<TripLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<TripLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: TripLogEntity)

    @Query("DELETE FROM trip_logs")
    suspend fun clearAll()
}

@Dao
interface RoutePathDao {
    @Query("SELECT * FROM route_paths")
    fun observeAllPaths(): Flow<List<RoutePathEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(paths: List<RoutePathEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(path: RoutePathEntity)

    @Query("DELETE FROM route_paths")
    suspend fun clearAll()
}
