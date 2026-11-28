package com.example.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.preferences.AppSettings
import com.example.data.repository.MalSyncUiState
import com.example.data.scanner.DetectedStorageVolume
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary
import com.example.util.EqualizerPresets
import com.example.util.scaleOnPress
import java.util.Date
import kotlin.math.roundToInt

private val speedChoices = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val thresholdChoices = listOf(85, 90, 95)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibrarySettingsSection(
  state: SettingsUiState,
  viewModel: SettingsViewModel,
  onPickFolder: () -> Unit,
  onPickVolume: (DetectedStorageVolume) -> Unit
) {
  val palette = LocalAnimePlayPalette.current

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(
      text = stringResource(R.string.settings_folders_desc),
      style = MaterialTheme.typography.bodySmall,
      color = SecondaryGray
    )

    if (state.folders.isEmpty()) {
      Text(
        text = stringResource(R.string.settings_folder_empty),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
      )
    } else {
      Column {
        state.folders.forEachIndexed { index, folder ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = if (folder.isSdCard) Icons.Rounded.SdCard else Icons.Rounded.Folder,
              contentDescription = null,
              tint = TextPrimary,
              modifier = Modifier.size(20.dp)
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Text(
                text = stringResource(
                  if (folder.isSdCard) R.string.settings_sd_card_badge else R.string.settings_internal_badge
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = folder.displayLabel,
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            IconButton(
              onClick = { viewModel.removeFolder(folder) },
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.action_delete),
                tint = SecondaryGray
              )
            }
          }
          if (index < state.folders.lastIndex) {
            HorizontalDivider(color = palette.divider)
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      val addInteraction = remember { MutableInteractionSource() }
      Button(
        onClick = onPickFolder,
        interactionSource = addInteraction,
        colors = ButtonDefaults.buttonColors(
          containerColor = palette.accent,
          contentColor = palette.onAccent
        ),
        shape = AnimePlayRoleShapes.Button,
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .scaleOnPress(addInteraction)
          .testTag("settings_add_folder_button")
      ) {
        Icon(
          imageVector = Icons.Rounded.CreateNewFolder,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.settings_add_folder),
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      val scanInteraction = remember { MutableInteractionSource() }
      OutlinedButton(
        onClick = { viewModel.scanNow() },
        enabled = !state.isScanning,
        interactionSource = scanInteraction,
        shape = AnimePlayRoleShapes.Button,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
          .height(48.dp)
          .scaleOnPress(scanInteraction)
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          tint = TextPrimary,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.settings_scan_now),
          color = TextPrimary,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    val sdVolumes = state.availableVolumes.filter { !it.isPrimary || it.isRemovable }
    if (sdVolumes.isNotEmpty()) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        sdVolumes.forEach { volume ->
          OutlinedButton(
            onClick = { onPickVolume(volume) },
            shape = AnimePlayRoleShapes.Button,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.height(48.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.SdCard,
              contentDescription = null,
              tint = TextPrimary,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.settings_pick_sd_card),
              color = TextPrimary,
              style = MaterialTheme.typography.labelMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_auto_enrich_mal),
      subtitle = stringResource(R.string.settings_auto_enrich_mal_desc),
      checked = state.settings.autoEnrichMal,
      onCheckedChange = viewModel::setAutoEnrichMal
    )
  }
}

@Composable
fun AppearanceSettingsSection(
  settings: AppSettings,
  viewModel: SettingsViewModel
) {
  val palette = LocalAnimePlayPalette.current
  val resetDoneMsg = stringResource(R.string.settings_appearance_reset_done)

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    TampilanPreviewCard()

    HorizontalDivider(color = palette.divider)

    val themeOptions = listOf(
      ChoiceOption("dark", stringResource(R.string.settings_theme_dark)),
      ChoiceOption("amoled", stringResource(R.string.settings_theme_amoled))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_theme_mode),
      selectedLabel = themeOptions.firstOrNull { it.value == settings.themeMode }?.label
        ?: stringResource(R.string.settings_theme_dark),
      options = themeOptions,
      selectedValue = settings.themeMode,
      onSelect = viewModel::setThemeMode
    )

    HorizontalDivider(color = palette.divider)

    HexColorPickerSection(
      selectedArgb = settings.accentColorArgb,
      onSelectArgb = viewModel::setAccentColorArgb
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_header_tint),
      subtitle = stringResource(R.string.settings_header_tint_desc),
      checked = settings.headerTintFromPoster,
      onCheckedChange = viewModel::setHeaderTintFromPoster
    )

    HorizontalDivider(color = palette.divider)

    val gridOptions = listOf(
      ChoiceOption(2, stringResource(R.string.settings_grid_2)),
      ChoiceOption(3, stringResource(R.string.settings_grid_3))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_grid_columns),
      selectedLabel = gridOptions.firstOrNull { it.value == settings.posterGridColumns }?.label
        ?: stringResource(R.string.settings_grid_2),
      options = gridOptions,
      selectedValue = settings.posterGridColumns,
      onSelect = viewModel::setPosterGridColumns
    )

    HorizontalDivider(color = palette.divider)

    val textSizeOptions = listOf(
      ChoiceOption("small", stringResource(R.string.settings_text_size_small)),
      ChoiceOption("normal", stringResource(R.string.settings_text_size_normal)),
      ChoiceOption("large", stringResource(R.string.settings_text_size_large))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_text_size),
      selectedLabel = textSizeOptions.firstOrNull { it.value == settings.textSizePreset }?.label
        ?: stringResource(R.string.settings_text_size_normal),
      options = textSizeOptions,
      selectedValue = settings.textSizePreset,
      onSelect = viewModel::setTextSizePreset
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_reduce_animations),
      subtitle = stringResource(R.string.settings_reduce_animations_desc),
      checked = settings.reduceAnimations,
      onCheckedChange = viewModel::setReduceAnimations
    )

    HorizontalDivider(color = palette.divider)

    OutlinedButton(
      onClick = { viewModel.resetAppearanceDefaults(resetDoneMsg) },
      shape = AnimePlayRoleShapes.Button,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
    ) {
      Text(
        text = stringResource(R.string.settings_appearance_reset),
        color = TextPrimary,
        style = MaterialTheme.typography.labelLarge
      )
    }
  }
}

