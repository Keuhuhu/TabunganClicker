package com.example.tabunganpintar

import android.content.Context
import android.os.Bundle
import android.text.TextUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import kotlinx.coroutines.launch
import java.util.Locale

/** One business or upgrade row. [count] is null for upgrades, which have no owned count. */
private data class ShopItem(
    val key: String,
    val title: String,
    val detail: String,
    val icon: ShopPixelSymbol,
    val accent: Int,
    val cost: Long,
    val count: Int?,
    val owned: Boolean,
    val enabled: Boolean,
    val isUpgrade: Boolean,
    /** How much of the price the balance covers, 0 to 1; drawn as a savings bar on unaffordable rows. */
    val progress: Float
)

/**
 * Purchase callback: the item, the row's icon (where the celebration bursts from), and an action to run
 * if the purchase succeeded.
 */
private typealias PurchaseHandler = (item: ShopItem, origin: View, onSuccess: () -> Unit) -> Unit

private class ShopAdapter(
    private val onPurchase: PurchaseHandler,
    private val onDetail: (ShopItem) -> Unit
) : ListAdapter<ShopItem, ShopRowHolder>(DIFF) {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ShopRowHolder(parent.context, onPurchase, onDetail)

    override fun onBindViewHolder(holder: ShopRowHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<ShopItem>() {
            override fun areItemsTheSame(oldItem: ShopItem, newItem: ShopItem) = oldItem.key == newItem.key
            override fun areContentsTheSame(oldItem: ShopItem, newItem: ShopItem) = oldItem == newItem
        }
    }
}

/**
 * The whole card is the buy button: icon slot, name, price with a coin, effect, and on the right the
 * owned count "×N" in a dark inset box (businesses only, shown even at 0) and a buy arrow. Affordable cards wear the
 * item's accent; unaffordable ones go grey with a savings bar; owned upgrades turn green with a
 * check badge.
 */
