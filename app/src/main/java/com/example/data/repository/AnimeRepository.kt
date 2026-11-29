package com.example.data.repository

import com.example.data.local.dao.AnimeDao
import com.example.data.local.dao.BookmarkDao
import com.example.data.local.dao.EpisodeDao
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.WatchActivityDao
import com.example.data.local.entity.AnimeEntity
import com.example.data.local.entity.AnimeWithStats
import com.example.data.local.entity.EpisodeBookmarkEntity
import com.example.data.local.entity.EpisodeEntity
import com.example.data.local.entity.EpisodeWithAnime
import com.example.data.local.entity.PlaylistAnimeCrossRef
import com.example.data.local.entity.PlaylistEntity
import com.example.data.local.entity.PlaylistSummary
import com.example.data.local.entity.WatchActivityEntity
import com.example.data.preferences.AppSettingsDataStore
import com.example.data.remote.JikanApiService
import com.example.data.remote.MalAnimeCandidate
import com.example.data.scanner.IntroOutroDetector
import com.example.data.scanner.IntroOutroSegment
import com.example.data.scanner.MediaStoreScanner
import com.example.data.scanner.ScannedVideoFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ScanSummary(
  val animeCount: Int,
  val episodeCount: Int,
  val addedEpisodesCount: Int = 0,
  val removedEpisodesCount: Int = 0,
  val hasChanges: Boolean = false
)

internal fun selectEpisodeToKeep(
  group: List<EpisodeEntity>,
  activeScannedUris: Set<String>
): EpisodeEntity {
  require(group.isNotEmpty())
  return group.sortedWith(
    compareByDescending<EpisodeEntity> { it.fileUri in activeScannedUris }
      .thenByDescending { it.isWatched }
      .thenByDescending { it.lastPositionMs }
      .thenByDescending { it.lastPlayedAt }
      .thenBy { it.id }
  ).first()
}

private fun EpisodeEntity.hasAnyIntroOutroMarkers(): Boolean {
  val hasIntro = introStartMs >= 0L && introEndMs > introStartMs
  val hasOutro = outroStartMs >= 0L && outroEndMs > outroStartMs
  return hasIntro || hasOutro
}

internal fun mergeDuplicateEpisodeFields(
  kept: EpisodeEntity,
  others: List<EpisodeEntity>,
  resolvedSize: Long
): EpisodeEntity {
  val all = listOf(kept) + others
  val maxPosition = all.maxOf { it.lastPositionMs }
  val anyWatched = all.any { it.isWatched }
  val maxDuration = all.maxOf { it.durationMs }
  val maxLastPlayedAt = all.maxOf { it.lastPlayedAt }
  val bestSize = resolvedSize.takeIf { it > 0L } ?: all.maxOf { it.fileSize }

  val chosenSubtitleUri = all
    .filter { !it.subtitleUri.isNullOrBlank() }
    .maxWithOrNull(
      compareBy<EpisodeEntity> { it.lastPlayedAt }
        .thenBy { it.lastPositionMs }
        .thenBy { it.isWatched }
        .thenBy { it.id == kept.id }
    )
    ?.subtitleUri

  val markerCarrier = all.firstOrNull { it.introOutroSource == "manual" && it.hasAnyIntroOutroMarkers() }
    ?: kept.takeIf { it.hasAnyIntroOutroMarkers() }
    ?: all.firstOrNull { it.hasAnyIntroOutroMarkers() }

  val anyIntroOutroChecked = all.any { it.introOutroChecked } || (markerCarrier != null)

  return kept.copy(
    durationMs = maxDuration,
    lastPositionMs = maxPosition,
    isWatched = anyWatched,
    subtitleUri = chosenSubtitleUri ?: kept.subtitleUri,
    lastPlayedAt = maxLastPlayedAt,
    introStartMs = markerCarrier?.introStartMs ?: kept.introStartMs,
    introEndMs = markerCarrier?.introEndMs ?: kept.introEndMs,
    outroStartMs = markerCarrier?.outroStartMs ?: kept.outroStartMs,
    outroEndMs = markerCarrier?.outroEndMs ?: kept.outroEndMs,
    introOutroSource = markerCarrier?.introOutroSource ?: kept.introOutroSource,
    introOutroChecked = anyIntroOutroChecked,
    fileSize = bestSize
  )
}

