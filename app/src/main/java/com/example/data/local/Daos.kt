package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedMeasurementDao {
    @Query("SELECT * FROM saved_measurements ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<SavedMeasurementEntity>>

    @Query("SELECT * FROM saved_measurements")
    suspend fun getAllOnce(): List<SavedMeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedMeasurementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SavedMeasurementEntity>)

    @Query("DELETE FROM saved_measurements WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE saved_measurements SET syncedToCloud = 1 WHERE id = :id")
    suspend fun markSynced(id: String)
}

@Dao
interface CustomUnitDao {
    @Query("SELECT * FROM custom_units ORDER BY createdAtMillis ASC")
    fun observeAll(): Flow<List<CustomUnitEntity>>

    @Query("SELECT * FROM custom_units")
    suspend fun getAllOnce(): List<CustomUnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomUnitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CustomUnitEntity>)

    @Query("DELETE FROM custom_units WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface UserMapDao {
    @Query("SELECT * FROM user_maps ORDER BY createdAtMillis ASC")
    fun observeAll(): Flow<List<UserMapEntity>>

    @Query("SELECT * FROM user_maps")
    suspend fun getAllOnce(): List<UserMapEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: UserMapEntity)

    @Query("UPDATE user_maps SET calibrationPxPerFoot = :pxPerFoot, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateCalibration(id: String, pxPerFoot: Double, updatedAt: Long)

    @Query("DELETE FROM user_maps WHERE id = :id")
    suspend fun deleteById(id: String)
}
