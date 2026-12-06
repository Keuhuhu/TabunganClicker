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
    val autoTapCat: Boolean = false,
    val reinforcedPiggyBank: Boolean = false,
    val cashier24h: Boolean = false,
    val wholesaleDiscount: Boolean = false,
    val timeMachineDiy: Boolean = false,
    val lossInsurance: Boolean = false,
    val luckyCoin: Boolean = false,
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
        autoTapCat = autoTapCat,
        reinforcedPiggyBank = reinforcedPiggyBank,
        cashier24h = cashier24h,
        wholesaleDiscount = wholesaleDiscount,
        timeMachineDiy = timeMachineDiy,
        lossInsurance = lossInsurance,
        luckyCoin = luckyCoin,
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
            autoTapCat = entity.autoTapCat,
            reinforcedPiggyBank = entity.reinforcedPiggyBank,
            cashier24h = entity.cashier24h,
            wholesaleDiscount = entity.wholesaleDiscount,
            timeMachineDiy = entity.timeMachineDiy,
            lossInsurance = entity.lossInsurance,
            luckyCoin = entity.luckyCoin,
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

    companion object { private const val COST_GROWTH = 1.10 }
}

data class UpgradeSpec(
    val id: String,
    val name: String,
    val description: String,
    val cost: Long
)

/** Kind of spin result; payouts are decided in [IncrementalGame.gamble], the text lives in string resources. */
enum class GambleOutcome { OPENING_BONUS, LOSS, WIN, JACKPOT }

/** [insured] is true when Loss Insurance refunded part of a lost stake. */
data class GambleResult(
    val stake: Long,
    val payout: Long,
    val outcome: GambleOutcome,
    val insured: Boolean,
    val scripted: Boolean
) {
    val net: Long get() = payout - stake
}

/** What a golden bonus coin on the Main screen gives: LEMBUR, GAJIAN or REZEKI NOMPLOK (texts in string resources). */
enum class GoldenBuff { OVERTIME, PAYDAY, WINDFALL }

/** A collected golden coin: [paid] is the REZEKI NOMPLOK amount (0 for a timed buff), [untilMillis] when a timed buff ends. */
data class GoldenCoinResult(val buff: GoldenBuff, val paid: Long, val untilMillis: Long)

object IncrementalGame {
    val producers = listOf(
        ProducerSpec("freelance", "Uang Jajan", "Pemasukan otomatis Rp1.000 per detik", 200_000, 1_000),
        ProducerSpec("small_business", "Jasa Titip Kantin", "Pemasukan otomatis Rp15.000 per detik", 2_000_000, 15_000),
        ProducerSpec("store", "Rental Charger", "Pemasukan otomatis Rp200.000 per detik", 20_000_000, 200_000),
        ProducerSpec("company", "Risol Mayo", "Pemasukan otomatis Rp2.500.000 per detik", 200_000_000, 2_500_000),
        ProducerSpec("instant_noodles", "Warung Mi Instan", "Pemasukan otomatis Rp5.000.000 per detik", 400_000_000, 5_000_000),
        ProducerSpec("shoe_laundry", "Laundry Sepatu", "Pemasukan otomatis Rp12.500.000 per detik", 1_000_000_000, 12_500_000),
        ProducerSpec("campus_mart", "Minimarket Kampus", "Pemasukan otomatis Rp30.000.000 per detik", 2_400_000_000, 30_000_000),
        ProducerSpec("boarding_house", "Usaha Kos", "Pemasukan otomatis Rp75.000.000 per detik", 6_000_000_000, 75_000_000),
        ProducerSpec("banking_company", "Perusahaan Perbankan", "Pemasukan otomatis Rp180.000.000 per detik", 14_400_000_000, 180_000_000),
        ProducerSpec("coal_mine", "Tambang Batu Bara", "Pemasukan otomatis Rp450.000.000 per detik", 36_000_000_000, 450_000_000),
        ProducerSpec("oil_refinery", "Kilang Minyak", "Pemasukan otomatis Rp1,1 miliar per detik", 88_000_000_000, 1_100_000_000),
        ProducerSpec("cargo_fleet", "Armada Kapal Kargo", "Pemasukan otomatis Rp2,75 miliar per detik", 220_000_000_000, 2_750_000_000),
        ProducerSpec("money_empire", "Imperium Perputaran Uang", "Pemasukan otomatis Rp7 miliar per detik", 560_000_000_000, 7_000_000_000),
        ProducerSpec("asteroid_mining", "Tambang Asteroid", "Pemasukan otomatis Rp17,5 miliar per detik", 1_400_000_000_000, 17_500_000_000),
        ProducerSpec("time_machine", "Mesin Waktu", "Pemasukan otomatis Rp45 miliar per detik", 3_600_000_000_000, 45_000_000_000)
    )
    val upgrades = listOf(
        UpgradeSpec("double_click", "Kerja Ganda", "Klik kerja menghasilkan 2× uang.", 1_000_000),
        UpgradeSpec("vip", "Akses Meja VIP", "Membuka taruhan bebas: geser persentase saldo 1–100%.", 350_000),
        UpgradeSpec("jackpot", "Peluang Jackpot ×2", "Peluang Jackpot normal naik dari 1% menjadi 2%.", 250_000),
        UpgradeSpec("auto_tap_cat", "Autotap Kucing", "Pemasukan otomatis setara satu klik setiap 10 detik.", 2_500_000),
        UpgradeSpec("reinforced_piggy_bank", "Celengan Baja", "Nilai dasar klik bertambah 50%.", 2_000_000),
        UpgradeSpec("cashier24h", "Kasir 24 Jam", "Pemasukan semua usaha bertambah 25%.", 10_000_000),
        UpgradeSpec("wholesale_discount", "Kartu Diskon Grosir", "Harga pembelian usaha mendapat diskon 15%.", 5_000_000),
        UpgradeSpec("time_machine_diy", "Mesin Waktu DIY", "Batas pemasukan offline bertambah dua jam.", 20_000_000),
        UpgradeSpec("loss_insurance", "Asuransi Boncos", "Saat kalah, 25% nilai taruhan dikembalikan.", 4_000_000),
        UpgradeSpec("lucky_coin", "Koin Keberuntungan", "Setiap klik mendapat tambahan Rp10.000.", 2_000_000)
    )
    val regularStakes = listOf(500_000L, 5_000_000L)

