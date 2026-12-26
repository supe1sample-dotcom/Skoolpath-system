package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BusDao {
    @Query("SELECT * FROM buses WHERE schoolId = :schoolId ORDER BY id ASC")
    fun observeBuses(schoolId: String): Flow<List<BusEntity>>

    @Query("SELECT * FROM buses WHERE id = :busId AND schoolId = :schoolId LIMIT 1")
    fun observeBusById(busId: Long, schoolId: String): Flow<BusEntity?>

    @Query("SELECT * FROM buses WHERE id = :busId AND schoolId = :schoolId LIMIT 1")
    suspend fun getBusById(busId: Long, schoolId: String): BusEntity?

    @Query("SELECT * FROM buses WHERE busNumber = :busNumber AND schoolId = :schoolId LIMIT 1")
    suspend fun getBusByNumber(busNumber: String, schoolId: String): BusEntity?

    @Query("SELECT * FROM buses WHERE schoolId = :schoolId ORDER BY id ASC")
    suspend fun getBusList(schoolId: String): List<BusEntity>

    @Query("SELECT COUNT(*) FROM buses WHERE schoolId = :schoolId")
    suspend fun countBuses(schoolId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(buses: List<BusEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bus: BusEntity): Long

    @Update
    suspend fun update(bus: BusEntity)

    @Query("DELETE FROM buses WHERE id = :busId AND schoolId = :schoolId")
    suspend fun deleteById(busId: Long, schoolId: String)
}

@Dao
interface ConductorDao {
    @Query("SELECT * FROM conductors WHERE schoolId = :schoolId ORDER BY id ASC")
    fun observeConductors(schoolId: String): Flow<List<ConductorEntity>>

    @Query("SELECT * FROM conductors WHERE id = :conductorId AND schoolId = :schoolId LIMIT 1")
    fun observeConductorById(conductorId: Long, schoolId: String): Flow<ConductorEntity?>

    @Query("SELECT * FROM conductors WHERE id = :conductorId AND schoolId = :schoolId LIMIT 1")
    suspend fun getConductorById(conductorId: Long, schoolId: String): ConductorEntity?

    @Query("SELECT * FROM conductors WHERE fullName = :fullName AND schoolId = :schoolId LIMIT 1")
    suspend fun getConductorByName(fullName: String, schoolId: String): ConductorEntity?

    @Query("SELECT COUNT(*) FROM conductors WHERE schoolId = :schoolId")
    suspend fun countConductors(schoolId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(conductors: List<ConductorEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conductor: ConductorEntity): Long

    @Update
    suspend fun update(conductor: ConductorEntity)

    @Query("DELETE FROM conductors WHERE id = :conductorId AND schoolId = :schoolId")
    suspend fun deleteById(conductorId: Long, schoolId: String)
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trips WHERE schoolId = :schoolId ORDER BY id DESC")
    fun observeTrips(schoolId: String): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :tripId AND schoolId = :schoolId LIMIT 1")
    fun observeTripById(tripId: Long, schoolId: String): Flow<TripEntity?>

    @Query("SELECT * FROM trips WHERE id = :tripId AND schoolId = :schoolId LIMIT 1")
    suspend fun getTripById(tripId: Long, schoolId: String): TripEntity?

    @Query("SELECT * FROM trips WHERE busNumber = :busNumber AND schoolId = :schoolId ORDER BY id DESC")
    fun observeTripsByBus(busNumber: String, schoolId: String): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE schoolId = :schoolId ORDER BY id DESC")
    suspend fun getAllTrips(schoolId: String): List<TripEntity>

    @Query("SELECT COUNT(*) FROM trips WHERE schoolId = :schoolId")
    suspend fun countTrips(schoolId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(trips: List<TripEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(trip: TripEntity): Long

    @Update
    suspend fun update(trip: TripEntity)

    @Query("DELETE FROM trips WHERE id = :tripId AND schoolId = :schoolId")
    suspend fun deleteById(tripId: Long, schoolId: String)
}

@Dao
interface TripRecordDao {
    @Query("SELECT * FROM trip_records WHERE schoolId = :schoolId ORDER BY id ASC")
    fun observeRecords(schoolId: String): Flow<List<TripRecordEntity>>

    @Query("SELECT COUNT(*) FROM trip_records WHERE schoolId = :schoolId")
    suspend fun countRecords(schoolId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<TripRecordEntity>)
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts WHERE schoolId = :schoolId ORDER BY id ASC")
    fun observeAlerts(schoolId: String): Flow<List<AlertEntity>>

    @Query("SELECT COUNT(*) FROM alerts WHERE schoolId = :schoolId")
    suspend fun countAlerts(schoolId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(alerts: List<AlertEntity>)

    @Update
    suspend fun update(alert: AlertEntity)

    @Query("DELETE FROM alerts WHERE id = :alertId AND schoolId = :schoolId")
    suspend fun deleteById(alertId: Long, schoolId: String)
}
