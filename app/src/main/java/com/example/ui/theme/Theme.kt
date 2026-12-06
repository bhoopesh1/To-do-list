package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

data class PriorityPalette(
  val high: Color,
  val highContainer: Color,
  val onHighContainer: Color,
  val medium: Color,
  val mediumContainer: Color,
  val onMediumContainer: Color,
  val low: Color,
  val lowContainer: Color,
  val onLowContainer: Color,
)

private val LightPriorityPalette = PriorityPalette(
  high = PriorityHighLight,
  highContainer = PriorityHighContainerLight,
  onHighContainer = PriorityHighOnContainerLight,
  medium = PriorityMediumLight,
  mediumContainer = PriorityMediumContainerLight,
  onMediumContainer = PriorityMediumOnContainerLight,
  low = PriorityLowLight,
  lowContainer = PriorityLowContainerLight,
  onLowContainer = PriorityLowOnContainerLight,
)

private val DarkPriorityPalette = PriorityPalette(
  high = PriorityHighDark,
  highContainer = PriorityHighContainerDark,
  onHighContainer = PriorityHighOnContainerDark,
  medium = PriorityMediumDark,
  mediumContainer = PriorityMediumContainerDark,
  onMediumContainer = PriorityMediumOnContainerDark,
  low = PriorityLowDark,
  lowContainer = PriorityLowContainerDark,
  onLowContainer = PriorityLowOnContainerDark,
)

val LocalPriorityPalette = staticCompositionLocalOf { LightPriorityPalette }

private val CadenceDarkColorScheme = darkColorScheme(
  primary = DarkPrimary,
  onPrimary = DarkOnPrimary,
  primaryContainer = DarkPrimaryContainer,
  onPrimaryContainer = DarkOnPrimaryContainer,
  secondary = DarkSecondary,
  onSecondary = DarkOnSecondary,
  secondaryContainer = DarkSecondaryContainer,
  onSecondaryContainer = DarkOnSecondaryContainer,
  tertiary = DarkTertiary,
  onTertiary = DarkOnTertiary,
  tertiaryContainer = DarkTertiaryContainer,
  onTertiaryContainer = DarkOnTertiaryContainer,
  background = DarkBackground,
  onBackground = DarkOnBackground,
  surface = DarkSurface,
  onSurface = DarkOnBackground,
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = DarkOnSurfaceVariant,
  surfaceContainerLowest = DarkCardContainer,
  surfaceContainerLow = DarkSurface,
  surfaceContainer = DarkCardContainer,
  surfaceContainerHigh = DarkSurfaceVariant,
  outline = DarkOutline,
  outlineVariant = DarkOutlineVariant,
  error = DarkError,
  onError = DarkOnError,
  errorContainer = DarkErrorContainer,
  onErrorContainer = DarkOnErrorContainer,
)

private val CadenceLightColorScheme = lightColorScheme(
  primary = LightPrimary,
  onPrimary = LightOnPrimary,
  primaryContainer = LightPrimaryContainer,
  onPrimaryContainer = LightOnPrimaryContainer,
  secondary = LightSecondary,
  onSecondary = LightOnSecondary,
  secondaryContainer = LightSecondaryContainer,
  onSecondaryContainer = LightOnSecondaryContainer,
  tertiary = LightTertiary,
  onTertiary = LightOnTertiary,
  tertiaryContainer = LightTertiaryContainer,
  onTertiaryContainer = LightOnTertiaryContainer,
  background = LightBackground,
  onBackground = LightOnBackground,
  surface = LightSurface,
  onSurface = LightOnBackground,
  surfaceVariant = LightSurfaceVariant,
  onSurfaceVariant = LightOnSurfaceVariant,
  surfaceContainerLowest = LightCardContainer,
  surfaceContainerLow = LightBackground,
  surfaceContainer = LightSurface,
  surfaceContainerHigh = LightSurfaceVariant,
  outline = LightOutline,
  outlineVariant = LightOutlineVariant,
  error = LightError,
  onError = LightOnError,
  errorContainer = LightErrorContainer,
  onErrorContainer = LightOnErrorContainer,
)

private val CadenceShapes = Shapes(
  extraSmall = RoundedCornerShape(8.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun CadenceTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  content: @Composable () -> Unit,
) {
  val isDark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }

  val colorScheme = if (isDark) CadenceDarkColorScheme else CadenceLightColorScheme
  val priorityPalette = if (isDark) DarkPriorityPalette else LightPriorityPalette

  val view = LocalView.current
  if (!view.isInEditMode) {
    DisposableEffect(view, isDark) {
      val window = view.context.findActivity()?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).apply {
          isAppearanceLightStatusBars = !isDark
          isAppearanceLightNavigationBars = !isDark
        }
      }
      onDispose {}
    }
  }

  CompositionLocalProvider(LocalPriorityPalette provides priorityPalette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = CadenceShapes,
      content = content,
    )
  }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
