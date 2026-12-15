package com.example.tabunganpintar

import android.content.Context
import androidx.annotation.StringRes

/**
 * Player-facing names and texts for catalog items and gacha pets, from string resources so they
 * follow the chosen language (res/values or res/values-en). The game rules in [IncrementalGame] keep
 * working with stable IDs and enums and never depend on this text.
 */
internal object CatalogText {
    @StringRes
    private fun producerName(id: String): Int = when (id) {
        "freelance" -> R.string.producer_freelance
        "small_business" -> R.string.producer_small_business
        "store" -> R.string.producer_store
        "company" -> R.string.producer_company
        "instant_noodles" -> R.string.producer_instant_noodles
        "shoe_laundry" -> R.string.producer_shoe_laundry
        "campus_mart" -> R.string.producer_campus_mart
        "boarding_house" -> R.string.producer_boarding_house
        "banking_company" -> R.string.producer_banking_company
        "coal_mine" -> R.string.producer_coal_mine
        "oil_refinery" -> R.string.producer_oil_refinery
        "cargo_fleet" -> R.string.producer_cargo_fleet
        "money_empire" -> R.string.producer_money_empire
        "asteroid_mining" -> R.string.producer_asteroid_mining
        "time_machine" -> R.string.producer_time_machine
        else -> 0
    }

    /** Name and description resources of an upgrade. */
    private fun upgradeTexts(id: String): Pair<Int, Int> = when (id) {
        "double_click" -> R.string.upgrade_double_click to R.string.upgrade_double_click_desc
        "vip" -> R.string.upgrade_vip to R.string.upgrade_vip_desc
        "jackpot" -> R.string.upgrade_jackpot to R.string.upgrade_jackpot_desc
        "auto_tap_cat" -> R.string.upgrade_auto_tap_cat to R.string.upgrade_auto_tap_cat_desc
        "reinforced_piggy_bank" -> R.string.upgrade_reinforced_piggy_bank to R.string.upgrade_reinforced_piggy_bank_desc
        "cashier24h" -> R.string.upgrade_cashier24h to R.string.upgrade_cashier24h_desc
        "wholesale_discount" -> R.string.upgrade_wholesale_discount to R.string.upgrade_wholesale_discount_desc
        "time_machine_diy" -> R.string.upgrade_time_machine_diy to R.string.upgrade_time_machine_diy_desc
        "loss_insurance" -> R.string.upgrade_loss_insurance to R.string.upgrade_loss_insurance_desc
        "lucky_coin" -> R.string.upgrade_lucky_coin to R.string.upgrade_lucky_coin_desc
        else -> 0 to 0
    }

    fun name(context: Context, spec: ProducerSpec): String =
        producerName(spec.id).let { if (it != 0) context.getString(it) else spec.name }

    fun name(context: Context, spec: UpgradeSpec): String =
        upgradeTexts(spec.id).first.let { if (it != 0) context.getString(it) else spec.name }

    fun description(context: Context, spec: UpgradeSpec): String =
        upgradeTexts(spec.id).second.let { if (it != 0) context.getString(it) else spec.description }

    @StringRes
    fun species(petId: String): Int = when (petId) {
        "kapas" -> R.string.pet_kapas_species
        "mizu" -> R.string.pet_mizu_species
        "lili" -> R.string.pet_lili_species
        "sora" -> R.string.pet_sora_species
        else -> R.string.pet_zamrud_species
    }

    @StringRes
    fun petName(petId: String): Int = when (petId) {
        "kapas" -> R.string.pet_kapas
        "mizu" -> R.string.pet_mizu
        "lili" -> R.string.pet_lili
        "sora" -> R.string.pet_sora
        else -> R.string.pet_zamrud
    }

    @StringRes
    fun rarity(rarity: PetRarity): Int = when (rarity) {
        PetRarity.COMMON -> R.string.rarity_common
        PetRarity.RARE -> R.string.rarity_rare
        PetRarity.EPIC -> R.string.rarity_epic
        PetRarity.LEGENDARY -> R.string.rarity_legendary
    }

    /** A companion's bonus, e.g. "Ketukan +20% • Usaha +20%". */
    fun bonus(context: Context, tap: Int, income: Int, separator: String = " • "): String = listOfNotNull(
        if (tap > 0) context.getString(R.string.pet_bonus_tap, tap) else null,
        if (income > 0) context.getString(R.string.pet_bonus_income, income) else null
    ).joinToString(separator)
}
