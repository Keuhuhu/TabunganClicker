package com.example.tabunganpintar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM active_session WHERE id = 1 LIMIT 1")
    suspend fun getActiveSession(): SessionEntity?

    @Upsert
    suspend fun saveSession(session: SessionEntity)

    @Query("SELECT * FROM month_records ORDER BY completedAtMillis DESC")
    suspend fun getMonthRecords(): List<MonthRecordEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMonthRecord(record: MonthRecordEntity)

    @Transaction
    suspend fun completeFirstMonth(record: MonthRecordEntity, session: SessionEntity) {
        insertMonthRecord(record)
        saveSession(session)
    }

    @Query("SELECT * FROM incremental_state WHERE id = 1 LIMIT 1")
    suspend fun getIncrementalState(): IncrementalStateEntity?

    @Upsert
    suspend fun saveIncrementalState(state: IncrementalStateEntity)

    /**
     * Same row as [getIncrementalState], but as a Flow: Room emits it again after every write to
     * incremental_state, so a screen that collects it always shows what is actually saved.
     */
    @Query("SELECT * FROM incremental_state WHERE id = 1 LIMIT 1")
    fun observeIncrementalState(): Flow<IncrementalStateEntity?>

    /** Total business units saved in producer_counts; re-emitted after every write to that table. */
    @Query("SELECT COALESCE(SUM(count), 0) FROM producer_counts")
    fun observeProducerUnitTotal(): Flow<Int>

    @Query("SELECT * FROM producer_counts")
    suspend fun getProducers(): List<ProducerEntity>

    @Query("DELETE FROM producer_counts")
    suspend fun clearProducers()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducers(producers: List<ProducerEntity>)

    @Transaction
    suspend fun saveIncrementalGame(state: IncrementalStateEntity, producers: List<ProducerEntity>) {
        saveIncrementalState(state)
        clearProducers()
        if (producers.isNotEmpty()) insertProducers(producers)
    }

    @Query("SELECT * FROM pets")
    suspend fun getPets(): List<PetEntity>

    @Upsert
    suspend fun savePets(pets: List<PetEntity>)

    /** A gacha pull: the paid balance and the pets it gave are saved together or not at all. */
    @Transaction
    suspend fun saveGacha(state: IncrementalStateEntity, pets: List<PetEntity>) {
        saveIncrementalState(state)
        savePets(pets)
    }
}
