package com.example.tabunganpintar

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.math.RoundingMode

private fun Fragment.host() = requireActivity() as MainActivity

private fun Fragment.collectSnapshot(update: (GameSnapshot) -> Unit) {
    viewLifecycleOwner.lifecycleScope.launch {
        viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            host().gameSnapshots.collect { snapshot -> if (snapshot != null) update(snapshot) }
        }
    }
}

internal fun formatMoney(amount: Long): String {
    val symbols = DecimalFormatSymbols(Locale.forLanguageTag("id-ID"))
    val formatter = DecimalFormat("#,##0", symbols)
    return if (amount < 0) "-Rp${formatter.format(-amount)}" else "Rp${formatter.format(amount)}"
}

internal fun formatCompactMoney(amount: Long): String {
    val negative = amount < 0
    val value = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(amount)
    val (divisor, suffix) = when {
        value >= 999_950_000_000L -> 1_000_000_000_000.0 to "T"
        value >= 999_950_000L -> 1_000_000_000.0 to "M"
        value >= 999_950L -> 1_000_000.0 to "Jt"
        value >= 1_000L -> 1_000.0 to "K"
        else -> return formatMoney(amount)
    }
    val symbols = DecimalFormatSymbols(Locale.forLanguageTag("id-ID"))
    val formatter = DecimalFormat("0.#", symbols).apply { roundingMode = RoundingMode.HALF_UP }
    val prefix = if (negative) "-Rp" else "Rp"
    return "$prefix${formatter.format(value / divisor)}$suffix"
}

private fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

private fun makeText(context: Context, value: String, size: Float = 14f, bold: Boolean = false): TextView = TextView(context).apply {
    text = value
    textSize = size
    setTextColor(context.getColor(R.color.ink))
    typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
    setLineSpacing(context.dp(2).toFloat(), 1f)
}

private fun makePixelText(context: Context, value: String, size: Float, bold: Boolean = true): PixelTextView = PixelTextView(context).apply {
    text = value
    textSize = size
    setTextColor(context.getColor(R.color.ink))
    typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
    pixelScale = if (size >= 22f) 0.68f else 0.76f
    setLineSpacing(context.dp(2).toFloat(), 1f)
}

private fun addSpace(parent: LinearLayout, context: Context, height: Int = 12) {
    parent.addView(View(context), LinearLayout.LayoutParams(1, context.dp(height)))
}

private fun addTitle(parent: LinearLayout, context: Context, title: String, subtitle: String? = null) {
    parent.addView(makePixelText(context, title.uppercase(Locale.forLanguageTag("id-ID")), 19f).apply {
        setTextColor(context.getColor(R.color.arcade_gold))
    })
    if (subtitle != null) {
        addSpace(parent, context, 4)
        parent.addView(makeText(context, subtitle, 14f).apply { setTextColor(context.getColor(R.color.muted)) })
    }
    addSpace(parent, context, 16)
}

private fun makeCard(
    context: Context,
    content: View,
    colorId: Int = R.color.surface,
    accentColor: Int = context.getColor(R.color.arcade_gold)
): RetroPanelView = RetroPanelView(context).apply {
    setPanelColor(context.getColor(colorId))
    setAccentColor(accentColor)
    addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = context.dp(12)
    }
}

private fun column(context: Context, padding: Int = 18): LinearLayout = LinearLayout(context).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(context.dp(padding), context.dp(padding), context.dp(padding), context.dp(padding))
}

private fun makeButton(context: Context, label: String, action: () -> Unit): PixelMaterialButton = PixelMaterialButton(context).apply {
    text = label
    isAllCaps = false
    textSize = 15f
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    pixelScale = 0.80f
    cornerRadius = context.dp(12)
    minimumHeight = context.dp(50)
    backgroundTintList = ColorStateList.valueOf(context.getColor(R.color.arcade_panel))
    setTextColor(context.getColor(R.color.arcade_gold))
    strokeWidth = context.dp(2)
    strokeColor = ColorStateList.valueOf(context.getColor(R.color.outline))
    rippleColor = ColorStateList.valueOf(context.getColor(R.color.arcade_gold))
    elevation = 0f
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    setOnClickListener {
        animate().cancel()
        scaleX = 1f
        scaleY = 1f
        animate().scaleX(0.96f).scaleY(0.96f).setDuration(55).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(95).start()
        }.start()
        action()
    }
}

