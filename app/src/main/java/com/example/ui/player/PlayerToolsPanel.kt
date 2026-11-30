package com.example.ui.player

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary
import com.example.util.EqualizerPresets
import com.example.util.TimeFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class PlayerToolsTab(
  val key: String,
  @StringRes val labelRes: Int
) {
  CEPAT("cepat", R.string.player_tools_tab_quick),
  AUDIO("audio", R.string.player_tools_tab_audio),
  SUBTITLE("subtitle", R.string.player_tools_tab_subtitle),
  VIDEO("video", R.string.player_tools_tab_video);

  companion object {
    fun fromKey(key: String): PlayerToolsTab {
      return entries.firstOrNull { it.key == key } ?: CEPAT
    }
  }
}

@Composable
fun PlayerToolsPanel(
  maxWidth: Dp,
  maxHeight: Dp,
  selectedTabKey: String,
  onSelectTab: (String) -> Unit,
  eqPreset: String,
  audioBoostPercent: Int,
  sleepMinutesRemaining: Int?,
  sleepOnEpisodeEnd: Boolean,
  repeatMode: String,
  abPointAMs: Long?,
  abPointBMs: Long?,
  subtitleTracks: List<PlayerTrackOption>,
  subtitleDelayMs: Int,
  subtitleFontSizeSp: Int,
  subtitleColorPreset: String,
  subtitleBold: Boolean,
  subtitleOutline: Boolean,
  subtitleBackgroundBox: Boolean,
  audioDelayMs: Int,
  aspectRatioMode: String,
  nightDimmerPercent: Int,
  autoSkipIntro: Boolean,
  autoSkipOutro: Boolean,
  backgroundAudioPlay: Boolean,
  canUsePip: Boolean,
  onSelectEqPreset: (String) -> Unit,
  onChangeAudioBoost: (Int) -> Unit,
  onSelectSubtitleTrack: (PlayerTrackOption) -> Unit,
  onPickExternalSubtitle: () -> Unit,
  onChangeSubtitleDelay: (Int) -> Unit,
  onChangeSubtitleFontSize: (Int) -> Unit,
  onChangeSubtitleColor: (String) -> Unit,
  onToggleSubtitleBold: (Boolean) -> Unit,
  onToggleSubtitleOutline: (Boolean) -> Unit,
  onToggleSubtitleBackground: (Boolean) -> Unit,
  onChangeAudioDelay: (Int) -> Unit,
  onSelectAspectRatio: (String) -> Unit,
  onChangeNightDimmer: (Int) -> Unit,
  onToggleAutoSkipIntro: (Boolean) -> Unit,
  onToggleAutoSkipOutro: (Boolean) -> Unit,
  onToggleBackgroundAudio: (Boolean) -> Unit,
  onOpenAbRepeatDialog: () -> Unit,
  onOpenSleepTimerDialog: () -> Unit,
  onOpenIntroOutroScanner: () -> Unit,
  onOpenJumpToTime: () -> Unit,
  onOpenMediaInfo: () -> Unit,
  onCaptureScreenshot: () -> Unit,
  onAddBookmark: () -> Unit,
  onEnterPip: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val currentTab = PlayerToolsTab.fromKey(selectedTabKey)
  val isLandscape = maxWidth > maxHeight
  val panelWidth = if (isLandscape) {
    (maxWidth * 0.45f).coerceIn(300.dp, 460.dp)
  } else {
    (maxWidth * 0.90f).coerceIn(280.dp, 400.dp)
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.45f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        )
        .testTag("player_tools_scrim")
    )

    Surface(
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .width(panelWidth)
        .fillMaxHeight()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {}
        )
        .testTag("player_tools_panel"),
      shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
      color = palette.surface,
      border = BorderStroke(1.dp, palette.border)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 12.dp, vertical = 6.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = stringResource(R.string.player_more_tools),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(40.dp)
              .testTag("tools_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.action_close),
              tint = SecondaryGray,
              modifier = Modifier.size(20.dp)
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          PlayerToolsTab.entries.forEach { tab ->
            val selected = tab == currentTab
            Column(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onSelectTab(tab.key) }
                .padding(top = 6.dp)
                .testTag("tools_tab_${tab.key}"),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = stringResource(tab.labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) TextPrimary else SecondaryGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Spacer(modifier = Modifier.height(6.dp))
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(2.dp)
                  .background(if (selected) palette.accent else Color.Transparent)
              )
            }
          }
        }

        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          when (currentTab) {
            PlayerToolsTab.CEPAT -> QuickToolsTab(
              abActive = abPointAMs != null || abPointBMs != null || repeatMode != "off",
              sleepActive = sleepMinutesRemaining != null || sleepOnEpisodeEnd,
              backgroundAudioPlay = backgroundAudioPlay,
              canUsePip = canUsePip,
              onOpenAbRepeat = onOpenAbRepeatDialog,
              onOpenSleepTimer = onOpenSleepTimerDialog,
              onAddBookmark = {
                onAddBookmark()
                onDismiss()
              },
              onOpenJumpToTime = {
                onDismiss()
                onOpenJumpToTime()
              },
              onCaptureScreenshot = {
                onDismiss()
                onCaptureScreenshot()
              },
              onOpenMediaInfo = {
                onDismiss()
                onOpenMediaInfo()
              },
              onEnterPip = {
                onDismiss()
                onEnterPip()
              },
              onToggleBackgroundAudio = { onToggleBackgroundAudio(!backgroundAudioPlay) }
            )

            PlayerToolsTab.AUDIO -> AudioToolsTab(
              eqPreset = eqPreset,
              audioBoostPercent = audioBoostPercent,
              audioDelayMs = audioDelayMs,
              backgroundAudioPlay = backgroundAudioPlay,
              onSelectEqPreset = onSelectEqPreset,
              onChangeAudioBoost = onChangeAudioBoost,
              onChangeAudioDelay = onChangeAudioDelay,
              onToggleBackgroundAudio = onToggleBackgroundAudio
            )

            PlayerToolsTab.SUBTITLE -> SubtitleToolsTab(
              subtitleTracks = subtitleTracks,
              subtitleDelayMs = subtitleDelayMs,
              subtitleFontSizeSp = subtitleFontSizeSp,
              subtitleColorPreset = subtitleColorPreset,
              subtitleBold = subtitleBold,
              subtitleOutline = subtitleOutline,
              subtitleBackgroundBox = subtitleBackgroundBox,
              onSelectSubtitleTrack = onSelectSubtitleTrack,
              onPickExternalSubtitle = {
                onDismiss()
                onPickExternalSubtitle()
              },
              onChangeSubtitleDelay = onChangeSubtitleDelay,
              onChangeSubtitleFontSize = onChangeSubtitleFontSize,
              onChangeSubtitleColor = onChangeSubtitleColor,
              onToggleSubtitleBold = onToggleSubtitleBold,
              onToggleSubtitleOutline = onToggleSubtitleOutline,
              onToggleSubtitleBackground = onToggleSubtitleBackground
            )

            PlayerToolsTab.VIDEO -> VideoToolsTab(
              aspectRatioMode = aspectRatioMode,
              nightDimmerPercent = nightDimmerPercent,
              autoSkipIntro = autoSkipIntro,
              autoSkipOutro = autoSkipOutro,
              onSelectAspectRatio = onSelectAspectRatio,
              onChangeNightDimmer = onChangeNightDimmer,
              onToggleAutoSkipIntro = onToggleAutoSkipIntro,
              onToggleAutoSkipOutro = onToggleAutoSkipOutro,
              onOpenIntroOutroScanner = {
                onDismiss()
                onOpenIntroOutroScanner()
              }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun QuickToolsTab(
  abActive: Boolean,
  sleepActive: Boolean,
  backgroundAudioPlay: Boolean,
  canUsePip: Boolean,
  onOpenAbRepeat: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onAddBookmark: () -> Unit,
  onOpenJumpToTime: () -> Unit,
  onCaptureScreenshot: () -> Unit,
  onOpenMediaInfo: () -> Unit,
  onEnterPip: () -> Unit,
  onToggleBackgroundAudio: () -> Unit
) {
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      QuickToolTile(
        icon = Icons.Rounded.Repeat,
        label = stringResource(R.string.player_tile_ab_repeat),
        isActive = abActive,
        enabled = true,
        onClick = onOpenAbRepeat,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .testTag("tools_tile_ab_repeat")
      )
      QuickToolTile(
        icon = Icons.Rounded.Bedtime,
        label = stringResource(R.string.player_tile_sleep_timer),
        isActive = sleepActive,
        enabled = true,
        onClick = onOpenSleepTimer,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .testTag("tools_tile_sleep_timer")
      )
      QuickToolTile(
        icon = Icons.Rounded.BookmarkAdd,
        label = stringResource(R.string.player_tile_bookmark),
        isActive = false,
        enabled = true,
        onClick = onAddBookmark,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .testTag("tools_tile_bookmark")
      )
      QuickToolTile(
        icon = Icons.Rounded.Schedule,
        label = stringResource(R.string.player_tile_jump),
        isActive = false,
        enabled = true,
        onClick = onOpenJumpToTime,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .testTag("tools_tile_jump")
      )
    }

    Row(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      QuickToolTile(
        icon = Icons.Rounded.CameraAlt,
        label = stringResource(R.string.player_tile_screenshot),
        isActive = false,
        enabled = true,
        onClick = onCaptureScreenshot,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .testTag("tools_tile_screenshot")
      )
      QuickToolTile(
        icon = Icons.Rounded.Info,
        label = stringResource(R.string.player_tile_media_info),
        isActive = false,
        enabled = true,
        onClick = onOpenMediaInfo,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .testTag("tools_tile_media_info")
      )
      QuickToolTile(
        icon = Icons.Rounded.PictureInPictureAlt,
        label = stringResource(R.string.player_tile_pip),
        isActive = false,
        enabled = canUsePip,
        onClick = onEnterPip,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .testTag("tools_tile_pip")
      )
      QuickToolTile(
        icon = Icons.Rounded.Headphones,
        label = stringResource(R.string.player_tile_bg_audio),
        isActive = backgroundAudioPlay,
        enabled = true,
        onClick = onToggleBackgroundAudio,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .testTag("tools_tile_bg_audio")
      )
    }
  }
}

