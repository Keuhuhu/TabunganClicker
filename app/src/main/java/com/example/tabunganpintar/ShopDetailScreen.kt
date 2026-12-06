package com.example.tabunganpintar

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.os.ConfigurationCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

/**
 * Detail of one Shop item, opened by a long press in the Usaha tab (Praktek 10, DetailTugasFragment).
 * Which item is shown travels in the fragment's arguments, set by [newInstance]: Android recreates a
 * fragment through its empty constructor after a rotation or a language change, and only the arguments
 * Bundle survives that. The screen sits on the back stack, so Back or KEMBALI returns to the list.
 */
class ShopItemDetailFragment : Fragment() {

    companion object {
        private const val ARG_ITEM_ID = "item_id"
        private const val ARG_IS_UPGRADE = "is_upgrade"
        private const val ICON_POP_PEAK = 1.12f
        /** Shares above zero that would round to 0% are shown as "below 0.1%". */
        private const val SMALLEST_SHARE = 0.001

        fun newInstance(itemId: String, isUpgrade: Boolean) = ShopItemDetailFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_ITEM_ID, itemId)
                putBoolean(ARG_IS_UPGRADE, isUpgrade)
            }
        }
    }

    private val rows = mutableListOf<Pair<TextView, (GameSnapshot) -> String>>()
    private var icon: PixelShopIconView? = null
    private var buyButton: PixelButton? = null
    private var buttonAccent: Int? = null
    private var producer: ProducerSpec? = null
    private var producerIndex = -1
    private var upgrade: UpgradeSpec? = null
    private var upgradeIndex = -1

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_dynamic, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        // Read what newInstance put into the arguments.
        val itemId = arguments?.getString(ARG_ITEM_ID).orEmpty()
        val isUpgrade = arguments?.getBoolean(ARG_IS_UPGRADE) ?: false
        if (isUpgrade) {
            upgradeIndex = IncrementalGame.upgrades.indexOfFirst { it.id == itemId }
            upgrade = IncrementalGame.upgrades.getOrNull(upgradeIndex)
        } else {
            producerIndex = IncrementalGame.producers.indexOfFirst { it.id == itemId }
            producer = IncrementalGame.producers.getOrNull(producerIndex)
        }
        val snapshot = host().gameSnapshots.value
        // An id this catalog does not know, or no game loaded yet: nothing to show, go back to the list.
        if ((producer == null && upgrade == null) || snapshot == null) {
            parentFragmentManager.popBackStack()
            return
        }

        val content = view.findViewById<LinearLayout>(R.id.dynamicContent)
        view.background = PixelPatternDrawable(context)
        rows.clear()
        addTitle(content, context, getString(R.string.shop_detail_title), sprite = Sprites.TAB_SHOP)
        content.addView(header(context))

        val panel = makePanel(context, sectionFrame(context, R.color.gold))
        val producer = producer
        val upgrade = upgrade
        if (producer != null) {
            addDetailRow(panel, context, R.string.shop_detail_owned_count, 0) { "×${it.producerCounts[producer.id] ?: 0}" }
            addDetailRow(panel, context, R.string.shop_detail_unit_income, 1) {
                getString(R.string.shop_detail_per_second, formatMoney(
                    IncrementalGame.producerIncomePerSecond(it.state, producer, 1, it.incomeMultiplier)
                ))
            }
            addDetailRow(panel, context, R.string.shop_detail_total_income, 2) {
                getString(R.string.shop_detail_per_second, formatMoney(producerTotal(it, producer)))
            }
            addDetailRow(panel, context, R.string.shop_detail_income_share, 3) { incomeShare(it, producer) }
            addDetailRow(panel, context, R.string.shop_detail_next_price, 4) {
                formatMoney(IncrementalGame.producerCost(it.state, producer, it.producerCounts[producer.id] ?: 0))
            }
            addSpace(panel, context, R.dimen.space_xs)
            panel.addView(caption(context, getString(R.string.shop_detail_price_note)))
        } else if (upgrade != null) {
            panel.addView(makePixelText(context, getString(R.string.shop_detail_effect), R.dimen.text_label).apply {
                setTextColor(context.getColor(R.color.muted))
            })
            addSpace(panel, context, R.dimen.space_xs)
            panel.addView(makeText(context, CatalogText.description(context, upgrade), R.dimen.text_body))
            addSpace(panel, context, R.dimen.space_small)
            addDetailRow(panel, context, R.string.shop_detail_price, 0) { formatMoney(upgrade.cost) }
            addDetailRow(panel, context, R.string.shop_detail_status, 1) {
                getString(
                    if (IncrementalGame.isUpgradeOwned(it.state, upgrade.id)) R.string.shop_detail_status_owned
                    else R.string.shop_detail_status_not_owned
                )
            }
            addSpace(panel, context, R.dimen.space_xs)
            panel.addView(caption(context, getString(R.string.shop_detail_upgrade_note)))
        }
        content.addView(panel)

        buyButton = makeButton(context, "") { buy() }.also { content.addView(it) }
        addSpace(content, context, R.dimen.space_small)
        content.addView(makeButton(context, getString(R.string.campus_map_back)) {
            parentFragmentManager.popBackStack()
        }.apply {
            setGhost(context.getColor(R.color.outline), context.getColor(R.color.muted))
            contentDescription = getString(R.string.shop_detail_back_description)
        })

        update(snapshot)
        staggerIn(content)
        collectSnapshot(::update)
    }

    override fun onDestroyView() {
        icon = null
        buyButton = null
        buttonAccent = null
        super.onDestroyView()
    }

    /** Large pixel icon, the item's name, and whether it is a business or an upgrade. */
    private fun header(context: Context): LinearLayout {
        val row = makePanel(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // The icon pops on every purchase: let it grow into the panel's padding instead of being cut
            // off at the edge of the content area (the pop stays smaller than the padding).
            clipToPadding = false
            clipChildren = false
        }
        val iconView = PixelShopIconView(context).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        icon = iconView
        row.addView(iconView, LinearLayout.LayoutParams(context.dp(72), context.dp(72)))
        val labels = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(makePixelText(context, itemName(context).uppercase(Locale.ROOT), R.dimen.text_heading).apply {
            setTextColor(context.getColor(R.color.ink))
        })
        addSpace(labels, context, R.dimen.space_xs)
        labels.addView(makeText(
            context,
            getString(if (upgrade != null) R.string.shop_detail_kind_upgrade else R.string.shop_detail_kind_producer),
            R.dimen.text_caption
        ).apply { setTextColor(context.getColor(R.color.muted)) })
        row.addView(labels, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = context.dimenPx(R.dimen.space_medium)
        })
        return row
    }

    private fun itemName(context: Context): String =
        producer?.let { CatalogText.name(context, it) } ?: upgrade?.let { CatalogText.name(context, it) }.orEmpty()

    private fun addDetailRow(panel: LinearLayout, context: Context, label: Int, index: Int, value: (GameSnapshot) -> String) {
        rows.add(addRow(panel, context, getString(label), "", index) to value)
    }

    private fun caption(context: Context, text: String) =
        makeText(context, text, R.dimen.text_caption).apply { setTextColor(context.getColor(R.color.muted)) }

    private fun producerTotal(snapshot: GameSnapshot, spec: ProducerSpec): Long =
        IncrementalGame.producerIncomePerSecond(snapshot.state, spec, snapshot.producerCounts[spec.id] ?: 0, snapshot.incomeMultiplier)

    /** This business's part of all automatic income, as a percentage in the screen's language. */
    private fun incomeShare(snapshot: GameSnapshot, spec: ProducerSpec): String {
        val locale = ConfigurationCompat.getLocales(resources.configuration)[0] ?: Locale.getDefault()
        val share = if (snapshot.passiveIncomePerSecond > 0) {
            producerTotal(snapshot, spec).toDouble() / snapshot.passiveIncomePerSecond
        } else 0.0
        val format = NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }
        return if (share > 0 && share < SMALLEST_SHARE) {
            getString(R.string.shop_detail_share_below, format.format(SMALLEST_SHARE))
        } else {
            format.format(share)
        }
    }

    private fun update(snapshot: GameSnapshot) {
        val context = context ?: return
        rows.forEach { (view, value) -> view.text = value(snapshot) }
        val producer = producer
        val upgrade = upgrade
        val owned = upgrade != null && IncrementalGame.isUpgradeOwned(snapshot.state, upgrade.id)
        val cost = when {
            producer != null -> IncrementalGame.producerCost(snapshot.state, producer, snapshot.producerCounts[producer.id] ?: 0)
            upgrade != null -> upgrade.cost
            else -> return
        }
        val accent = when {
            producer != null -> producerAccent(context, producerIndex)
            else -> upgradeAccent(context, upgrade!!, upgradeIndex, owned)
        }
        val affordable = !owned && snapshot.state.balance >= cost
        icon?.bind(
            ShopPixelSymbol.forItemId(producer?.id ?: upgrade!!.id),
            accent,
            itemName(context),
            dim = if (affordable || owned) 0f else 0.62f,
            owned = owned
        )
        buyButton?.apply {
            // Runs every second with the income tick: only touch what changed.
            val label = if (owned) getString(R.string.shop_detail_owned_button) else getString(R.string.shop_detail_buy, formatCompactMoney(cost))
            if (text.toString() != label) {
                text = label
                contentDescription = if (owned) label else getString(R.string.shop_detail_buy_description, itemName(context), formatMoney(cost))
            }
            if (isEnabled != affordable) isEnabled = affordable
            if (buttonAccent != accent) {
                buttonAccent = accent
                setPrimary(accent)
            }
        }
    }

    /** Same purchase as tapping the row in the list; the detail stays open and updates. */
    private fun buy() {
        val producer = producer
        val upgrade = upgrade
        viewLifecycleOwner.lifecycleScope.launch {
            val success = when {
                producer != null -> host().buyProducer(producer.id)
                upgrade != null -> host().buyUpgrade(upgrade.id)
                else -> false
            }
            if (!isAdded) return@launch
            if (success) {
                host().sounds.play(if (upgrade != null) Sfx.UPGRADE else Sfx.BUY)
                icon?.let {
                    it.performHapticFeedback(Haptics.CONFIRM)
                    // 72dp × 1.12 grows about 4dp per side, inside the panel's 12dp padding.
                    if (motionEnabled(it.context)) popView(it, ICON_POP_PEAK, 70, 180)
                }
            } else {
                Toast.makeText(requireContext(), R.string.shop_buy_failed_toast, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
