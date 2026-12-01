package com.example.tabunganpintar

import com.example.tabunganpintar.data.IncrementalStateEntity
import com.example.tabunganpintar.data.ProducerEntity
import kotlin.math.ceil
import kotlin.math.pow

data class IncrementalGameState(
    val balance: Long = STARTING_BALANCE,
    val totalEarned: Long = 0,
    val totalSpent: Long = 0,
    val manualClicks: Long = 0,
    val gambleSpins: Long = 0,
    val gambleStake: Long = 0,
    val gamblePayout: Long = 0,
    val scriptedWinsUsed: Int = 0,
    val hasDoubleClick: Boolean = false,
    val vipUnlocked: Boolean = false,
    val jackpotUpgrade: Boolean = false,
    val lastUpdatedAtMillis: Long = 0,
    val lastLocationBonusAtMillis: Long = 0
) {
    fun toEntity() = IncrementalStateEntity(
        balance = balance,
        totalEarned = totalEarned,
        totalSpent = totalSpent,
        manualClicks = manualClicks,
        gambleSpins = gambleSpins,
        gambleStake = gambleStake,
        gamblePayout = gamblePayout,
        scriptedWinsUsed = scriptedWinsUsed,
        hasDoubleClick = hasDoubleClick,
        vipUnlocked = vipUnlocked,
        jackpotUpgrade = jackpotUpgrade,
        lastUpdatedAtMillis = lastUpdatedAtMillis,
        lastLocationBonusAtMillis = lastLocationBonusAtMillis
    )

    companion object {
        const val STARTING_BALANCE = 500_000L
        const val CLICK_INCOME = 15_000L
        const val OFFLINE_CAP_MS = 8 * 60 * 60 * 1000L
        fun from(entity: IncrementalStateEntity) = IncrementalGameState(
            balance = entity.balance,
            totalEarned = entity.totalEarned,
            totalSpent = entity.totalSpent,
            manualClicks = entity.manualClicks,
            gambleSpins = entity.gambleSpins,
            gambleStake = entity.gambleStake,
            gamblePayout = entity.gamblePayout,
            scriptedWinsUsed = entity.scriptedWinsUsed,
            hasDoubleClick = entity.hasDoubleClick,
            vipUnlocked = entity.vipUnlocked,
            jackpotUpgrade = entity.jackpotUpgrade,
            lastUpdatedAtMillis = entity.lastUpdatedAtMillis,
            lastLocationBonusAtMillis = entity.lastLocationBonusAtMillis
        )
    }
}

data class ProducerSpec(
    val id: String,
    val name: String,
    val description: String,
    val baseCost: Long,
    val incomePerSecond: Long
) {
    fun costFor(count: Int): Long {
        val cost = baseCost.toDouble() * COST_GROWTH.pow(count.coerceAtLeast(0))
        return ceil(cost).coerceAtMost(Long.MAX_VALUE.toDouble()).toLong()
    }

    companion object { private const val COST_GROWTH = 1.15 }
}

data class GambleResult(val stake: Long, val payout: Long, val title: String, val scripted: Boolean) {
    val net: Long get() = payout - stake
}

object IncrementalGame {
    val producers = listOf(
        ProducerSpec("freelance", "Kerja Sampingan", "Penghasilan otomatis Rp1.000 per detik", 250_000, 1_000),
        ProducerSpec("small_business", "Usaha Kecil", "Penghasilan otomatis Rp15.000 per detik", 2_500_000, 15_000),
        ProducerSpec("store", "Toko", "Penghasilan otomatis Rp200.000 per detik", 25_000_000, 200_000),
        ProducerSpec("company", "Perusahaan", "Penghasilan otomatis Rp2.500.000 per detik", 250_000_000, 2_500_000)
    )
    const val DOUBLE_CLICK_COST = 1_000_000L
    const val VIP_COST = 350_000L
    const val JACKPOT_COST = 250_000L
    val regularStakes = listOf(50_000L, 100_000L, 200_000L)

    fun multiplyIncome(amount: Long, multiplier: Int): Long =
        safeMultiply(amount, multiplier.coerceAtLeast(1).toLong())

    fun passiveIncomePerSecond(owned: Map<String, Int>): Long = producers.fold(0L) { total, spec ->
        safeAdd(total, spec.incomePerSecond * (owned[spec.id] ?: 0).toLong())
    }

