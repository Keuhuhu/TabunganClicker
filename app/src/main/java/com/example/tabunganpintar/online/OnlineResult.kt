package com.example.tabunganpintar.online

import android.util.Log
import androidx.annotation.StringRes
import com.example.tabunganpintar.R
import com.google.gson.JsonParseException
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.exception.AuthWeakPasswordException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.exceptions.UnauthorizedRestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/** Outcome of one online call, ready for the UI: a value, or the string resource that explains the failure. */
internal sealed interface OnlineResult<out T> {
    data class Success<T>(val value: T) : OnlineResult<T>
    data class Failure(@param:StringRes val message: Int) : OnlineResult<Nothing> {
        /** The connection or the server failed, not the input: the same request may work if sent again. */
        val retryable: Boolean get() = message in RETRYABLE_MESSAGES
    }
}

private val RETRYABLE_MESSAGES = setOf(
    R.string.online_error_network,
    R.string.online_error_timeout,
    R.string.online_error_server,
    R.string.online_error_rate_limit
)

/** Thrown when an account call is made without a session. */
internal class NotSignedInException : IllegalStateException("Not signed in")

/** Thrown before sending a score from an account whose email is not confirmed. */
internal class EmailNotConfirmedException : IllegalStateException("Email not confirmed")

/**
 * Runs [block] and turns every failure into [OnlineResult.Failure], so a lost connection or a
 * server error never reaches the game as a crash. Real cancellation (the screen closed) still cancels.
 * Past [ONLINE_CALL_LIMIT_MS] the call is abandoned as a timeout, so no "connecting" text stays forever,
 * whatever a library or DNS lookup does underneath.
 */
internal suspend fun <T> runOnline(block: suspend () -> T): OnlineResult<T> = try {
    OnlineResult.Success(withTimeout(ONLINE_CALL_LIMIT_MS) { block() })
} catch (error: Throwable) {
    currentCoroutineContext().ensureActive()
    // Only the exception type: Supabase error messages can repeat request headers, which hold tokens.
    Log.w(LOG_TAG, "Online call failed: ${error.javaClass.name}")
    OnlineResult.Failure(onlineErrorMessage(error))
}

private const val LOG_TAG = "RekorOnline"

/** Above one request's connect + read timeouts (10 s + 15 s), with room for a token refresh. */
private const val ONLINE_CALL_LIMIT_MS = 30_000L

@StringRes
internal fun onlineErrorMessage(error: Throwable): Int = when (error) {
    is NotSignedInException -> R.string.online_error_session
    is EmailNotConfirmedException -> R.string.online_error_email_not_confirmed
    is AuthWeakPasswordException -> R.string.online_error_weak_password
    is AuthRestException -> when (error.errorCode) {
        AuthErrorCode.InvalidCredentials -> R.string.online_error_invalid_credentials
        AuthErrorCode.EmailNotConfirmed -> R.string.online_error_email_not_confirmed
        AuthErrorCode.UserAlreadyExists, AuthErrorCode.EmailExists -> R.string.online_error_user_exists
        AuthErrorCode.WeakPassword -> R.string.online_error_weak_password
        AuthErrorCode.SamePassword -> R.string.online_error_same_password
        AuthErrorCode.OverEmailSendRateLimit, AuthErrorCode.OverRequestRateLimit -> R.string.online_error_rate_limit
        AuthErrorCode.EmailAddressInvalid, AuthErrorCode.EmailAddressNotAuthorized -> R.string.online_error_email_rejected
        AuthErrorCode.SignupDisabled, AuthErrorCode.EmailProviderDisabled -> R.string.online_error_signup_disabled
        AuthErrorCode.SessionNotFound, AuthErrorCode.SessionExpired, AuthErrorCode.RefreshTokenNotFound,
        AuthErrorCode.RefreshTokenAlreadyUsed, AuthErrorCode.BadJwt -> R.string.online_error_session
        else -> R.string.online_error_server
    }
    is UnauthorizedRestException -> R.string.online_error_session
    is RestException -> R.string.online_error_server
    // Retrofit: the leaderboard REST API answered with an error status.
    is HttpException -> when (error.code()) {
        401 -> R.string.online_error_session
        // Row Level Security refused the write (not the owner, or the email is not confirmed).
        403 -> R.string.online_error_forbidden
        404 -> R.string.online_error_missing_table
        400, 409, 422 -> R.string.online_error_rejected
        429 -> R.string.online_error_rate_limit
        else -> R.string.online_error_server
    }
    // Reached no answer in time: often a connection that died while the app was in the background.
    is SocketTimeoutException, is HttpRequestTimeoutException, is TimeoutCancellationException ->
        R.string.online_error_timeout
    // No connection or DNS failure (Ktor's HttpRequestException is an IOException too).
    is IOException -> R.string.online_error_network
    is JsonParseException -> R.string.online_error_server
    else -> R.string.online_error_server
}
