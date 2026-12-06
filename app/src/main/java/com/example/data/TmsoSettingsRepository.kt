package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.cursor.CursorConfigController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private val Context.tmsoDataStore: DataStore<Preferences> by preferencesDataStore(name = "tmso_preferences")

interface TmsoSettingsRepository {
    val userPreferences: Flow<TmsoUserPreferences>
    suspend fun updateCursorDiameter(diameterDp: Int)
    suspend fun updateSensitivity(sensitivity: Float)
    suspend fun updateSmoothingPercent(smoothingPercent: Int)
    suspend fun updateLanguage(language: AppLanguage)
    suspend fun updateThemeMode(themeMode: AppThemeMode)
    suspend fun updateShowLandmarkOverlay(show: Boolean)
}

class DataStoreTmsoSettingsRepository(
    private val context: Context
) : TmsoSettingsRepository {

    override val userPreferences: Flow<TmsoUserPreferences> = context.tmsoDataStore.data.map { prefs ->
        val rawDiameter = prefs[KEY_CURSOR_DIAMETER_DP] ?: CursorConfig.DEFAULT_CURSOR_DIAMETER_DP
        val rawSensitivity = prefs[KEY_SENSITIVITY] ?: CursorConfig.DEFAULT_SENSITIVITY
        val rawSmoothing = prefs[KEY_SMOOTHING_PERCENT] ?: CursorConfig.DEFAULT_SMOOTHING_PERCENT
        val language = AppLanguage.fromTag(prefs[KEY_LANGUAGE_TAG])
            ?: LocaleHelper.resolveInitialLanguage()
        val themeMode = AppThemeMode.fromKey(prefs[KEY_THEME_MODE])
        val showOverlay = prefs[KEY_SHOW_OVERLAY] ?: true

        TmsoUserPreferences(
            cursorConfig = CursorConfigController.sanitize(
                diameterDp = rawDiameter,
                sensitivity = rawSensitivity,
                smoothingPercent = rawSmoothing
            ),
            language = language,
            themeMode = themeMode,
            showLandmarkOverlay = showOverlay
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

    override suspend fun updateSmoothingPercent(smoothingPercent: Int) {
        val clamped = CursorConfigController.clampSmoothing(smoothingPercent)
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_SMOOTHING_PERCENT] = clamped
        }
    }

    override suspend fun updateLanguage(language: AppLanguage) {
        LocaleHelper.cacheLanguage(context, language)
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_LANGUAGE_TAG] = language.tag
        }
    }

    override suspend fun updateThemeMode(themeMode: AppThemeMode) {
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = themeMode.key
        }
    }

    override suspend fun updateShowLandmarkOverlay(show: Boolean) {
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_SHOW_OVERLAY] = show
        }
    }

    private companion object {
        val KEY_CURSOR_DIAMETER_DP = intPreferencesKey("cursor_diameter_dp")
        val KEY_SENSITIVITY = floatPreferencesKey("sensitivity_multiplier")
        val KEY_SMOOTHING_PERCENT = intPreferencesKey("smoothing_percent")
        val KEY_LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_SHOW_OVERLAY = booleanPreferencesKey("show_landmark_overlay")
    }
}

class InMemoryTmsoSettingsRepository(
    initialPreferences: TmsoUserPreferences = TmsoUserPreferences()
) : TmsoSettingsRepository {
    private val _prefs = MutableStateFlow(initialPreferences)
    override val userPreferences: Flow<TmsoUserPreferences> = _prefs.asStateFlow()

    override suspend fun updateCursorDiameter(diameterDp: Int) {
        val current = _prefs.value
        _prefs.value = current.copy(
            cursorConfig = current.cursorConfig.copy(
                diameterDp = CursorConfigController.clampDiameter(diameterDp)
            )
        )
    }

    override suspend fun updateSensitivity(sensitivity: Float) {
        val current = _prefs.value
        _prefs.value = current.copy(
            cursorConfig = current.cursorConfig.copy(
                sensitivityMultiplier = CursorConfigController.clampSensitivity(sensitivity)
            )
        )
    }

    override suspend fun updateSmoothingPercent(smoothingPercent: Int) {
        val current = _prefs.value
        _prefs.value = current.copy(
            cursorConfig = current.cursorConfig.copy(
                smoothingPercent = CursorConfigController.clampSmoothing(smoothingPercent)
            )
        )
    }

    override suspend fun updateLanguage(language: AppLanguage) {
        _prefs.value = _prefs.value.copy(language = language)
    }

    override suspend fun updateThemeMode(themeMode: AppThemeMode) {
        _prefs.value = _prefs.value.copy(themeMode = themeMode)
    }

    override suspend fun updateShowLandmarkOverlay(show: Boolean) {
        _prefs.value = _prefs.value.copy(showLandmarkOverlay = show)
    }
}
