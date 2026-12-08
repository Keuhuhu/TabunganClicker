package com.example.tabunganpintar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.view.animation.OvershootInterpolator
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Main tab: the piggy bank on a night stage, the tap plate, the campus boost panel, and bonus coins that
 * appear every few seconds (a golden one gives a timed buff, a rare Hujan Koin one opens Kejar Koin).
 */
class GameFragment : Fragment() {
    private lateinit var backdrop: ArcadeBackdropView
    private lateinit var rewardButton: PixelButton
    private lateinit var lifetimeText: TextView
    private lateinit var piggyStage: PiggyStageLayout
    private lateinit var piggyBank: PiggyBankView
    private lateinit var locationButton: PixelButton
    private lateinit var campusStatus: View
    private lateinit var campusTitle: TextView
    private lateinit var campusDetail: TextView
    private lateinit var locationPermissionLauncher: ActivityResultLauncher<Array<String>>
    private var locationPermissionInProgress = false
    private lateinit var comboText: TextView
    private lateinit var comboHint: TextView
    private lateinit var comboMeter: PixelMeterView
    private lateinit var campusIcon: PixelSpriteView
    private var campusButtonStyledOn: Boolean? = null
    private var tapButtonStyledBoosted: Boolean? = null
    private lateinit var coinLayer: FrameLayout
    private lateinit var buffPanel: View
    private lateinit var overtimeChip: BuffChip
    private lateinit var paydayChip: BuffChip
    private val liveCoins = mutableListOf<BonusCoinView>()
    /** Every 4-5 seconds while Main is in front: a new bonus coin. Gameplay, so it runs with motion off too. */
    private val spawnCoin = object : Runnable {
        override fun run() {
            if (!this@GameFragment::coinLayer.isInitialized) return
            if (isResumed) spawnBonusCoin()
            coinLayer.postDelayed(this, Random.nextLong(COIN_MIN_DELAY_MS, COIN_MAX_DELAY_MS + 1))
        }
    }
    /** Refreshes the buff meters a few times a second while a buff runs. */
    private val buffTicker = object : Runnable {
        override fun run() {
            if (!this@GameFragment::buffPanel.isInitialized) return
            if (updateBuffs(host().gameSnapshots.value)) buffPanel.postDelayed(this, BUFF_TICK_MS)
        }
    }
    /** Every few seconds a shine crosses the tap plate, to invite a tap. */
    private val idleGlint = object : Runnable {
        override fun run() {
            if (!this@GameFragment::rewardButton.isInitialized) return
            if (rewardButton.isEnabled && SystemClock.uptimeMillis() - lastTapAt > 2_000L) {
                rewardButton.frame.playGlint(rewardButton.context)
            }
            rewardButton.postDelayed(this, IDLE_GLINT_MS)
        }
    }
    /** While the uptime is below this, the combo label keeps showing the bonus amount. */
    private var bonusLabelUntil = 0L
    private var comboCount = 0
    private var lastTapAt = 0L
    private var lastDripAt = 0L
    private val endCombo = Runnable {
        comboCount = 0
        if (this::comboText.isInitialized) {
            if (motionEnabled(comboText.context)) {
                comboText.animate().alpha(0f).setDuration(220).withEndAction { comboText.visibility = View.INVISIBLE }.start()
                comboHint.animate().alpha(0f).setDuration(220).withEndAction { comboHint.visibility = View.INVISIBLE }.start()
                comboMeter.animate().alpha(0f).setDuration(220).withEndAction { comboMeter.visibility = View.INVISIBLE }.start()
            } else {
                comboText.visibility = View.INVISIBLE
                comboHint.visibility = View.INVISIBLE
                comboMeter.visibility = View.INVISIBLE
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            if (!isAdded) return@registerForActivityResult
            locationPermissionInProgress = false
            when {
                results[Manifest.permission.ACCESS_FINE_LOCATION] == true -> {
                    host().startCampusIncomeBoost()
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.campus_on_toast),
                        Toast.LENGTH_LONG
                    ).show()
                }
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ->
                    Toast.makeText(requireContext(), R.string.campus_need_precise_toast, Toast.LENGTH_LONG).show()
                else -> Toast.makeText(requireContext(), R.string.campus_permission_denied_toast, Toast.LENGTH_LONG).show()
            }
            update(host().gameSnapshots.value)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        backdrop = view.findViewById(R.id.gameBackdrop)
        rewardButton = view.findViewById(R.id.gameRewardText)
        comboText = view.findViewById(R.id.gameCombo)
        comboHint = view.findViewById(R.id.gameComboHint)
        comboMeter = view.findViewById(R.id.gameComboMeter)
        campusIcon = view.findViewById<PixelSpriteView>(R.id.campusIcon).apply { sprite = Sprites.PIN }
        lifetimeText = view.findViewById(R.id.gameLifetime)
        piggyStage = view.findViewById(R.id.piggyStage)
        campusStatus = view.findViewById(R.id.campusStatus)
        campusTitle = view.findViewById(R.id.campusTitle)
        campusDetail = view.findViewById(R.id.campusDetail)
        locationButton = view.findViewById(R.id.campusButton)
        view.findViewById<View>(R.id.campusPanel).background = panelFrame(context)
        view.findViewById<View>(R.id.campusMapButton).apply {
            background = buttonFrame(context, context.getColor(R.color.cyan))
            setOnClickListener {
                animateButtonPress(context, it)
                host().showCampusMap()
            }
        }
        coinLayer = view.findViewById(R.id.bonusCoinLayer)
        buffPanel = view.findViewById(R.id.buffPanel)
        overtimeChip = BuffChip(
            view.findViewById(R.id.buffOvertime),
            context.getColor(R.color.orange),
            Sprites.BOLT,
            IncrementalGame.OVERTIME_MILLIS
        )
        paydayChip = BuffChip(
            view.findViewById(R.id.buffPayday),
            context.getColor(R.color.green),
            Sprites.ARROW_UP,
            IncrementalGame.PAYDAY_MILLIS
        )

        piggyBank = piggyStage.piggy
        piggyBank.setOnClickListener { tapPiggy() }
        piggyStage.pet.setOnClickListener { petCompanion() }
        // Line the stage's horizon up with the coin pile, and put the spotlight glow behind the pig.
        piggyStage.addOnLayoutChangeListener { stage, _, _, _, _, _, _, _, _ ->
            backdrop.horizonY = stage.top + piggyStage.floorLine
            val bodyY = piggyBank.top + piggyBank.bodyCenter().y
            backdrop.setFocus(stage.left + stage.width / 2f, stage.top + bodyY, stage.width * 0.52f)
        }

        // A gold primary key from its style in fragment_home.xml; update() turns it orange during LEMBUR.
        tapButtonStyledBoosted = false
        rewardButton.setOnClickListener {
            if (motionEnabled(context)) popView(rewardButton, 0.94f, 50, 110)
            tapPiggy()
        }
        locationButton.contentDescription = getString(R.string.campus_button_description)
        locationButton.setOnClickListener {
            animateButtonPress(context, it)
            toggleCampusBoost()
        }

        update(host().gameSnapshots.value)
        collectSnapshot(::update)
    }

