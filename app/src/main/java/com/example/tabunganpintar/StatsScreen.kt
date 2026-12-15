package com.example.tabunganpintar

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.app.ActivityOptionsCompat
import androidx.core.os.ConfigurationCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.tabunganpintar.data.SavedProgress
import com.example.tabunganpintar.online.LeaderboardViewModel
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** A label that fills the rest of its line with a dotted pixel leader, like a high-score table. */
private class LeaderTextView(context: Context) : AppCompatTextView(context) {
    private val dotPaint = Paint().apply {
        isAntiAlias = false
        color = context.getColor(R.color.outline)
    }
    private val unit = context.pixelUnit().toFloat()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val textLayout = layout ?: return
        val lastLine = textLayout.lineCount - 1
        if (lastLine < 0) return
        var x = totalPaddingLeft + textLayout.getLineRight(lastLine) + 3 * unit
        val end = width - totalPaddingRight - unit
        val baseline = (totalPaddingTop + textLayout.getLineBaseline(lastLine)).toFloat()
        while (x + unit <= end) {
            canvas.drawRect(x, baseline - unit, x + unit, baseline, dotPaint)
            x += 3 * unit
        }
    }
}

/**
 * Rekor tab: high-score style tables with full Rupiah values, Rekor Online (Supabase), the saved data
 * read from Room through a Flow, settings (animation, sound, announcements, language), and share.
 */
class StatsFragment : Fragment() {
    private val metricViews = mutableListOf<Pair<TextView, (GameSnapshot) -> String>>()
    /** While the uptime is below this, the numbers are still rolling in and snapshots wait. */
    private var rollingUntil = 0L
    private var savedBalanceView: TextView? = null
    private var savedUnitsView: TextView? = null
    private var savedAtView: TextView? = null
    private var onlineSection: OnlineRecordSection? = null
    /** The REKOR ONLINE board's state; MainActivity owns it, so it outlives this fragment and its views. */
    private val leaderboard: LeaderboardViewModel by activityViewModels()
    private var notificationSwitch: PixelSwitchRow? = null
    private var notificationStatus: TextView? = null
    private var copyTokenButton: PixelButton? = null
    private var notificationToken: TokenState = TokenState.None
    private var topicStatus: TextView? = null
    private var notificationTopic: TopicState = TopicState.None
    private var batteryHint: TextView? = null
    private var achievementsCountView: TextView? = null
    private var batteryButton: PixelButton? = null

