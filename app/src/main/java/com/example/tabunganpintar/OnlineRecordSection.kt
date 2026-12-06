package com.example.tabunganpintar

import android.content.Context
import android.os.Build
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.example.tabunganpintar.online.LeaderboardEntry
import com.example.tabunganpintar.online.LeaderboardViewModel
import com.example.tabunganpintar.online.OnlineAccount
import com.example.tabunganpintar.online.OnlineLeaderboard
import com.example.tabunganpintar.online.OnlineResult
import com.example.tabunganpintar.online.OnlineServices
import com.example.tabunganpintar.online.SessionManager
import com.example.tabunganpintar.online.runOnline
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/**
 * REKOR ONLINE on the Rekor tab.
 *
 * - Everyone sees the top 100 (Retrofit → Supabase REST API), listed in a RecyclerView.
 * - A signed-in account (Supabase Auth) sees its PROFIL (name, email, last sign-in, Ingat saya; read
 *   through [SessionManager], Praktek 6), picks a display name, sends a snapshot of its total earned,
 *   deletes its row, or signs out.
 *
 * The board's state lives in [LeaderboardViewModel] (owned by MainActivity), so it survives the view
 * being rebuilt; this class only draws it. Account calls run in the view's lifecycle scope. A failure
 * shows its reason and COBA LAGI, and the game itself never waits for the network. Built once per view
 * by [StatsFragment].
 */