@Composable
fun PlayerSettingsSection(
  settings: AppSettings,
  viewModel: SettingsViewModel
) {
  val palette = LocalAnimePlayPalette.current

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val speedOptions = speedChoices.map { ChoiceOption(it, "${it}x") }
    ChoiceRow(
      title = stringResource(R.string.settings_default_speed),
      selectedLabel = "${settings.defaultPlaybackSpeed}x",
      options = speedOptions,
      selectedValue = settings.defaultPlaybackSpeed,
      onSelect = viewModel::setDefaultPlaybackSpeed
    )

    HorizontalDivider(color = palette.divider)

    val rememberSpeedOptions = listOf(
      ChoiceOption("global", stringResource(R.string.settings_remember_speed_global)),
      ChoiceOption("per_anime", stringResource(R.string.settings_remember_speed_per_anime))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_remember_speed),
      selectedLabel = rememberSpeedOptions.firstOrNull { it.value == settings.rememberPlaybackSpeedMode }?.label
        ?: stringResource(R.string.settings_remember_speed_global),
      options = rememberSpeedOptions,
      selectedValue = settings.rememberPlaybackSpeedMode,
      onSelect = viewModel::setRememberPlaybackSpeedMode
    )

    HorizontalDivider(color = palette.divider)

    val resumeOptions = listOf(
      ChoiceOption("auto", stringResource(R.string.settings_resume_auto)),
      ChoiceOption("ask", stringResource(R.string.settings_resume_ask)),
      ChoiceOption("restart", stringResource(R.string.settings_resume_restart))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_resume_behavior),
      selectedLabel = resumeOptions.firstOrNull { it.value == settings.resumeBehavior }?.label
        ?: stringResource(R.string.settings_resume_auto),
      options = resumeOptions,
      selectedValue = settings.resumeBehavior,
      onSelect = viewModel::setResumeBehavior
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_show_remaining_time),
      subtitle = stringResource(R.string.settings_show_remaining_time_desc),
      checked = settings.showRemainingTime,
      onCheckedChange = viewModel::setShowRemainingTime
    )

    HorizontalDivider(color = palette.divider)

    JumpDurationControlRow(
      title = stringResource(R.string.settings_rewind_seconds),
      seconds = settings.rewindSeconds,
      onSecondsChange = viewModel::setRewindSeconds,
      quickPresets = listOf(5, 10, 15, 30, 60)
    )

    HorizontalDivider(color = palette.divider)

    JumpDurationControlRow(
      title = stringResource(R.string.settings_forward_seconds),
      seconds = settings.forwardSeconds,
      onSecondsChange = viewModel::setForwardSeconds,
      quickPresets = listOf(5, 10, 15, 30, 60)
    )

    HorizontalDivider(color = palette.divider)

    JumpDurationControlRow(
      title = stringResource(R.string.settings_long_jump_seconds),
      seconds = settings.longJumpSeconds,
      onSecondsChange = viewModel::setLongJumpSeconds,
      quickPresets = listOf(30, 60, 85, 90, 120),
      helperText = stringResource(R.string.settings_long_jump_helper)
    )

    HorizontalDivider(color = palette.divider)

    JumpDurationControlRow(
      title = stringResource(R.string.settings_skip_op_duration),
      seconds = settings.skipIntroDurationSeconds,
      onSecondsChange = viewModel::setSkipIntroDurationSeconds,
      quickPresets = listOf(60, 75, 85, 90, 120)
    )

    HorizontalDivider(color = palette.divider)

    val sensitivityOptions = listOf(
      ChoiceOption("low", stringResource(R.string.settings_sensitivity_low)),
      ChoiceOption("normal", stringResource(R.string.settings_sensitivity_normal)),
      ChoiceOption("high", stringResource(R.string.settings_sensitivity_high))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_swipe_sensitivity),
      selectedLabel = sensitivityOptions.firstOrNull { it.value == settings.swipeSeekSensitivity }?.label
        ?: stringResource(R.string.settings_sensitivity_normal),
      options = sensitivityOptions,
      selectedValue = settings.swipeSeekSensitivity,
      onSelect = viewModel::setSwipeSeekSensitivity
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_gestures_toggle),
      subtitle = stringResource(R.string.settings_gestures_desc),
      checked = settings.enableBrightnessVolumeGestures,
      onCheckedChange = viewModel::setEnableBrightnessVolumeGestures
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_horizontal_seek),
      subtitle = stringResource(R.string.settings_horizontal_seek_desc),
      checked = settings.enableHorizontalSwipeSeek,
      onCheckedChange = viewModel::setEnableHorizontalSwipeSeek
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_double_tap_toggle),
      subtitle = stringResource(R.string.settings_double_tap_desc),
      checked = settings.enableDoubleTapSeek,
      onCheckedChange = viewModel::setEnableDoubleTapSeek
    )

    HorizontalDivider(color = palette.divider)

    val autoHideOptions = listOf(
      ChoiceOption(2, stringResource(R.string.settings_autohide_value, 2)),
      ChoiceOption(3, stringResource(R.string.settings_autohide_value, 3)),
      ChoiceOption(5, stringResource(R.string.settings_autohide_value, 5)),
      ChoiceOption(0, stringResource(R.string.settings_autohide_manual))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_autohide_delay),
      selectedLabel = autoHideOptions.firstOrNull { it.value == settings.controlsAutoHideSeconds }?.label
        ?: stringResource(R.string.settings_autohide_value, 3),
      options = autoHideOptions,
      selectedValue = settings.controlsAutoHideSeconds,
      onSelect = viewModel::setControlsAutoHideSeconds
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_clock_battery),
      subtitle = stringResource(R.string.settings_clock_battery_desc),
      checked = settings.showClockAndBatteryInPlayer,
      onCheckedChange = viewModel::setShowClockAndBatteryInPlayer
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_auto_scan_intro),
      subtitle = stringResource(R.string.settings_auto_scan_intro_desc),
      checked = settings.autoScanIntroOutro,
      onCheckedChange = viewModel::setAutoScanIntroOutro
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_auto_skip_intro),
      subtitle = stringResource(R.string.settings_auto_skip_intro_desc),
      checked = settings.autoSkipIntro,
      onCheckedChange = viewModel::setAutoSkipIntro
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_auto_skip_outro),
      subtitle = stringResource(R.string.settings_auto_skip_outro_desc),
      checked = settings.autoSkipOutro,
      onCheckedChange = viewModel::setAutoSkipOutro
    )

    HorizontalDivider(color = palette.divider)

    val repeatOptions = listOf(
      ChoiceOption("off", stringResource(R.string.player_repeat_off)),
      ChoiceOption("one", stringResource(R.string.player_repeat_one)),
      ChoiceOption("all", stringResource(R.string.player_repeat_all))
    )
    ChoiceRow(
      title = stringResource(R.string.player_repeat_mode_title),
      selectedLabel = repeatOptions.firstOrNull { it.value == settings.defaultRepeatMode }?.label
        ?: stringResource(R.string.player_repeat_off),
      options = repeatOptions,
      selectedValue = settings.defaultRepeatMode,
      onSelect = viewModel::setDefaultRepeatMode
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_autoplay_next),
      subtitle = stringResource(R.string.settings_autoplay_next_desc),
      checked = settings.autoPlayNextEpisode,
      onCheckedChange = viewModel::setAutoPlayNextEpisode
    )

    HorizontalDivider(color = palette.divider)

    val thresholdOptions = thresholdChoices.map {
      ChoiceOption(it, stringResource(R.string.settings_watched_threshold_value, it))
    }
    ChoiceRow(
      title = stringResource(R.string.settings_watched_threshold),
      selectedLabel = stringResource(R.string.settings_watched_threshold_value, settings.watchedThresholdPercent),
      options = thresholdOptions,
      selectedValue = settings.watchedThresholdPercent,
      onSelect = viewModel::setWatchedThresholdPercent
    )
  }
}

