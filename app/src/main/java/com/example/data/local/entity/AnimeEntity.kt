package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "anime",
  indices = [Index(value = ["title"], unique = true)]
)
data class AnimeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val coverUri: String? = null,
  val episodeCount: Int = 0,
  val genre: String = "Anime",
  val releaseYear: Int? = null,
  val lastPlayedAt: Long = 0L,
  val synopsis: String = "",
  val releaseDate: String = "",
  val customCoverUri: String? = null,
  val isUserEdited: Boolean = false,
  val malId: Int? = null,
  val malScore: Double? = null,
  val malStatus: String = "watching",
  val malUserScore: Int? = null,
  val isFavorite: Boolean = false,
  val malLookupDone: Boolean = false,
  val playbackSpeed: Float? = null,
  val malEpisodesWatched: Int? = null,
  val malLastSyncedHash: String = ""
) {
  val effectiveCoverUri: String?
    get() = customCoverUri?.takeIf { it.isNotBlank() } ?: coverUri

  val posterDisplayUri: String?
    get() {
      val explicitCustom = customCoverUri?.takeIf { it.isNotBlank() }
      if (explicitCustom != null) return explicitCustom
      val candidate = coverUri?.takeIf { it.isNotBlank() } ?: return null
      val isImageOrHttp = candidate.startsWith("http", ignoreCase = true) ||
        candidate.contains("/covers/", ignoreCase = true) ||
        candidate.endsWith(".jpg", ignoreCase = true) ||
        candidate.endsWith(".jpeg", ignoreCase = true) ||
        candidate.endsWith(".png", ignoreCase = true) ||
        candidate.endsWith(".webp", ignoreCase = true)
      return if (isImageOrHttp) candidate else null
    }
}
