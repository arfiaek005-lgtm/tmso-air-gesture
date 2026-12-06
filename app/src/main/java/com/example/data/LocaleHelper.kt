package com.example.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LocaleHelper {

    private const val PREFS_NAME = "tmso_locale_cache"
    private const val KEY_LANGUAGE_TAG = "selected_language_tag"

    fun resolveInitialLanguage(deviceLocale: Locale = Locale.getDefault()): AppLanguage {
        return if (deviceLocale.language.equals(AppLanguage.ARABIC.tag, ignoreCase = true)) {
            AppLanguage.ARABIC
        } else {
            AppLanguage.ENGLISH
        }
    }

    fun getCachedOrDefaultLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTag = prefs.getString(KEY_LANGUAGE_TAG, null)
        return AppLanguage.fromTag(savedTag) ?: resolveInitialLanguage()
    }

    fun cacheLanguage(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_TAG, language.tag)
            .apply()
    }

    fun applyLanguageContext(base: Context, language: AppLanguage): Context {
        val locale = Locale.forLanguageTag(language.tag)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
