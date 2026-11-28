package com.example.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.guide.WelcomeOnboardingScreen
import com.example.ui.settings.SettingsContent
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary

enum class MainTab(
  val titleRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String
) {
  BERANDA(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_beranda"),
  PUSTAKA(R.string.nav_library, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_pustaka"),
  STATISTIK(R.string.nav_stats, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_statistik"),
  PENGATURAN(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_pengaturan")
}

@Composable
fun MainShellScreen(
  onAnimeClick: (Long) -> Unit,
  onEpisodeClick: (Long) -> Unit,
  onOpenGuide: () -> Unit,
  viewModel: HomeViewModel = hiltViewModel()
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val palette = LocalAnimePlayPalette.current
  val snackbarHostState = remember { SnackbarHostState() }
  var currentTab by rememberSaveable { mutableStateOf(MainTab.BERANDA) }

  LaunchedEffect(state.settingsLoaded, state.hasCompletedOnboarding) {
    if (state.settingsLoaded && state.hasCompletedOnboarding) {
      viewModel.scanIfNeeded()
    }
  }

  LaunchedEffect(state.scanNotification) {
    val notification = state.scanNotification ?: return@LaunchedEffect
    val message = when (notification) {
      is ScanNotification.NewEpisodes ->
        context.getString(R.string.library_scan_new_episodes, notification.count)
      ScanNotification.UpToDate ->
        context.getString(R.string.library_scan_up_to_date)
      ScanNotification.Updated ->
        context.getString(R.string.library_scan_updated)
    }
    snackbarHostState.showSnackbar(message)
    viewModel.consumeScanNotification()
  }

  if (state.settingsLoaded && !state.hasCompletedOnboarding) {
    WelcomeOnboardingScreen(
      onAddFolderUri = { uriString ->
        viewModel.addFolderFromTreeUri(uriString)
      },
      onComplete = {
        viewModel.completeOnboarding()
      }
    )
    return
  }

  BackHandler(enabled = currentTab != MainTab.BERANDA) {
    currentTab = MainTab.BERANDA
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = palette.background,
      contentWindowInsets = WindowInsets(0),
      snackbarHost = {
        SnackbarHost(hostState = snackbarHostState)
      },
      bottomBar = {
        if (!useNavigationRail) {
          NavigationBar(
            containerColor = palette.surface,
            contentColor = TextPrimary,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
          ) {
            MainTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.titleRes)
                  )
                },
                label = {
                  Text(
                    text = stringResource(tab.titleRes),
                    style = MaterialTheme.typography.labelSmall
                  )
                },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = palette.onAccent,
                  selectedTextColor = palette.accent,
                  indicatorColor = palette.accent,
                  unselectedIconColor = SecondaryGray,
                  unselectedTextColor = SecondaryGray
                ),
                modifier = Modifier.testTag(tab.testTag)
              )
            }
          }
        }
      }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = palette.surface,
            modifier = Modifier
              .fillMaxHeight()
              .windowInsetsPadding(WindowInsets.statusBars)
              .windowInsetsPadding(WindowInsets.navigationBars)
          ) {
            MainTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.titleRes)
                  )
                },
                label = {
                  Text(
                    text = stringResource(tab.titleRes),
                    style = MaterialTheme.typography.labelSmall
                  )
                },
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = palette.onAccent,
                  selectedTextColor = palette.accent,
                  indicatorColor = palette.accent,
                  unselectedIconColor = SecondaryGray,
                  unselectedTextColor = SecondaryGray
                ),
                modifier = Modifier.testTag(tab.testTag)
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          if (state.scanError != null) {
            Text(
              text = stringResource(R.string.home_scan_error, state.scanError ?: ""),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                .padding(horizontal = 16.dp, vertical = 12.dp)
            )
          }

          when (currentTab) {
            MainTab.BERANDA -> BerandaTab(
              state = state,
              onAnimeClick = onAnimeClick,
              onEpisodeClick = onEpisodeClick,
              onPlayAnimeFromStart = { animeId ->
                viewModel.playAnimeFromStart(
                  animeId = animeId,
                  onOpenEpisode = onEpisodeClick,
                  onFallbackDetail = onAnimeClick
                )
              },
              onOpenLibraryTab = { currentTab = MainTab.PUSTAKA },
              onOpenSettingsTab = { currentTab = MainTab.PENGATURAN },
              onRefresh = { viewModel.refreshLibrary(isManual = true) }
            )

            MainTab.PUSTAKA -> PustakaTab(
              state = state,
              onAnimeClick = onAnimeClick,
              onToggleFavorite = viewModel::toggleAnimeFavorite,
              onToggleSearchExpanded = viewModel::toggleSearchExpanded,
              onSearchQueryChange = viewModel::onSearchQueryChange,
              onSelectGenre = viewModel::onSelectGenre,
              onSelectProgressFilter = viewModel::onSelectProgressFilter,
              onSelectPlaylist = viewModel::onSelectPlaylist,
              onCreatePlaylist = viewModel::createPlaylist,
              onDeletePlaylist = viewModel::deletePlaylist,
              onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
              onSetSortOption = viewModel::setSortOption,
              onToggleViewMode = viewModel::toggleViewMode,
              onClearAllFilters = viewModel::clearAllFilters,
              onRefresh = { viewModel.refreshLibrary(isManual = true) },
              onOpenSettings = { currentTab = MainTab.PENGATURAN }
            )

            MainTab.STATISTIK -> StatistikTab(
              state = state,
              onEpisodeClick = onEpisodeClick
            )

            MainTab.PENGATURAN -> Column(modifier = Modifier.fillMaxSize()) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .windowInsetsPadding(WindowInsets.statusBars)
                  .padding(horizontal = 16.dp, vertical = 14.dp)
              ) {
                Text(
                  text = stringResource(R.string.settings_title),
                  style = MaterialTheme.typography.headlineMedium,
                  color = TextPrimary
                )
              }
              SettingsContent(
                onOpenGuide = onOpenGuide
              )
            }
          }
        }
      }
    }
  }

  state.pendingCelebration?.let { milestone ->
    MilestoneCelebrationDialog(
      milestone = milestone,
      onDismiss = { viewModel.dismissCelebration(milestone.id) }
    )
  }
}

@Composable
private fun MilestoneCelebrationDialog(
  milestone: MilestoneInfo,
  onDismiss: () -> Unit
) {
  val palette = LocalAnimePlayPalette.current
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = palette.surface,
    shape = AnimePlayRoleShapes.Dialog,
    title = {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_achievement_celebration),
          contentDescription = stringResource(R.string.cd_celebration_illustration),
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(AnimePlayRoleShapes.Poster)
        )
        Text(
          text = stringResource(R.string.celebration_title),
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
          textAlign = TextAlign.Center
        )
      }
    },
    text = {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = stringResource(milestone.titleRes),
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          textAlign = TextAlign.Center
        )
        Text(
          text = stringResource(milestone.descRes),
          style = MaterialTheme.typography.bodyMedium,
          color = SecondaryGray,
          textAlign = TextAlign.Center
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        shape = AnimePlayRoleShapes.Button,
        colors = ButtonDefaults.buttonColors(
          containerColor = palette.accent,
          contentColor = palette.onAccent
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
      ) {
        Text(stringResource(R.string.celebration_dismiss))
      }
    }
  )
}
