package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.cursor.CursorConfigController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private val Context.tmsoDataStore: DataStore<Preferences> by preferencesDataStore(name = "tmso_preferences")

interface TmsoSettingsRepository {
    val cursorConfig: Flow<CursorConfig>
    suspend fun updateCursorDiameter(diameterDp: Int)
    suspend fun updateSensitivity(sensitivity: Float)
}

class DataStoreTmsoSettingsRepository(
    private val context: Context
) : TmsoSettingsRepository {

    override val cursorConfig: Flow<CursorConfig> = context.tmsoDataStore.data.map { prefs ->
        val rawDiameter = prefs[KEY_CURSOR_DIAMETER_DP] ?: CursorConfig.DEFAULT_CURSOR_DIAMETER_DP
        val rawSensitivity = prefs[KEY_SENSITIVITY] ?: CursorConfig.DEFAULT_SENSITIVITY
        CursorConfigController.sanitize(
            diameterDp = rawDiameter,
            sensitivity = rawSensitivity
        )
    }

    override suspend fun updateCursorDiameter(diameterDp: Int) {
        val clamped = CursorConfigController.clampDiameter(diameterDp)
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_CURSOR_DIAMETER_DP] = clamped
        }
    }

    override suspend fun updateSensitivity(sensitivity: Float) {
        val clamped = CursorConfigController.clampSensitivity(sensitivity)
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_SENSITIVITY] = clamped
        }
    }

    private companion object {
        val KEY_CURSOR_DIAMETER_DP = intPreferencesKey("cursor_diameter_dp")
        val KEY_SENSITIVITY = floatPreferencesKey("sensitivity_multiplier")
    }
}

class InMemoryTmsoSettingsRepository(
    initialConfig: CursorConfig = CursorConfig()
) : TmsoSettingsRepository {
    private val _config = MutableStateFlow(initialConfig)
    override val cursorConfig: Flow<CursorConfig> = _config.asStateFlow()

    override suspend fun updateCursorDiameter(diameterDp: Int) {
        _config.value = _config.value.copy(
            diameterDp = CursorConfigController.clampDiameter(diameterDp)
        )
    }

    override suspend fun updateSensitivity(sensitivity: Float) {
        _config.value = _config.value.copy(
            sensitivityMultiplier = CursorConfigController.clampSensitivity(sensitivity)
        )
    }
}