    private fun tapPiggy() {
        if (!host().gameReady) return
        val state = host().gameState ?: return
        // Campus boost × LEMBUR: the same multiplier MainActivity.tapWork pays with.
        val multiplier = host().tapMultiplier
        // The combo is counted here, independent of the animation setting, because it can pay a bonus.
        val now = SystemClock.uptimeMillis()
        comboCount = if (now - lastTapAt <= IncrementalGame.COMBO_WINDOW_MS) comboCount + 1 else 1
        lastTapAt = now
        val bonus = IncrementalGame.isComboBonus(comboCount)
        val reward = IncrementalGame.clickReward(state, multiplier)
        piggyBank.performHapticFeedback(if (bonus) Haptics.HEAVY else Haptics.TAP)
        // The tap blip climbs in pitch as the combo grows (up to 1.5× at a 40-tap combo).
        host().sounds.play(Sfx.TAP, rate = 1f + comboCount.coerceAtMost(40) / 80f)
        if (bonus) host().sounds.play(Sfx.COMBO)
        animatePiggy()
        piggyBank.react()
        if (comboCount % 10 == 0 && piggyStage.pet.isVisible) piggyStage.pet.jump()
        juiceTap(reward)
        if (comboCount >= 3) showCombo(requireContext())
        if (bonus) celebrateComboBonus(IncrementalGame.comboBonusReward(state, multiplier))
        viewLifecycleOwner.lifecycleScope.launch { host().tapWork(comboBonus = bonus) }
    }

    /** Touching the companion only makes it happy; it pays nothing. */
    private fun petCompanion() {
        val pet = piggyStage.pet
        pet.jump()
        pet.performHapticFeedback(Haptics.TAP)
        host().sounds.play(Sfx.STAR, rate = 1.2f, volume = 0.5f)
        val center = host().fx.centerOf(pet)
        host().fx.sparkle(center.x, center.y, 8, requireContext().getColor(R.color.pink), 0.7f)
    }

