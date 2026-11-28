package com.example.ui.home

import com.example.data.local.entity.AnimeEntity
import com.example.data.local.entity.AnimeWithStats
import com.example.ui.components.derivePosterAccentColor
import com.example.ui.components.extractPosterInitials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryUiHelpersTest {

  @Test
  fun extractPosterInitials_handlesSingleAndMultiWordTitles() {
    assertEquals("FB", extractPosterInitials("Frieren: Beyond Journey"))
    assertEquals("NA", extractPosterInitials("Naruto"))
    assertEquals("SX", extractPosterInitials("spy_x_family"))
    assertEquals("A", extractPosterInitials("   "))
  }

  @Test
  fun derivePosterAccentColor_isDeterministicAndCaseInsensitive() {
    val first = derivePosterAccentColor("Frieren")
    val second = derivePosterAccentColor("  frieren  ")
    assertEquals(first, second)
  }

  @Test
  fun posterDisplayUri_hidesAutoScannedVideoUriUnlessExplicitCustomCover() {
    val autoScannedVideo = AnimeEntity(
      id = 1L,
      title = "Local Anime",
      coverUri = "content://media/external/video/media/42"
    )
    assertNull(autoScannedVideo.posterDisplayUri)

    val malLinked = AnimeEntity(
      id = 2L,
      title = "MAL Anime",
      coverUri = "https://cdn.myanimelist.net/images/anime/1.jpg"
    )
    assertEquals("https://cdn.myanimelist.net/images/anime/1.jpg", malLinked.posterDisplayUri)

    val explicitVideoFrame = AnimeEntity(
      id = 3L,
      title = "Frame Chosen Anime",
      coverUri = "content://media/external/video/media/99",
      customCoverUri = "content://media/external/video/media/99"
    )
    assertEquals("content://media/external/video/media/99", explicitVideoFrame.posterDisplayUri)
  }

  @Test
  fun deriveWatchStatusBreakdown_mapsProgressCounts() {
    val library = listOf(
      AnimeWithStats(AnimeEntity(id = 1L, title = "A", episodeCount = 12), watchedCount = 0),
      AnimeWithStats(AnimeEntity(id = 2L, title = "B", episodeCount = 12), watchedCount = 4),
      AnimeWithStats(AnimeEntity(id = 3L, title = "C", episodeCount = 12), watchedCount = 12),
      AnimeWithStats(AnimeEntity(id = 4L, title = "D", episodeCount = 24), watchedCount = 1)
    )
    val breakdown = deriveWatchStatusBreakdown(library)
    assertEquals(1, breakdown["plan_to_watch"])
    assertEquals(2, breakdown["watching"])
    assertEquals(1, breakdown["completed"])
  }
}
