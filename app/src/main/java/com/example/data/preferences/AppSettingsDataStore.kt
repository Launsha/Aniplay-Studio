package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "animeplay_settings")

data class AppSettings(
  // Folder & MAL
  val scanFolders: Set<String> = emptySet(),
  val scanTreeUris: Set<String> = emptySet(),
  val autoEnrichMal: Boolean = true,
  val duplicateEpisodeCleanupDone: Boolean = false,

  // Onboarding & Celebrations
  val hasCompletedOnboarding: Boolean = false,
  val celebratedMilestones: Set<String> = emptySet(),

  // Tampilan (Appearance)
  val themeMode: String = "dark", // dark, amoled
  val accentColorArgb: Long = 0xFFFF8800L, // Default VLC Orange
  val headerTintFromPoster: Boolean = true,
  val posterGridColumns: Int = 3, // 2, 3
  val textSizePreset: String = "normal", // small, normal, large
  val reduceAnimations: Boolean = false,

  // Playback basics & Resume & Speed memory
  val defaultPlaybackSpeed: Float = 1.0f,
  val rememberPlaybackSpeedMode: String = "global", // global, per_anime
  val resumeBehavior: String = "auto", // auto, ask, restart
  val showRemainingTime: Boolean = false,
  val autoPlayNextEpisode: Boolean = true,
  val autoEnableSubtitles: Boolean = true,
  val watchedThresholdPercent: Int = 90,

  // VLC Video & Hardware Acceleration
  val hardwareAccelerationMode: String = "auto", // auto, hardware, software
  val videoPerformanceMode: String = "balanced", // balanced, power_saver, fast
  val defaultAspectRatio: String = "fit", // fit, fill, 16_9, 4_3, 21_9
  val playerOrientationMode: String = "sensor_landscape", // sensor_landscape, locked_landscape, system
  val autoRotateLock: Boolean = false,
  val enablePictureInPicture: Boolean = true,
  val keepScreenOn: Boolean = true,

  // VLC Audio & Equalizer
  val audioOutputMode: String = "auto", // auto, opensles, audiotrack
  val audioEqualizerPreset: String = "normal",
  val audioBoostPercent: Int = 100, // 100..200
  val skipSilence: Boolean = false,
  val preferredAudioLanguage: String = "jpn", // auto, jpn, eng, ind

  // VLC Subtitle Styling
  val preferredSubtitleLanguage: String = "auto", // auto, ind, eng, jpn
  val subtitleEncoding: String = "auto", // auto, UTF-8, Windows-1252, GBK, Big5, Shift-JIS
  val subtitleFontSizeSp: Int = 18, // 14, 18, 22, 26
  val subtitleColorPreset: String = "white", // white, yellow, orange, cyan
  val subtitleBold: Boolean = false,
  val subtitleOutline: Boolean = true,
  val subtitleBackgroundBox: Boolean = true,
  val subtitleBottomMargin: Int = 16, // 0..64

  // VLC Controls, Seek Jumps, Gestures & Performance
  val seekJumpSeconds: Int = 10, // Legacy mirror kept for compatibility
  val rewindSeconds: Int = 10, // 1..300
  val forwardSeconds: Int = 10, // 1..300
  val longJumpSeconds: Int = 60, // 1..300
  val swipeSeekSensitivity: String = "normal", // low, normal, high
  val controlsAutoHideSeconds: Int = 3, // 2, 3, 5, 0 (manual)
  val enableBrightnessVolumeGestures: Boolean = true,
  val enableDoubleTapSeek: Boolean = true,
  val showClockAndBatteryInPlayer: Boolean = true,
  val skipIntroDurationSeconds: Int = 85, // 1..300
  val bufferProfile: String = "balanced", // low_ram, balanced, high
  val saveWatchHistory: Boolean = true,

  // Pemindai & Skip Intro/Outro + VLC Mobile Extras
  val autoScanIntroOutro: Boolean = true,
  val autoSkipIntro: Boolean = false,
  val autoSkipOutro: Boolean = false,
  val enableHorizontalSwipeSeek: Boolean = true,
  val enablePinchZoom: Boolean = true,
  val backgroundAudioPlay: Boolean = false,
  val nightDimmerPercent: Int = 0, // 0..60
  val defaultRepeatMode: String = "off", // off, one, all
  val subtitleDelayMs: Int = 0, // -5000..5000
  val audioDelayMs: Int = 0, // -5000..5000
  val lastPlayerToolsTab: String = "cepat", // cepat, audio, subtitle, video

  // MyAnimeList Account Metadata (tokens are encrypted separately in MalTokenCryptoStore)
  val malClientId: String = "",
  val malUsername: String = "",
  val malAvatarUrl: String = "",
  val malLastSyncTimestamp: Long = 0L
)