private class ShopRowHolder(
    private val context: Context,
    private val onPurchase: PurchaseHandler,
    private val onDetail: (ShopItem) -> Unit
) : RecyclerView.ViewHolder(PressableRow(context, buttonFrame(context, context.getColor(R.color.frame)))) {
    private val row = itemView as PressableRow
    private val frame = row.frame
    private val icon = PixelShopIconView(context)
    private val name = makeText(context, "", R.dimen.text_label, true).apply {
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    private val priceIcon = PixelSpriteView(context).apply {
        sprite = Sprites.COIN_SMALL
        drawShadow = false
    }
    private val price = makePixelText(context, "", R.dimen.text_label)
    private val detail = makeText(context, "", R.dimen.text_caption).apply {
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    // Owned count, e.g. "×3", in pixel digits inside a dark inset box above the buy arrow.
    private val count = makePixelText(context, "", R.dimen.text_heading).apply {
        gravity = Gravity.CENTER
        includeFontPadding = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        // Two units clear the inset border and bevel; 40dp fits "×9" so the box only widens at 10 and 100.
        val unit = context.pixelUnit()
        setPadding(unit * 2, unit * 2, unit * 2, unit * 2)
        minWidth = context.dp(40)
        background = insetFrame(context)
    }
    private val arrow = PixelSpriteView(context).apply { sprite = Sprites.CHEVRON_ON }
    private var current: ShopItem? = null
    /** The item this row shows; read by the list's long-press detector. */
    val item: ShopItem? get() = current

    init {
        val unit = context.pixelUnit()
        val padding = context.dimenPx(R.dimen.space_small)
        row.apply {
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            minimumHeight = context.dp(80)
            // The bottom keeps room for the key side and the savings bar.
            setPadding(padding + unit, padding + unit, padding + unit, padding + 3 * unit + frame.reservedBottom.toInt())
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dimenPx(R.dimen.space_small) }
        }
        row.addView(icon, LinearLayout.LayoutParams(context.dp(52), context.dp(52)))
        val labels = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(name)
        val priceRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        priceRow.addView(priceIcon, LinearLayout.LayoutParams(context.dp(12), context.dp(12)).apply {
            marginEnd = context.dp(4)
        })
        priceRow.addView(price)
        labels.addView(priceRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = context.dp(2); bottomMargin = context.dp(2) })
        labels.addView(detail)
        row.addView(labels, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = context.dimenPx(R.dimen.space_medium)
            marginEnd = context.dimenPx(R.dimen.space_small)
        })
        val side = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            // The count box pulses past its own bounds after a purchase; let it draw over the card's padding.
            clipChildren = false
        }
        row.clipChildren = false
        // WRAP_CONTENT is required: a vertical LinearLayout's default child width is MATCH_PARENT, and
        // this column wraps its content, so the count would be squeezed to the arrow's 14dp.
        side.addView(count, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        side.addView(arrow, LinearLayout.LayoutParams(context.dp(14), context.dp(16)).apply {
            topMargin = context.dp(6)
        })
        row.addView(side)
        row.setOnClickListener {
            val item = current ?: return@setOnClickListener
            onPurchase(item, icon) {
                // The row may have been recycled for another item while the purchase was saved.
                if (current?.key == item.key && motionEnabled(context)) {
                    popView(row, 1.03f, 70, 120)
                    popView(icon, 1.3f, 70, 180)
                    frame.playGlint(context)
                }
            }
        }
        // A long press opens the item's detail (ShopFragment's detector, which also reaches rows that are
        // disabled because the player cannot afford them). Consuming it here keeps a long press on an
        // affordable row from also counting as a tap, which would buy the item.
        row.setOnLongClickListener { true }
        ViewCompat.addAccessibilityAction(row, context.getString(R.string.shop_detail_action)) { _, _ ->
            val item = current ?: return@addAccessibilityAction false
            onDetail(item)
            true
        }
    }

    fun bind(item: ShopItem) {
        val previous = current?.takeIf { it.key == item.key }
        current = item
        val affordable = item.enabled && !item.owned
        row.isEnabled = affordable
        // The row's own description already names the item; keep the icon out of the reading order.
        icon.bind(item.icon, item.accent, item.title, dim = if (affordable || item.owned) 0f else 0.62f, owned = item.owned)
        icon.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        name.text = item.title.uppercase(Locale.ROOT)
        detail.text = item.detail

        val green = context.getColor(R.color.green)
        val panel = context.getColor(R.color.panel)
        if (item.owned) {
            // Owned upgrades stay green instead of taking the grey disabled look.
            val greenDark = context.getColor(R.color.green_dark)
            frame.disabledBorderColor = green
            frame.disabledFillColor = greenDark
            name.setTextColor(context.getColor(R.color.ink))
            price.text = context.getString(R.string.shop_owned)
            price.setTextColor(green)
            priceIcon.sprite = Sprites.CHECK
            priceIcon.dim = 0f
            detail.setTextColor(green)
        } else {
            frame.borderColor = item.accent
            frame.fillColor = PixelPalette.mix(panel, item.accent, 0.10f)
            frame.depthColor = PixelPalette.darken(item.accent, 0.55f)
            frame.disabledBorderColor = context.getColor(R.color.disabled_stroke)
            frame.disabledFillColor = context.getColor(R.color.disabled_panel)
            name.setTextColor(context.getColor(if (affordable) R.color.ink else R.color.muted))
            price.text = formatCompactMoney(item.cost)
            price.setTextColor(context.getColor(if (affordable) R.color.gold else R.color.disabled_text))
            priceIcon.sprite = Sprites.COIN_SMALL
            priceIcon.dim = if (affordable) 0f else 0.7f
            detail.setTextColor(context.getColor(if (affordable) R.color.green else R.color.disabled_text))
        }
        frame.progress = if (affordable || item.owned) -1f else item.progress
        frame.progressColor = context.getColor(R.color.gold)
        frame.invalidateSelf()

        arrow.visibility = if (affordable) View.VISIBLE else View.INVISIBLE
        arrow.accent = item.accent

        val owned = item.count
        // Businesses always show how many are owned, 0 included; upgrades have no count.
        count.visibility = if (owned == null) View.GONE else View.VISIBLE
        count.text = "×${owned ?: 0}"
        // Gold once at least one is owned, readable even on a grey unaffordable card.
        count.setTextColor(context.getColor(if ((owned ?: 0) > 0) R.color.gold else R.color.disabled_text))

        if (previous != null && motionEnabled(context)) {
            // Count ticks up: the number jumps. Row just became affordable: a shine sweeps across it.
            if ((owned ?: 0) > (previous.count ?: 0)) popView(count, COUNT_POP_PEAK, 70, 200)
            val wasAffordable = previous.enabled && !previous.owned
            if (affordable && !wasAffordable) {
                frame.playGlint(context)
                popView(price, 1.2f, 60, 140)
                popView(icon, 1.15f, 60, 160)
            }
        }

        row.contentDescription = when {
            item.owned -> context.getString(R.string.shop_owned_description, item.title, item.detail)
            else -> buildString {
                append(context.getString(R.string.shop_buy_description, item.title, formatMoney(item.cost), item.detail))
                if (owned != null) append(context.getString(R.string.shop_count_description, owned))
                if (!item.enabled) append(context.getString(R.string.shop_cannot_afford_description))
            }
        }
    }

    private companion object {
        /**
         * At 1.2× the widest box ("×999", about 66dp) grows about 7dp per side: less than the gap to
         * the labels and the card's right padding, so the pulse is never clipped.
         */
        const val COUNT_POP_PEAK = 1.2f
    }
}

