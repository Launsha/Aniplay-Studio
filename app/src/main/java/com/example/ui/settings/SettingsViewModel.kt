package com.example.ui.settings

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.AppSettings
import com.example.data.preferences.AppSettingsDataStore
import com.example.data.repository.AnimeRepository
import com.example.data.repository.MalSyncRepository
import com.example.data.repository.MalSyncUiState
import com.example.data.scanner.DetectedStorageVolume
import com.example.data.scanner.MediaStoreScanner
import com.example.util.MalXmlExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class FolderEntryUi(
  val key: String,
  val displayLabel: String,
  val isTreeUri: Boolean,
  val isSdCard: Boolean = false
)

data class SettingsUiState(
  val settings: AppSettings = AppSettings(),
  val folders: List<FolderEntryUi> = emptyList(),
  val availableVolumes: List<DetectedStorageVolume> = emptyList(),
  val isScanning: Boolean = false,
  val statusMessage: String? = null,
  val malSync: MalSyncUiState = MalSyncUiState(),
  val thumbnailCacheBytes: Long = 0L,
  val appVersionName: String = "1.0"
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
  @ApplicationContext private val context: Context,
  private val settingsDataStore: AppSettingsDataStore,
  private val repository: AnimeRepository,
  private val malSyncRepository: MalSyncRepository
) : ViewModel() {

  private val statusMessage = MutableStateFlow<String?>(null)
  private val availableVolumes = MutableStateFlow(MediaStoreScanner.detectAvailableStorageVolumes(context))
  private val thumbnailCacheBytes = MutableStateFlow(0L)
  private val appVersionName = resolveAppVersionName()

  init {
    refreshThumbnailCacheSize()
  }

  fun refreshStorageVolumes() {
    availableVolumes.value = MediaStoreScanner.detectAvailableStorageVolumes(context)
  }

  fun refreshThumbnailCacheSize() {
    viewModelScope.launch {
      val bytes = withContext(Dispatchers.IO) {
        val dir = context.cacheDir.resolve("video_thumbs_cache")
        calculateDirBytes(dir)
      }
      thumbnailCacheBytes.value = bytes
    }
  }

  private fun calculateDirBytes(file: File): Long {
    if (!file.exists()) return 0L
    if (file.isFile) return file.length()
    var total = 0L
    file.listFiles()?.forEach { child ->
      total += calculateDirBytes(child)
    }
    return total
  }

  private fun resolveAppVersionName(): String {
    return runCatching {
      val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
          context.packageName,
          PackageManager.PackageInfoFlags.of(0)
        )
      } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
      }
      pkgInfo.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
    }.getOrDefault("1.0")
  }

  val uiState: StateFlow<SettingsUiState> = combine(
    combine(
      settingsDataStore.settingsFlow,
      availableVolumes,
      repository.isScanning
    ) { settings, volumes, scanning ->
      Triple(settings, volumes, scanning)
    },
    combine(
      statusMessage,
      malSyncRepository.syncState,
      thumbnailCacheBytes
    ) { message, malSync, cacheBytes ->
      Triple(message, malSync, cacheBytes)
    }
  ) { (settings, volumes, scanning), (message, malSync, cacheBytes) ->
    val folderItems = buildList {
      settings.scanFolders.sorted().forEach { rel ->
        add(
          FolderEntryUi(
            key = rel,
            displayLabel = "Internal: $rel",
            isTreeUri = false,
            isSdCard = false
          )
        )
      }
      settings.scanTreeUris.sorted().forEach { uriStr ->
        val rel = MediaStoreScanner.extractRelativePathFromTreeUri(uriStr)
        if (rel == null || settings.scanFolders.none { it.equals(rel, ignoreCase = true) }) {
          add(
            FolderEntryUi(
              key = uriStr,
              displayLabel = MediaStoreScanner.extractDisplayFolderLabel(uriStr),
              isTreeUri = true,
              isSdCard = MediaStoreScanner.isSdCardTreeUri(uriStr)
            )
          )
        }
      }
    }

    SettingsUiState(
      settings = settings,
      folders = folderItems,
      availableVolumes = volumes,
      isScanning = scanning,
      statusMessage = message,
      malSync = malSync,
      thumbnailCacheBytes = cacheBytes,
      appVersionName = appVersionName
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = SettingsUiState(appVersionName = appVersionName)
  )

  fun addFolderFromTreeUri(uriString: String) {
    viewModelScope.launch {
      val rel = MediaStoreScanner.extractRelativePathFromTreeUri(uriString)
      settingsDataStore.addScanFolder(relativePath = rel ?: "", treeUri = uriString)
    }
  }

  fun removeFolder(entry: FolderEntryUi) {
    viewModelScope.launch {
      if (entry.isTreeUri) {
        settingsDataStore.removeScanTreeUri(entry.key)
      } else {
        settingsDataStore.removeScanFolder(entry.key)
        uiState.value.settings.scanTreeUris.forEach { treeUri ->
          val rel = MediaStoreScanner.extractRelativePathFromTreeUri(treeUri)
          if (rel != null && rel.equals(entry.key, ignoreCase = true)) {
            settingsDataStore.removeScanTreeUri(treeUri)
          }
        }
      }
    }
  }

  fun scanNow() {
    if (repository.isScanning.value) return
    viewModelScope.launch {
      runCatching {
        repository.scanConfiguredFolders()
      }.onFailure { err ->
        statusMessage.value = err.localizedMessage
      }
    }
  }

  fun setAutoEnrichMal(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setAutoEnrichMal(enabled) }
  }

  // Tampilan
  fun setThemeMode(mode: String) {
    viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
  }

  fun setAccentColorArgb(argb: Long) {
    viewModelScope.launch { settingsDataStore.setAccentColorArgb(argb) }
  }

  fun setHeaderTintFromPoster(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setHeaderTintFromPoster(enabled) }
  }

  fun setPosterGridColumns(columns: Int) {
    viewModelScope.launch { settingsDataStore.setPosterGridColumns(columns) }
  }

  fun setTextSizePreset(preset: String) {
    viewModelScope.launch { settingsDataStore.setTextSizePreset(preset) }
  }

  fun setReduceAnimations(reduce: Boolean) {
    viewModelScope.launch { settingsDataStore.setReduceAnimations(reduce) }
  }

  fun resetAppearanceDefaults(doneMessage: String) {
    viewModelScope.launch {
      settingsDataStore.resetAppearanceDefaults()
      statusMessage.value = doneMessage
    }
  }

  // Pemutar & Kontrol & Seek
  fun setDefaultPlaybackSpeed(speed: Float) {
    viewModelScope.launch { settingsDataStore.setDefaultPlaybackSpeed(speed) }
  }

  fun setRememberPlaybackSpeedMode(mode: String) {
    viewModelScope.launch { settingsDataStore.setRememberPlaybackSpeedMode(mode) }
  }

  fun setResumeBehavior(behavior: String) {
    viewModelScope.launch { settingsDataStore.setResumeBehavior(behavior) }
  }

  fun setShowRemainingTime(show: Boolean) {
    viewModelScope.launch { settingsDataStore.setShowRemainingTime(show) }
  }

  fun setAutoPlayNextEpisode(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setAutoPlayNextEpisode(enabled) }
  }

  fun setAutoEnableSubtitles(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setAutoEnableSubtitles(enabled) }
  }

  fun setWatchedThresholdPercent(percent: Int) {
    viewModelScope.launch { settingsDataStore.setWatchedThresholdPercent(percent) }
  }

  fun setRewindSeconds(seconds: Int) {
    viewModelScope.launch { settingsDataStore.setRewindSeconds(seconds) }
  }

  fun setForwardSeconds(seconds: Int) {
    viewModelScope.launch { settingsDataStore.setForwardSeconds(seconds) }
  }

  fun setLongJumpSeconds(seconds: Int) {
    viewModelScope.launch { settingsDataStore.setLongJumpSeconds(seconds) }
  }

  fun setSwipeSeekSensitivity(sensitivity: String) {
    viewModelScope.launch { settingsDataStore.setSwipeSeekSensitivity(sensitivity) }
  }

  // Video
  fun setHardwareAccelerationMode(mode: String) {
    viewModelScope.launch { settingsDataStore.setHardwareAccelerationMode(mode) }
  }

  fun setVideoPerformanceMode(mode: String) {
    viewModelScope.launch { settingsDataStore.setVideoPerformanceMode(mode) }
  }

  fun setDefaultAspectRatio(ratio: String) {
    viewModelScope.launch { settingsDataStore.setDefaultAspectRatio(ratio) }
  }

  fun setPlayerOrientationMode(mode: String) {
    viewModelScope.launch { settingsDataStore.setPlayerOrientationMode(mode) }
  }

  fun setAutoRotateLock(locked: Boolean) {
    viewModelScope.launch { settingsDataStore.setAutoRotateLock(locked) }
  }

  fun setEnablePictureInPicture(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setEnablePictureInPicture(enabled) }
  }

  fun setKeepScreenOn(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setKeepScreenOn(enabled) }
  }

  // Audio
  fun setAudioOutputMode(mode: String) {
    viewModelScope.launch { settingsDataStore.setAudioOutputMode(mode) }
  }

  fun setAudioEqualizerPreset(preset: String) {
    viewModelScope.launch { settingsDataStore.setAudioEqualizerPreset(preset) }
  }

  fun setAudioBoostPercent(percent: Int) {
    viewModelScope.launch { settingsDataStore.setAudioBoostPercent(percent) }
  }

  fun setSkipSilence(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setSkipSilence(enabled) }
  }

  fun setPreferredAudioLanguage(lang: String) {
    viewModelScope.launch { settingsDataStore.setPreferredAudioLanguage(lang) }
  }

  // Subtitle
  fun setPreferredSubtitleLanguage(lang: String) {
    viewModelScope.launch { settingsDataStore.setPreferredSubtitleLanguage(lang) }
  }

  fun setSubtitleEncoding(encoding: String) {
    viewModelScope.launch { settingsDataStore.setSubtitleEncoding(encoding) }
  }

  fun setSubtitleFontSizeSp(sizeSp: Int) {
    viewModelScope.launch { settingsDataStore.setSubtitleFontSizeSp(sizeSp) }
  }

  fun setSubtitleColorPreset(color: String) {
    viewModelScope.launch { settingsDataStore.setSubtitleColorPreset(color) }
  }

  fun setSubtitleBold(bold: Boolean) {
    viewModelScope.launch { settingsDataStore.setSubtitleBold(bold) }
  }

  fun setSubtitleOutline(outline: Boolean) {
    viewModelScope.launch { settingsDataStore.setSubtitleOutline(outline) }
  }

  fun setSubtitleBackgroundBox(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setSubtitleBackgroundBox(enabled) }
  }

  fun setSubtitleBottomMargin(margin: Int) {
    viewModelScope.launch { settingsDataStore.setSubtitleBottomMargin(margin) }
  }

  fun setSeekJumpSeconds(seconds: Int) {
    viewModelScope.launch { settingsDataStore.setSeekJumpSeconds(seconds) }
  }

  fun setControlsAutoHideSeconds(seconds: Int) {
    viewModelScope.launch { settingsDataStore.setControlsAutoHideSeconds(seconds) }
  }

  fun setEnableBrightnessVolumeGestures(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setEnableBrightnessVolumeGestures(enabled) }
  }

  fun setEnableDoubleTapSeek(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setEnableDoubleTapSeek(enabled) }
  }

  fun setShowClockAndBatteryInPlayer(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setShowClockAndBatteryInPlayer(enabled) }
  }

  fun setSkipIntroDurationSeconds(seconds: Int) {
    viewModelScope.launch { settingsDataStore.setSkipIntroDurationSeconds(seconds) }
  }

  fun setBufferProfile(profile: String) {
    viewModelScope.launch { settingsDataStore.setBufferProfile(profile) }
  }

  fun setSaveWatchHistory(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setSaveWatchHistory(enabled) }
  }

  fun setAutoScanIntroOutro(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setAutoScanIntroOutro(enabled) }
  }

  fun setAutoSkipIntro(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setAutoSkipIntro(enabled) }
  }

  fun setAutoSkipOutro(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setAutoSkipOutro(enabled) }
  }

  fun setEnableHorizontalSwipeSeek(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setEnableHorizontalSwipeSeek(enabled) }
  }

  fun setEnablePinchZoom(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setEnablePinchZoom(enabled) }
  }

  fun setBackgroundAudioPlay(enabled: Boolean) {
    viewModelScope.launch { settingsDataStore.setBackgroundAudioPlay(enabled) }
  }

  fun setNightDimmerPercent(percent: Int) {
    viewModelScope.launch { settingsDataStore.setNightDimmerPercent(percent) }
  }

  fun setDefaultRepeatMode(mode: String) {
    viewModelScope.launch { settingsDataStore.setDefaultRepeatMode(mode) }
  }

  fun setSubtitleDelayMs(delayMs: Int) {
    viewModelScope.launch { settingsDataStore.setSubtitleDelayMs(delayMs) }
  }

  fun resetPlaybackDefaults(doneMessage: String) {
    viewModelScope.launch {
      settingsDataStore.resetPlaybackDefaults()
      statusMessage.value = doneMessage
    }
  }

  // MAL Account OAuth2 & Sync
  fun saveMalClientId(clientId: String) {
    viewModelScope.launch {
      malSyncRepository.saveClientId(clientId)
    }
  }

  fun startMalLogin(clientId: String, onAuthorizeUrlReady: (String) -> Unit) {
    viewModelScope.launch {
      val result = malSyncRepository.startOAuthLogin(clientId)
      result.onSuccess { url ->
        onAuthorizeUrlReady(url)
      }.onFailure { err ->
        statusMessage.value = err.localizedMessage
      }
    }
  }

  fun syncMalNow() {
    viewModelScope.launch {
      malSyncRepository.syncNow()
    }
  }

  fun logoutMal() {
    viewModelScope.launch {
      malSyncRepository.logout()
    }
  }

  fun exportMalXml(targetUri: Uri, successMessage: String) {
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        val library = repository.getLibrarySnapshot()
        val xml = MalXmlExporter.generateMalExportXml(library)
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
          out.write(xml.toByteArray(Charsets.UTF_8))
        }
      }
      statusMessage.value = successMessage
    }
  }

  fun clearThumbnailCache(doneMessage: String) {
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        context.cacheDir.resolve("video_thumbs_cache").deleteRecursively()
      }
      refreshThumbnailCacheSize()
      statusMessage.value = doneMessage
    }
  }

  fun resetWatchStatistics(doneMessage: String) {
    viewModelScope.launch {
      repository.clearWatchStatistics()
      statusMessage.value = doneMessage
    }
  }

  fun consumeMessage() {
    statusMessage.value = null
  }
}
