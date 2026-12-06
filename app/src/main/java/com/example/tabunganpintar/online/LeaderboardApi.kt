package com.example.tabunganpintar.online

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

/** One leaderboard row as the app uses it. The account's email is never part of it. */
data class LeaderboardEntry(val userId: String, val nickname: String, val totalEarned: Long)

/**
 * A row of public.leaderboard_entries as JSON. Fields are nullable because Gson fills them without
 * Kotlin's null checks; [toEntry] drops incomplete rows.
 */
internal data class LeaderboardRowDto(
    @SerializedName("user_id") val userId: String?,
    @SerializedName("nickname") val nickname: String?,
    @SerializedName("total_earned") val totalEarned: Long?
) {
    fun toEntry(): LeaderboardEntry? {
        val id = userId ?: return null
        val name = nickname ?: return null
        val total = totalEarned ?: return null
        return LeaderboardEntry(id, name, total)
    }
}

/** What "Kirim Rekor" sends. updated_at is set by the database, not by the app. */
internal data class LeaderboardSubmissionDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("nickname") val nickname: String,
    @SerializedName("total_earned") val totalEarned: Long
)

/**
 * Retrofit interface for the Supabase REST API (PostgREST) on public.leaderboard_entries.
 * Filters use PostgREST syntax, e.g. user_id=eq.<uuid>. The apikey header is added by the
 * OkHttp interceptor in [OnlineServices]; requests for one account carry that account's access token
 * so Row Level Security can check auth.uid().
 */
internal interface LeaderboardApi {
    /** Public: highest total_earned first. */
    @GET("rest/v1/leaderboard_entries")
    suspend fun topScores(
        @Query("select") select: String,
        @Query("order") order: String,
        @Query("limit") limit: Int
    ): List<LeaderboardRowDto>

    @GET("rest/v1/leaderboard_entries")
    suspend fun entryOf(
        @Header("Authorization") authorization: String,
        @Query("select") select: String,
        @Query("user_id") userIdFilter: String
    ): List<LeaderboardRowDto>

    /** Insert or update the account's single row (user_id is the primary key). */
    @Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/leaderboard_entries")
    suspend fun upsert(
        @Header("Authorization") authorization: String,
        @Query("on_conflict") onConflict: String,
        @Body entry: LeaderboardSubmissionDto
    ): List<LeaderboardRowDto>

    /** Returns the deleted rows: empty when there was nothing to delete or RLS did not allow it. */
    @Headers("Prefer: return=representation")
    @DELETE("rest/v1/leaderboard_entries")
    suspend fun delete(
        @Header("Authorization") authorization: String,
        @Query("user_id") userIdFilter: String
    ): List<LeaderboardRowDto>
}
