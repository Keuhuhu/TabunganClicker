package com.example.tabunganpintar.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "active_session")
data class SessionEntity(
    @PrimaryKey val id: Int = 1,
    val sessionId: String,
    val phase: String,
    val month: Int,
    val currentDay: Int,
    val dayRemainingMs: Long,
    val cash: Long,
    val savings: Long,
    val quizIndex: Int,
    val quizScore: Int,
    val selectedAnswer: Int?,
    val clickIncome: Long,
    val clicksThisMonth: Int,
    val incomeThisMonth: Long,
    val needsThisMonth: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "month_records",
    indices = [Index(value = ["sessionId", "month"], unique = true)]
)
data class MonthRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val month: Int,
    val quizScore: Int,
    val income: Long,
    val needs: Long,
    val clickIncome: Long,
    val clicks: Int,
    val saved: Long,
    val savingsAfter: Long,
    val cashAfter: Long,
    val deficitLoanPrincipal: Long,
    val deficitLoanTotal: Long,
    val completedAtMillis: Long
)

@Entity(tableName = "incremental_state")
data class IncrementalStateEntity(
    @PrimaryKey val id: Int = 1,
    val balance: Long,
    val totalEarned: Long,
    val totalSpent: Long,
    val manualClicks: Long,
    val gambleSpins: Long,
    val gambleStake: Long,
    val gamblePayout: Long,
    val scriptedWinsUsed: Int,
    val hasDoubleClick: Boolean,
    val vipUnlocked: Boolean,
    val jackpotUpgrade: Boolean,
    val lastUpdatedAtMillis: Long,
    @ColumnInfo(defaultValue = "0") val lastLocationBonusAtMillis: Long = 0,
    @ColumnInfo(defaultValue = "0") val autoTapCat: Boolean = false,
    @ColumnInfo(defaultValue = "0") val reinforcedPiggyBank: Boolean = false,
    @ColumnInfo(defaultValue = "0") val cashier24h: Boolean = false,
    @ColumnInfo(defaultValue = "0") val wholesaleDiscount: Boolean = false,
    @ColumnInfo(defaultValue = "0") val timeMachineDiy: Boolean = false,
    @ColumnInfo(defaultValue = "0") val lossInsurance: Boolean = false,
    @ColumnInfo(defaultValue = "0") val luckyCoin: Boolean = false,
    @ColumnInfo(defaultValue = "0") val gachaPulls: Long = 0,
    @ColumnInfo(defaultValue = "0") val gachaSpent: Long = 0,
    @ColumnInfo(defaultValue = "0") val pullsSinceLegendary: Int = 0,
    val activePet: String? = null
)

@Entity(tableName = "producer_counts")
data class ProducerEntity(
    @PrimaryKey val producerId: String,
    val count: Int
)

/** Copies owned of one gacha pet; the catalog lives in code (Pets.kt). */
@Entity(tableName = "pets")
data class PetEntity(
    @PrimaryKey val petId: String,
    val copies: Int
)

/**
 * One achievement of Pencapaian (Praktek 13). The catalog lives in code (Achievements.kt); this row keeps
 * when it was unlocked (null while locked) and its title in the language in use, which is the column the
 * LIKE search reads. Titles are refreshed from the string resources every time the game starts.
 */
@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val sortOrder: Int,
    val title: String,
    val unlockedAtMillis: Long?
)