/** Usaha tab: segmented USAHA / UPGRADE control over one list of tap-to-buy rows. */
class ShopFragment : Fragment() {
    private lateinit var recycler: RecyclerView
    private lateinit var adapter: ShopAdapter
    private lateinit var producersTab: PixelButton
    private lateinit var upgradesTab: PixelButton
    private var showUpgrades = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_shop, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        showUpgrades = savedInstanceState?.getBoolean(KEY_SHOW_UPGRADES) ?: false
        view.findViewById<View>(R.id.shopRoot).background = PixelPatternDrawable(requireContext())
        view.findViewById<PixelSpriteView>(R.id.shopTitleIcon).sprite = Sprites.TAB_SHOP
        recycler = view.findViewById(R.id.shopRecyclerView)
        producersTab = view.findViewById(R.id.shopTabProducers)
        upgradesTab = view.findViewById(R.id.shopTabUpgrades)
        producersTab.setOnClickListener { it.performHapticFeedback(Haptics.TAP); selectTab(upgrades = false) }
        upgradesTab.setOnClickListener { it.performHapticFeedback(Haptics.TAP); selectTab(upgrades = true) }

        adapter = ShopAdapter(onPurchase = { item, origin, onSuccess ->
            // Read the burst point now: an owned upgrade moves to the bottom as soon as the list updates.
            val at = host().fx.centerOf(origin)
            viewLifecycleOwner.lifecycleScope.launch {
                val success = if (item.isUpgrade) {
                    host().buyUpgrade(item.key.removePrefix("upgrade:"))
                } else {
                    host().buyProducer(item.key.removePrefix("producer:"))
                }
                if (success) {
                    host().sounds.play(if (item.isUpgrade) Sfx.UPGRADE else Sfx.BUY)
                    onSuccess()
                    if (isAdded) celebratePurchase(item, at.x, at.y, origin)
                } else if (isAdded) {
                    Toast.makeText(requireContext(), R.string.shop_buy_failed_toast, Toast.LENGTH_SHORT).show()
                }
            }
        }, onDetail = ::openDetail)
        listenForLongPress()
        recycler.layoutManager = LinearLayoutManager(requireContext())
        if (motionEnabled(requireContext())) {
            // Rows rebind every second as income ticks; without this each tick would cross-fade the list.
            (recycler.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        } else {
            recycler.itemAnimator = null
        }
        recycler.adapter = adapter
        if (motionEnabled(requireContext())) {
            recycler.layoutAnimation = android.view.animation.LayoutAnimationController(
                android.view.animation.AnimationUtils.loadAnimation(requireContext(), R.anim.row_enter),
                0.12f
            )
        }
        styleTabs()
        render(host().gameSnapshots.value)
        collectSnapshot(::render)
    }