private fun makeArcadeRow(
    context: Context,
    badge: String,
    title: String,
    detail: String,
    button: PixelMaterialButton,
    accentColor: Int = context.getColor(R.color.arcade_gold)
): RetroPanelView {
    val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(10), context.dp(9), context.dp(10), context.dp(9))
    }
    val badgeView = makeText(context, badge, 18f, true).apply {
        gravity = Gravity.CENTER
        setTextColor(accentColor)
        background = GradientDrawable().apply {
            setColor(context.getColor(R.color.arcade_blue_top))
            setStroke(context.dp(2), accentColor)
            cornerRadius = context.dp(12).toFloat()
        }
    }
    row.addView(badgeView, LinearLayout.LayoutParams(context.dp(48), context.dp(52)))
    val labels = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    labels.addView(makePixelText(context, title.uppercase(Locale.ROOT), 13f).apply { setTextColor(context.getColor(R.color.ink)) })
    labels.addView(makeText(context, detail, 11f, true).apply {
        setTextColor(context.getColor(R.color.accent_green))
        maxLines = 2
    })
    row.addView(labels, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
        marginStart = context.dp(10)
        marginEnd = context.dp(8)
    })
    button.layoutParams = LinearLayout.LayoutParams(context.dp(106), context.dp(54))
    button.textSize = 11f
    button.pixelScale = 0.88f
    button.strokeColor = ColorStateList.valueOf(accentColor)
    button.rippleColor = ColorStateList.valueOf(accentColor)
    row.addView(button)
    return makeCard(context, row, R.color.arcade_panel, accentColor)
}

class GameFragment : Fragment() {
    private lateinit var balanceText: TextView
    private lateinit var rateText: TextView
    private lateinit var lifetimeText: TextView
    private lateinit var rewardText: TextView
    private lateinit var piggyStage: FrameLayout
    private lateinit var piggyBank: PiggyBankView
    private var activeRewardAnimations = 0

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        balanceText = view.findViewById(R.id.gameBalance)
        rateText = view.findViewById(R.id.gameRate)
        lifetimeText = view.findViewById(R.id.gameLifetime)
        rewardText = view.findViewById(R.id.gameRewardText)
        piggyStage = view.findViewById(R.id.piggyStage)

        piggyBank = PiggyBankView(context).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { tapPiggy() }
        }
        piggyStage.addView(piggyBank)
        update(host().gameSnapshots.value)
        collectSnapshot(::update)
    }

    private fun tapPiggy() {
        if (!host().gameReady) return
        val reward = if (host().gameState?.hasDoubleClick == true) 30_000L else 15_000L
        animatePiggy()
        showReward(reward)
        viewLifecycleOwner.lifecycleScope.launch { host().tapWork() }
    }

    private fun animatePiggy() {
        piggyBank.animate().cancel()
        piggyBank.scaleX = 1f
        piggyBank.scaleY = 1f
        piggyBank.animate().scaleX(0.92f).scaleY(0.92f).setDuration(70).withEndAction {
            piggyBank.animate().scaleX(1.04f).scaleY(1.04f).setDuration(110).withEndAction {
                piggyBank.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
            }.start()
        }.start()
    }

    private fun showReward(amount: Long) {
        val context = requireContext()
        val floatLabel = makePixelText(context, "+${formatMoney(amount)}", 20f).apply {
            setTextColor(context.getColor(R.color.arcade_gold))
            setShadowLayer(context.dp(2).toFloat(), context.dp(1).toFloat(), context.dp(2).toFloat(), context.getColor(R.color.arcade_shadow))
            alpha = 1f
            translationY = 0f
            elevation = context.dp(8).toFloat()
        }
        val offset = (activeRewardAnimations % 3) * context.dp(30)
        val params = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = context.dp(35) + offset
        }
        activeRewardAnimations += 1
        piggyStage.addView(floatLabel, params)
        floatLabel.animate().alpha(0f).translationY(-context.dp(75).toFloat()).setDuration(720).withEndAction {
            piggyStage.removeView(floatLabel)
            activeRewardAnimations = (activeRewardAnimations - 1).coerceAtLeast(0)
        }.start()
    }

    private fun update(snapshot: GameSnapshot?) {
        if (!isAdded || !this::balanceText.isInitialized) return
        val current = snapshot ?: return
        val state = current.state
        balanceText.text = formatMoney(state.balance)
        rateText.text = "+${formatMoney(current.passiveIncomePerSecond)} / DETIK"
        lifetimeText.text = "TOTAL TERKUMPUL ${formatMoney(state.totalEarned)}"
        val reward = if (state.hasDoubleClick) 30_000L else 15_000L
        rewardText.text = "KETUK CELENGAN   +${formatMoney(reward)}"
        piggyBank.contentDescription = "Celengan. Ketuk untuk mendapat ${formatMoney(reward)}."
        piggyBank.isEnabled = host().gameReady
    }
}

