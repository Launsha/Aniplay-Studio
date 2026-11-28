package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.MalSyncQueueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MalSyncQueueDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: MalSyncQueueEntity)

  @Query("SELECT * FROM mal_sync_queue ORDER BY updatedAt ASC")
  suspend fun getAllPending(): List<MalSyncQueueEntity>

  @Query("SELECT COUNT(*) FROM mal_sync_queue")
  fun observePendingCount(): Flow<Int>

  @Query("DELETE FROM mal_sync_queue WHERE animeId = :animeId")
  suspend fun deleteByAnimeId(animeId: Long)

  @Query("DELETE FROM mal_sync_queue")
  suspend fun clearAll()
}