    /** Result of ShareStatsActivity (Teori 4 / Praktek 4): how many lines went to the share chooser. */
    private val shareLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK || !isAdded) return@registerForActivityResult
        val lines = result.data?.getIntExtra(ShareStatsActivity.EXTRA_SHARED_LINES, 0) ?: 0
        Toast.makeText(
            requireContext(),
            resources.getQuantityString(R.plurals.share_result_lines, lines, lines),
            Toast.LENGTH_SHORT
        ).show()
    }

    /** Android 13+ notification permission, asked when the player turns announcements on (Teori 11). */
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!isAdded) return@registerForActivityResult
        if (granted) {
            enableNotifications()
        } else {
            GamePreferences.setNotificationsEnabled(requireContext(), false)
            notificationSwitch?.isChecked = false
            Toast.makeText(requireContext(), R.string.settings_notifications_denied, Toast.LENGTH_LONG).show()
            renderNotificationStatus()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_dynamic, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val content = view.findViewById<LinearLayout>(R.id.dynamicContent)
        view.background = PixelPatternDrawable(context)
        val snapshot = host().gameSnapshots.value ?: return
        metricViews.clear()
        addTitle(content, context, getString(R.string.stats_title), getString(R.string.stats_subtitle), Sprites.TAB_STATS)

        addSection(content, context, getString(R.string.stats_section_money), R.color.cyan, Sprites.COIN0, snapshot, listOf(
            stat(R.string.stats_balance) { formatMoney(it.state.balance) },
            stat(R.string.stats_total_earned) { formatMoney(it.state.totalEarned) },
            stat(R.string.stats_total_spent) { formatMoney(it.state.totalSpent) },
            stat(R.string.stats_income_per_second) { formatMoney(it.passiveIncomePerSecond) }
        ))
        addSection(content, context, getString(R.string.stats_section_game), R.color.green, Sprites.STAR, snapshot, listOf(
            stat(R.string.stats_businesses_owned) { it.producerCounts.values.sum().toString() },
            stat(R.string.stats_upgrades_owned) { s ->
                IncrementalGame.upgrades.count { upgrade -> IncrementalGame.isUpgradeOwned(s.state, upgrade.id) }.toString()
            },
            stat(R.string.stats_income_multiplier) { it.incomeMultiplier.toString() + "×" },
            stat(R.string.stats_piggy_taps) { it.state.manualClicks.toString() }
        ))
        addSection(content, context, getString(R.string.stats_section_gacha), R.color.orange, Sprites.TAB_GACHA, snapshot, listOf(
            stat(R.string.stats_gacha_pulls) { it.state.gachaPulls.toString() },
            stat(R.string.stats_gacha_spent) { formatMoney(it.state.gachaSpent) },
            stat(R.string.stats_pets_owned) { "${it.state.pets.count { (_, copies) -> copies > 0 }}/${Pets.all.size}" },
            stat(R.string.stats_humans_open) { s -> "${Pets.all.count { pet -> Pets.isHuman(s.state, pet.id) }}/${Pets.all.size}" }
        ))
        onlineSection = OnlineRecordSection(this, leaderboard).also { it.build(content) }
        addSavedDataSection(content, context)
        addAchievementsSection(content, context)
        addSettings(content, context)

        content.addView(makeButton(context, getString(R.string.stats_share_button)) {
            val current = host().gameSnapshots.value ?: return@makeButton
            // Explicit Intent: it names the Activity to open and carries the statistics as extras.
            val intent = Intent(context, ShareStatsActivity::class.java).apply {
                putExtra(ShareStatsActivity.EXTRA_BALANCE, current.state.balance)
                putExtra(ShareStatsActivity.EXTRA_TOTAL_EARNED, current.state.totalEarned)
                putExtra(ShareStatsActivity.EXTRA_INCOME, current.passiveIncomePerSecond)
                putExtra(ShareStatsActivity.EXTRA_TAPS, current.state.manualClicks)
                putExtra(ShareStatsActivity.EXTRA_SPINS, current.state.gachaPulls)
                putExtra(ShareStatsActivity.EXTRA_PLAYER_NAME, GamePreferences.onlineNickname(context))
            }
            // The second Activity rises in like the back-stack screens (off when motion is off).
            if (motionEnabled(context)) {
                shareLauncher.launch(
                    intent,
                    ActivityOptionsCompat.makeCustomAnimation(context, R.anim.screen_push_enter, R.anim.screen_push_exit)
                )
            } else {
                shareLauncher.launch(intent)
            }
        }.apply { setPrimary(context.getColor(R.color.cyan)) })
        staggerIn(content)
        rollInNumbers(content)
        collectSnapshot(::updateStats)
        observeSavedProgress()
        observeAchievementCount()
        onlineSection?.start()
    }

    /** The player may come back from the app's battery settings: show whether it is unrestricted now. */
    override fun onResume() {
        super.onResume()
        renderNotificationStatus()
    }

    override fun onDestroyView() {
        savedBalanceView = null
        savedUnitsView = null
        savedAtView = null
        onlineSection = null
        notificationSwitch = null
        notificationStatus = null
        copyTokenButton = null
        topicStatus = null
        batteryHint = null
        batteryButton = null
        achievementsCountView = null
        host().music.onSongChange = null
        super.onDestroyView()
    }

    private fun stat(label: Int, value: (GameSnapshot) -> String) = getString(label) to value

    /**
     * DATA TERSIMPAN: what Room actually holds, not the in-memory game state. The rows are filled by
     * collecting [com.example.tabunganpintar.data.GameRepository.observeSavedProgress], a Flow that Room
     * re-emits after every save, so they update by themselves while this screen is open.
     */
    private fun addSavedDataSection(content: LinearLayout, context: Context) {
        addSectionHeader(content, context, getString(R.string.stats_section_saved), R.color.gold, Sprites.LOCK)
        val panel = makePanel(context, sectionFrame(context, R.color.gold))
        val waiting = getString(R.string.stats_saved_waiting)
        savedBalanceView = addRow(panel, context, getString(R.string.stats_saved_balance), waiting, 0)
        savedUnitsView = addRow(panel, context, getString(R.string.stats_saved_units), waiting, 1)
        savedAtView = addRow(panel, context, getString(R.string.stats_saved_at), waiting, 2)
        addSpace(panel, context, R.dimen.space_xs)
        panel.addView(makeText(context, getString(R.string.stats_saved_note), R.dimen.text_caption).apply {
            setTextColor(context.getColor(R.color.muted))
        })
        content.addView(panel)
    }

    private fun observeSavedProgress() {
        val repository = host().repository
        val locale = ConfigurationCompat.getLocales(resources.configuration)[0] ?: java.util.Locale.getDefault()
        val timeFormat = DateFormat.getTimeInstance(DateFormat.MEDIUM, locale)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.observeSavedProgress().collect { saved: SavedProgress? ->
                    if (saved == null) return@collect
                    savedBalanceView?.text = formatMoney(saved.balance)
                    savedUnitsView?.text = saved.producerUnits.toString()
                    savedAtView?.text = timeFormat.format(Date(saved.savedAtMillis))
                    savedAtView?.let { if (motionEnabled(it.context)) popView(it, 1.12f, 60, 140) }
                }
            }
        }
    }

    /**
     * PENCAPAIAN (Praktek 13): how many achievements are unlocked, counted from the same Room Flow as the
     * achievements screen, and the button that opens it on the back stack.
     */
    private fun addAchievementsSection(content: LinearLayout, context: Context) {
        addSectionHeader(content, context, getString(R.string.stats_section_achievements), R.color.orange, Sprites.STAR)
        val panel = makePanel(context, sectionFrame(context, R.color.orange))
        achievementsCountView = addRow(
            panel, context, getString(R.string.stats_achievements_count), getString(R.string.stats_saved_waiting), 0
        )
        addSpace(panel, context, R.dimen.space_xs)
        panel.addView(makeText(context, getString(R.string.stats_achievements_note), R.dimen.text_caption).apply {
            setTextColor(context.getColor(R.color.muted))
        })
        addSpace(panel, context, R.dimen.space_small)
        panel.addView(makeButton(context, getString(R.string.stats_achievements_open)) { host().showAchievements() }.apply {
            setPrimary(context.getColor(R.color.orange))
        })
        content.addView(panel)
    }

    private fun observeAchievementCount() {
        val achievements = host().achievements
        val locale = ConfigurationCompat.getLocales(resources.configuration)[0] ?: java.util.Locale.getDefault()
        val numbers = java.text.NumberFormat.getIntegerInstance(locale)
        val total = numbers.format(Achievements.all.size.toLong())
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                achievements.observeAll().collect { rows ->
                    val unlocked = rows.count { it.unlockedAtMillis != null && Achievements.find(it.id) != null }
                    achievementsCountView?.text = getString(R.string.stats_achievements_value, numbers.format(unlocked.toLong()), total)
                }
            }
        }
    }

    /**
     * PENGATURAN: animation, sound and announcement switches and the theme and language choices, all
     * saved in SharedPreferences.
     */
    private fun addSettings(content: LinearLayout, context: Context) {
        addSectionHeader(content, context, getString(R.string.stats_section_settings), R.color.violet, Sprites.BOLT)
        val settings = makePanel(context, sectionFrame(context, R.color.violet))
        val caption = { text: String ->
            makeText(context, text, R.dimen.text_caption).apply { setTextColor(context.getColor(R.color.muted)) }
        }

        val animationSwitch = PixelSwitchRow(context, getString(R.string.settings_animation)).apply {
            isChecked = GamePreferences.animationsEnabled(context)
            contentDescription = getString(R.string.settings_animation)
            onCheckedChange = { enabled -> GamePreferences.setAnimationsEnabled(context, enabled) }
        }
        settings.addView(animationSwitch)
        settings.addView(caption(getString(R.string.settings_animation_note)))
        addSpace(settings, context, R.dimen.space_medium)

        val soundSwitch = PixelSwitchRow(context, getString(R.string.settings_sound)).apply {
            isChecked = GamePreferences.soundEnabled(context)
            contentDescription = getString(R.string.settings_sound)
            onCheckedChange = { enabled ->
                GamePreferences.setSoundEnabled(context, enabled)
                host().sounds.enabled = enabled
                // Turning sound on answers with a coin, so the player hears that it worked.
                if (enabled) host().sounds.play(Sfx.BUY)
            }
        }
        settings.addView(soundSwitch)
        settings.addView(caption(getString(R.string.settings_sound_note)))
        addSpace(settings, context, R.dimen.space_medium)

        addMusicVolume(settings, context, caption)
        addSpace(settings, context, R.dimen.space_medium)

        addNotificationSettings(settings, context, caption)
        addSpace(settings, context, R.dimen.space_medium)

        addThemeChoice(settings, context, caption)
        addSpace(settings, context, R.dimen.space_medium)

        settings.addView(makePixelText(context, getString(R.string.settings_language), R.dimen.text_label).apply {
            setTextColor(context.getColor(R.color.ink))
        })
        addSpace(settings, context, R.dimen.space_xs)
        // The language actually on screen: on Android 13+ it can also be changed in the system settings.
        val shown = ConfigurationCompat.getLocales(resources.configuration)[0]?.language
        val current = if (shown == GamePreferences.LANGUAGE_ENGLISH) GamePreferences.LANGUAGE_ENGLISH else GamePreferences.LANGUAGE_INDONESIAN
        val languages = layoutInflater.inflate(R.layout.view_language_choice, settings, false) as RadioGroup
        languages.check(if (current == GamePreferences.LANGUAGE_ENGLISH) R.id.rbEnglish else R.id.rbIndonesia)
        // RadioGroup keeps exactly one choice; checkedId says which RadioButton is now on.
        languages.setOnCheckedChangeListener { _, checkedId ->
            val tag = when (checkedId) {
                R.id.rbEnglish -> GamePreferences.LANGUAGE_ENGLISH
                else -> GamePreferences.LANGUAGE_INDONESIAN
            }
            if (tag == current) return@setOnCheckedChangeListener
            GamePreferences.setLanguage(context, tag)
            // AppCompat switches to res/values or res/values-en and recreates the Activity.
            GamePreferences.applyLanguage(context)
        }
        settings.addView(languages)
        addSpace(settings, context, R.dimen.space_xs)
        settings.addView(caption(getString(R.string.settings_language_note)))
        content.addView(settings)
    }

    /** Background music volume in steps of 5%; heard at once, saved in SharedPreferences, 0% is off. */
    private fun addMusicVolume(settings: LinearLayout, context: Context, caption: (String) -> TextView) {
        val label = makeText(context, "", R.dimen.text_body).apply { setTextColor(context.getColor(R.color.ink)) }
        val showVolume = { volume: Int ->
            label.text = if (volume == 0) getString(R.string.settings_music_off) else getString(R.string.settings_music_volume, volume)
        }
        val saved = GamePreferences.musicVolume(context)
        showVolume(saved)
        settings.addView(label)
        val slider = PixelSeekBar(context).apply {
            max = 100 / MUSIC_STEP
            progress = saved / MUSIC_STEP
            contentDescription = getString(R.string.settings_music)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val volume = progress * MUSIC_STEP
                    showVolume(volume)
                    GamePreferences.setMusicVolume(context, volume)
                    host().music.volume = volume
                }

                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) = Unit
            })
        }
        settings.addView(slider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.dimenPx(R.dimen.touch_target)))
        settings.addView(caption(getString(R.string.settings_music_note)))
        addSongChoices(settings, context, caption) {
            // Choosing a song at 0% would play nothing: go back to the default volume.
            if (host().music.volume == 0) {
                val volume = GamePreferences.DEFAULT_MUSIC_VOLUME
                GamePreferences.setMusicVolume(context, volume)
                host().music.volume = volume
                slider.progress = volume / MUSIC_STEP
                showVolume(volume)
            }
        }
    }

    /**
     * PLAYLIST SPESIAL, left out when the build has no playlist songs, and LAGU RAHASIA, hidden until the
     * secret achievement is unlocked. Each has its current song and a button that plays it or goes back to
     * the game's own song; the playlist can also skip.
     */
    private fun addSongChoices(settings: LinearLayout, context: Context, caption: (String) -> TextView, makeAudible: () -> Unit) {
        val music = host().music
        val refreshers = mutableListOf<() -> Unit>()
        fun section(source: MusicSource, title: Int, note: Int, play: Int, visible: () -> Boolean): LinearLayout {
            val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            addSpace(box, context, R.dimen.space_medium)
            box.addView(makePixelText(context, getString(title), R.dimen.text_label).apply { setTextColor(context.getColor(R.color.ink)) })
            val status = caption("").also(box::addView)
            addSpace(box, context, R.dimen.space_small)
            val toggle = makeButton(context, "") {
                val wanted = if (music.source == source) MusicSource.GAME else source
                GamePreferences.setMusicSource(context, wanted)
                music.play(wanted)
                if (wanted == source) makeAudible()
            }.also(box::addView)
            refreshers += {
                val on = music.source == source
                val available = music.isAvailable(source)
                box.visibility = if (visible()) View.VISIBLE else View.GONE
                status.text = when {
                    on -> getString(R.string.settings_song_now, music.songTitle.orEmpty())
                    available -> getString(note)
                    else -> getString(R.string.settings_song_missing)
                }
                toggle.text = getString(if (on) R.string.settings_song_stop else play)
                toggle.visibility = if (available) View.VISIBLE else View.GONE
            }
            settings.addView(box)
            return box
        }
        if (music.isAvailable(MusicSource.PLAYLIST)) {
            val box = section(
                MusicSource.PLAYLIST, R.string.settings_playlist, R.string.settings_playlist_note, R.string.settings_playlist_play
            ) { true }
            val next = makeButton(context, getString(R.string.settings_playlist_next)) { music.next() }
            box.addView(next, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dimenPx(R.dimen.space_small)
            })
            refreshers += { next.visibility = if (music.source == MusicSource.PLAYLIST) View.VISIBLE else View.GONE }
        }
        section(MusicSource.SECRET, R.string.settings_secret, R.string.settings_secret_note, R.string.settings_secret_play) {
            GamePreferences.secretUnlocked(context)
        }
        val refresh = { refreshers.forEach { it() } }
        refresh()
        music.onSongChange = refresh
    }

    /**
     * TEMA (Praktek 7): GELAP, the default night arcade look, TERANG, or SISTEM to follow the phone. The
     * choice goes to SharedPreferences and is applied at once; AppCompat recreates the Activity with
     * colors from res/values-night or res/values and the player lands back on Rekor.
     */
    private fun addThemeChoice(settings: LinearLayout, context: Context, caption: (String) -> TextView) {
        settings.addView(makePixelText(context, getString(R.string.settings_theme), R.dimen.text_label).apply {
            setTextColor(context.getColor(R.color.ink))
        })
        addSpace(settings, context, R.dimen.space_xs)
        val current = GamePreferences.theme(context)
        val themes = layoutInflater.inflate(R.layout.view_theme_choice, settings, false) as RadioGroup
        themes.check(
            when (current) {
                GamePreferences.THEME_LIGHT -> R.id.rbThemeLight
                GamePreferences.THEME_SYSTEM -> R.id.rbThemeSystem
                else -> R.id.rbThemeDark
            }
        )
        themes.setOnCheckedChangeListener { _, checkedId ->
            val theme = when (checkedId) {
                R.id.rbThemeLight -> GamePreferences.THEME_LIGHT
                R.id.rbThemeSystem -> GamePreferences.THEME_SYSTEM
                else -> GamePreferences.THEME_DARK
            }
            // Compared with the saved value: SISTEM can match the colors on screen, so no recreate follows.
            if (theme == GamePreferences.theme(context)) return@setOnCheckedChangeListener
            GamePreferences.setTheme(context, theme)
            GamePreferences.applyTheme(context)
        }
        settings.addView(themes)
        addSpace(settings, context, R.dimen.space_xs)
        settings.addView(caption(getString(R.string.settings_theme_note)))
    }

    /**
     * Announcements through Firebase Cloud Messaging (Teori 11): an opt-in switch, the permission on
     * Android 13+, the device token with a copy button for a test message from the Firebase console, the
     * topic status, and a recommendation to set the app's battery use to Unrestricted.
     */
    private fun addNotificationSettings(settings: LinearLayout, context: Context, caption: (String) -> TextView) {
        val available = GameNotifications.isAvailable(context)
        val switch = PixelSwitchRow(context, getString(R.string.settings_notifications)).apply {
            isChecked = available && GamePreferences.notificationsEnabled(context)
            contentDescription = getString(R.string.settings_notifications)
            isEnabled = available
            alpha = if (available) 1f else 0.5f
            onCheckedChange = { enabled -> if (enabled) turnOnNotifications() else turnOffNotifications() }
        }
        notificationSwitch = switch
        settings.addView(switch)
        settings.addView(caption(getString(
            if (available) R.string.settings_notifications_note else R.string.settings_notifications_unavailable
        )))
        notificationStatus = caption("").also { settings.addView(it) }
        topicStatus = caption("").also { settings.addView(it) }
        copyTokenButton = makeButton(context, getString(R.string.settings_notifications_copy)) { copyToken() }.apply {
            setTextSizeRes(R.dimen.text_caption)
            setGhost(context.getColor(R.color.outline), context.getColor(R.color.gold))
            (layoutParams as LinearLayout.LayoutParams).topMargin = context.dimenPx(R.dimen.space_xs)
        }.also { settings.addView(it) }
        batteryHint = caption("").also { settings.addView(it) }
        batteryButton = makeButton(context, getString(R.string.settings_notifications_battery_open)) { openAppInfo() }.apply {
            setTextSizeRes(R.dimen.text_caption)
            setGhost(context.getColor(R.color.outline), context.getColor(R.color.gold))
            (layoutParams as LinearLayout.LayoutParams).topMargin = context.dimenPx(R.dimen.space_xs)
        }.also { settings.addView(it) }
        // Already on from an earlier visit: show the token again (FCM keeps it; nothing is stored here).
        if (switch.isChecked && !GameNotifications.needsPermission(context)) {
            requestToken()
            notificationTopic = TopicState.Waiting
            GameNotifications.checkTopic(::onTopic)
        }
        renderNotificationStatus()
    }

    private fun turnOnNotifications() {
        val context = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && GameNotifications.needsPermission(context)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            enableNotifications()
        }
    }

    private fun enableNotifications() {
        val context = requireContext()
        GamePreferences.setNotificationsEnabled(context, true)
        notificationToken = TokenState.Waiting
        notificationTopic = TopicState.Waiting
        renderNotificationStatus()
        GameNotifications.enable(context, ::onToken, ::onTopic)
    }

    private fun turnOffNotifications() {
        val context = requireContext()
        GamePreferences.setNotificationsEnabled(context, false)
        GameNotifications.disable(context)
        notificationToken = TokenState.None
        notificationTopic = TopicState.None
        renderNotificationStatus()
    }

    private fun requestToken() {
        notificationToken = TokenState.Waiting
        GameNotifications.fetchToken(::onToken)
    }

    private fun onToken(token: String?) {
        // The answer can come after the player left Rekor.
        if (view == null) return
        notificationToken = if (token != null) TokenState.Ready(token) else TokenState.Failed
        renderNotificationStatus()
    }

    private fun onTopic(subscribed: Boolean) {
        // Like the token, the answer can come after the player left Rekor.
        if (view == null) return
        notificationTopic = if (subscribed) TopicState.Ready else TopicState.Failed
        renderNotificationStatus()
    }

    private fun renderNotificationStatus() {
        val context = context ?: return
        val status = notificationStatus ?: return
        val on = GameNotifications.isAvailable(context) && GamePreferences.notificationsEnabled(context)
        val token = notificationToken
        val (text, color) = when {
            !on -> null to R.color.muted
            GameNotifications.needsPermission(context) -> getString(R.string.settings_notifications_denied) to R.color.red
            token is TokenState.Ready -> getString(R.string.settings_notifications_token, shortToken(token.value)) to R.color.green
            token is TokenState.Failed -> getString(R.string.settings_notifications_token_failed) to R.color.orange
            else -> getString(R.string.settings_notifications_token_waiting) to R.color.muted
        }
        status.text = text.orEmpty()
        status.setTextColor(context.getColor(color))
        status.visibility = if (text == null) View.GONE else View.VISIBLE
        copyTokenButton?.visibility = if (on && token is TokenState.Ready) View.VISIBLE else View.GONE
        topicStatus?.let { view ->
            val (topicText, topicColor) = when {
                !on || GameNotifications.needsPermission(context) || notificationTopic == TopicState.None -> null to R.color.muted
                notificationTopic == TopicState.Ready -> getString(R.string.settings_notifications_topic_ready) to R.color.green
                notificationTopic == TopicState.Failed -> getString(R.string.settings_notifications_topic_failed) to R.color.orange
                else -> getString(R.string.settings_notifications_topic_waiting) to R.color.muted
            }
            view.text = topicText.orEmpty()
            view.setTextColor(context.getColor(topicColor))
            view.visibility = if (topicText == null) View.GONE else View.VISIBLE
        }
        renderBatteryHint(context, on && !GameNotifications.needsPermission(context))
    }

    /**
     * Some phones (seen on itel OS) freeze an app soon after the screen locks, and the announcement then
     * waits until the game is opened. Setting the app's battery use to "Unrestricted" fixed that on the
     * test phone, so the player is shown the steps and a button to the app's info page, where Battery is.
     * Android puts an unrestricted app on its battery-optimisation allowlist, which is what is read here.
     */
    private fun renderBatteryHint(context: Context, show: Boolean) {
        val hint = batteryHint ?: return
        val unrestricted = context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
        hint.text = getString(
            if (unrestricted) R.string.settings_notifications_battery_ok else R.string.settings_notifications_battery_hint
        )
        hint.setTextColor(context.getColor(if (unrestricted) R.color.green else R.color.gold))
        hint.visibility = if (show) View.VISIBLE else View.GONE
        batteryButton?.visibility = if (show && !unrestricted) View.VISIBLE else View.GONE
    }

    /** The system's info page for this app; Battery → Unrestricted is one tap away from there. */
    private fun openAppInfo() {
        val context = context ?: return
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                getString(R.string.settings_notifications_battery_failed, getString(R.string.app_name)),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /** First and last characters of the token: enough to recognise it, short enough for one line. */
    private fun shortToken(token: String): String =
        if (token.length <= 20) token else token.take(12) + "…" + token.takeLast(6)

    /** Copies the whole token for "Send test message" in the Firebase console. */
    private fun copyToken() {
        val context = context ?: return
        val token = (notificationToken as? TokenState.Ready)?.value ?: return
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.settings_notifications_clip_label), token))
        // Android 13+ shows its own confirmation when something is copied.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, R.string.settings_notifications_copied, Toast.LENGTH_LONG).show()
        }
    }

    /** Whether FCM has confirmed the device joined the "pengumuman" topic. */
    private enum class TopicState { None, Waiting, Ready, Failed }

    private sealed interface TokenState {
        data object None : TokenState
        data object Waiting : TokenState
        data object Failed : TokenState
        data class Ready(val value: String) : TokenState
    }

    private fun addSection(
        parent: LinearLayout,
        context: Context,
        title: String,
        colorId: Int,
        sprite: PixelSprite,
        snapshot: GameSnapshot,
        rows: List<Pair<String, (GameSnapshot) -> String>>
    ) {
        addSectionHeader(parent, context, title, colorId, sprite)
        val panel = makePanel(context, sectionFrame(context, colorId))
        rows.forEachIndexed { index, (label, value) ->
            metricViews.add(addRow(panel, context, label, value(snapshot), index) to value)
        }
        parent.addView(panel)
    }

    private fun updateStats(snapshot: GameSnapshot) {
        if (android.os.SystemClock.uptimeMillis() < rollingUntil) return
        metricViews.forEach { (view, value) -> view.text = value(snapshot) }
    }

    /**
     * Arcade counter: when Rekor opens, the digits of every statistic flicker and settle left to right,
     * then the rows follow the game again. Once per screen build; skipped when motion is off.
     */
    private fun rollInNumbers(content: View) {
        if (!motionEnabled(content.context) || metricViews.isEmpty()) return
        val targets = metricViews.map { (view, _) -> view to view.text.toString() }
        rollingUntil = android.os.SystemClock.uptimeMillis() + ROLL_MILLIS + 100L
        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ROLL_MILLIS
            startDelay = 120L
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                targets.forEach { (view, target) -> view.text = rolledDigits(target, fraction) }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    rollingUntil = 0L
                    if (!isAdded) return
                    targets.forEach { (view, target) -> view.text = target }
                    host().gameSnapshots.value?.let(::updateStats)
                }
            })
            // Stops with the view, so a quick tab switch does not keep writing to old rows.
            content.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = Unit
                override fun onViewDetachedFromWindow(v: View) = cancel()
            })
            start()
        }
    }

    private companion object {
        const val ROLL_MILLIS = 650L
        const val MUSIC_STEP = 5
    }
}