internal class OnlineRecordSection(
    private val fragment: Fragment,
    private val leaderboard: LeaderboardViewModel
) {
    private val context: Context = fragment.requireContext()

    /** What the account area shows; rebuilt only when this changes, not on every token refresh. */
    private sealed interface AccountView {
        data object Checking : AccountView
        data object SignedOut : AccountView
        data object RefreshFailed : AccountView
        data class SignedIn(val userId: String?, val email: String?) : AccountView
    }

    private sealed interface OwnState {
        data object Loading : OwnState
        data class Loaded(val entry: LeaderboardEntry?) : OwnState
        data object Failed : OwnState
    }

    private var signedInUserId: String? = null
    /** The own row was requested for [signedInUserId]; stops a re-render from fetching it again. */
    private var ownRequested = false
    private var ownState: OwnState = OwnState.Loading
    private var nicknameDraft: String? = null
    private var busy = false
    /** The action line currently shows the own-row failure, to be cleared once the row loads. */
    private var ownErrorShown = false

    private val boardAdapter = LeaderboardAdapter()
    private lateinit var boardStatus: TextView
    private lateinit var boardProgress: ProgressBar
    private lateinit var refreshButton: PixelButton
    private lateinit var expandButton: PixelButton
    private lateinit var accountBox: LinearLayout
    private var profileNameView: TextView? = null
    private var ownNameView: TextView? = null
    private var ownScoreView: TextView? = null
    private var nicknameView: EditText? = null
    private var deleteButton: PixelButton? = null
    private var scoreView: TextView? = null
    private var actionStatus: TextView? = null
    private var retryButton: PixelButton? = null
    private val accountButtons = mutableListOf<PixelButton>()

    fun build(content: LinearLayout) {
        addSectionHeader(content, context, context.getString(R.string.stats_section_online), R.color.pink, Sprites.CROWN)
        val panel = makePanel(context, sectionFrame(context, R.color.pink))
        content.addView(panel)
        if (!OnlineServices.isConfigured) {
            panel.addView(caption(context.getString(R.string.online_not_configured)))
            return
        }
        panel.addView(caption(context.getString(R.string.online_board_caption)))
        addSpace(panel, context, R.dimen.space_xs)
        panel.addView(boardList())
        boardStatus = caption("").apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        boardProgress = ProgressBar(context, null, android.R.attr.progressBarStyleSmall).apply {
            isIndeterminate = true
            // The ProgressBar stays; its loading indicator is a spinning pixel coin.
            indeterminateDrawable = PixelCoinSpinnerDrawable(context)
            contentDescription = context.getString(R.string.online_board_loading)
            visibility = View.GONE
        }
        val statusRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusRow.addView(boardProgress, LinearLayout.LayoutParams(context.dp(20), context.dp(20)).apply {
            marginEnd = context.dimenPx(R.dimen.space_xs)
        })
        statusRow.addView(boardStatus, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        panel.addView(statusRow)
        addSpace(panel, context, R.dimen.space_xs)

        refreshButton = smallButton(R.string.online_refresh) { leaderboard.refresh() }
        expandButton = smallButton(R.string.online_show_less) { leaderboard.toggleExpanded() }
        panel.addView(buttonRow(refreshButton, expandButton))

        addSpace(panel, context, R.dimen.space_medium)
        panel.addView(PixelRuleView(context), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.pixelUnit() * 2))
        addSpace(panel, context, R.dimen.space_medium)

        accountBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(accountBox)
        addSpace(panel, context, R.dimen.space_small)
        panel.addView(caption(context.getString(R.string.online_disclaimer)))
    }

    /**
     * Called once the view exists: shows the board the ViewModel already holds, refreshes it if old, and
     * follows both the board and the session while the screen is visible.
     */
    fun start() {
        if (!OnlineServices.isConfigured) return
        renderBoard()
        leaderboard.refreshIfStale()

        val owner = fragment.viewLifecycleOwner
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { leaderboard.board.collect(::renderBoard) }
                SessionManager.status()
                    .map(::accountViewOf)
                    .distinctUntilChanged()
                    .collect(::renderAccount)
            }
        }
        fragment.collectSnapshot { snapshot ->
            scoreView?.text = context.getString(R.string.online_score_to_send, formatMoney(snapshot.state.totalEarned))
        }
    }

    private fun accountViewOf(status: SessionStatus): AccountView = when (status) {
        is SessionStatus.Authenticated -> AccountView.SignedIn(status.session.user?.id, status.session.user?.email)
        is SessionStatus.NotAuthenticated -> AccountView.SignedOut
        is SessionStatus.RefreshFailure -> AccountView.RefreshFailed
        SessionStatus.Initializing -> AccountView.Checking
    }

    // ---------------------------------------------------------------------------------------------
    // Leaderboard
    // ---------------------------------------------------------------------------------------------

    /**
     * The board's RecyclerView. The Rekor tab is one ScrollView, so the list does not scroll on its own:
     * it is as tall as its rows (10, or up to 100 after LIHAT SEMUA) and scrolls with the page.
     */
    private fun boardList(): RecyclerView = RecyclerView(context).apply {
        layoutManager = LinearLayoutManager(context)
        adapter = boardAdapter
        isNestedScrollingEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        if (motionEnabled(context)) {
            // A changed score or (KAMU) mark updates in place instead of cross-fading the row.
            (itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        } else {
            itemAnimator = null
        }
    }

    /** Draws [board]; also called with the current state when the signed-in account (the KAMU mark) changes. */
    private fun renderBoard(board: LeaderboardViewModel.BoardState = leaderboard.board.value) {
        val entries = board.entries
        val boardLoading = board.loading
        val shown = if (board.expanded) entries else entries.take(COLLAPSED_ROWS)
        boardAdapter.submitList(shown.mapIndexed { index, entry ->
            LeaderboardRow(rank = index + 1, entry = entry, mine = entry.userId == signedInUserId)
        })
        boardProgress.visibility = if (boardLoading) View.VISIBLE else View.GONE
        val error = board.error
        boardStatus.text = when {
            boardLoading -> context.getString(R.string.online_board_loading)
            error != null -> context.getString(R.string.online_board_failed, context.getString(error))
            entries.isEmpty() -> context.getString(R.string.online_board_empty)
            else -> context.getString(R.string.online_board_count, entries.size)
        }
        boardStatus.setTextColor(context.getColor(if (error != null && !boardLoading) R.color.red else R.color.muted))
        // An empty board shows a crown waiting for its first owner.
        val emptyBoard = !boardLoading && error == null && entries.isEmpty()
        boardStatus.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (emptyBoard) PixelSpriteDrawable(context, Sprites.CROWN, sizePx = context.dp(20)) else null, null, null, null
        )
        boardStatus.compoundDrawablePadding = context.dp(6)
        refreshButton.isEnabled = !boardLoading
        refreshButton.text = context.getString(if (error != null) R.string.online_retry else R.string.online_refresh)
        expandButton.visibility = if (entries.size > COLLAPSED_ROWS) View.VISIBLE else View.GONE
        expandButton.text = if (board.expanded) {
            context.getString(R.string.online_show_less)
        } else {
            context.getString(R.string.online_show_all, entries.size)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Account
    // ---------------------------------------------------------------------------------------------

    private fun renderAccount(view: AccountView) {
        accountBox.removeAllViews()
        accountButtons.clear()
        profileNameView = null
        ownNameView = null
        ownScoreView = null
        nicknameView = null
        deleteButton = null
        scoreView = null
        actionStatus = null
        retryButton = null
        ownErrorShown = false
        when (view) {
            AccountView.Checking -> accountBox.addView(caption(context.getString(R.string.online_session_checking)))
            AccountView.SignedOut -> {
                if (ownRequested) {
                    ownRequested = false
                    signedInUserId = null
                    ownState = OwnState.Loading
                    renderBoard()
                }
                accountBox.addView(caption(context.getString(R.string.online_signed_out_hint)))
                addSpace(accountBox, context, R.dimen.space_xs)
                val signIn = smallButton(R.string.online_sign_in) { AccountDialogs.showSignIn(activity()) }
                    .apply { setPrimary(context.getColor(R.color.pink)) }
                val signUp = smallButton(R.string.online_sign_up) { AccountDialogs.showSignUp(activity()) }
                accountBox.addView(buttonRow(signIn, signUp))
            }
            AccountView.RefreshFailed -> {
                accountBox.addView(caption(context.getString(R.string.online_refresh_failed)).apply {
                    setTextColor(context.getColor(R.color.orange))
                })
                addSpace(accountBox, context, R.dimen.space_xs)
                accountBox.addView(signOutButton())
                addActionStatus()
            }
            is AccountView.SignedIn -> renderSignedIn(view)
        }
    }

    private fun renderSignedIn(view: AccountView.SignedIn) {
        if (!ownRequested || view.userId != signedInUserId) {
            ownRequested = true
            signedInUserId = view.userId
            ownState = OwnState.Loading
            loadOwnEntry()
            renderBoard()
        }
        addProfile()
        addSpace(accountBox, context, R.dimen.space_small)
        ownNameView = addRow(accountBox, context, context.getString(R.string.online_sent_name), "", 0)
        ownScoreView = addRow(accountBox, context, context.getString(R.string.online_sent_score), "", 1)
        addSpace(accountBox, context, R.dimen.space_small)

        accountBox.addView(makePixelText(context, context.getString(R.string.online_nickname_label), R.dimen.text_label))
        addSpace(accountBox, context, R.dimen.space_xs)
        accountBox.addView(nicknameField().also { nicknameView = it })
        addSpace(accountBox, context, R.dimen.space_xs)
        scoreView = caption(
            context.getString(
                R.string.online_score_to_send,
                formatMoney(fragment.host().gameSnapshots.value?.state?.totalEarned ?: 0L)
            )
        )
        accountBox.addView(scoreView)
        addSpace(accountBox, context, R.dimen.space_small)

        accountBox.addView(accountButton(R.string.online_submit, ::submit).apply {
            setPrimary(context.getColor(R.color.pink))
        })
        addSpace(accountBox, context, R.dimen.space_xs)
        val delete = accountButton(R.string.online_delete, ::confirmDelete).apply {
            setGhost(context.getColor(R.color.red), context.getColor(R.color.red))
        }
        deleteButton = delete
        accountBox.addView(delete)
        addSpace(accountBox, context, R.dimen.space_xs)
        accountBox.addView(signOutButton())
        addActionStatus()
        renderOwn()
    }

    /**
     * PROFIL (Praktek 6 "dashboard"): a greeting for the time of day, then name, email, last sign-in
     * on this device and the Ingat saya choice, all read through [SessionManager].
     */
    private fun addProfile() {
        val profile = SessionManager.profile(context, sentName()) ?: return
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(PixelSpriteView(context).apply { sprite = Sprites.TAB_MAIN }, LinearLayout.LayoutParams(context.dp(28), context.dp(28)).apply {
            marginEnd = context.dimenPx(R.dimen.space_small)
        })
        header.addView(
            makePixelText(context, context.getString(greeting(), profile.name), R.dimen.text_label).apply {
                setTextColor(context.getColor(R.color.pink))
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        accountBox.addView(header)
        addSpace(accountBox, context, R.dimen.space_xs)
        profileNameView = addRow(accountBox, context, context.getString(R.string.online_profile_name), profile.name, 0)
        addRow(accountBox, context, context.getString(R.string.online_profile_email), profile.email.ifEmpty { "—" }, 1)
        val loginTime = profile.loginAtMillis?.let {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, appLocale(context)).format(Date(it))
        } ?: "—"
        addRow(accountBox, context, context.getString(R.string.online_profile_login_time), loginTime, 0)
        addRow(
            accountBox, context, context.getString(R.string.online_profile_remember),
            context.getString(if (profile.remember) R.string.online_yes else R.string.online_no), 1
        )
    }

    /** Selamat pagi / siang / sore / malam by the phone's clock (an option in the course). */
    @StringRes
    private fun greeting(): Int = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 4..10 -> R.string.online_greeting_morning
        in 11..14 -> R.string.online_greeting_noon
        in 15..17 -> R.string.online_greeting_afternoon
        else -> R.string.online_greeting_night
    }

    private fun sentName(): String? = (ownState as? OwnState.Loaded)?.entry?.nickname

    private fun nicknameField(): EditText = EditText(context).apply {
        setSingleLine()
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions = EditorInfo.IME_ACTION_DONE
        filters = arrayOf(InputFilter.LengthFilter(NICKNAME_MAX))
        hint = context.getString(R.string.online_nickname_hint)
        contentDescription = context.getString(R.string.online_nickname_label)
        // A display name is not account data: keep password managers from offering to fill it (API 26+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        setTextSizeRes(R.dimen.text_body)
        stylePixelField()
        minHeight = context.dp(48)
        setText(nicknameDraft ?: (ownState as? OwnState.Loaded)?.entry?.nickname ?: GamePreferences.onlineNickname(context))
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                nicknameDraft = s?.toString()
            }
        })
    }

    private fun loadOwnEntry() {
        val userId = signedInUserId
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val result = runOnline { OnlineLeaderboard.ownEntry() }
            if (userId != signedInUserId) return@launch
            ownState = when (result) {
                is OnlineResult.Success -> OwnState.Loaded(result.value)
                is OnlineResult.Failure -> OwnState.Failed
            }
            // Fill the name field with the sent name unless the player already typed one.
            val sentName = (ownState as? OwnState.Loaded)?.entry?.nickname
            if (sentName != null && nicknameView?.text.isNullOrEmpty()) nicknameView?.setText(sentName)
            renderOwn()
        }
    }

    private fun renderOwn() {
        val state = ownState
        val entry = (state as? OwnState.Loaded)?.entry
        val placeholder = context.getString(
            when (state) {
                OwnState.Loading -> R.string.online_own_loading
                OwnState.Failed -> R.string.online_own_failed
                is OwnState.Loaded -> R.string.online_own_none
            }
        )
        ownNameView?.text = entry?.nickname ?: placeholder
        profileNameView?.let { view -> SessionManager.profile(context, sentName())?.let { view.text = it.name } }
        ownScoreView?.text = entry?.let { formatMoney(it.totalEarned) } ?: placeholder
        deleteButton?.visibility = if (entry != null) View.VISIBLE else View.GONE
        if (state == OwnState.Failed) {
            showAction(context.getString(R.string.online_own_failed), R.color.red) {
                ownState = OwnState.Loading
                renderOwn()
                loadOwnEntry()
            }
            ownErrorShown = true
        } else if (ownErrorShown) {
            // Loading again or loaded after all: the old failure line no longer applies.
            hideAction()
        }
    }

    private fun submit() {
        // The field is the source of truth: a prefilled name never passed through the text watcher.
        val name = (nicknameView?.text?.toString() ?: nicknameDraft).orEmpty().trim()
        if (!NICKNAME_PATTERN.matches(name)) {
            showAction(context.getString(R.string.online_nickname_invalid), R.color.red, null)
            return
        }
        val total = fragment.host().gameSnapshots.value?.state?.totalEarned ?: return
        runAction(retry = ::submit, call = { OnlineLeaderboard.submit(name, total) }) { saved ->
            ownState = OwnState.Loaded(saved)
            nicknameDraft = saved.nickname
            GamePreferences.setOnlineNickname(context, saved.nickname)
            fragment.host().sounds.play(Sfx.UPGRADE)
            renderOwn()
            showAction(context.getString(R.string.online_submit_done, formatMoney(saved.totalEarned)), R.color.green, null)
            leaderboard.refresh()
        }
    }

    private fun confirmDelete() {
        AccountDialogs.confirmDelete(activity()) { delete() }
    }

    private fun delete() {
        runAction(retry = ::delete, call = { OnlineLeaderboard.deleteOwn() }) { deleted ->
            ownState = OwnState.Loaded(null)
            renderOwn()
            showAction(
                context.getString(if (deleted) R.string.online_delete_done else R.string.online_delete_nothing),
                R.color.green,
                null
            )
            leaderboard.refresh()
        }
    }

    private fun signOut() {
        runAction(retry = ::signOut, call = { OnlineAccount.signOut() }) {
            // Full logout (Praktek 6): the session keys go as well.
            SessionManager.clear(context)
            nicknameDraft = null
            Toast.makeText(context, R.string.online_signed_out_done, Toast.LENGTH_SHORT).show()
        }
    }

    /** Runs one account action at a time: buttons are disabled meanwhile, and a failure offers COBA LAGI. */
    private fun <T> runAction(retry: () -> Unit, call: suspend () -> T, onSuccess: (T) -> Unit) {
        if (busy || fragment.view == null) return
        setBusy(true)
        showAction(context.getString(R.string.online_working), R.color.muted, null)
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val result = runOnline { call() }
            setBusy(false)
            when (result) {
                is OnlineResult.Success -> onSuccess(result.value)
                is OnlineResult.Failure -> showAction(context.getString(result.message), R.color.red, retry)
            }
        }
    }

    private fun setBusy(value: Boolean) {
        busy = value
        accountButtons.forEach { it.isEnabled = !value }
        retryButton?.isEnabled = !value
    }

    private fun addActionStatus() {
        addSpace(accountBox, context, R.dimen.space_xs)
        val status = caption("").apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        accountBox.addView(status)
        actionStatus = status
        val retry = smallButton(R.string.online_retry) {}.apply { visibility = View.GONE }
        accountBox.addView(retry)
        retryButton = retry
    }

    private fun hideAction() {
        ownErrorShown = false
        actionStatus?.visibility = View.GONE
        retryButton?.visibility = View.GONE
    }

    private fun showAction(text: String, colorId: Int, retry: (() -> Unit)?) {
        val status = actionStatus ?: return
        ownErrorShown = false
        status.text = text
        status.setTextColor(context.getColor(colorId))
        status.visibility = View.VISIBLE
        retryButton?.apply {
            visibility = if (retry != null) View.VISIBLE else View.GONE
            setOnClickListener {
                animateButtonPress(context, this)
                retry?.invoke()
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Small view helpers
    // ---------------------------------------------------------------------------------------------

    private fun activity(): AppCompatActivity = fragment.requireActivity() as AppCompatActivity

    private fun caption(text: String): TextView = makeText(context, text, R.dimen.text_caption).apply {
        setTextColor(context.getColor(R.color.muted))
    }

    private fun smallButton(@StringRes label: Int, action: () -> Unit): PixelButton =
        makeButton(context, context.getString(label), action).apply {
            setTextSizeRes(R.dimen.text_caption)
            setGhost(context.getColor(R.color.outline), context.getColor(R.color.ink))
        }

    /** A full-width account button that is disabled while another action runs. */
    private fun accountButton(@StringRes label: Int, action: () -> Unit): PixelButton =
        smallButton(label, action).also { accountButtons.add(it) }

    private fun signOutButton(): PixelButton = accountButton(R.string.online_sign_out, ::signOut)

    private fun buttonRow(first: View, second: View): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(first, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(second, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = context.dimenPx(R.dimen.space_small)
        })
    }

    internal companion object {
        private const val COLLAPSED_ROWS = 10
        const val NICKNAME_MAX = 16

        /**
         * Same limits as the database check (3–16 characters), plus a friendly character set. The name
         * on a shared statistics card (ShareStatsActivity) follows the same rule.
         */
        val NICKNAME_PATTERN = Regex("^[\\p{L}\\p{N} _.\\-]{3,16}$")
    }
}
