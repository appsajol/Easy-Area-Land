package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_measurements")
data class SavedMeasurementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String,
    val preferredUnitId: String,
    val totalAreaSqMeters: Double,
    val totalPerimeterMeters: Double,
    val calibrationPxPerFoot: Double,
    val mapId: String?,
    val cameraLat: Double?,
    val cameraLng: Double?,
    val cameraZoom: Float?,
    val layersJson: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncedToCloud: Boolean = false,
)

@Entity(tableName = "custom_units")
data class CustomUnitEntity(
    @PrimaryKey val id: String,
    val name: String,
    val symbol: String,
    val sqMetersFactor: Double,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(tableName = "user_maps")
data class UserMapEntity(
    @PrimaryKey val id: String,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val calibrationPxPerFoot: Double,
    val localFilePath: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)
