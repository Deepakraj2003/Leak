package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LeakSemanticColors(
  val mint: Color = MintPrimary,
  val mintContainer: Color = MintDarkContainer,
  val coral: Color = CoralDanger,
  val coralContainer: Color = CoralDarkContainer,
  val amber: Color = AmberWarning,
  val amberContainer: Color = AmberDarkContainer,
  val sky: Color = SkyInfo,
  val violet: Color = VioletAccent,
  val border: Color = LedgerBorder,
  val surfaceRaised: Color = LedgerSurfaceRaised,
  val surfaceHighest: Color = LedgerSurfaceHighest,
  val mutedText: Color = SteelMuted,
)

val LocalLeakColors = staticCompositionLocalOf { LeakSemanticColors() }

private val LeakDarkColorScheme =
  darkColorScheme(
    primary = MintPrimary,
    onPrimary = OnMintDark,
    primaryContainer = MintDarkContainer,
    onPrimaryContainer = MintPrimary,
    secondary = AmberWarning,
    onSecondary = OnAmberDark,
    secondaryContainer = AmberDarkContainer,
    onSecondaryContainer = AmberWarning,
    tertiary = CoralDanger,
    onTertiary = OnCoralDark,
    tertiaryContainer = CoralDarkContainer,
    onTertiaryContainer = CoralDanger,
    background = ObsidianBg,
    onBackground = SnowText,
    surface = LedgerSurface,
    onSurface = SnowText,
    surfaceVariant = LedgerSurfaceRaised,
    onSurfaceVariant = SlateText,
    outline = LedgerBorder,
    outlineVariant = LedgerSurfaceHighest,
    error = CoralDanger,
    onError = OnCoralDark,
    errorContainer = CoralDarkContainer,
    onErrorContainer = CoralDanger,
  )

private val LeakShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun LeakTheme(content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalLeakColors provides LeakSemanticColors()) {
    MaterialTheme(
      colorScheme = LeakDarkColorScheme,
      typography = Typography,
      shapes = LeakShapes,
      content = content,
    )
  }
}