@Composable
private fun QuickToolTile(
  icon: ImageVector,
  label: String,
  isActive: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  val containerColor = if (isActive) palette.accentSoft else palette.surfaceElevated
  val borderColor = if (isActive) palette.accent else palette.border
  val contentTint = if (isActive) palette.accent else TextPrimary

  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(12.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .alpha(if (enabled) 1f else 0.38f)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 4.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = contentTint,
        modifier = Modifier.size(20.dp)
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp),
        color = if (isActive) palette.accent else TextPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun AudioToolsTab(
  eqPreset: String,
  audioBoostPercent: Int,
  audioDelayMs: Int,
  backgroundAudioPlay: Boolean,
  onSelectEqPreset: (String) -> Unit,
  onChangeAudioBoost: (Int) -> Unit,
  onChangeAudioDelay: (Int) -> Unit,
  onToggleBackgroundAudio: (Boolean) -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  var eqExpanded by remember { mutableStateOf(false) }
  val activePreset = EqualizerPresets.findByKey(eqPreset)

  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text(
        text = stringResource(R.string.settings_eq_preset),
        style = MaterialTheme.typography.labelMedium,
        color = SecondaryGray,
        maxLines = 1,
        modifier = Modifier.weight(0.45f)
      )
      Box(modifier = Modifier.weight(0.55f)) {
        Surface(
          onClick = { eqExpanded = true },
          shape = RoundedCornerShape(10.dp),
          color = palette.surfaceElevated,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .testTag("tools_eq_dropdown_button")
        ) {
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = stringResource(activePreset.labelRes),
              style = MaterialTheme.typography.labelMedium,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            Icon(
              imageVector = Icons.Rounded.ArrowDropDown,
              contentDescription = null,
              tint = SecondaryGray,
              modifier = Modifier.size(18.dp)
            )
          }
        }
        DropdownMenu(
          expanded = eqExpanded,
          onDismissRequest = { eqExpanded = false },
          containerColor = palette.surfaceElevated
        ) {
          EqualizerPresets.presets.forEach { preset ->
            val selected = preset.key == eqPreset
            DropdownMenuItem(
              text = {
                Text(
                  text = stringResource(preset.labelRes),
                  color = if (selected) palette.accent else TextPrimary
                )
              },
              trailingIcon = if (selected) {
                {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                  )
                }
              } else null,
              onClick = {
                onSelectEqPreset(preset.key)
                eqExpanded = false
              }
            )
          }
        }
      }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
      Text(
        text = stringResource(R.string.settings_audio_boost, audioBoostPercent),
        style = MaterialTheme.typography.labelMedium,
        color = SecondaryGray,
        maxLines = 1
      )
      Slider(
        value = audioBoostPercent.toFloat(),
        onValueChange = { onChangeAudioBoost(it.roundToInt()) },
        valueRange = 100f..200f,
        steps = 9,
        modifier = Modifier
          .fillMaxWidth()
          .height(32.dp)
          .testTag("tools_audio_boost_slider"),
        colors = SliderDefaults.colors(
          thumbColor = palette.accent,
          activeTrackColor = palette.accent,
          inactiveTrackColor = palette.surfaceElevated
        )
      )
    }

    DelayStepperRow(
      label = stringResource(R.string.player_delay_audio_label),
      delayMs = audioDelayMs,
      onChangeDelay = onChangeAudioDelay,
      tagPrefix = "audio_delay"
    )

    ToolsSwitchRow(
      label = stringResource(R.string.player_background_audio_toggle),
      checked = backgroundAudioPlay,
      onCheckedChange = onToggleBackgroundAudio,
      testTag = "tools_bg_audio_switch"
    )
  }
}

