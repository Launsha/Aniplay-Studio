package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.EpisodeWithAnime
import com.example.ui.components.VideoThumbnail
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary
import com.example.util.TimeFormatters
import kotlin.math.roundToInt

@Composable
fun StatistikTab(
  state: HomeUiState,
  onEpisodeClick: (Long) -> Unit
) {
  val palette = LocalAnimePlayPalette.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.background)
  ) {
    // Dedicated Statistik top bar
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
      Text(
        text = stringResource(R.string.stats_page_title),
        style = MaterialTheme.typography.headlineMedium,
        color = TextPrimary
      )
    }

    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(24.dp),
      modifier = Modifier
        .fillMaxSize()
        .testTag("statistik_tab")
    ) {
      // 1. 2x2 Totals Grid
      item {
        StatsSummaryGrid(
          totalWatchedMs = state.totalWatchedMs,
          watchedEpisodes = state.totalWatchedEpisodes,
          seriesCount = state.allLibrary.size,
          streakDays = state.watchStreakDays
        )
      }

      // 2. Weekly Chart (always 7 bars)
      item {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
          HorizontalDivider(color = palette.divider)
          AnimeStatisticsSection(weeklyStats = state.weeklyStats)
        }
      }

      // 3. Achievements Badge Tiles
      item {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
          HorizontalDivider(color = palette.divider)
          AchievementsSection(
            achievements = state.achievements,
            completedAnimeCount = state.completedAnimeCount
          )
        }
      }

      // 4. Progress-derived MyAnimeList status breakdown
      if (state.allLibrary.isNotEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            HorizontalDivider(color = palette.divider)
            MalStatusBreakdownSection(
              totalCount = state.allLibrary.size,
              breakdown = state.malStatusBreakdown
            )
          }
        }
      }

      // 5. Recent History
      item {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
          HorizontalDivider(color = palette.divider)
          Text(
            text = stringResource(R.string.stats_recent_history_title),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
          )

          if (state.recentHistory.isEmpty()) {
            Text(
              text = stringResource(R.string.stats_recent_history_empty),
              style = MaterialTheme.typography.bodySmall,
              color = SecondaryGray
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              state.recentHistory.forEach { historyItem ->
                RecentHistoryRow(
                  item = historyItem,
                  onClick = { onEpisodeClick(historyItem.episode.id) }
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatsSummaryGrid(
  totalWatchedMs: Long,
  watchedEpisodes: Int,
  seriesCount: Int,
  streakDays: Int
) {
  val totalHours = totalWatchedMs / 3_600_000.0
  val watchTimeDisplay = if (totalHours >= 1.0 || totalWatchedMs == 0L) {
    stringResource(R.string.home_hours_value, totalHours)
  } else {
    val mins = (totalWatchedMs / 60_000L).coerceAtLeast(1L).toInt()
    stringResource(R.string.home_minutes_value, mins)
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("home_summary_banner"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      StatMetricTile(
        value = watchTimeDisplay,
        label = stringResource(R.string.stats_card_watch_time),
        modifier = Modifier.weight(1f)
      )
      StatMetricTile(
        value = watchedEpisodes.toString(),
        label = stringResource(R.string.stats_card_episodes),
        modifier = Modifier.weight(1f)
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      StatMetricTile(
        value = seriesCount.toString(),
        label = stringResource(R.string.stats_card_series),
        modifier = Modifier.weight(1f)
      )
      StatMetricTile(
        value = stringResource(R.string.stats_streak_days, streakDays),
        label = stringResource(R.string.stats_card_streak),
        modifier = Modifier
          .weight(1f)
          .testTag("stats_streak_card")
      )
    }
  }
}

@Composable
private fun StatMetricTile(
  value: String,
  label: String,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  Surface(
    color = palette.surface,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, palette.border),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = SecondaryGray,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun AnimeStatisticsSection(
  weeklyStats: List<DayWatchStat>
) {
  val palette = LocalAnimePlayPalette.current
  val dayLabels = listOf(
    stringResource(R.string.day_mon),
    stringResource(R.string.day_tue),
    stringResource(R.string.day_wed),
    stringResource(R.string.day_thu),
    stringResource(R.string.day_fri),
    stringResource(R.string.day_sat),
    stringResource(R.string.day_sun)
  )

  val hasAnyActivity = weeklyStats.any { it.minutes > 0f }
  val maxMinutes = weeklyStats.maxOfOrNull { it.minutes }?.coerceAtLeast(10f) ?: 10f

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("anime_statistics_section"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = stringResource(R.string.home_anime_statistics_title),
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary
      )
      Text(
        text = stringResource(R.string.home_anime_statistics_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = SecondaryGray
      )
    }

    Surface(
      color = palette.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Bottom
        ) {
          (0 until 7).forEach { index ->
            val stat = weeklyStats.getOrNull(index) ?: DayWatchStat(index + 1, 0f)
            val isActive = stat.minutes > 0f
            val barHeightDp = if (isActive) {
              ((stat.minutes / maxMinutes) * 100f).coerceIn(14f, 100f).dp
            } else {
              18.dp
            }
            Column(
              modifier = Modifier.weight(1f),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Box(
                modifier = Modifier.height(104.dp),
                contentAlignment = Alignment.BottomCenter
              ) {
                Box(
                  modifier = Modifier
                    .width(20.dp)
                    .height(barHeightDp)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(
                      if (isActive) {
                        palette.accent
                      } else {
                        palette.surfaceElevated.copy(alpha = 0.6f)
                      }
                    )
                )
              }
              Text(
                text = dayLabels.getOrElse(index) { "" },
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryGray
              )
              Text(
                text = "${stat.minutes.roundToInt()}m",
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) TextPrimary else SecondaryGray.copy(alpha = 0.55f)
              )
            }
          }
        }

        if (!hasAnyActivity) {
          Text(
            text = stringResource(R.string.stats_weekly_empty_short),
            style = MaterialTheme.typography.bodySmall,
            color = SecondaryGray
          )
        }
      }
    }
  }
}

@Composable
private fun AchievementsSection(
  achievements: List<MilestoneInfo>,
  completedAnimeCount: Int
) {
  val palette = LocalAnimePlayPalette.current
  var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
  val selectedMilestone = achievements.firstOrNull { it.id == selectedId }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("stats_achievements_section"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(R.string.stats_achievements_title),
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary
      )
      Text(
        text = "${stringResource(R.string.stats_completed_series_label)}: $completedAnimeCount",
        style = MaterialTheme.typography.labelSmall,
        color = SecondaryGray
      )
    }

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      items(achievements, key = { it.id }) { milestone ->
        val isSelected = selectedId == milestone.id
        Column(
          modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .border(
              width = 1.dp,
              color = if (isSelected) palette.accent else palette.border,
              shape = RoundedCornerShape(12.dp)
            )
            .clickable {
              selectedId = if (isSelected) null else milestone.id
            }
            .alpha(if (milestone.isUnlocked) 1f else 0.45f)
            .padding(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(if (milestone.isUnlocked) palette.accentSoft else palette.surfaceElevated),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (milestone.isUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
              contentDescription = null,
              tint = if (milestone.isUnlocked) palette.accent else SecondaryGray,
              modifier = Modifier.size(20.dp)
            )
          }
          Text(
            text = stringResource(milestone.titleRes),
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }

    Text(
      text = if (selectedMilestone != null) {
        "${stringResource(selectedMilestone.titleRes)} — ${stringResource(selectedMilestone.descRes)}"
      } else {
        stringResource(R.string.stats_tap_badge_hint)
      },
      style = MaterialTheme.typography.bodySmall,
      color = SecondaryGray
    )
  }
}

@Composable
private fun MalStatusBreakdownSection(
  totalCount: Int,
  breakdown: Map<String, Int>
) {
  val palette = LocalAnimePlayPalette.current
  val statuses = listOf(
    "plan_to_watch" to R.string.stats_status_want_to_watch,
    "watching" to R.string.mal_status_watching,
    "completed" to R.string.mal_status_completed
  )
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = stringResource(R.string.stats_mal_breakdown_title),
      style = MaterialTheme.typography.titleMedium,
      color = TextPrimary
    )
    statuses.forEach { (key, labelRes) ->
      val count = breakdown[key] ?: 0
      val fraction = (count.toFloat() / totalCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodySmall,
            color = SecondaryGray
          )
          Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = if (count > 0) TextPrimary else SecondaryGray
          )
        }
        LinearProgressIndicator(
          progress = { fraction },
          color = palette.accent,
          trackColor = palette.surfaceElevated,
          modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
        )
      }
    }
  }
}

@Composable
private fun RecentHistoryRow(
  item: EpisodeWithAnime,
  onClick: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    VideoThumbnail(
      uri = item.episode.fileUri,
      contentDescription = stringResource(R.string.cd_anime_thumbnail, item.anime.title),
      modifier = Modifier
        .size(width = 80.dp, height = 48.dp)
        .clip(AnimePlayRoleShapes.Poster),
      targetWidthPx = 240,
      targetHeightPx = 150
    )
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = item.anime.title,
        style = MaterialTheme.typography.titleSmall,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = "${stringResource(R.string.detail_episode_label, item.episode.number)} • ${
          TimeFormatters.formatDuration(item.episode.lastPositionMs)
        }",
        style = MaterialTheme.typography.bodySmall,
        color = SecondaryGray
      )
    }
    Icon(
      imageVector = Icons.Rounded.PlayArrow,
      contentDescription = stringResource(R.string.player_play),
      tint = palette.accent
    )
  }
}
