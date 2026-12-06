package com.example.tabunganpintar

import android.animation.ValueAnimator
import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Kejar Koin (Praktek 5, studi kasus "Tap the Target"), opened on the back stack by tapping the rare Hujan
 * Koin bonus coin on Main.
 *
 * For 30 seconds one coin sits at a random place (target.x / target.y); tapping it adds to the score and
 * moves it. A CountDownTimer runs the round, JEDA cancels it and keeps the time left, and when it runs out
 * a game over overlay fades in (alpha) and offers MAIN LAGI. Everything is layered in one FrameLayout
 * (fragment_coin_rush.xml).
 *
 * From the course's optional extras: a "+Rp" text for each coin, a coin that moves when it is not tapped
 * in time and shrinks every 5 coins, sounds, the best round kept in SharedPreferences, and a background
 * picked at random from three for each round (still one ImageView).
 *
 * Feel, on top of the course's game (all motion follows [motionEnabled]):
 * - a 3-2-1 countdown before a round starts or resumes; the 30-second timer starts at MULAI!;
 * - a sky layer (RushSkyView), a HUD bar with a time bar that turns orange, then red, with a tick and a
 *   pulse in the last five seconds;
 * - a glowing coin that pops in, with a ring of lights showing when it will jump (RushHaloView);
 * - a coin burst, a sound that rises with each coin caught in a row, a light vibration, and LEVEL n when
 *   the coin shrinks;
 * - panels that spring in, results that count up, and a celebration for a new record.
 *
 * Each coin pays [IncrementalGame.coinRushReward] (ten taps' worth) into the balance at once
 * (MainActivity.collectRushCoin), so leaving mid-round loses nothing. It is not a tap of the piggy bank.
 */
class CoinRushFragment : Fragment() {

    private enum class Phase { READY, COUNTDOWN, PLAYING, PAUSED, OVER }

    private companion object {
        const val ROUND_MILLIS = 30_000L
        const val TICK_MILLIS = 100L
        /** A coin not tapped within this time jumps somewhere else. */
        const val MOVE_AFTER_MILLIS = 1_500L
        const val COIN_SPIN_MILLIS = 120L
        const val START_SIZE_DP = 72
        const val MIN_SIZE_DP = 40
        const val SHRINK_DP = 8
        const val SHRINK_EVERY = 5
        /** Space around the coin sprite inside the target, for the glow and the ring of lights. */
        const val COIN_INSET = 0.17f
        const val COUNTDOWN_FROM = 3
        const val COUNTDOWN_STEP_MILLIS = 600L
        const val GO_MILLIS = 500L
        const val HURRY_SECONDS = 5L
        const val WARN_SECONDS = 10L
        /** Time bar segments: one per two seconds. */
        const val TIME_SEGMENTS = 15
        const val COUNT_UP_MILLIS = 700L
        /** Coins in a row that keep raising the coin sound's pitch. */
        const val STREAK_PITCH_STEPS = 15
        val COIN_FRAMES = listOf(Sprites.COIN0, Sprites.COIN1, Sprites.COIN2, Sprites.COIN3)
        val BACKGROUNDS = intArrayOf(R.drawable.bg_coin_rush, R.drawable.bg_coin_rush_dusk, R.drawable.bg_coin_rush_aurora)
    }

    private var phase = Phase.READY
    private var score = 0
    private var earned = 0L
    private var remainingMillis = ROUND_MILLIS
    private var timer: CountDownTimer? = null
    private var coinFrame = 0
    /** Whether the round that just ended set a new record. */
    private var roundSetRecord = false
    /** Coins caught in a row without one getting away. */
    private var streak = 0
    private var targetSizeDp = START_SIZE_DP
    private var countdownStep = 0
    private var lastHurrySecond = -1L
    private var backgroundIndex = 0
    private var roundsStarted = 0
    private var countAnimator: ValueAnimator? = null

    private var views: Views? = null

    /** The views this screen changes; null while it has no view. */
    private class Views(root: View) {
        val background: ImageView = root.findViewById(R.id.rushBackground)
        val hud: View = root.findViewById(R.id.rushHud)
        val scoreText: TextView = root.findViewById(R.id.tvRushScore)
        val timeText: TextView = root.findViewById(R.id.tvRushTime)
        val pauseButton: PixelButton = root.findViewById(R.id.btnRushPause)
        val timeBar: PixelMeterView = root.findViewById(R.id.rushTimeBar)
        val playArea: ViewGroup = root.findViewById(R.id.rushPlayArea)
        val target: View = root.findViewById(R.id.rushTarget)
        val halo: RushHaloView = root.findViewById(R.id.rushHalo)
        val coin: PixelSpriteView = root.findViewById(R.id.rushCoin)
        val pop: TextView = root.findViewById(R.id.tvRushPop)
        val countdown: TextView = root.findViewById(R.id.tvRushCountdown)
        val startOverlay: View = root.findViewById(R.id.rushStartOverlay)
        val startPanel: LinearLayout = root.findViewById(R.id.rushStartPanel)
        val startTitle: View = root.findViewById(R.id.tvRushStartTitle)
        val startValue: TextView = root.findViewById(R.id.tvRushStartValue)
        val startValueNote: TextView = root.findViewById(R.id.tvRushStartValueNote)
        val rules: TextView = root.findViewById(R.id.tvRushRules)
        val startBest: TextView = root.findViewById(R.id.tvRushStartBest)
        val pauseOverlay: View = root.findViewById(R.id.rushPauseOverlay)
        val pausePanel: View = root.findViewById(R.id.rushPausePanel)
        val pausedTitle: View = root.findViewById(R.id.tvRushPausedTitle)
        val pausedScore: TextView = root.findViewById(R.id.tvRushPausedScore)
        val overOverlay: View = root.findViewById(R.id.rushOverOverlay)
        val overPanel: View = root.findViewById(R.id.rushOverPanel)
        val overTitle: View = root.findViewById(R.id.tvRushOverTitle)
        val overCoins: TextView = root.findViewById(R.id.tvRushOverCoins)
        val overEarned: TextView = root.findViewById(R.id.tvRushOverEarned)
        val newBest: View = root.findViewById(R.id.tvRushNewBest)
        val overBest: TextView = root.findViewById(R.id.tvRushOverBest)
    }

    /** Ketentuan 6 (optional extra): a coin that is not tapped in time moves on its own, with a puff. */
    private val moveUntapped = object : Runnable {
        override fun run() {
            val v = views ?: return
            if (phase != Phase.PLAYING) return
            streak = 0
            if (motionEnabled(v.target.context) && v.target.width > 0) {
                val fx = host().fx
                val center = fx.centerOf(v.target)
                fx.sparkle(center.x, center.y, 5, v.target.context.getColor(R.color.muted), spread = 0.6f)
            }
            placeTarget()
            v.target.postDelayed(this, MOVE_AFTER_MILLIS)
        }
    }

    /** Turns the coin through its four frames while the round runs, when animations are on. */
    private val spinCoin = object : Runnable {
        override fun run() {
            val v = views ?: return
            if (phase != Phase.PLAYING) return
            coinFrame = (coinFrame + 1) % COIN_FRAMES.size
            v.coin.sprite = COIN_FRAMES[coinFrame]
            v.coin.postDelayed(this, COIN_SPIN_MILLIS)
        }
    }

    /** 3, 2, 1, then MULAI!, which starts (or resumes) the round. */
    private val countdownTick = object : Runnable {
        override fun run() {
            val v = views ?: return
            if (phase != Phase.COUNTDOWN) return
            if (countdownStep < COUNTDOWN_FROM) {
                showCountdown(v, numbers.format((COUNTDOWN_FROM - countdownStep).toLong()), go = false)
                countdownStep++
                v.countdown.postDelayed(this, COUNTDOWN_STEP_MILLIS)
            } else {
                showCountdown(v, getString(R.string.rush_go), go = true)
                v.countdown.postDelayed(hideCountdown, GO_MILLIS)
                play()
            }
        }
    }

    private val hideCountdown = Runnable {
        val text = views?.countdown ?: return@Runnable
        if (motionEnabled(text.context)) {
            text.animate().alpha(0f).scaleX(1.4f).scaleY(1.4f).setDuration(180)
                .withEndAction { text.visibility = View.GONE }.start()
        } else {
            text.visibility = View.GONE
        }
    }

    /** REKOR BARU! stamps in once the results have counted up. */
    private val stampRecord = Runnable {
        val v = views ?: return@Runnable
        val context = v.newBest.context
        v.newBest.alpha = 1f
        if (!motionEnabled(context)) return@Runnable
        v.newBest.scaleX = 2f
        v.newBest.scaleY = 2f
        v.newBest.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(2.5f)).start()
        val fx = host().fx
        val center = fx.centerOf(v.newBest)
        fx.rays(center.x, center.y, context.getColor(R.color.gold), life = 1.6f)
        fx.confetti(center.x, center.y, 36)
        fx.coinRain(0f, fx.width.toFloat(), 0f, fx.height.toFloat(), 18)
    }

    /** Hides the "+Rp" text when animations are off (it then just shows for a moment). */
    private val hidePop = Runnable { views?.pop?.visibility = View.INVISIBLE }

    private val numbers: NumberFormat by lazy {
        NumberFormat.getIntegerInstance(
            androidx.core.os.ConfigurationCompat.getLocales(resources.configuration)[0] ?: java.util.Locale.getDefault()
        )
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_coin_rush, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val v = Views(view)
        views = v
        phase = Phase.READY

        v.coin.sprite = Sprites.COIN0
        setTargetSize(START_SIZE_DP)
        listOf(R.id.rushStartPanel, R.id.rushPausePanel, R.id.rushOverPanel).forEach {
            view.findViewById<View>(it).background = panelFrame(context, context.getColor(R.color.orange))
        }
        v.hud.background = PixelFrameDrawable(context).apply {
            fillColor = context.getColor(R.color.rush_hud)
            borderColor = context.getColor(R.color.outline)
            bevel = 1
            corner = 2
        }
        v.scoreText.setCompoundDrawablesRelativeWithIntrinsicBounds(
            PixelSpriteDrawable(context, Sprites.COIN_SMALL, sizePx = context.dp(20)), null, null, null
        )
        v.scoreText.compoundDrawablePadding = context.dp(6)
        v.timeBar.segments = TIME_SEGMENTS
        // A spinning gold coin above the start panel's title; decoration only.
        v.startPanel.addView(BonusCoinView(context, BonusCoinKind.GOLDEN).apply {
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, 0, LinearLayout.LayoutParams(context.dp(64), context.dp(64)))

        listOf(v.startTitle, v.pausedTitle, v.overTitle).forEach { ViewCompat.setAccessibilityHeading(it, true) }
        // Screen readers announce an overlay's title when it appears (a pane), without moving their focus.
        ViewCompat.setAccessibilityPaneTitle(v.startOverlay, getString(R.string.rush_title))
        ViewCompat.setAccessibilityPaneTitle(v.pauseOverlay, getString(R.string.rush_paused_title))
        ViewCompat.setAccessibilityPaneTitle(v.overOverlay, getString(R.string.rush_over_title))

        // Key looks come from styles.xml (RushPanelButton.Primary / .Ghost) in fragment_coin_rush.xml.
        v.pauseButton.setOnClickListener {
            animateButtonPress(context, it)
            pause()
        }
        v.target.setOnClickListener { onTargetTapped() }

        onKey(view, R.id.btnRushStart) { startGame() }
        onKey(view, R.id.btnRushResume) { resume() }
        onKey(view, R.id.btnRushAgain) { startGame() }
        onKey(view, R.id.btnRushRestart) { startGame() }
        listOf(R.id.btnRushStartExit, R.id.btnRushPauseExit, R.id.btnRushOverExit).forEach { id ->
            onKey(view, id) { parentFragmentManager.popBackStack() }
        }

        renderHud()
        renderStart()
        showOverlay(v.startOverlay, v.startPanel)
        // The coin's worth follows the tap upgrades and the campus boost, so the rules follow the game.
        collectSnapshot { if (phase == Phase.READY) renderStart() }
    }

    /** Leaving the app (or the screen being covered) pauses a running round, as the course's practice does. */
    override fun onPause() {
        super.onPause()
        if (phase == Phase.PLAYING || phase == Phase.COUNTDOWN) pause()
    }

    override fun onDestroyView() {
        stopRound()
        countAnimator?.cancel()
        countAnimator = null
        views = null
        super.onDestroyView()
    }

    private fun onKey(root: View, id: Int, action: () -> Unit) {
        root.findViewById<PixelButton>(id).setOnClickListener {
            animateButtonPress(it.context, it)
            action()
        }
    }

    /** Like the course's mulaiPermainan(): reset everything and hide the overlays; the countdown then starts the round. */
    private fun startGame() {
        val v = views ?: return
        stopRound()
        countAnimator?.cancel()
        score = 0
        earned = 0L
        streak = 0
        remainingMillis = ROUND_MILLIS
        lastHurrySecond = -1L
        pickBackground(v)
        roundsStarted++
        setTargetSize(START_SIZE_DP)
        listOf(v.startOverlay, v.pauseOverlay, v.overOverlay).forEach {
            it.animate().cancel()
            it.visibility = View.GONE
        }
        v.pauseButton.isEnabled = true
        v.target.visibility = View.INVISIBLE
        beginCountdown()
    }

    /** Optional extra of the course: another background for each round, still in the one ImageView. */
    private fun pickBackground(v: Views) {
        var next = Random.nextInt(BACKGROUNDS.size)
        if (roundsStarted > 0 && next == backgroundIndex) next = (next + 1) % BACKGROUNDS.size
        backgroundIndex = next
        v.background.setImageResource(BACKGROUNDS[next])
        if (motionEnabled(v.background.context)) {
            v.background.alpha = 0f
            v.background.animate().alpha(1f).setDuration(350).start()
        }
    }

    private fun beginCountdown() {
        val v = views ?: return
        phase = Phase.COUNTDOWN
        countdownStep = 0
        renderHud()
        v.countdown.removeCallbacks(countdownTick)
        v.countdown.post(countdownTick)
    }

    private fun showCountdown(v: Views, text: String, go: Boolean) {
        val label = v.countdown
        val context = label.context
        label.removeCallbacks(hideCountdown)
        label.animate().cancel()
        label.text = text
        label.setTextColor(context.getColor(if (go) R.color.green else R.color.gold))
        label.visibility = View.VISIBLE
        label.alpha = 1f
        label.scaleX = 1f
        label.scaleY = 1f
        host().sounds.play(if (go) Sfx.COMBO else Sfx.REEL_STOP)
        if (!motionEnabled(context)) return
        label.alpha = 0f
        label.scaleX = 1.8f
        label.scaleY = 1.8f
        label.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220)
            .setInterpolator(OvershootInterpolator(2f)).start()
        if (go) {
            val fx = host().fx
            val center = fx.centerOf(label)
            fx.ring(center.x, center.y, context.getColor(R.color.green), fx.width * 0.45f)
        }
    }

    /** MULAI!: the coin appears and the 30-second CountDownTimer runs (from the time left after a pause). */
    private fun play() {
        val v = views ?: return
        phase = Phase.PLAYING
        renderHud()
        v.target.visibility = View.VISIBLE
        // The play area may not be measured yet the first time: place the coin once it is.
        v.playArea.post { if (phase == Phase.PLAYING) placeTarget() }
        startTimer(remainingMillis)
        v.target.postDelayed(moveUntapped, MOVE_AFTER_MILLIS)
        if (motionEnabled(v.target.context)) v.coin.postDelayed(spinCoin, COIN_SPIN_MILLIS)
    }

    private fun startTimer(millis: Long) {
        timer?.cancel()
        timer = object : CountDownTimer(millis, TICK_MILLIS) {
            override fun onTick(millisUntilFinished: Long) {
                remainingMillis = millisUntilFinished
                renderHud()
            }

            override fun onFinish() {
                remainingMillis = 0L
                renderHud()
                gameOver()
            }
        }.start()
    }

    /** Cancels the timer, the countdown and the coin's own movement; [remainingMillis] keeps the time left. */
    private fun stopRound() {
        timer?.cancel()
        timer = null
        views?.let {
            it.target.removeCallbacks(moveUntapped)
            it.coin.removeCallbacks(spinCoin)
            it.countdown.removeCallbacks(countdownTick)
            it.countdown.removeCallbacks(hideCountdown)
            it.countdown.animate().cancel()
            it.countdown.visibility = View.GONE
            it.newBest.removeCallbacks(stampRecord)
            it.pop.animate().cancel()
            it.pop.removeCallbacks(hidePop)
            it.pop.visibility = View.INVISIBLE
            it.target.animate().cancel()
            it.target.scaleX = 1f
            it.target.scaleY = 1f
            it.halo.freeze()
        }
    }

    /** Ketentuan 7: the timer stops and the coin cannot be tapped until LANJUTKAN (also during the countdown). */
    private fun pause() {
        val v = views ?: return
        if (phase != Phase.PLAYING && phase != Phase.COUNTDOWN) return
        phase = Phase.PAUSED
        stopRound()
        v.target.visibility = View.INVISIBLE
        v.pausedScore.text = getString(R.string.rush_paused_score, numbers.format(score.toLong()))
        renderHud()
        showOverlay(v.pauseOverlay, v.pausePanel)
    }

    /** LANJUTKAN: a short countdown, then the round goes on with the same time left. */
    private fun resume() {
        val v = views ?: return
        if (phase != Phase.PAUSED) return
        v.pauseOverlay.animate().cancel()
        v.pauseOverlay.visibility = View.GONE
        beginCountdown()
    }

    /** Ketentuan 5 and 6: the score goes up and the coin moves. The coin's money is paid by MainActivity. */
    private fun onTargetTapped() {
        val v = views ?: return
        if (phase != Phase.PLAYING) return
        val context = v.target.context
        val popX = v.target.x + v.target.width / 2f
        val popY = v.target.y
        score++
        streak++
        renderHud()
        host().sounds.play(Sfx.BUY, rate = 1f + 0.04f * min(streak, STREAK_PITCH_STEPS))
        v.target.performHapticFeedback(Haptics.TAP)
        if (motionEnabled(context)) {
            val fx = host().fx
            val center = fx.centerOf(v.target)
            fx.coinBurst(center.x, center.y, 5, power = 0.7f)
            fx.sparkle(center.x, center.y, 6, context.getColor(R.color.gold))
            popView(v.scoreText, 1.18f, 60, 120)
        }
        if (score % SHRINK_EVERY == 0) levelUp(v)
        placeTarget()
        v.target.removeCallbacks(moveUntapped)
        v.target.postDelayed(moveUntapped, MOVE_AFTER_MILLIS)

        // In the Activity's scope, so the coin is still paid and saved if the player leaves right away.
        val activity = host()
        activity.lifecycleScope.launch {
            val reward = activity.collectRushCoin() ?: return@launch
            earned += reward
            val current = views ?: return@launch
            showPop(current, popX, popY, reward)
            if (phase == Phase.OVER) renderOver()
        }
    }

    /** Every 5 coins (optional extra): the coin gets smaller, and LEVEL n is announced. */
    private fun levelUp(v: Views) {
        val size = (START_SIZE_DP - (score / SHRINK_EVERY) * SHRINK_DP).coerceAtLeast(MIN_SIZE_DP)
        if (size == targetSizeDp) return
        setTargetSize(size)
        val context = v.playArea.context
        host().sounds.play(Sfx.COMBO, rate = 1.2f)
        if (!motionEnabled(context)) return
        val level = (START_SIZE_DP - size) / SHRINK_DP + 1
        val orange = context.getColor(R.color.orange)
        val fx = host().fx
        val at = fx.pointIn(v.playArea, v.playArea.width / 2f, v.playArea.height * 0.18f)
        fx.popText(at.x, at.y, getString(R.string.rush_level_up, level), orange, resources.getDimension(R.dimen.text_balance), life = 1f)
        fx.ring(at.x, at.y, orange, fx.width * 0.35f)
    }

    /** Ketentuan 4: a random place inside the play area, not too close to where the coin was; it pops in. */
    private fun placeTarget() {
        val v = views ?: return
        val size = v.target.layoutParams.width
        val maxX = (v.playArea.width - size).coerceAtLeast(1)
        val maxY = (v.playArea.height - size).coerceAtLeast(1)
        var x = 0
        var y = 0
        for (attempt in 0 until 6) {
            x = Random.nextInt(maxX)
            y = Random.nextInt(maxY)
            if (abs(x - v.target.x) > size || abs(y - v.target.y) > size) break
        }
        v.target.x = x.toFloat()
        v.target.y = y.toFloat()
        v.halo.restart(MOVE_AFTER_MILLIS)
        if (motionEnabled(v.target.context)) {
            v.target.animate().cancel()
            v.target.scaleX = 0.2f
            v.target.scaleY = 0.2f
            v.target.animate().scaleX(1f).scaleY(1f).setDuration(200).setInterpolator(OvershootInterpolator(2.5f)).start()
        }
    }

    private fun setTargetSize(dp: Int) {
        val v = views ?: return
        targetSizeDp = dp
        val px = v.target.context.dp(dp)
        v.target.layoutParams = v.target.layoutParams.apply {
            width = px
            height = px
        }
        val inset = (px * COIN_INSET).toInt()
        v.coin.setPadding(inset, inset, inset, inset)
    }

    /** The course's optional "+10" text, here the Rupiah the coin paid; it springs up, rises, and fades. */
    private fun showPop(v: Views, x: Float, y: Float, reward: Long) {
        val pop = v.pop
        pop.animate().cancel()
        pop.removeCallbacks(hidePop)
        pop.translationY = 0f
        pop.text = getString(R.string.rush_reward_pop, formatCompactMoney(reward))
        pop.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        pop.x = (x - pop.measuredWidth / 2f).coerceIn(0f, (v.playArea.width - pop.measuredWidth).toFloat().coerceAtLeast(0f))
        pop.y = (y - pop.measuredHeight).coerceAtLeast(0f)
        pop.alpha = 1f
        pop.scaleX = 1f
        pop.scaleY = 1f
        pop.visibility = View.VISIBLE
        if (motionEnabled(pop.context)) {
            val rise = pop.measuredHeight.toFloat()
            pop.scaleX = 0.6f
            pop.scaleY = 0.6f
            pop.animate().scaleX(1f).scaleY(1f).translationYBy(-rise).setDuration(240)
                .setInterpolator(OvershootInterpolator(2f))
                .withEndAction {
                    pop.animate().alpha(0f).translationYBy(-rise * 0.5f).setDuration(320).setInterpolator(DecelerateInterpolator())
                        .withEndAction { pop.visibility = View.INVISIBLE; pop.translationY = 0f }.start()
                }.start()
        } else {
            pop.postDelayed(hidePop, 650)
        }
    }

    /** Ketentuan 8: the round is over; the record is kept in SharedPreferences. */
    private fun gameOver() {
        val v = views ?: return
        if (phase == Phase.OVER) return
        phase = Phase.OVER
        stopRound()
        v.target.visibility = View.INVISIBLE
        v.pauseButton.isEnabled = false
        val context = requireContext()
        val best = GamePreferences.coinRushBest(context)
        roundSetRecord = score > best
        if (roundSetRecord) GamePreferences.setCoinRushBest(context, score)
        renderOver(countUp = true)
        host().sounds.play(
            when {
                roundSetRecord -> Sfx.WIN
                score > 0 -> Sfx.UPGRADE
                else -> Sfx.LOSE
            }
        )
        v.playArea.performHapticFeedback(if (roundSetRecord) Haptics.HEAVY else Haptics.CONFIRM)
        host().fx.flash(context.getColor(R.color.gold), 0.18f, 260)
        showOverlay(v.overOverlay, v.overPanel)
        if (roundSetRecord) {
            if (motionEnabled(context)) v.newBest.alpha = 0f
            v.newBest.postDelayed(stampRecord, if (motionEnabled(context)) COUNT_UP_MILLIS else 0L)
        }
    }

    /** The results; with [countUp] (and motion on) the coins and the Rupiah count up from zero. */
    private fun renderOver(countUp: Boolean = false) {
        val v = views ?: return
        countAnimator?.cancel()
        countAnimator = null
        v.newBest.visibility = if (roundSetRecord) View.VISIBLE else View.GONE
        v.overBest.text = getString(R.string.rush_best, numbers.format(GamePreferences.coinRushBest(requireContext()).toLong()))
        fun show(coins: Long, money: Long) {
            v.overCoins.text = getString(R.string.rush_over_coins, numbers.format(coins))
            v.overEarned.text = getString(R.string.rush_over_earned, formatMoney(money))
        }
        val finalCoins = score.toLong()
        val finalEarned = earned
        if (!countUp || !motionEnabled(v.overCoins.context) || finalCoins == 0L) {
            show(finalCoins, finalEarned)
            return
        }
        show(0L, 0L)
        countAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = COUNT_UP_MILLIS
            startDelay = 150L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                show((finalCoins * t).roundToLong(), (finalEarned * t).roundToLong())
            }
            start()
        }
    }

    /** Shows an overlay with the course's alpha fade, and its panel springs in; both at once without motion. */
    private fun showOverlay(overlay: View, panel: View) {
        overlay.animate().cancel()
        panel.animate().cancel()
        overlay.visibility = View.VISIBLE
        if (motionEnabled(overlay.context)) {
            overlay.alpha = 0f
            overlay.animate().alpha(1f).setDuration(220).start()
            panel.scaleX = 0.85f
            panel.scaleY = 0.85f
            panel.translationY = overlay.context.dp(24).toFloat()
            panel.animate().scaleX(1f).scaleY(1f).translationY(0f).setDuration(320)
                .setInterpolator(OvershootInterpolator(1.6f)).start()
        } else {
            overlay.alpha = 1f
            panel.scaleX = 1f
            panel.scaleY = 1f
            panel.translationY = 0f
        }
    }

    /** Score, time and time bar. In the last five seconds the time turns red, pulses and ticks each second. */
    private fun renderHud() {
        val v = views ?: return
        val context = v.timeText.context
        v.scoreText.text = getString(R.string.rush_score, numbers.format(score.toLong()))
        val seconds = (remainingMillis + 999L) / 1_000L
        v.timeText.text = getString(R.string.rush_time, numbers.format(seconds))
        val hurry = seconds <= HURRY_SECONDS && phase == Phase.PLAYING
        v.timeText.setTextColor(context.getColor(if (hurry) R.color.red else R.color.ink))
        v.timeBar.fraction = remainingMillis.toFloat() / ROUND_MILLIS
        v.timeBar.color = context.getColor(
            when {
                seconds <= HURRY_SECONDS -> R.color.red
                seconds <= WARN_SECONDS -> R.color.orange
                else -> R.color.gold
            }
        )
        if (hurry && seconds > 0L && seconds != lastHurrySecond) {
            lastHurrySecond = seconds
            host().sounds.play(Sfx.REEL_STOP, rate = 1.5f, volume = 0.6f)
            if (motionEnabled(context)) popView(v.timeText, 1.3f, 80, 160)
        }
    }

    private fun renderStart() {
        val v = views ?: return
        val snapshot = host().gameSnapshots.value
        val coinWorth = snapshot?.let { IncrementalGame.coinRushReward(it.state, it.incomeMultiplier) }
            ?: IncrementalGame.coinRushReward(IncrementalGameState())
        v.rules.text = getString(R.string.rush_rules, numbers.format(ROUND_MILLIS / 1_000L))
        v.startValue.text = getString(R.string.rush_coin_value, formatMoney(coinWorth))
        v.startValueNote.text = getString(R.string.rush_coin_value_note, IncrementalGame.COIN_RUSH_CLICKS)
        v.startBest.text = getString(R.string.rush_best, numbers.format(GamePreferences.coinRushBest(requireContext()).toLong()))
    }
}
