package com.example.tabunganpintar.online

import android.os.SystemClock
import com.example.tabunganpintar.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import io.ktor.client.engine.android.Android
import kotlin.time.Duration.Companion.seconds
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * The two clients behind Rekor Online, both created on first use so a game that never opens the
 * Rekor tab makes no network setup at all.
 *
 * - [supabase]: Supabase Auth only (sign up, sign in, email links, session refresh and storage).
 * - [leaderboardApi]: Retrofit for the leaderboard table through the Supabase REST API (PostgREST).
 *
 * The URL and publishable key come from BuildConfig, which build.gradle.kts fills from
 * local.properties. With either one empty, [isConfigured] is false and nothing here is created.
 */
internal object OnlineServices {
    const val AUTH_SCHEME = "tabunganpintar"
    const val AUTH_HOST = "auth"
    const val CONFIRM_PATH = "/confirm"
    const val RESET_PATH = "/reset"

    /** Redirect URLs that must be listed in Supabase → Authentication → URL Configuration. */
    const val CONFIRM_REDIRECT_URL = "$AUTH_SCHEME://$AUTH_HOST$CONFIRM_PATH"
    const val RESET_REDIRECT_URL = "$AUTH_SCHEME://$AUTH_HOST$RESET_PATH"

    /** Shared by both clients: time to open a connection, and the longest silence while waiting for an answer. */
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    val supabase: SupabaseClient by lazy {
        check(isConfigured) { "Rekor Online is not configured" }
        createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY) {
            defaultLogLevel = LogLevel.WARNING
            // Ktor's Android engine (HttpURLConnection) waits up to 100 s for an answer and reuses pooled
            // connections. On a phone network an idle connection can die unnoticed; the next sign-in or
            // email-link exchange then waited on it (5 Dec: "Menghubungi server…" that never ended).
            httpEngine = Android.create {
                connectTimeout = CONNECT_TIMEOUT_MS
                socketTimeout = READ_TIMEOUT_MS
                // Auth calls are rare, so a fresh connection each time costs little and never meets a dead one.
                requestConfig = { setRequestProperty("Connection", "close") }
            }
            // Sign-up and password reset wait for the server to send an email (up to ~6 s seen so far).
            requestTimeout = 20.seconds
            install(Auth) {
                // PKCE: an email link carries a one-time code that only this install can exchange,
                // not the session tokens themselves.
                flowType = FlowType.PKCE
                scheme = AUTH_SCHEME
                host = AUTH_HOST
                // The session is saved in SharedPreferences, loaded at start and refreshed
                // automatically while the app is in the foreground (library defaults).
            }
        }
    }

    val auth: Auth get() = supabase.auth

    /**
     * A pooled connection can die while the app is in the background (for example while the player
     * opens the confirmation email), and OkHttp may reuse it without noticing: the request then waits
     * for the read timeout and never reaches the server. After a pause this long, idle connections are
     * dropped and the next request opens a fresh one.
     */
    private const val IDLE_RECONNECT_MS = 15_000L

    @Volatile
    private var lastNetworkAt = 0L

    /**
     * Debug builds only: every leaderboard request and response in Logcat under the tag OkHttp
     * (--> GET .../rest/v1/leaderboard_entries, <-- 200). Added after the apikey interceptor, so it sees the
     * headers that are really sent; the key and the account's access token are printed as ██. Bodies hold
     * only user_id, nickname and total_earned. Release builds add no logging at all.
     */
    private fun debugLogging() = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
        redactHeader("apikey")
        redactHeader("Authorization")
    }

    val leaderboardApi: LeaderboardApi by lazy {
        check(isConfigured) { "Rekor Online is not configured" }
        val key = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        val pool = ConnectionPool()
        val http = OkHttpClient.Builder()
            .connectionPool(pool)
            .connectTimeout(CONNECT_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .addInterceptor { chain ->
                // Runs before a connection is picked, so evicting here keeps a stale one from being used.
                if (SystemClock.elapsedRealtime() - lastNetworkAt > IDLE_RECONNECT_MS) pool.evictAll()
                lastNetworkAt = SystemClock.elapsedRealtime()
                val request = chain.request().newBuilder().header("apikey", key)
                // Anonymous request: a publishable key (sb_publishable_...) belongs only in the apikey
                // header. The legacy anon key is a JWT and is also sent as the bearer token.
                if (chain.request().header("Authorization") == null && key.startsWith("eyJ")) {
                    request.header("Authorization", "Bearer $key")
                }
                try {
                    chain.proceed(request.build())
                } finally {
                    lastNetworkAt = SystemClock.elapsedRealtime()
                }
            }
            .apply { if (BuildConfig.DEBUG) addInterceptor(debugLogging()) }
            .build()
        Retrofit.Builder()
            .baseUrl(BuildConfig.SUPABASE_URL.trimEnd('/') + "/")
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LeaderboardApi::class.java)
    }
}