    /** Squash onto the coin pile, stretch up, then settle with a small overshoot. */
    private fun animatePiggy() {
        if (!motionEnabled(requireContext())) return
        piggyBank.animate().cancel()
        piggyBank.pivotX = piggyBank.width / 2f
        piggyBank.pivotY = piggyBank.floorY(piggyBank.width, piggyBank.height)
        piggyBank.scaleX = 1f
        piggyBank.scaleY = 1f
        piggyBank.animate().scaleX(1.1f).scaleY(0.86f).setDuration(60).withEndAction {
            piggyBank.animate().scaleX(0.95f).scaleY(1.08f).setDuration(90).withEndAction {
                piggyBank.animate().scaleX(1f).scaleY(1f).setDuration(160)
                    .setInterpolator(OvershootInterpolator(3f)).start()
            }.start()
        }.start()
    }

    /**
     * Tap effects: coins spray out of the slot and bounce on the pile and the reward pops up; both grow with
     * the combo. Every 10th combo tap adds a shockwave, confetti and a shake (bonus taps get a bigger show).
     */
    private fun juiceTap(reward: Long) {
        val context = requireContext()
        if (!motionEnabled(context)) return
        val fx = host().fx

        val slotLocal = piggyBank.slotPoint()
        val slot = fx.pointIn(piggyBank, slotLocal.x, slotLocal.y)
        val floor = fx.pointIn(piggyStage, 0f, piggyStage.floorLine).y
        val heat = (comboCount.coerceAtMost(40)) / 40f
        fx.coinBurst(slot.x, slot.y, 3 + (heat * 6).toInt(), floorY = floor, power = 1f + heat * 0.5f)
        fx.sparkle(slot.x, slot.y, 5, comboColor(context))
        val jitter = (Math.random().toFloat() - 0.5f) * context.dp(60)
        fx.popText(
            slot.x + jitter,
            slot.y - context.dp(16),
            "+${formatCompactMoney(reward)}",
            context.getColor(R.color.gold),
            resources.getDimension(R.dimen.text_title) * (1f + heat * 0.4f)
        )

        if (comboCount % 10 == 0 && !IncrementalGame.isComboBonus(comboCount)) {
            val center = fx.centerOf(piggyBank)
            fx.ring(center.x, center.y, comboColor(context), piggyBank.width * 0.7f)
            fx.confetti(center.x, center.y, 24 + comboCount.coerceAtMost(60))
            fx.shake(3f + heat * 4f, 220)
            piggyBank.performHapticFeedback(Haptics.HEAVY)
        }
    }

    /** Combo color climbs gold → orange → pink → violet → cyan as the streak grows. */
    private fun comboColor(context: android.content.Context): Int = when {
        comboCount >= 50 -> context.getColor(R.color.cyan)
        comboCount >= 30 -> context.getColor(R.color.violet)
        comboCount >= 20 -> context.getColor(R.color.pink)
        comboCount >= 10 -> context.getColor(R.color.orange)
        else -> context.getColor(R.color.gold)
    }

    private fun showCombo(context: android.content.Context) {
        val now = SystemClock.uptimeMillis()
        val showingBonus = now < bonusLabelUntil
        comboText.removeCallbacks(endCombo)
        comboText.animate().cancel()
        comboHint.animate().cancel()
        comboText.alpha = 1f
        comboHint.alpha = 1f
        comboText.visibility = View.VISIBLE
        comboHint.visibility = View.VISIBLE
        comboMeter.animate().cancel()
        comboMeter.alpha = 1f
        comboMeter.visibility = View.VISIBLE
        val interval = IncrementalGame.COMBO_BONUS_INTERVAL
        comboHint.text = getString(R.string.combo_hint, IncrementalGame.COMBO_BONUS_CLICKS, (comboCount / interval + 1) * interval)
        comboMeter.fraction = (comboCount % interval) / interval.toFloat()
        comboMeter.color = comboColor(context)
        if (!showingBonus) {
            comboText.text = getString(R.string.combo_label, comboCount)
            comboText.setTextColor(comboColor(context))
            if (motionEnabled(context)) popView(comboText, if (comboCount % 10 == 0) 1.5f else 1.2f, 50, 120)
        }
        comboText.postDelayed(endCombo, maxOf(COMBO_HOLD_MS, bonusLabelUntil - now))
    }