@Composable
private fun SubtitleToolsTab(
  subtitleTracks: List<PlayerTrackOption>,
  subtitleDelayMs: Int,
  subtitleFontSizeSp: Int,
  subtitleColorPreset: String,
  subtitleBold: Boolean,
  subtitleOutline: Boolean,
  subtitleBackgroundBox: Boolean,
  onSelectSubtitleTrack: (PlayerTrackOption) -> Unit,
  onPickExternalSubtitle: () -> Unit,
  onChangeSubtitleDelay: (Int) -> Unit,
  onChangeSubtitleFontSize: (Int) -> Unit,
  onChangeSubtitleColor: (String) -> Unit,
  onToggleSubtitleBold: (Boolean) -> Unit,
  onToggleSubtitleOutline: (Boolean) -> Unit,
  onToggleSubtitleBackground: (Boolean) -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  var trackMenuExpanded by remember { mutableStateOf(false) }
  val activeTrackLabel = subtitleTracks.firstOrNull { it.isSelected }?.label
    ?: stringResource(R.string.player_repeat_off)

  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(modifier = Modifier.weight(1f)) {
        Surface(
          onClick = { trackMenuExpanded = true },
          shape = RoundedCornerShape(10.dp),
          color = palette.surfaceElevated,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .testTag("tools_sub_track_dropdown")
        ) {
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = activeTrackLabel,
              style = MaterialTheme.typography.labelMedium,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            Icon(
              imageVector = Icons.Rounded.ArrowDropDown,
              contentDescription = null,
              tint = SecondaryGray,
              modifier = Modifier.size(18.dp)
            )
          }
        }
        DropdownMenu(
          expanded = trackMenuExpanded,
          onDismissRequest = { trackMenuExpanded = false },
          containerColor = palette.surfaceElevated
        ) {
          subtitleTracks.forEach { track ->
            DropdownMenuItem(
              text = {
                Text(
                  text = track.label,
                  color = if (track.isSelected) palette.accent else TextPrimary
                )
              },
              trailingIcon = if (track.isSelected) {
                {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                  )
                }
              } else null,
              onClick = {
                onSelectSubtitleTrack(track)
                trackMenuExpanded = false
              }
            )
          }
        }
      }

      OutlinedButton(
        onClick = onPickExternalSubtitle,
        shape = AnimePlayRoleShapes.Button,
        border = BorderStroke(1.dp, palette.border),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = Modifier
          .height(38.dp)
          .testTag("tools_sub_pick_file_button")
      ) {
        Text(
          text = stringResource(R.string.player_sub_pick_file_short),
          style = MaterialTheme.typography.labelSmall,
          color = TextPrimary,
          maxLines = 1
        )
      }
    }

    DelayStepperRow(
      label = stringResource(R.string.player_delay_subtitle_label),
      delayMs = subtitleDelayMs,
      onChangeDelay = onChangeSubtitleDelay,
      tagPrefix = "sub_delay"
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Text(
        text = stringResource(R.string.player_sub_size_short),
        style = MaterialTheme.typography.labelMedium,
        color = SecondaryGray,
        maxLines = 1
      )
      Spacer(modifier = Modifier.width(2.dp))
      listOf(
        14 to R.string.settings_subtitle_size_small,
        18 to R.string.settings_subtitle_size_normal,
        22 to R.string.settings_subtitle_size_large,
        26 to R.string.player_sub_size_xlarge_short
      ).forEach { (sizeSp, labelRes) ->
        CompactSelectablePill(
          label = stringResource(labelRes),
          selected = subtitleFontSizeSp == sizeSp,
          onClick = { onChangeSubtitleFontSize(sizeSp) },
          modifier = Modifier
            .weight(1f)
            .testTag("tools_sub_size_$sizeSp")
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        listOf(
          "white" to Color(0xFFFFFFFF),
          "yellow" to Color(0xFFFFEB3B),
          "orange" to Color(0xFFFF8800),
          "cyan" to Color(0xFF00E5FF)
        ).forEach { (preset, swatchColor) ->
          val selected = subtitleColorPreset == preset
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .background(swatchColor)
              .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) palette.accent else palette.border,
                shape = CircleShape
              )
              .clickable { onChangeSubtitleColor(preset) }
              .testTag("tools_sub_color_$preset")
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        CompactSelectablePill(
          label = stringResource(R.string.player_sub_style_bold_short),
          selected = subtitleBold,
          onClick = { onToggleSubtitleBold(!subtitleBold) },
          modifier = Modifier.testTag("tools_sub_bold")
        )
        CompactSelectablePill(
          label = stringResource(R.string.player_sub_style_outline_short),
          selected = subtitleOutline,
          onClick = { onToggleSubtitleOutline(!subtitleOutline) },
          modifier = Modifier.testTag("tools_sub_outline")
        )
        CompactSelectablePill(
          label = stringResource(R.string.player_sub_style_bg_short),
          selected = subtitleBackgroundBox,
          onClick = { onToggleSubtitleBackground(!subtitleBackgroundBox) },
          modifier = Modifier.testTag("tools_sub_bg")
        )
      }
    }
  }
}

