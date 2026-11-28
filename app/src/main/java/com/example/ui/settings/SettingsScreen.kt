package com.example.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.LocalReduceAnimations
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.formatHexColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  onBack: () -> Unit,
  onOpenGuide: () -> Unit = {},
  viewModel: SettingsViewModel = hiltViewModel()
) {
  val palette = LocalAnimePlayPalette.current

  Scaffold(
    containerColor = palette.background,
    contentWindowInsets = WindowInsets.statusBars,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = palette.background,
          titleContentColor = TextPrimary
        ),
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("settings_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back)
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.titleLarge
          )
        }
      )
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
      SettingsContent(onOpenGuide = onOpenGuide, viewModel = viewModel)
    }
  }
}

@Composable
fun SettingsContent(
  onOpenGuide: () -> Unit,
  viewModel: SettingsViewModel = hiltViewModel()
) {
  val context = LocalContext.current
  val palette = LocalAnimePlayPalette.current
  val reduceAnimations = LocalReduceAnimations.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  var selectedCategory by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var showClearCacheConfirm by remember { mutableStateOf(false) }
  var showResetStatsConfirm by remember { mutableStateOf(false) }

  val searchCatalog = remember { buildSettingsSearchCatalog() }

  BackHandler(enabled = selectedCategory != null) {
    selectedCategory = null
  }

  LaunchedEffect(Unit) {
    viewModel.refreshStorageVolumes()
    viewModel.refreshThumbnailCacheSize()
  }

  LaunchedEffect(state.statusMessage) {
    state.statusMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeMessage()
    }
  }

  val folderPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree()
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      }
      viewModel.addFolderFromTreeUri(uri.toString())
    }
  }

  val volumeTreeIntentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val uri = result.data?.data
      if (uri != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
          )
        }
        viewModel.addFolderFromTreeUri(uri.toString())
      }
    }
  }

  val exportSuccessMsg = stringResource(R.string.settings_export_success)
  val malXmlLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/xml")
  ) { uri ->
    if (uri != null) {
      viewModel.exportMalXml(uri, exportSuccessMsg)
    }
  }

  val cacheClearedMsg = stringResource(R.string.settings_cache_cleared)
  val statsResetMsg = stringResource(R.string.settings_stats_reset_done)

  val openBrowserAuth: (String) -> Unit = { clientId ->
    viewModel.startMalLogin(clientId) { authorizeUrl ->
      runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authorizeUrl)))
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      if (state.isScanning) {
        LinearProgressIndicator(
          color = palette.accent,
          trackColor = palette.surface,
          modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
        )
      }

      AnimatedContent(
        targetState = selectedCategory,
        label = "settings_category_transition",
        transitionSpec = {
          if (reduceAnimations) {
            EnterTransition.None togetherWith ExitTransition.None
          } else if (targetState != null && initialState == null) {
            (slideInHorizontally(animationSpec = tween(250)) { it / 3 } +
              fadeIn(animationSpec = tween(250))) togetherWith
              (slideOutHorizontally(animationSpec = tween(250)) { -it / 4 } +
                fadeOut(animationSpec = tween(200)))
          } else {
            (slideInHorizontally(animationSpec = tween(250)) { -it / 3 } +
              fadeIn(animationSpec = tween(250))) togetherWith
              (slideOutHorizontally(animationSpec = tween(250)) { it / 4 } +
                fadeOut(animationSpec = tween(200)))
          }
        },
        modifier = Modifier.fillMaxSize()
      ) { currentCategory ->
        if (currentCategory == null) {
          val queryTrimmed = searchQuery.trim().lowercase()
          val categoryTitles = SettingsCategory.entries.associateWith {
            stringResource(it.titleRes)
          }
          val filteredResults = remember(queryTrimmed, searchCatalog, categoryTitles) {
            if (queryTrimmed.isEmpty()) {
              emptyList()
            } else {
              searchCatalog.filter { entry ->
                val catLabel = categoryTitles[entry.category].orEmpty()
                entry.title.lowercase().contains(queryTrimmed) ||
                  entry.keywords.lowercase().contains(queryTrimmed) ||
                  catLabel.lowercase().contains(queryTrimmed)
              }
            }
          }

          LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
              .fillMaxSize()
              .testTag("settings_home_list")
          ) {
            item {
              OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                  Text(
                    text = stringResource(R.string.settings_search_hint),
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
                  if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_clear_search),
                        tint = SecondaryGray
                      )
                    }
                  }
                },
                singleLine = true,
                shape = AnimePlayRoleShapes.Input,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(bottom = 8.dp)
                  .testTag("settings_search_input")
              )
            }

            if (queryTrimmed.isNotEmpty()) {
              if (filteredResults.isEmpty()) {
                item {
                  Text(
                    text = stringResource(R.string.settings_search_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryGray,
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                  )
                }
              } else {
                items(filteredResults, key = { it.id }) { match ->
                  val catTitle = categoryTitles[match.category].orEmpty()
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        selectedCategory = match.category
                        searchQuery = ""
                      }
                      .padding(horizontal = 8.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                  ) {
                    Icon(
                      imageVector = match.category.icon,
                      contentDescription = null,
                      tint = palette.accent
                    )
                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                      Text(
                        text = match.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Text(
                        text = catTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryGray
                      )
                    }
                  }
                  HorizontalDivider(color = palette.divider)
                }
              }
            } else {
              items(SettingsCategory.entries, key = { it.name }) { category ->
                val summary = buildCategorySummary(category, state)
                SettingsCategoryRow(
                  icon = category.icon,
                  title = stringResource(category.titleRes),
                  summary = summary,
                  onClick = { selectedCategory = category },
                  modifier = Modifier.testTag("settings_cat_${category.name.lowercase()}")
                )
                if (category == SettingsCategory.TAMPILAN ||
                  category == SettingsCategory.SUBTITLE ||
                  category == SettingsCategory.PENYIMPANAN
                ) {
                  HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 4.dp)
                  )
                }
              }
            }
          }
        } else {
          Column(modifier = Modifier.fillMaxSize()) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              IconButton(
                onClick = { selectedCategory = null },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("settings_category_back_button")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = stringResource(R.string.action_back),
                  tint = TextPrimary
                )
              }
              Text(
                text = stringResource(currentCategory.titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            HorizontalDivider(color = palette.divider)

            LazyColumn(
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier
                .fillMaxSize()
                .testTag("settings_category_list")
            ) {
              item {
                when (currentCategory) {
                  SettingsCategory.PERPUSTAKAAN -> LibrarySettingsSection(
                    state = state,
                    viewModel = viewModel,
                    onPickFolder = { folderPickerLauncher.launch(null) },
                    onPickVolume = { volume ->
                      val intent = volume.openDocumentTreeIntent
                      if (intent != null) {
                        volumeTreeIntentLauncher.launch(intent)
                      } else {
                        folderPickerLauncher.launch(null)
                      }
                    }
                  )
                  SettingsCategory.TAMPILAN -> AppearanceSettingsSection(
                    settings = state.settings,
                    viewModel = viewModel
                  )
                  SettingsCategory.PEMUTAR -> PlayerSettingsSection(
                    settings = state.settings,
                    viewModel = viewModel
                  )
                  SettingsCategory.VIDEO -> VideoSettingsSection(
                    settings = state.settings,
                    viewModel = viewModel
                  )
                  SettingsCategory.AUDIO -> AudioSettingsSection(
                    settings = state.settings,
                    viewModel = viewModel
                  )
                  SettingsCategory.SUBTITLE -> SubtitleSettingsSection(
                    settings = state.settings,
                    viewModel = viewModel
                  )
                  SettingsCategory.LANJUTAN -> AdvancedSettingsSection(
                    settings = state.settings,
                    viewModel = viewModel
                  )
                  SettingsCategory.PENYIMPANAN -> StorageSettingsSection(
                    cacheBytes = state.thumbnailCacheBytes,
                    onExportMalXml = { malXmlLauncher.launch("animeplay_myanimelist.xml") },
                    onRequestClearCache = { showClearCacheConfirm = true },
                    onRequestResetStats = { showResetStatsConfirm = true }
                  )
                  SettingsCategory.AKUN -> AccountSettingsSection(
                    malSync = state.malSync,
                    onSaveClientId = viewModel::saveMalClientId,
                    onStartBrowserLogin = openBrowserAuth,
                    onSyncNow = viewModel::syncMalNow,
                    onLogout = viewModel::logoutMal,
                    onExportMalXml = { malXmlLauncher.launch("animeplay_myanimelist.xml") }
                  )
                  SettingsCategory.TENTANG -> AboutSettingsSection(
                    appVersionName = state.appVersionName,
                    onOpenGuide = onOpenGuide
                  )
                }
              }
            }
          }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier.align(Alignment.BottomCenter)
    )
  }

  if (showClearCacheConfirm) {
    AlertDialog(
      onDismissRequest = { showClearCacheConfirm = false },
      shape = AnimePlayRoleShapes.Dialog,
      containerColor = palette.surface,
      title = {
        Text(
          text = stringResource(R.string.settings_clear_cache_confirm_title),
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Text(
          text = stringResource(R.string.settings_clear_cache_confirm_body),
          style = MaterialTheme.typography.bodyMedium,
          color = SecondaryGray
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.clearThumbnailCache(cacheClearedMsg)
            showClearCacheConfirm = false
          },
          shape = AnimePlayRoleShapes.Button,
          colors = ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = palette.onAccent
          )
        ) {
          Text(stringResource(R.string.action_delete))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showClearCacheConfirm = false },
          shape = AnimePlayRoleShapes.Button
        ) {
          Text(stringResource(R.string.action_cancel), color = SecondaryGray)
        }
      }
    )
  }

  if (showResetStatsConfirm) {
    AlertDialog(
      onDismissRequest = { showResetStatsConfirm = false },
      shape = AnimePlayRoleShapes.Dialog,
      containerColor = palette.surface,
      title = {
        Text(
          text = stringResource(R.string.settings_reset_stats_confirm_title),
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Text(
          text = stringResource(R.string.settings_reset_stats_confirm_body),
          style = MaterialTheme.typography.bodyMedium,
          color = SecondaryGray
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.resetWatchStatistics(statsResetMsg)
            showResetStatsConfirm = false
          },
          shape = AnimePlayRoleShapes.Button,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
          )
        ) {
          Text(stringResource(R.string.action_delete))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showResetStatsConfirm = false },
          shape = AnimePlayRoleShapes.Button
        ) {
          Text(stringResource(R.string.action_cancel), color = SecondaryGray)
        }
      }
    )
  }
}

