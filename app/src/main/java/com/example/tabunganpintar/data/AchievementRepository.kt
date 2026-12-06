package com.example.tabunganpintar.data

import kotlinx.coroutines.flow.Flow

/** Pencapaian's access to Room. Achievements stay on this device: they are not part of Rekor Online. */
class AchievementRepository(private val dao: AchievementDao) {
    suspend fun sync(rows: List<AchievementEntity>) = dao.sync(rows)

    suspend fun unlockedIds(): Set<String> = dao.unlockedIds().toSet()

    /** True when this call unlocked it. */
    suspend fun unlock(id: String, atMillis: Long = System.currentTimeMillis()): Boolean = dao.unlock(id, atMillis) == 1

    fun observeAll(): Flow<List<AchievementEntity>> = dao.observeAll()

    /**
     * Achievements whose title (in the language in use) contains [query]; case-insensitive for Latin
     * letters, as SQLite's LIKE is. The player's own % and _ are matched literally instead of as wildcards.
     */
    suspend fun search(query: String): List<AchievementEntity> {
        val escaped = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return dao.search("%$escaped%")
    }
}
