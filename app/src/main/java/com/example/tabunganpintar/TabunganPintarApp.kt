package com.example.tabunganpintar

import android.app.Application
import com.example.tabunganpintar.online.SessionManager

/**
 * Applies the saved theme and language before the first screen is created, as in the course's settings
 * pattern (Praktek 7), checks the Rekor Online session (Praktek 6: without Ingat saya it is dropped on a
 * new start), and creates the announcement notification channel (Teori 11) so it exists before any
 * message arrives.
 */
class TabunganPintarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        GamePreferences.applyTheme(this)
        GamePreferences.applyLanguage(this)
        SessionManager.forgetUnlessRemembered(this)
        GameNotifications.createChannel(this)
    }
}
