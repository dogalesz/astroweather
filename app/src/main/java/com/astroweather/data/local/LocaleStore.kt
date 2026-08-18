package com.astroweather.data.local

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * The app's display language.
 *
 * Deliberately backed by `SharedPreferences` rather than the DataStore the rest
 * of the settings use: the language has to be known synchronously inside
 * `attachBaseContext`, before any coroutine could have read it, and a language
 * that arrives one frame late shows the user a flash of the wrong one.
 *
 * On Android 13 and later the choice is also handed to the system, so it appears
 * in the platform's own per-app language settings and survives anything that
 * recreates the process. Below that the configuration is wrapped by hand, which
 * is what the support library does anyway.
 */
object LocaleStore {

    private const val PREFERENCES_NAME = "astro_locale"
    private const val KEY_LANGUAGE_TAG = "language_tag"

    /** Languages the app ships translations for. Empty tag means "follow device". */
    val supportedLanguageTags: List<String> = listOf(
        "", "en", "hu", "de", "fr", "es", "it", "pt", "nl", "pl", "cs"
    )

    /** The stored BCP-47 tag, or an empty string when following the device. */
    fun languageTag(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE_TAG, "")
            .orEmpty()

    /**
     * Stores [tag] and, where the platform supports it, tells Android about it.
     *
     * The caller is responsible for recreating the activity; this only records the
     * choice, so that a caller can set the language during onboarding without an
     * immediate visible restart.
     */
    fun setLanguageTag(context: Context, tag: String) {
        val normalised = if (tag in supportedLanguageTags) tag else ""
        context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_TAG, normalised)
            .apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(android.app.LocaleManager::class.java)
            localeManager?.applicationLocales = if (normalised.isEmpty()) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(normalised)
            }
        }
    }

    /**
     * Returns [base] with the chosen language applied.
     *
     * Call from `Activity.attachBaseContext`. On Android 13 and later the system
     * has already applied the per-app locale, so the context is returned unchanged
     * rather than fighting the platform over it.
     */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = languageTag(base)
        if (tag.isEmpty()) return base

        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return base.createConfigurationContext(configuration)
    }

    /**
     * The language a background component should format text in.
     *
     * Notifications and widgets are built outside any activity, so they do not get
     * the wrapped context automatically and have to ask for it.
     */
    fun localisedContext(context: Context): Context = wrap(context)

    /** The endonym for a tag — "Magyar", not "Hungarian" — as speakers expect. */
    fun displayName(tag: String): String {
        if (tag.isEmpty()) return ""
        val locale = Locale.forLanguageTag(tag)
        return locale.getDisplayLanguage(locale)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
}