/** Section ribbon: a small bright tab in the section color with a sprite and a dark label. */
internal fun addSectionHeader(parent: LinearLayout, context: Context, title: String, colorId: Int, sprite: PixelSprite) {
    val color = context.getColor(colorId)
    val ribbon = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
        background = PixelFrameDrawable(context).apply {
            fillColor = color
            borderColor = PixelPalette.darken(color, 0.55f)
            bevel = 1
            gloss = true
        }
        val unit = context.pixelUnit()
        setPadding(unit * 3, unit * 2, unit * 4, unit * 2)
    }
    ribbon.addView(PixelSpriteView(context).apply { this.sprite = sprite }, LinearLayout.LayoutParams(context.dp(16), context.dp(16)).apply {
        marginEnd = context.dp(6)
    })
    ribbon.addView(makePixelText(context, title, R.dimen.text_label).apply {
        setTextColor(context.getColor(R.color.key_ink))
        pixelShadowColor = PixelPalette.engrave(color, context.getColor(R.color.key_ink))
    })
    parent.addView(ribbon, LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { marginStart = context.dimenPx(R.dimen.space_small) })
}

/** Panel under a ribbon: the section color as its border. */
internal fun sectionFrame(context: Context, colorId: Int) =
    panelFrame(context, PixelPalette.darken(context.getColor(colorId), 0.2f), context.getColor(R.color.panel))