class ShopFragment : Fragment() {
    private lateinit var content: LinearLayout
    private val affordabilityButtons = mutableListOf<Pair<MaterialButton, Long>>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_dynamic, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        content = view.findViewById(R.id.dynamicContent)
        render()
        updateAffordability(host().gameSnapshots.value)
        collectSnapshot(::updateAffordability)
    }

    private fun render() {
        if (!isAdded || !this::content.isInitialized) return
        val context = requireContext()
        val game = host()
        val state = game.gameState ?: return
        content.removeAllViews()
        affordabilityButtons.clear()
        addTitle(content, context, "TOKO USAHA", "K=RIBU  •  JT=JUTA  •  M=MILIAR")
        val scoreStrip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10))
        }
        listOf("SALDO" to state.balance, "PER DETIK" to game.passiveIncomePerSecond).forEach { (label, amount) ->
            val metric = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            metric.addView(makeText(context, label, 10f, true).apply { setTextColor(context.getColor(R.color.muted)) })
            metric.addView(makePixelText(context, formatCompactMoney(amount), 15f).apply {
                setTextColor(context.getColor(R.color.arcade_gold))
            })
            scoreStrip.addView(metric, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        content.addView(makeCard(context, scoreStrip, R.color.arcade_panel, context.getColor(R.color.arcade_cyan)))

        content.addView(makeText(context, "PENDAPATAN OTOMATIS", 12f, true).apply { setTextColor(context.getColor(R.color.muted)) })
        addSpace(content, context, 6)
        IncrementalGame.producers.forEachIndexed { index, spec ->
            val count = game.ownedProducers[spec.id] ?: 0
            val cost = spec.costFor(count)
            val ownedIncome = spec.incomePerSecond * count
            val rowAccent = context.getColor(when (index % 4) {
                0 -> R.color.arcade_cyan
                1 -> R.color.accent_green
                2 -> R.color.arcade_gold
                else -> R.color.arcade_violet
            })
            val purchaseButton = makeButton(context, "BELI\n${formatCompactMoney(cost)}") {
                viewLifecycleOwner.lifecycleScope.launch {
                    val bought = host().buyProducer(spec.id)
                    if (!bought) Toast.makeText(context, "Saldo belum cukup untuk membeli usaha ini.", Toast.LENGTH_SHORT).show()
                    render()
                }
            }.apply { isEnabled = state.balance >= cost }
            affordabilityButtons.add(purchaseButton to cost)
            val detail = "×$count  +${formatCompactMoney(ownedIncome)}/DETIK"
            content.addView(makeArcadeRow(context, (index + 1).toString(), spec.name, detail, purchaseButton, rowAccent))
        }

        content.addView(makeText(context, "PENINGKATAN", 12f, true).apply { setTextColor(context.getColor(R.color.muted)) })
        addSpace(content, context, 8)
        addUpgradeCard(context, "double_click", "Kerja Ganda", "Klik kerja menghasilkan 2× uang.", IncrementalGame.DOUBLE_CLICK_COST, state.hasDoubleClick)
        addUpgradeCard(context, "vip", "Akses Meja VIP", "Membuka taruhan Rp1Jt.", IncrementalGame.VIP_COST, state.vipUnlocked)
        addUpgradeCard(context, "jackpot", "Peluang Jackpot ×2", "Menggandakan peluang hasil Jackpot pada putaran normal.", IncrementalGame.JACKPOT_COST, state.jackpotUpgrade)
    }

    private fun addUpgradeCard(context: Context, id: String, title: String, description: String, cost: Long, owned: Boolean) {
        val balance = host().gameState?.balance ?: 0L
        val purchaseButton = makeButton(context, if (owned) "DIMILIKI" else "BELI\n${formatCompactMoney(cost)}") {
            viewLifecycleOwner.lifecycleScope.launch {
                val bought = host().buyUpgrade(id)
                if (!bought) Toast.makeText(context, "Saldo belum cukup atau peningkatan sudah dimiliki.", Toast.LENGTH_SHORT).show()
                render()
            }
        }.apply {
            isEnabled = !owned && balance >= cost
            if (owned) {
                setTextColor(context.getColor(R.color.accent_green))
                strokeColor = ColorStateList.valueOf(context.getColor(R.color.accent_green))
            }
        }
        if (!owned) affordabilityButtons.add(purchaseButton to cost)
        val upgradeAccent = when {
            owned -> context.getColor(R.color.accent_green)
            id == "vip" -> context.getColor(R.color.arcade_violet)
            id == "jackpot" -> context.getColor(R.color.accent_orange)
            else -> context.getColor(R.color.arcade_gold)
        }
        content.addView(makeArcadeRow(
            context,
            when (id) { "double_click" -> "2×"; "vip" -> "VIP"; else -> "JP" },
            title,
            description,
            purchaseButton,
            upgradeAccent
        ))
    }

    private fun updateAffordability(snapshot: GameSnapshot?) {
        val balance = snapshot?.state?.balance ?: return
        affordabilityButtons.forEach { (button, cost) -> button.isEnabled = balance >= cost }
    }
}

