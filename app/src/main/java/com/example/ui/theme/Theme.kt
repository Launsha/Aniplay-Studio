package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

object AnimePlayRoleShapes {
  val Poster = RoundedCornerShape(6.dp)
  val Button = CircleShape
  val BottomSheet = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
  val Dialog = RoundedCornerShape(16.dp)
  val Chip = CircleShape
  val Input = RoundedCornerShape(12.dp)
}

val LocalAnimePlayPalette = staticCompositionLocalOf {
  buildAnimePlayPalette(themeMode = "dark", accentColorArgb = DefaultAccentArgb)
}

val LocalReduceAnimations = staticCompositionLocalOf { false }

private val AnimePlayShapes = Shapes(
  small = RoundedCornerShape(6.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
)

@Composable
fun AnimePlayTheme(
  themeMode: String = "dark",
  accentColorArgb: Long = DefaultAccentArgb,
  textSizePreset: String = "normal",
  reduceAnimations: Boolean = false,
  content: @Composable () -> Unit
) {
  val palette = remember(themeMode, accentColorArgb) {
    buildAnimePlayPalette(themeMode = themeMode, accentColorArgb = accentColorArgb)
  }
  val typography = remember(textSizePreset) {
    scaleAnimePlayTypography(textSizePreset)
  }
  val colorScheme = remember(palette) {
    darkColorScheme(
      primary = palette.accent,
      onPrimary = palette.onAccent,
      primaryContainer = palette.surfaceElevated,
      onPrimaryContainer = palette.textPrimary,
      secondary = palette.textSecondary,
      onSecondary = palette.onAccent,
      background = palette.background,
      onBackground = palette.textPrimary,
      surface = palette.surface,
      onSurface = palette.textPrimary,
      surfaceVariant = palette.surfaceElevated,
      onSurfaceVariant = palette.textSecondary,
      outline = palette.border,
      error = palette.error,
      onError = palette.textPrimary
    )
  }

  CompositionLocalProvider(
    LocalAnimePlayPalette provides palette,
    LocalReduceAnimations provides reduceAnimations
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = AnimePlayShapes,
      content = content
    )
  }
}