internal suspend fun executeDuplicateEpisodeCleanup(
  scannedFiles: List<ScannedVideoFile>,
  loadAllEpisodes: suspend () -> List<EpisodeEntity>,
  resolveFileSize: (String) -> Long,
  reassignBookmarks: suspend (sourceEpisodeId: Long, targetEpisodeId: Long, targetAnimeId: Long) -> Unit,
  updateEpisode: suspend (EpisodeEntity) -> Unit,
  getAnimeById: suspend (Long) -> AnimeEntity?,
  updateAnimeLastPlayedAt: suspend (Long, Long) -> Unit,
  deleteEpisodesByIds: suspend (List<Long>) -> Unit,
  deleteEmptyAnime: suspend () -> Unit,
  recalculateAllEpisodeCounts: suspend () -> Unit,
  markCleanupDone: suspend () -> Unit
): Int {
  val allEpisodes = loadAllEpisodes()
  if (allEpisodes.isEmpty()) {
    markCleanupDone()
    return 0
  }

  val scannedByUri = scannedFiles.associateBy { it.fileUri }
  val scannedUris = scannedByUri.keys

  val resolvedSizesByEpisodeId = HashMap<Long, Long>(allEpisodes.size)
  for (ep in allEpisodes) {
    val resolvedSize = when {
      ep.fileSize > 0L -> ep.fileSize
      else -> {
        val fromScan = scannedByUri[ep.fileUri]?.fileSize ?: 0L
        if (fromScan > 0L) fromScan else resolveFileSize(ep.fileUri)
      }
    }
    resolvedSizesByEpisodeId[ep.id] = resolvedSize
  }

  val groups = allEpisodes.groupBy { ep ->
    val resolvedSize = resolvedSizesByEpisodeId[ep.id] ?: 0L
    val parentName = MediaStoreScanner.extractParentFolderName(ep.folderPath)
    MediaStoreScanner.buildSafetyDedupKey(
      fileName = ep.fileName,
      fileSize = resolvedSize,
      parentFolderName = parentName
    )
  }

  val idsToDelete = mutableListOf<Long>()

  for ((_, group) in groups) {
    if (group.size < 2) {
      val single = group.first()
      val resolvedSize = resolvedSizesByEpisodeId[single.id] ?: 0L
      if (single.fileSize == 0L && resolvedSize > 0L) {
        updateEpisode(single.copy(fileSize = resolvedSize))
      }
      continue
    }

    val distinctUris = group.mapTo(HashSet()) { it.fileUri }
    if (distinctUris.size < 2) continue

    val kept = selectEpisodeToKeep(group, scannedUris)
    val others = group.filter { it.id != kept.id }
    val resolvedSize = resolvedSizesByEpisodeId[kept.id] ?: 0L
    val mergedKept = mergeDuplicateEpisodeFields(kept, others, resolvedSize)

    for (other in others) {
      reassignBookmarks(other.id, kept.id, kept.animeId)
      idsToDelete.add(other.id)
    }

    updateEpisode(mergedKept)
    if (mergedKept.lastPlayedAt > 0L) {
      val keptAnime = getAnimeById(kept.animeId)
      if (keptAnime != null && mergedKept.lastPlayedAt > keptAnime.lastPlayedAt) {
        updateAnimeLastPlayedAt(kept.animeId, mergedKept.lastPlayedAt)
      }
    }
  }

  if (idsToDelete.isNotEmpty()) {
    idsToDelete.chunked(500).forEach { chunk ->
      deleteEpisodesByIds(chunk)
    }
    deleteEmptyAnime()
    recalculateAllEpisodeCounts()
  }

  markCleanupDone()
  return idsToDelete.size
}

