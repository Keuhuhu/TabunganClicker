package com.example.tabunganpintar.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What is currently saved in Room, as shown on the Rekor screen. */
data class SavedProgress(val balance: Long, val producerUnits: Int, val savedAtMillis: Long)

class GameRepository(private val dao: GameDao) {
    suspend fun loadSession(): SessionEntity? = dao.getActiveSession()
    suspend fun saveSession(session: SessionEntity) = dao.saveSession(session)
    suspend fun loadMonthRecords(): List<MonthRecordEntity> = dao.getMonthRecords()
    suspend fun completeFirstMonth(record: MonthRecordEntity, session: SessionEntity) =
        dao.completeFirstMonth(record, session)
    suspend fun loadIncrementalState() = dao.getIncrementalState()
    suspend fun loadProducers() = dao.getProducers()
    suspend fun saveIncrementalState(state: IncrementalStateEntity) = dao.saveIncrementalState(state)
    suspend fun saveIncrementalGame(state: IncrementalStateEntity, producers: List<ProducerEntity>) =
        dao.saveIncrementalGame(state, producers)

    suspend fun loadPets() = dao.getPets()
    suspend fun saveGacha(state: IncrementalStateEntity, pets: List<PetEntity>) = dao.saveGacha(state, pets)

    /**
     * Saved progress as a Flow: combines the two Room Flows and emits whenever either table changes.
     * Emits nothing until the first save exists.
     */
    fun observeSavedProgress(): Flow<SavedProgress?> =
        combine(dao.observeIncrementalState(), dao.observeProducerUnitTotal()) { state, units ->
            state?.let { SavedProgress(it.balance, units, it.lastUpdatedAtMillis) }
        }.distinctUntilChanged()
}