@Composable
fun VideoSettingsSection(
  settings: AppSettings,
  viewModel: SettingsViewModel
) {
  val palette = LocalAnimePlayPalette.current

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val decoderOptions = listOf(
      ChoiceOption("auto", stringResource(R.string.settings_hw_auto)),
      ChoiceOption("hardware", stringResource(R.string.settings_hw_hardware)),
      ChoiceOption("software", stringResource(R.string.settings_hw_software))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_hw_accel),
      selectedLabel = decoderOptions.firstOrNull { it.value == settings.hardwareAccelerationMode }?.label
        ?: stringResource(R.string.settings_hw_auto),
      options = decoderOptions,
      selectedValue = settings.hardwareAccelerationMode,
      onSelect = viewModel::setHardwareAccelerationMode
    )

    HorizontalDivider(color = palette.divider)

    val perfOptions = listOf(
      ChoiceOption("balanced", stringResource(R.string.settings_perf_balanced)),
      ChoiceOption("power_saver", stringResource(R.string.settings_perf_power_saver)),
      ChoiceOption("fast", stringResource(R.string.settings_perf_fast))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_video_performance),
      selectedLabel = perfOptions.firstOrNull { it.value == settings.videoPerformanceMode }?.label
        ?: stringResource(R.string.settings_perf_balanced),
      options = perfOptions,
      selectedValue = settings.videoPerformanceMode,
      onSelect = viewModel::setVideoPerformanceMode
    )

    HorizontalDivider(color = palette.divider)

    val aspectOptions = listOf(
      ChoiceOption("fit", stringResource(R.string.settings_aspect_fit)),
      ChoiceOption("fill", stringResource(R.string.settings_aspect_fill)),
      ChoiceOption("16_9", stringResource(R.string.settings_aspect_16_9)),
      ChoiceOption("4_3", stringResource(R.string.settings_aspect_4_3)),
      ChoiceOption("21_9", stringResource(R.string.settings_aspect_21_9))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_aspect_ratio),
      selectedLabel = aspectOptions.firstOrNull { it.value == settings.defaultAspectRatio }?.label
        ?: stringResource(R.string.settings_aspect_fit),
      options = aspectOptions,
      selectedValue = settings.defaultAspectRatio,
      onSelect = viewModel::setDefaultAspectRatio
    )

    HorizontalDivider(color = palette.divider)

    val orientOptions = listOf(
      ChoiceOption("sensor_landscape", stringResource(R.string.settings_orient_sensor)),
      ChoiceOption("locked_landscape", stringResource(R.string.settings_orient_locked)),
      ChoiceOption("system", stringResource(R.string.settings_orient_system))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_orientation),
      selectedLabel = orientOptions.firstOrNull { it.value == settings.playerOrientationMode }?.label
        ?: stringResource(R.string.settings_orient_sensor),
      options = orientOptions,
      selectedValue = settings.playerOrientationMode,
      onSelect = viewModel::setPlayerOrientationMode
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_auto_rotate_lock),
      subtitle = stringResource(R.string.settings_auto_rotate_lock_desc),
      checked = settings.autoRotateLock,
      onCheckedChange = viewModel::setAutoRotateLock
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_pip_title),
      subtitle = stringResource(R.string.settings_pip_desc),
      checked = settings.enablePictureInPicture,
      onCheckedChange = viewModel::setEnablePictureInPicture
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_keep_screen_on),
      subtitle = stringResource(R.string.settings_keep_screen_on_desc),
      checked = settings.keepScreenOn,
      onCheckedChange = viewModel::setKeepScreenOn
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_pinch_zoom),
      subtitle = stringResource(R.string.settings_pinch_zoom_desc),
      checked = settings.enablePinchZoom,
      onCheckedChange = viewModel::setEnablePinchZoom
    )

    HorizontalDivider(color = palette.divider)

    SliderRow(
      title = stringResource(R.string.player_night_dimmer_title, settings.nightDimmerPercent),
      value = settings.nightDimmerPercent.toFloat(),
      valueRange = 0f..60f,
      steps = 5,
      valueLabel = "${settings.nightDimmerPercent}%",
      onValueChange = { viewModel.setNightDimmerPercent(it.roundToInt()) }
    )
  }
}