    /** Percent choices for the VIP slider; the stake is that share of the current balance. */
    val vipPercentRange = 1..100

    /** VIP stake for [percent] of [balance], rounded down to whole Rupiah; 0 when nothing can be bet. */
    fun vipStake(balance: Long, percent: Int): Long {
        val p = percent.coerceIn(vipPercentRange.first, vipPercentRange.last)
        if (balance <= 0L) return 0L
        return if (p == 100) balance else (balance / 100) * p + (balance % 100) * p / 100
    }

    /** A regular stake is always allowed; any other positive amount needs the VIP table. */
    fun isStakeAllowed(state: IncrementalGameState, stake: Long): Boolean =
        stake > 0L && stake <= state.balance && (stake in regularStakes || state.vipUnlocked)

    fun multiplyIncome(amount: Long, multiplier: Int): Long =
        safeMultiply(amount, multiplier.coerceAtLeast(1).toLong())

    fun isUpgradeOwned(state: IncrementalGameState, id: String): Boolean = when (id) {
        "double_click" -> state.hasDoubleClick
        "vip" -> state.vipUnlocked
        "jackpot" -> state.jackpotUpgrade
        "auto_tap_cat" -> state.autoTapCat
        "reinforced_piggy_bank" -> state.reinforcedPiggyBank
        "cashier24h" -> state.cashier24h
        "wholesale_discount" -> state.wholesaleDiscount
        "time_machine_diy" -> state.timeMachineDiy
        "loss_insurance" -> state.lossInsurance
        "lucky_coin" -> state.luckyCoin
        else -> false
    }

    fun producerIncomePerSecond(
        state: IncrementalGameState,
        spec: ProducerSpec,
        count: Int,
        incomeMultiplier: Int = 1
    ): Long {
        val baseIncome = safeMultiply(spec.incomePerSecond, count.coerceAtLeast(0).toLong())
        val cashierIncome = if (state.cashier24h) scale(baseIncome, 125, 100) else baseIncome
        return multiplyIncome(cashierIncome, incomeMultiplier)
    }

    fun passiveIncomePerSecond(owned: Map<String, Int>, state: IncrementalGameState): Long {
        val producerIncome = producers.fold(0L) { total, spec ->
            safeAdd(total, producerIncomePerSecond(state, spec, owned[spec.id] ?: 0))
        }
        val autoTapIncome = if (state.autoTapCat) baseClickReward(state) / 10 else 0L
        return safeAdd(producerIncome, autoTapIncome)
    }

    fun baseClickReward(state: IncrementalGameState): Long {
        var reward = IncrementalGameState.CLICK_INCOME
        if (state.hasDoubleClick) reward = safeMultiply(reward, 2)
        if (state.reinforcedPiggyBank) reward = scale(reward, 150, 100)
        if (state.luckyCoin) reward = safeAdd(reward, 10_000)
        return reward
    }

