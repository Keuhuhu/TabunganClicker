package com.example.tabunganpintar

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Gacha tab: the capsule machine with its odds and guarantee, the 1× and 10× pulls, and the collection.
 *
 * MainActivity.pullGacha pays, draws and saves first; the machine and [GachaRevealView] only replay that
 * result. Until the reveal closes, the money HUD and this screen are held so they do not give it away.
 */
class GachaFragment : Fragment() {
    private var machine: GachaMachineView? = null
    private var reveal: GachaRevealView? = null
    private var oneButton: PixelButton? = null
    private var tenButton: PixelButton? = null
    private var odds: TextView? = null
    private var guarantee: TextView? = null
    private var meter: PixelMeterView? = null
    private var rules: TextView? = null
    private var collection: LinearLayout? = null
    private var shownCollection: Any? = null
    /** A pull is being paid, cranked or revealed. */
    private var busy = false
    /** A pull is being paid and saved; a second one must wait. */
    private var paying = false

    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            reveal?.back()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_dynamic, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val content = view.findViewById<LinearLayout>(R.id.dynamicContent)
        view.background = PixelPatternDrawable(context)
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, back)
        addTitle(content, context, getString(R.string.gacha_title), getString(R.string.gacha_subtitle), Sprites.TAB_GACHA)

        // Cabinet in the game's fixed art colors, like the piggy bank.
        val cabinet = makePanel(context, panelFrame(context, PixelPalette.ART_GOLD, PixelPalette.ART_CABINET))
            .apply { gravity = Gravity.CENTER_HORIZONTAL }
        machine = GachaMachineView(context).also {
            cabinet.addView(it, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.dp(236)))
        }
        addSpace(cabinet, context, R.dimen.space_medium)
        guarantee = makeText(context, "", R.dimen.text_caption, true).apply {
            setTextColor(PixelPalette.ART_GOLD)
            gravity = Gravity.CENTER
        }.also(cabinet::addView)
        addSpace(cabinet, context, R.dimen.space_xs)
        meter = PixelMeterView(context).apply { segments = 20 }.also {
            cabinet.addView(it, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.dp(20)))
        }
        content.addView(cabinet)

        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        oneButton = makeButton(context, "") { pull(1) }.apply { setPrimary(context.getColor(R.color.gold)) }.also {
            row.addView(it, LinearLayout.LayoutParams(0, context.dp(68), 1f))
        }
        tenButton = makeButton(context, "") { pull(Pets.MULTI_PULL) }.apply { setPrimary(context.getColor(R.color.violet)) }.also {
            row.addView(it, LinearLayout.LayoutParams(0, context.dp(68), 1f).apply { marginStart = context.dimenPx(R.dimen.space_small) })
        }
        content.addView(row)
        addSpace(content, context)

        val info = makePanel(context)
        info.addView(makePixelText(context, getString(R.string.gacha_odds_title), R.dimen.text_body).apply {
            setTextColor(context.getColor(R.color.gold))
        })
        odds = makeText(context, "", R.dimen.text_label, true).also(info::addView)
        addSpace(info, context, R.dimen.space_small)
        rules = makeText(context, "", R.dimen.text_caption).apply { setTextColor(context.getColor(R.color.muted)) }.also(info::addView)
        info.addView(makeText(context, getString(R.string.gacha_virtual_note), R.dimen.text_caption).apply {
            setTextColor(context.getColor(R.color.muted))
        })
        content.addView(info)

        collection = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }.also(content::addView)
        shownCollection = null
        update(host().gameSnapshots.value)
        staggerIn(content)
        collectSnapshot(::update)
    }

    override fun onDestroyView() {
        // Leaving in the middle of a pull: the result is saved, only the show is lost.
        closeReveal()
        machine = null
        oneButton = null
        tenButton = null
        odds = null
        guarantee = null
        meter = null
        rules = null
        collection = null
        super.onDestroyView()
    }

    private fun update(snapshot: GameSnapshot?) {
        val state = snapshot?.state ?: return
        if (busy || !isAdded) return
        val context = requireContext()
        val price = Pets.cost(state, 1)
        oneButton?.text = getString(R.string.gacha_pull_one, if (price == 0L) getString(R.string.gacha_free) else formatCompactMoney(price))
        tenButton?.text = if (state.vipUnlocked) {
            getString(R.string.gacha_pull_ten, formatCompactMoney(Pets.cost(state, Pets.MULTI_PULL)))
        } else {
            getString(R.string.gacha_ten_locked)
        }
        oneButton?.alpha = if (Pets.canPull(state, 1)) 1f else 0.55f
        tenButton?.alpha = if (Pets.canPull(state, Pets.MULTI_PULL)) 1f else 0.55f
        odds?.text = PetRarity.entries.joinToString("\n") {
            getString(R.string.gacha_odds_line, getString(CatalogText.rarity(it)), Pets.chance(state, it))
        }
        rules?.text = getString(R.string.gacha_rules, Pets.refundPercent(state))
        val left = Pets.pullsToGuarantee(state)
        guarantee?.text = if (left == 1) getString(R.string.gacha_guarantee_next) else getString(R.string.gacha_guarantee, left)
        meter?.fraction = (Pets.LEGENDARY_GUARANTEE - left) / (Pets.LEGENDARY_GUARANTEE - 1f)

        // The cards change only with the pets, not with every income tick.
        val key = state.pets to state.activePet
        if (key == shownCollection) return
        shownCollection = key
        val cards = collection ?: return
        cards.removeAllViews()
        cards.addView(makePixelText(context, getString(R.string.gacha_collection, state.pets.size, Pets.all.size), R.dimen.text_heading).apply {
            setTextColor(context.getColor(R.color.gold))
        })
        addSpace(cards, context, R.dimen.space_small)
        Pets.all.forEach { cards.addView(petCard(it, state)) }
    }

    /** The pet on the left, its facts in the middle, its human form on the right, the companion key below. */
    private fun petCard(spec: PetSpec, state: IncrementalGameState): View {
        val context = requireContext()
        val copies = state.pets[spec.id] ?: 0
        val owned = copies > 0
        val human = Pets.isHuman(state, spec.id)
        val active = state.activePet == spec.id
        val name = getString(CatalogText.petName(spec.id))
        val color = context.getColor(
            when (spec.rarity) {
                PetRarity.COMMON -> R.color.muted
                PetRarity.RARE -> R.color.cyan
                PetRarity.EPIC -> R.color.violet
                PetRarity.LEGENDARY -> R.color.gold
            }
        )
        val card = makePanel(context, panelFrame(context, if (owned) color else context.getColor(R.color.outline)))
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(PetView(context).apply {
            petId = spec.id
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            if (!owned) silhouette = context.getColor(R.color.disabled_text)
        }, LinearLayout.LayoutParams(context.dp(88), context.dp(88)))
        val facts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        facts.addView(makePixelText(context, getString(CatalogText.rarity(spec.rarity)), R.dimen.text_caption).apply { setTextColor(color) })
        facts.addView(makePixelText(context, if (owned) name else getString(R.string.gacha_unknown), R.dimen.text_heading))
        val lines = listOfNotNull(
            if (owned) getString(CatalogText.species(spec.id)) else null,
            CatalogText.bonus(context, Pets.tapBonus(state, spec), Pets.incomeBonus(state, spec), separator = "\n"),
            if (human) getString(R.string.gacha_human_ready, copies) else getString(R.string.gacha_copies, copies, Pets.HUMAN_COPIES)
        )
        facts.addView(makeText(context, lines.joinToString("\n"), R.dimen.text_caption).apply { setTextColor(context.getColor(R.color.muted)) })
        row.addView(facts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = context.dimenPx(R.dimen.space_small)
            marginEnd = context.dimenPx(R.dimen.space_small)
        })
        row.addView(PortraitView(context).apply {
            if (human) {
                petId = spec.id
                border = color
                contentDescription = getString(R.string.gacha_portrait_description, name)
                setOnClickListener { showPortrait(spec, state) }
            } else {
                contentDescription = getString(R.string.gacha_portrait_locked)
            }
        }, LinearLayout.LayoutParams(context.dp(72), context.dp(72)))
        card.addView(row)
        if (owned) {
            addSpace(card, context, R.dimen.space_small)
            card.addView(makeButton(context, getString(if (active) R.string.gacha_companion_active else R.string.gacha_companion_set)) {
                host().sounds.play(Sfx.STAR)
                viewLifecycleOwner.lifecycleScope.launch { host().setCompanion(if (active) null else spec.id) }
            }.apply {
                if (active) {
                    setPrimary(context.getColor(R.color.green))
                    contentDescription = getString(R.string.gacha_companion_active) + ". " + getString(R.string.gacha_companion_rest, name)
                }
            })
        }
        return card
    }

    private fun showPortrait(spec: PetSpec, state: IncrementalGameState) {
        val context = requireContext()
        val padding = context.dimenPx(R.dimen.space_large)
        val box = FrameLayout(context).apply {
            setPadding(padding, padding, padding, 0)
            addView(PortraitView(context).apply {
                petId = spec.id
                border = PetArt.color(spec.rarity)
            })
        }
        pixelDialogBuilder(context)
            .setTitle(getString(CatalogText.petName(spec.id)))
            .setMessage(CatalogText.bonus(context, Pets.tapBonus(state, spec), Pets.incomeBonus(state, spec)))
            .setView(box)
            .setPositiveButton(R.string.gacha_close, null)
            .show()
    }

    // ----- Pulling -----

    private fun pull(count: Int) {
        if (paying || !host().gameReady) return
        val state = host().gameState ?: return
        if (!Pets.canPull(state, count)) {
            val locked = count > 1 && !state.vipUnlocked
            Toast.makeText(requireContext(), if (locked) R.string.gacha_ten_locked_toast else R.string.gacha_insufficient, Toast.LENGTH_SHORT).show()
            view?.performHapticFeedback(Haptics.REJECT)
            return
        }
        paying = true
        busy = true
        val game = host()
        game.holdHud(HUD_HOLD_MS)
        openReveal(count)
        viewLifecycleOwner.lifecycleScope.launch {
            val pulls = try {
                game.pullGacha(count)
            } finally {
                paying = false
            }
            if (pulls == null) closeReveal() else crank(pulls)
        }
    }

    private fun crank(pulls: List<PetPull>) {
        val context = context ?: return
        val machine = machine ?: return
        val game = host()
        if (!motionEnabled(context)) {
            reveal?.play(pulls)
            return
        }
        // The machine runs on its own frames, so it has to be on screen.
        view?.scrollTo(0, 0)
        machine.crank(
            onClick = { click ->
                game.sounds.play(Sfx.CRANK, 0.9f + click * 0.15f)
                machine.performHapticFeedback(Haptics.TAP)
                val center = game.fx.centerOf(machine)
                game.fx.sparkle(center.x, center.y, 8 + click * 6, PixelPalette.ART_GOLD_LIGHT, 1f)
                game.fx.shake(2f + click * 2f, 180)
            },
            onDone = {
                game.sounds.play(Sfx.POP, 0.7f)
                reveal?.play(pulls)
            }
        )
    }

    private fun openReveal(count: Int) {
        val game = host()
        reveal?.let {
            it.waitForMachine()
            return
        }
        val root = game.fx.parent as ViewGroup
        reveal = GachaRevealView(
            host = game,
            onTapWhileWaiting = { machine?.finish() },
            onAgain = { pull(count) },
            onClose = ::closeReveal
        ).also {
            // Above the app, under the effects.
            root.addView(it, root.indexOfChild(game.fx), FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }
        game.findViewById<View>(R.id.main).importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        back.isEnabled = true
    }

    private fun closeReveal() {
        machine?.cancel()
        back.isEnabled = false
        val view = reveal ?: return
        reveal = null
        val game = host()
        (view.parent as? ViewGroup)?.removeView(view)
        game.findViewById<View>(R.id.main).importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        busy = false
        game.releaseHud()
        update(game.gameSnapshots.value)
    }

    private companion object {
        const val HUD_HOLD_MS = 600_000L
    }
}