@Composable
fun AudioSettingsSection(
  settings: AppSettings,
  viewModel: SettingsViewModel
) {
  val palette = LocalAnimePlayPalette.current

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val audioOutOptions = listOf(
      ChoiceOption("auto", stringResource(R.string.settings_audio_output_auto)),
      ChoiceOption("opensles", stringResource(R.string.settings_audio_output_opensles)),
      ChoiceOption("audiotrack", stringResource(R.string.settings_audio_output_audiotrack))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_audio_output),
      selectedLabel = audioOutOptions.firstOrNull { it.value == settings.audioOutputMode }?.label
        ?: stringResource(R.string.settings_audio_output_auto),
      options = audioOutOptions,
      selectedValue = settings.audioOutputMode,
      onSelect = viewModel::setAudioOutputMode
    )

    HorizontalDivider(color = palette.divider)

    val eqOptions = EqualizerPresets.presets.map { preset ->
      ChoiceOption(
        value = preset.key,
        label = stringResource(preset.labelRes),
        description = stringResource(preset.descriptionRes)
      )
    }
    val currentEq = EqualizerPresets.findByKey(settings.audioEqualizerPreset)
    ChoiceRow(
      title = stringResource(R.string.settings_eq_preset),
      subtitle = stringResource(currentEq.descriptionRes),
      selectedLabel = stringResource(currentEq.labelRes),
      options = eqOptions,
      selectedValue = settings.audioEqualizerPreset,
      onSelect = viewModel::setAudioEqualizerPreset
    )

    HorizontalDivider(color = palette.divider)

    SliderRow(
      title = stringResource(R.string.settings_audio_boost, settings.audioBoostPercent),
      value = settings.audioBoostPercent.toFloat(),
      valueRange = 100f..200f,
      steps = 9,
      valueLabel = "${settings.audioBoostPercent}%",
      onValueChange = { viewModel.setAudioBoostPercent(it.roundToInt()) }
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_skip_silence),
      subtitle = stringResource(R.string.settings_skip_silence_desc),
      checked = settings.skipSilence,
      onCheckedChange = viewModel::setSkipSilence
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_background_audio),
      subtitle = stringResource(R.string.settings_background_audio_desc),
      checked = settings.backgroundAudioPlay,
      onCheckedChange = viewModel::setBackgroundAudioPlay
    )

    HorizontalDivider(color = palette.divider)

    val audioLangOptions = listOf(
      ChoiceOption("auto", stringResource(R.string.settings_audio_lang_auto)),
      ChoiceOption("jpn", stringResource(R.string.settings_audio_lang_jpn)),
      ChoiceOption("eng", stringResource(R.string.settings_audio_lang_eng)),
      ChoiceOption("ind", stringResource(R.string.settings_audio_lang_ind))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_preferred_audio),
      selectedLabel = audioLangOptions.firstOrNull { it.value == settings.preferredAudioLanguage }?.label
        ?: stringResource(R.string.settings_audio_lang_jpn),
      options = audioLangOptions,
      selectedValue = settings.preferredAudioLanguage,
      onSelect = viewModel::setPreferredAudioLanguage
    )
  }
}

