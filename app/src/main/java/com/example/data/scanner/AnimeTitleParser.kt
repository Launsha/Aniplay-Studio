package com.example.data.scanner

data class ParsedAnimeInfo(
  val title: String,
  val episodeNumber: Int,
  val releaseYear: Int? = null,
  val genre: String = "Anime"
)

object AnimeTitleParser {

  private val bracketTagRegex = Regex("""\[([^\]]*)\]""")
  private val parenTagRegex = Regex("""\(([^)]*)\)""")
  private val yearRegex = Regex("""\b(19[89]\d|20[0-2]\d)\b""")
  private val techTokenRegex = Regex(
    """(?i)\b(1080p|720p|480p|360p|2160p|4k|8bit|10bit|hi10p|hevc|h264|h265|x264|x265|av1|aac|flac|opus|web-dl|webrip|bdrip|bluray|blu-ray|dvdrip|hdrip|multi-sub|multisub|sub\s*indo|indo\s*sub|raw|uncensored|dual\s*audio)\b"""
  )
  private val knownGenres = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Horror",
    "Isekai", "Mecha", "Mystery", "Psychological", "Romance",
    "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller"
  )

  private val genericSeasonRegex = Regex("""^(?:season|s)\s*\d+$""", RegexOption.IGNORE_CASE)
  private val genericSubfolderNames = setOf(
    "sub", "subs", "subtitle", "subtitles",
    "extra", "extras", "batch",
    "1080p", "720p", "480p", "360p", "2160p", "4k",
    "bd", "bdrip", "bluray", "blu-ray"
  )
  private val fallbackRootFolderNames = setOf(
    "download", "downloads", "anime", "video", "videos", "movies", "movie"
  )

  // Matches e.g. "Title - 05", "Title - Ep 05", "Title Episode 12", "Title S01E05", "Title #05"
  private val seasonEpisodeRegex = Regex("""(?i)^(.*?)[.\s_-]*S(\d{1,2})E(\d{1,4})(?:v\d+)?(?:\b.*)?$""")
  private val dashEpisodeRegex = Regex("""(?i)^(.*?)\s*[-–—]\s*(?:ep(?:isode)?\.?\s*)?(\d{1,4})(?:v\d+)?(?:\s+.*)?$""")
  private val explicitEpisodeRegex = Regex("""(?i)^(.*?)[.\s_-]*(?:episode|eps?|#)\s*0*(\d{1,4})(?:v\d+)?(?:\b.*)?$""")
  private val trailingNumberRegex = Regex("""^(.*?)\s+0*(\d{1,4})(?:v\d+)?$""")
  private val standaloneNumberRegex = Regex("""^(?:ep(?:isode)?\.?\s*)?0*(\d{1,4})(?:v\d+)?$""", RegexOption.IGNORE_CASE)
  private val leadingNumberRegex = Regex("""^(?:ep(?:isode)?\.?\s*)?0*(\d{1,4})(?:v\d+)?\b.*$""", RegexOption.IGNORE_CASE)

  fun parse(fileName: String, parentFolderName: String?): ParsedAnimeInfo {
    val chain = listOfNotNull(parentFolderName?.trim()?.takeIf { it.isNotBlank() })
    return parseWithFolderContext(
      fileName = fileName,
      folderChain = chain,
      configuredRootPaths = emptySet(),
      isTreeScan = false
    )
  }

  fun parseWithFolderContext(
    fileName: String,
    folderChain: List<String>,
    configuredRootPaths: Set<String> = emptySet(),
    isTreeScan: Boolean = false
  ): ParsedAnimeInfo {
    val resolvedFolder = resolveAnimeFolderName(
      folderChain = folderChain,
      configuredRootPaths = configuredRootPaths,
      isTreeScan = isTreeScan
    )
    if (resolvedFolder != null) {
      val cleanedFolderTitle = cleanFolderTitle(resolvedFolder)
      if (cleanedFolderTitle.isNotBlank()) {
        val folderTags = collectTags(resolvedFolder)
        val fileTags = collectTags(fileName.substringBeforeLast('.'))
        val allTags = folderTags + resolvedFolder + fileTags
        val detectedYear = extractYear(allTags, resolvedFolder)
          ?: extractYear(fileTags, fileName.substringBeforeLast('.'))
        val detectedGenre = extractGenre(allTags)
        val episodeNum = extractEpisodeNumberFromFileName(fileName)
        return ParsedAnimeInfo(
          title = cleanedFolderTitle,
          episodeNumber = episodeNum,
          releaseYear = detectedYear,
          genre = detectedGenre
        )
      }
    }
    return parseFromFileName(fileName)
  }

  fun resolveAnimeFolderName(
    folderChain: List<String>,
    configuredRootPaths: Set<String> = emptySet(),
    isTreeScan: Boolean = false
  ): String? {
    for (idx in folderChain.lastIndex downTo 0) {
      val name = folderChain[idx].trim()
      if (name.isBlank()) continue
      if (isGenericSubfolder(name)) continue
      if (isFallbackRootFolderName(name)) return null
      if (!isTreeScan && configuredRootPaths.isNotEmpty()) {
        val candidatePath = folderChain.subList(0, idx + 1)
          .joinToString("/") { it.trim() }
          .lowercase()
        val isRoot = configuredRootPaths.any { root ->
          candidatePath == root || candidatePath.endsWith("/$root")
        }
        if (isRoot) return null
      }
      return name
    }
    return null
  }

  fun cleanFolderTitle(rawFolderName: String): String {
    var cleaned = rawFolderName
      .replace(bracketTagRegex, " ")
      .replace(parenTagRegex, " ")
      .replace('_', ' ')
      .replace(techTokenRegex, " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
      .trim('-', '–', '—', '.', '_')
      .trim()

    if (!cleaned.contains(' ') && cleaned.contains('.')) {
      cleaned = cleaned.replace('.', ' ').replace(Regex("""\s+"""), " ").trim()
    }
    return cleanTitleSegment(cleaned)
  }

  fun extractEpisodeNumberFromFileName(fileName: String): Int {
    val core = normalizeFileNameCore(fileName)

    seasonEpisodeRegex.find(core)?.let { match ->
      val epNum = match.groupValues[3].toIntOrNull()
      if (epNum != null && epNum >= 1) return epNum
    }

    dashEpisodeRegex.find(core)?.let { match ->
      val epNum = match.groupValues[2].toIntOrNull()
      if (epNum != null && epNum in 1..1900) return epNum
    }

    explicitEpisodeRegex.find(core)?.let { match ->
      val epNum = match.groupValues[2].toIntOrNull()
      if (epNum != null && epNum in 1..1900) return epNum
    }

    standaloneNumberRegex.find(core)?.let { match ->
      val num = match.groupValues[1].toIntOrNull()
      if (num != null && num in 1..1900) return num
    }

    trailingNumberRegex.find(core)?.let { match ->
      val num = match.groupValues[2].toIntOrNull()
      if (num != null && num in 1..1900) return num
    }

    leadingNumberRegex.find(core)?.let { match ->
      val num = match.groupValues[1].toIntOrNull()
      if (num != null && num in 1..1900) return num
    }

    return 1
  }

  private fun parseFromFileName(fileName: String): ParsedAnimeInfo {
    val baseName = fileName.substringBeforeLast('.')
    val allTags = collectTags(baseName)
    val detectedYear = extractYear(allTags, baseName)
    val detectedGenre = extractGenre(allTags)
    val core = normalizeFileNameCore(fileName)

    var parsedTitle: String? = null
    var parsedEpisode: Int? = null

    val seasonMatch = seasonEpisodeRegex.find(core)
    if (seasonMatch != null) {
      val rawTitle = cleanTitleSegment(seasonMatch.groupValues[1])
      val seasonNum = seasonMatch.groupValues[2].toIntOrNull()
      val epNum = seasonMatch.groupValues[3].toIntOrNull()
      if (epNum != null) {
        parsedEpisode = epNum
        parsedTitle = if (rawTitle.isNotBlank()) {
          if (seasonNum != null && seasonNum > 1) "$rawTitle S$seasonNum" else rawTitle
        } else null
      }
    }

    if (parsedEpisode == null) {
      val dashMatch = dashEpisodeRegex.find(core)
      if (dashMatch != null) {
        val rawTitle = cleanTitleSegment(dashMatch.groupValues[1])
        val epNum = dashMatch.groupValues[2].toIntOrNull()
        if (epNum != null && rawTitle.isNotBlank()) {
          parsedTitle = rawTitle
          parsedEpisode = epNum
        }
      }
    }

    if (parsedEpisode == null) {
      val explicitMatch = explicitEpisodeRegex.find(core)
      if (explicitMatch != null) {
        val rawTitle = cleanTitleSegment(explicitMatch.groupValues[1])
        val epNum = explicitMatch.groupValues[2].toIntOrNull()
        if (epNum != null && rawTitle.isNotBlank()) {
          parsedTitle = rawTitle
          parsedEpisode = epNum
        }
      }
    }

    if (parsedEpisode == null) {
      val trailingMatch = trailingNumberRegex.find(core)
      if (trailingMatch != null) {
        val rawTitle = cleanTitleSegment(trailingMatch.groupValues[1])
        val num = trailingMatch.groupValues[2].toIntOrNull()
        if (num != null && num in 1..1900 && rawTitle.isNotBlank()) {
          parsedTitle = rawTitle
          parsedEpisode = num
        }
      }
    }

    if (parsedEpisode == null) {
      val standaloneMatch = standaloneNumberRegex.find(core)
      if (standaloneMatch != null) {
        val num = standaloneMatch.groupValues[1].toIntOrNull()
        if (num != null && num in 1..1900) {
          parsedEpisode = num
        }
      }
    }

    val finalTitle = parsedTitle?.takeIf { it.isNotBlank() }
      ?: cleanTitleSegment(core).ifBlank { baseName }

    val finalEpisode = (parsedEpisode ?: 1).coerceAtLeast(1)

    return ParsedAnimeInfo(
      title = finalTitle,
      episodeNumber = finalEpisode,
      releaseYear = detectedYear,
      genre = detectedGenre
    )
  }

  private fun normalizeFileNameCore(fileName: String): String {
    val baseName = fileName.substringBeforeLast('.')
    var core = baseName
      .replace(bracketTagRegex, " ")
      .replace(parenTagRegex, " ")
      .replace('_', ' ')
      .replace(techTokenRegex, " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
      .trim('-', '.', '_')
      .trim()

    if (!core.contains(' ') && core.contains('.')) {
      core = core.replace('.', ' ').replace(Regex("""\s+"""), " ").trim()
    }
    return core
  }

  private fun collectTags(raw: String): List<String> {
    val tags = mutableListOf<String>()
    bracketTagRegex.findAll(raw).forEach { tags.add(it.groupValues[1]) }
    parenTagRegex.findAll(raw).forEach { tags.add(it.groupValues[1]) }
    return tags
  }

  private fun cleanTitleSegment(raw: String): String {
    return raw
      .replace('.', ' ')
      .replace('_', ' ')
      .replace(techTokenRegex, " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
      .trim('-', '–', '—', '_')
      .trim()
  }

  private fun extractYear(tags: List<String>, rawName: String): Int? {
    for (tag in tags) {
      val match = yearRegex.find(tag)
      if (match != null) return match.groupValues[1].toIntOrNull()
    }
    val rawMatch = yearRegex.find(rawName)
    return rawMatch?.groupValues?.get(1)?.toIntOrNull()
  }

  private fun extractGenre(tags: List<String>): String {
    val joined = tags.joinToString(" ")
    val matched = knownGenres.firstOrNull { genre ->
      joined.contains(genre, ignoreCase = true)
    }
    return matched ?: "Anime"
  }

  private fun isGenericSubfolder(name: String): Boolean {
    val trimmed = name.trim()
    return genericSeasonRegex.matches(trimmed) || trimmed.lowercase() in genericSubfolderNames
  }

  private fun isFallbackRootFolderName(name: String): Boolean {
    return name.trim().lowercase() in fallbackRootFolderNames
  }
}
