package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PasteDao {
    @Query("SELECT * FROM pastes ORDER BY lastAccessedAtMillis DESC, createdAtSeconds DESC")
    fun observeAllPastes(): Flow<List<PasteEntity>>

    @Query("SELECT * FROM pastes WHERE pasteKey = :pasteKey LIMIT 1")
    fun observePaste(pasteKey: String): Flow<PasteEntity?>

    @Query("SELECT * FROM pastes WHERE pasteKey = :pasteKey LIMIT 1")
    suspend fun getPasteByKey(pasteKey: String): PasteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaste(paste: PasteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPastes(pastes: List<PasteEntity>)

    @Query("UPDATE pastes SET content = :content, sizeBytes = :sizeBytes, lastAccessedAtMillis = :accessedAt WHERE pasteKey = :pasteKey")
    suspend fun updatePasteContent(pasteKey: String, content: String, sizeBytes: Long, accessedAt: Long)

    @Query("UPDATE pastes SET isFavorite = :isFavorite WHERE pasteKey = :pasteKey")
    suspend fun setFavorite(pasteKey: String, isFavorite: Boolean)

    @Query("DELETE FROM pastes WHERE pasteKey = :pasteKey")
    suspend fun deleteByKey(pasteKey: String)

    @Query("DELETE FROM pastes WHERE isOwnedByUser = 1")
    suspend fun clearOwnedFlagsOrPastes()
}
