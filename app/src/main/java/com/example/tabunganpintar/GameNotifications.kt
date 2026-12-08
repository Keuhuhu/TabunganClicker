package com.example.tabunganpintar

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

/**
 * Announcement notifications through Firebase Cloud Messaging (Teori 11). Optional twice over: the
 * build needs app/google-services.json, and the player turns them on in Rekor → PENGATURAN.
 *
 * Turning them on lets FCM create the device token and joins the topic [TOPIC], so a message sent from
 * the Firebase console to that topic (or to the token, for a test) reaches the phone. The token is
 * shown to the player for testing but never sent to Rekor Online or any other server of this app.
 *
 * Token calls follow the course (getToken, deleteToken, onNewToken). firebase-messaging 25.x, which
 * the course's Firebase BoM 34.18.0 brings in, marks them deprecated in favour of register(),
 * unregister() and onRegistered(); they still work, so the course's API is kept on purpose.
 */
object GameNotifications {
    /** Notification channel (Android 8+) and the FCM topic; the manifest names the same channel. */
    const val CHANNEL_ID = "pengumuman"
    const val TOPIC = "pengumuman"

    /** Intent extra, and FCM data key, naming the tab a tapped notification opens. */
    const val EXTRA_OPEN_TAB = "tab"
    const val TAB_MAIN = "main"
    const val TAB_SHOP = "shop"
    const val TAB_STATS = "rekor"
    const val TAB_GACHA = "gacha"
    /** The tab's name before the gacha replaced Judi; the server function still knows only this one. */
    const val TAB_GACHA_OLD = "judi"

    /** Firebase is set up in this build and FirebaseApp started (from google-services.json). */
    fun isAvailable(context: Context): Boolean =
        BuildConfig.FCM_CONFIGURED && FirebaseApp.getApps(context).isNotEmpty()

    /** Android 13+ asks the player before an app may post notifications. */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /**
     * The channel must exist before a notification is posted on Android 8+. Created at app start, so
     * the system can also use it for console messages that arrive while the game is in the background.
     */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.notification_channel_description) }
        // Creating it again only updates the name and description, e.g. after a language change.
        manager.createNotificationChannel(channel)
    }

    /** Opt in: let FCM make its token and join the announcement topic. [onToken] gets the token, or null. */
    fun enable(context: Context, onToken: (String?) -> Unit, onTopic: (Boolean) -> Unit) {
        if (!isAvailable(context)) {
            onToken(null)
            onTopic(false)
            return
        }
        FirebaseMessaging.getInstance().isAutoInitEnabled = true
        checkTopic(onTopic)
        fetchToken(onToken)
    }

    /**
     * Joins [TOPIC] and reports when FCM has confirmed it. Right after announcements are turned on the
     * device is still registering, and messages to the topic may not arrive for a few minutes; the
     * player can wait for this before testing. FCM cannot be asked whether a device is subscribed, so
     * Rekor calls this again when it opens: subscribing twice to the same topic changes nothing.
     */
    fun checkTopic(onTopic: (Boolean) -> Unit) {
        FirebaseMessaging.getInstance().subscribeToTopic(TOPIC).addOnCompleteListener { task ->
            onTopic(task.isSuccessful)
        }
    }

    /** The current token, for the SALIN TOKEN button; null when it cannot be had (offline, no Firebase). */
    @Suppress("DEPRECATION")
    fun fetchToken(onToken: (String?) -> Unit) {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            onToken(if (task.isSuccessful) task.result else null)
        }
    }

    /** Opt out: leave the topic, then delete the token so nothing addressed to this device arrives. */
    @Suppress("DEPRECATION")
    fun disable(context: Context) {
        if (!isAvailable(context)) return
        val messaging = FirebaseMessaging.getInstance()
        messaging.isAutoInitEnabled = false
        messaging.unsubscribeFromTopic(TOPIC).addOnCompleteListener { messaging.deleteToken() }
    }

    /**
     * Posts one announcement. Tapping it opens the game through an explicit Intent to MainActivity; the
     * extra [EXTRA_OPEN_TAB] (from the message's "tab" data key) says which tab to show.
     */
    fun show(context: Context, title: String, body: String, tab: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        createChannel(context)
        val id = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_TAB, tab)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notifikasi)
            .setColor(context.getColor(R.color.gold))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        manager.notify(id, notification)
    }
}
