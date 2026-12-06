package com.example.tabunganpintar

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives Firebase Cloud Messaging messages (Teori 11).
 *
 * A data message ("judul", "isi", optional "tab") always arrives here. A notification message from
 * the Firebase console arrives here only while the game is in the foreground; in the background
 * Android shows it by itself with the icon and channel named in the manifest, and its custom data
 * (such as "tab") comes along as Intent extras when it is tapped.
 */
class GameMessagingService : FirebaseMessagingService() {

    /**
     * No server of this app keeps tokens: the player copies it from Rekor for a test message. The
     * course's callback; firebase-messaging 25.x deprecates it for onRegistered() (see GameNotifications).
     */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, "New FCM token received")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // Turned off in the settings: a message that still arrives (e.g. sent before the topic was
        // left) is dropped.
        if (!GamePreferences.notificationsEnabled(this)) return
        val title = message.data["judul"] ?: message.notification?.title ?: getString(R.string.app_name)
        val body = message.data["isi"] ?: message.notification?.body ?: return
        GameNotifications.show(this, title, body, message.data[GameNotifications.EXTRA_OPEN_TAB])
    }

    private companion object {
        const val TAG = "FCM"
    }
}