@Singleton
class AppSettingsDataStore @Inject constructor(
  @ApplicationContext private val context: Context
) {

  private object Keys {
    val SCAN_FOLDERS = stringSetPreferencesKey("scan_folders")
    val SCAN_TREE_URIS = stringSetPreferencesKey("scan_tree_uris")
    val AUTO_ENRICH_MAL = booleanPreferencesKey("auto_enrich_mal")
    val DUPLICATE_EPISODE_CLEANUP_DONE = booleanPreferencesKey("duplicate_episode_cleanup_done")
    val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    val CELEBRATED_MILESTONES = stringSetPreferencesKey("celebrated_milestones")

    val THEME_MODE = stringPreferencesKey("theme_mode")
    val ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
    val HEADER_TINT_FROM_POSTER = booleanPreferencesKey("header_tint_from_poster")
    val POSTER_GRID_COLUMNS = intPreferencesKey("poster_grid_columns")
    val TEXT_SIZE_PRESET = stringPreferencesKey("text_size_preset")
    val REDUCE_ANIMATIONS = booleanPreferencesKey("reduce_animations")

    val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
    val REMEMBER_SPEED_MODE = stringPreferencesKey("remember_speed_mode")
    val RESUME_BEHAVIOR = stringPreferencesKey("resume_behavior")
    val SHOW_REMAINING_TIME = booleanPreferencesKey("show_remaining_time")
    val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
    val AUTO_SUBTITLES = booleanPreferencesKey("auto_enable_subtitles")
    val WATCHED_THRESHOLD = intPreferencesKey("watched_threshold_percent")

    val HW_ACCEL_MODE = stringPreferencesKey("hw_accel_mode")
    val VIDEO_PERF_MODE = stringPreferencesKey("video_perf_mode")
    val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
    val PLAYER_ORIENTATION = stringPreferencesKey("player_orientation")
    val AUTO_ROTATE_LOCK = booleanPreferencesKey("auto_rotate_lock")
    val ENABLE_PIP = booleanPreferencesKey("enable_pip")
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")

    val AUDIO_OUTPUT_MODE = stringPreferencesKey("audio_output_mode")
    val AUDIO_EQ_PRESET = stringPreferencesKey("audio_eq_preset")
    val AUDIO_BOOST_PERCENT = intPreferencesKey("audio_boost_percent")
    val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
    val PREFERRED_AUDIO_LANG = stringPreferencesKey("preferred_audio_lang")

    val PREFERRED_SUB_LANG = stringPreferencesKey("preferred_sub_lang")
    val SUBTITLE_ENCODING = stringPreferencesKey("subtitle_encoding")
    val SUBTITLE_FONT_SIZE = intPreferencesKey("subtitle_font_size_sp")
    val SUBTITLE_COLOR_PRESET = stringPreferencesKey("subtitle_color_preset")
    val SUBTITLE_BOLD = booleanPreferencesKey("subtitle_bold")
    val SUBTITLE_OUTLINE = booleanPreferencesKey("subtitle_outline")
    val SUBTITLE_BG_BOX = booleanPreferencesKey("subtitle_bg_box")
    val SUBTITLE_BOTTOM_MARGIN = intPreferencesKey("subtitle_bottom_margin")

    val SEEK_JUMP_SECONDS = intPreferencesKey("seek_jump_seconds")
    val REWIND_SECONDS = intPreferencesKey("rewind_seconds")
    val FORWARD_SECONDS = intPreferencesKey("forward_seconds")
    val LONG_JUMP_SECONDS = intPreferencesKey("long_jump_seconds")
    val SWIPE_SEEK_SENSITIVITY = stringPreferencesKey("swipe_seek_sensitivity")
    val CONTROLS_AUTO_HIDE_SECONDS = intPreferencesKey("controls_auto_hide_seconds")
    val ENABLE_GESTURES = booleanPreferencesKey("enable_gestures")
    val ENABLE_DOUBLE_TAP = booleanPreferencesKey("enable_double_tap")
    val SHOW_CLOCK_BATTERY = booleanPreferencesKey("show_clock_battery")
    val SKIP_INTRO_SECONDS = intPreferencesKey("skip_intro_seconds")
    val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
    val SAVE_WATCH_HISTORY = booleanPreferencesKey("save_watch_history")

    val AUTO_SCAN_INTRO_OUTRO = booleanPreferencesKey("auto_scan_intro_outro")
    val AUTO_SKIP_INTRO = booleanPreferencesKey("auto_skip_intro")
    val AUTO_SKIP_OUTRO = booleanPreferencesKey("auto_skip_outro")
    val HORIZONTAL_SWIPE_SEEK = booleanPreferencesKey("horizontal_swipe_seek")
    val PINCH_ZOOM = booleanPreferencesKey("pinch_zoom")
    val BACKGROUND_AUDIO_PLAY = booleanPreferencesKey("background_audio_play")
    val NIGHT_DIMMER_PERCENT = intPreferencesKey("night_dimmer_percent")
    val DEFAULT_REPEAT_MODE = stringPreferencesKey("default_repeat_mode")
    val SUBTITLE_DELAY_MS = intPreferencesKey("subtitle_delay_ms")
    val AUDIO_DELAY_MS = intPreferencesKey("audio_delay_ms")
    val LAST_PLAYER_TOOLS_TAB = stringPreferencesKey("last_player_tools_tab")

    val MAL_CLIENT_ID = stringPreferencesKey("mal_client_id")
    val MAL_USERNAME = stringPreferencesKey("mal_username")
    val MAL_AVATAR_URL = stringPreferencesKey("mal_avatar_url")
    val MAL_LAST_SYNC_TS = longPreferencesKey("mal_last_sync_ts")
  }

  val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
    // Non-destructive migration fallback from legacy seek_jump_seconds
    val legacyJump = (prefs[Keys.SEEK_JUMP_SECONDS] ?: 10).coerceIn(1, 300)
    val rewindSec = (prefs[Keys.REWIND_SECONDS] ?: legacyJump).coerceIn(1, 300)
    val forwardSec = (prefs[Keys.FORWARD_SECONDS] ?: legacyJump).coerceIn(1, 300)

    AppSettings(
      scanFolders = prefs[Keys.SCAN_FOLDERS] ?: emptySet(),
      scanTreeUris = prefs[Keys.SCAN_TREE_URIS] ?: emptySet(),
      autoEnrichMal = prefs[Keys.AUTO_ENRICH_MAL] ?: true,
      duplicateEpisodeCleanupDone = prefs[Keys.DUPLICATE_EPISODE_CLEANUP_DONE] ?: false,
      hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
      celebratedMilestones = prefs[Keys.CELEBRATED_MILESTONES] ?: emptySet(),
      themeMode = prefs[Keys.THEME_MODE] ?: "dark",
      accentColorArgb = prefs[Keys.ACCENT_COLOR_ARGB] ?: 0xFFFF8800L,
      headerTintFromPoster = prefs[Keys.HEADER_TINT_FROM_POSTER] ?: true,
      posterGridColumns = (prefs[Keys.POSTER_GRID_COLUMNS] ?: 3).coerceIn(2, 3),
      textSizePreset = prefs[Keys.TEXT_SIZE_PRESET] ?: "normal",
      reduceAnimations = prefs[Keys.REDUCE_ANIMATIONS] ?: false,
      defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
      rememberPlaybackSpeedMode = prefs[Keys.REMEMBER_SPEED_MODE] ?: "global",
      resumeBehavior = prefs[Keys.RESUME_BEHAVIOR] ?: "auto",
      showRemainingTime = prefs[Keys.SHOW_REMAINING_TIME] ?: false,
      autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
      autoEnableSubtitles = prefs[Keys.AUTO_SUBTITLES] ?: true,
      watchedThresholdPercent = prefs[Keys.WATCHED_THRESHOLD] ?: 90,
      hardwareAccelerationMode = prefs[Keys.HW_ACCEL_MODE] ?: "auto",
      videoPerformanceMode = prefs[Keys.VIDEO_PERF_MODE] ?: "balanced",
      defaultAspectRatio = (prefs[Keys.DEFAULT_ASPECT_RATIO] ?: "fit").let {
        if (it == "zoom") "fit" else it
      },
      playerOrientationMode = prefs[Keys.PLAYER_ORIENTATION] ?: "sensor_landscape",
      autoRotateLock = prefs[Keys.AUTO_ROTATE_LOCK] ?: false,
      enablePictureInPicture = prefs[Keys.ENABLE_PIP] ?: true,
      keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
      audioOutputMode = prefs[Keys.AUDIO_OUTPUT_MODE] ?: "auto",
      audioEqualizerPreset = prefs[Keys.AUDIO_EQ_PRESET] ?: "normal",
      audioBoostPercent = prefs[Keys.AUDIO_BOOST_PERCENT] ?: 100,
      skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
      preferredAudioLanguage = prefs[Keys.PREFERRED_AUDIO_LANG] ?: "jpn",
      preferredSubtitleLanguage = prefs[Keys.PREFERRED_SUB_LANG] ?: "auto",
      subtitleEncoding = prefs[Keys.SUBTITLE_ENCODING] ?: "auto",
      subtitleFontSizeSp = prefs[Keys.SUBTITLE_FONT_SIZE] ?: 18,
      subtitleColorPreset = prefs[Keys.SUBTITLE_COLOR_PRESET] ?: "white",
      subtitleBold = prefs[Keys.SUBTITLE_BOLD] ?: false,
      subtitleOutline = prefs[Keys.SUBTITLE_OUTLINE] ?: true,
      subtitleBackgroundBox = prefs[Keys.SUBTITLE_BG_BOX] ?: true,
      subtitleBottomMargin = (prefs[Keys.SUBTITLE_BOTTOM_MARGIN] ?: 16).coerceIn(0, 64),
      seekJumpSeconds = rewindSec,
      rewindSeconds = rewindSec,
      forwardSeconds = forwardSec,
      longJumpSeconds = (prefs[Keys.LONG_JUMP_SECONDS] ?: 60).coerceIn(1, 300),
      swipeSeekSensitivity = prefs[Keys.SWIPE_SEEK_SENSITIVITY] ?: "normal",
      controlsAutoHideSeconds = prefs[Keys.CONTROLS_AUTO_HIDE_SECONDS] ?: 3,
      enableBrightnessVolumeGestures = prefs[Keys.ENABLE_GESTURES] ?: true,
      enableDoubleTapSeek = prefs[Keys.ENABLE_DOUBLE_TAP] ?: true,
      showClockAndBatteryInPlayer = prefs[Keys.SHOW_CLOCK_BATTERY] ?: true,
      skipIntroDurationSeconds = (prefs[Keys.SKIP_INTRO_SECONDS] ?: 85).coerceIn(1, 300),
      bufferProfile = prefs[Keys.BUFFER_PROFILE] ?: "balanced",
      saveWatchHistory = prefs[Keys.SAVE_WATCH_HISTORY] ?: true,
      autoScanIntroOutro = prefs[Keys.AUTO_SCAN_INTRO_OUTRO] ?: true,
      autoSkipIntro = prefs[Keys.AUTO_SKIP_INTRO] ?: false,
      autoSkipOutro = prefs[Keys.AUTO_SKIP_OUTRO] ?: false,
      enableHorizontalSwipeSeek = prefs[Keys.HORIZONTAL_SWIPE_SEEK] ?: true,
      enablePinchZoom = prefs[Keys.PINCH_ZOOM] ?: true,
      backgroundAudioPlay = prefs[Keys.BACKGROUND_AUDIO_PLAY] ?: false,
      nightDimmerPercent = prefs[Keys.NIGHT_DIMMER_PERCENT] ?: 0,
      defaultRepeatMode = prefs[Keys.DEFAULT_REPEAT_MODE] ?: "off",
      subtitleDelayMs = prefs[Keys.SUBTITLE_DELAY_MS] ?: 0,
      audioDelayMs = prefs[Keys.AUDIO_DELAY_MS] ?: 0,
      lastPlayerToolsTab = (prefs[Keys.LAST_PLAYER_TOOLS_TAB] ?: "cepat").let {
        if (it in VALID_PLAYER_TOOLS_TABS) it else "cepat"
      },
      malClientId = prefs[Keys.MAL_CLIENT_ID] ?: "",
      malUsername = prefs[Keys.MAL_USERNAME] ?: "",
      malAvatarUrl = prefs[Keys.MAL_AVATAR_URL] ?: "",
      malLastSyncTimestamp = prefs[Keys.MAL_LAST_SYNC_TS] ?: 0L
    )
  }

  suspend fun addScanFolder(relativePath: String, treeUri: String?) {
    val normalized = relativePath.trim().trim('/')
    context.dataStore.edit { prefs ->
      if (normalized.isNotBlank()) {
        val current = prefs[Keys.SCAN_FOLDERS] ?: emptySet()
        prefs[Keys.SCAN_FOLDERS] = current + normalized
      }
      if (!treeUri.isNullOrBlank()) {
        val currentTrees = prefs[Keys.SCAN_TREE_URIS] ?: emptySet()
        prefs[Keys.SCAN_TREE_URIS] = currentTrees + treeUri
      }
    }
  }

  suspend fun addScanTreeUri(treeUri: String) {
    val clean = treeUri.trim()
    if (clean.isBlank()) return
    context.dataStore.edit { prefs ->
      val currentTrees = prefs[Keys.SCAN_TREE_URIS] ?: emptySet()
      prefs[Keys.SCAN_TREE_URIS] = currentTrees + clean
    }
  }

  suspend fun removeScanFolder(folderPath: String) {
    context.dataStore.edit { prefs ->
      val current = prefs[Keys.SCAN_FOLDERS] ?: emptySet()
      prefs[Keys.SCAN_FOLDERS] = current - folderPath
    }
  }

  suspend fun removeScanFoldersMatchingPaths(normalizedPaths: Set<String>) {
    if (normalizedPaths.isEmpty()) return
    context.dataStore.edit { prefs ->
      val current = prefs[Keys.SCAN_FOLDERS] ?: emptySet()
      val filtered = current.filterNot { it.trim().trim('/').lowercase() in normalizedPaths }.toSet()
      if (filtered.size != current.size) {
        prefs[Keys.SCAN_FOLDERS] = filtered
      }
    }
  }

  suspend fun removeScanTreeUri(treeUri: String) {
    context.dataStore.edit { prefs ->
      val current = prefs[Keys.SCAN_TREE_URIS] ?: emptySet()
      prefs[Keys.SCAN_TREE_URIS] = current - treeUri
    }
  }

  suspend fun setDuplicateEpisodeCleanupDone(done: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.DUPLICATE_EPISODE_CLEANUP_DONE] = done }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.HAS_COMPLETED_ONBOARDING] = completed }
  }

  suspend fun markMilestoneCelebrated(milestoneId: String) {
    context.dataStore.edit { prefs ->
      val current = prefs[Keys.CELEBRATED_MILESTONES] ?: emptySet()
      prefs[Keys.CELEBRATED_MILESTONES] = current + milestoneId
    }
  }

  suspend fun setAutoEnrichMal(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTO_ENRICH_MAL] = enabled }
  }

  // Tampilan setters
  suspend fun setThemeMode(mode: String) {
    context.dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode }
  }

  suspend fun setAccentColorArgb(argb: Long) {
    context.dataStore.edit { prefs -> prefs[Keys.ACCENT_COLOR_ARGB] = argb }
  }

  suspend fun setHeaderTintFromPoster(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.HEADER_TINT_FROM_POSTER] = enabled }
  }

  suspend fun setPosterGridColumns(columns: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.POSTER_GRID_COLUMNS] = columns.coerceIn(2, 3) }
  }

  suspend fun setTextSizePreset(preset: String) {
    context.dataStore.edit { prefs -> prefs[Keys.TEXT_SIZE_PRESET] = preset }
  }

  suspend fun setReduceAnimations(reduce: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.REDUCE_ANIMATIONS] = reduce }
  }

  suspend fun resetAppearanceDefaults() {
    context.dataStore.edit { prefs ->
      prefs[Keys.THEME_MODE] = "dark"
      prefs[Keys.ACCENT_COLOR_ARGB] = 0xFFFF8800L
      prefs[Keys.HEADER_TINT_FROM_POSTER] = true
      prefs[Keys.POSTER_GRID_COLUMNS] = 3
      prefs[Keys.TEXT_SIZE_PRESET] = "normal"
      prefs[Keys.REDUCE_ANIMATIONS] = false
    }
  }

  // Playback & Controls setters
  suspend fun setDefaultPlaybackSpeed(speed: Float) {
    context.dataStore.edit { prefs -> prefs[Keys.DEFAULT_SPEED] = speed }
  }

  suspend fun setRememberPlaybackSpeedMode(mode: String) {
    context.dataStore.edit { prefs -> prefs[Keys.REMEMBER_SPEED_MODE] = mode }
  }

  suspend fun setResumeBehavior(behavior: String) {
    context.dataStore.edit { prefs -> prefs[Keys.RESUME_BEHAVIOR] = behavior }
  }

  suspend fun setShowRemainingTime(show: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SHOW_REMAINING_TIME] = show }
  }

  suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTO_PLAY_NEXT] = enabled }
  }

  suspend fun setAutoEnableSubtitles(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTO_SUBTITLES] = enabled }
  }

  suspend fun setWatchedThresholdPercent(percent: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.WATCHED_THRESHOLD] = percent.coerceIn(70, 99) }
  }

  suspend fun setHardwareAccelerationMode(mode: String) {
    context.dataStore.edit { prefs -> prefs[Keys.HW_ACCEL_MODE] = mode }
  }

  suspend fun setVideoPerformanceMode(mode: String) {
    context.dataStore.edit { prefs -> prefs[Keys.VIDEO_PERF_MODE] = mode }
  }

  suspend fun setDefaultAspectRatio(ratio: String) {
    context.dataStore.edit { prefs -> prefs[Keys.DEFAULT_ASPECT_RATIO] = ratio }
  }

  suspend fun setPlayerOrientationMode(mode: String) {
    context.dataStore.edit { prefs -> prefs[Keys.PLAYER_ORIENTATION] = mode }
  }

  suspend fun setAutoRotateLock(locked: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTO_ROTATE_LOCK] = locked }
  }

  suspend fun setEnablePictureInPicture(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.ENABLE_PIP] = enabled }
  }

  suspend fun setKeepScreenOn(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.KEEP_SCREEN_ON] = enabled }
  }

  suspend fun setAudioOutputMode(mode: String) {
    context.dataStore.edit { prefs -> prefs[Keys.AUDIO_OUTPUT_MODE] = mode }
  }

  suspend fun setAudioEqualizerPreset(preset: String) {
    context.dataStore.edit { prefs -> prefs[Keys.AUDIO_EQ_PRESET] = preset }
  }

  suspend fun setAudioBoostPercent(percent: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.AUDIO_BOOST_PERCENT] = percent.coerceIn(100, 200) }
  }

  suspend fun setSkipSilence(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SKIP_SILENCE] = enabled }
  }

  suspend fun setPreferredAudioLanguage(lang: String) {
    context.dataStore.edit { prefs -> prefs[Keys.PREFERRED_AUDIO_LANG] = lang }
  }

  suspend fun setPreferredSubtitleLanguage(lang: String) {
    context.dataStore.edit { prefs -> prefs[Keys.PREFERRED_SUB_LANG] = lang }
  }

  suspend fun setSubtitleEncoding(encoding: String) {
    context.dataStore.edit { prefs -> prefs[Keys.SUBTITLE_ENCODING] = encoding }
  }

  suspend fun setSubtitleFontSizeSp(sizeSp: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.SUBTITLE_FONT_SIZE] = sizeSp.coerceIn(12, 32) }
  }

  suspend fun setSubtitleColorPreset(color: String) {
    context.dataStore.edit { prefs -> prefs[Keys.SUBTITLE_COLOR_PRESET] = color }
  }

  suspend fun setSubtitleBold(bold: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SUBTITLE_BOLD] = bold }
  }

  suspend fun setSubtitleOutline(outline: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SUBTITLE_OUTLINE] = outline }
  }

  suspend fun setSubtitleBackgroundBox(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SUBTITLE_BG_BOX] = enabled }
  }

  suspend fun setSubtitleBottomMargin(margin: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.SUBTITLE_BOTTOM_MARGIN] = margin.coerceIn(0, 64) }
  }

  suspend fun setSeekJumpSeconds(seconds: Int) {
    val clamped = seconds.coerceIn(1, 300)
    context.dataStore.edit { prefs ->
      prefs[Keys.SEEK_JUMP_SECONDS] = clamped
      prefs[Keys.REWIND_SECONDS] = clamped
      prefs[Keys.FORWARD_SECONDS] = clamped
    }
  }

  suspend fun setRewindSeconds(seconds: Int) {
    val clamped = seconds.coerceIn(1, 300)
    context.dataStore.edit { prefs ->
      prefs[Keys.REWIND_SECONDS] = clamped
      prefs[Keys.SEEK_JUMP_SECONDS] = clamped
    }
  }

  suspend fun setForwardSeconds(seconds: Int) {
    val clamped = seconds.coerceIn(1, 300)
    context.dataStore.edit { prefs -> prefs[Keys.FORWARD_SECONDS] = clamped }
  }

  suspend fun setLongJumpSeconds(seconds: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.LONG_JUMP_SECONDS] = seconds.coerceIn(1, 300) }
  }

  suspend fun setSwipeSeekSensitivity(sensitivity: String) {
    context.dataStore.edit { prefs -> prefs[Keys.SWIPE_SEEK_SENSITIVITY] = sensitivity }
  }

  suspend fun setControlsAutoHideSeconds(seconds: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.CONTROLS_AUTO_HIDE_SECONDS] = seconds }
  }

  suspend fun setEnableBrightnessVolumeGestures(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.ENABLE_GESTURES] = enabled }
  }

  suspend fun setEnableDoubleTapSeek(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.ENABLE_DOUBLE_TAP] = enabled }
  }

  suspend fun setShowClockAndBatteryInPlayer(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SHOW_CLOCK_BATTERY] = enabled }
  }

  suspend fun setSkipIntroDurationSeconds(seconds: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.SKIP_INTRO_SECONDS] = seconds.coerceIn(1, 300) }
  }

  suspend fun setBufferProfile(profile: String) {
    context.dataStore.edit { prefs -> prefs[Keys.BUFFER_PROFILE] = profile }
  }

  suspend fun setSaveWatchHistory(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SAVE_WATCH_HISTORY] = enabled }
  }

  suspend fun setAutoScanIntroOutro(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTO_SCAN_INTRO_OUTRO] = enabled }
  }

  suspend fun setAutoSkipIntro(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTO_SKIP_INTRO] = enabled }
  }

  suspend fun setAutoSkipOutro(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTO_SKIP_OUTRO] = enabled }
  }

  suspend fun setEnableHorizontalSwipeSeek(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.HORIZONTAL_SWIPE_SEEK] = enabled }
  }

  suspend fun setEnablePinchZoom(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.PINCH_ZOOM] = enabled }
  }

  suspend fun setBackgroundAudioPlay(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.BACKGROUND_AUDIO_PLAY] = enabled }
  }

  suspend fun setNightDimmerPercent(percent: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.NIGHT_DIMMER_PERCENT] = percent.coerceIn(0, 60) }
  }

  suspend fun setDefaultRepeatMode(mode: String) {
    context.dataStore.edit { prefs -> prefs[Keys.DEFAULT_REPEAT_MODE] = mode }
  }

  suspend fun setSubtitleDelayMs(delayMs: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.SUBTITLE_DELAY_MS] = delayMs.coerceIn(-5000, 5000) }
  }

  suspend fun setAudioDelayMs(delayMs: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.AUDIO_DELAY_MS] = delayMs.coerceIn(-5000, 5000) }
  }

  suspend fun setLastPlayerToolsTab(tab: String) {
    val safeTab = if (tab in VALID_PLAYER_TOOLS_TABS) tab else "cepat"
    context.dataStore.edit { prefs -> prefs[Keys.LAST_PLAYER_TOOLS_TAB] = safeTab }
  }

  // MAL Account setters
  suspend fun setMalClientId(clientId: String) {
    context.dataStore.edit { prefs -> prefs[Keys.MAL_CLIENT_ID] = clientId.trim() }
  }

  suspend fun setMalUserProfile(username: String, avatarUrl: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.MAL_USERNAME] = username
      prefs[Keys.MAL_AVATAR_URL] = avatarUrl
    }
  }

  suspend fun setMalLastSyncTimestamp(timestamp: Long) {
    context.dataStore.edit { prefs -> prefs[Keys.MAL_LAST_SYNC_TS] = timestamp }
  }

  suspend fun clearMalAccountProfile() {
    context.dataStore.edit { prefs ->
      prefs[Keys.MAL_USERNAME] = ""
      prefs[Keys.MAL_AVATAR_URL] = ""
      prefs[Keys.MAL_LAST_SYNC_TS] = 0L
    }
  }

  suspend fun resetPlaybackDefaults() {
    context.dataStore.edit { prefs ->
      prefs[Keys.DEFAULT_SPEED] = 1.0f
      prefs[Keys.REMEMBER_SPEED_MODE] = "global"
      prefs[Keys.RESUME_BEHAVIOR] = "auto"
      prefs[Keys.SHOW_REMAINING_TIME] = false
      prefs[Keys.AUTO_PLAY_NEXT] = true
      prefs[Keys.AUTO_SUBTITLES] = true
      prefs[Keys.WATCHED_THRESHOLD] = 90
      prefs[Keys.HW_ACCEL_MODE] = "auto"
      prefs[Keys.VIDEO_PERF_MODE] = "balanced"
      prefs[Keys.DEFAULT_ASPECT_RATIO] = "fit"
      prefs[Keys.PLAYER_ORIENTATION] = "sensor_landscape"
      prefs[Keys.AUTO_ROTATE_LOCK] = false
      prefs[Keys.ENABLE_PIP] = true
      prefs[Keys.KEEP_SCREEN_ON] = true
      prefs[Keys.AUDIO_OUTPUT_MODE] = "auto"
      prefs[Keys.AUDIO_EQ_PRESET] = "normal"
      prefs[Keys.AUDIO_BOOST_PERCENT] = 100
      prefs[Keys.SKIP_SILENCE] = false
      prefs[Keys.PREFERRED_AUDIO_LANG] = "jpn"
      prefs[Keys.PREFERRED_SUB_LANG] = "auto"
      prefs[Keys.SUBTITLE_ENCODING] = "auto"
      prefs[Keys.SUBTITLE_FONT_SIZE] = 18
      prefs[Keys.SUBTITLE_COLOR_PRESET] = "white"
      prefs[Keys.SUBTITLE_BOLD] = false
      prefs[Keys.SUBTITLE_OUTLINE] = true
      prefs[Keys.SUBTITLE_BG_BOX] = true
      prefs[Keys.SUBTITLE_BOTTOM_MARGIN] = 16
      prefs[Keys.SEEK_JUMP_SECONDS] = 10
      prefs[Keys.REWIND_SECONDS] = 10
      prefs[Keys.FORWARD_SECONDS] = 10
      prefs[Keys.LONG_JUMP_SECONDS] = 60
      prefs[Keys.SWIPE_SEEK_SENSITIVITY] = "normal"
      prefs[Keys.CONTROLS_AUTO_HIDE_SECONDS] = 3
      prefs[Keys.ENABLE_GESTURES] = true
      prefs[Keys.ENABLE_DOUBLE_TAP] = true
      prefs[Keys.SHOW_CLOCK_BATTERY] = true
      prefs[Keys.SKIP_INTRO_SECONDS] = 85
      prefs[Keys.BUFFER_PROFILE] = "balanced"
      prefs[Keys.SAVE_WATCH_HISTORY] = true
      prefs[Keys.AUTO_SCAN_INTRO_OUTRO] = true
      prefs[Keys.AUTO_SKIP_INTRO] = false
      prefs[Keys.AUTO_SKIP_OUTRO] = false
      prefs[Keys.HORIZONTAL_SWIPE_SEEK] = true
      prefs[Keys.PINCH_ZOOM] = true
      prefs[Keys.BACKGROUND_AUDIO_PLAY] = false
      prefs[Keys.NIGHT_DIMMER_PERCENT] = 0
      prefs[Keys.DEFAULT_REPEAT_MODE] = "off"
      prefs[Keys.SUBTITLE_DELAY_MS] = 0
      prefs[Keys.AUDIO_DELAY_MS] = 0
    }
  }

  private companion object {
    val VALID_PLAYER_TOOLS_TABS = setOf("cepat", "audio", "subtitle", "video")
  }
}