    /** Detail of one item (Praktek 10): ShopItemDetailFragment.newInstance on the back stack. */
    private fun openDetail(item: ShopItem) {
        host().showShopItemDetail(item.key.substringAfter(':'), item.isUpgrade)
    }

    /**
     * Long press on any row opens its detail. A detector on the list, not a listener on each row,
     * because rows the player cannot afford are disabled and a disabled view gets no long clicks.
     * Moving the finger cancels it, so scrolling never opens a detail.
     */
    private fun listenForLongPress() {
        val detector = GestureDetector(requireContext(), object : GestureDetector.SimpleOnGestureListener() {
            override fun onLongPress(e: MotionEvent) {
                val child = recycler.findChildViewUnder(e.x, e.y) ?: return
                val holder = recycler.getChildViewHolder(child) as? ShopRowHolder ?: return
                val item = holder.item ?: return
                // An enabled row already buzzed for its own (consumed) long click.
                if (!child.isEnabled) child.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                openDetail(item)
            }
        })
        recycler.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                detector.onTouchEvent(e)
                return false
            }
        })
    }

    /**
     * Purchase fireworks. A business throws coins and a "+1"; every 10th unit of a business and every
     * upgrade get a shockwave, confetti and a short shake as well.
     */
    private fun celebratePurchase(item: ShopItem, x: Float, y: Float, origin: View) {
        val context = requireContext()
        val fx = host().fx
        val newCount = (item.count ?: 0) + 1
        val big = item.isUpgrade || newCount % 10 == 0
        origin.performHapticFeedback(if (big) Haptics.HEAVY else Haptics.CONFIRM)
        if (!motionEnabled(context)) return
        val title = resources.getDimension(R.dimen.text_title)
        if (item.isUpgrade) fx.rays(x, y, item.accent, life = 1.1f, count = 10)
        fx.coinBurst(x, y, if (big) 16 else 9, power = 0.8f)
        fx.sparkle(x, y, 10, item.accent)
        fx.ring(x, y, item.accent, context.dp(70).toFloat())
        when {
            item.isUpgrade -> {
                fx.flash(item.accent, 0.22f, 300)
                fx.ring(x, y, context.getColor(R.color.gold), fx.width * 0.5f, delay = 0.1f)
                fx.confetti(x, y, 60)
                fx.shake(5f, 300)
                fx.popText(fx.width / 2f, y - context.dp(24), context.getString(R.string.shop_upgrade_pop), context.getColor(R.color.gold), title * 1.4f, life = 1.2f)
            }
            big -> {
                fx.confetti(x, y, 40)
                fx.shake(3f, 220)
                fx.popText(x + context.dp(40), y - context.dp(10), "×$newCount!", context.getColor(R.color.gold), title * 1.3f, life = 1.1f)
            }
            else -> fx.popText(x + context.dp(30), y - context.dp(6), "+1", item.accent, title)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SHOW_UPGRADES, showUpgrades)
    }

    private fun selectTab(upgrades: Boolean) {
        if (showUpgrades == upgrades) return
        showUpgrades = upgrades
        styleTabs(animate = true)
        adapter.submitList(null)
        render(host().gameSnapshots.value)
        recycler.scrollToPosition(0)
        if (recycler.layoutAnimation != null) recycler.scheduleLayoutAnimation()
    }

    /** Selected segment: a bright gold key. Unselected segment: flat, quiet outline, muted label. */
    private fun styleTabs(animate: Boolean = false) {
        val context = requireContext()
        listOf(producersTab to !showUpgrades, upgradesTab to showUpgrades).forEach { (tab, selected) ->
            tab.isSelected = selected
            if (selected) {
                tab.setPrimary(context.getColor(R.color.gold))
                if (animate && motionEnabled(context)) popView(tab, 1.04f, 60, 140)
            } else {
                tab.setGhost(context.getColor(R.color.outline), context.getColor(R.color.muted))
            }
            tab.contentDescription = if (selected) getString(R.string.selected_suffix, tab.text) else tab.text
        }
    }

    private fun render(snapshot: GameSnapshot?) {
        if (!isAdded || !this::adapter.isInitialized || snapshot == null) return
        adapter.submitList(if (showUpgrades) upgradeRows(snapshot) else producerRows(snapshot))
    }

    private fun producerRows(snapshot: GameSnapshot): List<ShopItem> {
        val context = requireContext()
        return IncrementalGame.producers.mapIndexed { index, spec ->
            val count = snapshot.producerCounts[spec.id] ?: 0
            val unitIncome = IncrementalGame.producerIncomePerSecond(snapshot.state, spec, 1, snapshot.incomeMultiplier)
            val totalIncome = IncrementalGame.producerIncomePerSecond(snapshot.state, spec, count, snapshot.incomeMultiplier)
            val cost = IncrementalGame.producerCost(snapshot.state, spec, count)
            ShopItem(
                key = "producer:${spec.id}",
                title = CatalogText.name(context, spec),
                detail = buildString {
                    append(context.getString(R.string.shop_unit_income, formatCompactMoney(unitIncome)))
                    if (count > 0) append("\n").append(context.getString(R.string.shop_total_income, formatCompactMoney(totalIncome)))
                },
                icon = ShopPixelSymbol.forItemId(spec.id),
                accent = producerAccent(context, index),
                cost = cost,
                count = count,
                owned = false,
                enabled = snapshot.state.balance >= cost,
                isUpgrade = false,
                progress = savedFraction(snapshot.state.balance, cost)
            )
        }
    }

    private fun upgradeRows(snapshot: GameSnapshot): List<ShopItem> {
        val context = requireContext()
        return IncrementalGame.upgrades.mapIndexed { index, upgrade ->
            val owned = IncrementalGame.isUpgradeOwned(snapshot.state, upgrade.id)
            ShopItem(
                key = "upgrade:${upgrade.id}",
                title = CatalogText.name(context, upgrade),
                detail = CatalogText.description(context, upgrade),
                icon = ShopPixelSymbol.forItemId(upgrade.id),
                accent = upgradeAccent(context, upgrade, index, owned),
                cost = upgrade.cost,
                count = null,
                owned = owned,
                enabled = !owned && snapshot.state.balance >= upgrade.cost,
                isUpgrade = true,
                progress = savedFraction(snapshot.state.balance, upgrade.cost)
            )
        }.sortedBy { it.owned } // Owned upgrades sink to the bottom; order is otherwise unchanged.
    }

    /** Balance as a share of the price, in 1/20 steps so rows only rebind when the bar visibly moves. */
    private fun savedFraction(balance: Long, cost: Long): Float {
        if (cost <= 0L) return 1f
        val steps = (balance.coerceAtLeast(0L).toDouble() / cost * 20).toInt().coerceIn(0, 20)
        return steps / 20f
    }

    private companion object {
        const val KEY_SHOW_UPGRADES = "show_upgrades"
    }
}

/** Accent of the business at [index] in the catalog; the Shop rows and the detail screen share it. */
internal fun producerAccent(context: Context, index: Int): Int = context.getColor(
    when (index % 4) {
        0 -> R.color.cyan
        1 -> R.color.green
        2 -> R.color.gold
        else -> R.color.violet
    }
)

/** Accent of an upgrade: green once owned, its own color for the gacha ticket and charm, otherwise by position. */
internal fun upgradeAccent(context: Context, upgrade: UpgradeSpec, index: Int, owned: Boolean): Int = when {
    owned -> context.getColor(R.color.green)
    upgrade.id == "vip" -> context.getColor(R.color.violet)
    upgrade.id == "jackpot" -> context.getColor(R.color.orange)
    else -> context.getColor(
        when (index % 4) {
            0 -> R.color.gold
            1 -> R.color.cyan
            2 -> R.color.orange
            else -> R.color.violet
        }
    )
}