@Composable
fun SubtitleSettingsSection(
  settings: AppSettings,
  viewModel: SettingsViewModel
) {
  val palette = LocalAnimePlayPalette.current

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SubtitlePreviewCard(settings = settings)

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_auto_subtitle),
      subtitle = stringResource(R.string.settings_auto_subtitle_desc),
      checked = settings.autoEnableSubtitles,
      onCheckedChange = viewModel::setAutoEnableSubtitles
    )

    HorizontalDivider(color = palette.divider)

    val subLangOptions = listOf(
      ChoiceOption("auto", stringResource(R.string.settings_audio_lang_auto)),
      ChoiceOption("ind", stringResource(R.string.settings_audio_lang_ind)),
      ChoiceOption("eng", stringResource(R.string.settings_audio_lang_eng)),
      ChoiceOption("jpn", stringResource(R.string.settings_audio_lang_jpn))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_preferred_sub_lang),
      selectedLabel = subLangOptions.firstOrNull { it.value == settings.preferredSubtitleLanguage }?.label
        ?: stringResource(R.string.settings_audio_lang_auto),
      options = subLangOptions,
      selectedValue = settings.preferredSubtitleLanguage,
      onSelect = viewModel::setPreferredSubtitleLanguage
    )

    HorizontalDivider(color = palette.divider)

    val encodingOptions = listOf(
      ChoiceOption("auto", stringResource(R.string.settings_sub_encoding_auto)),
      ChoiceOption("UTF-8", "UTF-8"),
      ChoiceOption("Windows-1252", "Windows-1252"),
      ChoiceOption("GBK", "GBK"),
      ChoiceOption("Big5", "Big5"),
      ChoiceOption("Shift-JIS", "Shift-JIS")
    )
    ChoiceRow(
      title = stringResource(R.string.settings_subtitle_encoding),
      selectedLabel = encodingOptions.firstOrNull { it.value == settings.subtitleEncoding }?.label
        ?: stringResource(R.string.settings_sub_encoding_auto),
      options = encodingOptions,
      selectedValue = settings.subtitleEncoding,
      onSelect = viewModel::setSubtitleEncoding
    )

    HorizontalDivider(color = palette.divider)

    val subSizeOptions = listOf(
      ChoiceOption(14, stringResource(R.string.settings_subtitle_size_small)),
      ChoiceOption(18, stringResource(R.string.settings_subtitle_size_normal)),
      ChoiceOption(22, stringResource(R.string.settings_subtitle_size_large)),
      ChoiceOption(26, stringResource(R.string.settings_subtitle_size_xlarge))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_subtitle_size),
      selectedLabel = subSizeOptions.firstOrNull { it.value == settings.subtitleFontSizeSp }?.label
        ?: stringResource(R.string.settings_subtitle_size_normal),
      options = subSizeOptions,
      selectedValue = settings.subtitleFontSizeSp,
      onSelect = viewModel::setSubtitleFontSizeSp
    )

    HorizontalDivider(color = palette.divider)

    val subColorOptions = listOf(
      ChoiceOption("white", stringResource(R.string.settings_sub_color_white)),
      ChoiceOption("yellow", stringResource(R.string.settings_sub_color_yellow)),
      ChoiceOption("orange", stringResource(R.string.settings_sub_color_orange)),
      ChoiceOption("cyan", stringResource(R.string.settings_sub_color_cyan))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_subtitle_color),
      selectedLabel = subColorOptions.firstOrNull { it.value == settings.subtitleColorPreset }?.label
        ?: stringResource(R.string.settings_sub_color_white),
      options = subColorOptions,
      selectedValue = settings.subtitleColorPreset,
      onSelect = viewModel::setSubtitleColorPreset
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_subtitle_bold),
      checked = settings.subtitleBold,
      onCheckedChange = viewModel::setSubtitleBold
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_subtitle_outline),
      checked = settings.subtitleOutline,
      onCheckedChange = viewModel::setSubtitleOutline
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_subtitle_bg),
      subtitle = stringResource(R.string.settings_subtitle_bg_desc),
      checked = settings.subtitleBackgroundBox,
      onCheckedChange = viewModel::setSubtitleBackgroundBox
    )

    HorizontalDivider(color = palette.divider)

    SliderRow(
      title = stringResource(R.string.settings_subtitle_margin, settings.subtitleBottomMargin),
      value = settings.subtitleBottomMargin.toFloat(),
      valueRange = 0f..64f,
      valueLabel = "${settings.subtitleBottomMargin} dp",
      onValueChange = { viewModel.setSubtitleBottomMargin(it.roundToInt()) }
    )

    HorizontalDivider(color = palette.divider)

    val delayPrefix = if (settings.subtitleDelayMs > 0) "+" else ""
    SliderRow(
      title = stringResource(R.string.player_sub_delay_title, "$delayPrefix${settings.subtitleDelayMs}"),
      value = settings.subtitleDelayMs.toFloat(),
      valueRange = -5000f..5000f,
      valueLabel = "$delayPrefix${settings.subtitleDelayMs} ms",
      onValueChange = { viewModel.setSubtitleDelayMs((it / 50f).roundToInt() * 50) }
    )
  }
}