    /**
     * Combo bonus paid: the label shows the amount for a moment, with or without motion. With motion on,
     * the screen flashes gold, shockwaves and confetti burst from the piggy, and the amount pops up big.
     */
    private fun celebrateComboBonus(bonusReward: Long) {
        val context = requireContext()
        val gold = context.getColor(R.color.gold)
        comboText.removeCallbacks(endCombo)
        comboText.animate().cancel()
        comboText.alpha = 1f
        comboText.visibility = View.VISIBLE
        comboText.text = getString(R.string.combo_bonus_label, formatCompactMoney(bonusReward))
        comboText.setTextColor(gold)
        bonusLabelUntil = SystemClock.uptimeMillis() + BONUS_LABEL_MS
        comboText.postDelayed(endCombo, BONUS_LABEL_MS)
        if (!motionEnabled(context)) return

        popView(comboText, 1.6f, 70, 200)
        val fx = host().fx
        val center = fx.centerOf(piggyBank)
        val floor = fx.pointIn(piggyStage, 0f, piggyStage.floorLine).y
        val big = resources.getDimension(R.dimen.text_balance)
        fx.flash(gold, 0.35f, 400)
        fx.rays(center.x, center.y, gold, life = 1.5f)
        fx.ring(center.x, center.y, gold, fx.width * 0.7f)
        fx.ring(center.x, center.y, android.graphics.Color.WHITE, fx.width * 0.5f, delay = 0.12f)
        fx.confetti(center.x, center.y, 90, 1.2f)
        fx.coinBurst(center.x, center.y, 20, floorY = floor, power = 1.3f)
        fx.shake(7f, 420)
        fx.popText(center.x, center.y - big * 1.6f, getString(R.string.combo_bonus_title), gold, big * 1.1f, life = 1.6f, rise = big)
        fx.popText(
            center.x,
            center.y - big * 0.4f,
            "+${formatCompactMoney(bonusReward)}",
            context.getColor(R.color.bright_text),
            big * 1.3f,
            life = 1.6f,
            rise = big
        )
    }

    /** Once a second while income flows, a few coins drop from the sky onto the pile. */
    private fun dripIncome(ratePerSecond: Long) {
        if (ratePerSecond <= 0L || !isResumed || !motionEnabled(requireContext())) return
        val now = SystemClock.uptimeMillis()
        if (now - lastDripAt < 950L) return
        lastDripAt = now
        val fx = host().fx
        val topLeft = fx.pointIn(piggyStage, 0f, 0f)
        val floor = fx.pointIn(piggyStage, 0f, piggyStage.floorLine).y
        val count = when {
            ratePerSecond >= 1_000_000L -> 3
            ratePerSecond >= 10_000L -> 2
            else -> 1
        }
        fx.coinRain(topLeft.x, topLeft.x + piggyStage.width, topLeft.y, floor, count)
    }

    private fun update(snapshot: GameSnapshot?) {
        if (!isAdded || !this::rewardButton.isInitialized) return
        val current = snapshot ?: return
        val context = requireContext()
        val state = current.state
        val ready = host().gameReady
        val reward = IncrementalGame.clickReward(state, current.tapMultiplier)
        // LEMBUR: the tap plate turns orange while taps pay more.
        val boosted = current.tapBoostUntil != 0L
        if (tapButtonStyledBoosted != boosted) {
            tapButtonStyledBoosted = boosted
            rewardButton.setPrimary(context.getColor(if (boosted) R.color.orange else R.color.gold))
        }

        rewardButton.text = getString(R.string.tap_button, formatCompactMoney(reward))
        rewardButton.contentDescription = getString(R.string.tap_button_description, formatMoney(reward))
        rewardButton.isEnabled = ready
        piggyBank.contentDescription = getString(R.string.piggy_description, formatMoney(reward))
        piggyBank.isEnabled = ready
        piggyStage.setCompanion(state.activePet)
        state.activePet?.let { piggyStage.pet.contentDescription = getString(R.string.companion_description, getString(CatalogText.petName(it))) }
        lifetimeText.text = getString(R.string.lifetime_total, formatCompactMoney(state.totalEarned))
        lifetimeText.contentDescription = getString(R.string.lifetime_total_description, formatMoney(state.totalEarned))
        dripIncome(current.currentIncomePerSecond)
        startBuffTicker()

        val trackingEnabled = GamePreferences.campusBoostEnabled(context)
        locationButton.text = getString(if (trackingEnabled) R.string.campus_button_off else R.string.campus_button_on)
        locationButton.isEnabled = ready && !locationPermissionInProgress
        val (statusTitle, statusDetail) = campusStatusText(context, current.campusLocationStatus)
        campusTitle.text = statusTitle
        campusDetail.text = statusDetail
        campusStatus.contentDescription = campusHintText(context, current.campusLocationStatus)
        val onCampus = current.campusLocationStatus is CampusLocationCheck.OnCampus
        campusTitle.setTextColor(context.getColor(if (onCampus) R.color.green else R.color.ink))
        campusDetail.setTextColor(context.getColor(if (onCampus) R.color.green else R.color.muted))
        campusIcon.dim = if (trackingEnabled) 0f else 0.6f
        // Off: a bright green key that asks to be pressed. On: a quiet key to switch it off again.
        if (campusButtonStyledOn != trackingEnabled) {
            campusButtonStyledOn = trackingEnabled
            if (trackingEnabled) {
                locationButton.setAccent(context.getColor(R.color.green), context.getColor(R.color.green))
            } else {
                locationButton.setPrimary(context.getColor(R.color.green))
            }
        }
    }

