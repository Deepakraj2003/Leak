package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LeakSemanticColors(
  val isDark: Boolean = false,
  val mint: Color = ClassicMint,
  val mintContainer: Color = ClassicMintContainer,
  val coral: Color = ClassicCoral,
  val coralContainer: Color = ClassicCoralContainer,
  val amber: Color = ClassicAmber,
  val amberContainer: Color = ClassicAmberContainer,
  val sky: Color = ClassicSky,
  val violet: Color = ClassicViolet,
  val border: Color = ClassicBorder,
  val surfaceRaised: Color = ClassicSurfaceRaised,
  val surfaceHighest: Color = ClassicSurfaceHighest,
  val mutedText: Color = ClassicMuted,
)

private val ClassicLightSemanticColors = LeakSemanticColors()

private val DarkObsidianSemanticColors =
  LeakSemanticColors(
    isDark = true,
    mint = MintPrimary,
    mintContainer = MintDarkContainer,
    coral = CoralDanger,
    coralContainer = CoralDarkContainer,
    amber = AmberWarning,
    amberContainer = AmberDarkContainer,
    sky = SkyInfo,
    violet = VioletAccent,
    border = LedgerBorder,
    surfaceRaised = LedgerSurfaceRaised,
    surfaceHighest = LedgerSurfaceHighest,
    mutedText = SteelMuted,
  )

val LocalLeakColors = staticCompositionLocalOf { ClassicLightSemanticColors }

private val ClassicLightColorScheme =
  lightColorScheme(
    primary = ClassicMint,
    onPrimary = ClassicOnMint,
    primaryContainer = ClassicMintContainer,
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = ClassicAmber,
    onSecondary = ClassicOnAmber,
    secondaryContainer = ClassicAmberContainer,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = ClassicCoral,
    onTertiary = ClassicOnCoral,
    tertiaryContainer = ClassicCoralContainer,
    onTertiaryContainer = Color(0xFF881337),
    background = ClassicBg,
    onBackground = ClassicInk,
    surface = ClassicSurface,
    onSurface = ClassicInk,
    surfaceVariant = ClassicSurfaceRaised,
    onSurfaceVariant = ClassicSlate,
    outline = ClassicBorder,
    outlineVariant = ClassicSurfaceHighest,
    error = ClassicCoral,
    onError = ClassicOnCoral,
    errorContainer = ClassicCoralContainer,
    onErrorContainer = Color(0xFF881337),
  )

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
fun LeakTheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  val semantic = if (darkTheme) DarkObsidianSemanticColors else ClassicLightSemanticColors
  val colorScheme = if (darkTheme) LeakDarkColorScheme else ClassicLightColorScheme
  CompositionLocalProvider(LocalLeakColors provides semantic) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = LeakShapes,
      content = content,
    )
  }
}