@Composable
fun AdvancedSettingsSection(
  settings: AppSettings,
  viewModel: SettingsViewModel
) {
  val palette = LocalAnimePlayPalette.current
  val vlcResetMsg = stringResource(R.string.settings_reset_vlc_done)

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val bufferOptions = listOf(
      ChoiceOption("low_ram", stringResource(R.string.settings_buffer_low_ram)),
      ChoiceOption("balanced", stringResource(R.string.settings_buffer_balanced)),
      ChoiceOption("high", stringResource(R.string.settings_buffer_high))
    )
    ChoiceRow(
      title = stringResource(R.string.settings_buffer_profile),
      selectedLabel = bufferOptions.firstOrNull { it.value == settings.bufferProfile }?.label
        ?: stringResource(R.string.settings_buffer_balanced),
      options = bufferOptions,
      selectedValue = settings.bufferProfile,
      onSelect = viewModel::setBufferProfile
    )

    HorizontalDivider(color = palette.divider)

    SwitchRow(
      title = stringResource(R.string.settings_save_history),
      subtitle = stringResource(R.string.settings_save_history_desc),
      checked = settings.saveWatchHistory,
      onCheckedChange = viewModel::setSaveWatchHistory
    )

    HorizontalDivider(color = palette.divider)

    OutlinedButton(
      onClick = { viewModel.resetPlaybackDefaults(vlcResetMsg) },
      shape = AnimePlayRoleShapes.Button,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
    ) {
      Text(
        text = stringResource(R.string.settings_reset_vlc_defaults),
        color = TextPrimary,
        style = MaterialTheme.typography.labelLarge
      )
    }
  }
}

