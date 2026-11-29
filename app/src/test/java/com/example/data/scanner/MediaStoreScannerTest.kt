package com.example.data.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MediaStoreScannerTest {

  @Test
  fun `buildVolumeAwareFolderKey handles primary storage root and subfolders`() {
    assertEquals("", MediaStoreScanner.buildVolumeAwareFolderKey("primary:"))
    assertEquals("anime/frieren", MediaStoreScanner.buildVolumeAwareFolderKey("primary:Anime/Frieren"))
    assertEquals("anime/frieren", MediaStoreScanner.buildVolumeAwareFolderKey("PRIMARY:/Anime/Frieren/"))
  }

  @Test
  fun `buildVolumeAwareFolderKey handles sd card root and subfolders`() {
    assertEquals("sd_1a2b-3c4d", MediaStoreScanner.buildVolumeAwareFolderKey("1A2B-3C4D:"))
    assertEquals(
      "sd_1a2b-3c4d/anime/frieren",
      MediaStoreScanner.buildVolumeAwareFolderKey("1A2B-3C4D:Anime/Frieren")
    )
  }

  @Test
  fun `buildVolumeAwareFolderKey avoids collision between internal and sd card folders with same name`() {
    val internalKey = MediaStoreScanner.buildVolumeAwareFolderKey("primary:Anime")
    val sdCardKey = MediaStoreScanner.buildVolumeAwareFolderKey("1A2B-3C4D:Anime")
    assertNotEquals(internalKey, sdCardKey)
    assertEquals("anime", internalKey)
    assertEquals("sd_1a2b-3c4d/anime", sdCardKey)
  }

  @Test
  fun `extractParentFolderName normalizes Android 8 MediaStore and SAF folder paths identically`() {
    val android8MediaStorePath = "storage/emulated/0/Download/Anime/Frieren"
    val safPath = "download/anime/frieren"
    assertEquals("frieren", MediaStoreScanner.extractParentFolderName(android8MediaStorePath))
    assertEquals("frieren", MediaStoreScanner.extractParentFolderName(safPath))
  }

  @Test
  fun `dedupeScannedFiles removes duplicate with same lowercase name, size, and parent folder`() {
    val parsed = ParsedAnimeInfo(title = "Frieren", episodeNumber = 1)
    val mediaStoreFile = ScannedVideoFile(
      fileUri = "content://media/external/video/media/101",
      fileName = "Frieren - 01.mkv",
      folderPath = "storage/emulated/0/anime/frieren",
      parentFolderName = "Frieren",
      durationMs = 1_440_000L,
      fileSize = 524_288_000L,
      subtitleUri = null,
      parsedInfo = parsed
    )
    val safDuplicate = ScannedVideoFile(
      fileUri = "content://com.android.externalstorage.documents/tree/primary%3AAnime/document/primary%3AAnime%2FFrieren%2FFrieren%20-%2001.mkv",
      fileName = "frieren - 01.mkv",
      folderPath = "anime/frieren",
      parentFolderName = "frieren",
      durationMs = 1_440_000L,
      fileSize = 524_288_000L,
      subtitleUri = null,
      parsedInfo = parsed
    )
    val differentSizeFile = safDuplicate.copy(
      fileUri = "content://other/202",
      fileSize = 600_000_000L
    )
    val differentParentFile = safDuplicate.copy(
      fileUri = "content://other/203",
      folderPath = "anime/frieren season 2",
      parentFolderName = "Frieren Season 2"
    )

    val deduped = MediaStoreScanner.dedupeScannedFiles(
      listOf(mediaStoreFile, safDuplicate, differentSizeFile, differentParentFile)
    )

    assertEquals(3, deduped.size)
    assertEquals(mediaStoreFile.fileUri, deduped[0].fileUri)
    assertEquals(differentSizeFile.fileUri, deduped[1].fileUri)
    assertEquals(differentParentFile.fileUri, deduped[2].fileUri)
  }
}
