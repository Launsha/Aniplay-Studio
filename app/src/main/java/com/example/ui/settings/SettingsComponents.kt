package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.AppSettings
import com.example.ui.theme.AccentPresets
import com.example.ui.theme.AnimePlayRoleShapes
import com.example.ui.theme.LocalAnimePlayPalette
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.formatHexColor
import com.example.ui.theme.parseHexColorArgb
import com.example.ui.theme.shouldUseDarkTextOnAccent
import kotlin.math.roundToInt

enum class SettingsCategory(
  val titleRes: Int,
  val icon: ImageVector
) {
  PERPUSTAKAAN(R.string.settings_cat_library, Icons.Rounded.Folder),
  TAMPILAN(R.string.settings_cat_appearance, Icons.Rounded.Palette),
  PEMUTAR(R.string.settings_cat_player, Icons.Rounded.PlayCircleOutline),
  VIDEO(R.string.settings_cat_video, Icons.Rounded.Videocam),
  AUDIO(R.string.settings_cat_audio, Icons.AutoMirrored.Rounded.VolumeUp),
  SUBTITLE(R.string.settings_cat_subtitle, Icons.Rounded.Subtitles),
  LANJUTAN(R.string.settings_cat_advanced, Icons.Rounded.Tune),
  PENYIMPANAN(R.string.settings_cat_storage, Icons.Rounded.Storage),
  AKUN(R.string.settings_cat_account, Icons.Rounded.Person),
  TENTANG(R.string.settings_cat_about, Icons.Rounded.Info)
}

data class ChoiceOption<T>(
  val value: T,
  val label: String,
  val description: String? = null
)

data class SettingsSearchEntry(
  val id: String,
  val title: String,
  val keywords: String,
  val category: SettingsCategory
)

