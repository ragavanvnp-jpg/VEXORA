package com.vexora.app.data.i18n

import android.content.Context
import android.content.res.Configuration
import com.vexora.app.core.model.LanguageLogic
import java.util.Locale

/**
 * Per-device app language (v1.5.0). Manual locale wrap - no extra
 * dependencies, works on minSdk 26. "" means follow the system language.
 */
object LanguageManager {
    private const val PREFS = "vexora_language"
    private const val KEY_CODE = "language_code"
    private const val KEY_CHOSEN = "language_chosen_by_user"

    /** Saved code: "" = system default. */
    fun savedCode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CODE, "") ?: ""

    /** True once the user has explicitly picked a language. */
    fun hasUserChoice(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CHOSEN, false)

    fun save(context: Context, code: String) {
        val clean = if (LanguageLogic.isSupported(code)) code.trim().lowercase() else ""
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_CODE, clean)
            .putBoolean(KEY_CHOSEN, true)
            .apply()
    }

    /** Wrap a base context with the saved locale (call from attachBaseContext). */
    fun wrap(base: Context): Context {
        val code = savedCode(base)
        if (code.isBlank()) return base
        return wrapWith(base, code)
    }

    fun wrapWith(base: Context, code: String): Context {
        if (code.isBlank()) return base
        val locale = Locale.forLanguageTag(code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
