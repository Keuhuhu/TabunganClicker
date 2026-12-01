package com.example.tabunganpintar

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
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

private fun animateButtonPress(context: Context, view: View) {
    if (!GamePreferences.animationsEnabled(context)) return
    view.animate().cancel()
    view.scaleX = 1f
    view.scaleY = 1f
    view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(55).withEndAction {
        view.animate().scaleX(1f).scaleY(1f).setDuration(95).start()
    }.start()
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
        animateButtonPress(context, this)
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
    private lateinit var locationButton: PixelMaterialButton
    private lateinit var locationHintText: TextView
    private lateinit var locationPermissionLauncher: ActivityResultLauncher<Array<String>>
    private var locationPermissionInProgress = false
    private var activeRewardAnimations = 0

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
                        "Pemantauan kampus aktif. Semua pemasukan menjadi 2× saat berada di area UNSRI.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ->
                    Toast.makeText(requireContext(), "Izinkan lokasi presisi agar area kampus dapat diperiksa.", Toast.LENGTH_LONG).show()
                else -> Toast.makeText(requireContext(), "Izin lokasi tidak diberikan. Fitur lain tetap dapat dipakai.", Toast.LENGTH_LONG).show()
            }
            update(host().gameSnapshots.value)
        }
    }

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
        val footer = view.findViewById<LinearLayout>(R.id.gameFooter)
        locationButton = makeButton(context, "AKTIFKAN BUFF KAMPUS 2×", ::toggleCampusBoost).apply {
            textSize = 10f
            pixelScale = 0.90f
            minimumHeight = context.dp(42)
            strokeColor = ColorStateList.valueOf(context.getColor(R.color.accent_green))
            rippleColor = ColorStateList.valueOf(context.getColor(R.color.accent_green))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(42)).apply {
                topMargin = context.dp(7)
            }
            contentDescription = "Aktifkan atau matikan penggandaan seluruh pemasukan saat berada di kampus UNSRI."
        }
        footer.addView(locationButton)
        locationHintText = makeText(context, "", 9f).apply {
            setTextColor(context.getColor(R.color.muted))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dp(3)
            }
        }
        footer.addView(locationHintText)
        update(host().gameSnapshots.value)
        collectSnapshot(::update)
    }

    private fun tapPiggy() {
        if (!host().gameReady) return
        val baseReward = if (host().gameState?.hasDoubleClick == true) 30_000L else 15_000L
        val reward = IncrementalGame.multiplyIncome(baseReward, host().incomeMultiplier)
        animatePiggy()
        showReward(reward)
        viewLifecycleOwner.lifecycleScope.launch { host().tapWork() }
    }

    private fun animatePiggy() {
        if (!GamePreferences.animationsEnabled(requireContext())) return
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
        if (!GamePreferences.animationsEnabled(context)) return
        val floatLabel = makePixelText(context, "+${formatMoney(amount)}$", 20f).apply {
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
        val context = requireContext()
        val state = current.state
        balanceText.text = formatMoney(state.balance)
        rateText.text = "+${formatMoney(current.passiveIncomePerSecond)}$ / DETIK"
        lifetimeText.text = "TOTAL TERKUMPUL ${formatMoney(state.totalEarned)}$"
        val baseReward = if (state.hasDoubleClick) 30_000L else 15_000L
        val reward = IncrementalGame.multiplyIncome(baseReward, current.incomeMultiplier)
        rewardText.text = "KETUK CELENGAN   +${formatMoney(reward)}$"
        piggyBank.contentDescription = "Celengan. Ketuk untuk mendapat ${formatMoney(reward)}$."
        piggyBank.isEnabled = host().gameReady
        if (this::locationButton.isInitialized) {
            val trackingEnabled = GamePreferences.campusBoostEnabled(requireContext())
            locationButton.text = if (trackingEnabled) "MATIKAN BUFF KAMPUS" else "AKTIFKAN BUFF KAMPUS 2×"
            locationButton.isEnabled = host().gameReady && !locationPermissionInProgress
            locationHintText.text = when (val status = current.campusLocationStatus) {
                CampusLocationCheck.Off ->
                    "Aktifkan saat di kampus untuk menggandakan semua pemasukan."
                CampusLocationCheck.Checking ->
                    "Memeriksa lokasi GPS… pemasukan sementara normal."
                is CampusLocationCheck.OnCampus ->
                    "BUFF 2× AKTIF • ${status.campusName}$ • klik, usaha, dan hadiah judi."
                CampusLocationCheck.OutsideCampus ->
                    "Di luar area kampus; semua pemasukan kembali normal."
                CampusLocationCheck.Inaccurate ->
                    "Lokasi belum akurat; menunggu pembacaan GPS yang baik."
                CampusLocationCheck.NoFix ->
                    "Belum ada fix GPS segar; pemasukan sementara normal."
                CampusLocationCheck.GpsDisabled ->
                    "GPS tidak aktif; nyalakan GPS agar buff dapat bekerja."
                CampusLocationCheck.PermissionUnavailable ->
                    "Izin lokasi presisi dibutuhkan untuk buff kampus."
            }
            val hintColor = if (current.campusLocationStatus is CampusLocationCheck.OnCampus) {
                context.getColor(R.color.accent_green)
            } else {
                context.getColor(R.color.muted)
            }
            locationHintText.setTextColor(hintColor)
        }
    }

    private fun toggleCampusBoost() {
        if (!host().gameReady || locationPermissionInProgress) return
        val context = requireContext()
        if (GamePreferences.campusBoostEnabled(context)) {
            host().stopCampusIncomeBoost()
            Toast.makeText(context, "Buff kampus dimatikan. Pemasukan kembali normal.", Toast.LENGTH_SHORT).show()
            return
        }
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fineGranted) {
            val started = host().startCampusIncomeBoost()
            if (!started) {
                Toast.makeText(context, "GPS belum siap. Aktifkan GPS dan coba lagi.", Toast.LENGTH_LONG).show()
            }
            return
        }

        locationPermissionInProgress = true
        update(host().gameSnapshots.value)
        locationPermissionLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }
}
private data class ShopItem(
    val key: String,
    val type: Int,
    val title: String = "",
    val detail: String = "",
    val badge: String = "",
    val cost: Long = 0L,
    val owned: Boolean = false,
    val enabled: Boolean = false,
    val accent: Int = 0,
    val count: Int = 0,
    val income: Long = 0L,
    val balance: Long = 0L,
    val rate: Long = 0L,
    val purchaseType: String = "producer"
)