fun buildSettingsSearchCatalog(): List<SettingsSearchEntry> = listOf(
  SettingsSearchEntry("folders", "Folder pemindaian & Kartu SD", "folder sd internal scan pindai", SettingsCategory.PERPUSTAKAAN),
  SettingsSearchEntry("auto_enrich", "Lengkapi data dari MyAnimeList", "mal metadata sinopsis poster otomatis", SettingsCategory.PERPUSTAKAAN),
  SettingsSearchEntry("theme", "Mode tema (Gelap / AMOLED)", "tema gelap amoled hitam", SettingsCategory.TAMPILAN),
  SettingsSearchEntry("accent", "Warna aksen & Hex kustom", "aksen oranye merah biru ungu hijau kuning hex warna", SettingsCategory.TAMPILAN),
  SettingsSearchEntry("header_tint", "Warna latar detail dari sampul", "header tint palette poster sampul", SettingsCategory.TAMPILAN),
  SettingsSearchEntry("grid_cols", "Jumlah kolom poster", "grid kolom poster 2 3 pustaka", SettingsCategory.TAMPILAN),
  SettingsSearchEntry("text_size", "Ukuran teks aplikasi", "font ukuran teks kecil normal besar", SettingsCategory.TAMPILAN),
  SettingsSearchEntry("reduce_anim", "Kurangi animasi", "animasi transisi ringan performa", SettingsCategory.TAMPILAN),
  SettingsSearchEntry("default_speed", "Kecepatan putar bawaan", "kecepatan speed playback", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("remember_speed", "Simpan kecepatan putar (Global / Per anime)", "speed global per anime", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("resume_behavior", "Perilaku lanjutkan tontonan", "resume tanya awal otomatis lanjut", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("remaining_time", "Tampilkan sisa waktu di bilah", "sisa waktu remaining seekbar", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("rewind_sec", "Mundur cepat (detik)", "mundur rewind lompat cepat", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("forward_sec", "Maju cepat (detik)", "maju forward lompat cepat", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("long_jump_sec", "Lompat panjang (tekan lama)", "long jump tekan lama", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("skip_op_sec", "Durasi lewati pembuka", "skip intro op pembuka detik", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("swipe_sens", "Sensitivitas geser cari waktu", "sensitivitas swipe seek horizontal", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("gestures", "Gestur kecerahan, volume & ketuk dua kali", "gestur double tap kecerahan volume", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("autohide", "Sembunyikan kontrol otomatis", "auto hide kontrol overlay", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("clock_battery", "Jam dan baterai di pemutar", "jam baterai", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("autoplay_next", "Putar episode berikutnya & Mode ulang", "autoplay next repeat ulang episode", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("watched_thresh", "Batas selesai ditonton", "threshold watched persentase", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("auto_intro_outro", "Pemindai & lewati pembuka/penutup", "intro outro skip pindai otomatis", SettingsCategory.PEMUTAR),
  SettingsSearchEntry("hw_decoder", "Dekoder video (Otomatis / Hardware / Software)", "decoder hardware software dekoder", SettingsCategory.VIDEO),
  SettingsSearchEntry("video_perf", "Performa video (Seimbang / Hemat daya / Cepat)", "performa skip loop filter frame", SettingsCategory.VIDEO),
  SettingsSearchEntry("aspect_ratio", "Rasio aspek bawaan", "aspect ratio fit fill 16:9 4:3 21:9", SettingsCategory.VIDEO),
  SettingsSearchEntry("orientation", "Orientasi layar & Kunci rotasi otomatis", "orientasi lanskap rotasi lock", SettingsCategory.VIDEO),
  SettingsSearchEntry("pip_screen", "Jendela mengambang (PiP) & Tetap nyalakan layar", "pip keep screen on cubit zoom peredup malam", SettingsCategory.VIDEO),
  SettingsSearchEntry("audio_output", "Output audio (Otomatis / OpenSL ES / AudioTrack)", "aout opensles audiotrack output", SettingsCategory.AUDIO),
  SettingsSearchEntry("equalizer", "Preset equalizer & Penguat volume", "equalizer action slice ost bass boost volume", SettingsCategory.AUDIO),
  SettingsSearchEntry("audio_bg_lang", "Audio latar belakang & Bahasa prioritas", "background audio hening jepang inggris indonesia", SettingsCategory.AUDIO),
  SettingsSearchEntry("sub_auto_lang", "Subtitle otomatis & Bahasa prioritas", "subtitle otomatis bahasa prioritas", SettingsCategory.SUBTITLE),
  SettingsSearchEntry("sub_encoding", "Pengkodean teks subtitle", "encoding utf-8 windows gbk big5 shift-jis", SettingsCategory.SUBTITLE),
  SettingsSearchEntry("sub_style", "Ukuran, warna, tebal, garis tepi & margin subtitle", "ukuran warna tebal outline latar margin subtitle jeda", SettingsCategory.SUBTITLE),
  SettingsSearchEntry("buffer", "Profil buffer memori", "buffer ram memori rendah standar", SettingsCategory.LANJUTAN),
  SettingsSearchEntry("history", "Simpan riwayat dan statistik", "riwayat statistik reset pemutar", SettingsCategory.LANJUTAN),
  SettingsSearchEntry("cache_stats", "Cache thumbnail & Hapus statistik", "cache thumbnail hapus statistik ekspor xml", SettingsCategory.PENYIMPANAN),
  SettingsSearchEntry("mal_account", "Akun MyAnimeList (API v2) & Sinkronisasi", "mal login oauth browser sinkron keluar client id", SettingsCategory.AKUN),
  SettingsSearchEntry("about", "Versi aplikasi, mesin libVLC & Panduan", "versi libvlc panduan bantuan tentang", SettingsCategory.TENTANG)
)

@Composable
fun SettingsCategoryRow(
  icon: ImageVector,
  title: String,
  summary: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 64.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(palette.surfaceElevated),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = palette.accent,
        modifier = Modifier.size(22.dp)
      )
    }
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = summary,
        style = MaterialTheme.typography.bodySmall,
        color = SecondaryGray,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = SecondaryGray,
      modifier = Modifier.size(20.dp)
    )
  }
}

@Composable
fun SwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  subtitle: String? = null,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 10.dp)
      .semantics(mergeDescendants = true) {},
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = SecondaryGray
        )
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = palette.accent,
        uncheckedThumbColor = SecondaryGray,
        uncheckedTrackColor = palette.surfaceElevated,
        uncheckedBorderColor = palette.border
      )
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ChoiceRow(
  title: String,
  selectedLabel: String,
  options: List<ChoiceOption<T>>,
  selectedValue: T,
  onSelect: (T) -> Unit,
  subtitle: String? = null,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  var showSheet by remember { mutableStateOf(false) }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable { showSheet = true }
      .padding(vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = SecondaryGray
        )
      }
    }
    Text(
      text = selectedLabel,
      style = MaterialTheme.typography.labelLarge,
      color = palette.accent,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = SecondaryGray,
      modifier = Modifier.size(18.dp)
    )
  }

  if (showSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showSheet = false },
      sheetState = sheetState,
      containerColor = palette.surface,
      shape = AnimePlayRoleShapes.BottomSheet
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          modifier = Modifier.padding(bottom = 8.dp)
        )
        options.forEach { opt ->
          val isSelected = opt.value == selectedValue
          Surface(
            color = if (isSelected) palette.surfaceElevated else Color.Transparent,
            shape = RoundedCornerShape(12.dp),
            border = if (isSelected) BorderStroke(1.dp, palette.border) else null,
            modifier = Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 52.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable {
                onSelect(opt.value)
                showSheet = false
              }
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Text(
                  text = opt.label,
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextPrimary
                )
                if (!opt.description.isNullOrBlank()) {
                  Text(
                    text = opt.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryGray
                  )
                }
              }
              if (isSelected) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = null,
                  tint = palette.accent,
                  modifier = Modifier.size(20.dp)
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
fun SliderRow(
  title: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  valueLabel: String,
  onValueChange: (Float) -> Unit,
  steps: Int = 0,
  subtitle: String? = null,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .padding(vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary,
        modifier = Modifier.weight(1f)
      )
      Text(
        text = valueLabel,
        style = MaterialTheme.typography.labelLarge,
        color = palette.accent
      )
    }
    if (!subtitle.isNullOrBlank()) {
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = SecondaryGray
      )
    }
    Slider(
      value = value.coerceIn(valueRange.start, valueRange.endInclusive),
      onValueChange = onValueChange,
      valueRange = valueRange,
      steps = steps,
      colors = SliderDefaults.colors(
        thumbColor = palette.accent,
        activeTrackColor = palette.accent,
        inactiveTrackColor = palette.surfaceElevated
      )
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JumpDurationControlRow(
  title: String,
  seconds: Int,
  onSecondsChange: (Int) -> Unit,
  quickPresets: List<Int> = listOf(5, 10, 15, 30, 60),
  helperText: String? = null,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  var inputText by remember(seconds) { mutableStateOf(seconds.toString()) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .padding(vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium,
          color = TextPrimary
        )
        if (!helperText.isNullOrBlank()) {
          Text(
            text = helperText,
            style = MaterialTheme.typography.bodySmall,
            color = SecondaryGray
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      OutlinedTextField(
        value = inputText,
        onValueChange = { raw ->
          val digits = raw.filter { it.isDigit() }.take(3)
          inputText = digits
          val parsed = digits.toIntOrNull()
          if (parsed != null && parsed in 1..300) {
            onSecondsChange(parsed)
          }
        },
        label = { Text(stringResource(R.string.settings_jump_input_label), maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = AnimePlayRoleShapes.Input,
        modifier = Modifier.width(120.dp)
      )
    }

    Slider(
      value = seconds.toFloat().coerceIn(1f, 300f),
      onValueChange = { value ->
        val rounded = value.roundToInt().coerceIn(1, 300)
        inputText = rounded.toString()
        onSecondsChange(rounded)
      },
      valueRange = 1f..300f,
      colors = SliderDefaults.colors(
        thumbColor = palette.accent,
        activeTrackColor = palette.accent,
        inactiveTrackColor = palette.surfaceElevated
      )
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      quickPresets.forEach { presetSec ->
        val selected = seconds == presetSec
        FilterChip(
          selected = selected,
          onClick = {
            inputText = presetSec.toString()
            onSecondsChange(presetSec)
          },
          shape = AnimePlayRoleShapes.Chip,
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = palette.border.copy(alpha = 0.5f),
            selectedBorderColor = palette.accent.copy(alpha = 0.45f)
          ),
          label = {
            Text(
              text = stringResource(R.string.settings_seek_jump_value, presetSec),
              style = MaterialTheme.typography.labelSmall
            )
          },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = palette.accentSoft,
            selectedLabelColor = palette.accent,
            containerColor = palette.surface,
            labelColor = SecondaryGray
          )
        )
      }
    }
  }
}

@Composable
fun InfoRow(
  title: String,
  value: String,
  subtitle: String? = null,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .then(
        if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
      )
      .padding(vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = SecondaryGray
        )
      }
    }
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      color = SecondaryGray,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
fun TampilanPreviewCard(
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  Surface(
    color = palette.surface,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, palette.border),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.settings_appearance_preview_title),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
          )
          Text(
            text = stringResource(R.string.settings_appearance_preview_sub),
            style = MaterialTheme.typography.bodySmall,
            color = SecondaryGray
          )
        }
        Button(
          onClick = {},
          shape = AnimePlayRoleShapes.Button,
          colors = ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = palette.onAccent
          ),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = stringResource(R.string.settings_appearance_preview_cta),
            style = MaterialTheme.typography.labelLarge
          )
        }
      }

      LinearProgressIndicator(
        progress = { 0.64f },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HexColorPickerSection(
  selectedArgb: Long,
  onSelectArgb: (Long) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  var hexInput by remember(selectedArgb) { mutableStateOf(formatHexColor(selectedArgb)) }
  var hexError by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = stringResource(R.string.settings_accent_color),
      style = MaterialTheme.typography.bodyMedium,
      color = TextPrimary
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      AccentPresets.forEach { preset ->
        val isSelected = (selectedArgb and 0xFFFFFFL) == (preset.argb and 0xFFFFFFL)
        val swatchColor = Color(preset.argb)
        val checkTint = if (shouldUseDarkTextOnAccent(preset.argb)) Color.Black else Color.White
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(swatchColor)
            .border(
              width = if (isSelected) 2.5.dp else 1.dp,
              color = if (isSelected) TextPrimary else palette.border,
              shape = CircleShape
            )
            .clickable {
              hexError = false
              onSelectArgb(preset.argb)
            }
            .testTag("accent_preset_${preset.id}"),
          contentAlignment = Alignment.Center
        ) {
          if (isSelected) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = preset.label,
              tint = checkTint,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      OutlinedTextField(
        value = hexInput,
        onValueChange = { raw ->
          hexInput = raw.take(7)
          hexError = false
        },
        label = { Text(stringResource(R.string.settings_accent_custom_hex)) },
        isError = hexError,
        singleLine = true,
        shape = AnimePlayRoleShapes.Input,
        modifier = Modifier.weight(1f)
      )
      Button(
        onClick = {
          val parsed = parseHexColorArgb(hexInput)
          if (parsed != null) {
            hexError = false
            onSelectArgb(parsed)
          } else {
            hexError = true
          }
        },
        shape = AnimePlayRoleShapes.Button,
        colors = ButtonDefaults.buttonColors(
          containerColor = palette.accent,
          contentColor = palette.onAccent
        ),
        modifier = Modifier.height(48.dp)
      ) {
        Text(text = stringResource(R.string.settings_accent_apply))
      }
    }

    if (hexError) {
      Text(
        text = stringResource(R.string.settings_accent_hex_invalid),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
      )
    }
  }
}

