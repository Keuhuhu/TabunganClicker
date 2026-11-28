package com.example.tabunganpintar.data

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
}