@Composable
private fun buildCategorySummary(
  category: SettingsCategory,
  state: SettingsUiState
): String {
  val settings = state.settings
  return when (category) {
    SettingsCategory.PERPUSTAKAAN -> {
      if (state.folders.isEmpty()) {
        stringResource(R.string.settings_summary_no_folders)
      } else {
        stringResource(R.string.settings_summary_folders_count, state.folders.size)
      }
    }
    SettingsCategory.TAMPILAN -> {
      val themeLabel = if (settings.themeMode == "amoled") {
        stringResource(R.string.settings_theme_amoled)
      } else {
        stringResource(R.string.settings_theme_dark)
      }
      val hex = formatHexColor(settings.accentColorArgb)
      val cols = if (settings.posterGridColumns == 3) {
        stringResource(R.string.settings_grid_3)
      } else {
        stringResource(R.string.settings_grid_2)
      }
      "$themeLabel • $hex • $cols"
    }
    SettingsCategory.PEMUTAR -> {
      "${settings.defaultPlaybackSpeed}x • -${settings.rewindSeconds}/+${settings.forwardSeconds} dtk"
    }
    SettingsCategory.VIDEO -> {
      val decoderLabel = when (settings.hardwareAccelerationMode) {
        "hardware" -> stringResource(R.string.settings_hw_hardware)
        "software" -> stringResource(R.string.settings_hw_software)
        else -> stringResource(R.string.settings_hw_auto)
      }
      val perfLabel = when (settings.videoPerformanceMode) {
        "power_saver" -> stringResource(R.string.settings_perf_power_saver)
        "fast" -> stringResource(R.string.settings_perf_fast)
        else -> stringResource(R.string.settings_perf_balanced)
      }
      "$decoderLabel • $perfLabel"
    }
    SettingsCategory.AUDIO -> {
      val eqLabel = stringResource(com.example.util.EqualizerPresets.findByKey(settings.audioEqualizerPreset).labelRes)
      "$eqLabel • ${settings.audioBoostPercent}%"
    }
    SettingsCategory.SUBTITLE -> {
      val sizeLabel = when (settings.subtitleFontSizeSp) {
        14 -> stringResource(R.string.settings_subtitle_size_small)
        22 -> stringResource(R.string.settings_subtitle_size_large)
        26 -> stringResource(R.string.settings_subtitle_size_xlarge)
        else -> stringResource(R.string.settings_subtitle_size_normal)
      }
      val colorLabel = when (settings.subtitleColorPreset) {
        "yellow" -> stringResource(R.string.settings_sub_color_yellow)
        "orange" -> stringResource(R.string.settings_sub_color_orange)
        "cyan" -> stringResource(R.string.settings_sub_color_cyan)
        else -> stringResource(R.string.settings_sub_color_white)
      }
      "$sizeLabel • $colorLabel"
    }
    SettingsCategory.LANJUTAN -> {
      when (settings.bufferProfile) {
        "low_ram" -> stringResource(R.string.settings_buffer_low_ram)
        "high" -> stringResource(R.string.settings_buffer_high)
        else -> stringResource(R.string.settings_buffer_balanced)
      }
    }
    SettingsCategory.PENYIMPANAN -> {
      stringResource(R.string.settings_storage_cache_size, formatStorageBytes(state.thumbnailCacheBytes))
    }
    SettingsCategory.AKUN -> {
      if (state.malSync.isLoggedIn) {
        stringResource(
          R.string.settings_mal_logged_in_as,
          state.malSync.username.ifBlank { "MyAnimeList" }
        )
      } else {
        stringResource(R.string.settings_mal_login_browser)
      }
    }
    SettingsCategory.TENTANG -> {
      "v${state.appVersionName} • ${stringResource(R.string.settings_about_engine_value)}"
    }
  }
}