    private fun toggleCampusBoost() {
        if (!host().gameReady || locationPermissionInProgress) return
        val context = requireContext()
        if (GamePreferences.campusBoostEnabled(context)) {
            host().stopCampusIncomeBoost()
            Toast.makeText(context, R.string.campus_off_toast, Toast.LENGTH_SHORT).show()
            return
        }
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fineGranted) {
            val started = host().startCampusIncomeBoost()
            if (!started) {
                Toast.makeText(context, R.string.gps_not_ready_toast, Toast.LENGTH_LONG).show()
            }
            return
        }

        locationPermissionInProgress = true
        update(host().gameSnapshots.value)
        locationPermissionLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    override fun onResume() {
        super.onResume()
        if (motionEnabled(requireContext())) {
            rewardButton.removeCallbacks(idleGlint)
            rewardButton.postDelayed(idleGlint, IDLE_GLINT_MS)
        }
        coinLayer.removeCallbacks(spawnCoin)
        coinLayer.postDelayed(spawnCoin, Random.nextLong(COIN_MIN_DELAY_MS, COIN_MAX_DELAY_MS + 1))
    }

    override fun onPause() {
        rewardButton.removeCallbacks(idleGlint)
        coinLayer.removeCallbacks(spawnCoin)
        super.onPause()
    }

    override fun onDestroyView() {
        comboText.removeCallbacks(endCombo)
        rewardButton.removeCallbacks(idleGlint)
        coinLayer.removeCallbacks(spawnCoin)
        buffPanel.removeCallbacks(buffTicker)
        liveCoins.clear()
        super.onDestroyView()
    }

    // ----- Bonus coins -----