/** The views of one high-score table row, kept together so a RecyclerView holder can bind them again. */
internal class TableRowViews(val root: LinearLayout, val label: TextView, val value: TextView) {
    /** High-score table stripes: every other row a shade lighter. */
    fun setStripe(index: Int) {
        if (index % 2 == 1) {
            root.setBackgroundColor(root.context.getColor(R.color.panel_light))
        } else {
            root.background = null
        }
    }
}

/** One empty table row: label with a dotted leader on the left, gold value on the right. */
internal fun makeTableRow(context: Context): TableRowViews {
    val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        val vertical = context.dimenPx(R.dimen.space_xs) + context.dp(2)
        val side = context.dimenPx(R.dimen.space_xs)
        setPadding(side, vertical, side, vertical)
    }
    // The label column wraps and carries the dotted leader, so the full value on the right is never squeezed.
    val labelText = LeaderTextView(context).apply {
        setTextSizeRes(R.dimen.text_caption)
        setTextColor(context.getColor(R.color.muted))
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
    }
    row.addView(labelText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    val valueText = makeText(context, "", R.dimen.text_body, true).apply {
        setTextColor(context.getColor(R.color.gold))
    }
    row.addView(valueText, LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { marginStart = context.dimenPx(R.dimen.space_xs) })
    return TableRowViews(row, labelText, valueText)
}

/** Adds one filled table row to [parent]. Returns the value view. */
internal fun addRow(parent: LinearLayout, context: Context, label: String, value: String, index: Int): TextView {
    val row = makeTableRow(context)
    row.label.text = label
    row.value.text = value
    row.setStripe(index)
    parent.addView(row.root)
    return row.value
}

/** [target] with the digits after the settled share still flickering (random digits keep the width). */
private fun rolledDigits(target: String, fraction: Float): String {
    val settled = (fraction * target.length).toInt()
    return buildString(target.length) {
        target.forEachIndexed { index, char ->
            append(if (char.isDigit() && index >= settled) ('0' + kotlin.random.Random.nextInt(10)) else char)
        }
    }
}