    fun accrue(
        state: IncrementalGameState,
        owned: Map<String, Int>,
        now: Long,
        incomeMultiplier: Int = 1
    ): Pair<IncrementalGameState, Long> {
        if (state.lastUpdatedAtMillis <= 0L) return state.copy(lastUpdatedAtMillis = now) to 0L
        val elapsed = (now - state.lastUpdatedAtMillis).coerceAtLeast(0L).coerceAtMost(IncrementalGameState.OFFLINE_CAP_MS)
        val seconds = elapsed / 1_000L
        val amount = multiplyIncome(safeMultiply(passiveIncomePerSecond(owned), seconds), incomeMultiplier)
        return state.copy(
            balance = safeAdd(state.balance, amount),
            totalEarned = safeAdd(state.totalEarned, amount),
            lastUpdatedAtMillis = now
        ) to amount
    }

    fun click(state: IncrementalGameState, incomeMultiplier: Int = 1): IncrementalGameState {
        val baseReward = if (state.hasDoubleClick) IncrementalGameState.CLICK_INCOME * 2 else IncrementalGameState.CLICK_INCOME
        val reward = multiplyIncome(baseReward, incomeMultiplier)
        return state.copy(
            balance = safeAdd(state.balance, reward),
            totalEarned = safeAdd(state.totalEarned, reward),
            manualClicks = safeAdd(state.manualClicks, 1)
        )
    }

    fun buyProducer(state: IncrementalGameState, owned: Map<String, Int>, id: String): Pair<IncrementalGameState, Map<String, Int>>? {
        val spec = producers.firstOrNull { it.id == id } ?: return null
        val count = owned[id] ?: 0
        val cost = spec.costFor(count)
        if (state.balance < cost || count >= 100_000) return null
        val nextOwned = owned.toMutableMap().apply { this[id] = count + 1 }
        return state.copy(balance = state.balance - cost, totalSpent = safeAdd(state.totalSpent, cost)) to nextOwned
    }

    fun buyUpgrade(state: IncrementalGameState, id: String): IncrementalGameState? {
        val (cost, alreadyOwned) = when (id) {
            "double_click" -> DOUBLE_CLICK_COST to state.hasDoubleClick
            "vip" -> VIP_COST to state.vipUnlocked
            "jackpot" -> JACKPOT_COST to state.jackpotUpgrade
            else -> return null
        }
        if (alreadyOwned || state.balance < cost) return null
        return state.copy(
            balance = state.balance - cost,
            totalSpent = safeAdd(state.totalSpent, cost),
            hasDoubleClick = state.hasDoubleClick || id == "double_click",
            vipUnlocked = state.vipUnlocked || id == "vip",
            jackpotUpgrade = state.jackpotUpgrade || id == "jackpot"
        )
    }

    fun gamble(
        state: IncrementalGameState,
        stake: Long,
        random: Double = Math.random(),
        incomeMultiplier: Int = 1
    ): Pair<IncrementalGameState, GambleResult>? {
        val stakes = if (state.vipUnlocked) regularStakes + 1_000_000L else regularStakes
        if (stake !in stakes || state.balance < stake) return null
        val scripted = state.scriptedWinsUsed < 2
        val outcome = when {
            scripted -> "Bonus pembuka 2×"
            random < if (state.jackpotUpgrade) 0.84 else 0.85 -> "Belum beruntung"
            random < if (state.jackpotUpgrade) 0.98 else 0.99 -> "Menang 2×"
            else -> "Jackpot 10×"
        }
        val basePayout = when (outcome) {
            "Bonus pembuka 2×", "Menang 2×" -> stake * 2
            "Jackpot 10×" -> stake * 10
            else -> 0L
        }
        val payout = multiplyIncome(basePayout, incomeMultiplier)
        val result = GambleResult(stake, payout, outcome, scripted)
        return state.copy(
            balance = safeAdd(state.balance - stake, payout),
            totalEarned = safeAdd(state.totalEarned, payout),
            totalSpent = safeAdd(state.totalSpent, stake),
            gambleSpins = safeAdd(state.gambleSpins, 1),
            gambleStake = safeAdd(state.gambleStake, stake),
            gamblePayout = safeAdd(state.gamblePayout, payout),
            scriptedWinsUsed = state.scriptedWinsUsed + if (scripted) 1 else 0
        ) to result
    }

    private fun safeAdd(a: Long, b: Long): Long = if (b > 0 && a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b
    private fun safeMultiply(a: Long, b: Long): Long = if (a <= 0 || b <= 0) 0 else if (a > Long.MAX_VALUE / b) Long.MAX_VALUE else a * b
}
