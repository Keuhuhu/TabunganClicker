package com.example.tabunganpintar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SessionEntity::class, MonthRecordEntity::class, IncrementalStateEntity::class, ProducerEntity::class],
    version = 4,
    exportSchema = false
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile private var instance: GameDatabase? = null

        fun get(context: Context): GameDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                GameDatabase::class.java,
                "tabungan_pintar.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { instance = it }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS incremental_state (
                    id INTEGER NOT NULL, balance INTEGER NOT NULL, totalEarned INTEGER NOT NULL,
                    totalSpent INTEGER NOT NULL, manualClicks INTEGER NOT NULL, gambleSpins INTEGER NOT NULL,
                    gambleStake INTEGER NOT NULL, gamblePayout INTEGER NOT NULL, scriptedWinsUsed INTEGER NOT NULL,
                    hasDoubleClick INTEGER NOT NULL, vipUnlocked INTEGER NOT NULL, jackpotUpgrade INTEGER NOT NULL,
                    lastUpdatedAtMillis INTEGER NOT NULL, PRIMARY KEY(id))""")
                db.execSQL("CREATE TABLE IF NOT EXISTS producer_counts (producerId TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY(producerId))")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE incremental_state ADD COLUMN lastLocationBonusAtMillis INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE incremental_state ADD COLUMN autoTapCat INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE incremental_state ADD COLUMN reinforcedPiggyBank INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE incremental_state ADD COLUMN cashier24h INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE incremental_state ADD COLUMN wholesaleDiscount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE incremental_state ADD COLUMN timeMachineDiy INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE incremental_state ADD COLUMN lossInsurance INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE incremental_state ADD COLUMN luckyCoin INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
