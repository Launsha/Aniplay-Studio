package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary
import com.example.util.EqualizerPresets
import kotlin.math.roundToInt

data class PlayerTrackOption(
  val id: Int,
  val label: String,
  val isSelected: Boolean
)

@Composable
fun TrackSelectorDialog(
  audioTracks: List<PlayerTrackOption>,
  subtitleTracks: List<PlayerTrackOption>,
  onSelectAudioTrack: (PlayerTrackOption) -> Unit,
  onSelectSubtitleTrack: (PlayerTrackOption) -> Unit,
  onPickExternalSubtitle: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = AnimePlayRoleShapes.Dialog,
    containerColor = palette.surface,
    title = {
      Text(
        text = stringResource(R.string.player_tracks_title),
        style = MaterialTheme.typography.titleLarge
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Audiotrack,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(R.string.player_audio_tracks),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
          )
        }
        if (audioTracks.isEmpty()) {
          Text(
            text = stringResource(R.string.player_no_audio_tracks),
            style = MaterialTheme.typography.bodySmall,
            color = SecondaryGray
          )
        } else {
          audioTracks.forEach { track ->
            TrackOptionRow(
              label = track.label,
              isSelected = track.isSelected,
              onClick = {
                onSelectAudioTrack(track)
                onDismiss()
              }
            )
          }
        }

        HorizontalDivider(color = palette.divider)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Subtitles,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(R.string.player_subtitle_tracks),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
          )
        }
        subtitleTracks.forEach { track ->
          TrackOptionRow(
            label = track.label,
            isSelected = track.isSelected,
            onClick = {
              onSelectSubtitleTrack(track)
              onDismiss()
            }
          )
        }
        OutlinedButton(
          onClick = {
            onDismiss()
            onPickExternalSubtitle()
          },
          shape = AnimePlayRoleShapes.Button,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = stringResource(R.string.player_select_subtitle),
            color = TextPrimary
          )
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