    /**
     * Puts one bonus coin at a free random spot above the tap plate, away from the pig's body, the buff
     * chips, a showing combo and the other coins. At most [MAX_COINS] at once; each goes after [COIN_LIFE_MS].
     */
    private fun spawnBonusCoin() {
        val activity = host()
        if (!activity.gameReady) return
        liveCoins.removeAll { it.parent == null }
        if (liveCoins.size >= MAX_COINS) return
        val context = requireContext()
        val now = System.currentTimeMillis()
        val rushAllowed = now - activity.sessionStartedAtMillis >= RUSH_MIN_SESSION_MS &&
            now - activity.lastRushCoinAtMillis >= RUSH_COOLDOWN_MS &&
            liveCoins.none { it.kind == BonusCoinKind.RUSH } &&
            activity.canOpenCoinRush()
        val kind = when {
            rushAllowed && Random.nextInt(RUSH_ODDS) == 0 -> BonusCoinKind.RUSH
            Random.nextInt(GOLDEN_ODDS) == 0 -> BonusCoinKind.GOLDEN
            else -> BonusCoinKind.PLAIN
        }
        val size = context.dp(if (kind == BonusCoinKind.PLAIN) PLAIN_SIZE_DP else SPECIAL_SIZE_DP)
        val spot = freeSpot(size) ?: return
        if (kind == BonusCoinKind.RUSH) activity.lastRushCoinAtMillis = now

        val coin = BonusCoinView(context, kind).apply {
            layoutParams = FrameLayout.LayoutParams(size, size)
            x = spot.left.toFloat()
            y = spot.top.toFloat()
            expiresAtMillis = SystemClock.uptimeMillis() + COIN_LIFE_MS
            setOnClickListener { collectCoin(this) }
        }
        coinLayer.addView(coin)
        liveCoins += coin
        if (motionEnabled(context)) {
            coin.scaleX = 0f
            coin.scaleY = 0f
            coin.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(2.5f)).start()
            if (kind != BonusCoinKind.PLAIN) {
                val center = host().fx.pointIn(coinLayer, spot.exactCenterX(), spot.exactCenterY())
                host().fx.sparkle(center.x, center.y, 8, context.getColor(if (kind == BonusCoinKind.RUSH) R.color.cyan else R.color.gold))
            }
        }
        coin.postDelayed({ removeCoin(coin, collected = false) }, COIN_LIFE_MS)
    }

    /** A random free square of [size] px in the coin layer, or null after a few tries. */
    private fun freeSpot(size: Int): android.graphics.Rect? {
        val context = requireContext()
        val margin = context.dp(8)
        val maxX = coinLayer.width - size - margin
        val maxY = coinLayer.height - size - margin
        if (maxX <= margin || maxY <= margin) return null
        val blocked = mutableListOf<android.graphics.Rect>()
        // The pig's body and head: a tap there is meant for the pig.
        val body = piggyBank.bodyCenter()
        val bodyX = piggyStage.left + piggyBank.left + body.x.toInt()
        val bodyY = piggyStage.top + piggyBank.top + body.y.toInt()
        val reach = (piggyBank.width * 0.36f).toInt()
        blocked += android.graphics.Rect(bodyX - reach, bodyY - reach, bodyX + reach, piggyStage.bottom)
        val pet = piggyStage.pet
        if (pet.isVisible) blocked += android.graphics.Rect(pet.left, pet.top, pet.right, pet.bottom).apply { offset(piggyStage.left, piggyStage.top) }
        if (buffPanel.isVisible) blocked += buffPanel.bounds(margin)
        if (comboText.isVisible) {
            blocked += android.graphics.Rect(comboMeter.left, comboText.top, comboMeter.right, comboMeter.bottom).apply {
                inset(-margin * 2, -margin)
            }
        }
        // A coin added this frame has no size yet: its layout params hold it.
        liveCoins.forEach {
            val left = it.x.toInt()
            val top = it.y.toInt()
            blocked += android.graphics.Rect(left, top, left + it.layoutParams.width, top + it.layoutParams.height)
        }
        repeat(SPOT_TRIES) {
            val left = Random.nextInt(margin, maxX + 1)
            val top = Random.nextInt(margin, maxY + 1)
            val spot = android.graphics.Rect(left, top, left + size, top + size)
            if (blocked.none { android.graphics.Rect.intersects(it, spot) }) return spot
        }
        return null
    }

    private fun View.bounds(outset: Int) = android.graphics.Rect(left - outset, top - outset, right + outset, bottom + outset)

    /** A tapped coin: pays (plain), gives a buff (golden) or opens Kejar Koin (Hujan Koin). */
    private fun collectCoin(coin: BonusCoinView) {
        if (!liveCoins.remove(coin)) return
        val context = requireContext()
        val center = host().fx.centerOf(coin)
        removeCoin(coin, collected = true)
        when (coin.kind) {
            BonusCoinKind.PLAIN -> {
                coinLayer.performHapticFeedback(Haptics.TAP)
                host().sounds.play(Sfx.BUY)
                viewLifecycleOwner.lifecycleScope.launch {
                    val paid = host().collectBonusCoin() ?: return@launch
                    if (!motionEnabled(context)) return@launch
                    val fx = host().fx
                    fx.coinBurst(center.x, center.y, 6, power = 0.8f)
                    fx.sparkle(center.x, center.y, 6, context.getColor(R.color.gold))
                    fx.popText(center.x, center.y - context.dp(10), "+${formatCompactMoney(paid)}", context.getColor(R.color.gold), resources.getDimension(R.dimen.text_title))
                }
            }
            BonusCoinKind.GOLDEN -> {
                coinLayer.performHapticFeedback(Haptics.HEAVY)
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = host().collectGoldenCoin() ?: return@launch
                    celebrateGoldenCoin(result, center)
                }
            }
            BonusCoinKind.RUSH -> {
                coinLayer.performHapticFeedback(Haptics.HEAVY)
                host().sounds.play(Sfx.MILESTONE)
                if (motionEnabled(context)) {
                    val fx = host().fx
                    val cyan = context.getColor(R.color.cyan)
                    fx.ring(center.x, center.y, cyan, fx.width * 0.6f)
                    fx.coinRain(0f, fx.width.toFloat(), 0f, fx.height.toFloat(), 24)
                    fx.popText(center.x, center.y, getString(R.string.bonus_rush_title), cyan, resources.getDimension(R.dimen.text_balance), life = 1.2f)
                }
                host().showCoinRush()
            }
        }
    }

    /** Takes a coin away: popped when collected, faded when it ran out; at once without motion. */
    private fun removeCoin(coin: BonusCoinView, collected: Boolean) {
        // Already on its way out (collected, then its timer ran out): let that animation finish.
        if (coin.parent == null || !coin.isClickable) return
        liveCoins.remove(coin)
        coin.isClickable = false
        if (!motionEnabled(coin.context)) {
            coinLayer.removeView(coin)
            return
        }
        coin.animate().cancel()
        val target = if (collected) 1.5f else 0.4f
        coin.animate().scaleX(target).scaleY(target).alpha(0f).setDuration(if (collected) 160 else 260)
            .withEndAction { (coin.parent as? ViewGroup)?.removeView(coin) }.start()
    }

    /**
     * Golden coin: names the buff in a burst of gold (or in a Toast with motion off or TalkBack on), and
     * lights the buff chip.
     */
    private fun celebrateGoldenCoin(result: GoldenCoinResult, center: android.graphics.PointF) {
        if (!isAdded) return
        val context = requireContext()
        host().sounds.play(Sfx.WIN)
        val title: String
        val detail: String
        val announce: String
        when (result.buff) {
            GoldenBuff.OVERTIME -> {
                val seconds = (IncrementalGame.OVERTIME_MILLIS / 1_000L).toInt()
                title = getString(R.string.buff_overtime_title)
                detail = getString(R.string.buff_overtime_detail, IncrementalGame.OVERTIME_TAP_MULTIPLIER, secondsText(seconds))
                announce = getString(R.string.buff_overtime_announce, IncrementalGame.OVERTIME_TAP_MULTIPLIER, secondsText(seconds))
            }
            GoldenBuff.PAYDAY -> {
                val seconds = (IncrementalGame.PAYDAY_MILLIS / 1_000L).toInt()
                title = getString(R.string.buff_payday_title)
                detail = getString(R.string.buff_payday_detail, IncrementalGame.PAYDAY_PASSIVE_MULTIPLIER, secondsText(seconds))
                announce = getString(R.string.buff_payday_announce, IncrementalGame.PAYDAY_PASSIVE_MULTIPLIER, secondsText(seconds))
            }
            GoldenBuff.WINDFALL -> {
                title = getString(R.string.buff_windfall_title)
                detail = "+${formatCompactMoney(result.paid)}"
                announce = getString(R.string.buff_windfall_announce, formatMoney(result.paid))
            }
        }
        updateBuffs(host().gameSnapshots.value)
        // Without motion a Toast carries the news; with TalkBack on it is shown too, because TalkBack reads Toasts.
        val screenReader = context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
        if (!motionEnabled(context) || screenReader) Toast.makeText(context, announce, Toast.LENGTH_SHORT).show()
        if (!motionEnabled(context)) return
        val fx = host().fx
        val gold = context.getColor(R.color.gold)
        val big = resources.getDimension(R.dimen.text_balance)
        fx.flash(gold, 0.22f, 300)
        fx.rays(center.x, center.y, gold, life = 1.2f)
        fx.ring(center.x, center.y, gold, fx.width * 0.5f)
        fx.confetti(center.x, center.y, 40)
        if (result.buff == GoldenBuff.WINDFALL) fx.coinBurst(center.x, center.y, 16, power = 1.2f)
        fx.shake(4f, 260)
        // Keep the words on screen: centred horizontally, below the HUD.
        val textX = (fx.width / 2f)
        val textY = center.y.coerceIn(big * 2.5f, fx.height * 0.5f)
        fx.popText(textX, textY - big * 0.8f, title, gold, big, life = 1.6f, rise = big)
        fx.popText(textX, textY + big * 0.4f, detail, context.getColor(R.color.bright_text), resources.getDimension(R.dimen.text_title), life = 1.6f, rise = big)
    }

    // ----- Buff chips -----

    /** One buff chip: its pixel frame in the buff's color, an icon, the name, and a meter of the time left. */
    private inner class BuffChip(val root: View, val color: Int, sprite: PixelSprite, val durationMillis: Long) {
        val label: TextView = root.findViewById(R.id.buffLabel)
        val meter: PixelMeterView = root.findViewById(R.id.buffMeter)

        init {
            root.background = panelFrame(root.context, color).apply { corner = 1 }
            root.findViewById<PixelSpriteView>(R.id.buffIcon).sprite = sprite
            label.setTextColor(color)
            meter.color = color
            meter.segments = 10
        }

        /** Shows the chip until [until] (millis), or hides it when 0 or past. */
        fun show(until: Long, now: Long, text: String) {
            val left = until - now
            val active = until != 0L && left > 0L
            if (!active) {
                root.isVisible = false
                return
            }
            label.text = text
            meter.fraction = left.toFloat() / durationMillis
            root.contentDescription = getString(R.string.buff_chip_description, text, secondsText(((left + 999L) / 1_000L).toInt()))
            if (!root.isVisible) {
                root.isVisible = true
                if (motionEnabled(root.context)) popView(root, 1.15f, 80, 180)
            }
        }
    }

    /** Updates both chips; returns true while a buff still runs, so the ticker keeps going. */
    private fun updateBuffs(snapshot: GameSnapshot?): Boolean {
        if (!isAdded || !this::overtimeChip.isInitialized) return false
        val now = System.currentTimeMillis()
        val overtime = snapshot?.tapBoostUntil ?: 0L
        val payday = snapshot?.passiveBoostUntil ?: 0L
        overtimeChip.show(overtime, now, getString(R.string.buff_overtime_chip, IncrementalGame.OVERTIME_TAP_MULTIPLIER))
        paydayChip.show(payday, now, getString(R.string.buff_payday_chip, IncrementalGame.PAYDAY_PASSIVE_MULTIPLIER))
        val running = overtime > now || payday > now
        buffPanel.isVisible = running
        return running
    }

    private fun secondsText(seconds: Int): String = resources.getQuantityString(R.plurals.buff_seconds, seconds, seconds)

    private fun startBuffTicker() {
        buffPanel.removeCallbacks(buffTicker)
        if (updateBuffs(host().gameSnapshots.value)) buffPanel.postDelayed(buffTicker, BUFF_TICK_MS)
    }

    private companion object {
        const val COMBO_HOLD_MS = 1_000L
        const val BONUS_LABEL_MS = 1_500L
        const val IDLE_GLINT_MS = 4_500L
        // Bonus coins: one every 4-5 seconds, at most two at once, each for 4 seconds.
        const val COIN_MIN_DELAY_MS = 4_000L
        const val COIN_MAX_DELAY_MS = 5_000L
        const val COIN_LIFE_MS = 4_000L
        const val MAX_COINS = 2
        const val SPOT_TRIES = 8
        const val PLAIN_SIZE_DP = 44
        const val SPECIAL_SIZE_DP = 60
        /** About one coin in five is golden. */
        const val GOLDEN_ODDS = 5
        /** Hujan Koin: one in twenty, after half a minute in the app, at most every two minutes. */
        const val RUSH_ODDS = 20
        const val RUSH_MIN_SESSION_MS = 30_000L
        const val RUSH_COOLDOWN_MS = 120_000L
        const val BUFF_TICK_MS = 250L
    }
}

