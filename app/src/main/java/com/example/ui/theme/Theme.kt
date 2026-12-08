package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LedgerExtendedColors(
  val cardBorder: Color,
  val tableHeaderBg: Color,
  val tableStripeBg: Color,
  val payPositive: Color,
  val payPositiveContainer: Color,
  val overnightBadge: Color,
  val overnightContainer: Color,
  val overtimeAccent: Color,
  val overtimeContainer: Color,
  val subtleText: Color,
)

private val LightLedgerColors =
  LedgerExtendedColors(
    cardBorder = Slate200,
    tableHeaderBg = Slate100,
    tableStripeBg = Color(0xFFFAFBFD),
    payPositive = Emerald600,
    payPositiveContainer = Emerald50,
    overnightBadge = Indigo700,
    overnightContainer = Indigo50,
    overtimeAccent = Amber600,
    overtimeContainer = Amber50,
    subtleText = Slate500,
  )

private val DarkLedgerColors =
  LedgerExtendedColors(
    cardBorder = Slate700,
    tableHeaderBg = Slate800,
    tableStripeBg = Color(0xFF151F32),
    payPositive = Emerald400,
    payPositiveContainer = Emerald950,
    overnightBadge = Indigo400,
    overnightContainer = Indigo950,
    overtimeAccent = Amber400,
    overtimeContainer = Amber950,
    subtleText = Slate400,
  )

val LocalLedgerColors = staticCompositionLocalOf { LightLedgerColors }

private val DarkColorScheme =
  darkColorScheme(
    primary = Indigo400,
    onPrimary = Indigo950,
    primaryContainer = Indigo950,
    onPrimaryContainer = Indigo100,
    secondary = Emerald400,
    onSecondary = Emerald950,
    secondaryContainer = Emerald950,
    onSecondaryContainer = Emerald50,
    tertiary = Amber400,
    background = Slate950,
    onBackground = Slate50,
    surface = Slate900,
    onSurface = Slate50,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate300,
    outline = Slate700,
    outlineVariant = Slate800,
    error = Rose400,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = Indigo600,
    onPrimary = Color.White,
    primaryContainer = Indigo50,
    onPrimaryContainer = Indigo950,
    secondary = Emerald600,
    onSecondary = Color.White,
    secondaryContainer = Emerald50,
    onSecondaryContainer = Emerald950,
    tertiary = Amber600,
    background = Slate50,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    outline = Slate300,
    outlineVariant = Slate200,
    error = Rose600,
  )

@Composable
fun ShiftLedgerTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val extendedColors = if (darkTheme) DarkLedgerColors else LightLedgerColors

  CompositionLocalProvider(LocalLedgerColors provides extendedColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      content = content,
    )
  }
}
