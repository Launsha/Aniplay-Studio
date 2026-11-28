package com.example.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.AnimeWithStats
import com.example.ui.components.AnimePosterImage
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary
import com.example.util.scaleOnPress

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PustakaTab(
  state: HomeUiState,
  onAnimeClick: (Long) -> Unit,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onToggleSearchExpanded: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSelectGenre: (String?) -> Unit,
  onSelectProgressFilter: (LibraryProgressFilter) -> Unit,
  onSelectPlaylist: (Long?) -> Unit,
  onCreatePlaylist: (String) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onToggleFavoritesOnly: () -> Unit,
  onSetSortOption: (LibrarySortOption) -> Unit,
  onToggleViewMode: () -> Unit,
  onClearAllFilters: () -> Unit,
  onRefresh: () -> Unit,
  onOpenSettings: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  var showSortMenu by remember { mutableStateOf(false) }
  var showOverflowMenu by remember { mutableStateOf(false) }
  var showGenreSheet by remember { mutableStateOf(false) }
  var showPlaylistSheet by remember { mutableStateOf(false) }
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }

  BackHandler(enabled = state.isSearchExpanded) {
    onToggleSearchExpanded()
  }

  val isFiltering = state.searchQuery.isNotBlank() ||
    state.selectedGenre != null ||
    state.selectedYear != null ||
    state.selectedMalStatus != null ||
    state.selectedProgressFilter != LibraryProgressFilter.ALL ||
    state.selectedPlaylistId != null ||
    state.favoritesOnly

  val isAllSelected = state.selectedProgressFilter == LibraryProgressFilter.ALL &&
    !state.favoritesOnly &&
    state.selectedGenre == null &&
    state.selectedYear == null &&
    state.selectedMalStatus == null &&
    state.selectedPlaylistId == null

  val columnCount = state.posterGridColumns.coerceIn(2, 3)
  val columns = if (state.isListViewMode) {
    GridCells.Fixed(1)
  } else {
    GridCells.Fixed(columnCount)
  }

  val chipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = palette.accentSoft,
    selectedLabelColor = palette.accent,
    selectedLeadingIconColor = palette.accent,
    selectedTrailingIconColor = palette.accent,
    containerColor = palette.surface,
    labelColor = SecondaryGray,
    iconColor = SecondaryGray
  )
  val chipBorder = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = false,
    borderColor = Color.Transparent,
    selectedBorderColor = Color.Transparent
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.background)
      .testTag("pustaka_tab")
  ) {
    // Dedicated Pustaka top bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      if (state.isSearchExpanded) {
        TextField(
          value = state.searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = {
            Text(
              text = stringResource(R.string.home_search_hint),
              style = MaterialTheme.typography.bodyMedium,
              color = SecondaryGray
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = SecondaryGray
            )
          },
          trailingIcon = {
            IconButton(
              onClick = onToggleSearchExpanded,
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_clear_search),
                tint = TextPrimary
              )
            }
          },
          singleLine = true,
          colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = palette.accent
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("search_input")
        )
      } else {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = stringResource(R.string.library_page_title),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          if (state.isScanning) {
            Row(
              modifier = Modifier
                .clip(AnimePlayRoleShapes.Chip)
                .background(palette.accentSoft)
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("pustaka_scanning_chip"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              CircularProgressIndicator(
                color = palette.accent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(12.dp)
              )
              Text(
                text = stringResource(R.string.library_scanning_chip),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent
              )
            }
          }
        }

        IconButton(
          onClick = onToggleSearchExpanded,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("pustaka_search_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.action_search),
            tint = TextPrimary
          )
        }
      }

      Box {
        IconButton(
          onClick = { showSortMenu = true },
          modifier = Modifier.minimumInteractiveComponentSize()
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Sort,
            contentDescription = stringResource(R.string.library_sort_recent),
            tint = TextPrimary
          )
        }
        DropdownMenu(
          expanded = showSortMenu,
          onDismissRequest = { showSortMenu = false },
          containerColor = palette.surface
        ) {
          val options = listOf(
            LibrarySortOption.RECENT to R.string.library_sort_recent,
            LibrarySortOption.TITLE to R.string.library_sort_title,
            LibrarySortOption.MAL_SCORE to R.string.library_sort_score,
            LibrarySortOption.YEAR to R.string.library_sort_year
          )
          options.forEach { (option, labelRes) ->
            DropdownMenuItem(
              text = {
                Text(
                  text = stringResource(labelRes),
                  color = if (state.sortOption == option) palette.accent else TextPrimary
                )
              },
              onClick = {
                onSetSortOption(option)
                showSortMenu = false
              }
            )
          }
        }
      }

      IconButton(
        onClick = onToggleViewMode,
        modifier = Modifier.minimumInteractiveComponentSize()
      ) {
        Icon(
          imageVector = if (state.isListViewMode) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
          contentDescription = stringResource(R.string.library_toggle_view),
          tint = TextPrimary
        )
      }

      Box {
        IconButton(
          onClick = { showOverflowMenu = true },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("pustaka_overflow_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = stringResource(R.string.library_menu_more),
            tint = TextPrimary
          )
        }
        DropdownMenu(
          expanded = showOverflowMenu,
          onDismissRequest = { showOverflowMenu = false },
          containerColor = palette.surface
        ) {
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(R.string.playlist_create_button),
                color = TextPrimary
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = palette.accent
              )
            },
            onClick = {
              showOverflowMenu = false
              showCreatePlaylistDialog = true
            }
          )
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(R.string.library_playlist_sheet_title),
                color = TextPrimary
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                contentDescription = null,
                tint = TextPrimary
              )
            },
            onClick = {
              showOverflowMenu = false
              showPlaylistSheet = true
            }
          )
        }
      }
    }

    // ONE scrollable filter chip row
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      item {
        FilterChip(
          selected = isAllSelected,
          onClick = onClearAllFilters,
          shape = AnimePlayRoleShapes.Chip,
          border = chipBorder,
          label = {
            Text(
              text = stringResource(R.string.library_chip_all),
              style = MaterialTheme.typography.labelSmall
            )
          },
          colors = chipColors
        )
      }
      item {
        FilterChip(
          selected = state.favoritesOnly,
          onClick = onToggleFavoritesOnly,
          shape = AnimePlayRoleShapes.Chip,
          border = chipBorder,
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Star,
              contentDescription = null,
              modifier = Modifier.size(14.dp)
            )
          },
          label = {
            Text(
              text = stringResource(R.string.library_chip_favorites),
              style = MaterialTheme.typography.labelSmall
            )
          },
          colors = chipColors
        )
      }
      item {
        FilterChip(
          selected = state.selectedProgressFilter == LibraryProgressFilter.WATCHING,
          onClick = { onSelectProgressFilter(LibraryProgressFilter.WATCHING) },
          shape = AnimePlayRoleShapes.Chip,
          border = chipBorder,
          label = {
            Text(
              text = stringResource(R.string.library_chip_watching),
              style = MaterialTheme.typography.labelSmall
            )
          },
          colors = chipColors
        )
      }
      item {
        FilterChip(
          selected = state.selectedProgressFilter == LibraryProgressFilter.COMPLETED,
          onClick = { onSelectProgressFilter(LibraryProgressFilter.COMPLETED) },
          shape = AnimePlayRoleShapes.Chip,
          border = chipBorder,
          label = {
            Text(
              text = stringResource(R.string.library_chip_completed),
              style = MaterialTheme.typography.labelSmall
            )
          },
          colors = chipColors
        )
      }
      if (state.availableGenres.isNotEmpty()) {
        item {
          val genreSelected = state.selectedGenre != null
          FilterChip(
            selected = genreSelected,
            onClick = { showGenreSheet = true },
            shape = AnimePlayRoleShapes.Chip,
            border = chipBorder,
            label = {
              Text(
                text = if (state.selectedGenre != null) {
                  stringResource(R.string.library_chip_genre_selected, state.selectedGenre)
                } else {
                  stringResource(R.string.library_chip_genre)
                },
                style = MaterialTheme.typography.labelSmall
              )
            },
            colors = chipColors
          )
        }
      }
      state.selectedPlaylistId?.let { activePlaylistId ->
        val activePlaylist = state.playlists.firstOrNull { it.id == activePlaylistId }
        if (activePlaylist != null) {
          item {
            FilterChip(
              selected = true,
              onClick = { onSelectPlaylist(null) },
              shape = AnimePlayRoleShapes.Chip,
              border = chipBorder,
              trailingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.action_clear_filters),
                  modifier = Modifier.size(14.dp)
                )
              },
              label = {
                Text(
                  text = activePlaylist.name,
                  style = MaterialTheme.typography.labelSmall
                )
              },
              colors = chipColors
            )
          }
        }
      }
    }

    PullToRefreshBox(
      isRefreshing = state.isScanning,
      onRefresh = onRefresh,
      modifier = Modifier.fillMaxSize()
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val spacingDp = 12.dp * (columnCount - 1)
        val cellWidthDp = ((maxWidth - 32.dp - spacingDp) / columnCount).coerceAtLeast(96.dp)
        val targetWidthPx = with(density) { cellWidthDp.roundToPx().coerceIn(180, 480) }
        val targetHeightPx = (targetWidthPx * 1.5f).toInt()

        LazyVerticalGrid(
          columns = columns,
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp),
          modifier = Modifier
            .fillMaxSize()
            .testTag("anime_grid")
        ) {
          if (state.animeList.isEmpty() && state.hasScannedOnce && !state.isScanning) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              EmptyLibraryState(
                isFiltered = isFiltering,
                foldersLabel = state.configuredFoldersLabel,
                onRefresh = onRefresh,
                onOpenSettings = onOpenSettings,
                onClearSearch = onClearAllFilters
              )
            }
          } else {
            items(state.animeList, key = { it.anime.id }) { animeItem ->
              if (state.isListViewMode) {
                AnimeListRowCard(
                  item = animeItem,
                  onClick = { onAnimeClick(animeItem.anime.id) },
                  onToggleFavorite = { onToggleFavorite(animeItem.anime.id, animeItem.anime.isFavorite) }
                )
              } else {
                AnimeGridCard(
                  item = animeItem,
                  targetWidthPx = targetWidthPx,
                  targetHeightPx = targetHeightPx,
                  onClick = { onAnimeClick(animeItem.anime.id) }
                )
              }
            }
          }
        }
      }
    }
  }

  if (showGenreSheet) {
    ModalBottomSheet(
      onDismissRequest = { showGenreSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      shape = AnimePlayRoleShapes.BottomSheet,
      containerColor = palette.surface
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Text(
          text = stringResource(R.string.library_genre_sheet_title),
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
          modifier = Modifier.padding(bottom = 8.dp)
        )
        LazyColumn(
          modifier = Modifier.fillMaxWidth(),
          contentPadding = PaddingValues(bottom = 24.dp)
        ) {
          item {
            SheetSelectionRow(
              label = stringResource(R.string.library_chip_all),
              selected = state.selectedGenre == null,
              onClick = {
                onSelectGenre(state.selectedGenre)
                showGenreSheet = false
              }
            )
            HorizontalDivider(color = palette.divider)
          }
          items(state.availableGenres) { genre ->
            SheetSelectionRow(
              label = genre,
              selected = state.selectedGenre == genre,
              onClick = {
                onSelectGenre(genre)
                showGenreSheet = false
              }
            )
          }
        }
      }
    }
  }

  if (showPlaylistSheet) {
    ModalBottomSheet(
      onDismissRequest = { showPlaylistSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      shape = AnimePlayRoleShapes.BottomSheet,
      containerColor = palette.surface
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = stringResource(R.string.library_playlist_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
          )
          TextButton(
            onClick = {
              showPlaylistSheet = false
              showCreatePlaylistDialog = true
            }
          ) {
            Text(
              text = stringResource(R.string.playlist_create_button),
              color = palette.accent
            )
          }
        }

        if (state.playlists.isEmpty()) {
          Text(
            text = stringResource(R.string.playlist_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryGray,
            modifier = Modifier.padding(vertical = 16.dp)
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp)
          ) {
            item {
              SheetSelectionRow(
                label = stringResource(R.string.library_chip_all),
                selected = state.selectedPlaylistId == null,
                onClick = {
                  onSelectPlaylist(state.selectedPlaylistId)
                  showPlaylistSheet = false
                }
              )
              HorizontalDivider(color = palette.divider)
            }
            items(state.playlists, key = { it.id }) { playlist ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    onSelectPlaylist(playlist.id)
                    showPlaylistSheet = false
                  }
                  .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Text(
                  text = "${playlist.name} (${playlist.animeCount})",
                  style = MaterialTheme.typography.bodyLarge,
                  color = if (state.selectedPlaylistId == playlist.id) palette.accent else TextPrimary,
                  modifier = Modifier.weight(1f)
                )
                IconButton(
                  onClick = { onDeletePlaylist(playlist.id) },
                  modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = SecondaryGray
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreatePlaylistDialog) {
    CreatePlaylistDialog(
      onCreate = { name ->
        onCreatePlaylist(name)
        showCreatePlaylistDialog = false
      },
      onDismiss = { showCreatePlaylistDialog = false }
    )
  }
}

@Composable
private fun SheetSelectionRow(
  label: String,
  selected: Boolean,
  onClick: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(vertical = 14.dp, horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = if (selected) palette.accent else TextPrimary
    )
    if (selected) {
      Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = null,
        tint = palette.accent,
        modifier = Modifier.size(18.dp)
      )
    }
  }
}

@Composable
private fun CreatePlaylistDialog(
  onCreate: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = palette.surface,
    shape = AnimePlayRoleShapes.Dialog,
    title = {
      Text(
        text = stringResource(R.string.playlist_create_title),
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary
      )
    },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
        singleLine = true,
        shape = AnimePlayRoleShapes.Input,
        modifier = Modifier.fillMaxWidth()
      )
    },
    confirmButton = {
      Button(
        onClick = {
          val clean = name.trim()
          if (clean.isNotBlank()) onCreate(clean)
        },
        enabled = name.isNotBlank(),
        shape = AnimePlayRoleShapes.Button,
        colors = ButtonDefaults.buttonColors(
          containerColor = palette.accent,
          contentColor = palette.onAccent
        )
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = SecondaryGray)
      }
    }
  )
}

