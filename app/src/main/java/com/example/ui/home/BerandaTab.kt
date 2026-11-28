package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.AnimeWithStats
import com.example.data.local.entity.EpisodeWithAnime
import com.example.ui.components.AnimePosterImage
import com.example.ui.components.VideoThumbnail
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary
import com.example.util.scaleOnPress
import java.util.Calendar

@Composable
fun BerandaTab(
  state: HomeUiState,
  onAnimeClick: (Long) -> Unit,
  onEpisodeClick: (Long) -> Unit,
  onPlayAnimeFromStart: (Long) -> Unit,
  onOpenLibraryTab: () -> Unit,
  onOpenSettingsTab: () -> Unit,
  onRefresh: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.background)
  ) {
    // Dedicated Beranda top bar: greeting only
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greetingRes = when (hour) {
      in 4..10 -> R.string.greeting_morning
      in 11..14 -> R.string.greeting_afternoon
      in 15..18 -> R.string.greeting_evening
      else -> R.string.greeting_night
    }
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .testTag("welcome_greeting_card")
    ) {
      Text(
        text = stringResource(greetingRes),
        style = MaterialTheme.typography.headlineMedium,
        color = TextPrimary
      )
    }

    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(24.dp),
      modifier = Modifier
        .fillMaxSize()
        .testTag("beranda_tab")
    ) {
      // 1. Hero card: Continue Watching or Latest Added
      if (state.continueWatching.isNotEmpty()) {
        val heroEpisode = state.continueWatching.first()
        item {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = stringResource(R.string.home_continue_watching),
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary
            )
            HeroContinueWatchingCard(
              item = heroEpisode,
              onClick = { onEpisodeClick(heroEpisode.episode.id) }
            )
          }
        }
      } else if (state.recentAddedAnime.isNotEmpty()) {
        val latestAnime = state.recentAddedAnime.first()
        item {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = stringResource(R.string.home_hero_start_watching),
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary
            )
            HeroStartWatchingCard(
              item = latestAnime,
              onClick = { onPlayAnimeFromStart(latestAnime.anime.id) }
            )
          }
        }
      } else if ((state.hasScannedOnce || !state.hasConfiguredFolders) && !state.isScanning) {
        item {
          EmptyLibraryState(
            isFiltered = false,
            foldersLabel = state.configuredFoldersLabel,
            onRefresh = onRefresh,
            onOpenSettings = onOpenSettingsTab,
            onClearSearch = {}
          )
        }
      }

      // 2. Terakhir ditambahkan (hide if empty)
      if (state.recentAddedAnime.isNotEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = stringResource(R.string.home_recent_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
              )
              TextButton(onClick = onOpenLibraryTab) {
                Text(
                  text = stringResource(R.string.home_view_all_library),
                  style = MaterialTheme.typography.labelLarge,
                  color = SecondaryGray
                )
              }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              items(state.recentAddedAnime.take(10), key = { it.anime.id }) { item ->
                CompactAnimeShowcaseCard(
                  item = item,
                  onClick = { onAnimeClick(item.anime.id) }
                )
              }
            }
          }
        }
      }

      // 3. Favorit (hide if empty)
      if (state.favoriteAnime.isNotEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = stringResource(R.string.library_chip_favorites),
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              items(state.favoriteAnime, key = { it.anime.id }) { item ->
                CompactAnimeShowcaseCard(
                  item = item,
                  onClick = { onAnimeClick(item.anime.id) }
                )
              }
            }
          }
        }
      }

      // 4. Playlist rows (non-empty playlists only)
      items(state.playlistSections, key = { it.playlist.id }) { section ->
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = section.playlist.name,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(section.items, key = { it.anime.id }) { item ->
              CompactAnimeShowcaseCard(
                item = item,
                onClick = { onAnimeClick(item.anime.id) }
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroContinueWatchingCard(
  item: EpisodeWithAnime,
  onClick: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val interaction = remember { MutableInteractionSource() }
  val progress = if (item.episode.durationMs > 0L) {
    (item.episode.lastPositionMs.toFloat() / item.episode.durationMs.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }
  val remainingText = if (item.episode.durationMs > 0L) {
    val remainingMs = (item.episode.durationMs - item.episode.lastPositionMs).coerceAtLeast(0L)
    val remainingMins = (remainingMs / 60_000L).toInt()
    if (remainingMins < 1) {
      stringResource(R.string.home_hero_episode_less_min, item.episode.number)
    } else {
      stringResource(R.string.home_hero_episode_remaining, item.episode.number, remainingMins)
    }
  } else {
    stringResource(R.string.home_episode_badge, item.episode.number)
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .aspectRatio(16f / 9f)
      .clip(RoundedCornerShape(10.dp))
      .scaleOnPress(interaction)
      .clickable(interactionSource = interaction, indication = null, onClick = onClick)
      .testTag("continue_card_${item.episode.id}")
  ) {
    VideoThumbnail(
      uri = item.episode.fileUri,
      contentDescription = stringResource(R.string.cd_anime_thumbnail, item.anime.title),
      modifier = Modifier.fillMaxSize(),
      targetWidthPx = 720,
      targetHeightPx = 405
    )

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color.Transparent,
              Color.Black.copy(alpha = 0.28f),
              Color.Black.copy(alpha = 0.88f)
            )
          )
        )
    )

    Row(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = item.anime.title,
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = remainingText,
          style = MaterialTheme.typography.bodySmall,
          color = TextPrimary.copy(alpha = 0.85f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(palette.accent),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = stringResource(R.string.player_play),
          tint = palette.onAccent,
          modifier = Modifier.size(28.dp)
        )
      }
    }

    LinearProgressIndicator(
      progress = { progress },
      color = palette.accent,
      trackColor = Color.White.copy(alpha = 0.22f),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(3.dp)
    )
  }
}

