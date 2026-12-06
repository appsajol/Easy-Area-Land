package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.LabelColorOption
import com.example.data.MapLayerType
import com.example.data.MapOverlayWorkspaceState
import com.example.data.UserPreferencesModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "easy_area_prefs"
)

class UserPreferencesStore(private val context: Context) {
    private val keyPreferredUnit = stringPreferencesKey("preferred_unit_id")
    private val keyLabelColor = stringPreferencesKey("label_color_name")
    private val keyMapType = stringPreferencesKey("map_type")
    private val keyJoyraCalibration = doublePreferencesKey("joyra_calibration_px_per_ft")
    private val keyMapOverlayState = stringPreferencesKey("map_overlay_workspace_json")

    private val json = Json { ignoreUnknownKeys = true }

    val preferencesFlow: Flow<UserPreferencesModel> =
        context.userPreferencesDataStore.data.map { prefs ->
            UserPreferencesModel(
                preferredUnitId = prefs[keyPreferredUnit] ?: "shotok",
                labelColor = LabelColorOption.fromRaw(prefs[keyLabelColor]),
                mapType = MapLayerType.fromRaw(prefs[keyMapType]),
            )
        }

    val joyraCalibrationFlow: Flow<Double> =
        context.userPreferencesDataStore.data.map { prefs ->
            prefs[keyJoyraCalibration] ?: 0.0
        }

    val mapOverlayStateFlow: Flow<MapOverlayWorkspaceState> =
        context.userPreferencesDataStore.data.map { prefs ->
            val raw = prefs[keyMapOverlayState]
            if (raw.isNullOrBlank()) {
                MapOverlayWorkspaceState()
            } else {
                runCatching { json.decodeFromString<MapOverlayWorkspaceState>(raw) }
                    .getOrDefault(MapOverlayWorkspaceState())
            }
        }

    suspend fun setPreferredUnit(unitId: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyPreferredUnit] = unitId
        }
    }

    suspend fun setLabelColor(option: LabelColorOption) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyLabelColor] = option.name
        }
    }

    suspend fun setMapType(mapType: MapLayerType) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyMapType] = mapType.name
        }
    }

    suspend fun setJoyraCalibration(pxPerFoot: Double) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyJoyraCalibration] = pxPerFoot
        }
    }

    suspend fun saveMapOverlayState(state: MapOverlayWorkspaceState) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyMapOverlayState] = json.encodeToString(state)
        }
    }

    suspend fun applyAll(prefsModel: UserPreferencesModel) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[keyPreferredUnit] = prefsModel.preferredUnitId
            prefs[keyLabelColor] = prefsModel.labelColor.name
            prefs[keyMapType] = prefsModel.mapType.name
        }
    }
}