@Composable
fun SubtitlePreviewCard(
  settings: AppSettings,
  modifier: Modifier = Modifier
) {
  val palette = LocalAnimePlayPalette.current
  val subColor = when (settings.subtitleColorPreset) {
    "yellow" -> Color(0xFFFFEB3B)
    "orange" -> Color(0xFFFF9800)
    "cyan" -> Color(0xFF00E5FF)
    else -> Color.White
  }
  val textShadow = if (settings.subtitleOutline) {
    Shadow(color = Color.Black, blurRadius = 6f)
  } else {
    null
  }
  Surface(
    color = Color(0xFF101218),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, palette.border),
    modifier = modifier
      .fillMaxWidth()
      .height(104.dp)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = (settings.subtitleBottomMargin / 2).coerceIn(4, 32).dp),
      contentAlignment = Alignment.BottomCenter
    ) {
      Box(
        modifier = Modifier
          .padding(horizontal = 12.dp)
          .then(
            if (settings.subtitleBackgroundBox) {
              Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.68f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
            } else {
              Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            }
          )
      ) {
        Text(
          text = stringResource(R.string.settings_subtitle_preview_line),
          fontSize = settings.subtitleFontSizeSp.coerceIn(12, 24).sp,
          fontWeight = if (settings.subtitleBold) FontWeight.Bold else FontWeight.Normal,
          color = subColor,
          style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}
