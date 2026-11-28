package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.entity.AnimeWithStats
import com.example.data.local.entity.EpisodeWithAnime
import com.example.data.local.entity.PlaylistAnimeCrossRef
import com.example.data.local.entity.PlaylistSummary
import com.example.data.local.entity.WatchActivityEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.AppSettingsDataStore
import com.example.data.repository.AnimeRepository
import com.example.data.scanner.MediaStoreScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DayWatchStat(
  val dayOfWeek: Int, // 1=Mon .. 7=Sun
  val minutes: Float
)

enum class LibrarySortOption {
  RECENT,
  TITLE,
  MAL_SCORE,
  YEAR
}

enum class LibraryProgressFilter {
  ALL,
  WATCHING,
  COMPLETED
}

data class PlaylistWithAnimeSection(
  val playlist: PlaylistSummary,
  val items: List<AnimeWithStats>
)

sealed interface ScanNotification {
  data class NewEpisodes(val count: Int) : ScanNotification
  data object UpToDate : ScanNotification
  data object Updated : ScanNotification
}

data class MilestoneInfo(
  val id: String,
  val titleRes: Int,
  val descRes: Int,
  val isUnlocked: Boolean
)

fun deriveWatchStatusBreakdown(library: List<AnimeWithStats>): Map<String, Int> {
  return library.groupingBy { item ->
    when {
      item.anime.episodeCount > 0 && item.watchedCount >= item.anime.episodeCount -> "completed"
      item.watchedCount > 0 -> "watching"
      else -> "plan_to_watch"
    }
  }.eachCount()
}

data class HomeUiState(
  val settingsLoaded: Boolean = false,
  val hasCompletedOnboarding: Boolean = true,
  val hasConfiguredFolders: Boolean = false,
  val isScanning: Boolean = false,
  val hasScannedOnce: Boolean = false,
  val isSearchExpanded: Boolean = false,
  val searchQuery: String = "",
  val selectedGenre: String? = null,
  val selectedYear: Int? = null,
  val selectedMalStatus: String? = null,
  val selectedProgressFilter: LibraryProgressFilter = LibraryProgressFilter.ALL,
  val selectedPlaylistId: Long? = null,
  val playlists: List<PlaylistSummary> = emptyList(),
  val playlistSections: List<PlaylistWithAnimeSection> = emptyList(),
  val favoritesOnly: Boolean = false,
  val sortOption: LibrarySortOption = LibrarySortOption.RECENT,
  val isListViewMode: Boolean = false,
  val availableGenres: List<String> = emptyList(),
  val availableYears: List<Int> = emptyList(),
  val continueWatching: List<EpisodeWithAnime> = emptyList(),
  val recentHistory: List<EpisodeWithAnime> = emptyList(),
  val recentAddedAnime: List<AnimeWithStats> = emptyList(),
  val favoriteAnime: List<AnimeWithStats> = emptyList(),
  val allLibrary: List<AnimeWithStats> = emptyList(),
  val animeList: List<AnimeWithStats> = emptyList(),
  val totalLibraryCount: Int = 0,
  val totalWatchedEpisodes: Int = 0,
  val completedAnimeCount: Int = 0,
  val totalWatchedMs: Long = 0L,
  val watchStreakDays: Int = 0,
  val weeklyStats: List<DayWatchStat> = (1..7).map { DayWatchStat(it, 0f) },
  val malStatusBreakdown: Map<String, Int> = emptyMap(),
  val achievements: List<MilestoneInfo> = emptyList(),
  val pendingCelebration: MilestoneInfo? = null,
  val configuredFoldersLabel: String = "",
  val posterGridColumns: Int = 3,
  val scanError: String? = null,
  val scanNotification: ScanNotification? = null
)

