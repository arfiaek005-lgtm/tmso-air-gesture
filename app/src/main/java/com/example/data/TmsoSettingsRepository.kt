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
import org.json.JSONArray
import org.json.JSONObject

private val Context.tmsoDataStore: DataStore<Preferences> by preferencesDataStore(name = "tmso_preferences")

interface TmsoSettingsRepository {
    val userPreferences: Flow<TmsoUserPreferences>
    suspend fun updateCursorDiameter(diameterDp: Int)
    suspend fun updateSensitivity(sensitivity: Float)
    suspend fun updateSmoothingPercent(smoothingPercent: Int)
    suspend fun updateCursorStyle(style: CursorStyle)
    suspend fun updateCustomCursorUri(uri: String?)
    suspend fun updateVisualEffectEnabled(enabled: Boolean)
    suspend fun updateLanguage(language: AppLanguage)
    suspend fun updateThemeMode(themeMode: AppThemeMode)
    suspend fun updateShowLandmarkOverlay(show: Boolean)
    suspend fun updateGestureConfig(config: ContextAwareGestureConfig)
    suspend fun updateFavoriteAppPackage(packageName: String?)
}

internal object GestureConfigSerializer {

    fun toJsonString(config: ContextAwareGestureConfig): String {
        val clean = config.sanitized()
        val root = JSONObject()

        val pinchObj = JSONObject().apply {
            put("enabled", clean.pinchConfig.enabled)
            put("enter", clean.pinchConfig.enterThresholdRatio.toDouble())
            put("gap", clean.pinchConfig.hysteresisGap.toDouble())
            put("stabilityMs", clean.pinchConfig.stabilityDurationMs)
            put("debounceMs", clean.pinchConfig.debounceCooldownMs)
            put("dragAndLongPress", clean.pinchConfig.allowDragAndLongPress)
            put("longPressMs", clean.pinchConfig.longPressThresholdMs)
        }

        val scrollObj = JSONObject().apply {
            put("enabled", clean.scrollConfig.enabled)
            put("autoGlideEnabled", clean.scrollConfig.autoGlideEnabled)
            put("horizontalEnabled", clean.scrollConfig.horizontalEnabled)
            put("diagonalEnabled", clean.scrollConfig.diagonalEnabled)
            put("returnSuppressionEnabled", clean.scrollConfig.returnSuppressionEnabled)
            put("activation", clean.scrollConfig.activationGesture.key)
            put("exit", clean.scrollConfig.exitGesture.key)
            put("activationHoldMs", clean.scrollConfig.activationHoldMs)
            put("exitHoldMs", clean.scrollConfig.exitHoldMs)
            put("sensitivity", clean.scrollConfig.sensitivity.toDouble())
            put("acceleration", clean.scrollConfig.acceleration.toDouble())
            put("deadZone", clean.scrollConfig.deadZone.toDouble())
            put("smoothing", clean.scrollConfig.smoothingPercent)
            put("naturalDirection", clean.scrollConfig.naturalDirection)
        }

        val likeObj = JSONObject().apply {
            put("enabled", clean.likeConfig.enabled)
            put("trigger", clean.likeConfig.trigger.key)
            put("snapRatio", clean.likeConfig.snapThresholdRatio.toDouble())
            put("holdMs", clean.likeConfig.stabilityHoldMs)
            put("cooldownMs", clean.likeConfig.cooldownMs)
            put("preferNode", clean.likeConfig.preferAccessibilityNode)
            put("fallbackDoubleTap", clean.likeConfig.allowDoubleTapFallbackOnVideoApps)
        }

        val systemGesturesObj = JSONObject().apply {
            put("notificationsEnabled", clean.systemGesturesConfig.notificationsEnabled)
            put("quickSettingsEnabled", clean.systemGesturesConfig.quickSettingsEnabled)
            put("screenOffExperimentalEnabled", clean.systemGesturesConfig.screenOffExperimentalEnabled)
        }

        val rulesArr = JSONArray()
        clean.appRules.forEach { rule ->
            rulesArr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("pkg", rule.packageName)
                    put("cat", rule.category.key)
                    put("label", rule.label)
                    put("action", rule.smartLikeAction.key)
                    put("scrollEnabled", rule.airScrollEnabled)
                }
            )
        }

        root.put("pinch", pinchObj)
        root.put("scroll", scrollObj)
        root.put("like", likeObj)
        root.put("systemGestures", systemGesturesObj)
        root.put("otherLikeAction", clean.defaultOtherAppLikeAction.key)
        root.put("rules", rulesArr)
        return root.toString()
    }

    fun fromJsonString(raw: String?): ContextAwareGestureConfig {
        if (raw.isNullOrBlank()) return ContextAwareGestureConfig()
        return try {
            val root = JSONObject(raw)
            val pinchObj = root.optJSONObject("pinch")
            val pinch = if (pinchObj != null) {
                SmartPinchConfig(
                    enabled = pinchObj.optBoolean("enabled", true),
                    enterThresholdRatio = pinchObj.optDouble("enter", SmartPinchConfig.DEFAULT_ENTER_RATIO.toDouble()).toFloat(),
                    hysteresisGap = pinchObj.optDouble("gap", SmartPinchConfig.DEFAULT_HYSTERESIS_GAP.toDouble()).toFloat(),
                    stabilityDurationMs = pinchObj.optLong("stabilityMs", SmartPinchConfig.DEFAULT_STABILITY_MS),
                    debounceCooldownMs = pinchObj.optLong("debounceMs", SmartPinchConfig.DEFAULT_DEBOUNCE_MS),
                    allowDragAndLongPress = pinchObj.optBoolean("dragAndLongPress", true),
                    longPressThresholdMs = pinchObj.optLong("longPressMs", SmartPinchConfig.DEFAULT_LONG_PRESS_MS)
                )
            } else {
                SmartPinchConfig()
            }

            val scrollObj = root.optJSONObject("scroll")
            val scroll = if (scrollObj != null) {
                AirScrollConfig(
                    enabled = scrollObj.optBoolean("enabled", true),
                    autoGlideEnabled = scrollObj.optBoolean("autoGlideEnabled", true),
                    horizontalEnabled = scrollObj.optBoolean("horizontalEnabled", true),
                    diagonalEnabled = scrollObj.optBoolean("diagonalEnabled", true),
                    returnSuppressionEnabled = scrollObj.optBoolean("returnSuppressionEnabled", true),
                    activationGesture = ScrollActivationGesture.fromKey(scrollObj.optString("activation")),
                    exitGesture = ScrollExitGesture.fromKey(scrollObj.optString("exit")),
                    activationHoldMs = scrollObj.optLong("activationHoldMs", AirScrollConfig.DEFAULT_ACTIVATION_HOLD_MS),
                    exitHoldMs = scrollObj.optLong("exitHoldMs", AirScrollConfig.DEFAULT_EXIT_HOLD_MS),
                    sensitivity = scrollObj.optDouble("sensitivity", AirScrollConfig.DEFAULT_SCROLL_SENSITIVITY.toDouble()).toFloat(),
                    acceleration = scrollObj.optDouble("acceleration", AirScrollConfig.DEFAULT_ACCELERATION.toDouble()).toFloat(),
                    deadZone = scrollObj.optDouble("deadZone", AirScrollConfig.DEFAULT_DEAD_ZONE.toDouble()).toFloat(),
                    smoothingPercent = scrollObj.optInt("smoothing", AirScrollConfig.DEFAULT_SMOOTHING_PERCENT),
                    naturalDirection = scrollObj.optBoolean("naturalDirection", true)
                )
            } else {
                AirScrollConfig()
            }

            val likeObj = root.optJSONObject("like")
            val like = if (likeObj != null) {
                SmartLikeConfig(
                    enabled = likeObj.optBoolean("enabled", true),
                    trigger = SmartLikeTrigger.fromKey(likeObj.optString("trigger")),
                    snapThresholdRatio = likeObj.optDouble("snapRatio", SmartLikeConfig.DEFAULT_SNAP_RATIO.toDouble()).toFloat(),
                    stabilityHoldMs = likeObj.optLong("holdMs", SmartLikeConfig.DEFAULT_HOLD_MS),
                    cooldownMs = likeObj.optLong("cooldownMs", SmartLikeConfig.DEFAULT_COOLDOWN_MS),
                    preferAccessibilityNode = likeObj.optBoolean("preferNode", true),
                    allowDoubleTapFallbackOnVideoApps = likeObj.optBoolean("fallbackDoubleTap", true)
                )
            } else {
                SmartLikeConfig()
            }

            val sysObj = root.optJSONObject("systemGestures")
            val systemGestures = if (sysObj != null) {
                SystemGesturesConfig(
                    notificationsEnabled = sysObj.optBoolean("notificationsEnabled", true),
                    quickSettingsEnabled = sysObj.optBoolean("quickSettingsEnabled", true),
                    screenOffExperimentalEnabled = sysObj.optBoolean("screenOffExperimentalEnabled", false)
                )
            } else {
                SystemGesturesConfig()
            }

            val rulesArr = root.optJSONArray("rules")
            val rules = buildList {
                if (rulesArr != null) {
                    for (i in 0 until rulesArr.length()) {
                        val item = rulesArr.optJSONObject(i) ?: continue
                        val pkg = item.optString("pkg")
                        val label = item.optString("label")
                        if (pkg.isNotBlank() && label.isNotBlank()) {
                            add(
                                AppGestureRule(
                                    id = item.optString("id", "rule_$i"),
                                    packageName = pkg,
                                    category = AppContextCategory.fromKey(item.optString("cat")),
                                    label = label,
                                    smartLikeAction = GestureAction.fromKey(item.optString("action")),
                                    airScrollEnabled = item.optBoolean("scrollEnabled", true)
                                )
                            )
                        }
                    }
                }
            }

            val otherAction = GestureAction.fromKey(
                root.optString("otherLikeAction", GestureAction.TAP_AT_CURSOR.key)
            )

            ContextAwareGestureConfig(
                pinchConfig = pinch,
                scrollConfig = scroll,
                likeConfig = like,
                systemGesturesConfig = systemGestures,
                defaultOtherAppLikeAction = otherAction,
                appRules = rules.ifEmpty { ContextAwareGestureConfig.defaultAppRules() }
            ).sanitized()
        } catch (_: Throwable) {
            ContextAwareGestureConfig()
        }
    }
}

