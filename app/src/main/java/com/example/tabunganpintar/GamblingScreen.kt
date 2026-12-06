package com.example.tabunganpintar

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Judi tab: an arcade cabinet with a three-reel slot machine and a result readout, above two fixed bet
 * buttons (Rp500rb, Rp5jt) and, once Akses Meja VIP is owned, a slider that bets a percentage of the balance.
 *
 * The bet is settled by MainActivity.placeBet as soon as it is placed; the reels only replay that result.
 * While they spin the money HUD is held so it does not reveal the result early.
 */
class GamblingFragment : Fragment() {
    private lateinit var content: LinearLayout
    private var cabinet: LinearLayout? = null
    private var machine: SlotMachineView? = null
    private var resultTitle: TextView? = null
    private var resultAmount: TextView? = null
    private var resultDetail: TextView? = null
    private var campusLine: TextView? = null
    private var spinning = false
    private var amountAnimator: ValueAnimator? = null
    private val betButtons = mutableListOf<Pair<PixelButton, Long>>()
    private var vipBuilt = false
    private var vipPercent = DEFAULT_VIP_PERCENT
    private var vipSlider: PixelSliderView? = null
    private var vipPercentLabel: TextView? = null
    private var vipAmountLabel: TextView? = null
    private var vipButton: PixelButton? = null
    private val vipChips = mutableListOf<Pair<PixelButton, Int>>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_dynamic, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        content = view.findViewById(R.id.dynamicContent)
        view.background = PixelPatternDrawable(requireContext())
        vipPercent = savedInstanceState?.getInt(KEY_VIP_PERCENT, DEFAULT_VIP_PERCENT) ?: DEFAULT_VIP_PERCENT
        build()
        updateBetAvailability(host().gameSnapshots.value)
        collectSnapshot(::updateBetAvailability)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_VIP_PERCENT, vipPercent)
    }

    override fun onDestroyView() {
        // Leaving mid-spin must not leave the money HUD frozen.
        if (spinning) host().releaseHud()
        spinning = false
        amountAnimator?.cancel()
        cabinet = null
        machine = null
        resultTitle = null
        resultAmount = null
        resultDetail = null
        campusLine = null
        betButtons.clear()
        clearVipViews()
        super.onDestroyView()
    }

    private fun build() {
        val context = requireContext()
        val game = host()
        val state = game.gameState ?: return
        content.removeAllViews()
        betButtons.clear()
        clearVipViews()
        addTitle(content, context, getString(R.string.gambling_title), getString(R.string.gambling_subtitle), Sprites.TAB_JUDI)

        // Cabinet: gold-framed maroon panel holding the slot machine, the payout key and a result display.
        // Like the machine it keeps fixed art colors in both themes; the display inside follows the theme.
        val cabinet = makePanel(
            context,
            panelFrame(context, PixelPalette.ART_GOLD, PixelPalette.ART_CABINET)
        ).apply { gravity = Gravity.CENTER_HORIZONTAL }
        val machine = SlotMachineView(context)
        cabinet.addView(machine, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.dp(206)))
        addSpace(cabinet, context, R.dimen.space_small)
        cabinet.addView(makeText(context, getString(R.string.gambling_paytable), R.dimen.text_caption, true).apply {
            setTextColor(PixelPalette.ART_GOLD)
            gravity = Gravity.CENTER
        })
        addSpace(cabinet, context, R.dimen.space_small)
        val display = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = insetFrame(context, context.getColor(R.color.gold_dark))
            val padding = context.dimenPx(R.dimen.space_medium)
            setPadding(padding, padding, padding, padding)
        }
        val title = makePixelText(context, getString(R.string.gambling_ready), R.dimen.text_heading).apply {
            setTextColor(context.getColor(R.color.ink))
            gravity = Gravity.CENTER
        }
        val amount = makePixelText(context, "---", R.dimen.text_balance).apply {
            setTextColor(context.getColor(R.color.disabled_text))
            gravity = Gravity.CENTER
        }
        val detail = makeText(context, getString(R.string.gambling_no_spin), R.dimen.text_caption).apply {
            setTextColor(context.getColor(R.color.muted))
            gravity = Gravity.CENTER
        }
        display.addView(title)
        addSpace(display, context, R.dimen.space_xs)
        display.addView(amount)
        display.addView(detail)
        cabinet.addView(display, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        content.addView(cabinet)
        this.cabinet = cabinet
        this.machine = machine
        resultTitle = title
        resultAmount = amount
        resultDetail = detail

        content.addView(makeText(context, getString(R.string.gambling_opening_rule), R.dimen.text_caption).apply {
            setTextColor(context.getColor(R.color.muted))
        })
        campusLine = makeText(context, getString(R.string.gambling_campus_line), R.dimen.text_caption, true).apply {
            setTextColor(context.getColor(R.color.green))
            visibility = if ((game.gameSnapshots.value?.incomeMultiplier ?: 1) > 1) View.VISIBLE else View.GONE
        }
        content.addView(campusLine)
        addSpace(content, context, R.dimen.space_medium)

        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        IncrementalGame.regularStakes.forEachIndexed { index, stake ->
            val betButton = makeButton(context, getString(R.string.gambling_bet_button, formatCompactMoney(stake))) { bet(stake) }.apply {
                // The bigger stake gets the hotter key.
                setPrimary(context.getColor(if (index == 0) R.color.orange else R.color.red))
                isEnabled = state.balance >= stake
                contentDescription = getString(R.string.gambling_bet_description, formatMoney(stake))
            }
            betButtons.add(betButton to stake)
            row.addView(betButton, LinearLayout.LayoutParams(0, context.dp(70), 1f).apply {
                if (index > 0) marginStart = context.dimenPx(R.dimen.space_small)
            })
        }
        content.addView(row)
        addSpace(content, context, R.dimen.space_medium)

        vipBuilt = state.vipUnlocked
        if (state.vipUnlocked) {
            buildVipTable(context, state.balance)
        } else {
            // Locked VIP table: a dashed-looking violet panel with a padlock.
            val locked = makePanel(context, panelFrame(context, PixelPalette.darken(context.getColor(R.color.violet), 0.35f),
                context.getColor(R.color.page_background)).apply { bevel = 0 }).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            locked.addView(PixelSpriteView(context).apply { sprite = Sprites.LOCK }, LinearLayout.LayoutParams(context.dp(22), context.dp(26)).apply {
                marginEnd = context.dimenPx(R.dimen.space_medium)
            })
            locked.addView(makeText(context, getString(R.string.gambling_vip_locked), R.dimen.text_caption, true).apply {
                setTextColor(context.getColor(R.color.violet))
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            content.addView(locked)
        }

        addSpace(content, context, R.dimen.space_xs)
        content.addView(makeText(context, getString(R.string.gambling_virtual_note), R.dimen.text_caption, true).apply {
            setTextColor(context.getColor(R.color.muted))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        })
        staggerIn(content, 30L)
    }

    /** Violet VIP panel: percent and amount readout, slider, quick-pick chips and the bet button. */
    private fun buildVipTable(context: android.content.Context, balance: Long) {
        val violet = context.getColor(R.color.violet)
        val panel = makePanel(context, panelFrame(context, violet, PixelPalette.mix(context.getColor(R.color.panel), violet, 0.08f)))
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(PixelSpriteView(context).apply { sprite = Sprites.CROWN }, LinearLayout.LayoutParams(context.dp(22), context.dp(20)).apply {
            marginEnd = context.dimenPx(R.dimen.space_small)
        })
        header.addView(makePixelText(context, getString(R.string.gambling_vip_title), R.dimen.text_label).apply {
            setTextColor(violet)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val percentLabel = makePixelText(context, "", R.dimen.text_heading).apply {
            setTextColor(context.getColor(R.color.ink))
            gravity = Gravity.END
        }
        header.addView(percentLabel)
        panel.addView(header)
        val amountLabel = makeText(context, "", R.dimen.text_caption, true).apply {
            setTextColor(context.getColor(R.color.gold))
            gravity = Gravity.END
        }
        panel.addView(amountLabel, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        addSpace(panel, context, R.dimen.space_xs)

        val slider = PixelSliderView(context).apply {
            accentColor = violet
            setRange(IncrementalGame.vipPercentRange.first, IncrementalGame.vipPercentRange.last)
            setValue(vipPercent)
            onValueChanged = { value, _ ->
                vipPercent = value
                refreshVip(host().gameState?.balance ?: 0L)
            }
        }
        panel.addView(slider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.dp(48)))
        addSpace(panel, context, R.dimen.space_xs)

        val chips = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(10, 25, 50, 100).forEachIndexed { index, percent ->
            val chip = makeButton(context, if (percent == 100) getString(R.string.gambling_all_in) else getString(R.string.gambling_percent, percent)) {
                slider.setValue(percent, fromUser = true)
                vipPercent = percent
                refreshVip(host().gameState?.balance ?: 0L)
            }.apply {
                setTextSizeRes(R.dimen.text_caption)
                setAccent(if (percent == 100) context.getColor(R.color.orange) else violet, context.getColor(R.color.ink))
                contentDescription = if (percent == 100) {
                    getString(R.string.gambling_all_in_description)
                } else {
                    getString(R.string.gambling_percent_description, percent)
                }
            }
            vipChips.add(chip to percent)
            chips.addView(chip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (index > 0) marginStart = context.dimenPx(R.dimen.space_xs)
            })
        }
        panel.addView(chips)
        addSpace(panel, context, R.dimen.space_small)

        val button = makeButton(context, "") { betVip() }.apply {
            setPrimary(violet)
            minHeight = context.dp(56)
        }
        panel.addView(button)
        content.addView(panel)
        addSpace(content, context, R.dimen.space_small)

        vipSlider = slider
        vipPercentLabel = percentLabel
        vipAmountLabel = amountLabel
        vipButton = button
        refreshVip(balance)
    }

    /** Re-reads the stake for the current percent; skipped mid-spin so the new balance stays hidden. */
    private fun refreshVip(balance: Long) {
        if (spinning) return
        val stake = IncrementalGame.vipStake(balance, vipPercent)
        vipPercentLabel?.text = getString(R.string.gambling_percent, vipPercent)
        vipAmountLabel?.text = getString(R.string.gambling_vip_amount, formatMoney(stake))
        vipSlider?.contentDescription = getString(R.string.gambling_vip_slider_description, vipPercent, formatMoney(stake))
        vipButton?.apply {
            text = getString(R.string.gambling_vip_button, formatCompactMoney(stake))
            isEnabled = stake > 0L
            contentDescription = getString(R.string.gambling_vip_button_description, formatMoney(stake), vipPercent)
        }
    }

    private fun betVip() {
        val stake = IncrementalGame.vipStake(host().gameState?.balance ?: 0L, vipPercent)
        if (stake > 0L) bet(stake)
    }

    private fun clearVipViews() {
        vipSlider = null
        vipPercentLabel = null
        vipAmountLabel = null
        vipButton = null
        vipChips.clear()
    }

    private fun bet(stake: Long) {
        val machine = machine ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            // Hold the HUD before the bet settles so the balance change waits for the reels.
            host().holdHud(machine.spinDurationMillis + 100)
            val spin = host().placeBet(stake)
            if (spin == null) {
                host().releaseHud()
                Toast.makeText(requireContext(), R.string.gambling_insufficient_toast, Toast.LENGTH_SHORT).show()
                return@launch
            }
            spinning = true
            host().sounds.play(Sfx.SPIN)
            showSpinning(stake)
            machine.spin(
                outcomeOf(spin),
                onReelStop = { reel -> onReelStop(reel) },
                onDone = {
                    spinning = false
                    if (isAdded) {
                        host().releaseHud()
                        refreshVip(host().gameState?.balance ?: 0L)
                        showResult(spin)
                        host().sounds.play(
                            when (outcomeOf(spin)) {
                                SlotMachineView.Outcome.JACKPOT -> Sfx.JACKPOT
                                SlotMachineView.Outcome.WIN -> Sfx.WIN
                                SlotMachineView.Outcome.LOSS -> Sfx.LOSE
                            }
                        )
                        celebrate(spin)
                    }
                }
            )
        }
    }

    private fun outcomeOf(result: GambleResult): SlotMachineView.Outcome = when {
        result.outcome == GambleOutcome.JACKPOT -> SlotMachineView.Outcome.JACKPOT
        result.net > 0 -> SlotMachineView.Outcome.WIN
        else -> SlotMachineView.Outcome.LOSS
    }

    private fun showSpinning(stake: Long) {
        val context = requireContext()
        amountAnimator?.cancel()
        resultTitle?.apply {
            text = getString(R.string.gambling_spinning)
            setTextColor(context.getColor(R.color.ink))
        }
        resultAmount?.apply {
            text = "???"
            setTextColor(context.getColor(R.color.disabled_text))
        }
        resultDetail?.text = getString(R.string.gambling_stake_detail, formatMoney(stake))
        cabinet?.contentDescription = getString(R.string.gambling_spinning_description, formatMoney(stake))
    }

    private fun onReelStop(reel: Int) {
        val machine = machine ?: return
        machine.performHapticFeedback(Haptics.TAP)
        host().sounds.play(Sfx.REEL_STOP, rate = 1f + reel * 0.12f)
        if (!motionEnabled(requireContext())) return
        val point = machine.reelCenter(reel)
        val at = host().fx.pointIn(machine, point.x, point.y)
        host().fx.sparkle(at.x, at.y, 6, requireContext().getColor(R.color.gold), 0.6f)
    }

    private fun showResult(result: GambleResult) {
        val context = requireContext()
        val won = result.net >= 0L
        val color = context.getColor(if (won) R.color.gold else R.color.orange)
        resultTitle?.apply {
            text = CatalogText.title(context, result).uppercase(Locale.ROOT)
            setTextColor(color)
        }
        resultDetail?.text = getString(R.string.gambling_net_detail, (if (result.net >= 0) "+" else "") + formatMoney(result.net))
        cabinet?.contentDescription = getString(R.string.gambling_result_description, CatalogText.title(context, result), formatMoney(result.net))
        val amount = resultAmount ?: return
        amount.setTextColor(color)
        val finalText = (if (result.net >= 0) "+" else "") + formatCompactMoney(result.net)
        amountAnimator?.cancel()
        if (result.net > 0 && motionEnabled(context)) {
            // Winnings count up from zero.
            amountAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = if (outcomeOf(result) == SlotMachineView.Outcome.JACKPOT) 1_100 else 600
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    amount.text = "+" + formatCompactMoney((result.net * it.animatedFraction.toDouble()).toLong())
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        amount.text = finalText
                    }
                })
                start()
            }
        } else {
            amount.text = finalText
        }
    }

    /** Jackpot: everything. Win: coins and a flash. Loss: a shudder and a quiet orange flash. */
    private fun celebrate(result: GambleResult) {
        val context = requireContext()
        val machine = machine ?: return
        val outcome = outcomeOf(result)
        machine.performHapticFeedback(
            when (outcome) {
                SlotMachineView.Outcome.JACKPOT -> Haptics.HEAVY
                SlotMachineView.Outcome.WIN -> Haptics.CONFIRM
                SlotMachineView.Outcome.LOSS -> Haptics.REJECT
            }
        )
        if (!motionEnabled(context)) return
        val fx = host().fx
        val center = fx.centerOf(machine)
        val gold = context.getColor(R.color.gold)
        val big = resources.getDimension(R.dimen.text_balance)
        resultTitle?.let { popView(it, 1.25f, 70, 160) }
        when (outcome) {
            SlotMachineView.Outcome.JACKPOT -> {
                fx.rays(center.x, center.y, gold, life = 2.4f, count = 14)
                fx.flash(gold, 0.55f, 650)
                fx.shake(10f, 700)
                fx.ring(center.x, center.y, gold, fx.width * 0.8f)
                fx.ring(center.x, center.y, android.graphics.Color.WHITE, fx.width * 0.6f, delay = 0.12f)
                fx.ring(center.x, center.y, context.getColor(R.color.orange), fx.width * 0.4f, delay = 0.24f)
                fx.confetti(center.x, center.y, 150, 1.4f)
                fx.coinBurst(center.x, center.y, 40, power = 1.5f)
                fx.coinRain(0f, fx.width.toFloat(), 0f, fx.height.toFloat() * 0.9f, 30)
                fx.popText(center.x, center.y - big, getString(R.string.gambling_jackpot_pop), gold, big * 1.6f, life = 2f, rise = big * 1.5f)
                popView(machine, 1.06f, 90, 240)
            }
            SlotMachineView.Outcome.WIN -> {
                fx.rays(center.x, center.y, gold, life = 1.2f, count = 10)
                fx.flash(gold, 0.2f, 280)
                fx.shake(3f, 200)
                fx.ring(center.x, center.y, gold, fx.width * 0.5f)
                fx.coinBurst(center.x, center.y, 18, power = 1.1f)
                fx.sparkle(center.x, center.y, 16, gold, 1.4f)
                fx.popText(center.x, center.y - big / 2, getString(R.string.gambling_win_pop), gold, big * 1.1f, life = 1.2f)
                popView(machine, 1.03f, 70, 160)
            }
            SlotMachineView.Outcome.LOSS -> {
                fx.flash(context.getColor(R.color.orange), 0.12f, 220)
                fx.popText(
                    center.x,
                    center.y,
                    formatCompactMoney(result.net),
                    context.getColor(R.color.orange),
                    big,
                    life = 1f,
                    rise = -context.dp(40).toFloat()
                )
                shudder(cabinet ?: return)
            }
        }
    }

    /** A short side-to-side shudder of one view, in whole pixel units. */
    private fun shudder(view: View) {
        val step = requireContext().pixelUnit() * 2f
        view.animate().cancel()
        view.translationX = 0f
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320
            addUpdateListener {
                val t = it.animatedFraction
                val swing = kotlin.math.sin(t * Math.PI * 6).toFloat() * (1f - t)
                view.translationX = kotlin.math.round(swing * 2f) * step / 2f
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    view.translationX = 0f
                }
            })
            start()
        }
    }

    private fun updateBetAvailability(snapshot: GameSnapshot?) {
        val current = snapshot ?: return
        if (current.state.vipUnlocked != vipBuilt && !spinning) {
            build()
            return
        }
        betButtons.forEach { (button, stake) -> button.isEnabled = current.state.balance >= stake }
        refreshVip(current.state.balance)
        campusLine?.visibility = if (current.incomeMultiplier > 1) View.VISIBLE else View.GONE
    }

    private companion object {
        const val KEY_VIP_PERCENT = "vip_percent"
        const val DEFAULT_VIP_PERCENT = 25
    }
}
