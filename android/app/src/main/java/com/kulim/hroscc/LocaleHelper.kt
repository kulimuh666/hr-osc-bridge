package com.kulim.hroscc

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Per-app language: stores the chosen language in SharedPreferences and wraps each
 * Activity's base context so resource lookup uses that locale (works on all API levels,
 * minSdk 26 — no AppCompat / LocaleManager required).
 */
object LocaleHelper {
    private const val PREFS = "config"
    private const val KEY = "language"

    fun savedLanguage(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

    fun save(context: Context, lang: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, lang).apply()
    }

    /** Wrap [base] so resource lookup uses the saved app language (if one was chosen). */
    fun wrap(base: Context): Context {
        val lang = savedLanguage(base) ?: return base
        val locale = Locale.forLanguageTag(lang)
        if (locale.language.isNullOrEmpty()) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}