/** The campus buff status as a short title and detail, for the narrow campus panel on the Main tab. */
private fun campusStatusText(context: Context, status: CampusLocationCheck): Pair<String, String> = when (status) {
    CampusLocationCheck.Off ->
        context.getString(R.string.campus_title_off) to context.getString(R.string.campus_detail_off)
    CampusLocationCheck.Checking ->
        context.getString(R.string.campus_title_checking) to context.getString(R.string.campus_detail_checking)
    is CampusLocationCheck.OnCampus ->
        context.getString(R.string.campus_title_on) to context.getString(R.string.campus_detail_on, status.campusName)
    is CampusLocationCheck.OutsideCampus ->
        context.getString(R.string.campus_title_outside) to
            context.getString(R.string.campus_detail_outside, formatDistance(context, status.distanceMeters), status.nearestCampus)
    CampusLocationCheck.Inaccurate ->
        context.getString(R.string.campus_title_inaccurate) to context.getString(R.string.campus_detail_inaccurate)
    CampusLocationCheck.NoFix ->
        context.getString(R.string.campus_title_no_fix) to context.getString(R.string.campus_detail_no_fix)
    CampusLocationCheck.GpsDisabled ->
        context.getString(R.string.campus_title_gps_off) to context.getString(R.string.campus_detail_gps_off)
    CampusLocationCheck.PermissionUnavailable ->
        context.getString(R.string.campus_title_permission) to context.getString(R.string.campus_detail_permission)
}