    fun clickReward(state: IncrementalGameState, incomeMultiplier: Int = 1): Long =
        multiplyIncome(baseClickReward(state), incomeMultiplier)

    fun producerCost(state: IncrementalGameState, spec: ProducerSpec, count: Int): Long {
        val cost = spec.costFor(count)
        return if (state.wholesaleDiscount) kotlin.math.ceil(cost.toDouble() * 0.85).toLong() else cost
    }

    fun accrue(
        state: IncrementalGameState,
        owned: Map<String, Int>,
        now: Long,
        incomeMultiplier: Int = 1
    ): Pair<IncrementalGameState, Long> {
        if (state.lastUpdatedAtMillis <= 0L) return state.copy(lastUpdatedAtMillis = now) to 0L
        val offlineCap = IncrementalGameState.OFFLINE_CAP_MS + if (state.timeMachineDiy) 2 * 60 * 60 * 1000L else 0L
        val elapsed = (now - state.lastUpdatedAtMillis).coerceAtLeast(0L).coerceAtMost(offlineCap)
        val seconds = elapsed / 1_000L
        val amount = multiplyIncome(safeMultiply(passiveIncomePerSecond(owned, state), seconds), incomeMultiplier)
        return state.copy(
            balance = safeAdd(state.balance, amount),
            totalEarned = safeAdd(state.totalEarned, amount),
            lastUpdatedAtMillis = now
        ) to amount
    }

    /** Longest pause between taps, in milliseconds, that still continues a tap combo. */
    const val COMBO_WINDOW_MS = 650L
    /** Every this-many combo taps pays a combo bonus. */
    const val COMBO_BONUS_INTERVAL = 50
    /** The combo bonus is worth this many tap rewards, on top of the tap itself. */
    const val COMBO_BONUS_CLICKS = 10L

    fun isComboBonus(combo: Int): Boolean = combo > 0 && combo % COMBO_BONUS_INTERVAL == 0

    fun comboBonusReward(state: IncrementalGameState, incomeMultiplier: Int = 1): Long =
        safeMultiply(clickReward(state, incomeMultiplier), COMBO_BONUS_CLICKS)

    /** Kejar Koin pays this many tap rewards for each coin caught. */
    const val COIN_RUSH_CLICKS = 10L

    /** A plain bonus coin on the Main screen pays this many tap rewards. */
    const val BONUS_COIN_CLICKS = 2L

    /** One plain bonus coin on Main: [BONUS_COIN_CLICKS] tap rewards, with the tap upgrades and the campus boost. */
    fun bonusCoinReward(state: IncrementalGameState, incomeMultiplier: Int = 1): Long =
        safeMultiply(clickReward(state, incomeMultiplier), BONUS_COIN_CLICKS)

    /** One coin of Kejar Koin: [COIN_RUSH_CLICKS] tap rewards, with the tap upgrades and the campus boost. */
    fun coinRushReward(state: IncrementalGameState, incomeMultiplier: Int = 1): Long =
        safeMultiply(clickReward(state, incomeMultiplier), COIN_RUSH_CLICKS)

    /** Pays one Kejar Koin coin. It is not a tap of the piggy bank, so [IncrementalGameState.manualClicks] stays. */
    fun collectRushCoin(state: IncrementalGameState, incomeMultiplier: Int = 1): IncrementalGameState =
        collectBonus(state, coinRushReward(state, incomeMultiplier))

    /** Adds a coin's [amount] to the balance and the lifetime total; it is not a tap, so no click is counted. */
    fun collectBonus(state: IncrementalGameState, amount: Long): IncrementalGameState = state.copy(
        balance = safeAdd(state.balance, amount.coerceAtLeast(0L)),
        totalEarned = safeAdd(state.totalEarned, amount.coerceAtLeast(0L))
    )

    // Bonus coins on the Main screen (the game's own names and numbers). A plain coin pays bonusCoinReward
    // (less than a Kejar Koin coin). A golden coin gives one of the GoldenBuff kinds. The two timed buffs live only in
    // memory: they never apply to gambling, Kejar Koin, offline income or the campus multiplier.

    /** LEMBUR: piggy-bank taps (and their combo bonus) pay this many times as much. */
    const val OVERTIME_TAP_MULTIPLIER = 5
    const val OVERTIME_MILLIS = 15_000L

    /** GAJIAN: recurring income pays this many times as much. */
    const val PAYDAY_PASSIVE_MULTIPLIER = 3
    const val PAYDAY_MILLIS = 30_000L