@Composable
private fun AnimeGridCard(
  item: AnimeWithStats,
  targetWidthPx: Int,
  targetHeightPx: Int,
  onClick: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val interaction = remember { MutableInteractionSource() }
  val isCompleted = item.anime.episodeCount > 0 && item.watchedCount >= item.anime.episodeCount
  val isInProgress = item.watchedCount > 0 && !isCompleted
  val unwatchedCount = (item.anime.episodeCount - item.watchedCount).coerceAtLeast(0)
  val watchedFraction = if (item.anime.episodeCount > 0) {
    (item.watchedCount.toFloat() / item.anime.episodeCount.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .scaleOnPress(interaction)
      .clickable(interactionSource = interaction, indication = null, onClick = onClick)
      .testTag("anime_card_${item.anime.id}"),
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
        targetWidthPx = targetWidthPx,
        targetHeightPx = targetHeightPx
      )

      if (isCompleted) {
        Box(
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.72f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = stringResource(R.string.detail_watched_label),
            tint = palette.watched,
            modifier = Modifier.size(16.dp)
          )
        }
      } else if (unwatchedCount > 0) {
        Row(
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Box(
            modifier = Modifier
              .size(6.dp)
              .clip(CircleShape)
              .background(palette.accent)
          )
          Text(
            text = unwatchedCount.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
          )
        }
      }

      if (item.anime.isFavorite) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(6.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.72f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = stringResource(R.string.detail_favorite_remove),
            tint = palette.accent,
            modifier = Modifier.size(14.dp)
          )
        }
      }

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

