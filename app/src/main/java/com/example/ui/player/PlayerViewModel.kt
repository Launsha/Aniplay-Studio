package com.example.ui.player

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.data.local.entity.EpisodeBookmarkEntity
import com.example.data.local.entity.EpisodeEntity
import com.example.data.preferences.AppSettingsDataStore
import com.example.data.repository.AnimeRepository
import com.example.player.VlcPlayerController
import com.example.ui.navigation.PlayerRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

private const val MIME_SUBRIP = "application/x-subrip"
private const val MIME_ASS = "text/x-ssa"

data class PlayerUiState(
  val isLoadingEpisode: Boolean = true,
  val animeId: Long = 0L,
  val animeTitle: String = "",
  val currentEpisode: EpisodeEntity? = null,
  val nextEpisode: EpisodeEntity? = null,
  val allAnimeEpisodes: List<EpisodeEntity> = emptyList(),
  val requestedStartPositionMs: Long = -1L,
  val subtitleUri: String? = null,
  val subtitleMimeType: String = MIME_SUBRIP,
  val subtitleDisplayName: String? = null,
  val subtitlesEnabled: Boolean = true,
  val subtitleDelayMs: Int = 0,
  val audioDelayMs: Int = 0,
  val playbackSpeed: Float = 1.0f,
  val autoPlayNextEpisode: Boolean = true,
  val watchedThresholdPercent: Int = 90,
  // VLC Mobile Advanced Settings
  val hardwareAccelerationMode: String = "auto",
  val aspectRatioMode: String = "fit",
  val orientationMode: String = "sensor_landscape",
  val enablePictureInPicture: Boolean = true,
  val keepScreenOn: Boolean = true,
  val audioEqualizerPreset: String = "normal",
  val audioBoostPercent: Int = 100,
  val skipSilence: Boolean = false,
  val preferredAudioLanguage: String = "jpn",
  val subtitleFontSizeSp: Int = 18,
  val subtitleColorPreset: String = "white",
  val subtitleBold: Boolean = false,
  val subtitleOutline: Boolean = true,
  val subtitleBackgroundBox: Boolean = true,
  val lastPlayerToolsTab: String = "cepat",
  val seekJumpSeconds: Int = 10,
  val rewindSeconds: Int = 10,
  val forwardSeconds: Int = 10,
  val longJumpSeconds: Int = 60,
  val swipeSeekSensitivity: String = "normal",
  val resumeBehavior: String = "auto",
  val showRemainingTime: Boolean = false,
  val autoRotateLock: Boolean = false,
  val rememberPlaybackSpeedMode: String = "global",
  val pendingResumePromptPositionMs: Long? = null,
  val controlsAutoHideSeconds: Int = 3,
  val enableBrightnessVolumeGestures: Boolean = true,
  val enableHorizontalSwipeSeek: Boolean = true,
  val enablePinchZoom: Boolean = true,
  val enableDoubleTapSeek: Boolean = true,
  val showClockAndBattery: Boolean = true,
  val skipIntroDurationSeconds: Int = 85,
  val bufferProfile: String = "balanced",
  val autoSkipIntro: Boolean = false,
  val autoSkipOutro: Boolean = false,
  val backgroundAudioPlay: Boolean = false,
  val nightDimmerPercent: Int = 0,
  val repeatMode: String = "off",
  val isScanningIntroOutro: Boolean = false,
  val introOutroScanMessage: String? = null,
  val bookmarks: List<EpisodeBookmarkEntity> = emptyList(),
  val errorMessage: String? = null
)

