package com.example.tabunganpintar

/** Pet rarity, from most to least common; the order is also the order of the reveal's color steps. */
enum class PetRarity { COMMON, RARE, EPIC, LEGENDARY }

/**
 * One pet of the gacha. The bonuses are percent on top of taps and business income while the pet is the
 * companion; both double once its human form is open. Names and texts live in string resources.
 */
data class PetSpec(val id: String, val rarity: PetRarity, val tapBonus: Int, val incomeBonus: Int)

/** One pulled pet: [copies] after this pull, and what the pull did. [refund] is paid for a spare copy. */
data class PetPull(
    val petId: String,
    val copies: Int,
    val isNew: Boolean,
    val unlockedHuman: Boolean,
    val refund: Long
)

/**
 * The pet gacha's rules. Everything is paid with the game's virtual Rupiah. The campus boost and the
 * bonus-coin buffs never touch it, and a refund is not income, so it does not raise the Rekor Online score.
 */
object Pets {
    /** Ids are stored in Room and name the drawables, so they must never change. */
    val all = listOf(
        PetSpec("kapas", PetRarity.COMMON, tapBonus = 10, incomeBonus = 0),
        PetSpec("mizu", PetRarity.RARE, tapBonus = 0, incomeBonus = 5),
        PetSpec("lili", PetRarity.RARE, tapBonus = 5, incomeBonus = 5),
        PetSpec("sora", PetRarity.EPIC, tapBonus = 10, incomeBonus = 10),
        PetSpec("zamrud", PetRarity.LEGENDARY, tapBonus = 25, incomeBonus = 25)
    )
    private val byId = all.associateBy { it.id }

    const val PULL_COST = 5_000_000L
    const val MULTI_PULL = 10
    /** This many copies of a pet open its human form; every copy after that is refunded in part. */
    const val HUMAN_COPIES = 3
    /** A Legendary comes at the latest on this pull, counted from the last one. */
    const val LEGENDARY_GUARANTEE = 40

    fun find(id: String?): PetSpec? = id?.let { byId[it] }

    fun isHuman(state: IncrementalGameState, id: String): Boolean = (state.pets[id] ?: 0) >= HUMAN_COPIES

    /** Chance of [rarity] in percent; Jimat Keberuntungan moves 3 points from Common to Legendary. */
    fun chance(state: IncrementalGameState, rarity: PetRarity): Int {
        val charm = if (state.jackpotUpgrade) 3 else 0
        return when (rarity) {
            PetRarity.COMMON -> 60 - charm
            PetRarity.RARE -> 27
            PetRarity.EPIC -> 10
            PetRarity.LEGENDARY -> 3 + charm
        }
    }

    /** Pulls left until a Legendary is certain, the certain one included (1 = the next pull). */
    fun pullsToGuarantee(state: IncrementalGameState): Int =
        (LEGENDARY_GUARANTEE - state.pullsSinceLegendary).coerceIn(1, LEGENDARY_GUARANTEE)

    /** The very first single pull is free. */
    fun cost(state: IncrementalGameState, count: Int): Long =
        if (count == 1 && state.pets.isEmpty()) 0L else PULL_COST * count

    fun canPull(state: IncrementalGameState, count: Int): Boolean =
        (count == 1 || (count == MULTI_PULL && state.vipUnlocked)) && state.balance >= cost(state, count)

    /** Percent bonus of [spec] on taps and on business income, doubled in human form. */
    fun tapBonus(state: IncrementalGameState, spec: PetSpec): Int = spec.tapBonus * if (isHuman(state, spec.id)) 2 else 1
    fun incomeBonus(state: IncrementalGameState, spec: PetSpec): Int = spec.incomeBonus * if (isHuman(state, spec.id)) 2 else 1

    /** What the companion makes of taps and business income, in percent (100 = no change). */
    fun tapPercent(state: IncrementalGameState): Long = 100L + (find(state.activePet)?.let { tapBonus(state, it) } ?: 0)
    fun incomePercent(state: IncrementalGameState): Long = 100L + (find(state.activePet)?.let { incomeBonus(state, it) } ?: 0)

    /**
     * Pays for [count] pulls and draws them; null when they cannot be paid or 10× is still locked. Each draw
     * takes two numbers from [random]: the rarity, then the pet within it. The first pet becomes the companion.
     */
    fun pull(
        state: IncrementalGameState,
        count: Int,
        random: () -> Double = Math::random
    ): Pair<IncrementalGameState, List<PetPull>>? {
        if (!canPull(state, count)) return null
        val cost = cost(state, count)
        val owned = state.pets.toMutableMap()
        var sinceLegendary = state.pullsSinceLegendary
        val pulls = List(count) {
            val rarity = if (sinceLegendary >= LEGENDARY_GUARANTEE - 1) PetRarity.LEGENDARY else draw(state, random())
            sinceLegendary = if (rarity == PetRarity.LEGENDARY) 0 else sinceLegendary + 1
            val pool = all.filter { it.rarity == rarity }
            val pet = pool[(random() * pool.size).toInt().coerceIn(pool.indices)]
            val copies = (owned[pet.id] ?: 0) + 1
            owned[pet.id] = copies
            PetPull(
                petId = pet.id,
                copies = copies,
                isNew = copies == 1,
                unlockedHuman = copies == HUMAN_COPIES,
                refund = if (copies > HUMAN_COPIES) PULL_COST * refundPercent(state) / 100 else 0L
            )
        }
        val refund = pulls.sumOf { it.refund }
        return state.copy(
            balance = IncrementalGame.safeAdd(state.balance - cost, refund),
            totalSpent = IncrementalGame.safeAdd(state.totalSpent, cost),
            gachaPulls = state.gachaPulls + count,
            gachaSpent = IncrementalGame.safeAdd(state.gachaSpent, cost - refund),
            pullsSinceLegendary = sinceLegendary,
            pets = owned,
            activePet = state.activePet ?: pulls.first().petId.takeIf { state.pets.isEmpty() }
        ) to pulls
    }

    /** Share of the price returned for a spare copy; Asuransi Duplikat doubles it. */
    fun refundPercent(state: IncrementalGameState): Int = if (state.lossInsurance) 50 else 25

    private fun draw(state: IncrementalGameState, random: Double): PetRarity {
        var left = random * 100
        for (rarity in PetRarity.entries.reversed()) {
            left -= chance(state, rarity)
            if (left < 0) return rarity
        }
        return PetRarity.COMMON
    }
}