@Composable
private fun AnimeListRowCard(
  item: AnimeWithStats,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  val interaction = remember { MutableInteractionSource() }
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .scaleOnPress(interaction)
      .clickable(interactionSource = interaction, indication = null, onClick = onClick)
      .padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    AnimePosterImage(
      posterUri = item.anime.posterDisplayUri,
      title = item.anime.title,
      contentDescription = stringResource(R.string.cd_anime_thumbnail, item.anime.title),
      modifier = Modifier
        .size(width = 64.dp, height = 96.dp)
        .clip(AnimePlayRoleShapes.Poster),
      targetWidthPx = 200,
      targetHeightPx = 300
    )
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Text(
        text = item.anime.title,
        style = MaterialTheme.typography.titleSmall,
        color = TextPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = stringResource(R.string.home_watched_progress, item.watchedCount, item.anime.episodeCount),
        style = MaterialTheme.typography.bodySmall,
        color = SecondaryGray,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
    IconButton(
      onClick = onToggleFavorite,
      modifier = Modifier.minimumInteractiveComponentSize()
    ) {
      Icon(
        imageVector = if (item.anime.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
        contentDescription = stringResource(
          if (item.anime.isFavorite) R.string.detail_favorite_remove else R.string.detail_favorite_add
        ),
        tint = if (item.anime.isFavorite) palette.accent else SecondaryGray
      )
    }
  }
}

@Composable
fun EmptyLibraryState(
  isFiltered: Boolean,
  foldersLabel: String,
  onRefresh: () -> Unit,
  onOpenSettings: () -> Unit,
  onClearSearch: () -> Unit
) {
  val buttonInteraction = remember { MutableInteractionSource() }
  val settingsInteraction = remember { MutableInteractionSource() }
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 24.dp, horizontal = 12.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier.widthIn(max = 380.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_cinema),
        contentDescription = stringResource(R.string.cd_empty_illustration),
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(136.dp)
          .clip(AnimePlayRoleShapes.Poster)
      )

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = when {
          isFiltered -> stringResource(R.string.home_search_empty_title)
          foldersLabel.isBlank() -> stringResource(R.string.home_empty_title_no_folders)
          else -> stringResource(R.string.home_empty_title)
        },
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = when {
          isFiltered -> stringResource(R.string.home_search_empty_subtitle)
          foldersLabel.isBlank() -> stringResource(R.string.home_empty_subtitle_no_folders)
          else -> stringResource(R.string.home_empty_subtitle, foldersLabel)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = SecondaryGray,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(20.dp))

      val palette = LocalAnimePlayPalette.current
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isFiltered) {
          OutlinedButton(
            onClick = onOpenSettings,
            interactionSource = settingsInteraction,
            shape = AnimePlayRoleShapes.Button,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
              .height(48.dp)
              .scaleOnPress(settingsInteraction)
          ) {
            Text(
              text = stringResource(R.string.home_open_settings),
              color = TextPrimary,
              style = MaterialTheme.typography.labelLarge
            )
          }
        }
        Button(
          onClick = if (isFiltered) onClearSearch else onRefresh,
          interactionSource = buttonInteraction,
          colors = ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = palette.onAccent
          ),
          shape = AnimePlayRoleShapes.Button,
          modifier = Modifier
            .height(48.dp)
            .scaleOnPress(buttonInteraction)
            .testTag("empty_state_action_button")
        ) {
          Text(
            text = stringResource(
              if (isFiltered) R.string.action_clear_search else R.string.action_refresh
            ),
            style = MaterialTheme.typography.labelLarge
          )
        }
      }
    }
  }
}