@Composable
fun StorageSettingsSection(
  cacheBytes: Long,
  onExportMalXml: () -> Unit,
  onRequestClearCache: () -> Unit,
  onRequestResetStats: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val formattedCacheSize = formatStorageBytes(cacheBytes)

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    InfoRow(
      title = stringResource(R.string.settings_clear_cache),
      value = formattedCacheSize,
      subtitle = stringResource(R.string.settings_storage_cache_size, formattedCacheSize)
    )

    HorizontalDivider(color = palette.divider)

    val exportInteraction = remember { MutableInteractionSource() }
    OutlinedButton(
      onClick = onExportMalXml,
      interactionSource = exportInteraction,
      shape = AnimePlayRoleShapes.Button,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .scaleOnPress(exportInteraction)
        .testTag("settings_export_mal_button")
    ) {
      Icon(
        imageVector = Icons.Rounded.Download,
        contentDescription = null,
        tint = TextPrimary,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = stringResource(R.string.settings_export_mal_xml),
        color = TextPrimary,
        style = MaterialTheme.typography.labelLarge
      )
    }
    Text(
      text = stringResource(R.string.settings_export_mal_xml_desc),
      style = MaterialTheme.typography.bodySmall,
      color = SecondaryGray
    )

    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = palette.divider)
    Text(
      text = stringResource(R.string.settings_destructive_section),
      style = MaterialTheme.typography.titleMedium,
      color = TextPrimary,
      modifier = Modifier.padding(top = 4.dp)
    )

    OutlinedButton(
      onClick = onRequestClearCache,
      shape = AnimePlayRoleShapes.Button,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
    ) {
      Text(
        text = stringResource(R.string.settings_clear_cache),
        color = TextPrimary,
        style = MaterialTheme.typography.labelLarge
      )
    }

    OutlinedButton(
      onClick = onRequestResetStats,
      shape = AnimePlayRoleShapes.Button,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
    ) {
      Text(
        text = stringResource(R.string.settings_reset_stats),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.labelLarge
      )
    }
  }
}