@Composable
private fun VideoToolsTab(
  aspectRatioMode: String,
  nightDimmerPercent: Int,
  autoSkipIntro: Boolean,
  autoSkipOutro: Boolean,
  onSelectAspectRatio: (String) -> Unit,
  onChangeNightDimmer: (Int) -> Unit,
  onToggleAutoSkipIntro: (Boolean) -> Unit,
  onToggleAutoSkipOutro: (Boolean) -> Unit,
  onOpenIntroOutroScanner: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Text(
        text = stringResource(R.string.player_aspect_ratio),
        style = MaterialTheme.typography.labelMedium,
        color = SecondaryGray,
        maxLines = 1
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        listOf(
          "fit" to R.string.player_aspect_fit_short,
          "fill" to R.string.player_aspect_fill_short,
          "16_9" to R.string.player_aspect_16_9_short,
          "4_3" to R.string.player_aspect_4_3_short,
          "21_9" to R.string.player_aspect_21_9_short
        ).forEach { (mode, labelRes) ->
          CompactSelectablePill(
            label = stringResource(labelRes),
            selected = aspectRatioMode == mode,
            onClick = { onSelectAspectRatio(mode) },
            modifier = Modifier
              .weight(1f)
              .testTag("tools_aspect_$mode")
          )
        }
      }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
      Text(
        text = stringResource(R.string.player_night_dimmer_title, nightDimmerPercent),
        style = MaterialTheme.typography.labelMedium,
        color = SecondaryGray,
        maxLines = 1
      )
      Slider(
        value = nightDimmerPercent.toFloat(),
        onValueChange = { onChangeNightDimmer(it.roundToInt()) },
        valueRange = 0f..60f,
        steps = 5,
        modifier = Modifier
          .fillMaxWidth()
          .height(30.dp)
          .testTag("tools_night_dimmer_slider"),
        colors = SliderDefaults.colors(
          thumbColor = palette.accent,
          activeTrackColor = palette.accent,
          inactiveTrackColor = palette.surfaceElevated
        )
      )
    }

    ToolsSwitchRow(
      label = stringResource(R.string.settings_auto_skip_intro),
      checked = autoSkipIntro,
      onCheckedChange = onToggleAutoSkipIntro,
      testTag = "tools_auto_skip_intro_switch"
    )

    ToolsSwitchRow(
      label = stringResource(R.string.settings_auto_skip_outro),
      checked = autoSkipOutro,
      onCheckedChange = onToggleAutoSkipOutro,
      testTag = "tools_auto_skip_outro_switch"
    )

    OutlinedButton(
      onClick = onOpenIntroOutroScanner,
      shape = AnimePlayRoleShapes.Button,
      border = BorderStroke(1.dp, palette.border),
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
      modifier = Modifier
        .fillMaxWidth()
        .height(36.dp)
        .testTag("tools_intro_outro_scan_button")
    ) {
      Icon(
        imageVector = Icons.Rounded.AutoFixHigh,
        contentDescription = null,
        tint = TextPrimary,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = stringResource(R.string.intro_outro_dialog_title),
        style = MaterialTheme.typography.labelMedium,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun DelayStepperRow(
  label: String,
  delayMs: Int,
  onChangeDelay: (Int) -> Unit,
  tagPrefix: String
) {
  val palette = LocalAnimePlayPalette.current
  val signedValue = if (delayMs > 0) "+$delayMs" else "$delayMs"

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = SecondaryGray,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f)
    )

    RepeatStepIconButton(
      icon = Icons.Rounded.Remove,
      contentDescription = stringResource(R.string.player_delay_minus_cd),
      delayMs = delayMs,
      step = -50,
      onChangeDelay = onChangeDelay,
      modifier = Modifier.testTag("${tagPrefix}_minus")
    )

    Text(
      text = stringResource(R.string.player_delay_value_ms, signedValue),
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = if (delayMs != 0) palette.accent else TextPrimary,
      textAlign = TextAlign.Center,
      maxLines = 1,
      modifier = Modifier
        .width(58.dp)
        .testTag("${tagPrefix}_value")
    )

    RepeatStepIconButton(
      icon = Icons.Rounded.Add,
      contentDescription = stringResource(R.string.player_delay_plus_cd),
      delayMs = delayMs,
      step = 50,
      onChangeDelay = onChangeDelay,
      modifier = Modifier.testTag("${tagPrefix}_plus")
    )

    Surface(
      onClick = { onChangeDelay(0) },
      enabled = delayMs != 0,
      shape = AnimePlayRoleShapes.Button,
      color = palette.surfaceElevated,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier
        .height(32.dp)
        .alpha(if (delayMs != 0) 1f else 0.45f)
        .testTag("${tagPrefix}_reset")
    ) {
      Box(
        modifier = Modifier.padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = stringResource(R.string.player_sub_delay_reset),
          style = MaterialTheme.typography.labelSmall,
          color = TextPrimary,
          maxLines = 1
        )
      }
    }
  }
}

