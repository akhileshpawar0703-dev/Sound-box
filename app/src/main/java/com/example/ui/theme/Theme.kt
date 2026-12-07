package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Colours that the Material colour scheme has no slot for. */
data class PayChimeExtraColors(
  val received: Color,
  val receivedContainer: Color,
  val heroStart: Color,
  val heroEnd: Color,
  val gold: Color,
  val isDark: Boolean,
)

private val LightExtras =
  PayChimeExtraColors(
    received = ReceivedGreenLight,
    receivedContainer = ReceivedGreenContainerLight,
    heroStart = HeroStartLight,
    heroEnd = HeroEndLight,
    gold = GoldLight,
    isDark = false,
  )

private val DarkExtras =
  PayChimeExtraColors(
    received = ReceivedGreenDark,
    receivedContainer = ReceivedGreenContainerDark,
    heroStart = HeroStartDark,
    heroEnd = HeroEndDark,
    gold = GoldDark,
    isDark = true,
  )

val LocalPayChimeColors = staticCompositionLocalOf { LightExtras }

/** Access to [PayChimeExtraColors] from any composable: `PayChimeColors.received`. */
object PayChimeColors {
  val current: PayChimeExtraColors
    @Composable get() = LocalPayChimeColors.current
}

private val PayChimeShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = BluePrimaryDark,
    onPrimary = OnBluePrimaryDark,
    primaryContainer = BlueContainerDark,
    onPrimaryContainer = OnBlueContainerDark,
    secondary = GreySecondaryDark,
    onSecondary = OnGreySecondaryDark,
    secondaryContainer = GreyContainerDark,
    onSecondaryContainer = OnGreyContainerDark,
    tertiary = AmberTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = DarkSurface,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = Color(0xFF1B1C1D),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = Color(0xFF282A2C),
    surfaceContainerHighest = Color(0xFF303134),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = BluePrimaryLight,
    onPrimary = OnBluePrimaryLight,
    primaryContainer = BlueContainerLight,
    onPrimaryContainer = OnBlueContainerLight,
    secondary = GreySecondaryLight,
    onSecondary = OnGreySecondaryLight,
    secondaryContainer = GreyContainerLight,
    onSecondaryContainer = OnGreyContainerLight,
    tertiary = AmberTertiaryLight,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberContainerLight,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    // Same as the surface, so raised cards stay pure white instead of picking up a tint.
    surfaceTint = LightSurface,
    outline = LightOutline,
    outlineVariant = LightOutline,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurface,
    surfaceContainerHighest = LightSurfaceVariant,
  )

@Composable
fun PayChimeTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val extras = if (darkTheme) DarkExtras else LightExtras

  CompositionLocalProvider(LocalPayChimeColors provides extras) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = PayChimeTypography,
      shapes = PayChimeShapes,
      content = content,
    )
  }
}