@Composable
fun AccountSettingsSection(
  malSync: MalSyncUiState,
  onSaveClientId: (String) -> Unit,
  onStartBrowserLogin: (String) -> Unit,
  onSyncNow: () -> Unit,
  onLogout: () -> Unit,
  onExportMalXml: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val context = LocalContext.current
  var clientIdInput by remember(malSync.clientId) { mutableStateOf(malSync.clientId) }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(
      text = stringResource(R.string.settings_mal_account_title),
      style = MaterialTheme.typography.titleSmall,
      color = TextPrimary
    )

    OutlinedTextField(
      value = clientIdInput,
      onValueChange = { raw ->
        clientIdInput = raw
        onSaveClientId(raw.trim())
      },
      label = { Text(stringResource(R.string.settings_mal_client_id_label)) },
      supportingText = {
        Text(
          text = stringResource(R.string.settings_mal_client_id_helper),
          color = SecondaryGray
        )
      },
      singleLine = true,
      shape = AnimePlayRoleShapes.Input,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("mal_client_id_input")
    )

    if (malSync.isLoggedIn) {
      Surface(
        color = palette.surface,
        shape = AnimePlayRoleShapes.Input,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (malSync.avatarUrl.isNotBlank()) {
              AsyncImage(
                model = malSync.avatarUrl,
                contentDescription = malSync.username,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(44.dp)
                  .clip(CircleShape)
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(
                  R.string.settings_mal_logged_in_as,
                  malSync.username.ifBlank { "MyAnimeList" }
                ),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
              )
              val lastSyncLabel = if (malSync.lastSyncTimestamp > 0L) {
                val formatted = DateFormat.format("dd MMM yyyy, HH:mm", Date(malSync.lastSyncTimestamp)).toString()
                stringResource(R.string.settings_mal_last_sync, formatted)
              } else {
                stringResource(R.string.settings_mal_never_synced)
              }
              Text(
                text = lastSyncLabel,
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryGray
              )
              if (malSync.pendingQueueCount > 0) {
                Text(
                  text = stringResource(R.string.settings_mal_queue_pending, malSync.pendingQueueCount),
                  style = MaterialTheme.typography.bodySmall,
                  color = palette.accent
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Button(
              onClick = onSyncNow,
              enabled = !malSync.isSyncing,
              shape = AnimePlayRoleShapes.Button,
              colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
              ),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Sync,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(
                  if (malSync.isSyncing) R.string.settings_mal_syncing else R.string.settings_mal_sync_now
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            OutlinedButton(
              onClick = onLogout,
              shape = AnimePlayRoleShapes.Button,
              border = BorderStroke(1.dp, palette.border),
              modifier = Modifier.height(48.dp)
            ) {
              Text(
                text = stringResource(R.string.settings_mal_logout),
                color = MaterialTheme.colorScheme.error
              )
            }
          }
        }
      }
    } else {
      Button(
        onClick = { onStartBrowserLogin(clientIdInput.trim()) },
        enabled = !malSync.isAuthorizing,
        shape = AnimePlayRoleShapes.Button,
        colors = ButtonDefaults.buttonColors(
          containerColor = palette.accent,
          contentColor = palette.onAccent
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("mal_login_button")
      ) {
        Text(
          text = stringResource(
            if (malSync.isAuthorizing) R.string.settings_mal_authorizing else R.string.settings_mal_login_browser
          )
        )
      }
    }

    if (!malSync.lastError.isNullOrBlank()) {
      Text(
        text = malSync.lastError,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
      )
    }
    if (!malSync.statusMessage.isNullOrBlank()) {
      Text(
        text = malSync.statusMessage,
        style = MaterialTheme.typography.bodySmall,
        color = palette.accent
      )
    }

    HorizontalDivider(color = palette.divider)

    OutlinedButton(
      onClick = onExportMalXml,
      shape = AnimePlayRoleShapes.Button,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
    ) {
      Icon(
        imageVector = Icons.Rounded.Download,
        contentDescription = null,
        tint = TextPrimary,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = stringResource(R.string.settings_export_mal_xml),
        color = TextPrimary,
        style = MaterialTheme.typography.labelLarge
      )
    }
  }
}

@Composable
fun AboutSettingsSection(
  appVersionName: String,
  onOpenGuide: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    InfoRow(
      title = stringResource(R.string.settings_about_version),
      value = appVersionName
    )
    HorizontalDivider(color = palette.divider)
    InfoRow(
      title = stringResource(R.string.settings_about_engine),
      value = stringResource(R.string.settings_about_engine_value)
    )
    HorizontalDivider(color = palette.divider)
    InfoRow(
      title = stringResource(R.string.settings_cat_storage),
      value = stringResource(R.string.settings_about_storage_model)
    )
    HorizontalDivider(color = palette.divider)

    OutlinedButton(
      onClick = onOpenGuide,
      shape = AnimePlayRoleShapes.Button,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
        contentDescription = null,
        tint = TextPrimary,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = stringResource(R.string.settings_open_guide_button),
        color = TextPrimary,
        style = MaterialTheme.typography.labelLarge
      )
    }
  }
}

fun formatStorageBytes(bytes: Long): String {
  if (bytes <= 0L) return "0 KB"
  val kb = bytes / 1024.0
  return if (kb < 1024.0) {
    "${kb.roundToInt()} KB"
  } else {
    String.format("%.1f MB", kb / 1024.0)
  }
}