/** The campus buff status as a full sentence: shown on Peta Kampus, and read out for the Main tab's campus panel. */
internal fun campusHintText(context: Context, status: CampusLocationCheck): String = when (status) {
    CampusLocationCheck.Off -> context.getString(R.string.campus_hint_off)
    CampusLocationCheck.Checking -> context.getString(R.string.campus_hint_checking)
    is CampusLocationCheck.OnCampus -> context.getString(R.string.campus_hint_on, status.campusName)
    is CampusLocationCheck.OutsideCampus -> context.getString(
        R.string.campus_hint_outside,
        formatDistance(context, status.distanceMeters),
        status.nearestCampus
    )
    CampusLocationCheck.Inaccurate -> context.getString(R.string.campus_hint_inaccurate)
    CampusLocationCheck.NoFix -> context.getString(R.string.campus_hint_no_fix)
    CampusLocationCheck.GpsDisabled -> context.getString(R.string.campus_hint_gps_off)
    CampusLocationCheck.PermissionUnavailable -> context.getString(R.string.campus_hint_permission)
}

/** "800 m" below 1 km, otherwise "3,2 km" (or "3.2 km"), in the language in use. */
internal fun formatDistance(context: Context, meters: Int): String {
    val locale = androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration)[0]
        ?: java.util.Locale.getDefault()
    if (meters < 1_000) {
        return context.getString(R.string.campus_distance_m, java.text.NumberFormat.getIntegerInstance(locale).format(meters.toLong()))
    }
    val km = java.text.NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(meters / 1_000.0)
    return context.getString(R.string.campus_distance_km, km)
}
