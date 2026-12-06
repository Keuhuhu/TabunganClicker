package com.example.tabunganpintar.online

import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.core.net.toUri
import com.example.tabunganpintar.R
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.time.ExperimentalTime

/**
 * Account actions for Rekor Online, all through Supabase Auth: email + password sign-up with a
 * confirmation link, sign-in, password reset by email link, and sign-out. Supabase keeps the session
 * in SharedPreferences and restores and refreshes it by itself.
 */
internal object OnlineAccount {
    /** Supabase's default minimum; a project can require more, and then the server says so. */
    const val MIN_PASSWORD_LENGTH = 6

    /**
     * Exchanges email-link codes. Not tied to one Activity, so a link keeps working if the screen is
     * recreated meanwhile; results arrive on the main thread.
     */
    private val linkScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    suspend fun signIn(email: String, password: String) {
        OnlineServices.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    /**
     * Creates the account; Supabase mails a confirmation link that opens the app. Returns true when the
     * account is signed in at once, which only happens if the project has email confirmation turned off.
     */
    suspend fun signUp(email: String, password: String): Boolean {
        val auth = OnlineServices.auth
        auth.signUpWith(Email, redirectUrl = OnlineServices.CONFIRM_REDIRECT_URL) {
            this.email = email
            this.password = password
        }
        return auth.currentSessionOrNull() != null
    }

    suspend fun sendPasswordReset(email: String) {
        OnlineServices.auth.resetPasswordForEmail(email, redirectUrl = OnlineServices.RESET_REDIRECT_URL)
    }

    suspend fun updatePassword(newPassword: String) {
        OnlineServices.auth.updateUser { password = newPassword }
    }

    /** Signs out on the server when it can be reached; without a connection the local session is cleared anyway. */
    suspend fun signOut() {
        val auth = OnlineServices.auth
        try {
            auth.signOut()
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            auth.clearSession()
        }
    }

    /** emailConfirmedAt is a kotlin.time.Instant, still marked experimental for the project's Kotlin 2.2. */
    @OptIn(ExperimentalTime::class)
    fun isEmailConfirmed(): Boolean = OnlineServices.auth.currentUserOrNull()?.emailConfirmedAt != null

    sealed interface LinkResult {
        /** The code is being exchanged with the server; a final result follows. */
        data object Exchanging : LinkResult

        /** Sign-up confirmed: the account is now signed in. */
        data object SignedIn : LinkResult

        /** Reset-password link: signed in for the moment, the player now picks a new password. */
        data object PasswordRecovery : LinkResult

        data class Failed(@param:StringRes val message: Int) : LinkResult
    }

    /**
     * Handles tabunganpintar://auth/... links from Supabase emails. Returns false for any other intent.
     * [onResult] is called later on the main thread, never from inside this call: [LinkResult.Exchanging]
     * first when the code goes to the server, then the outcome.
     */
    fun handleAuthLink(intent: Intent, onResult: (LinkResult) -> Unit): Boolean {
        val data = intent.data ?: return false
        if (data.scheme != OnlineServices.AUTH_SCHEME || data.host != OnlineServices.AUTH_HOST) return false
        val recovery = data.path == OnlineServices.RESET_PATH
        val immediate = when {
            !OnlineServices.isConfigured -> R.string.online_link_not_configured
            // An expired or already used link comes back with error parameters instead of a code.
            linkParameter(data, "error") != null || linkParameter(data, "error_code") != null -> R.string.online_link_expired
            else -> null
        }
        // PKCE: the link carries a one-time code. Without it (e.g. an old link in another format) no
        // session can be made here.
        val code = data.getQueryParameter("code")
        linkScope.launch {
            if (immediate != null || code == null) {
                onResult(LinkResult.Failed(immediate ?: failedMessage(recovery, retryable = false)))
                return@launch
            }
            onResult(LinkResult.Exchanging)
            // In a fresh process, a session that was not to be remembered is removed first.
            SessionManager.awaitReady()
            val result = runOnline { exchangeCode(code) }
            onResult(
                when (result) {
                    is OnlineResult.Success -> if (recovery) LinkResult.PasswordRecovery else LinkResult.SignedIn
                    is OnlineResult.Failure -> LinkResult.Failed(failedMessage(recovery, result.retryable))
                }
            )
        }
        return true
    }

    /**
     * The code verifier stays stored until an exchange succeeds, so a request that failed on the way
     * (most often one that never reached the server) can be sent once more with the same code.
     */
    private suspend fun exchangeCode(code: String) {
        val auth = OnlineServices.auth
        try {
            auth.exchangeCodeForSession(code)
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            auth.exchangeCodeForSession(code)
        }
    }

    /**
     * Opening a sign-up link already confirms the email on the server, before the app sees it; only the
     * automatic sign-in can fail here. A reset link, though, is needed again.
     */
    @StringRes
    private fun failedMessage(recovery: Boolean, retryable: Boolean): Int = when {
        recovery && retryable -> R.string.online_link_network_reset
        recovery -> R.string.online_link_failed_reset
        retryable -> R.string.online_link_network_confirm
        // The code belongs to the install that asked for the email; opened elsewhere it cannot be exchanged.
        else -> R.string.online_link_failed
    }

    /** Supabase puts link errors in the query or, for some flows, in the #fragment. */
    private fun linkParameter(data: Uri, name: String): String? =
        data.getQueryParameter(name)
            ?: data.fragment?.let { "tabunganpintar://x?$it".toUri().getQueryParameter(name) }
}
