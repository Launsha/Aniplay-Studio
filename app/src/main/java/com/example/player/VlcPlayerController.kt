package com.example.player

import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.player.PlayerTrackOption
import com.example.util.EqualizerPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File
import java.io.FileOutputStream

data class VlcMediaInfo(
  val resolution: String = "",
  val videoCodec: String = "",
  val audioCodec: String = "",
  val bitrate: String = "",
  val decoderType: String = ""
)

data class PlayerChapterOption(
  val index: Int,
  val title: String,
  val timeOffsetMs: Long,
  val durationMs: Long
)

class VlcPlayerController(
  private val context: Context,
  private val contentResolver: ContentResolver
) {

  private data class OpenRequest(
    val fileUri: String,
    val startPositionMs: Long,
    val playbackSpeed: Float,
    val hardwareAccelerationMode: String,
    val bufferProfile: String,
    val preferredAudioLanguage: String,
    val subtitlesEnabled: Boolean,
    val externalSubtitleUri: String?,
    val subtitleDelayMs: Int,
    val audioDelayMs: Int,
    val equalizerPreset: String,
    val audioBoostPercent: Int,
    val aspectRatioMode: String
  )

  private val mainHandler = Handler(Looper.getMainLooper())
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

  private var videoPerformanceMode: String = "balanced"
  private var audioOutputMode: String = "auto"
  private var subtitleFontSizeSp: Int = 18
  private var subtitleColorPreset: String = "white"
  private var subtitleBackgroundBox: Boolean = true
  private var subtitleEncoding: String = "auto"
  private var subtitleBold: Boolean = false
  private var subtitleOutline: Boolean = true
  private var subtitleBottomMargin: Int = 16
  private var pendingPreferredSubLang: String = "auto"

  private var libVLC: LibVLC? = null
  private var mediaPlayer: MediaPlayer? = null
  private var currentPfd: ParcelFileDescriptor? = null
  private var attachedLayout: VLCVideoLayout? = null
  private var isViewAttachedToPlayer = false
  private var isVideoSuppressedInBackground = false
  private var savedVideoTrackId: Int = -1
  private var isDisposed = false

  private var pendingSeekMs: Long = -1L
  private var pendingSpeed: Float = 1.0f
  private var pendingPreferredAudioLang: String = "auto"
  private var pendingSubtitlesEnabled: Boolean = true
  private var pendingExternalSubUri: String? = null
  private var pendingSubtitleDelayMs: Int = 0
  private var pendingAudioDelayMs: Int = 0
  private var pendingEqPreset: String = "normal"
  private var pendingAudioBoostPercent: Int = 100
  private var currentAspectRatioMode: String = "fit"
  private var activeHardwareMode: String = "auto"
  private var appliedInitialTracksForCurrentMedia = false
  private var pendingPauseAfterStart = false
  private var lastOpenRequest: OpenRequest? = null

  private var audioFocusRequest: AudioFocusRequest? = null
  private var hasAudioFocus = false
  private var isNoisyReceiverRegistered = false

  private val becomingNoisyReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
        pause()
      }
    }
  }

  private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
    when (focusChange) {
      AudioManager.AUDIOFOCUS_LOSS,
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
        hasAudioFocus = false
        pause()
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        val duckVol = (pendingAudioBoostPercent * 0.4f).toInt().coerceIn(10, 100)
        runCatching { mediaPlayer?.volume = duckVol }
      }
      AudioManager.AUDIOFOCUS_GAIN -> {
        hasAudioFocus = true
        runCatching { mediaPlayer?.volume = pendingAudioBoostPercent.coerceIn(0, 200) }
      }
    }
  }

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _positionMs = MutableStateFlow(0L)
  val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

  private val _durationMs = MutableStateFlow(0L)
  val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

  private val _isBuffering = MutableStateFlow(false)
  val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

  private val _error = MutableStateFlow<String?>(null)
  val error: StateFlow<String?> = _error.asStateFlow()

  private val _audioTracks = MutableStateFlow<List<PlayerTrackOption>>(emptyList())
  val audioTracks: StateFlow<List<PlayerTrackOption>> = _audioTracks.asStateFlow()

  private val _subtitleTracks = MutableStateFlow<List<PlayerTrackOption>>(emptyList())
  val subtitleTracks: StateFlow<List<PlayerTrackOption>> = _subtitleTracks.asStateFlow()

  private val _mediaInfo = MutableStateFlow(VlcMediaInfo())
  val mediaInfo: StateFlow<VlcMediaInfo> = _mediaInfo.asStateFlow()

  private val _chapters = MutableStateFlow<List<PlayerChapterOption>>(emptyList())
  val chapters: StateFlow<List<PlayerChapterOption>> = _chapters.asStateFlow()

  private val _currentChapterIndex = MutableStateFlow(-1)
  val currentChapterIndex: StateFlow<Int> = _currentChapterIndex.asStateFlow()

  private val _endReachedCount = MutableStateFlow(0L)
  val endReachedCount: StateFlow<Long> = _endReachedCount.asStateFlow()

  private fun ensureInitialized(): Pair<LibVLC, MediaPlayer> {
    val existingVlc = libVLC
    val existingPlayer = mediaPlayer
    if (existingVlc != null && existingPlayer != null) {
      return existingVlc to existingPlayer
    }

    val textScale = when (subtitleFontSizeSp) {
      14 -> 80
      22 -> 125
      26 -> 150
      else -> 100
    }
    val freetypeColor = when (subtitleColorPreset) {
      "yellow" -> 16776960
      "orange" -> 16746496
      "cyan" -> 65535
      else -> 16777215
    }
    val bgOpacity = if (subtitleBackgroundBox) 145 else 0
    val outlineThickness = if (subtitleOutline) 3 else 0
    val safeMargin = subtitleBottomMargin.coerceIn(0, 64)

    val args = arrayListOf(
      "--no-video-title-show",
      "--audio-time-stretch",
      "--sub-text-scale=$textScale",
      "--freetype-color=$freetypeColor",
      "--freetype-background-opacity=$bgOpacity",
      "--freetype-outline-thickness=$outlineThickness",
      "--sub-margin=$safeMargin"
    )
    if (subtitleBold) {
      args.add("--freetype-bold")
    }
    if (subtitleEncoding in ALLOWED_SUBTITLE_ENCODINGS) {
      args.add("--subsdec-encoding=$subtitleEncoding")
    }
    when (videoPerformanceMode) {
      "fast" -> {
        args.add("--avcodec-skiploopfilter=4")
        args.add("--avcodec-fast")
        args.add("--drop-late-frames")
        args.add("--skip-frames")
      }
      "power_saver" -> {
        args.add("--avcodec-skiploopfilter=2")
      }
    }
    when (audioOutputMode) {
      "opensles" -> args.add("--aout=opensles")
      "audiotrack" -> args.add("--aout=android_audiotrack")
    }

    val newVlc = runCatching { LibVLC(context, args) }.getOrElse {
      LibVLC(context, arrayListOf("--no-video-title-show", "--audio-time-stretch"))
    }
    val newPlayer = MediaPlayer(newVlc).apply {
      setEventListener { event ->
        handleVlcEvent(event)
      }
    }
    libVLC = newVlc
    mediaPlayer = newPlayer

    if (!isNoisyReceiverRegistered) {
      runCatching {
        ContextCompat.registerReceiver(
          context,
          becomingNoisyReceiver,
          IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
          ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isNoisyReceiverRegistered = true
      }
    }

    val layout = attachedLayout
    if (layout != null && !isVideoSuppressedInBackground && !isViewAttachedToPlayer) {
      runCatching {
        newPlayer.attachViews(layout, null, true, true)
        isViewAttachedToPlayer = true
        applyScaleTypeInternal(currentAspectRatioMode)
      }
    }
    return newVlc to newPlayer
  }

  private fun handleVlcEvent(event: MediaPlayer.Event) {
    when (event.type) {
      MediaPlayer.Event.Opening -> {
        _isBuffering.value = true
      }
      MediaPlayer.Event.Buffering -> {
        _isBuffering.value = event.buffering < 100f
      }
      MediaPlayer.Event.Playing -> {
        _isPlaying.value = true
        _isBuffering.value = false
        _error.value = null
        mainHandler.post {
          if (isDisposed) return@post
          val player = mediaPlayer ?: return@post
          requestAudioFocusIfNeeded()
          if (pendingSeekMs > 0L) {
            val target = pendingSeekMs
            pendingSeekMs = -1L
            runCatching { player.time = target }
            _positionMs.value = target
          }
          runCatching { player.rate = pendingSpeed }
          applyEqualizerAndBoostInternal(pendingEqPreset, pendingAudioBoostPercent)
          runCatching { player.spuDelay = pendingSubtitleDelayMs * 1000L }
          runCatching { player.audioDelay = pendingAudioDelayMs * 1000L }
          applyScaleTypeInternal(currentAspectRatioMode)

          val len = runCatching { player.length }.getOrDefault(0L)
          if (len > 0L) _durationMs.value = len

          if (!appliedInitialTracksForCurrentMedia) {
            appliedInitialTracksForCurrentMedia = true
            applyInitialAudioPreference()
            applyInitialSubtitlePreference()
          }
          refreshTracksInternal()
          refreshChaptersInternal()
          refreshMediaInfoInternal()
          if (pendingPauseAfterStart) {
            pendingPauseAfterStart = false
            runCatching {
              if (player.isPlaying) {
                player.pause()
              }
            }
            _isPlaying.value = false
            abandonAudioFocus()
          }
        }
      }
      MediaPlayer.Event.Paused -> {
        _isPlaying.value = false
        _isBuffering.value = false
      }
      MediaPlayer.Event.Stopped -> {
        _isPlaying.value = false
        _isBuffering.value = false
        abandonAudioFocus()
      }
      MediaPlayer.Event.TimeChanged -> {
        _positionMs.value = event.timeChanged.coerceAtLeast(0L)
        mainHandler.post {
          if (isDisposed) return@post
          val player = mediaPlayer ?: return@post
          val len = runCatching { player.length }.getOrDefault(0L)
          if (len > 0L && _durationMs.value != len) {
            _durationMs.value = len
          }
          if (_chapters.value.isNotEmpty()) {
            val chIdx = runCatching { player.chapter }.getOrDefault(-1)
            if (chIdx != _currentChapterIndex.value) {
              _currentChapterIndex.value = chIdx
            }
          }
        }
      }
      MediaPlayer.Event.LengthChanged -> {
        if (event.lengthChanged > 0L) {
          _durationMs.value = event.lengthChanged
        }
      }
      MediaPlayer.Event.Vout -> {
        mainHandler.post {
          if (isDisposed) return@post
          applyScaleTypeInternal(currentAspectRatioMode)
          refreshChaptersInternal()
          refreshMediaInfoInternal()
        }
      }
      MediaPlayer.Event.ESAdded,
      MediaPlayer.Event.ESDeleted,
      MediaPlayer.Event.ESSelected -> {
        mainHandler.post {
          if (isDisposed) return@post
          refreshTracksInternal()
          refreshChaptersInternal()
          refreshMediaInfoInternal()
        }
      }
      MediaPlayer.Event.EndReached -> {
        _isPlaying.value = false
        _isBuffering.value = false
        abandonAudioFocus()
        _endReachedCount.value = _endReachedCount.value + 1L
      }
      MediaPlayer.Event.EncounteredError -> {
        _isPlaying.value = false
        _isBuffering.value = false
        abandonAudioFocus()
        _error.value = "vlc_playback_error"
      }
    }
  }

  fun configureSubtitleAppearance(
    fontSizeSp: Int,
    colorPreset: String,
    backgroundBox: Boolean
  ) {
    if (isDisposed) return
    subtitleFontSizeSp = fontSizeSp
    subtitleColorPreset = colorPreset
    subtitleBackgroundBox = backgroundBox
  }

  fun updateSubtitleAppearanceLive(
    fontSizeSp: Int,
    colorPreset: String,
    backgroundBox: Boolean,
    bold: Boolean,
    outline: Boolean
  ) {
    if (isDisposed) return
    val changed =
      this.subtitleFontSizeSp != fontSizeSp ||
        this.subtitleColorPreset != colorPreset ||
        this.subtitleBackgroundBox != backgroundBox ||
        this.subtitleBold != bold ||
        this.subtitleOutline != outline
    this.subtitleFontSizeSp = fontSizeSp
    this.subtitleColorPreset = colorPreset
    this.subtitleBackgroundBox = backgroundBox
    this.subtitleBold = bold
    this.subtitleOutline = outline
    if (!changed) return

    val req = lastOpenRequest ?: return
    if (libVLC == null && mediaPlayer == null) return

    val resumePos = _positionMs.value.coerceAtLeast(0L)
    val wasPlaying = _isPlaying.value

    val oldPlayer = mediaPlayer
    if (oldPlayer != null) {
      runCatching { oldPlayer.setEventListener(null) }
      runCatching { oldPlayer.setEqualizer(null) }
      runCatching { oldPlayer.stop() }
      if (isViewAttachedToPlayer) {
        runCatching { oldPlayer.detachViews() }
        isViewAttachedToPlayer = false
      }
      runCatching { oldPlayer.release() }
    }
    mediaPlayer = null
    runCatching { libVLC?.release() }
    libVLC = null
    closeCurrentPfd()

    openMediaInternal(
      request = req.copy(
        startPositionMs = resumePos,
        playbackSpeed = pendingSpeed,
        hardwareAccelerationMode = activeHardwareMode,
        preferredAudioLanguage = pendingPreferredAudioLang,
        subtitlesEnabled = pendingSubtitlesEnabled,
        externalSubtitleUri = pendingExternalSubUri,
        subtitleDelayMs = pendingSubtitleDelayMs,
        audioDelayMs = pendingAudioDelayMs,
        equalizerPreset = pendingEqPreset,
        audioBoostPercent = pendingAudioBoostPercent,
        aspectRatioMode = currentAspectRatioMode
      ),
      pauseAfterStart = !wasPlaying
    )
  }

  fun configureVlcOptions(
    videoPerformanceMode: String,
    audioOutputMode: String,
    subtitleFontSizeSp: Int,
    subtitleColorPreset: String,
    subtitleBackgroundBox: Boolean,
    subtitleEncoding: String,
    subtitleBold: Boolean,
    subtitleOutline: Boolean,
    subtitleBottomMargin: Int,
    preferredSubtitleLanguage: String
  ) {
    if (isDisposed) return
    this.videoPerformanceMode = if (videoPerformanceMode in ALLOWED_VIDEO_PERF_MODES) {
      videoPerformanceMode
    } else {
      "balanced"
    }
    this.audioOutputMode = if (audioOutputMode in ALLOWED_AUDIO_OUTPUT_MODES) {
      audioOutputMode
    } else {
      "auto"
    }
    this.subtitleFontSizeSp = subtitleFontSizeSp
    this.subtitleColorPreset = subtitleColorPreset
    this.subtitleBackgroundBox = subtitleBackgroundBox
    this.subtitleEncoding = if (subtitleEncoding in ALLOWED_SUBTITLE_ENCODINGS) {
      subtitleEncoding
    } else {
      "auto"
    }
    this.subtitleBold = subtitleBold
    this.subtitleOutline = subtitleOutline
    this.subtitleBottomMargin = subtitleBottomMargin.coerceIn(0, 64)
    this.pendingPreferredSubLang = if (preferredSubtitleLanguage in ALLOWED_LANG_PREFS) {
      preferredSubtitleLanguage
    } else {
      "auto"
    }
  }

  fun attachView(layout: VLCVideoLayout) {
    if (isDisposed) return
    if (attachedLayout === layout && isViewAttachedToPlayer) return
    val player = mediaPlayer
    if (player != null && isViewAttachedToPlayer) {
      runCatching { player.detachViews() }
      isViewAttachedToPlayer = false
    }
    attachedLayout = layout
    if (player != null && !isVideoSuppressedInBackground) {
      runCatching {
        player.attachViews(layout, null, true, true)
        isViewAttachedToPlayer = true
        applyScaleTypeInternal(currentAspectRatioMode)
      }
    }
  }

  fun detachView(layout: VLCVideoLayout) {
    if (isDisposed) return
    if (attachedLayout === layout) {
      if (isViewAttachedToPlayer) {
        runCatching { mediaPlayer?.detachViews() }
        isViewAttachedToPlayer = false
      }
      attachedLayout = null
    }
  }

  fun onAppBackgrounded(keepAudioPlaying: Boolean) {
    if (isDisposed || isVideoSuppressedInBackground) return
    isVideoSuppressedInBackground = true
    val player = mediaPlayer ?: return
    if (!keepAudioPlaying) {
      pause()
    } else {
      val currentVTrack = runCatching { player.videoTrack }.getOrDefault(-1)
      if (currentVTrack != -1) {
        savedVideoTrackId = currentVTrack
        runCatching { player.setVideoTrack(-1) }
      }
    }
    if (isViewAttachedToPlayer) {
      runCatching { player.detachViews() }
      isViewAttachedToPlayer = false
    }
  }

  fun onAppForegrounded() {
    if (isDisposed || !isVideoSuppressedInBackground) return
    isVideoSuppressedInBackground = false
    val player = mediaPlayer ?: return
    val layout = attachedLayout
    if (layout != null && !isViewAttachedToPlayer) {
      runCatching {
        player.attachViews(layout, null, true, true)
        isViewAttachedToPlayer = true
        applyScaleTypeInternal(currentAspectRatioMode)
      }
    }
    if (savedVideoTrackId != -1) {
      val trackToRestore = savedVideoTrackId
      savedVideoTrackId = -1
      runCatching { player.setVideoTrack(trackToRestore) }
    }
  }

  fun openMedia(
    fileUri: String,
    startPositionMs: Long,
    playbackSpeed: Float,
    hardwareAccelerationMode: String,
    bufferProfile: String,
    preferredAudioLanguage: String,
    subtitlesEnabled: Boolean,
    externalSubtitleUri: String?,
    subtitleDelayMs: Int,
    audioDelayMs: Int,
    equalizerPreset: String,
    audioBoostPercent: Int,
    aspectRatioMode: String
  ) {
    if (isDisposed) return
    val request = OpenRequest(
      fileUri = fileUri,
      startPositionMs = startPositionMs,
      playbackSpeed = playbackSpeed,
      hardwareAccelerationMode = hardwareAccelerationMode,
      bufferProfile = bufferProfile,
      preferredAudioLanguage = preferredAudioLanguage,
      subtitlesEnabled = subtitlesEnabled,
      externalSubtitleUri = externalSubtitleUri,
      subtitleDelayMs = subtitleDelayMs,
      audioDelayMs = audioDelayMs,
      equalizerPreset = equalizerPreset,
      audioBoostPercent = audioBoostPercent,
      aspectRatioMode = aspectRatioMode
    )
    openMediaInternal(request, pauseAfterStart = false)
  }

  private fun openMediaInternal(
    request: OpenRequest,
    pauseAfterStart: Boolean
  ) {
    if (isDisposed) return
    val (vlc, player) = ensureInitialized()
    lastOpenRequest = request

    runCatching { player.stop() }
    closeCurrentPfd()

    _error.value = null
    _isBuffering.value = true
    _isPlaying.value = false
    _audioTracks.value = emptyList()
    _subtitleTracks.value = emptyList()
    _chapters.value = emptyList()
    _currentChapterIndex.value = -1
    _mediaInfo.value = VlcMediaInfo()

    pendingPauseAfterStart = pauseAfterStart
    pendingSeekMs = request.startPositionMs.coerceAtLeast(0L)
    _positionMs.value = if (pendingSeekMs > 0L) pendingSeekMs else 0L
    _durationMs.value = 0L
    pendingSpeed = request.playbackSpeed
    pendingPreferredAudioLang = request.preferredAudioLanguage
    pendingSubtitlesEnabled = request.subtitlesEnabled
    pendingExternalSubUri = request.externalSubtitleUri
    pendingSubtitleDelayMs = request.subtitleDelayMs
    pendingAudioDelayMs = request.audioDelayMs
    pendingEqPreset = request.equalizerPreset
    pendingAudioBoostPercent = request.audioBoostPercent
    currentAspectRatioMode = request.aspectRatioMode
    activeHardwareMode = request.hardwareAccelerationMode
    savedVideoTrackId = -1
    appliedInitialTracksForCurrentMedia = false

    val media = createMediaFromUri(vlc, request.fileUri)
    if (media == null) {
      pendingPauseAfterStart = false
      _isBuffering.value = false
      _error.value = "cannot_open_uri"
      return
    }

    when (request.hardwareAccelerationMode) {
      "hardware" -> media.setHWDecoderEnabled(true, true)
      "software" -> media.setHWDecoderEnabled(false, false)
      else -> media.setHWDecoderEnabled(true, false)
    }

    val cachingMs = when (request.bufferProfile) {
      "low_ram" -> 300
      "high" -> 1500
      else -> 600
    }
    media.addOption(":file-caching=$cachingMs")

    requestAudioFocusIfNeeded()
    runCatching {
      player.media = media
      media.release()
      player.play()
    }.onFailure {
      runCatching { media.release() }
      pendingPauseAfterStart = false
      _isBuffering.value = false
      _error.value = "vlc_start_failed"
    }
  }

  fun retryWithSoftwareDecoder(resumePositionMs: Long) {
    val req = lastOpenRequest ?: return
    openMedia(
      fileUri = req.fileUri,
      startPositionMs = resumePositionMs.coerceAtLeast(0L),
      playbackSpeed = pendingSpeed,
      hardwareAccelerationMode = "software",
      bufferProfile = req.bufferProfile,
      preferredAudioLanguage = pendingPreferredAudioLang,
      subtitlesEnabled = pendingSubtitlesEnabled,
      externalSubtitleUri = pendingExternalSubUri,
      subtitleDelayMs = pendingSubtitleDelayMs,
      audioDelayMs = pendingAudioDelayMs,
      equalizerPreset = pendingEqPreset,
      audioBoostPercent = pendingAudioBoostPercent,
      aspectRatioMode = currentAspectRatioMode
    )
  }

  fun replayFromStart() {
    val req = lastOpenRequest ?: return
    openMedia(
      fileUri = req.fileUri,
      startPositionMs = 0L,
      playbackSpeed = pendingSpeed,
      hardwareAccelerationMode = activeHardwareMode,
      bufferProfile = req.bufferProfile,
      preferredAudioLanguage = pendingPreferredAudioLang,
      subtitlesEnabled = pendingSubtitlesEnabled,
      externalSubtitleUri = pendingExternalSubUri,
      subtitleDelayMs = pendingSubtitleDelayMs,
      audioDelayMs = pendingAudioDelayMs,
      equalizerPreset = pendingEqPreset,
      audioBoostPercent = pendingAudioBoostPercent,
      aspectRatioMode = currentAspectRatioMode
    )
  }

  private fun createMediaFromUri(vlc: LibVLC, uriString: String): Media? {
    val uri = Uri.parse(uriString)
    if (uri.scheme == "http" || uri.scheme == "https") {
      return runCatching { Media(vlc, uri) }.getOrNull()
    }
    val pfd = runCatching {
      when (uri.scheme) {
        "content" -> contentResolver.openFileDescriptor(uri, "r")
        "file" -> uri.path?.let {
          ParcelFileDescriptor.open(File(it), ParcelFileDescriptor.MODE_READ_ONLY)
        }
        else -> {
          val file = File(uriString)
          if (file.exists()) {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
          } else {
            contentResolver.openFileDescriptor(uri, "r")
          }
        }
      }
    }.getOrNull() ?: return null

    currentPfd = pfd
    return runCatching { Media(vlc, pfd.fileDescriptor) }.getOrNull()
  }

  fun play() {
    if (isDisposed) return
    val player = mediaPlayer ?: return
    requestAudioFocusIfNeeded()
    runCatching { player.play() }
  }

  fun pause() {
    if (isDisposed) return
    val player = mediaPlayer ?: return
    runCatching {
      if (player.isPlaying) {
        player.pause()
      }
    }
    abandonAudioFocus()
  }

  fun seekTo(positionMs: Long) {
    if (isDisposed) return
    val player = mediaPlayer ?: return
    val maxDur = _durationMs.value.takeIf { it > 0L } ?: Long.MAX_VALUE
    val clamped = positionMs.coerceIn(0L, maxDur)
    _positionMs.value = clamped
    runCatching { player.time = clamped }
  }

  fun setPlaybackSpeed(speed: Float) {
    pendingSpeed = speed
    if (isDisposed) return
    runCatching { mediaPlayer?.rate = speed }
  }

  fun setAspectRatioMode(mode: String) {
    currentAspectRatioMode = mode
    if (isDisposed) return
    applyScaleTypeInternal(mode)
  }

  fun setEqualizerAndBoost(presetKey: String, boostPercent: Int) {
    pendingEqPreset = presetKey
    pendingAudioBoostPercent = boostPercent.coerceIn(0, 200)
    if (isDisposed) return
    applyEqualizerAndBoostInternal(pendingEqPreset, pendingAudioBoostPercent)
  }

  fun selectAudioTrack(trackId: Int) {
    if (isDisposed) return
    val player = mediaPlayer ?: return
    runCatching {
      player.setAudioTrack(trackId)
      refreshTracksInternal()
    }
  }

  fun selectSubtitleTrack(trackId: Int) {
    pendingSubtitlesEnabled = trackId != -1
    if (isDisposed) return
    val player = mediaPlayer ?: return
    runCatching {
      player.setSpuTrack(trackId)
      refreshTracksInternal()
    }
  }

  fun setSubtitlesEnabled(enabled: Boolean) {
    pendingSubtitlesEnabled = enabled
    if (isDisposed) return
    val player = mediaPlayer ?: return
    runCatching {
      if (!enabled) {
        player.setSpuTrack(-1)
      } else {
        val current = player.spuTrack
        if (current == -1) {
          val firstValid = player.spuTracks?.firstOrNull { it != null && it.id != -1 }
          if (firstValid != null) {
            player.setSpuTrack(firstValid.id)
          } else {
            pendingExternalSubUri?.let { addExternalSubtitleInternal(it, select = true) }
          }
        }
      }
      refreshTracksInternal()
    }
  }

  fun setExternalSubtitle(uriString: String?, select: Boolean) {
    pendingExternalSubUri = uriString
    pendingSubtitlesEnabled = select
    if (isDisposed || uriString.isNullOrBlank()) return
    addExternalSubtitleInternal(uriString, select)
  }

  fun setSubtitleDelayMs(delayMs: Int) {
    pendingSubtitleDelayMs = delayMs
    if (isDisposed) return
    runCatching {
      mediaPlayer?.setSpuDelay(delayMs * 1000L)
    }
  }

  fun setAudioDelayMs(delayMs: Int) {
    pendingAudioDelayMs = delayMs
    if (isDisposed) return
    runCatching {
      mediaPlayer?.setAudioDelay(delayMs * 1000L)
    }
  }

  fun selectChapter(chapterIndex: Int) {
    if (isDisposed) return
    val player = mediaPlayer ?: return
    val list = _chapters.value
    if (chapterIndex !in list.indices) return
    runCatching {
      player.chapter = chapterIndex
      _currentChapterIndex.value = chapterIndex
      val targetTime = list[chapterIndex].timeOffsetMs
      if (targetTime >= 0L) {
        _positionMs.value = targetTime
      }
    }
  }

  fun previousChapter(): Boolean {
    val list = _chapters.value
    if (list.isEmpty()) return false
    val cur = _currentChapterIndex.value.coerceAtLeast(0)
    val target = (cur - 1).coerceAtLeast(0)
    selectChapter(target)
    return true
  }

  fun nextChapter(): Boolean {
    val list = _chapters.value
    if (list.isEmpty()) return false
    val cur = _currentChapterIndex.value.coerceAtLeast(-1)
    val target = (cur + 1).coerceAtMost(list.lastIndex)
    selectChapter(target)
    return true
  }

  fun captureCurrentFrame(): Bitmap? {
    if (isDisposed) return null
    val layout = attachedLayout ?: return null
    val textureView = findTextureView(layout) ?: return null
    return runCatching { textureView.bitmap }.getOrNull()
  }

  private fun findTextureView(view: View): TextureView? {
    if (view is TextureView && view.isAvailable) return view
    if (view is ViewGroup) {
      for (i in 0 until view.childCount) {
        val found = findTextureView(view.getChildAt(i))
        if (found != null) return found
      }
    }
    return null
  }

  fun clearError() {
    _error.value = null
  }

  fun release() {
    if (isDisposed) return
    isDisposed = true
    mainHandler.removeCallbacksAndMessages(null)
    if (isNoisyReceiverRegistered) {
      runCatching { context.unregisterReceiver(becomingNoisyReceiver) }
      isNoisyReceiverRegistered = false
    }
    abandonAudioFocus()

    val player = mediaPlayer
    if (player != null) {
      runCatching { player.setEventListener(null) }
      runCatching { player.setEqualizer(null) }
      runCatching { player.stop() }
      if (isViewAttachedToPlayer) {
        runCatching { player.detachViews() }
        isViewAttachedToPlayer = false
      }
      runCatching { player.release() }
    }
    attachedLayout = null
    mediaPlayer = null

    runCatching { libVLC?.release() }
    libVLC = null

    closeCurrentPfd()
  }

  private fun closeCurrentPfd() {
    runCatching { currentPfd?.close() }
    currentPfd = null
  }

  private fun requestAudioFocusIfNeeded() {
    if (hasAudioFocus) return
    val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
        )
        .setOnAudioFocusChangeListener(audioFocusChangeListener)
        .build()
        .also { audioFocusRequest = it }
      audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    } else {
      @Suppress("DEPRECATION")
      audioManager.requestAudioFocus(
        audioFocusChangeListener,
        AudioManager.STREAM_MUSIC,
        AudioManager.AUDIOFOCUS_GAIN
      ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }
    hasAudioFocus = granted
  }

  private fun abandonAudioFocus() {
    if (!hasAudioFocus) return
    hasAudioFocus = false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      audioFocusRequest?.let { req ->
        runCatching { audioManager.abandonAudioFocusRequest(req) }
      }
    } else {
      @Suppress("DEPRECATION")
      audioManager.abandonAudioFocus(audioFocusChangeListener)
    }
  }

  private fun applyScaleTypeInternal(mode: String) {
    val player = mediaPlayer ?: return
    val layout = attachedLayout ?: return
    if (!isViewAttachedToPlayer) return
    runCatching {
      when (mode) {
        "fill" -> {
          player.videoScale = MediaPlayer.ScaleType.SURFACE_FILL
          player.setScale(0f)
          if (layout.width > 0 && layout.height > 0) {
            player.setAspectRatio("${layout.width}:${layout.height}")
          } else {
            player.setAspectRatio(null)
          }
        }
        "16_9" -> {
          player.videoScale = MediaPlayer.ScaleType.SURFACE_16_9
          player.setAspectRatio("16:9")
          player.setScale(0f)
        }
        "4_3" -> {
          player.videoScale = MediaPlayer.ScaleType.SURFACE_4_3
          player.setAspectRatio("4:3")
          player.setScale(0f)
        }
        "21_9" -> {
          player.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
          player.setAspectRatio("21:9")
          player.setScale(0f)
        }
        else -> {
          player.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
          player.setAspectRatio(null)
          player.setScale(0f)
        }
      }
    }
  }

  private fun applyEqualizerAndBoostInternal(presetKey: String, boostPercent: Int) {
    val player = mediaPlayer ?: return
    runCatching {
      val eq = if (presetKey != "normal") {
        val bandCount = MediaPlayer.Equalizer.getBandCount()
        MediaPlayer.Equalizer.create().apply {
          for (i in 0 until bandCount) {
            val ampDb = (EqualizerPresets.bandRatio(presetKey, i, bandCount) * 12f).coerceIn(-20f, 20f)
            setAmp(i, ampDb)
          }
        }
      } else {
        null
      }
      player.setEqualizer(eq)
      player.volume = boostPercent.coerceIn(0, 200)
    }
  }

  private fun applyInitialAudioPreference() {
    if (pendingPreferredAudioLang == "auto") return
    val player = mediaPlayer ?: return
    val tracks = runCatching { player.audioTracks }.getOrNull() ?: return
    val keywords = when (pendingPreferredAudioLang.lowercase()) {
      "jpn", "ja" -> listOf("jpn", "ja", "japanese", "jepang")
      "eng", "en" -> listOf("eng", "en", "english", "inggris")
      "ind", "id" -> listOf("ind", "id", "indonesian", "indonesia")
      else -> listOf(pendingPreferredAudioLang.lowercase())
    }
    val matched = tracks.firstOrNull { desc ->
      if (desc == null || desc.id == -1) return@firstOrNull false
      val lower = desc.name.orEmpty().lowercase()
      keywords.any { kw -> lower.contains(kw) }
    }
    if (matched != null) {
      runCatching { player.setAudioTrack(matched.id) }
    }
  }

  private fun applyInitialSubtitlePreference() {
    val player = mediaPlayer ?: return
    val extSub = pendingExternalSubUri
    if (!extSub.isNullOrBlank()) {
      addExternalSubtitleInternal(extSub, select = pendingSubtitlesEnabled)
    }
    if (!pendingSubtitlesEnabled) {
      runCatching { player.setSpuTrack(-1) }
      return
    }
    if (extSub.isNullOrBlank() && pendingPreferredSubLang != "auto") {
      val tracks = runCatching { player.spuTracks }.getOrNull() ?: return
      val keywords = when (pendingPreferredSubLang.lowercase()) {
        "ind", "id" -> listOf("ind", "id", "indonesian", "indonesia")
        "eng", "en" -> listOf("eng", "en", "english", "inggris")
        "jpn", "ja" -> listOf("jpn", "ja", "japanese", "jepang")
        else -> listOf(pendingPreferredSubLang.lowercase())
      }
      val matched = tracks.firstOrNull { desc ->
        if (desc == null || desc.id == -1) return@firstOrNull false
        val lower = desc.name.orEmpty().lowercase()
        keywords.any { kw -> lower.contains(kw) }
      }
      if (matched != null) {
        runCatching { player.setSpuTrack(matched.id) }
      }
    }
  }

  private fun addExternalSubtitleInternal(uriString: String, select: Boolean) {
    val player = mediaPlayer ?: return
    val playableUri = resolvePlayableSubtitleUri(uriString) ?: return
    runCatching {
      player.addSlave(IMedia.Slave.Type.Subtitle, playableUri, select)
      refreshTracksInternal()
    }
  }

  private fun resolvePlayableSubtitleUri(uriString: String): Uri? {
    val uri = Uri.parse(uriString)
    if (uri.scheme == "file") return uri
    if (uri.scheme != "content") {
      val file = File(uriString)
      return if (file.exists()) Uri.fromFile(file) else uri
    }
    return runCatching {
      val displayName = queryDisplayName(uri) ?: "external.srt"
      val ext = displayName.substringAfterLast('.', "srt").lowercase().ifBlank { "srt" }
      val subDir = File(context.cacheDir, "vlc_sub_cache").apply { mkdirs() }
      val outFile = File(subDir, "active_sub_${uriString.hashCode()}.$ext")
      contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(outFile).use { output ->
          input.copyTo(output)
        }
      } ?: return null
      Uri.fromFile(outFile)
    }.getOrNull()
  }

  private fun queryDisplayName(uri: Uri): String? {
    return runCatching {
      contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else null
      }
    }.getOrNull()
  }

  private fun refreshTracksInternal() {
    val player = mediaPlayer ?: return
    val currentAudioId = runCatching { player.audioTrack }.getOrDefault(-1)
    val rawAudio = runCatching { player.audioTracks }.getOrNull().orEmpty()
    val audioList = rawAudio
      .filterNotNull()
      .filter { it.id != -1 }
      .mapIndexed { idx, desc ->
        PlayerTrackOption(
          id = desc.id,
          label = formatTrackLabel(desc.name, idx + 1),
          isSelected = desc.id == currentAudioId
        )
      }
    _audioTracks.value = audioList

    val currentSpuId = runCatching { player.spuTrack }.getOrDefault(-1)
    val rawSpu = runCatching { player.spuTracks }.getOrNull().orEmpty()
    val offOption = PlayerTrackOption(
      id = -1,
      label = context.getString(R.string.player_repeat_off),
      isSelected = currentSpuId == -1
    )
    val spuList = rawSpu
      .filterNotNull()
      .filter { it.id != -1 }
      .mapIndexed { idx, desc ->
        PlayerTrackOption(
          id = desc.id,
          label = formatTrackLabel(desc.name, idx + 1),
          isSelected = desc.id == currentSpuId
        )
      }
    _subtitleTracks.value = listOf(offOption) + spuList
  }

  private fun refreshChaptersInternal() {
    val player = mediaPlayer ?: return
    val raw = runCatching { player.getChapters(-1) }.getOrNull()
    if (raw == null || raw.isEmpty()) {
      if (_chapters.value.isNotEmpty()) {
        _chapters.value = emptyList()
        _currentChapterIndex.value = -1
      }
      return
    }
    val mapped = raw.mapIndexed { idx, chapter ->
      val title = chapter.name?.trim().orEmpty().ifBlank { "Bab ${idx + 1}" }
      PlayerChapterOption(
        index = idx,
        title = title,
        timeOffsetMs = chapter.timeOffset.coerceAtLeast(0L),
        durationMs = chapter.duration.coerceAtLeast(0L)
      )
    }
    _chapters.value = mapped
    _currentChapterIndex.value = runCatching { player.chapter }.getOrDefault(-1)
  }

  private fun formatTrackLabel(rawName: String?, fallbackIndex: Int): String {
    val clean = rawName?.trim().orEmpty()
    if (clean.isBlank()) return "Track $fallbackIndex"
    val lower = clean.lowercase()
    return when {
      lower.contains("japanese") || lower == "jpn" || lower == "ja" || lower.contains("[jpn]") || lower.contains("[ja]") ->
        if (clean.length <= 5) context.getString(R.string.settings_audio_lang_jpn)
        else "$clean (${context.getString(R.string.settings_audio_lang_jpn)})"
      lower.contains("english") || lower == "eng" || lower == "en" || lower.contains("[eng]") || lower.contains("[en]") ->
        if (clean.length <= 7) context.getString(R.string.settings_audio_lang_eng)
        else "$clean (${context.getString(R.string.settings_audio_lang_eng)})"
      lower.contains("indonesian") || lower == "ind" || lower == "id" || lower.contains("[ind]") || lower.contains("[id]") ->
        if (clean.length <= 10) context.getString(R.string.settings_audio_lang_ind)
        else "$clean (${context.getString(R.string.settings_audio_lang_ind)})"
      else -> clean
    }
  }

  private fun refreshMediaInfoInternal() {
    val player = mediaPlayer ?: return
    val videoTrack = runCatching { player.currentVideoTrack }.getOrNull()
    var resolution = ""
    var videoCodec = ""
    var audioCodec = ""
    var totalTrackBitrateBps = 0L

    if (videoTrack != null) {
      if (videoTrack.width > 0 && videoTrack.height > 0) {
        resolution = "${videoTrack.width} × ${videoTrack.height}"
      }
      videoCodec = videoTrack.codec?.trim().orEmpty()
      if (videoTrack.bitrate > 0) {
        totalTrackBitrateBps += videoTrack.bitrate.toLong()
      }
    }

    val media = runCatching { player.media }.getOrNull()
    if (media != null) {
      var audioBitrateBps = 0L
      runCatching {
        for (i in 0 until media.trackCount) {
          val track = media.getTrack(i)
          when (track.type) {
            IMedia.Track.Type.Video -> {
              val vt = track as? IMedia.VideoTrack
              if (vt != null) {
                if (resolution.isBlank() && vt.width > 0 && vt.height > 0) {
                  resolution = "${vt.width} × ${vt.height}"
                }
                if (videoCodec.isBlank()) {
                  videoCodec = vt.codec?.trim().orEmpty()
                }
                if (totalTrackBitrateBps == 0L && vt.bitrate > 0) {
                  totalTrackBitrateBps += vt.bitrate.toLong()
                }
              }
            }
            IMedia.Track.Type.Audio -> {
              val at = track as? IMedia.AudioTrack
              if (at != null && audioCodec.isBlank()) {
                val codecName = at.codec?.trim().orEmpty().ifBlank { "?" }
                audioCodec = "$codecName • ${at.channels}ch • ${at.rate}Hz"
              }
              if (at != null && audioBitrateBps == 0L && at.bitrate > 0) {
                audioBitrateBps = at.bitrate.toLong()
              }
            }
          }
        }
      }
      totalTrackBitrateBps += audioBitrateBps
      runCatching { media.release() }
    }

    if (totalTrackBitrateBps <= 0L) {
      val statBytes = runCatching { currentPfd?.statSize ?: -1L }.getOrDefault(-1L)
      val durMs = _durationMs.value
      if (statBytes > 0L && durMs > 0L) {
        totalTrackBitrateBps = (statBytes * 8L * 1000L) / durMs
      }
    }

    val bitrateLabel = formatBitrate(totalTrackBitrateBps)
    val decoderLabel = when (activeHardwareMode) {
      "software" -> context.getString(R.string.player_decoder_software_label)
      "hardware" -> context.getString(R.string.player_decoder_hardware_label)
      else -> context.getString(R.string.player_decoder_auto_label)
    }

    _mediaInfo.value = VlcMediaInfo(
      resolution = resolution,
      videoCodec = videoCodec,
      audioCodec = audioCodec,
      bitrate = bitrateLabel,
      decoderType = decoderLabel
    )
  }

  private fun formatBitrate(bps: Long): String {
    if (bps <= 0L) return ""
    val kbps = bps / 1000.0
    return if (kbps >= 1000.0) {
      String.format(java.util.Locale.US, "%.2f Mbps", kbps / 1000.0)
    } else {
      "${kbps.toInt()} kbps"
    }
  }

  companion object {
    private val ALLOWED_VIDEO_PERF_MODES = setOf("balanced", "power_saver", "fast")
    private val ALLOWED_AUDIO_OUTPUT_MODES = setOf("auto", "opensles", "audiotrack")
    private val ALLOWED_SUBTITLE_ENCODINGS = setOf("UTF-8", "Windows-1252", "GBK", "Big5", "Shift-JIS")
    private val ALLOWED_LANG_PREFS = setOf("auto", "ind", "eng", "jpn")
  }
}
