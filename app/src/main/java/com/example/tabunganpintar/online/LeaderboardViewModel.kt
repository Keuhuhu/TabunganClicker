package com.example.tabunganpintar.online

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the REKOR ONLINE board shows: its rows, whether it is loading, the last failure, and whether
 * LIHAT SEMUA is open. This is the ViewModel of Praktek 10's next step ("simpan status ... agar tidak
 * hilang saat Fragment dibuat ulang") in Praktek 8's Repository + ViewModel pattern: [OnlineLeaderboard]
 * is the repository that calls Retrofit, and this class only keeps state in a [StateFlow].
 *
 * MainActivity owns it (activityViewModels in StatsFragment), so it outlives the Rekor fragment:
 * switching tabs, turning the phone, or changing the language or theme (each rebuilds the views, the
 * last two the whole Activity) shows the same board at once instead of fetching it again. A load runs in
 * [viewModelScope], so it also finishes when the player leaves Rekor meanwhile. The board is fetched again
 * only when it is older than [FRESH_MS] or the player asks.
 */
internal class LeaderboardViewModel : ViewModel() {

    data class BoardState(
        val entries: List<LeaderboardEntry> = emptyList(),
        val loading: Boolean = false,
        /** The failure of the last load, as a string resource, so a language change re-reads it. */
        @param:StringRes val error: Int? = null,
        val expanded: Boolean = false
    )

    private val state = MutableStateFlow(BoardState())
    val board: StateFlow<BoardState> = state.asStateFlow()

    private var loadJob: Job? = null
    /** elapsedRealtime of the last successful load; 0 before the first. */
    private var loadedAtMillis = 0L

    /** Rekor opened: load the board unless a recent one is already here or on its way. */
    fun refreshIfStale() {
        if (loadJob?.isActive == true) return
        if (loadedAtMillis != 0L && SystemClock.elapsedRealtime() - loadedAtMillis < FRESH_MS) return
        refresh()
    }

    /** Loads the board now. A load already running is cancelled, so a score just sent is on the new list. */
    fun refresh() {
        loadJob?.cancel()
        state.update { it.copy(loading = true) }
        loadJob = viewModelScope.launch {
            when (val result = runOnline { OnlineLeaderboard.top() }) {
                is OnlineResult.Success -> {
                    loadedAtMillis = SystemClock.elapsedRealtime()
                    state.update { it.copy(entries = result.value, loading = false, error = null) }
                }
                is OnlineResult.Failure -> state.update { it.copy(loading = false, error = result.message) }
            }
        }
    }

    /** LIHAT SEMUA / SEMBUNYIKAN: all rows or the first ten. */
    fun toggleExpanded() = state.update { it.copy(expanded = !it.expanded) }

    private companion object {
        const val FRESH_MS = 30_000L
    }
}