@Composable
private fun RepeatStepIconButton(
  icon: ImageVector,
  contentDescription: String,
  delayMs: Int,
  step: Int,
  onChangeDelay: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  val currentDelay by rememberUpdatedState(delayMs)
  val currentOnChange by rememberUpdatedState(onChangeDelay)
  val scope = rememberCoroutineScope()
  val interactionSource = remember { MutableInteractionSource() }

  Box(
    modifier = modifier
      .size(34.dp)
      .clip(CircleShape)
      .background(palette.surfaceElevated)
      .border(1.dp, palette.border, CircleShape)
      .indication(interactionSource, ripple())
      .pointerInput(step) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val press = PressInteraction.Press(down.position)
          interactionSource.tryEmit(press)
          currentOnChange((currentDelay + step).coerceIn(-5000, 5000))
          val repeatJob = scope.launch {
            delay(350L)
            while (isActive) {
              currentOnChange((currentDelay + step).coerceIn(-5000, 5000))
              delay(75L)
            }
          }
          val up = waitForUpOrCancellation()
          repeatJob.cancel()
          if (up != null) {
            interactionSource.tryEmit(PressInteraction.Release(press))
          } else {
            interactionSource.tryEmit(PressInteraction.Cancel(press))
          }
        }
      },
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = TextPrimary,
      modifier = Modifier.size(16.dp)
    )
  }
}

