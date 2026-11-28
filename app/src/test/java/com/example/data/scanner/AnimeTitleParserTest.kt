package com.example.data.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnimeTitleParserTest {

  @Test
  fun `parses fansub bracketed format into title and episode when inside Download`() {
    val result = AnimeTitleParser.parse(
      fileName = "[SubsPlease] Sousou no Frieren - 05 [1080p].mkv",
      parentFolderName = "Download"
    )
    assertEquals("Sousou no Frieren", result.title)
    assertEquals(5, result.episodeNumber)
  }

  @Test
  fun `parses release year and genre tags when present`() {
    val result = AnimeTitleParser.parse(
      fileName = "[Group] Jujutsu Kaisen (2023) - Ep 12 [Action][720p].mp4",
      parentFolderName = "Download"
    )
    assertEquals("Jujutsu Kaisen", result.title)
    assertEquals(12, result.episodeNumber)
    assertEquals(2023, result.releaseYear)
    assertEquals("Action", result.genre)
  }

  @Test
  fun `parses season and episode dot format`() {
    val result = AnimeTitleParser.parse(
      fileName = "Attack.on.Titan.S04E28.1080p.WEB-DL.mkv",
      parentFolderName = "Download"
    )
    assertEquals("Attack on Titan S4", result.title)
    assertEquals(28, result.episodeNumber)
  }

  @Test
  fun `falls back to parent folder name when filename lacks title`() {
    val result = AnimeTitleParser.parse(
      fileName = "05.mkv",
      parentFolderName = "Chainsaw Man"
    )
    assertEquals("Chainsaw Man", result.title)
    assertEquals(5, result.episodeNumber)
    assertNull(result.releaseYear)
  }

  @Test
  fun `falls back to parent folder name and episode 1 when unparseable`() {
    val result = AnimeTitleParser.parse(
      fileName = "ova_special.webm",
      parentFolderName = "Solo Leveling"
    )
    assertEquals("Solo Leveling", result.title)
    assertEquals(1, result.episodeNumber)
  }

  @Test
  fun `uses folder name instead of video filename title`() {
    val result = AnimeTitleParser.parseWithFolderContext(
      fileName = "[RandomGroup] Something Else - ep07 [1080p].mkv",
      folderChain = listOf("Anime", "Judul Anime"),
      configuredRootPaths = setOf("anime"),
      isTreeScan = false
    )
    assertEquals("Judul Anime", result.title)
    assertEquals(7, result.episodeNumber)
  }

  @Test
  fun `walks up past generic subfolders to parent anime folder`() {
    val seasonFolder = AnimeTitleParser.parseWithFolderContext(
      fileName = "ep03.mkv",
      folderChain = listOf("Anime", "Attack on Titan", "Season 1"),
      configuredRootPaths = setOf("anime"),
      isTreeScan = false
    )
    assertEquals("Attack on Titan", seasonFolder.title)
    assertEquals(3, seasonFolder.episodeNumber)

    val nestedGeneric = AnimeTitleParser.parseWithFolderContext(
      fileName = "S02E11.mkv",
      folderChain = listOf("Judul Anime", "S2", "Batch", "1080p", "Subs"),
      configuredRootPaths = emptySet(),
      isTreeScan = true
    )
    assertEquals("Judul Anime", nestedGeneric.title)
    assertEquals(11, nestedGeneric.episodeNumber)
  }

  @Test
  fun `cleans folder group year and quality tags while detecting metadata`() {
    val result = AnimeTitleParser.parseWithFolderContext(
      fileName = "ep04.mkv",
      folderChain = listOf("[SubsPlease] Sousou no Frieren (2023) [Action] [BD 1080p HEVC]"),
      configuredRootPaths = emptySet(),
      isTreeScan = true
    )
    assertEquals("Sousou no Frieren", result.title)
    assertEquals(4, result.episodeNumber)
    assertEquals(2023, result.releaseYear)
    assertEquals("Action", result.genre)
  }

  @Test
  fun `falls back to filename when folder is configured scan root or standard root`() {
    val safRootDirect = AnimeTitleParser.parseWithFolderContext(
      fileName = "[SubsPlease] Dandadan - 02 [1080p].mkv",
      folderChain = emptyList(),
      configuredRootPaths = emptySet(),
      isTreeScan = true
    )
    assertEquals("Dandadan", safRootDirect.title)
    assertEquals(2, safRootDirect.episodeNumber)

    val customRootDirect = AnimeTitleParser.parseWithFolderContext(
      fileName = "[SubsPlease] Dandadan - 02 [1080p].mkv",
      folderChain = listOf("KoleksiKu"),
      configuredRootPaths = setOf("koleksiku"),
      isTreeScan = false
    )
    assertEquals("Dandadan", customRootDirect.title)
    assertEquals(2, customRootDirect.episodeNumber)

    val moviesRootDirect = AnimeTitleParser.parseWithFolderContext(
      fileName = "[Group] Your Name - 01.mkv",
      folderChain = listOf("Movies", "BD"),
      configuredRootPaths = setOf("movies"),
      isTreeScan = false
    )
    assertEquals("Your Name", moviesRootDirect.title)
    assertEquals(1, moviesRootDirect.episodeNumber)
  }
}