class DataStoreTmsoSettingsRepository(
    private val context: Context
) : TmsoSettingsRepository {

    override val userPreferences: Flow<TmsoUserPreferences> = context.tmsoDataStore.data.map { prefs ->
        val rawDiameter = prefs[KEY_CURSOR_DIAMETER_DP] ?: CursorConfig.DEFAULT_CURSOR_DIAMETER_DP
        val rawSensitivity = prefs[KEY_SENSITIVITY] ?: CursorConfig.DEFAULT_SENSITIVITY
        val rawSmoothing = prefs[KEY_SMOOTHING_PERCENT] ?: CursorConfig.DEFAULT_SMOOTHING_PERCENT
        val cursorStyle = CursorStyle.fromKey(prefs[KEY_CURSOR_STYLE])
        val customUri = prefs[KEY_CUSTOM_CURSOR_URI]
        val visualEffect = prefs[KEY_VISUAL_EFFECT_ENABLED] ?: true
        val effectType = prefs[KEY_EFFECT_TYPE] ?: "sparkle_trail"
        val favoriteApp = prefs[KEY_FAVORITE_APP_PACKAGE]
        val language = AppLanguage.fromTag(prefs[KEY_LANGUAGE_TAG])
            ?: LocaleHelper.resolveInitialLanguage()
        val themeMode = AppThemeMode.fromKey(prefs[KEY_THEME_MODE])
        val showOverlay = prefs[KEY_SHOW_OVERLAY] ?: true
        val gestureConfig = GestureConfigSerializer.fromJsonString(prefs[KEY_GESTURE_CONFIG_JSON])

        TmsoUserPreferences(
            cursorConfig = CursorConfigController.sanitize(
                diameterDp = rawDiameter,
                sensitivity = rawSensitivity,
                smoothingPercent = rawSmoothing
            ).copy(
                cursorStyle = cursorStyle,
                customImageUri = customUri,
                visualEffectEnabled = visualEffect,
                effectType = effectType
            ),
            language = language,
            themeMode = themeMode,
            showLandmarkOverlay = showOverlay,
            gestureConfig = gestureConfig,
            favoriteAppPackage = favoriteApp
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

    override suspend fun updateCursorStyle(style: CursorStyle) {
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_CURSOR_STYLE] = style.key
        }
    }

    override suspend fun updateCustomCursorUri(uri: String?) {
        context.tmsoDataStore.edit { prefs ->
            if (uri != null) {
                prefs[KEY_CUSTOM_CURSOR_URI] = uri
            } else {
                prefs.remove(KEY_CUSTOM_CURSOR_URI)
            }
        }
    }

    override suspend fun updateVisualEffectEnabled(enabled: Boolean) {
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_VISUAL_EFFECT_ENABLED] = enabled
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

    override suspend fun updateGestureConfig(config: ContextAwareGestureConfig) {
        val json = GestureConfigSerializer.toJsonString(config)
        context.tmsoDataStore.edit { prefs ->
            prefs[KEY_GESTURE_CONFIG_JSON] = json
        }
    }

    override suspend fun updateFavoriteAppPackage(packageName: String?) {
        AirMouseRuntimeBridge.updateFavoriteAppPackage(packageName)
        context.tmsoDataStore.edit { prefs ->
            if (packageName != null) {
                prefs[KEY_FAVORITE_APP_PACKAGE] = packageName
            } else {
                prefs.remove(KEY_FAVORITE_APP_PACKAGE)
            }
        }
    }

    private companion object {
        val KEY_CURSOR_DIAMETER_DP = intPreferencesKey("cursor_diameter_dp")
        val KEY_SENSITIVITY = floatPreferencesKey("sensitivity_multiplier")
        val KEY_SMOOTHING_PERCENT = intPreferencesKey("smoothing_percent")
        val KEY_CURSOR_STYLE = stringPreferencesKey("cursor_style")
        val KEY_CUSTOM_CURSOR_URI = stringPreferencesKey("custom_cursor_uri")
        val KEY_VISUAL_EFFECT_ENABLED = booleanPreferencesKey("visual_effect_enabled")
        val KEY_EFFECT_TYPE = stringPreferencesKey("effect_type")
        val KEY_FAVORITE_APP_PACKAGE = stringPreferencesKey("favorite_app_package")
        val KEY_LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_SHOW_OVERLAY = booleanPreferencesKey("show_landmark_overlay")
        val KEY_GESTURE_CONFIG_JSON = stringPreferencesKey("context_gesture_config_v1")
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

    override suspend fun updateCursorStyle(style: CursorStyle) {
        val current = _prefs.value
        _prefs.value = current.copy(
            cursorConfig = current.cursorConfig.copy(cursorStyle = style)
        )
    }

    override suspend fun updateCustomCursorUri(uri: String?) {
        val current = _prefs.value
        _prefs.value = current.copy(
            cursorConfig = current.cursorConfig.copy(customImageUri = uri)
        )
    }

    override suspend fun updateVisualEffectEnabled(enabled: Boolean) {
        val current = _prefs.value
        _prefs.value = current.copy(
            cursorConfig = current.cursorConfig.copy(visualEffectEnabled = enabled)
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

    override suspend fun updateGestureConfig(config: ContextAwareGestureConfig) {
        _prefs.value = _prefs.value.copy(gestureConfig = config.sanitized())
    }

    override suspend fun updateFavoriteAppPackage(packageName: String?) {
        AirMouseRuntimeBridge.updateFavoriteAppPackage(packageName)
        _prefs.value = _prefs.value.copy(favoriteAppPackage = packageName)
    }
}
