package com.example.tabunganpintar

import android.content.Context

object GamePreferences {
    private const val FILE_NAME = "tabungan_pintar_settings"
    private const val KEY_ANIMATIONS_ENABLED = "animations_enabled"
    private const val KEY_CAMPUS_BOOST_ENABLED = "campus_boost_enabled"

    fun campusBoostEnabled(context: Context): Boolean =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CAMPUS_BOOST_ENABLED, false)

    fun setCampusBoostEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CAMPUS_BOOST_ENABLED, enabled)
            .apply()
    }

    fun animationsEnabled(context: Context): Boolean =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ANIMATIONS_ENABLED, true)

    fun setAnimationsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ANIMATIONS_ENABLED, enabled)
            .apply()
    }
}
