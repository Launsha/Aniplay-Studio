package com.example.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeColorHelperTest {

  @Test
  fun shouldUseDarkTextOnAccent_checksLuminanceThreshold() {
    assertTrue(shouldUseDarkTextOnAccent(0xFFFF8800L)) // Orange -> black text
    assertTrue(shouldUseDarkTextOnAccent(0xFFEAB308L)) // Yellow -> black text
    assertFalse(shouldUseDarkTextOnAccent(0xFFEF4444L)) // Red -> white text
    assertFalse(shouldUseDarkTextOnAccent(0xFF3B82F6L)) // Blue -> white text
    assertFalse(shouldUseDarkTextOnAccent(0xFF8B5CF6L)) // Purple -> white text
  }

  @Test
  fun parseHexColorArgb_acceptsValid6DigitHexAndRejectsInvalid() {
    assertEquals(0xFFFF8800L, parseHexColorArgb("#ff8800"))
    assertEquals(0xFF22C55EL, parseHexColorArgb("22c55e"))
    assertNull(parseHexColorArgb("#12345"))
    assertNull(parseHexColorArgb("#GGGGGG"))
    assertNull(parseHexColorArgb(""))
  }

  @Test
  fun formatHexColor_formatsUppercase6DigitHex() {
    assertEquals("#FF8800", formatHexColor(0xFFFF8800L))
    assertEquals("#00AACC", formatHexColor(0x0000AACCL))
  }
}