@Singleton
class AnimeRepository @Inject constructor(
  private val animeDao: AnimeDao,
  private val episodeDao: EpisodeDao,
  private val watchActivityDao: WatchActivityDao,
  private val bookmarkDao: BookmarkDao,
  private val playlistDao: PlaylistDao,
  private val scanner: MediaStoreScanner,
  private val introOutroDetector: IntroOutroDetector,
  private val settingsDataStore: AppSettingsDataStore,
  private val jikanApiService: JikanApiService,
  private val malSyncRepository: MalSyncRepository
) {

  private val scanMutex = Mutex()
  private val _isScanning = MutableStateFlow(false)
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

  @Volatile
  var lastScannedFolderSignature: Pair<Set<String>, Set<String>>? = null
    private set

  fun observeLibrary(): Flow<List<AnimeWithStats>> = animeDao.observeAllAnimeWithStats()

  fun observeContinueWatching(): Flow<List<EpisodeWithAnime>> = episodeDao.observeContinueWatching()

  fun observeRecentHistory(): Flow<List<EpisodeWithAnime>> = episodeDao.observeRecentHistory()

  fun observeAnime(animeId: Long): Flow<AnimeEntity?> = animeDao.observeAnimeById(animeId)

  fun observeEpisodes(animeId: Long): Flow<List<EpisodeEntity>> = episodeDao.observeEpisodesForAnime(animeId)

  fun observeBookmarksForAnime(animeId: Long): Flow<List<EpisodeBookmarkEntity>> =
    bookmarkDao.observeBookmarksForAnime(animeId)

  fun observeBookmarksForEpisode(episodeId: Long): Flow<List<EpisodeBookmarkEntity>> =
    bookmarkDao.observeBookmarksForEpisode(episodeId)

  fun observePlaylists(): Flow<List<PlaylistSummary>> = playlistDao.observePlaylists()

  fun observePlaylistIdsForAnime(animeId: Long): Flow<List<Long>> =
    playlistDao.observePlaylistIdsForAnime(animeId)

  fun observeAllPlaylistMemberships(): Flow<List<PlaylistAnimeCrossRef>> =
    playlistDao.observeAllPlaylistMemberships()

  fun observeTotalWatchedMs(): Flow<Long> = watchActivityDao.observeTotalWatchedMs()

  fun observeWeeklyWatchActivity(): Flow<List<WatchActivityEntity>> = watchActivityDao.observeAllActivity()

  suspend fun getEpisodeWithAnime(episodeId: Long): EpisodeWithAnime? = withContext(Dispatchers.IO) {
    episodeDao.getEpisodeWithAnime(episodeId)
  }

  suspend fun getNextEpisode(animeId: Long, currentNumber: Int): EpisodeEntity? = withContext(Dispatchers.IO) {
    episodeDao.getNextEpisode(animeId, currentNumber)
  }

  suspend fun scanConfiguredFolders(): ScanSummary = withContext(Dispatchers.IO) {
    scanMutex.withLock {
      val settings = settingsDataStore.settingsFlow.first()
      var effectiveScanFolders = settings.scanFolders

      if (!settings.duplicateEpisodeCleanupDone &&
        settings.scanTreeUris.isNotEmpty() &&
        settings.scanFolders.isNotEmpty()
      ) {
        val overlappingTreeRelPaths = settings.scanTreeUris
          .mapNotNull { MediaStoreScanner.extractRelativePathFromTreeUri(it)?.trim()?.trim('/')?.lowercase() }
          .filter { it.isNotBlank() }
          .toSet()
        val matchingScanFolders = settings.scanFolders.filter {
          it.trim().trim('/').lowercase() in overlappingTreeRelPaths
        }.toSet()
        if (matchingScanFolders.isNotEmpty()) {
          settingsDataStore.removeScanFoldersMatchingPaths(overlappingTreeRelPaths)
          effectiveScanFolders = settings.scanFolders - matchingScanFolders
        }
      }

      val folderSignature = effectiveScanFolders to settings.scanTreeUris
      lastScannedFolderSignature = folderSignature

      val initialEpisodes = episodeDao.getAllSync()
      if (effectiveScanFolders.isEmpty() && settings.scanTreeUris.isEmpty() && initialEpisodes.isEmpty()) {
        if (!settings.duplicateEpisodeCleanupDone) {
          settingsDataStore.setDuplicateEpisodeCleanupDone(true)
        }
        return@withLock ScanSummary(animeCount = 0, episodeCount = 0)
      }

      _isScanning.value = true
      try {
        val scannedFiles = scanner.scanConfiguredFolders(
          allowedFolders = effectiveScanFolders,
          treeUris = settings.scanTreeUris
        )

        var cleanupRemovedCount = 0
        if (!settings.duplicateEpisodeCleanupDone) {
          cleanupRemovedCount = runOneTimeDuplicateCleanup(scannedFiles)
        }

        val existingEpisodes = episodeDao.getAllSync()
        val existingEpisodesByUri = existingEpisodes.associateBy { it.fileUri }
        val existingAnimeAll = animeDao.getAllSync()
        val existingAnimeById = existingAnimeAll.associateBy { it.id }
        val existingAnimeByTitle = existingAnimeAll.associateBy { it.title.lowercase() }

        // Group scanned files by resolved title, preserving any user-edited anime title.
        val groupedByTitleKey = linkedMapOf<String, MutableList<ScannedVideoFile>>()
        val displayTitleForKey = mutableMapOf<String, String>()
        for (file in scannedFiles) {
          val existingEp = existingEpisodesByUri[file.fileUri]
          val existingAnime = existingEp?.let { existingAnimeById[it.animeId] }
          val resolvedTitle = if (existingAnime != null && existingAnime.isUserEdited) {
            existingAnime.title
          } else {
            file.parsedInfo.title
          }
          val key = resolvedTitle.lowercase()
          displayTitleForKey.putIfAbsent(key, resolvedTitle)
          groupedByTitleKey.getOrPut(key) { mutableListOf() }.add(file)
        }

        // Determine target AnimeEntity for each group without losing existing progress, favorites, playlists, or MAL link.
        val claimedAnimeIds = mutableSetOf<Long>()
        val targetAnimeForKey = mutableMapOf<String, AnimeEntity>()
        for ((key, files) in groupedByTitleKey) {
          val byTitle = existingAnimeByTitle[key]
          if (byTitle != null && claimedAnimeIds.add(byTitle.id)) {
            targetAnimeForKey[key] = byTitle
          }
        }
        for ((key, files) in groupedByTitleKey) {
          if (key in targetAnimeForKey) continue
          val candidateAnimeId = files
            .mapNotNull { existingEpisodesByUri[it.fileUri]?.animeId }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .firstOrNull { (animeId, _) ->
              val anime = existingAnimeById[animeId]
              anime != null && !anime.isUserEdited && animeId !in claimedAnimeIds
            }?.key
          if (candidateAnimeId != null) {
            val anime = existingAnimeById.getValue(candidateAnimeId)
            claimedAnimeIds.add(anime.id)
            targetAnimeForKey[key] = anime
          }
        }

        val scannedUris = scannedFiles.mapTo(HashSet()) { it.fileUri }
        val hasNewFiles = scannedFiles.any { it.fileUri !in existingEpisodesByUri }
        val missingEpisodes = existingEpisodes.filter { it.fileUri !in scannedUris }
        val hasMissingFiles = missingEpisodes.isNotEmpty()

        var hasStructuralChanges = hasNewFiles || hasMissingFiles
        if (!hasStructuralChanges) {
          for ((key, files) in groupedByTitleKey) {
            val displayTitle = displayTitleForKey.getValue(key)
            val targetAnime = targetAnimeForKey[key]
            if (targetAnime == null ||
              targetAnime.episodeCount != files.size ||
              (!targetAnime.isUserEdited && targetAnime.title != displayTitle)
            ) {
              hasStructuralChanges = true
              break
            }
            for (file in files) {
              val ep = existingEpisodesByUri[file.fileUri]
              if (ep == null ||
                ep.animeId != targetAnime.id ||
                ep.number != file.parsedInfo.episodeNumber ||
                ep.fileName != file.fileName ||
                ep.folderPath != file.folderPath
              ) {
                hasStructuralChanges = true
                break
              }
            }
            if (hasStructuralChanges) break
          }
        }

        val newFilesCount = scannedFiles.count { it.fileUri !in existingEpisodesByUri }

        if (!hasStructuralChanges) {
          return@withLock ScanSummary(
            animeCount = existingAnimeAll.size,
            episodeCount = existingEpisodes.size,
            addedEpisodesCount = 0,
            removedEpisodesCount = cleanupRemovedCount,
            hasChanges = cleanupRemovedCount > 0
          )
        }

        val animeIdsToEnrich = mutableListOf<Pair<Long, String>>()
        val updatedTitles = existingAnimeAll
          .associate { it.id to it.title.lowercase() }
          .toMutableMap()

        for ((key, files) in groupedByTitleKey) {
          val title = displayTitleForKey.getValue(key)
          val sortedFiles = files.sortedWith(
            compareBy({ it.parsedInfo.episodeNumber }, { it.fileName })
          )
          val firstFile = sortedFiles.first()
          val existingAnime = targetAnimeForKey[key]
          val detectedYear = sortedFiles.firstNotNullOfOrNull { it.parsedInfo.releaseYear }
          val detectedGenre = sortedFiles
            .map { it.parsedInfo.genre }
            .firstOrNull { it != "Anime" }
            ?: "Anime"
          val fallbackReleaseDate = detectedYear?.toString().orEmpty()

          val animeId = if (existingAnime != null) {
            val desiredTitle = if (existingAnime.isUserEdited) existingAnime.title else title
            val titleConflict = updatedTitles.any { (otherId, otherTitleLower) ->
              otherId != existingAnime.id && otherTitleLower == desiredTitle.lowercase()
            }
            val safeTitle = if (titleConflict) existingAnime.title else desiredTitle
            val needsAnimeUpdate = existingAnime.episodeCount != sortedFiles.size ||
              existingAnime.title != safeTitle ||
              existingAnime.coverUri.isNullOrBlank()

            if (needsAnimeUpdate) {
              val nextAnime = if (existingAnime.isUserEdited) {
                existingAnime.copy(
                  coverUri = existingAnime.coverUri ?: firstFile.fileUri,
                  episodeCount = sortedFiles.size
                )
              } else {
                existingAnime.copy(
                  title = safeTitle,
                  coverUri = existingAnime.coverUri ?: firstFile.fileUri,
                  episodeCount = sortedFiles.size,
                  genre = if (existingAnime.genre == "Anime" && detectedGenre != "Anime") detectedGenre else existingAnime.genre,
                  releaseYear = existingAnime.releaseYear ?: detectedYear,
                  releaseDate = existingAnime.releaseDate.ifBlank { fallbackReleaseDate }
                )
              }
              animeDao.update(nextAnime)
              updatedTitles[existingAnime.id] = safeTitle.lowercase()
            }

            if (settings.autoEnrichMal &&
              !existingAnime.isUserEdited &&
              !existingAnime.malLookupDone &&
              existingAnime.malId == null
            ) {
              animeIdsToEnrich.add(existingAnime.id to safeTitle)
            }
            existingAnime.id
          } else {
            val insertedId = animeDao.insert(
              AnimeEntity(
                title = title,
                coverUri = firstFile.fileUri,
                episodeCount = sortedFiles.size,
                genre = detectedGenre,
                releaseYear = detectedYear,
                releaseDate = fallbackReleaseDate,
                lastPlayedAt = 0L
              )
            )
            updatedTitles[insertedId] = title.lowercase()
            if (settings.autoEnrichMal) {
              animeIdsToEnrich.add(insertedId to title)
            }
            insertedId
          }

          for (file in sortedFiles) {
            val existingEp = existingEpisodesByUri[file.fileUri]
            if (existingEp != null) {
              val nextDuration = if (file.durationMs > 0L && existingEp.durationMs == 0L) file.durationMs else existingEp.durationMs
              val nextSub = existingEp.subtitleUri ?: file.subtitleUri
              val nextFileSize = if (file.fileSize > 0L) file.fileSize else existingEp.fileSize
              if (existingEp.animeId != animeId ||
                existingEp.number != file.parsedInfo.episodeNumber ||
                existingEp.fileName != file.fileName ||
                existingEp.folderPath != file.folderPath ||
                existingEp.durationMs != nextDuration ||
                existingEp.subtitleUri != nextSub ||
                existingEp.fileSize != nextFileSize
              ) {
                episodeDao.update(
                  existingEp.copy(
                    animeId = animeId,
                    number = file.parsedInfo.episodeNumber,
                    fileName = file.fileName,
                    folderPath = file.folderPath,
                    durationMs = nextDuration,
                    subtitleUri = nextSub,
                    fileSize = nextFileSize
                  )
                )
              }
            } else {
              episodeDao.insert(
                EpisodeEntity(
                  animeId = animeId,
                  number = file.parsedInfo.episodeNumber,
                  fileUri = file.fileUri,
                  fileName = file.fileName,
                  folderPath = file.folderPath,
                  durationMs = file.durationMs,
                  lastPositionMs = 0L,
                  isWatched = false,
                  subtitleUri = file.subtitleUri,
                  lastPlayedAt = 0L,
                  fileSize = file.fileSize
                )
              )
            }
          }
        }

        val staleIds = missingEpisodes.map { it.id }
        if (staleIds.isNotEmpty()) {
          episodeDao.deleteByIds(staleIds)
        }
        animeDao.deleteEmptyAnime()

        // Fast MKV chapter + ASS/SRT OP/ED detection strictly on unchecked episodes
        if (settings.autoScanIntroOutro) {
          val currentEpisodes = episodeDao.getAllSync()
          for (ep in currentEpisodes) {
            if (!ep.introOutroChecked) {
              val detected = runCatching { introOutroDetector.detectFastMetadataOnly(ep) }.getOrNull()
              if (detected != null && detected.hasAny) {
                episodeDao.updateIntroOutro(
                  episodeId = ep.id,
                  introStartMs = detected.introStartMs,
                  introEndMs = detected.introEndMs,
                  outroStartMs = detected.outroStartMs,
                  outroEndMs = detected.outroEndMs,
                  source = detected.source
                )
              } else {
                episodeDao.setIntroOutroChecked(ep.id, true)
              }
            }
          }
        }

        // Best-effort single-attempt auto-fill from MyAnimeList (Jikan v4)
        for ((animeId, queryTitle) in animeIdsToEnrich.take(8)) {
          runCatching {
            val candidate = searchMyAnimeListInternal(queryTitle).firstOrNull()
            val current = animeDao.getById(animeId)
            if (current != null && !current.isUserEdited && candidate != null) {
              animeDao.update(
                current.copy(
                  title = current.title,
                  customCoverUri = current.customCoverUri ?: candidate.coverUrl,
                  synopsis = current.synopsis.ifBlank { candidate.synopsis },
                  genre = if (current.genre == "Anime" && candidate.genre.isNotBlank()) candidate.genre else current.genre,
                  releaseDate = current.releaseDate.ifBlank { candidate.releaseDate },
                  releaseYear = current.releaseYear ?: candidate.releaseYear,
                  malId = candidate.malId,
                  malScore = candidate.score,
                  malLookupDone = true
                )
              )
            } else {
              animeDao.setMalLookupDone(animeId, true)
            }
            delay(350L)
          }.onFailure {
            animeDao.setMalLookupDone(animeId, true)
          }
        }

        ScanSummary(
          animeCount = groupedByTitleKey.size,
          episodeCount = scannedFiles.size,
          addedEpisodesCount = newFilesCount,
          removedEpisodesCount = missingEpisodes.size + cleanupRemovedCount,
          hasChanges = true
        )
      } finally {
        _isScanning.value = false
      }
    }
  }

  internal suspend fun runOneTimeDuplicateCleanup(scannedFiles: List<ScannedVideoFile>): Int {
    return executeDuplicateEpisodeCleanup(
      scannedFiles = scannedFiles,
      loadAllEpisodes = { episodeDao.getAllSync() },
      resolveFileSize = { uri -> scanner.resolveFileSize(uri) },
      reassignBookmarks = { sourceEpisodeId, targetEpisodeId, targetAnimeId ->
        bookmarkDao.reassignEpisodeBookmarks(sourceEpisodeId, targetEpisodeId, targetAnimeId)
      },
      updateEpisode = { episode -> episodeDao.update(episode) },
      getAnimeById = { animeId -> animeDao.getById(animeId) },
      updateAnimeLastPlayedAt = { animeId, timestamp -> animeDao.updateLastPlayedAt(animeId, timestamp) },
      deleteEpisodesByIds = { ids -> episodeDao.deleteByIds(ids) },
      deleteEmptyAnime = { animeDao.deleteEmptyAnime() },
      recalculateAllEpisodeCounts = { animeDao.recalculateAllEpisodeCounts() },
      markCleanupDone = { settingsDataStore.setDuplicateEpisodeCleanupDone(true) }
    )
  }

  suspend fun savePlaybackProgress(
    episodeId: Long,
    positionMs: Long,
    durationMs: Long,
    watchedDeltaMs: Long = 0L
  ) = withContext(Dispatchers.IO) {
    val settings = settingsDataStore.settingsFlow.first()
    val safePosition = positionMs.coerceAtLeast(0L)
    val safeDuration = durationMs.coerceAtLeast(0L)
    val thresholdRatio = settings.watchedThresholdPercent.coerceIn(70, 99) / 100.0
    val isWatched = safeDuration > 0L && safePosition >= (safeDuration * thresholdRatio).toLong()
    val now = System.currentTimeMillis()

    val previous = episodeDao.getById(episodeId)
    val deltaToRecord = if (watchedDeltaMs > 0L) {
      watchedDeltaMs.coerceAtMost(60_000L)
    } else if (previous != null) {
      val diff = safePosition - previous.lastPositionMs
      if (diff in 1L..25_000L) diff else 0L
    } else {
      0L
    }

    if (deltaToRecord > 0L && settings.saveWatchHistory) {
      val (dateKey, dayOfWeek) = todayDateAndDayOfWeek()
      watchActivityDao.addWatchedDuration(dateKey, dayOfWeek, deltaToRecord)
    }

    val recordedTimestamp = if (settings.saveWatchHistory) now else 0L
    episodeDao.updatePlaybackProgress(
      episodeId = episodeId,
      positionMs = safePosition,
      durationMs = safeDuration,
      isWatched = isWatched,
      lastPlayedAt = recordedTimestamp
    )
    previous?.let { ep ->
      if (settings.saveWatchHistory) {
        animeDao.updateLastPlayedAt(ep.animeId, now)
      }
      if (isWatched && !ep.isWatched) {
        syncMalAutoStatus(ep.animeId)
        malSyncRepository.pushAnimeState(ep.animeId)
      }
    }
  }

  suspend fun setEpisodeWatched(episodeId: Long, isWatched: Boolean) = withContext(Dispatchers.IO) {
    episodeDao.setWatched(episodeId, isWatched)
    episodeDao.getById(episodeId)?.let {
      syncMalAutoStatus(it.animeId)
      malSyncRepository.pushAnimeState(it.animeId)
    }
  }

  suspend fun updateAnimePlaybackSpeed(animeId: Long, speed: Float?) = withContext(Dispatchers.IO) {
    animeDao.updatePlaybackSpeed(animeId, speed)
  }

  private suspend fun syncMalAutoStatus(animeId: Long) {
    val anime = animeDao.getById(animeId) ?: return
    val episodes = episodeDao.observeEpisodesForAnime(animeId).first()
    if (episodes.isNotEmpty() && episodes.all { it.isWatched } && anime.malStatus == "watching") {
      animeDao.updateMalTracking(
        animeId = animeId,
        malId = anime.malId,
        malScore = anime.malScore,
        malStatus = "completed",
        malUserScore = anime.malUserScore
      )
    }
  }

  suspend fun updateSubtitleUri(episodeId: Long, subtitleUri: String?) = withContext(Dispatchers.IO) {
    episodeDao.updateSubtitleUri(episodeId, subtitleUri)
  }

  suspend fun toggleAnimeFavorite(animeId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
    animeDao.setFavorite(animeId, isFavorite)
  }

  suspend fun addBookmark(
    episodeId: Long,
    animeId: Long,
    episodeNumber: Int,
    positionMs: Long,
    label: String
  ) = withContext(Dispatchers.IO) {
    bookmarkDao.insert(
      EpisodeBookmarkEntity(
        episodeId = episodeId,
        animeId = animeId,
        episodeNumber = episodeNumber,
        positionMs = positionMs.coerceAtLeast(0L),
        label = label.trim()
      )
    )
  }

  suspend fun deleteBookmark(bookmarkId: Long) = withContext(Dispatchers.IO) {
    bookmarkDao.deleteById(bookmarkId)
  }

  suspend fun scanIntroOutroForEpisode(episodeId: Long): IntroOutroSegment = withContext(Dispatchers.IO) {
    val episode = episodeDao.getById(episodeId) ?: return@withContext IntroOutroSegment()
    val siblings = episodeDao.observeEpisodesForAnime(episode.animeId).first()
    val sibling = siblings.firstOrNull { it.id != episode.id }
    val segment = introOutroDetector.detectFull(episode, sibling)
    if (segment.hasAny) {
      episodeDao.updateIntroOutro(
        episodeId = episode.id,
        introStartMs = segment.introStartMs,
        introEndMs = segment.introEndMs,
        outroStartMs = segment.outroStartMs,
        outroEndMs = segment.outroEndMs,
        source = segment.source
      )
    } else {
      episodeDao.setIntroOutroChecked(episode.id, true)
    }
    segment
  }

  suspend fun scanIntroOutroForAnime(animeId: Long): Pair<Int, Int> = withContext(Dispatchers.IO) {
    val episodes = episodeDao.observeEpisodesForAnime(animeId).first()
    if (episodes.isEmpty()) return@withContext 0 to 0
    var detectedCount = 0
    for (idx in episodes.indices) {
      val ep = episodes[idx]
      if (ep.introOutroSource == "manual") {
        detectedCount++
        continue
      }
      val sibling = episodes.getOrNull(if (idx == 0) 1 else 0)
      val seg = runCatching { introOutroDetector.detectFull(ep, sibling) }.getOrNull()
      if (seg != null && seg.hasAny) {
        episodeDao.updateIntroOutro(
          episodeId = ep.id,
          introStartMs = seg.introStartMs,
          introEndMs = seg.introEndMs,
          outroStartMs = seg.outroStartMs,
          outroEndMs = seg.outroEndMs,
          source = seg.source
        )
        detectedCount++
      } else {
        episodeDao.setIntroOutroChecked(ep.id, true)
      }
    }
    detectedCount to episodes.size
  }

  suspend fun saveIntroOutro(
    episodeId: Long,
    animeId: Long,
    introStartMs: Long,
    introEndMs: Long,
    outroStartMs: Long,
    outroEndMs: Long,
    source: String,
    applyToAllEpisodes: Boolean
  ) = withContext(Dispatchers.IO) {
    if (applyToAllEpisodes) {
      episodeDao.updateIntroOutroForAnime(
        animeId = animeId,
        introStartMs = introStartMs,
        introEndMs = introEndMs,
        outroStartMs = outroStartMs,
        outroEndMs = outroEndMs,
        source = source
      )
    } else {
      episodeDao.updateIntroOutro(
        episodeId = episodeId,
        introStartMs = introStartMs,
        introEndMs = introEndMs,
        outroStartMs = outroStartMs,
        outroEndMs = outroEndMs,
        source = source
      )
    }
  }

  suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
    val clean = name.trim()
    if (clean.isBlank()) return@withContext -1L
    playlistDao.insertPlaylist(PlaylistEntity(name = clean))
  }

  suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
    playlistDao.deletePlaylist(playlistId)
  }

  suspend fun toggleAnimeInPlaylist(playlistId: Long, animeId: Long, add: Boolean) = withContext(Dispatchers.IO) {
    if (add) {
      playlistDao.addAnimeToPlaylist(PlaylistAnimeCrossRef(playlistId = playlistId, animeId = animeId))
    } else {
      playlistDao.removeAnimeFromPlaylist(playlistId = playlistId, animeId = animeId)
    }
  }

  fun computeWatchStreakDays(activities: List<WatchActivityEntity>): Int {
    val activeDates = activities.filter { it.watchedMs > 0L }.map { it.dateKey }.toSet()
    if (activeDates.isEmpty()) return 0
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance()
    val todayKey = sdf.format(Date(cal.timeInMillis))
    if (!activeDates.contains(todayKey)) {
      // Allow active streak up to yesterday if user hasn't watched yet today
      cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    var streak = 0
    while (activeDates.contains(sdf.format(Date(cal.timeInMillis)))) {
      streak++
      cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    return streak
  }

  suspend fun updateAnimeDetails(
    animeId: Long,
    title: String,
    customCoverUri: String?,
    synopsis: String,
    genre: String,
    releaseDate: String
  ) = withContext(Dispatchers.IO) {
    val cleanTitle = title.trim().ifBlank { "Anime" }
    val cleanGenre = genre.trim().ifBlank { "Anime" }
    val cleanDate = releaseDate.trim()
    val extractedYear = Regex("""\b(19[6-9]\d|20[0-3]\d)\b""")
      .find(cleanDate)
      ?.groupValues
      ?.get(1)
      ?.toIntOrNull()

    animeDao.updateEditableDetails(
      animeId = animeId,
      title = cleanTitle,
      customCoverUri = customCoverUri?.takeIf { it.isNotBlank() },
      synopsis = synopsis.trim(),
      genre = cleanGenre,
      releaseDate = cleanDate,
      releaseYear = extractedYear
    )
  }

  suspend fun searchMyAnimeList(query: String): Result<List<MalAnimeCandidate>> = withContext(Dispatchers.IO) {
    runCatching {
      searchMyAnimeListInternal(query)
    }
  }

  private suspend fun searchMyAnimeListInternal(query: String): List<MalAnimeCandidate> {
    val trimmed = query.trim()
    if (trimmed.isBlank()) return emptyList()
    val response = jikanApiService.searchAnime(query = trimmed, limit = 6)
    return response.data.map { dto ->
      val genresJoined = dto.genres.joinToString(", ") { it.name }.ifBlank { "Anime" }
      val year = dto.year ?: dto.aired?.from?.take(4)?.toIntOrNull()
      val dateText = dto.aired?.string?.takeIf { it.isNotBlank() } ?: (year?.toString().orEmpty())
      MalAnimeCandidate(
        malId = dto.malId,
        title = dto.titleEnglish?.takeIf { it.isNotBlank() } ?: dto.title,
        coverUrl = dto.images?.jpg?.largeImageUrl ?: dto.images?.jpg?.imageUrl,
        synopsis = dto.synopsis.orEmpty().trim(),
        genre = genresJoined,
        releaseDate = dateText,
        releaseYear = year,
        score = dto.score
      )
    }
  }

  suspend fun linkMyAnimeListEntry(animeId: Long, candidate: MalAnimeCandidate) = withContext(Dispatchers.IO) {
    val current = animeDao.getById(animeId) ?: return@withContext
    animeDao.update(
      current.copy(
        customCoverUri = candidate.coverUrl ?: current.customCoverUri,
        synopsis = candidate.synopsis.ifBlank { current.synopsis },
        genre = candidate.genre.ifBlank { current.genre },
        releaseDate = candidate.releaseDate.ifBlank { current.releaseDate },
        releaseYear = candidate.releaseYear ?: current.releaseYear,
        malId = candidate.malId,
        malScore = candidate.score,
        malLookupDone = true
      )
    )
    malSyncRepository.pushAnimeState(animeId)
  }

  suspend fun updateMalTracking(
    animeId: Long,
    malId: Int?,
    malScore: Double?,
    malStatus: String,
    malUserScore: Int?
  ) = withContext(Dispatchers.IO) {
    animeDao.updateMalTracking(
      animeId = animeId,
      malId = malId,
      malScore = malScore,
      malStatus = malStatus,
      malUserScore = malUserScore
    )
    malSyncRepository.pushAnimeState(animeId)
  }

  suspend fun getLibrarySnapshot(): List<AnimeWithStats> = withContext(Dispatchers.IO) {
    animeDao.getAllSync().let {
      animeDao.observeAllAnimeWithStats().first()
    }
  }

  suspend fun clearWatchStatistics() = withContext(Dispatchers.IO) {
    watchActivityDao.clearAll()
  }

  private fun todayDateAndDayOfWeek(): Pair<String, Int> {
    val calendar = Calendar.getInstance()
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dateKey = sdf.format(Date(calendar.timeInMillis))
    // Convert Calendar.DAY_OF_WEEK (Sun=1, Mon=2..Sat=7) -> Mon=1..Sun=7
    val normalizedDay = when (calendar.get(Calendar.DAY_OF_WEEK)) {
      Calendar.MONDAY -> 1
      Calendar.TUESDAY -> 2
      Calendar.WEDNESDAY -> 3
      Calendar.THURSDAY -> 4
      Calendar.FRIDAY -> 5
      Calendar.SATURDAY -> 6
      else -> 7
    }
    return dateKey to normalizedDay
  }
}
