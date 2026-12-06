package com.example.tabunganpintar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Pencapaian (Praktek 13, like KataDao): the list is a Flow, so the screen follows every unlock by itself;
 * the search is a one-off suspend LIKE query, run when the search text changes.
 */
@Dao
interface AchievementDao {
    /** Adds catalog entries this database does not have yet; existing rows keep their unlock time. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(rows: List<AchievementEntity>)

    @Query("UPDATE achievements SET title = :title, sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateText(id: String, title: String, sortOrder: Int)

    /** Makes the table match the catalog: new entries added, titles in the current language. */
    @Transaction
    suspend fun sync(rows: List<AchievementEntity>) {
        insertMissing(rows)
        rows.forEach { updateText(it.id, it.title, it.sortOrder) }
    }

    /** Returns 1 when this call unlocked it, 0 when it was already unlocked (or is unknown). */
    @Query("UPDATE achievements SET unlockedAtMillis = :atMillis WHERE id = :id AND unlockedAtMillis IS NULL")
    suspend fun unlock(id: String, atMillis: Long): Int

    @Query("SELECT id FROM achievements WHERE unlockedAtMillis IS NOT NULL")
    suspend fun unlockedIds(): List<String>

    @Query("SELECT * FROM achievements ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<AchievementEntity>>

    /** [pattern] is a LIKE pattern whose own %, _ and \ are escaped with a backslash. */
    @Query("SELECT * FROM achievements WHERE title LIKE :pattern ESCAPE '\\' ORDER BY sortOrder ASC")
    suspend fun search(pattern: String): List<AchievementEntity>
}
