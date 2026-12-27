package com.meutreino.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val OpenGymMonoDarkScheme = darkColorScheme(
  primary = OgAccent,
  onPrimary = OgOnAccent,
  primaryContainer = OgSurface2,
  onPrimaryContainer = OgLabel,
  secondary = OgAccentMuted,
  onSecondary = OgOnAccent,
  secondaryContainer = OgSurface2,
  onSecondaryContainer = OgLabel,
  tertiary = OgAccentMuted,
  onTertiary = OgOnAccent,
  tertiaryContainer = OgSurface3,
  onTertiaryContainer = OgLabel,
  background = OgBg,
  onBackground = OgLabel,
  surface = OgSurface,
  onSurface = OgLabel,
  surfaceVariant = OgSurface2,
  onSurfaceVariant = OgLabel2,
  surfaceContainer = OgSurface,
  surfaceContainerHigh = OgSurface2,
  surfaceContainerHighest = OgSurface3,
  surfaceContainerLow = OgBgElevated,
  surfaceContainerLowest = OgBg,
  outline = OgSurface3,
  outlineVariant = OgHairline,
  error = OgDanger,
  onError = OgLabel,
)

@Composable
fun MeuTreinoTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = OpenGymMonoDarkScheme,
    typography = Typography,
    content = content,
  )
}