@HiltViewModel
class PlayerViewModel @Inject constructor(
  savedStateHandle: SavedStateHandle,
  @ApplicationContext private val context: Context,
  private val repository: AnimeRepository,
  private val settingsDataStore: AppSettingsDataStore,
  private val contentResolver: ContentResolver
) : ViewModel() {

  private val initialRoute: PlayerRoute = savedStateHandle.toRoute()

  val controller = VlcPlayerController(context, contentResolver)

  private val _uiState = MutableStateFlow(
    PlayerUiState(requestedStartPositionMs = initialRoute.startPositionMs)
  )
  val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

  init {
    loadEpisode(initialRoute.episodeId, initialRoute.startPositionMs)
  }

  override fun onCleared() {
    controller.release()
    super.onCleared()
  }

  fun loadEpisode(episodeId: Long, explicitStartPosMs: Long = -1L) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoadingEpisode = true,
          errorMessage = null,
          introOutroScanMessage = null,
          requestedStartPositionMs = explicitStartPosMs
        )
      }
      val settings = settingsDataStore.settingsFlow.first()
      val withAnime = repository.getEpisodeWithAnime(episodeId)
      if (withAnime == null) {
        _uiState.update {
          it.copy(
            isLoadingEpisode = false,
            errorMessage = "not_found"
          )
        }
        return@launch
      }

      val episode = withAnime.episode
      val allEpisodes = repository.observeEpisodes(episode.animeId).first()
      val next = repository.getNextEpisode(episode.animeId, episode.number)
      val resolvedSub = episode.subtitleUri
      val subName = resolvedSub?.let { resolveDisplayName(it) }
      val subMime = resolvedSub?.let { resolveSubtitleMimeType(it, subName) } ?: MIME_SUBRIP
      val bookmarks = repository.observeBookmarksForEpisode(episode.id).first()

      val saved = episode.lastPositionMs
      val dur = episode.durationMs
      val thresholdFraction = settings.watchedThresholdPercent / 100.0
      val validSavedPosition = if (
        saved > 0L &&
        !episode.isWatched &&
        (dur <= 0L || saved < (dur * thresholdFraction).toLong())
      ) {
        saved
      } else {
        0L
      }

      val (resumePosition, promptPosition) = when {
        explicitStartPosMs >= 0L -> explicitStartPosMs to null
        settings.resumeBehavior == "restart" -> 0L to null
        settings.resumeBehavior == "ask" && validSavedPosition > 3_000L -> 0L to validSavedPosition
        else -> validSavedPosition to null
      }

      val effectiveSpeed = if (settings.rememberPlaybackSpeedMode == "per_anime") {
        withAnime.anime.playbackSpeed ?: settings.defaultPlaybackSpeed
      } else {
        settings.defaultPlaybackSpeed
      }

      _uiState.update {
        it.copy(
          isLoadingEpisode = false,
          animeId = withAnime.anime.id,
          animeTitle = withAnime.anime.title,
          currentEpisode = episode,
          nextEpisode = next,
          allAnimeEpisodes = allEpisodes,
          requestedStartPositionMs = explicitStartPosMs,
          subtitleUri = resolvedSub,
          subtitleMimeType = subMime,
          subtitleDisplayName = subName,
          subtitlesEnabled = settings.autoEnableSubtitles,
          subtitleDelayMs = settings.subtitleDelayMs,
          audioDelayMs = settings.audioDelayMs,
          playbackSpeed = effectiveSpeed,
          autoPlayNextEpisode = settings.autoPlayNextEpisode,
          watchedThresholdPercent = settings.watchedThresholdPercent,
          hardwareAccelerationMode = settings.hardwareAccelerationMode,
          aspectRatioMode = settings.defaultAspectRatio,
          orientationMode = settings.playerOrientationMode,
          enablePictureInPicture = settings.enablePictureInPicture,
          keepScreenOn = settings.keepScreenOn,
          audioEqualizerPreset = settings.audioEqualizerPreset,
          audioBoostPercent = settings.audioBoostPercent,
          skipSilence = settings.skipSilence,
          preferredAudioLanguage = settings.preferredAudioLanguage,
          subtitleFontSizeSp = settings.subtitleFontSizeSp,
          subtitleColorPreset = settings.subtitleColorPreset,
          subtitleBold = settings.subtitleBold,
          subtitleOutline = settings.subtitleOutline,
          subtitleBackgroundBox = settings.subtitleBackgroundBox,
          lastPlayerToolsTab = settings.lastPlayerToolsTab,
          seekJumpSeconds = settings.rewindSeconds,
          rewindSeconds = settings.rewindSeconds,
          forwardSeconds = settings.forwardSeconds,
          longJumpSeconds = settings.longJumpSeconds,
          swipeSeekSensitivity = settings.swipeSeekSensitivity,
          resumeBehavior = settings.resumeBehavior,
          showRemainingTime = settings.showRemainingTime,
          autoRotateLock = settings.autoRotateLock,
          rememberPlaybackSpeedMode = settings.rememberPlaybackSpeedMode,
          pendingResumePromptPositionMs = promptPosition,
          controlsAutoHideSeconds = settings.controlsAutoHideSeconds,
          enableBrightnessVolumeGestures = settings.enableBrightnessVolumeGestures,
          enableHorizontalSwipeSeek = settings.enableHorizontalSwipeSeek,
          enablePinchZoom = settings.enablePinchZoom,
          enableDoubleTapSeek = settings.enableDoubleTapSeek,
          showClockAndBattery = settings.showClockAndBatteryInPlayer,
          skipIntroDurationSeconds = settings.skipIntroDurationSeconds,
          bufferProfile = settings.bufferProfile,
          autoSkipIntro = settings.autoSkipIntro,
          autoSkipOutro = settings.autoSkipOutro,
          backgroundAudioPlay = settings.backgroundAudioPlay,
          nightDimmerPercent = settings.nightDimmerPercent,
          repeatMode = settings.defaultRepeatMode,
          bookmarks = bookmarks,
          errorMessage = null
        )
      }

      controller.configureVlcOptions(
        videoPerformanceMode = settings.videoPerformanceMode,
        audioOutputMode = settings.audioOutputMode,
        subtitleFontSizeSp = settings.subtitleFontSizeSp,
        subtitleColorPreset = settings.subtitleColorPreset,
        subtitleBackgroundBox = settings.subtitleBackgroundBox,
        subtitleEncoding = settings.subtitleEncoding,
        subtitleBold = settings.subtitleBold,
        subtitleOutline = settings.subtitleOutline,
        subtitleBottomMargin = settings.subtitleBottomMargin,
        preferredSubtitleLanguage = settings.preferredSubtitleLanguage
      )
      controller.openMedia(
        fileUri = episode.fileUri,
        startPositionMs = resumePosition,
        playbackSpeed = effectiveSpeed,
        hardwareAccelerationMode = settings.hardwareAccelerationMode,
        bufferProfile = settings.bufferProfile,
        preferredAudioLanguage = settings.preferredAudioLanguage,
        subtitlesEnabled = settings.autoEnableSubtitles,
        externalSubtitleUri = resolvedSub,
        subtitleDelayMs = settings.subtitleDelayMs,
        audioDelayMs = settings.audioDelayMs,
        equalizerPreset = settings.audioEqualizerPreset,
        audioBoostPercent = settings.audioBoostPercent,
        aspectRatioMode = settings.defaultAspectRatio
      )
    }
  }

  fun chooseResumeFromSaved() {
    val target = _uiState.value.pendingResumePromptPositionMs ?: return
    _uiState.update { it.copy(pendingResumePromptPositionMs = null) }
    controller.seekTo(target)
    controller.play()
  }

  fun dismissResumePromptAndPlayFromStart() {
    _uiState.update { it.copy(pendingResumePromptPositionMs = null) }
    controller.seekTo(0L)
    controller.play()
  }

  fun retryPlayback() {
    val ep = _uiState.value.currentEpisode ?: return
    val pos = controller.positionMs.value.coerceAtLeast(0L)
    loadEpisode(ep.id, explicitStartPosMs = pos)
  }

  fun retryWithSoftwareDecoder() {
    if (_uiState.value.currentEpisode == null) return
    val pos = controller.positionMs.value.coerceAtLeast(0L)
    _uiState.update { it.copy(hardwareAccelerationMode = "software", errorMessage = null) }
    controller.clearError()
    controller.retryWithSoftwareDecoder(pos)
  }

  fun saveProgress(positionMs: Long, durationMs: Long, watchedDeltaMs: Long = 0L) {
    val episodeId = _uiState.value.currentEpisode?.id ?: return
    viewModelScope.launch {
      repository.savePlaybackProgress(
        episodeId = episodeId,
        positionMs = positionMs,
        durationMs = durationMs,
        watchedDeltaMs = watchedDeltaMs
      )
    }
  }

  fun toggleSubtitles(): Boolean {
    val nextEnabled = !_uiState.value.subtitlesEnabled
    _uiState.update { it.copy(subtitlesEnabled = nextEnabled) }
    controller.setSubtitlesEnabled(nextEnabled)
    return nextEnabled
  }

  fun selectAudioTrack(trackId: Int) {
    controller.selectAudioTrack(trackId)
  }

  fun selectSubtitleTrack(trackId: Int) {
    controller.selectSubtitleTrack(trackId)
    _uiState.update { it.copy(subtitlesEnabled = trackId != -1) }
  }

  fun setPlaybackSpeed(speed: Float) {
    _uiState.update { it.copy(playbackSpeed = speed) }
    controller.setPlaybackSpeed(speed)
    viewModelScope.launch {
      if (_uiState.value.rememberPlaybackSpeedMode == "per_anime") {
        val animeId = _uiState.value.animeId
        if (animeId > 0L) {
          repository.updateAnimePlaybackSpeed(animeId, speed)
        }
      } else {
        settingsDataStore.setDefaultPlaybackSpeed(speed)
      }
    }
  }

  fun selectChapter(index: Int) {
    controller.selectChapter(index)
  }

  fun previousChapter(): Boolean = controller.previousChapter()

  fun nextChapter(): Boolean = controller.nextChapter()

  fun cycleAspectRatio(): String {
    val order = listOf("fit", "fill", "16_9", "4_3", "21_9")
    val current = _uiState.value.aspectRatioMode
    val next = order[(order.indexOf(current) + 1) % order.size]
    setAspectRatioMode(next)
    return next
  }

  fun setAspectRatioMode(mode: String) {
    _uiState.update { it.copy(aspectRatioMode = mode) }
    controller.setAspectRatioMode(mode)
  }

  fun setLastPlayerToolsTab(tab: String) {
    _uiState.update { it.copy(lastPlayerToolsTab = tab) }
    viewModelScope.launch { settingsDataStore.setLastPlayerToolsTab(tab) }
  }

  fun setSubtitleFontSizeSp(sizeSp: Int) {
    val clamped = sizeSp.coerceIn(12, 32)
    _uiState.update { it.copy(subtitleFontSizeSp = clamped) }
    applyLiveSubtitleAppearance()
    viewModelScope.launch { settingsDataStore.setSubtitleFontSizeSp(clamped) }
  }

  fun setSubtitleColorPreset(color: String) {
    _uiState.update { it.copy(subtitleColorPreset = color) }
    applyLiveSubtitleAppearance()
    viewModelScope.launch { settingsDataStore.setSubtitleColorPreset(color) }
  }

  fun setSubtitleBold(bold: Boolean) {
    _uiState.update { it.copy(subtitleBold = bold) }
    applyLiveSubtitleAppearance()
    viewModelScope.launch { settingsDataStore.setSubtitleBold(bold) }
  }

  fun setSubtitleOutline(outline: Boolean) {
    _uiState.update { it.copy(subtitleOutline = outline) }
    applyLiveSubtitleAppearance()
    viewModelScope.launch { settingsDataStore.setSubtitleOutline(outline) }
  }

  fun setSubtitleBackgroundBox(enabled: Boolean) {
    _uiState.update { it.copy(subtitleBackgroundBox = enabled) }
    applyLiveSubtitleAppearance()
    viewModelScope.launch { settingsDataStore.setSubtitleBackgroundBox(enabled) }
  }

  private fun applyLiveSubtitleAppearance() {
    val s = _uiState.value
    controller.updateSubtitleAppearanceLive(
      fontSizeSp = s.subtitleFontSizeSp,
      colorPreset = s.subtitleColorPreset,
      backgroundBox = s.subtitleBackgroundBox,
      bold = s.subtitleBold,
      outline = s.subtitleOutline
    )
  }

  fun setEqualizerPreset(preset: String) {
    _uiState.update { it.copy(audioEqualizerPreset = preset) }
    controller.setEqualizerAndBoost(preset, _uiState.value.audioBoostPercent)
    viewModelScope.launch { settingsDataStore.setAudioEqualizerPreset(preset) }
  }

  fun setAudioBoostPercent(percent: Int) {
    val clamped = percent.coerceIn(100, 200)
    _uiState.update { it.copy(audioBoostPercent = clamped) }
    controller.setEqualizerAndBoost(_uiState.value.audioEqualizerPreset, clamped)
    viewModelScope.launch { settingsDataStore.setAudioBoostPercent(clamped) }
  }

  fun setRepeatMode(mode: String) {
    _uiState.update { it.copy(repeatMode = mode) }
    viewModelScope.launch { settingsDataStore.setDefaultRepeatMode(mode) }
  }

  fun setNightDimmerPercent(percent: Int) {
    val clamped = percent.coerceIn(0, 60)
    _uiState.update { it.copy(nightDimmerPercent = clamped) }
    viewModelScope.launch { settingsDataStore.setNightDimmerPercent(clamped) }
  }

  fun setAutoSkipIntro(enabled: Boolean) {
    _uiState.update { it.copy(autoSkipIntro = enabled) }
    viewModelScope.launch { settingsDataStore.setAutoSkipIntro(enabled) }
  }

  fun setAutoSkipOutro(enabled: Boolean) {
    _uiState.update { it.copy(autoSkipOutro = enabled) }
    viewModelScope.launch { settingsDataStore.setAutoSkipOutro(enabled) }
  }

  fun setBackgroundAudioPlay(enabled: Boolean) {
    _uiState.update { it.copy(backgroundAudioPlay = enabled) }
    viewModelScope.launch { settingsDataStore.setBackgroundAudioPlay(enabled) }
  }

  fun setSubtitleDelayMs(delayMs: Int) {
    val clamped = delayMs.coerceIn(-5000, 5000)
    _uiState.update { it.copy(subtitleDelayMs = clamped) }
    controller.setSubtitleDelayMs(clamped)
    viewModelScope.launch {
      settingsDataStore.setSubtitleDelayMs(clamped)
    }
  }

  fun setAudioDelayMs(delayMs: Int) {
    val clamped = delayMs.coerceIn(-5000, 5000)
    _uiState.update { it.copy(audioDelayMs = clamped) }
    controller.setAudioDelayMs(clamped)
    viewModelScope.launch {
      settingsDataStore.setAudioDelayMs(clamped)
    }
  }

  fun scanCurrentEpisodeIntroOutro(foundMsgFormat: String, noneMsg: String) {
    val ep = _uiState.value.currentEpisode ?: return
    if (_uiState.value.isScanningIntroOutro) return
    viewModelScope.launch {
      _uiState.update { it.copy(isScanningIntroOutro = true, introOutroScanMessage = null) }
      val result = repository.scanIntroOutroForEpisode(ep.id)
      val updatedEp = repository.getEpisodeWithAnime(ep.id)?.episode ?: ep
      val allEps = repository.observeEpisodes(ep.animeId).first()
      val msg = if (result.hasAny) {
        String.format(foundMsgFormat, result.source)
      } else {
        noneMsg
      }
      _uiState.update {
        it.copy(
          isScanningIntroOutro = false,
          currentEpisode = updatedEp,
          allAnimeEpisodes = allEps,
          introOutroScanMessage = msg
        )
      }
    }
  }

  fun saveIntroOutroSegments(
    introStartMs: Long,
    introEndMs: Long,
    outroStartMs: Long,
    outroEndMs: Long,
    source: String,
    applyToAllEpisodes: Boolean
  ) {
    val ep = _uiState.value.currentEpisode ?: return
    viewModelScope.launch {
      repository.saveIntroOutro(
        episodeId = ep.id,
        animeId = ep.animeId,
        introStartMs = introStartMs,
        introEndMs = introEndMs,
        outroStartMs = outroStartMs,
        outroEndMs = outroEndMs,
        source = source,
        applyToAllEpisodes = applyToAllEpisodes
      )
      val updatedEp = repository.getEpisodeWithAnime(ep.id)?.episode ?: ep
      val allEps = repository.observeEpisodes(ep.animeId).first()
      _uiState.update {
        it.copy(
          currentEpisode = updatedEp,
          allAnimeEpisodes = allEps
        )
      }
    }
  }

  fun addBookmarkAt(positionMs: Long, label: String) {
    val ep = _uiState.value.currentEpisode ?: return
    viewModelScope.launch {
      repository.addBookmark(
        episodeId = ep.id,
        animeId = ep.animeId,
        episodeNumber = ep.number,
        positionMs = positionMs,
        label = label
      )
      val refreshed = repository.observeBookmarksForEpisode(ep.id).first()
      _uiState.update { it.copy(bookmarks = refreshed) }
    }
  }

  fun onSubtitlePicked(uriString: String) {
    val episodeId = _uiState.value.currentEpisode?.id ?: return
    val name = resolveDisplayName(uriString)
    val mime = resolveSubtitleMimeType(uriString, name)
    viewModelScope.launch {
      repository.updateSubtitleUri(episodeId, uriString)
      _uiState.update {
        it.copy(
          subtitleUri = uriString,
          subtitleDisplayName = name,
          subtitleMimeType = mime,
          subtitlesEnabled = true
        )
      }
      controller.setExternalSubtitle(uriString, select = true)
    }
  }

  suspend fun captureFrameToPictures(positionMs: Long): Boolean {
    val ep = _uiState.value.currentEpisode ?: return false
    val liveBitmap = withContext(Dispatchers.Main) {
      controller.captureCurrentFrame()
    }
    val bitmap = liveBitmap ?: withContext(Dispatchers.IO) {
      val retriever = MediaMetadataRetriever()
      var pfd: android.os.ParcelFileDescriptor? = null
      try {
        val uri = Uri.parse(ep.fileUri)
        if (uri.scheme == "content") {
          pfd = contentResolver.openFileDescriptor(uri, "r")
          if (pfd != null) {
            retriever.setDataSource(pfd.fileDescriptor)
          } else {
            retriever.setDataSource(context, uri)
          }
        } else {
          retriever.setDataSource(context, uri)
        }
        retriever.getFrameAtTime(
          positionMs.coerceAtLeast(0L) * 1000L,
          MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        )
      } catch (_: Throwable) {
        null
      } finally {
        runCatching { retriever.release() }
        runCatching { pfd?.close() }
      }
    }
    if (bitmap == null) return false

    return withContext(Dispatchers.IO) {
      val fileName = "AnimePlay_Ep${ep.number}_${System.currentTimeMillis()}.png"
    return@withContext runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
          put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
          put(MediaStore.Images.Media.MIME_TYPE, "image/png")
          put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AnimePlay")
          put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val imageUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
          ?: return@runCatching false
        contentResolver.openOutputStream(imageUri)?.use { out ->
          bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        contentResolver.update(imageUri, values, null, null)
        true
      } else {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "AnimePlay").apply {
          mkdirs()
        }
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { out ->
          bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        true
      }
      }.getOrDefault(false).also {
        bitmap.recycle()
      }
    }
  }

  private fun resolveDisplayName(uriString: String): String {
    val uri = Uri.parse(uriString)
    if (uri.scheme == "content") {
      runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) {
              val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (idx >= 0) return cursor.getString(idx)
            }
          }
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "subtitle.srt"
  }

  private fun resolveSubtitleMimeType(uriString: String, displayName: String?): String {
    val candidate = (displayName ?: uriString).lowercase()
    return if (candidate.endsWith(".ass") || candidate.endsWith(".ssa")) {
      MIME_ASS
    } else {
      MIME_SUBRIP
    }
  }
}
