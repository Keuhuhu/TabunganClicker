package com.example.tabunganpintar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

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
}