@Composable
private fun HeroStartWatchingCard(
  item: AnimeWithStats,
  onClick: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val interaction = remember { MutableInteractionSource() }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .aspectRatio(16f / 9f)
      .clip(RoundedCornerShape(10.dp))
      .scaleOnPress(interaction)
      .clickable(interactionSource = interaction, indication = null, onClick = onClick)
      .testTag("hero_start_card_${item.anime.id}")
  ) {
    AnimePosterImage(
      posterUri = item.anime.posterDisplayUri,
      title = item.anime.title,
      contentDescription = stringResource(R.string.cd_anime_thumbnail, item.anime.title),
      modifier = Modifier.fillMaxSize(),
      targetWidthPx = 720,
      targetHeightPx = 405
    )

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color.Transparent,
              Color.Black.copy(alpha = 0.25f),
              Color.Black.copy(alpha = 0.86f)
            )
          )
        )
    )

    Row(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = item.anime.title,
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${stringResource(R.string.home_hero_start_watching)} · ${
            stringResource(R.string.home_episode_count, item.anime.episodeCount)
          }",
          style = MaterialTheme.typography.bodySmall,
          color = TextPrimary.copy(alpha = 0.85f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(palette.accent),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = stringResource(R.string.home_hero_start_watching),
          tint = palette.onAccent,
          modifier = Modifier.size(28.dp)
        )
      }
    }
  }
}

@Composable
private fun CompactAnimeShowcaseCard(
  item: AnimeWithStats,
  onClick: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val interaction = remember { MutableInteractionSource() }
  val isCompleted = item.anime.episodeCount > 0 && item.watchedCount >= item.anime.episodeCount
  val isInProgress = item.watchedCount > 0 && !isCompleted
  val watchedFraction = if (item.anime.episodeCount > 0) {
    (item.watchedCount.toFloat() / item.anime.episodeCount.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }

  Column(
    modifier = Modifier
      .width(124.dp)
      .scaleOnPress(interaction)
      .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(2f / 3f)
        .clip(AnimePlayRoleShapes.Poster)
    ) {
      AnimePosterImage(
        posterUri = item.anime.posterDisplayUri,
        title = item.anime.title,
        contentDescription = stringResource(R.string.cd_anime_thumbnail, item.anime.title),
        modifier = Modifier.fillMaxSize(),
        targetWidthPx = 280,
        targetHeightPx = 420
      )

      if (isInProgress) {
        LinearProgressIndicator(
          progress = { watchedFraction },
          color = palette.accent,
          trackColor = Color.White.copy(alpha = 0.24f),
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(3.dp)
        )
      }
    }

    Text(
      text = item.anime.title,
      style = MaterialTheme.typography.bodySmall.copy(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium
      ),
      color = TextPrimary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis
    )
  }
}
