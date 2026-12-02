package com.example.util

import androidx.compose.ui.graphics.Color
import java.util.Locale

object ThemeColorParser {

  private val NAMED_COLORS =
    mapOf(
      "black" to Color(0xFF000000),
      "white" to Color(0xFFFFFFFF),
      "red" to Color(0xFFFF0000),
      "green" to Color(0xFF008000),
      "blue" to Color(0xFF0000FF),
      "yellow" to Color(0xFFFFFF00),
      "cyan" to Color(0xFF00FFFF),
      "aqua" to Color(0xFF00FFFF),
      "magenta" to Color(0xFFFF00FF),
      "fuchsia" to Color(0xFFFF00FF),
      "gray" to Color(0xFF808080),
      "grey" to Color(0xFF808080),
      "silver" to Color(0xFFC0C0C0),
      "maroon" to Color(0xFF800000),
      "olive" to Color(0xFF808000),
      "purple" to Color(0xFF800080),
      "teal" to Color(0xFF008080),
      "navy" to Color(0xFF000080),
      "orange" to Color(0xFFFFA500),
      "indigo" to Color(0xFF4B0082),
      "violet" to Color(0xFFEE82EE),
      "pink" to Color(0xFFFFC0CB),
      "crimson" to Color(0xFFDC143C),
    )

  private val RGB_REGEX =
    Regex(
      """rgba?\(\s*(\d{1,3}%?)\s*[,\s]\s*(\d{1,3}%?)\s*[,\s]\s*(\d{1,3}%?)(?:\s*[,/]\s*([0-9.]+%?))?\s*\)""",
      RegexOption.IGNORE_CASE,
    )

  fun parseCssColor(raw: String?): Color? {
    val value = raw?.trim()?.lowercase(Locale.US).orEmpty()
    if (value.isEmpty() || value == "transparent" || value == "none" || value == "inherit") {
      return null
    }

    NAMED_COLORS[value]?.let { return it }

    if (value.startsWith("#")) {
      return parseHexColor(value.substring(1))
    }

    RGB_REGEX.matchEntire(value)?.let { match ->
      val r = parseChannel(match.groupValues[1]) ?: return null
      val g = parseChannel(match.groupValues[2]) ?: return null
      val b = parseChannel(match.groupValues[3]) ?: return null
      val aRaw = match.groupValues[4]
      val a =
        if (aRaw.isEmpty()) {
          1f
        } else if (aRaw.endsWith("%")) {
          (aRaw.dropLast(1).toFloatOrNull()?.div(100f))?.coerceIn(0f, 1f) ?: return null
        } else {
          aRaw.toFloatOrNull()?.coerceIn(0f, 1f) ?: return null
        }
      if (a <= 0.05f) return null
      return Color(red = r / 255f, green = g / 255f, blue = b / 255f, alpha = 1f)
    }

    return null
  }

  private fun parseHexColor(hex: String): Color? {
    return when (hex.length) {
      3 -> {
        val r = hex[0].digitToIntOrNull(16)?.let { it * 17 } ?: return null
        val g = hex[1].digitToIntOrNull(16)?.let { it * 17 } ?: return null
        val b = hex[2].digitToIntOrNull(16)?.let { it * 17 } ?: return null
        Color(r, g, b)
      }
      4 -> {
        val r = hex[0].digitToIntOrNull(16)?.let { it * 17 } ?: return null
        val g = hex[1].digitToIntOrNull(16)?.let { it * 17 } ?: return null
        val b = hex[2].digitToIntOrNull(16)?.let { it * 17 } ?: return null
        val a = hex[3].digitToIntOrNull(16)?.let { it * 17 } ?: return null
        if (a < 15) return null
        Color(r, g, b)
      }
      6 -> {
        val rgb = hex.toLongOrNull(16) ?: return null
        Color((0xFF000000L or rgb).toInt())
      }
      8 -> {
        // CSS 4 #RRGGBBAA format
        val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
        val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
        val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
        val a = hex.substring(6, 8).toIntOrNull(16) ?: return null
        if (a < 15) return null
        Color(r, g, b)
      }
      else -> null
    }
  }

  private fun parseChannel(token: String): Int? {
    return if (token.endsWith("%")) {
      val pct = token.dropLast(1).toFloatOrNull() ?: return null
      ((pct / 100f) * 255f).toInt().coerceIn(0, 255)
    } else {
      token.toIntOrNull()?.coerceIn(0, 255)
    }
  }
}
