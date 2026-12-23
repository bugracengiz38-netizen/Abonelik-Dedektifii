package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val AbonelikDarkColorScheme = darkColorScheme(
  primary = SavingsGreen,
  onPrimary = OledBlack,
  primaryContainer = SavingsGreenContainer,
  onPrimaryContainer = SavingsGreen,
  secondary = NeutralAccent,
  onSecondary = OledBlack,
  secondaryContainer = SurfaceLevel3,
  onSecondaryContainer = TextPrimary,
  tertiary = PausedAmber,
  onTertiary = OledBlack,
  tertiaryContainer = PausedAmberContainer,
  onTertiaryContainer = PausedAmber,
  error = HikeCoral,
  onError = OledBlack,
  errorContainer = HikeCoralContainer,
  onErrorContainer = HikeCoral,
  background = OledBlack,
  onBackground = TextPrimary,
  surface = OledBlack,
  onSurface = TextPrimary,
  surfaceVariant = SurfaceLevel1,
  onSurfaceVariant = TextSecondary,
  surfaceContainerLowest = OledBlack,
  surfaceContainerLow = SurfaceLevel1,
  surfaceContainer = SurfaceLevel1,
  surfaceContainerHigh = SurfaceLevel2,
  surfaceContainerHighest = SurfaceLevel3,
  outline = SubtleBorder,
  outlineVariant = SubtleBorder,
)

private val AbonelikShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AbonelikDedektifiTheme(
  content: @Composable () -> Unit,
) {
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val insetsController = WindowCompat.getInsetsController(window, view)
      // Saf siyah arka plan üzerinde açık renk sistem çubuğu simgeleri
      insetsController.isAppearanceLightStatusBars = false
      insetsController.isAppearanceLightNavigationBars = false
    }
  }

  MaterialTheme(
    colorScheme = AbonelikDarkColorScheme,
    typography = AbonelikTypography,
    shapes = AbonelikShapes,
    content = content,
  )
}