    /** REZEKI NOMPLOK pays this many seconds of recurring income at once... */
    const val WINDFALL_SECONDS = 60L
    /** ...but at least this many tap rewards, so it is worth something before the first business. */
    const val WINDFALL_MIN_CLICKS = 20L

    /** REZEKI NOMPLOK: a minute of recurring income, or 20 tap rewards if that is more (campus boost included). */
    fun windfallReward(state: IncrementalGameState, owned: Map<String, Int>, incomeMultiplier: Int = 1): Long {
        val minute = multiplyIncome(safeMultiply(passiveIncomePerSecond(owned, state), WINDFALL_SECONDS), incomeMultiplier)
        val floor = safeMultiply(clickReward(state, incomeMultiplier), WINDFALL_MIN_CLICKS)
        return maxOf(minute, floor)
    }

    /**
     * One tap of the piggy bank. With [comboBonus] the tap also pays [comboBonusReward];
     * it still counts as a single manual click.
     */
    fun click(state: IncrementalGameState, incomeMultiplier: Int = 1, comboBonus: Boolean = false): IncrementalGameState {
        val bonus = if (comboBonus) comboBonusReward(state, incomeMultiplier) else 0L
        val reward = safeAdd(clickReward(state, incomeMultiplier), bonus)
        return state.copy(
            balance = safeAdd(state.balance, reward),
            totalEarned = safeAdd(state.totalEarned, reward),
            manualClicks = safeAdd(state.manualClicks, 1)
        )
    }

    fun buyProducer(state: IncrementalGameState, owned: Map<String, Int>, id: String): Pair<IncrementalGameState, Map<String, Int>>? {
        val spec = producers.firstOrNull { it.id == id } ?: return null
        val count = owned[id] ?: 0
        val cost = producerCost(state, spec, count)
        if (state.balance < cost || count >= 100_000) return null
        val nextOwned = owned.toMutableMap().apply { this[id] = count + 1 }
        return state.copy(balance = state.balance - cost, totalSpent = safeAdd(state.totalSpent, cost)) to nextOwned
    }

    fun buyUpgrade(state: IncrementalGameState, id: String): IncrementalGameState? {
        val upgrade = upgrades.firstOrNull { it.id == id } ?: return null
        if (isUpgradeOwned(state, id) || state.balance < upgrade.cost) return null
        return state.copy(
            balance = state.balance - upgrade.cost,
            totalSpent = safeAdd(state.totalSpent, upgrade.cost),
            hasDoubleClick = state.hasDoubleClick || id == "double_click",
            vipUnlocked = state.vipUnlocked || id == "vip",
            jackpotUpgrade = state.jackpotUpgrade || id == "jackpot",
            autoTapCat = state.autoTapCat || id == "auto_tap_cat",
            reinforcedPiggyBank = state.reinforcedPiggyBank || id == "reinforced_piggy_bank",
            cashier24h = state.cashier24h || id == "cashier24h",
            wholesaleDiscount = state.wholesaleDiscount || id == "wholesale_discount",
            timeMachineDiy = state.timeMachineDiy || id == "time_machine_diy",
            lossInsurance = state.lossInsurance || id == "loss_insurance",
            luckyCoin = state.luckyCoin || id == "lucky_coin"
        )
    }

    fun gamble(
        state: IncrementalGameState,
        stake: Long,
        random: Double = Math.random(),
        incomeMultiplier: Int = 1
    ): Pair<IncrementalGameState, GambleResult>? {
        if (!isStakeAllowed(state, stake)) return null
        val scripted = state.scriptedWinsUsed < 2
        val outcome = when {
            scripted -> GambleOutcome.OPENING_BONUS
            random < if (state.jackpotUpgrade) 0.84 else 0.85 -> GambleOutcome.LOSS
            random < if (state.jackpotUpgrade) 0.98 else 0.99 -> GambleOutcome.WIN
            else -> GambleOutcome.JACKPOT
        }
        val basePayout = when (outcome) {
            GambleOutcome.OPENING_BONUS, GambleOutcome.WIN -> safeMultiply(stake, 2)
            GambleOutcome.JACKPOT -> safeMultiply(stake, 10)
            GambleOutcome.LOSS -> 0L
        }
        val insuranceRefund = if (basePayout == 0L && state.lossInsurance) stake / 4 else 0L
        val payout = multiplyIncome(safeAdd(basePayout, insuranceRefund), incomeMultiplier)
        val result = GambleResult(stake, payout, outcome, insured = insuranceRefund > 0L, scripted = scripted)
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
    private fun scale(amount: Long, numerator: Long, denominator: Long): Long = safeMultiply(amount, numerator) / denominator
}