@Composable
private fun TrackOptionRow(
  label: String,
  isSelected: Boolean,
  onClick: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  Surface(
    color = if (isSelected) palette.surfaceElevated else palette.surface,
    shape = RoundedCornerShape(12.dp),
    border = if (isSelected) BorderStroke(1.dp, palette.border) else null,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = TextPrimary
      )
      if (isSelected) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          tint = palette.accent,
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VlcToolsDialog(
  eqPreset: String,
  audioBoostPercent: Int,
  sleepMinutesRemaining: Int?,
  sleepOnEpisodeEnd: Boolean,
  repeatMode: String,
  abPointAMs: Long?,
  abPointBMs: Long?,
  subtitleDelayMs: Int,
  audioDelayMs: Int,
  nightDimmerPercent: Int,
  autoSkipIntro: Boolean,
  autoSkipOutro: Boolean,
  backgroundAudioPlay: Boolean,
  canUsePip: Boolean,
  chaptersCount: Int = 0,
  onSelectEqPreset: (String) -> Unit,
  onChangeAudioBoost: (Int) -> Unit,
  onSelectSleepMinutes: (Int?) -> Unit,
  onSelectSleepEndOfEpisode: () -> Unit,
  onSelectRepeatMode: (String) -> Unit,
  onSetAbPointA: () -> Unit,
  onSetAbPointB: () -> Unit,
  onClearAbRepeat: () -> Unit,
  onChangeSubtitleDelay: (Int) -> Unit,
  onChangeAudioDelay: (Int) -> Unit,
  onChangeNightDimmer: (Int) -> Unit,
  onToggleAutoSkipIntro: (Boolean) -> Unit,
  onToggleAutoSkipOutro: (Boolean) -> Unit,
  onToggleBackgroundAudio: (Boolean) -> Unit,
  onOpenIntroOutroScanner: () -> Unit,
  onOpenChapters: () -> Unit = {},
  onOpenJumpToTime: () -> Unit,
  onOpenMediaInfo: () -> Unit,
  onCaptureScreenshot: () -> Unit,
  onAddBookmark: () -> Unit,
  onEnterPip: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val chipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = palette.accentSoft,
    selectedLabelColor = palette.accent,
    containerColor = palette.surface,
    labelColor = SecondaryGray
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = AnimePlayRoleShapes.Dialog,
    containerColor = palette.surface,
    title = {
      Text(
        text = stringResource(R.string.player_more_tools),
        style = MaterialTheme.typography.titleLarge
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 450.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenIntroOutroScanner()
          },
          shape = AnimePlayRoleShapes.Button,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoFixHigh,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.intro_outro_dialog_title),
            color = TextPrimary
          )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = autoSkipIntro,
            onClick = { onToggleAutoSkipIntro(!autoSkipIntro) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, autoSkipIntro, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.settings_auto_skip_intro), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          FilterChip(
            selected = autoSkipOutro,
            onClick = { onToggleAutoSkipOutro(!autoSkipOutro) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, autoSkipOutro, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.settings_auto_skip_outro), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          FilterChip(
            selected = backgroundAudioPlay,
            onClick = { onToggleBackgroundAudio(!backgroundAudioPlay) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, backgroundAudioPlay, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_background_audio_toggle), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
        }

        HorizontalDivider(color = palette.divider)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(Icons.Rounded.Repeat, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
          Text(stringResource(R.string.player_ab_repeat_title), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          val aSet = abPointAMs != null
          val bSet = abPointBMs != null
          FilterChip(
            selected = aSet,
            onClick = onSetAbPointA,
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, aSet, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_ab_set_a), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          FilterChip(
            selected = bSet,
            onClick = onSetAbPointB,
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, bSet, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_ab_set_b), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          if (aSet || bSet) {
            FilterChip(
              selected = false,
              onClick = onClearAbRepeat,
              shape = AnimePlayRoleShapes.Chip,
              border = FilterChipDefaults.filterChipBorder(true, false, borderColor = palette.border, selectedBorderColor = TextPrimary),
              label = { Text(stringResource(R.string.player_ab_clear), style = MaterialTheme.typography.labelSmall) },
              colors = chipColors
            )
          }
        }
        Text(stringResource(R.string.player_repeat_mode_title), style = MaterialTheme.typography.labelSmall, color = SecondaryGray)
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
              border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = palette.border, selectedBorderColor = TextPrimary),
              label = { Text(stringResource(res), style = MaterialTheme.typography.labelSmall) },
              colors = chipColors
            )
          }
        }

        HorizontalDivider(color = palette.divider)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Equalizer,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(R.string.player_equalizer_title),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
          )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          EqualizerPresets.presets.forEach { preset ->
            val selected = eqPreset == preset.key
            FilterChip(
              selected = selected,
              onClick = { onSelectEqPreset(preset.key) },
              shape = AnimePlayRoleShapes.Chip,
              border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = palette.border, selectedBorderColor = TextPrimary),
              label = { Text(stringResource(preset.labelRes), style = MaterialTheme.typography.labelSmall) },
              colors = chipColors
            )
          }
        }
        Text(
          text = stringResource(EqualizerPresets.findByKey(eqPreset).descriptionRes),
          style = MaterialTheme.typography.labelSmall,
          color = SecondaryGray
        )
        Text(
          text = stringResource(R.string.settings_audio_boost, audioBoostPercent),
          style = MaterialTheme.typography.labelSmall,
          color = SecondaryGray
        )
        Slider(
          value = audioBoostPercent.toFloat(),
          onValueChange = { onChangeAudioBoost(it.roundToInt()) },
          valueRange = 100f..200f,
          steps = 9,
          colors = SliderDefaults.colors(
            thumbColor = palette.accent,
            activeTrackColor = palette.accent,
            inactiveTrackColor = palette.surfaceElevated
          )
        )

        HorizontalDivider(color = palette.divider)

        val subDelayPrefix = if (subtitleDelayMs > 0) "+" else ""
        Text(
          text = stringResource(R.string.player_sub_delay_title, "$subDelayPrefix$subtitleDelayMs"),
          style = MaterialTheme.typography.labelSmall,
          color = SecondaryGray
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(
            selected = false,
            onClick = { onChangeSubtitleDelay(subtitleDelayMs - 50) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, false, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_delay_step_minus), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          FilterChip(
            selected = false,
            onClick = { onChangeSubtitleDelay(subtitleDelayMs + 50) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, false, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_delay_step_plus), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          FilterChip(
            selected = subtitleDelayMs == 0,
            onClick = { onChangeSubtitleDelay(0) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, subtitleDelayMs == 0, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_sub_delay_reset), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
        }

        val audioDelayPrefix = if (audioDelayMs > 0) "+" else ""
        Text(
          text = stringResource(R.string.player_audio_delay_title, "$audioDelayPrefix$audioDelayMs"),
          style = MaterialTheme.typography.labelSmall,
          color = SecondaryGray
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(
            selected = false,
            onClick = { onChangeAudioDelay(audioDelayMs - 50) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, false, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_delay_step_minus), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          FilterChip(
            selected = false,
            onClick = { onChangeAudioDelay(audioDelayMs + 50) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, false, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_delay_step_plus), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          FilterChip(
            selected = audioDelayMs == 0,
            onClick = { onChangeAudioDelay(0) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, audioDelayMs == 0, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_sub_delay_reset), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
        }

        Text(
          text = stringResource(R.string.player_night_dimmer_title, nightDimmerPercent),
          style = MaterialTheme.typography.labelSmall,
          color = SecondaryGray
        )
        Slider(
          value = nightDimmerPercent.toFloat(),
          onValueChange = { onChangeNightDimmer(it.roundToInt()) },
          valueRange = 0f..60f,
          steps = 5,
          colors = SliderDefaults.colors(
            thumbColor = palette.accent,
            activeTrackColor = palette.accent,
            inactiveTrackColor = palette.surfaceElevated
          )
        )

        HorizontalDivider(color = palette.divider)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Bedtime,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(R.string.player_sleep_timer),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
          )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          val sleepOff = sleepMinutesRemaining == null && !sleepOnEpisodeEnd
          FilterChip(
            selected = sleepOff,
            onClick = { onSelectSleepMinutes(null) },
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, sleepOff, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_sleep_off), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
          listOf(15, 30, 45, 60).forEach { mins ->
            val selected = sleepMinutesRemaining == mins
            FilterChip(
              selected = selected,
              onClick = { onSelectSleepMinutes(mins) },
              shape = AnimePlayRoleShapes.Chip,
              border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = palette.border, selectedBorderColor = TextPrimary),
              label = {
                Text(
                  text = stringResource(R.string.player_sleep_minutes, mins),
                  style = MaterialTheme.typography.labelSmall
                )
              },
              colors = chipColors
            )
          }
          FilterChip(
            selected = sleepOnEpisodeEnd,
            onClick = onSelectSleepEndOfEpisode,
            shape = AnimePlayRoleShapes.Chip,
            border = FilterChipDefaults.filterChipBorder(true, sleepOnEpisodeEnd, borderColor = palette.border, selectedBorderColor = TextPrimary),
            label = { Text(stringResource(R.string.player_sleep_end_ep), style = MaterialTheme.typography.labelSmall) },
            colors = chipColors
          )
        }

        HorizontalDivider(color = palette.divider)

        if (chaptersCount > 0) {
          OutlinedButton(
            onClick = {
              onDismiss()
              onOpenChapters()
            },
            shape = AnimePlayRoleShapes.Button,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.AutoMirrored.Rounded.List, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.player_chapters_button, chaptersCount), color = TextPrimary)
          }
        }

        OutlinedButton(
          onClick = {
            onAddBookmark()
            onDismiss()
          },
          shape = AnimePlayRoleShapes.Button,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.player_bookmark_moment), color = TextPrimary)
        }

        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenJumpToTime()
          },
          shape = AnimePlayRoleShapes.Button,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.player_jump_to_time), color = TextPrimary)
        }

        OutlinedButton(
          onClick = {
            onDismiss()
            onCaptureScreenshot()
          },
          shape = AnimePlayRoleShapes.Button,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.player_screenshot), color = TextPrimary)
        }

        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenMediaInfo()
          },
          shape = AnimePlayRoleShapes.Button,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(Icons.Rounded.Info, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.player_media_info), color = TextPrimary)
        }

        if (canUsePip) {
          OutlinedButton(
            onClick = {
              onDismiss()
              onEnterPip()
            },
            shape = AnimePlayRoleShapes.Button,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(
              imageVector = Icons.Rounded.PictureInPictureAlt,
              contentDescription = null,
              tint = TextPrimary,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.player_pip_mode),
              color = TextPrimary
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
