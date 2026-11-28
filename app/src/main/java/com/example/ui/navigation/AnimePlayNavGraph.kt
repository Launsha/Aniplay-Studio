package com.example.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.detail.DetailScreen
import com.example.ui.guide.UserGuideScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.home.MainShellScreen
import com.example.ui.player.PlayerScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.LocalReduceAnimations
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class DetailRoute(val animeId: Long)

@Serializable
data class PlayerRoute(val episodeId: Long, val startPositionMs: Long = -1L)

@Serializable
data object SettingsRoute

@Serializable
data object GuideRoute

@Composable
fun AnimePlayNavGraph() {
  val navController = rememberNavController()
  val sharedHomeViewModel: HomeViewModel = hiltViewModel()
  val reduceAnimations = LocalReduceAnimations.current

  val transitionDuration = 300
  val slideEnter: EnterTransition = if (reduceAnimations) {
    EnterTransition.None
  } else {
    slideInHorizontally(
      initialOffsetX = { fullWidth -> fullWidth / 4 },
      animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing)
    ) + fadeIn(animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing))
  }
  val slideExit: ExitTransition = if (reduceAnimations) {
    ExitTransition.None
  } else {
    slideOutHorizontally(
      targetOffsetX = { fullWidth -> -fullWidth / 6 },
      animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing)
    ) + fadeOut(animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing))
  }
  val slidePopEnter: EnterTransition = if (reduceAnimations) {
    EnterTransition.None
  } else {
    slideInHorizontally(
      initialOffsetX = { fullWidth -> -fullWidth / 6 },
      animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing)
    ) + fadeIn(animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing))
  }
  val slidePopExit: ExitTransition = if (reduceAnimations) {
    ExitTransition.None
  } else {
    slideOutHorizontally(
      targetOffsetX = { fullWidth -> fullWidth / 4 },
      animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing)
    ) + fadeOut(animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing))
  }
  val playerFadeExit: ExitTransition = if (reduceAnimations) {
    ExitTransition.None
  } else {
    fadeOut(animationSpec = tween(durationMillis = transitionDuration, easing = FastOutSlowInEasing))
  }

  NavHost(
    navController = navController,
    startDestination = HomeRoute,
    enterTransition = { slideEnter },
    exitTransition = { slideExit },
    popEnterTransition = { slidePopEnter },
    popExitTransition = { slidePopExit }
  ) {
    composable<HomeRoute> {
      MainShellScreen(
        onAnimeClick = { animeId ->
          navController.navigate(DetailRoute(animeId))
        },
        onEpisodeClick = { episodeId ->
          navController.navigate(PlayerRoute(episodeId))
        },
        onOpenGuide = {
          navController.navigate(GuideRoute)
        },
        viewModel = sharedHomeViewModel
      )
    }

    composable<DetailRoute> {
      DetailScreen(
        onBack = { navController.popBackStack() },
        onEpisodeClick = { episodeId, startPos ->
          navController.navigate(PlayerRoute(episodeId, startPos))
        }
      )
    }

    composable<PlayerRoute>(
      exitTransition = { playerFadeExit },
      popExitTransition = { playerFadeExit }
    ) {
      PlayerScreen(
        onBack = { navController.popBackStack() }
      )
    }

    composable<SettingsRoute> {
      SettingsScreen(
        onBack = { navController.popBackStack() },
        onOpenGuide = { navController.navigate(GuideRoute) }
      )
    }

    composable<GuideRoute> {
      UserGuideScreen(
        onBack = { navController.popBackStack() },
        onReplayWelcome = {
          sharedHomeViewModel.replayOnboarding()
          navController.popBackStack(HomeRoute, inclusive = false)
        }
      )
    }
  }
}
