package com.example.tabunganpintar

import androidx.annotation.StringRes

/**
 * One achievement of Pencapaian. [progress] reads the running game and the achievement opens once it
 * reaches [target]. An [eventOnly] achievement (a Legendary pet) has no running value: MainActivity unlocks it
 * when the event happens. Achievements are cosmetic: they give nothing and change nothing in the game.
 */
internal class AchievementSpec(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val sprite: PixelSprite,
    val target: Long,
    /** Progress and target are Rupiah amounts (shown as money) rather than counts. */
    val money: Boolean = false,
    val eventOnly: Boolean = false,
    val progress: (GameSnapshot) -> Long = { 0L }
) {
    fun reached(snapshot: GameSnapshot): Boolean = !eventOnly && progress(snapshot) >= target
}

/** The catalog, in the order shown. Ids are stored in Room, so they must never change. */
internal object Achievements {
    /** A Legendary gacha pet. The id is from the old slot jackpot; it is stored in Room, so it stays. */
    const val JACKPOT = "jackpot"

    private fun units(snapshot: GameSnapshot): Long = snapshot.producerCounts.values.sumOf { it.toLong() }

    private fun upgradesOwned(snapshot: GameSnapshot): Long =
        IncrementalGame.upgrades.count { IncrementalGame.isUpgradeOwned(snapshot.state, it.id) }.toLong()

    private fun kindsOwned(snapshot: GameSnapshot): Long =
        IncrementalGame.producers.count { (snapshot.producerCounts[it.id] ?: 0) > 0 }.toLong()

    val all: List<AchievementSpec> = listOf(
        AchievementSpec("taps_100", R.string.ach_taps_100, R.string.ach_taps_100_desc, Sprites.TAB_MAIN, 100) {
            it.state.manualClicks
        },
        AchievementSpec("taps_1000", R.string.ach_taps_1000, R.string.ach_taps_1000_desc, Sprites.TAB_MAIN, 1_000) {
            it.state.manualClicks
        },
        AchievementSpec("taps_10000", R.string.ach_taps_10000, R.string.ach_taps_10000_desc, Sprites.TAB_MAIN, 10_000) {
            it.state.manualClicks
        },
        AchievementSpec("units_1", R.string.ach_units_1, R.string.ach_units_1_desc, Sprites.TAB_SHOP, 1, progress = ::units),
        AchievementSpec("units_25", R.string.ach_units_25, R.string.ach_units_25_desc, Sprites.TAB_SHOP, 25, progress = ::units),
        AchievementSpec("units_100", R.string.ach_units_100, R.string.ach_units_100_desc, Sprites.TAB_SHOP, 100, progress = ::units),
        AchievementSpec(
            "all_kinds", R.string.ach_all_kinds, R.string.ach_all_kinds_desc, Sprites.TAB_SHOP,
            IncrementalGame.producers.size.toLong(), progress = ::kindsOwned
        ),
        AchievementSpec("upgrade_1", R.string.ach_upgrade_1, R.string.ach_upgrade_1_desc, Sprites.ARROW_UP, 1, progress = ::upgradesOwned),
        AchievementSpec(
            "all_upgrades", R.string.ach_all_upgrades, R.string.ach_all_upgrades_desc, Sprites.ARROW_UP,
            IncrementalGame.upgrades.size.toLong(), progress = ::upgradesOwned
        ),
        AchievementSpec("earned_1m", R.string.ach_earned_1m, R.string.ach_earned_1m_desc, Sprites.COIN0, 1_000_000, money = true) {
            it.state.totalEarned
        },
        AchievementSpec("earned_1b", R.string.ach_earned_1b, R.string.ach_earned_1b_desc, Sprites.COIN0, 1_000_000_000, money = true) {
            it.state.totalEarned
        },
        AchievementSpec("earned_1t", R.string.ach_earned_1t, R.string.ach_earned_1t_desc, Sprites.COIN0, 1_000_000_000_000, money = true) {
            it.state.totalEarned
        },
        AchievementSpec("balance_100m", R.string.ach_balance_100m, R.string.ach_balance_100m_desc, Sprites.CROWN, 100_000_000, money = true) {
            it.state.balance
        },
        AchievementSpec(JACKPOT, R.string.ach_jackpot, R.string.ach_jackpot_desc, Sprites.TAB_GACHA, 1, eventOnly = true),
        AchievementSpec("campus_boost", R.string.ach_campus_boost, R.string.ach_campus_boost_desc, Sprites.PIN, 1) {
            if (it.incomeMultiplier >= 2) 1L else 0L
        }
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): AchievementSpec? = byId[id]
}