@Composable
private fun CompactSelectablePill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  Surface(
    onClick = onClick,
    shape = AnimePlayRoleShapes.Chip,
    color = if (selected) palette.accentSoft else palette.surfaceElevated,
    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
    modifier = modifier.height(30.dp)
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 8.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) palette.accent else SecondaryGray,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun ToolsSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String
) {
  val palette = LocalAnimePlayPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 34.dp)
      .clip(RoundedCornerShape(8.dp))
      .clickable { onCheckedChange(!checked) }
      .padding(horizontal = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = TextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .weight(1f)
        .padding(end = 8.dp)
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = palette.accent,
        checkedBorderColor = palette.accent,
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = palette.surfaceElevated,
        uncheckedBorderColor = palette.border
      )
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AbRepeatDialog(
  abPointAMs: Long?,
  abPointBMs: Long?,
  repeatMode: String,
  onSetAbPointA: () -> Unit,
  onSetAbPointB: () -> Unit,
  onClearAbRepeat: () -> Unit,
  onSelectRepeatMode: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val chipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = palette.accentSoft,
    selectedLabelColor = palette.accent,
    containerColor = palette.surfaceElevated,
    labelColor = SecondaryGray
  )
  val aSet = abPointAMs != null
  val bSet = abPointBMs != null

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = AnimePlayRoleShapes.Dialog,
    containerColor = palette.surface,
    title = {
      Text(
        text = stringResource(R.string.player_ab_dialog_title),
        style = MaterialTheme.typography.titleLarge
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (aSet && bSet) {
          Text(
            text = stringResource(
              R.string.player_ab_active_badge,
              TimeFormatters.formatDuration(abPointAMs!!),
              TimeFormatters.formatDuration(abPointBMs!!)
            ),
            style = MaterialTheme.typography.labelMedium,
            color = palette.accent
          )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = aSet,
            onClick = onSetAbPointA,
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = aSet,
              borderColor = palette.border,
              selectedBorderColor = palette.accent
            ),
            label = {
              val label = if (aSet) {
                "${stringResource(R.string.player_ab_set_a)} (${TimeFormatters.formatDuration(abPointAMs!!)})"
              } else {
                stringResource(R.string.player_ab_set_a)
              }
              Text(label, style = MaterialTheme.typography.labelSmall)
            },
            colors = chipColors
          )
          FilterChip(
            selected = bSet,
            onClick = onSetAbPointB,
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = bSet,
              borderColor = palette.border,
              selectedBorderColor = palette.accent
            ),
            label = {
              val label = if (bSet) {
                "${stringResource(R.string.player_ab_set_b)} (${TimeFormatters.formatDuration(abPointBMs!!)})"
              } else {
                stringResource(R.string.player_ab_set_b)
              }
              Text(label, style = MaterialTheme.typography.labelSmall)
            },
            colors = chipColors
          )
          if (aSet || bSet) {
            FilterChip(
              selected = false,
              onClick = onClearAbRepeat,
              shape = AnimePlayRoleShapes.Chip,
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = false,
                borderColor = palette.border,
                selectedBorderColor = palette.accent
              ),
              label = { Text(stringResource(R.string.player_ab_clear), style = MaterialTheme.typography.labelSmall) },
              colors = chipColors
            )
          }
        }

        HorizontalDivider(color = palette.divider)

        Text(
          text = stringResource(R.string.player_repeat_mode_title),
          style = MaterialTheme.typography.labelMedium,
          color = SecondaryGray
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(
            "off" to R.string.player_repeat_off,
            "one" to R.string.player_repeat_one,
            "all" to R.string.player_repeat_all
          ).forEach { (key, res) ->
            val selected = repeatMode == key
            FilterChip(
              selected = selected,
              onClick = { onSelectRepeatMode(key) },
              shape = AnimePlayRoleShapes.Chip,
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = palette.border,
                selectedBorderColor = palette.accent
              ),
              label = { Text(stringResource(res), style = MaterialTheme.typography.labelSmall) },
              colors = chipColors
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        shape = AnimePlayRoleShapes.Button
      ) {
        Text(stringResource(R.string.action_close), color = SecondaryGray)
      }
    }
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
  sleepMinutesRemaining: Int?,
  sleepOnEpisodeEnd: Boolean,
  onSelectSleepMinutes: (Int?) -> Unit,
  onSelectSleepEndOfEpisode: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val chipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = palette.accentSoft,
    selectedLabelColor = palette.accent,
    containerColor = palette.surfaceElevated,
    labelColor = SecondaryGray
  )
  val sleepOff = sleepMinutesRemaining == null && !sleepOnEpisodeEnd

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = AnimePlayRoleShapes.Dialog,
    containerColor = palette.surface,
    title = {
      Text(
        text = stringResource(R.string.player_sleep_timer),
        style = MaterialTheme.typography.titleLarge
      )
    },
    text = {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        FilterChip(
          selected = sleepOff,
          onClick = {
            onSelectSleepMinutes(null)
            onDismiss()
          },
          shape = AnimePlayRoleShapes.Chip,
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = sleepOff,
            borderColor = palette.border,
            selectedBorderColor = palette.accent
          ),
          label = { Text(stringResource(R.string.player_sleep_off), style = MaterialTheme.typography.labelSmall) },
          colors = chipColors
        )
        listOf(15, 30, 45, 60).forEach { mins ->
          val selected = sleepMinutesRemaining == mins
          FilterChip(
            selected = selected,
            onClick = {
              onSelectSleepMinutes(mins)
              onDismiss()
            },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              borderColor = palette.border,
              selectedBorderColor = palette.accent
            ),
            label = { Text(stringResource(R.string.player_sleep_minutes, mins), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
        }
        FilterChip(
          selected = sleepOnEpisodeEnd,
          onClick = {
            onSelectSleepEndOfEpisode()
            onDismiss()
          },
          shape = AnimePlayRoleShapes.Chip,
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = sleepOnEpisodeEnd,
            borderColor = palette.border,
            selectedBorderColor = palette.accent
          ),
          label = { Text(stringResource(R.string.player_sleep_end_ep), style = MaterialTheme.typography.labelSmall) },
          colors = chipColors
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        shape = AnimePlayRoleShapes.Button
      ) {
        Text(stringResource(R.string.action_close), color = SecondaryGray)
      }
    }
  )
}
