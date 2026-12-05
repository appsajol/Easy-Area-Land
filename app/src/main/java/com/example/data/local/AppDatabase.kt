package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SavedMeasurementEntity::class,
        CustomUnitEntity::class,
        UserMapEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun savedMeasurementDao(): SavedMeasurementDao
    abstract fun customUnitDao(): CustomUnitDao
    abstract fun userMapDao(): UserMapDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "easy_area_db"
                ).build().also { instance = it }
            }
    }
}
