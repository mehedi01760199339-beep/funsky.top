package com.example

import androidx.compose.ui.graphics.Color
import com.example.util.CacheCleaner
import com.example.util.ThemeColorParser
import com.example.util.UserAgentBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun themeColorParser_parsesHexAndRgb() {
    assertEquals(Color(0xFFE11D48), ThemeColorParser.parseCssColor("#e11d48"))
    assertEquals(Color(0xFFFF0000), ThemeColorParser.parseCssColor("#f00"))
    assertEquals(Color(15, 23, 42), ThemeColorParser.parseCssColor("rgb(15, 23, 42)"))
    assertEquals(Color(255, 255, 255), ThemeColorParser.parseCssColor("white"))
    assertNull(ThemeColorParser.parseCssColor("transparent"))
  }

  @Test
  fun userAgentBuilder_producesNonEmptyDeviceModel() {
    assertTrue(UserAgentBuilder.buildDeviceNameModel().isNotBlank())
  }

  @Test
  fun cacheCleaner_intervalIsSixHours() {
    assertEquals(6L * 60L * 60L * 1000L, CacheCleaner.CACHE_CLEAN_INTERVAL_MS)
  }
}
