package com.example.data.repository

import com.example.data.local.entity.AnimeEntity
import com.example.data.local.entity.EpisodeBookmarkEntity
import com.example.data.local.entity.EpisodeEntity
import com.example.data.scanner.ParsedAnimeInfo
import com.example.data.scanner.ScannedVideoFile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateEpisodeCleanupTest {

  @Test
  fun `selectEpisodeToKeep prefers active scanned URI over inactive copy`() {
    val mediaCopy = EpisodeEntity(
      id = 1L,
      animeId = 10L,
      number = 1,
      fileUri = "content://media/external/video/media/10",
      fileName = "Ep01.mkv",
      folderPath = "storage/emulated/0/anime/frieren",
      lastPositionMs = 900_000L,
      isWatched = true
    )
    val safCopy = EpisodeEntity(
      id = 2L,
      animeId = 10L,
      number = 1,
      fileUri = "content://documents/tree/primary%3AAnime/document/ep01",
      fileName = "Ep01.mkv",
      folderPath = "anime/frieren",
      lastPositionMs = 0L,
      isWatched = false
    )

    val kept = selectEpisodeToKeep(
      group = listOf(mediaCopy, safCopy),
      activeScannedUris = setOf(safCopy.fileUri)
    )

    assertEquals(safCopy.id, kept.id)
  }

  @Test
  fun `mergeDuplicateEpisodeFields merges progress, watched flag, markers, and subtitle choice`() {
    val kept = EpisodeEntity(
      id = 2L,
      animeId = 10L,
      number = 1,
      fileUri = "content://saf/ep01",
      fileName = "Ep01.mkv",
      folderPath = "anime/frieren",
      durationMs = 1_440_000L,
      lastPositionMs = 120_000L,
      isWatched = false,
      subtitleUri = "content://saf/auto.srt",
      lastPlayedAt = 100L,
      introOutroChecked = false
    )
    val duplicate = EpisodeEntity(
      id = 1L,
      animeId = 10L,
      number = 1,
      fileUri = "content://media/ep01",
      fileName = "Ep01.mkv",
      folderPath = "storage/emulated/0/anime/frieren",
      durationMs = 1_445_000L,
      lastPositionMs = 1_300_000L,
      isWatched = true,
      subtitleUri = "content://custom/indo.ass",
      lastPlayedAt = 5_000L,
      introStartMs = 90_000L,
      introEndMs = 180_000L,
      outroStartMs = 1_320_000L,
      outroEndMs = 1_410_000L,
      introOutroSource = "manual",
      introOutroChecked = true
    )

    val merged = mergeDuplicateEpisodeFields(
      kept = kept,
      others = listOf(duplicate),
      resolvedSize = 420_000_000L
    )

    assertEquals(kept.id, merged.id)
    assertEquals(kept.fileUri, merged.fileUri)
    assertEquals(1_300_000L, merged.lastPositionMs)
    assertTrue(merged.isWatched)
    assertEquals(1_445_000L, merged.durationMs)
    assertEquals("content://custom/indo.ass", merged.subtitleUri)
    assertEquals(90_000L, merged.introStartMs)
    assertEquals(180_000L, merged.introEndMs)
    assertEquals(1_320_000L, merged.outroStartMs)
    assertEquals(1_410_000L, merged.outroEndMs)
    assertEquals("manual", merged.introOutroSource)
    assertTrue(merged.introOutroChecked)
    assertEquals(420_000_000L, merged.fileSize)
  }

  @Test
  fun `executeDuplicateEpisodeCleanup merges metadata, reassigns bookmarks before delete, recalculates counts, and marks done`() = runTest {
    val fileSize = 524_288_000L
    val safUri = "content://com.android.externalstorage.documents/tree/primary%3AAnime/document/ep01"
    val legacyMediaUri = "content://media/external/video/media/42"

    val animeStore = mutableMapOf(
      10L to AnimeEntity(id = 10L, title = "Frieren", episodeCount = 2, lastPlayedAt = 100L),
      20L to AnimeEntity(id = 20L, title = "Frieren Orphan", episodeCount = 1, lastPlayedAt = 9_999L)
    )
    val episodeStore = mutableMapOf(
      1L to EpisodeEntity(
        id = 1L,
        animeId = 20L,
        number = 1,
        fileUri = legacyMediaUri,
        fileName = "Frieren_01.mkv",
        folderPath = "storage/emulated/0/anime/frieren",
        durationMs = 1_440_000L,
        lastPositionMs = 850_000L,
        isWatched = true,
        subtitleUri = "content://subs/frieren_id.ass",
        lastPlayedAt = 9_999L,
        introStartMs = 85_000L,
        introEndMs = 175_000L,
        introOutroSource = "chapter",
        introOutroChecked = true,
        fileSize = 0L
      ),
      2L to EpisodeEntity(
        id = 2L,
        animeId = 10L,
        number = 1,
        fileUri = safUri,
        fileName = "frieren_01.mkv",
        folderPath = "anime/frieren",
        durationMs = 1_440_000L,
        lastPositionMs = 10_000L,
        isWatched = false,
        subtitleUri = null,
        lastPlayedAt = 100L,
        introOutroChecked = false,
        fileSize = 0L
      )
    )
    val bookmarkStore = mutableListOf(
      EpisodeBookmarkEntity(
        id = 100L,
        episodeId = 1L,
        animeId = 20L,
        episodeNumber = 1,
        positionMs = 420_000L,
        label = "Adegan pertarungan"
      )
    )
    var cleanupDone = false

    val scannedFiles = listOf(
      ScannedVideoFile(
        fileUri = safUri,
        fileName = "frieren_01.mkv",
        folderPath = "anime/frieren",
        parentFolderName = "frieren",
        durationMs = 1_440_000L,
        fileSize = fileSize,
        subtitleUri = null,
        parsedInfo = ParsedAnimeInfo(title = "Frieren", episodeNumber = 1)
      )
    )

    val removedCount = executeDuplicateEpisodeCleanup(
      scannedFiles = scannedFiles,
      loadAllEpisodes = { episodeStore.values.toList() },
      resolveFileSize = { uri -> if (uri == legacyMediaUri) fileSize else 0L },
      reassignBookmarks = { sourceEpisodeId, targetEpisodeId, targetAnimeId ->
        bookmarkStore.replaceAll { bm ->
          if (bm.episodeId == sourceEpisodeId) {
            bm.copy(episodeId = targetEpisodeId, animeId = targetAnimeId)
          } else {
            bm
          }
        }
      },
      updateEpisode = { episode -> episodeStore[episode.id] = episode },
      getAnimeById = { animeId -> animeStore[animeId] },
      updateAnimeLastPlayedAt = { animeId, timestamp ->
        animeStore[animeId]?.let { animeStore[animeId] = it.copy(lastPlayedAt = timestamp) }
      },
      deleteEpisodesByIds = { ids ->
        ids.forEach { episodeStore.remove(it) }
        // Simulate Room FK ON DELETE CASCADE to prove bookmarks were reassigned BEFORE deletion
        bookmarkStore.removeAll { it.episodeId in ids }
      },
      deleteEmptyAnime = {
        val activeAnimeIds = episodeStore.values.map { it.animeId }.toSet()
        animeStore.keys.retainAll(activeAnimeIds)
      },
      recalculateAllEpisodeCounts = {
        animeStore.keys.forEach { id ->
          val count = episodeStore.values.count { it.animeId == id }
          animeStore[id]?.let { animeStore[id] = it.copy(episodeCount = count) }
        }
      },
      markCleanupDone = { cleanupDone = true }
    )

    assertEquals(1, removedCount)
    assertEquals(1, episodeStore.size)
    val survivor = episodeStore.getValue(2L)
    assertEquals(safUri, survivor.fileUri)
    assertEquals(850_000L, survivor.lastPositionMs)
    assertTrue(survivor.isWatched)
    assertEquals("content://subs/frieren_id.ass", survivor.subtitleUri)
    assertEquals(85_000L, survivor.introStartMs)
    assertEquals(175_000L, survivor.introEndMs)
    assertEquals("chapter", survivor.introOutroSource)
    assertEquals(fileSize, survivor.fileSize)

    assertEquals(1, bookmarkStore.size)
    assertEquals(2L, bookmarkStore.first().episodeId)
    assertEquals(10L, bookmarkStore.first().animeId)
    assertEquals("Adegan pertarungan", bookmarkStore.first().label)

    assertEquals(setOf(10L), animeStore.keys)
    assertEquals(1, animeStore.getValue(10L).episodeCount)
    assertEquals(9_999L, animeStore.getValue(10L).lastPlayedAt)
    assertTrue(cleanupDone)
  }

  @Test
  fun `executeDuplicateEpisodeCleanup does not merge episodes with different parent folders or sizes`() = runTest {
    val ep1 = EpisodeEntity(
      id = 1L,
      animeId = 10L,
      number = 1,
      fileUri = "content://saf/s1/01.mkv",
      fileName = "01.mkv",
      folderPath = "anime/frieren/season 1",
      fileSize = 300_000_000L
    )
    val ep2 = EpisodeEntity(
      id = 2L,
      animeId = 11L,
      number = 1,
      fileUri = "content://saf/s2/01.mkv",
      fileName = "01.mkv",
      folderPath = "anime/frieren/season 2",
      fileSize = 300_000_000L
    )
    val ep3 = EpisodeEntity(
      id = 3L,
      animeId = 10L,
      number = 1,
      fileUri = "content://saf/s1/01_reencode.mkv",
      fileName = "01.mkv",
      folderPath = "other/season 1",
      fileSize = 450_000_000L
    )
    val episodeStore = mutableMapOf(1L to ep1, 2L to ep2, 3L to ep3)
    var cleanupDone = false

    val removedCount = executeDuplicateEpisodeCleanup(
      scannedFiles = emptyList(),
      loadAllEpisodes = { episodeStore.values.toList() },
      resolveFileSize = { 0L },
      reassignBookmarks = { _, _, _ -> },
      updateEpisode = { episodeStore[it.id] = it },
      getAnimeById = { null },
      updateAnimeLastPlayedAt = { _, _ -> },
      deleteEpisodesByIds = { ids -> ids.forEach { episodeStore.remove(it) } },
      deleteEmptyAnime = {},
      recalculateAllEpisodeCounts = {},
      markCleanupDone = { cleanupDone = true }
    )

    assertEquals(0, removedCount)
    assertEquals(3, episodeStore.size)
    assertTrue(cleanupDone)
  }
}
