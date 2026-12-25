package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
  primary = TealPulse,
  onPrimary = SlateVoid,
  primaryContainer = TealDeep,
  onPrimaryContainer = TealBright,
  secondary = AmberSignal,
  onSecondary = SlateVoid,
  secondaryContainer = AmberDeep,
  onSecondaryContainer = AmberSoft,
  tertiary = TealBright,
  onTertiary = SlateVoid,
  error = CoralStop,
  onError = SlateVoid,
  errorContainer = CoralDeep,
  onErrorContainer = Color(0xFFFFD9DF),
  background = SlateVoid,
  onBackground = MistText,
  surface = SlateSurface,
  onSurface = MistText,
  surfaceVariant = SlateContainer,
  onSurfaceVariant = MutedText,
  surfaceContainerLowest = SlateVoid,
  surfaceContainerLow = SlateSurface,
  surfaceContainer = SlateContainer,
  surfaceContainerHigh = SlateContainerHigh,
  surfaceContainerHighest = Color(0xFF2B3442),
  outline = SlateBorder,
  outlineVariant = Color(0xFF222A36),
)

private val LightColorScheme = lightColorScheme(
  primary = TealLightPrimary,
  onPrimary = Color.White,
  primaryContainer = TealLightContainer,
  onPrimaryContainer = TealLightOnContainer,
  secondary = AmberLightSecondary,
  onSecondary = Color.White,
  secondaryContainer = AmberLightContainer,
  onSecondaryContainer = AmberLightOnContainer,
  tertiary = TealPulse,
  onTertiary = InkText,
  error = CoralLightError,
  onError = Color.White,
  errorContainer = CoralLightContainer,
  onErrorContainer = Color(0xFF4C0519),
  background = PaperCanvas,
  onBackground = InkText,
  surface = PaperSurface,
  onSurface = InkText,
  surfaceVariant = PaperContainer,
  onSurfaceVariant = InkMuted,
  surfaceContainerLowest = PaperSurface,
  surfaceContainerLow = PaperCanvas,
  surfaceContainer = PaperContainer,
  surfaceContainerHigh = PaperContainerHigh,
  surfaceContainerHighest = Color(0xFFD8DEE8),
  outline = PaperBorder,
  outlineVariant = Color(0xFFE5EAF0),
)

val TapCadenceShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TapCadenceTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = TapCadenceTypography,
    shapes = TapCadenceShapes,
    content = content,
  )
}
