package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary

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
