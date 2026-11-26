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

private val DarkColorScheme = darkColorScheme(
    primary = CozyPeachPrimary,
    secondary = SoftSageSecondary,
    tertiary = WarmSandTertiary,
    background = Color(0xFF0F172A),          // Premium deep slate/navy background
    surface = Color(0xFF1E293B),             // Solid dark card background
    onPrimary = Color.White,
    onSecondary = Color(0xFF0F172A),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF334155),      // Dark slate border gray
    onSurfaceVariant = Color(0xFF94A3B8)
)

private val LightColorScheme = lightColorScheme(
    primary = CozyPeachPrimary,
    secondary = SoftSageSecondary,
    tertiary = WarmSandTertiary,
    background = MilkCreamBackground,        // Color(0xFFF8FAFC)
    surface = WarmSurface,                   // Color(0xFFFFFFFF) - Solid white!
    onPrimary = Color.White,
    onSecondary = Color(0xFF0F172A),
    onBackground = DeepCharcoalText,         // Color(0xFF0F172A)
    onSurface = DeepCharcoalText,
    surfaceVariant = TrackBeige,             // Color(0xFFE2E8F0) - Clean light gray border
    onSurfaceVariant = MutedSlate            // Color(0xFF64748B)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Set to false to force our beautiful cozy custom color scheme
    dynamicColor: Boolean = false,
    primaryColor: Color = Color(0xFF2E689C),
    secondaryColor: Color = Color(0xFFBFE1FF),
    backgroundColor: Color? = null,
    content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> {
        val base = DarkColorScheme.copy(primary = primaryColor, secondary = secondaryColor)
        if (backgroundColor != null) base.copy(background = backgroundColor) else base
      }
      else -> {
        val base = LightColorScheme.copy(primary = primaryColor, secondary = secondaryColor)
        if (backgroundColor != null) base.copy(background = backgroundColor) else base
      }
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
