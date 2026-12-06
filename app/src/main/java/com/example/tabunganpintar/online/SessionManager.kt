package com.example.tabunganpintar.online

import android.content.Context
import androidx.core.content.edit
import com.example.tabunganpintar.GamePreferences
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.ExperimentalTime

/**
 * The login session of Rekor Online, read and written only here (Praktek 6, "SessionManager").
 *
 * Supabase Auth stores the session itself (the login tokens, in the default SharedPreferences) and
 * restores it at start. This class adds the course's session keys in a file of its own:
 * - "ingat_saya": the Ingat saya (Remember me) box at sign-in; unticked, the session is dropped the
 *   next time the app process starts;
 * - "waktu_login": when this device last signed in, shown on the profile.
 *
 * The password is never stored, and the email is not copied: it is read from the Supabase session.
 * As the course notes, a real app keeps only the login token, not the email and password.
 */
internal object SessionManager {
    private const val FILE_NAME = "tabungan_pintar_session"
    private const val KEY_REMEMBER = "ingat_saya"
    private const val KEY_LOGIN_TIME = "waktu_login"

    /** What the profile card shows; [loginAtMillis] is null when not known. */
    data class Profile(val name: String, val email: String, val loginAtMillis: Long?, val remember: Boolean)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** False while a session that was not to be remembered is being removed at start. */
    private val ready = MutableStateFlow(true)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /** After a successful sign-in, never before: notes the time and the Ingat saya choice. */
    fun saveLogin(context: Context, remember: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_REMEMBER, remember)
            putLong(KEY_LOGIN_TIME, System.currentTimeMillis())
        }
    }

    /** The last Ingat saya choice; ticked by default. */
    fun remember(context: Context): Boolean = prefs(context).getBoolean(KEY_REMEMBER, true)

    /** Full logout: every session key goes, after Supabase has signed out. */
    fun clear(context: Context) {
        prefs(context).edit { clear() }
    }

    /**
     * Called at every app start by TabunganPintarApp. If the last sign-in was not to be remembered,
     * the stored session is removed on this device (no network needed) before anything can use it.
     * A player who never signed in, or ticked Ingat saya, starts with no Supabase setup at all.
     */
    fun forgetUnlessRemembered(context: Context) {
        if (!OnlineServices.isConfigured) return
        val prefs = prefs(context)
        if (prefs.getLong(KEY_LOGIN_TIME, 0L) == 0L || prefs.getBoolean(KEY_REMEMBER, true)) return
        ready.value = false
        val appContext = context.applicationContext
        scope.launch {
            try {
                val auth = OnlineServices.auth
                auth.awaitInitialization()
                auth.clearSession()
                clear(appContext)
            } finally {
                ready.value = true
            }
        }
    }

    /** Waits for the start check, so an email-link sign-in in a fresh process is not removed by it. */
    suspend fun awaitReady() {
        ready.first { it }
    }

    /** The Supabase session status, held at [SessionStatus.Initializing] while the start check runs. */
    fun status(): Flow<SessionStatus> =
        OnlineServices.auth.sessionStatus.combine(ready) { status, isReady ->
            if (isReady) status else SessionStatus.Initializing
        }

    /**
     * The signed-in profile, or null without a session. The name is the one sent to the board, else
     * the last one typed, else the part of the email before "@".
     */
    @OptIn(ExperimentalTime::class)
    fun profile(context: Context, sentName: String?): Profile? {
        val user = OnlineServices.auth.currentUserOrNull() ?: return null
        val email = user.email.orEmpty()
        val name = sentName
            ?: GamePreferences.onlineNickname(context).ifBlank { null }
            ?: email.substringBefore('@')
        val prefs = prefs(context)
        // Accounts signed in before this screen existed have no local time: the server's is used.
        val loginAt = prefs.getLong(KEY_LOGIN_TIME, 0L).takeIf { it > 0L }
            ?: user.lastSignInAt?.toEpochMilliseconds()
        return Profile(name, email, loginAt, prefs.getBoolean(KEY_REMEMBER, true))
    }
}
