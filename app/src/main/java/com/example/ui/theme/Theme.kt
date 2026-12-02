package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = FunSkyCrimsonDark,
    onPrimary = FunSkySlate900,
    primaryContainer = Color(0xFF4C0519),
    onPrimaryContainer = FunSkyRoseSoft,
    secondary = FunSkyEmerald,
    background = FunSkyDarkSurface,
    onBackground = FunSkySlate50,
    surface = FunSkyDarkCard,
    onSurface = FunSkySlate50,
    surfaceVariant = FunSkySlate800,
    onSurfaceVariant = FunSkySlate200,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = FunSkyCrimson,
    onPrimary = Color.White,
    primaryContainer = FunSkyRoseSoft,
    onPrimaryContainer = Color(0xFF881337),
    secondary = FunSkyEmerald,
    background = FunSkySlate50,
    onBackground = FunSkySlate900,
    surface = Color.White,
    onSurface = FunSkySlate900,
    surfaceVariant = FunSkySlate200,
    onSurfaceVariant = FunSkySlate600,
  )

@Composable
fun FunSkyTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
