package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFramePercent
import com.example.R
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.BricolageGrotesqueFamily
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.TextPrimary
import kotlin.math.absoluteValue

private val PosterAccentSwatches = listOf(
  Color(0xFFEA580C),
  Color(0xFFD97706),
  Color(0xFF059669),
  Color(0xFF0284C7),
  Color(0xFF2563EB),
  Color(0xFF7C3AED),
  Color(0xFFDB2777),
  Color(0xFFDC2626),
  Color(0xFF0D9488)
)

fun extractPosterInitials(title: String): String {
  val words = title
    .trim()
    .split(Regex("[\\s_\\-.:/]+"))
    .map { token -> token.filter { it.isLetterOrDigit() } }
    .filter { it.isNotEmpty() }

  return when {
    words.isEmpty() -> "A"
    words.size == 1 -> words[0].take(2).uppercase()
    else -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
  }
}

fun derivePosterAccentColor(title: String): Color {
  val normalized = title.trim().lowercase()
  if (normalized.isEmpty()) return PosterAccentSwatches.first()
  val index = normalized.hashCode().absoluteValue % PosterAccentSwatches.size
  return PosterAccentSwatches[index]
}

@Composable
fun AnimePosterPlaceholder(
  title: String,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  val initials = remember(title) { extractPosterInitials(title) }
  val derivedColor = remember(title) { derivePosterAccentColor(title) }

  Box(
    modifier = modifier
      .background(palette.surface)
      .background(derivedColor.copy(alpha = 0.18f))
      .border(1.dp, derivedColor.copy(alpha = 0.34f), AnimePlayRoleShapes.Poster)
      .padding(10.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = initials,
      fontFamily = BricolageGrotesqueFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 28.sp,
      letterSpacing = 1.sp,
      color = TextPrimary.copy(alpha = 0.92f)
    )
  }
}

@Composable
fun AnimePosterImage(
  posterUri: String?,
  title: String,
  contentDescription: String,
  modifier: Modifier = Modifier,
  targetWidthPx: Int = 360,
  targetHeightPx: Int = 540
) {
  if (posterUri.isNullOrBlank()) {
    AnimePosterPlaceholder(
      title = title,
      modifier = modifier
    )
  } else {
    VideoThumbnail(
      uri = posterUri,
      contentDescription = contentDescription,
      modifier = modifier,
      targetWidthPx = targetWidthPx,
      targetHeightPx = targetHeightPx
    )
  }
}

@Composable
fun VideoThumbnail(
  uri: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
  targetWidthPx: Int = 480,
  targetHeightPx: Int = 360
) {
  val context = LocalContext.current
  val palette = LocalAnimePlayPalette.current
  Box(
    modifier = modifier.background(palette.surfaceElevated)
  ) {
    if (uri.isNullOrBlank()) {
      Image(
        painter = painterResource(id = R.drawable.img_anime_cover_fallback),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      val isVideoSource = !uri.startsWith("http", ignoreCase = true) &&
        !uri.contains("/covers/", ignoreCase = true) &&
        !uri.endsWith(".jpg", ignoreCase = true) &&
        !uri.endsWith(".jpeg", ignoreCase = true) &&
        !uri.endsWith(".png", ignoreCase = true) &&
        !uri.endsWith(".webp", ignoreCase = true)

      AsyncImage(
        model = ImageRequest.Builder(context)
          .data(uri)
          .apply {
            if (isVideoSource) {
              videoFramePercent(0.15)
            }
          }
          .size(targetWidthPx, targetHeightPx)
          .crossfade(true)
          .placeholder(R.drawable.img_anime_cover_fallback)
          .error(R.drawable.img_anime_cover_fallback)
          .fallback(R.drawable.img_anime_cover_fallback)
          .build(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    }
  }
}