private class ShopAdapter(
    private val onPurchase: (ShopItem) -> Unit
) : ListAdapter<ShopItem, RecyclerView.ViewHolder>(DIFF) {
    override fun getItemViewType(position: Int): Int = getItem(position).type

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
        when (viewType) {
            SUMMARY -> ShopSummaryHolder(parent.context)
            SECTION -> ShopSectionHolder(parent.context)
            else -> ShopPurchaseHolder(parent.context, onPurchase)
        }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = getItem(position)
        when (holder) {
            is ShopSummaryHolder -> holder.bind(item)
            is ShopSectionHolder -> holder.bind(item)
            is ShopPurchaseHolder -> holder.bind(item)
        }
    }

    companion object {
        const val SUMMARY = 0
        const val SECTION = 1
        const val PURCHASE = 2
        val DIFF = object : DiffUtil.ItemCallback<ShopItem>() {
            override fun areItemsTheSame(oldItem: ShopItem, newItem: ShopItem) = oldItem.key == newItem.key
            override fun areContentsTheSame(oldItem: ShopItem, newItem: ShopItem) = oldItem == newItem
        }
    }
}

private class ShopSummaryHolder(context: Context) : RecyclerView.ViewHolder(
    RetroPanelView(context).apply {
        setPanelColor(context.getColor(R.color.arcade_panel))
        setAccentColor(context.getColor(R.color.arcade_cyan))
        layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(12)
        }
    }
) {
    private val panel = itemView as RetroPanelView
    private val balance = makePixelText(context, "", 15f).apply { setTextColor(context.getColor(R.color.arcade_gold)) }
    private val rate = makePixelText(context, "", 15f).apply { setTextColor(context.getColor(R.color.arcade_gold)) }

    init {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(context.dp(8), context.dp(7), context.dp(8), context.dp(7))
        }
        listOf("SALDO" to balance, "PER DETIK" to rate).forEach { (label, value) ->
            val metric = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            metric.addView(makeText(context, label, 10f, true).apply { setTextColor(context.getColor(R.color.muted)) })
            metric.addView(value)
            row.addView(metric, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        panel.addView(row, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun bind(item: ShopItem) {
        balance.text = formatCompactMoney(item.balance)
        rate.text = formatCompactMoney(item.rate)
    }
}

private class ShopSectionHolder(context: Context) : RecyclerView.ViewHolder(
    makePixelText(context, "", 13f).apply {
        setTextColor(context.getColor(R.color.muted))
        setPadding(context.dp(2), context.dp(8), context.dp(2), context.dp(3))
        layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
) {
    fun bind(item: ShopItem) { (itemView as PixelTextView).text = item.title }
}

private class ShopPurchaseHolder(
    private val context: Context,
    private val onPurchase: (ShopItem) -> Unit
) : RecyclerView.ViewHolder(
    RetroPanelView(context).apply {
        setPanelColor(context.getColor(R.color.arcade_panel))
        layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = context.dp(12)
        }
    }
) {
    private val panel = itemView as RetroPanelView
    private val badge = makeText(context, "", 16f, true).apply { gravity = Gravity.CENTER }
    private val title = makePixelText(context, "", 12f)
    private val detail = makeText(context, "", 10f, true).apply {
        setTextColor(context.getColor(R.color.accent_green))
        maxLines = 2
    }
    private var currentItem: ShopItem? = null
    private val purchaseButton = makeButton(context, "") {
        currentItem?.let(onPurchase)
    }

    init {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(9), context.dp(7), context.dp(9), context.dp(7))
        }
        badge.background = GradientDrawable().apply {
            setColor(context.getColor(R.color.arcade_blue_top))
            cornerRadius = context.dp(12).toFloat()
        }
        row.addView(badge, LinearLayout.LayoutParams(context.dp(44), context.dp(50)))
        val labels = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        labels.addView(title)
        labels.addView(detail)
        row.addView(labels, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = context.dp(9)
            marginEnd = context.dp(6)
        })
        purchaseButton.layoutParams = LinearLayout.LayoutParams(context.dp(106), context.dp(54))
        purchaseButton.textSize = 10f
        purchaseButton.pixelScale = 0.88f
        row.addView(purchaseButton)
        panel.addView(row, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun bind(item: ShopItem) {
        currentItem = item
        panel.setAccentColor(item.accent)
        badge.text = item.badge
        badge.setTextColor(item.accent)
        badge.background = GradientDrawable().apply {
            setColor(context.getColor(R.color.arcade_blue_top))
            setStroke(context.dp(2), item.accent)
            cornerRadius = context.dp(12).toFloat()
        }
        title.text = item.title.uppercase(Locale.ROOT)
        title.setTextColor(context.getColor(R.color.ink))
        detail.text = item.detail
        purchaseButton.text = if (item.owned) "DIMILIKI" else "BELI " + formatCompactMoney(item.cost)
        purchaseButton.isEnabled = item.enabled && !item.owned
        purchaseButton.strokeColor = ColorStateList.valueOf(if (item.owned) context.getColor(R.color.accent_green) else item.accent)
        purchaseButton.rippleColor = ColorStateList.valueOf(item.accent)
        if (item.owned) purchaseButton.setTextColor(context.getColor(R.color.accent_green))
        else purchaseButton.setTextColor(context.getColor(R.color.arcade_gold))
    }
}

class ShopFragment : Fragment() {
    private lateinit var recycler: RecyclerView
    private lateinit var adapter: ShopAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_shop, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        recycler = view.findViewById(R.id.shopRecyclerView)
        adapter = ShopAdapter { item ->
            viewLifecycleOwner.lifecycleScope.launch {
                val success = if (item.purchaseType == "producer") {
                    host().buyProducer(item.key.removePrefix("producer:"))
                } else {
                    host().buyUpgrade(item.key.removePrefix("upgrade:"))
                }
                if (!success && isAdded) {
                    Toast.makeText(requireContext(), "Saldo belum cukup atau item sudah dimiliki.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        recycler.layoutManager = LinearLayoutManager(requireContext())
        if (!GamePreferences.animationsEnabled(requireContext())) recycler.itemAnimator = null
        recycler.adapter = adapter
        recycler.setHasFixedSize(false)
        render(host().gameSnapshots.value)
        collectSnapshot(::render)
    }

    private fun render(snapshot: GameSnapshot?) {
        if (!isAdded || !this::adapter.isInitialized || snapshot == null) return
        val context = requireContext()
        val rows = mutableListOf(
            ShopItem("summary", ShopAdapter.SUMMARY, balance = snapshot.state.balance, rate = snapshot.passiveIncomePerSecond),
            ShopItem("section:producers", ShopAdapter.SECTION, title = "PENDAPATAN OTOMATIS")
        )
        IncrementalGame.producers.forEachIndexed { index, spec ->
            val count = snapshot.producerCounts[spec.id] ?: 0
            val accent = context.getColor(when (index % 4) {
                0 -> R.color.arcade_cyan
                1 -> R.color.accent_green
                2 -> R.color.arcade_gold
                else -> R.color.arcade_violet
            })
            rows += ShopItem(
                key = "producer:${spec.id}",
                type = ShopAdapter.PURCHASE,
                title = spec.name,
                detail = "×$count  +${formatCompactMoney(spec.incomePerSecond * count)}/DETIK",
                badge = (index + 1).toString(),
                cost = spec.costFor(count),
                enabled = snapshot.state.balance >= spec.costFor(count),
                accent = accent,
                count = count,
                income = spec.incomePerSecond * count,
                purchaseType = "producer"
            )
        }
        rows += ShopItem("section:upgrades", ShopAdapter.SECTION, title = "PENINGKATAN")
        val upgrades = listOf(
            Triple("double_click", "Kerja Ganda", "Klik kerja menghasilkan 2× uang.") to IncrementalGame.DOUBLE_CLICK_COST,
            Triple("vip", "Akses Meja VIP", "Membuka taruhan Rp1Jt.") to IncrementalGame.VIP_COST,
            Triple("jackpot", "Peluang Jackpot ×2", "Menggandakan peluang hasil Jackpot pada putaran normal.") to IncrementalGame.JACKPOT_COST
        )
        upgrades.forEach { (upgrade, cost) ->
            val (id, title, description) = upgrade
            val owned = when (id) {
                "double_click" -> snapshot.state.hasDoubleClick
                "vip" -> snapshot.state.vipUnlocked
                else -> snapshot.state.jackpotUpgrade
            }
            val accent = when {
                owned -> context.getColor(R.color.accent_green)
                id == "vip" -> context.getColor(R.color.arcade_violet)
                id == "jackpot" -> context.getColor(R.color.accent_orange)
                else -> context.getColor(R.color.arcade_gold)
            }
            rows += ShopItem(
                key = "upgrade:$id",
                type = ShopAdapter.PURCHASE,
                title = title,
                detail = description,
                badge = when (id) { "double_click" -> "2×"; "vip" -> "VIP"; else -> "JP" },
                cost = cost,
                owned = owned,
                enabled = !owned && snapshot.state.balance >= cost,
                accent = accent,
                purchaseType = "upgrade"
            )
        }
        adapter.submitList(rows)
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
        if ((game.gameSnapshots.value?.incomeMultiplier ?: 1) > 1) {
            balanceCard.addView(makeText(context, "BUFF KAMPUS AKTIF: PEMBAYARAN KEMENANGAN JUGA 2×.", 10f, true).apply {
                setTextColor(context.getColor(R.color.accent_green))
            })
        }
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
        addStat(scorePanel, context, "PENGALI PEMASUKAN", { it.incomeMultiplier.toString() + "×" }, snapshot)
        addStat(scorePanel, context, "KLIK CELENGAN", { it.state.manualClicks.toString() }, snapshot)
        addStat(scorePanel, context, "PUTARAN JUDI", { it.state.gambleSpins.toString() }, snapshot)
        addStat(scorePanel, context, "TOTAL TARUHAN", { formatMoney(it.state.gambleStake) }, snapshot)
        addStat(scorePanel, context, "TOTAL HADIAH", { formatMoney(it.state.gamblePayout) }, snapshot)
        addStat(scorePanel, context, "HASIL BERSIH JUDI", { formatMoney(it.state.gamblePayout - it.state.gambleStake) }, snapshot)
        content.addView(makeCard(context, scorePanel, R.color.arcade_panel, context.getColor(R.color.arcade_violet)))

        val animationPanel = column(context, 12)
        val animationSwitch = SwitchMaterial(context).apply {
            text = "Animasi game"
            textSize = 14f
            setTextColor(context.getColor(R.color.ink))
            isChecked = GamePreferences.animationsEnabled(context)
            contentDescription = "Aktifkan atau matikan animasi permainan"
        }
        animationPanel.addView(animationSwitch)
        animationPanel.addView(makeText(context, "Mengurangi gerakan pada ketukan dan efek hadiah.", 11f).apply {
            setTextColor(context.getColor(R.color.muted))
        })
        animationSwitch.setOnCheckedChangeListener { _, enabled ->
            GamePreferences.setAnimationsEnabled(context, enabled)
        }
        content.addView(makeCard(context, animationPanel, R.color.arcade_panel, context.getColor(R.color.arcade_cyan)))

        content.addView(makeButton(context, "BAGIKAN STATISTIK") {
            val current = host().gameSnapshots.value ?: return@makeButton
            val shareText = buildString {
                appendLine("Tabungan Pintar — Rekor game")
                appendLine("Saldo: ${formatMoney(current.state.balance)}")
                appendLine("Total terkumpul: ${formatMoney(current.state.totalEarned)}")
                appendLine("Pendapatan otomatis: ${formatMoney(current.passiveIncomePerSecond)} per detik")
                appendLine("Ketukan celengan: ${current.state.manualClicks}")
                appendLine("Putaran meja judi: ${current.state.gambleSpins}")
                appendLine("Semua nilai adalah saldo virtual di dalam game.")
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(sendIntent, "Bagikan statistik game"))
        })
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