class GamblingFragment : Fragment() {
    private lateinit var content: LinearLayout
    private var resultLabel: TextView? = null
    private var lastResultText = "Belum ada putaran di layar ini."
    private val betButtons = mutableListOf<Pair<MaterialButton, Long>>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_dynamic, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        content = view.findViewById(R.id.dynamicContent)
        render()
        updateBetAvailability(host().gameSnapshots.value)
        collectSnapshot(::updateBetAvailability)
    }

    private fun render() {
        if (!isAdded || !this::content.isInitialized) return
        val context = requireContext()
        val game = host()
        val state = game.gameState ?: return
        content.removeAllViews()
        betButtons.clear()
        addTitle(content, context, "MEJA JUDI", "PILIH TARUHAN • PAKAI SALDO GAME")

        val balanceCard = column(context)
        balanceCard.addView(makeText(context, "SALDO GAME", 11f, true).apply { setTextColor(context.getColor(R.color.muted)) })
        balanceCard.addView(makeText(context, formatMoney(state.balance), 21f, true).apply { setTextColor(context.getColor(R.color.arcade_gold)) })
        addSpace(balanceCard, context, 4)
        balanceCard.addView(makeText(context, "2 PUTARAN PERTAMA: HADIAH 2×. BERIKUTNYA ACAK.", 11f).apply {
            setTextColor(context.getColor(R.color.muted))
        })
        content.addView(makeCard(context, balanceCard, R.color.arcade_panel, context.getColor(R.color.arcade_cyan)))

        val availableStakes = IncrementalGame.regularStakes + if (state.vipUnlocked) listOf(1_000_000L) else emptyList()
        availableStakes.chunked(2).forEach { stakeRow ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            stakeRow.forEachIndexed { index, stake ->
                val shortStake = when (stake) {
                    1_000_000L -> "1 JT"
                    200_000L -> "200 RB"
                    100_000L -> "100 RB"
                    else -> "50 RB"
                }
                val betButton = makeButton(context, "TARUH\n$shortStake") {
                    viewLifecycleOwner.lifecycleScope.launch {
                        val result = host().placeBet(stake)
                        if (result == null) {
                            Toast.makeText(context, "SALDO BELUM CUKUP", Toast.LENGTH_SHORT).show()
                        } else {
                            lastResultText = "${result.title.uppercase(Locale.ROOT)}  ${if (result.net >= 0) "+" else ""}${formatMoney(result.net)}"
                        }
                        render()
                    }
                }.apply {
                    textSize = 12f
                    isEnabled = state.balance >= stake
                    backgroundTintList = ColorStateList.valueOf(context.getColor(R.color.arcade_panel))
                    setTextColor(context.getColor(R.color.arcade_gold))
                    strokeColor = ColorStateList.valueOf(context.getColor(R.color.accent_orange))
                }
                betButtons.add(betButton to stake)
                val weight = if (stakeRow.size == 1) 2f else 1f
                row.addView(betButton, LinearLayout.LayoutParams(0, context.dp(62), weight).apply {
                    if (index > 0) marginStart = context.dp(8)
                })
            }
            content.addView(row)
            addSpace(content, context, 8)
        }

        val resultCard = column(context)
        resultCard.addView(makeText(context, "HASIL PUTARAN", 11f, true).apply { setTextColor(context.getColor(R.color.muted)) })
        resultLabel = makeText(context, lastResultText.uppercase(Locale.ROOT), 15f, true).apply { setTextColor(context.getColor(R.color.arcade_gold)) }
        resultCard.addView(resultLabel)
        content.addView(makeCard(context, resultCard, R.color.arcade_panel, context.getColor(R.color.accent_orange)))

        content.addView(makeText(context, "SALDO VIRTUAL • TANPA TRANSAKSI UANG", 10f, true).apply {
            setTextColor(context.getColor(R.color.muted))
        })
    }

    private fun updateBetAvailability(snapshot: GameSnapshot?) {
        val balance = snapshot?.state?.balance ?: return
        betButtons.forEach { (button, stake) -> button.isEnabled = balance >= stake }
    }
}

