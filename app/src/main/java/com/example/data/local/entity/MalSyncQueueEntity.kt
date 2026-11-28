package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mal_sync_queue")
data class MalSyncQueueEntity(
  @PrimaryKey val animeId: Long,
  val malId: Int,
  val status: String,
  val score: Int?,
  val numWatchedEpisodes: Int,
  val updatedAt: Long,
  val retryCount: Int = 0,
  val lastError: String? = null
)
