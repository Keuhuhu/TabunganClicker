package com.example.tabunganpintar.online

import retrofit2.HttpException

/**
 * The leaderboard repository: calls through Retrofit, with no state of its own (the board on screen is
 * kept by LeaderboardViewModel). Reading the top scores needs no account; reading, sending and
 * deleting the player's own row use the signed-in account's access token, and the database's Row
 * Level Security decides what that account may change. Nothing here touches the Room save.
 */
internal object OnlineLeaderboard {
    const val TOP_LIMIT = 100
    private const val COLUMNS = "user_id,nickname,total_earned"
    private const val ORDER = "total_earned.desc,updated_at.asc"
    suspend fun top(): List<LeaderboardEntry> =
        OnlineServices.leaderboardApi.topScores(COLUMNS, ORDER, TOP_LIMIT).mapNotNull { it.toEntry() }

    suspend fun ownEntry(): LeaderboardEntry? = withAccount { bearer, userId ->
        OnlineServices.leaderboardApi.entryOf(bearer, COLUMNS, "eq.$userId").firstNotNullOfOrNull { it.toEntry() }
    }

    /** Sends a snapshot of [totalEarned] under [nickname]; one row per account, replaced on every send. */
    suspend fun submit(nickname: String, totalEarned: Long): LeaderboardEntry {
        if (!OnlineAccount.isEmailConfirmed()) throw EmailNotConfirmedException()
        return withAccount { bearer, userId ->
            OnlineServices.leaderboardApi
                .upsert(bearer, "user_id", LeaderboardSubmissionDto(userId, nickname, totalEarned))
                .firstNotNullOfOrNull { it.toEntry() }
                ?: LeaderboardEntry(userId, nickname, totalEarned)
        }
    }

    /** True when a row was deleted, false when the account had none. */
    suspend fun deleteOwn(): Boolean = withAccount { bearer, userId ->
        OnlineServices.leaderboardApi.delete(bearer, "eq.$userId").isNotEmpty()
    }

    /**
     * Runs [block] with "Bearer <access token>" and the account id. An expired token (HTTP 401, e.g. just
     * after the app returns from the background) is refreshed once and the call is retried.
     */
    private suspend fun <T> withAccount(block: suspend (bearer: String, userId: String) -> T): T {
        val auth = OnlineServices.auth
        val session = auth.currentSessionOrNull() ?: throw NotSignedInException()
        val userId = session.user?.id ?: auth.retrieveUserForCurrentSession(updateSession = true).id
        try {
            return block("Bearer ${session.accessToken}", userId)
        } catch (error: HttpException) {
            if (error.code() != 401) throw error
        }
        auth.refreshCurrentSession()
        val token = auth.currentAccessTokenOrNull() ?: throw NotSignedInException()
        return block("Bearer $token", userId)
    }
}
