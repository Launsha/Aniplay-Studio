package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

const val DefaultAccentArgb = 0xFFFF8800L

val SecondaryGray = Color(0xFF9CA3AF)
val TextPrimary = Color(0xFFF5F5F7)
val CrimsonError = Color(0xFFEF4444)
val WatchedGreen = Color(0xFF22C55E)

data class AccentPreset(
  val id: String,
  val label: String,
  val argb: Long
)

val AccentPresets = listOf(
  AccentPreset(id = "orange", label = "Oranye VLC", argb = 0xFFFF8800L),
  AccentPreset(id = "red", label = "Merah", argb = 0xFFEF4444L),
  AccentPreset(id = "pink", label = "Pink", argb = 0xFFEC4899L),
  AccentPreset(id = "purple", label = "Ungu", argb = 0xFF8B5CF6L),
  AccentPreset(id = "blue", label = "Biru", argb = 0xFF3B82F6L),
  AccentPreset(id = "green", label = "Hijau", argb = 0xFF22C55EL),
  AccentPreset(id = "yellow", label = "Kuning", argb = 0xFFEAB308L)
)

data class AnimePlayPalette(
  val isAmoled: Boolean,
  val background: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val border: Color,
  val divider: Color,
  val accent: Color,
  val accentSoft: Color,
  val onAccent: Color,
  val textPrimary: Color = TextPrimary,
  val textSecondary: Color = SecondaryGray,
  val error: Color = CrimsonError,
  val watched: Color = WatchedGreen
)

fun shouldUseDarkTextOnAccent(argb: Long): Boolean {
  val r = ((argb shr 16) and 0xFF) / 255.0
  val g = ((argb shr 8) and 0xFF) / 255.0
  val b = (argb and 0xFF) / 255.0

  fun linearize(channel: Double): Double {
    return if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
  }

  val luminance = 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
  return luminance >= 0.30
}

fun parseHexColorArgb(input: String): Long? {
  val clean = input.trim().removePrefix("#").uppercase()
  if (!Regex("^[0-9A-F]{6}$").matches(clean)) return null
  val rgb = clean.toLongOrNull(16) ?: return null
  return 0xFF000000L or rgb
}

fun formatHexColor(argb: Long): String {
  val rgb = argb and 0xFFFFFFL
  return String.format("#%06X", rgb)
}

fun buildAnimePlayPalette(
  themeMode: String,
  accentColorArgb: Long
): AnimePlayPalette {
  val safeAccentArgb = 0xFF000000L or (accentColorArgb and 0xFFFFFFL)
  val accent = Color(safeAccentArgb)
  val onAccent = if (shouldUseDarkTextOnAccent(safeAccentArgb)) Color.Black else Color.White
  val accentSoft = accent.copy(alpha = 0.16f)
  val isAmoled = themeMode == "amoled"

  return if (isAmoled) {
    AnimePlayPalette(
      isAmoled = true,
      background = Color(0xFF000000),
      surface = Color(0xFF0A0A0A),
      surfaceElevated = Color(0xFF141414),
      border = Color(0xFF1F1F24),
      divider = Color(0xFF141418),
      accent = accent,
      accentSoft = accentSoft,
      onAccent = onAccent
    )
  } else {
    AnimePlayPalette(
      isAmoled = false,
      background = Color(0xFF0B0B0F),
      surface = Color(0xFF16161C),
      surfaceElevated = Color(0xFF202029),
      border = Color(0xFF2B2B36),
      divider = Color(0xFF1E1E27),
      accent = accent,
      accentSoft = accentSoft,
      onAccent = onAccent
    )
  }
}
