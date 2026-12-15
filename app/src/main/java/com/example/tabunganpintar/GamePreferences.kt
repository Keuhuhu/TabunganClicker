package com.example.tabunganpintar

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat

/**
 * Local settings in one SharedPreferences file: animation, sound, music volume and source, the secret achievement, language, display theme, the campus boost opt-in,
 * the announcement notifications opt-in, the last Rekor Online display name, the Kejar Koin record, and Pencapaian's list or grid view. (The Supabase session lives in the library's own storage.)
 */
object GamePreferences {
    private const val FILE_NAME = "tabungan_pintar_settings"
    private const val KEY_ANIMATIONS_ENABLED = "animations_enabled"
    private const val KEY_CAMPUS_BOOST_ENABLED = "campus_boost_enabled"
    private const val KEY_SOUND_ENABLED = "sound_enabled"
    private const val KEY_MUSIC_VOLUME = "music_volume"
    private const val KEY_MUSIC_SOURCE = "music_source"
    private const val KEY_SECRET_UNLOCKED = "secret_unlocked"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_THEME = "theme"
    private const val KEY_ONLINE_NICKNAME = "online_nickname"
    private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
    private const val KEY_COIN_RUSH_BEST = "coin_rush_best"
    private const val KEY_ACHIEVEMENTS_GRID = "achievements_grid"

    const val DEFAULT_MUSIC_VOLUME = 40

    const val LANGUAGE_INDONESIAN = "id"
    const val LANGUAGE_ENGLISH = "en"

    const val THEME_DARK = "dark"
    const val THEME_LIGHT = "light"
    const val THEME_SYSTEM = "system"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun campusBoostEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CAMPUS_BOOST_ENABLED, false)

    fun setCampusBoostEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CAMPUS_BOOST_ENABLED, enabled).apply()
    }

    /** Most coins caught in one round of Kejar Koin (like the course's high score in SharedPreferences). */
    fun coinRushBest(context: Context): Int = prefs(context).getInt(KEY_COIN_RUSH_BEST, 0)

    fun setCoinRushBest(context: Context, coins: Int) {
        prefs(context).edit { putInt(KEY_COIN_RUSH_BEST, coins) }
    }

    /** Pencapaian shown as a grid of badges (true) or as a list (false). */
    fun achievementsGrid(context: Context): Boolean = prefs(context).getBoolean(KEY_ACHIEVEMENTS_GRID, false)

    fun setAchievementsGrid(context: Context, grid: Boolean) {
        prefs(context).edit { putBoolean(KEY_ACHIEVEMENTS_GRID, grid) }
    }

    fun animationsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ANIMATIONS_ENABLED, true)

    fun setAnimationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ANIMATIONS_ENABLED, enabled).apply()
    }

    /** Sound effects are on by default. */
    fun soundEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SOUND_ENABLED, true)

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    /** Background music volume, 0 (off) to 100. */
    fun musicVolume(context: Context): Int = prefs(context).getInt(KEY_MUSIC_VOLUME, DEFAULT_MUSIC_VOLUME).coerceIn(0, 100)

    fun setMusicVolume(context: Context, volume: Int) {
        prefs(context).edit { putInt(KEY_MUSIC_VOLUME, volume) }
    }

    /** The game's own song by default. The secret song counts only once it is unlocked. */
    fun musicSource(context: Context): MusicSource {
        val saved = prefs(context).getString(KEY_MUSIC_SOURCE, null)
        val source = MusicSource.entries.find { it.name == saved } ?: MusicSource.GAME
        return if (source == MusicSource.SECRET && !secretUnlocked(context)) MusicSource.GAME else source
    }

    fun setMusicSource(context: Context, source: MusicSource) {
        prefs(context).edit { putString(KEY_MUSIC_SOURCE, source.name) }
    }

    /** The secret achievement. It lives here, not in Room, so Pencapaian and its counter never show it. */
    fun secretUnlocked(context: Context): Boolean = prefs(context).getBoolean(KEY_SECRET_UNLOCKED, false)

    fun setSecretUnlocked(context: Context) {
        prefs(context).edit { putBoolean(KEY_SECRET_UNLOCKED, true) }
    }

    /** Announcement notifications (Firebase Cloud Messaging) are off until the player turns them on. */
    fun notificationsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIFICATIONS_ENABLED, false)

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
    }

    /** Last display name sent to Rekor Online, to fill the name field next time. */
    fun onlineNickname(context: Context): String = prefs(context).getString(KEY_ONLINE_NICKNAME, "").orEmpty()

    fun setOnlineNickname(context: Context, nickname: String) {
        prefs(context).edit().putString(KEY_ONLINE_NICKNAME, nickname).apply()
    }

    /** "id" (default, res/values) or "en" (res/values-en). */
    fun language(context: Context): String =
        when (prefs(context).getString(KEY_LANGUAGE, LANGUAGE_INDONESIAN)) {
            LANGUAGE_ENGLISH -> LANGUAGE_ENGLISH
            else -> LANGUAGE_INDONESIAN
        }

    fun setLanguage(context: Context, language: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, language).apply()
    }

    /**
     * Applies the saved language to the whole app. AppCompat picks res/values or res/values-en and
     * recreates open activities when the language changes. Called at startup by [TabunganPintarApp]
     * (needed below Android 13, where AppCompat keeps the choice only in memory) and whenever the
     * player picks a language. On Android 13+ the system stores the per-app language itself, and the
     * startup call does nothing because no Activity exists yet.
     */
    fun applyLanguage(context: Context) {
        val tags = language(context)
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != tags) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tags))
        }
    }

    /** "dark" (default: the night arcade look), "light", or "system" (follow the phone's dark theme). */
    fun theme(context: Context): String =
        when (prefs(context).getString(KEY_THEME, THEME_DARK)) {
            THEME_LIGHT -> THEME_LIGHT
            THEME_SYSTEM -> THEME_SYSTEM
            else -> THEME_DARK
        }

    fun setTheme(context: Context, theme: String) {
        prefs(context).edit { putString(KEY_THEME, theme) }
    }

    /**
     * Applies the saved theme to the whole app (Praktek 7): night mode makes Android read colors from
     * res/values-night, otherwise from res/values. Called at startup by [TabunganPintarApp], before the
     * first screen, and whenever the player picks a theme; AppCompat then recreates open activities.
     */
    fun applyTheme(context: Context) {
        AppCompatDelegate.setDefaultNightMode(
            when (theme(context)) {
                THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                THEME_SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                else -> AppCompatDelegate.MODE_NIGHT_YES
            }
        )
    }

    /**
     * Called from MainActivity.onCreate, once AppCompat can reach the system's per-app language.
     * Nothing chosen yet (first start on Android 13+): apply the saved language, Indonesian by default,
     * so every Android version starts the same. A language already chosen, also one picked in Android's
     * settings, wins and is copied into the saved setting.
     */
    fun syncLanguage(context: Context) {
        val active = AppCompatDelegate.getApplicationLocales()
        if (active.isEmpty) {
            applyLanguage(context)
        } else {
            val shown = if (active[0]?.language == LANGUAGE_ENGLISH) LANGUAGE_ENGLISH else LANGUAGE_INDONESIAN
            if (shown != language(context)) setLanguage(context, shown)
        }
    }
}
