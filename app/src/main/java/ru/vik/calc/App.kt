package ru.vik.calc

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/**
 * Выбранная пользователем тема оформления.
 * Хранится в настройках приложения и применяется при старте и при переключении.
 */
object ThemePrefs {

    private const val PREFS = "vik_settings"
    private const val KEY_THEME = "theme_mode"

    const val MODE_SYSTEM = 0
    const val MODE_LIGHT = 1
    const val MODE_DARK = 2

    fun getMode(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_THEME, MODE_SYSTEM)

    fun setMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_THEME, mode)
            .apply()
        apply(mode)
    }

    /** Применяет тему ко всему приложению. */
    fun apply(mode: Int) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                MODE_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                MODE_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}

/** Применяет сохранённую тему до создания экранов. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        ThemePrefs.apply(ThemePrefs.getMode(this))
    }
}