class StatsFragment : Fragment() {
    private val metricViews = mutableListOf<Pair<TextView, (GameSnapshot) -> String>>()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_dynamic, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val content = view.findViewById<LinearLayout>(R.id.dynamicContent)
        val game = host()
        val snapshot = game.gameSnapshots.value ?: return
        metricViews.clear()
        addTitle(content, context, "REKOR", "STATISTIK SESI DI PERANGKAT INI")
        val scorePanel = column(context, 12)
        addStat(scorePanel, context, "SALDO", { formatMoney(it.state.balance) }, snapshot)
        addStat(scorePanel, context, "TOTAL MASUK", { formatMoney(it.state.totalEarned) }, snapshot)
        addStat(scorePanel, context, "TOTAL KELUAR", { formatMoney(it.state.totalSpent) }, snapshot)
        addStat(scorePanel, context, "PENDAPATAN / DETIK", { formatMoney(it.passiveIncomePerSecond) }, snapshot)
        addStat(scorePanel, context, "KLIK CELENGAN", { it.state.manualClicks.toString() }, snapshot)
        addStat(scorePanel, context, "PUTARAN JUDI", { it.state.gambleSpins.toString() }, snapshot)
        addStat(scorePanel, context, "TOTAL TARUHAN", { formatMoney(it.state.gambleStake) }, snapshot)
        addStat(scorePanel, context, "TOTAL HADIAH", { formatMoney(it.state.gamblePayout) }, snapshot)
        addStat(scorePanel, context, "HASIL BERSIH JUDI", { formatMoney(it.state.gamblePayout - it.state.gambleStake) }, snapshot)
        content.addView(makeCard(context, scorePanel, R.color.arcade_panel, context.getColor(R.color.arcade_violet)))
        collectSnapshot(::updateStats)
    }

    private fun addStat(
        parent: LinearLayout,
        context: Context,
        label: String,
        value: (GameSnapshot) -> String,
        snapshot: GameSnapshot
    ) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(9), 0, context.dp(9))
        }
        row.addView(makeText(context, label, 10f, true).apply { setTextColor(context.getColor(R.color.muted)) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val valueText = makeText(context, value(snapshot), 13f, true).apply {
            setTextColor(context.getColor(R.color.arcade_gold))
            gravity = Gravity.END
        }
        row.addView(valueText)
        metricViews.add(valueText to value)
        parent.addView(row)
        if (label != "HASIL BERSIH JUDI") {
            parent.addView(View(context).apply { setBackgroundColor(context.getColor(R.color.outline)) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(1)))
        }
    }

    private fun updateStats(snapshot: GameSnapshot) {
        metricViews.forEach { (view, value) -> view.text = value(snapshot) }
    }
}