private data class FilterCriteria(
  val isSearchExpanded: Boolean = false,
  val query: String = "",
  val genre: String? = null,
  val year: Int? = null,
  val malStatus: String? = null,
  val progressFilter: LibraryProgressFilter = LibraryProgressFilter.ALL,
  val selectedPlaylistId: Long? = null,
  val favoritesOnly: Boolean = false,
  val sortOption: LibrarySortOption = LibrarySortOption.RECENT,
  val isListViewMode: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
  private val repository: AnimeRepository,
  private val settingsDataStore: AppSettingsDataStore
) : ViewModel() {

  private val hasScannedOnce = MutableStateFlow(false)
  private val scanError = MutableStateFlow<String?>(null)
  private val scanNotification = MutableStateFlow<ScanNotification?>(null)
  private val filterCriteria = MutableStateFlow(FilterCriteria())

  @OptIn(FlowPreview::class)
  private fun observeFolderListChanges() {
    viewModelScope.launch {
      settingsDataStore.settingsFlow
        .filter { it.hasCompletedOnboarding }
        .map { it.scanFolders to it.scanTreeUris }
        .distinctUntilChanged()
        .drop(1)
        .debounce(150L)
        .collect { folderSignature ->
          if (hasScannedOnce.value && folderSignature != repository.lastScannedFolderSignature) {
            refreshLibrary(isManual = false)
          }
        }
    }
  }

  init {
    observeFolderListChanges()
  }

  val uiState: StateFlow<HomeUiState> = combine(
    listOf(
      repository.observeLibrary(),
      repository.observeContinueWatching(),
      repository.observeRecentHistory(),
      repository.observeTotalWatchedMs(),
      repository.observeWeeklyWatchActivity(),
      repository.observePlaylists(),
      repository.observeAllPlaylistMemberships(),
      settingsDataStore.settingsFlow,
      filterCriteria,
      repository.isScanning,
      hasScannedOnce,
      scanError,
      scanNotification
    )
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    val library = values[0] as List<AnimeWithStats>
    @Suppress("UNCHECKED_CAST")
    val continueList = values[1] as List<EpisodeWithAnime>
    @Suppress("UNCHECKED_CAST")
    val historyList = values[2] as List<EpisodeWithAnime>
    val totalWatchedMs = values[3] as Long
    @Suppress("UNCHECKED_CAST")
    val activityList = values[4] as List<WatchActivityEntity>
    @Suppress("UNCHECKED_CAST")
    val playlists = values[5] as List<PlaylistSummary>
    @Suppress("UNCHECKED_CAST")
    val playlistMemberships = values[6] as List<PlaylistAnimeCrossRef>
    val settings = values[7] as AppSettings
    val filter = values[8] as FilterCriteria
    val scanning = values[9] as Boolean
    val scanned = values[10] as Boolean
    val error = values[11] as String?
    val notification = values[12] as ScanNotification?

    val genres = library
      .flatMap { it.anime.genre.split(",") }
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .distinct()
      .sorted()

    val years = library
      .mapNotNull { it.anime.releaseYear }
      .distinct()
      .sortedDescending()

    val selectedPlaylistAnimeIds = filter.selectedPlaylistId?.let { targetPlaylistId ->
      playlistMemberships
        .filter { it.playlistId == targetPlaylistId }
        .map { it.animeId }
        .toSet()
    }

    val trimmedQuery = filter.query.trim()
    val filteredAnime = library
      .filter { item ->
        val matchesQuery = trimmedQuery.isEmpty() ||
          item.anime.title.contains(trimmedQuery, ignoreCase = true) ||
          item.anime.genre.contains(trimmedQuery, ignoreCase = true) ||
          item.anime.releaseDate.contains(trimmedQuery, ignoreCase = true) ||
          (item.anime.releaseYear?.toString()?.contains(trimmedQuery) == true)

        val matchesGenre = filter.genre == null ||
          item.anime.genre.split(",").any { it.trim().equals(filter.genre, ignoreCase = true) }

        val matchesYear = filter.year == null ||
          item.anime.releaseYear == filter.year

        val matchesStatus = filter.malStatus == null ||
          item.anime.malStatus == filter.malStatus

        val matchesProgress = when (filter.progressFilter) {
          LibraryProgressFilter.ALL -> true
          LibraryProgressFilter.WATCHING ->
            item.watchedCount > 0 && item.watchedCount < item.anime.episodeCount
          LibraryProgressFilter.COMPLETED ->
            item.anime.episodeCount > 0 && item.watchedCount >= item.anime.episodeCount
        }

        val matchesPlaylist = selectedPlaylistAnimeIds == null ||
          item.anime.id in selectedPlaylistAnimeIds

        val matchesFav = !filter.favoritesOnly || item.anime.isFavorite

        matchesQuery &&
          matchesGenre &&
          matchesYear &&
          matchesStatus &&
          matchesProgress &&
          matchesPlaylist &&
          matchesFav
      }
      .let { list ->
        when (filter.sortOption) {
          LibrarySortOption.RECENT -> list.sortedWith(
            compareByDescending<AnimeWithStats> { it.anime.lastPlayedAt }
              .thenByDescending { it.anime.id }
              .thenBy { it.anime.title.lowercase() }
          )
          LibrarySortOption.TITLE -> list.sortedBy { it.anime.title.lowercase() }
          LibrarySortOption.MAL_SCORE -> list.sortedByDescending { it.anime.malScore ?: -1.0 }
          LibrarySortOption.YEAR -> list.sortedByDescending { it.anime.releaseYear ?: 0 }
        }
      }

    val libraryById = library.associateBy { it.anime.id }
    val animeIdsByPlaylistId = playlistMemberships.groupBy(
      keySelector = { it.playlistId },
      valueTransform = { it.animeId }
    )
    val playlistSections = playlists.mapNotNull { playlist ->
      val items = animeIdsByPlaylistId[playlist.id].orEmpty()
        .mapNotNull { animeId -> libraryById[animeId] }
      if (items.isEmpty()) null else PlaylistWithAnimeSection(playlist = playlist, items = items)
    }

    val recentAddedAnime = library.sortedByDescending { it.anime.id }

    val minutesByDay = mutableMapOf<Int, Float>()
    for (entry in activityList) {
      val current = minutesByDay[entry.dayOfWeek] ?: 0f
      minutesByDay[entry.dayOfWeek] = current + (entry.watchedMs / 60_000f)
    }
    val weeklyStats = (1..7).map { day ->
      DayWatchStat(dayOfWeek = day, minutes = minutesByDay[day] ?: 0f)
    }

    val totalWatchedEpisodes = library.sumOf { it.watchedCount }
    val completedAnimeCount = library.count {
      it.anime.episodeCount > 0 && it.watchedCount >= it.anime.episodeCount
    }

    val achievements = listOf(
      MilestoneInfo(
        id = "first_watch",
        titleRes = R.string.milestone_first_watch_title,
        descRes = R.string.milestone_first_watch_desc,
        isUnlocked = totalWatchedEpisodes >= 1
      ),
      MilestoneInfo(
        id = "hours_1",
        titleRes = R.string.milestone_one_hour_title,
        descRes = R.string.milestone_one_hour_desc,
        isUnlocked = totalWatchedMs >= 3_600_000L
      ),
      MilestoneInfo(
        id = "hours_5",
        titleRes = R.string.milestone_five_hours_title,
        descRes = R.string.milestone_five_hours_desc,
        isUnlocked = totalWatchedMs >= 5 * 3_600_000L
      ),
      MilestoneInfo(
        id = "series_complete_1",
        titleRes = R.string.milestone_series_complete_title,
        descRes = R.string.milestone_series_complete_desc,
        isUnlocked = completedAnimeCount >= 1
      )
    )

    val pendingCelebration = if (settings.hasCompletedOnboarding) {
      achievements.firstOrNull { it.isUnlocked && it.id !in settings.celebratedMilestones }
    } else {
      null
    }

    val malBreakdown = deriveWatchStatusBreakdown(library)

    val foldersSummary = buildList {
      settings.scanFolders.sorted().forEach { rel ->
        add(MediaStoreScanner.extractFriendlyFolderPath("internal/$rel").ifBlank { rel })
      }
      settings.scanTreeUris.sorted().forEach { uriStr ->
        val rel = MediaStoreScanner.extractRelativePathFromTreeUri(uriStr)
        if (rel == null || settings.scanFolders.none { it.equals(rel, ignoreCase = true) }) {
          add(MediaStoreScanner.extractFriendlyFolderPath(uriStr))
        }
      }
    }.filter { it.isNotBlank() }.distinct().joinToString(", ")

    val hasConfiguredFolders = settings.scanFolders.isNotEmpty() || settings.scanTreeUris.isNotEmpty()
    val watchStreakDays = repository.computeWatchStreakDays(activityList)

    HomeUiState(
      settingsLoaded = true,
      hasCompletedOnboarding = settings.hasCompletedOnboarding,
      hasConfiguredFolders = hasConfiguredFolders,
      isScanning = scanning,
      hasScannedOnce = scanned,
      isSearchExpanded = filter.isSearchExpanded,
      searchQuery = filter.query,
      selectedGenre = filter.genre,
      selectedYear = filter.year,
      selectedMalStatus = filter.malStatus,
      selectedProgressFilter = filter.progressFilter,
      selectedPlaylistId = filter.selectedPlaylistId,
      playlists = playlists,
      playlistSections = playlistSections,
      favoritesOnly = filter.favoritesOnly,
      sortOption = filter.sortOption,
      isListViewMode = filter.isListViewMode,
      availableGenres = genres,
      availableYears = years,
      continueWatching = continueList,
      recentHistory = historyList,
      recentAddedAnime = recentAddedAnime,
      favoriteAnime = library.filter { it.anime.isFavorite },
      allLibrary = library,
      animeList = filteredAnime,
      totalLibraryCount = library.size,
      totalWatchedEpisodes = totalWatchedEpisodes,
      completedAnimeCount = completedAnimeCount,
      totalWatchedMs = totalWatchedMs,
      watchStreakDays = watchStreakDays,
      weeklyStats = weeklyStats,
      malStatusBreakdown = malBreakdown,
      achievements = achievements,
      pendingCelebration = pendingCelebration,
      configuredFoldersLabel = foldersSummary,
      posterGridColumns = settings.posterGridColumns,
      scanError = error,
      scanNotification = notification
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = HomeUiState()
  )

  fun scanIfNeeded() {
    if (!hasScannedOnce.value && !repository.isScanning.value) {
      refreshLibrary(isManual = false)
    }
  }

  fun refreshLibrary(isManual: Boolean = false) {
    if (repository.isScanning.value) return
    viewModelScope.launch {
      scanError.value = null
      runCatching {
        repository.scanConfiguredFolders()
      }.onSuccess { summary ->
        if (summary.addedEpisodesCount > 0) {
          scanNotification.value = ScanNotification.NewEpisodes(summary.addedEpisodesCount)
        } else if (isManual) {
          scanNotification.value = if (summary.hasChanges) {
            ScanNotification.Updated
          } else {
            ScanNotification.UpToDate
          }
        }
      }.onFailure { throwable ->
        scanError.value = throwable.localizedMessage ?: "Error"
      }
      hasScannedOnce.value = true
    }
  }

  fun consumeScanNotification() {
    scanNotification.value = null
  }

  fun playAnimeFromStart(
    animeId: Long,
    onOpenEpisode: (Long) -> Unit,
    onFallbackDetail: (Long) -> Unit
  ) {
    viewModelScope.launch {
      val firstEpisode = repository.getNextEpisode(animeId, Int.MIN_VALUE)
      if (firstEpisode != null) {
        onOpenEpisode(firstEpisode.id)
      } else {
        onFallbackDetail(animeId)
      }
    }
  }

  fun completeOnboarding() {
    viewModelScope.launch {
      settingsDataStore.setOnboardingCompleted(true)
    }
  }

  fun replayOnboarding() {
    viewModelScope.launch {
      settingsDataStore.setOnboardingCompleted(false)
    }
  }

  fun addFolderFromTreeUri(uriString: String) {
    viewModelScope.launch {
      val rel = MediaStoreScanner.extractRelativePathFromTreeUri(uriString)
      settingsDataStore.addScanFolder(
        relativePath = rel ?: "",
        treeUri = uriString
      )
      refreshLibrary(isManual = false)
    }
  }

  fun dismissCelebration(milestoneId: String) {
    viewModelScope.launch {
      settingsDataStore.markMilestoneCelebrated(milestoneId)
    }
  }

  fun toggleAnimeFavorite(animeId: Long, currentFavorite: Boolean) {
    viewModelScope.launch {
      repository.toggleAnimeFavorite(animeId, !currentFavorite)
    }
  }

  fun toggleSearchExpanded() {
    val current = filterCriteria.value
    filterCriteria.value = if (current.isSearchExpanded) {
      current.copy(isSearchExpanded = false, query = "")
    } else {
      current.copy(isSearchExpanded = true)
    }
  }

  fun onSearchQueryChange(query: String) {
    filterCriteria.value = filterCriteria.value.copy(query = query)
  }

  fun onSelectGenre(genre: String?) {
    val current = filterCriteria.value
    filterCriteria.value = current.copy(
      genre = if (current.genre == genre) null else genre
    )
  }

  fun onSelectYear(year: Int?) {
    val current = filterCriteria.value
    filterCriteria.value = current.copy(
      year = if (current.year == year) null else year
    )
  }

  fun onSelectMalStatus(status: String?) {
    val current = filterCriteria.value
    filterCriteria.value = current.copy(
      malStatus = if (current.malStatus == status) null else status
    )
  }

  fun onSelectProgressFilter(progressFilter: LibraryProgressFilter) {
    val current = filterCriteria.value
    val next = if (progressFilter != LibraryProgressFilter.ALL && current.progressFilter == progressFilter) {
      LibraryProgressFilter.ALL
    } else {
      progressFilter
    }
    filterCriteria.value = current.copy(progressFilter = next)
  }

  fun toggleFavoritesOnly() {
    val current = filterCriteria.value
    filterCriteria.value = current.copy(favoritesOnly = !current.favoritesOnly)
  }

  fun setSortOption(option: LibrarySortOption) {
    filterCriteria.value = filterCriteria.value.copy(sortOption = option)
  }

  fun toggleViewMode() {
    val current = filterCriteria.value
    filterCriteria.value = current.copy(isListViewMode = !current.isListViewMode)
  }

  fun clearAllFilters() {
    filterCriteria.value = filterCriteria.value.copy(
      query = "",
      genre = null,
      year = null,
      malStatus = null,
      progressFilter = LibraryProgressFilter.ALL,
      selectedPlaylistId = null,
      favoritesOnly = false
    )
  }

  fun onSelectPlaylist(playlistId: Long?) {
    val current = filterCriteria.value
    filterCriteria.value = current.copy(
      selectedPlaylistId = if (current.selectedPlaylistId == playlistId) null else playlistId
    )
  }

  fun createPlaylist(name: String) {
    viewModelScope.launch {
      val id = repository.createPlaylist(name)
      if (id > 0L) {
        filterCriteria.value = filterCriteria.value.copy(selectedPlaylistId = id)
      }
    }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch {
      repository.deletePlaylist(playlistId)
      if (filterCriteria.value.selectedPlaylistId == playlistId) {
        filterCriteria.value = filterCriteria.value.copy(selectedPlaylistId = null)
      }
    }
  }
}
