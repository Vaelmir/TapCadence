package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TapDao {
  @Query("SELECT * FROM tap_presets ORDER BY isFavorite DESC, updatedAt DESC")
  fun observePresets(): Flow<List<TapPresetEntity>>

  @Query("SELECT COUNT(*) FROM tap_presets")
  suspend fun countPresets(): Int

  @Query("SELECT name FROM tap_presets")
  suspend fun getAllPresetNames(): List<String>

  @Query("SELECT * FROM tap_presets WHERE id = :id LIMIT 1")
  suspend fun getPresetById(id: Long): TapPresetEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPreset(entity: TapPresetEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPresets(entities: List<TapPresetEntity>)

  @Update
  suspend fun updatePreset(entity: TapPresetEntity)

  @Query("DELETE FROM tap_presets WHERE id = :id")
  suspend fun deletePresetById(id: Long)

  @Query("SELECT * FROM tap_sessions ORDER BY createdAt DESC LIMIT 50")
  fun observeSessions(): Flow<List<TapSessionEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSession(entity: TapSessionEntity): Long

  @Query("DELETE FROM tap_sessions")
  suspend fun clearSessions()
}
