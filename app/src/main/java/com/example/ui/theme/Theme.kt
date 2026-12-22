package com.example.ui.theme

import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.core.content.edit

data class Appearance(val mode: Int = 0, val accent: Int = 0, val background: Int = 0) {
    @Composable
    fun isDark(): Boolean = when (mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }

    fun save(prefs: SharedPreferences) {
        prefs.edit {
            putInt("ui_mode", mode)
            putInt("solid_color_index", accent)
            putInt("bg_color_index", background)
        }
    }

    companion object {
        fun load(prefs: SharedPreferences) = Appearance(
            prefs.getInt("ui_mode", 0).takeIf { it in 0..2 } ?: 0,
            prefs.getInt("solid_color_index", 0).takeIf { it in accents.indices } ?: 0,
            prefs.getInt("bg_color_index", 0).takeIf { it in backgrounds.indices } ?: 0
        )
    }
}

@Composable
fun MyApplicationTheme(
    appearance: Appearance = Appearance(),
    darkTheme: Boolean = appearance.isDark(),
    content: @Composable () -> Unit
) {
    val scheme = remember(appearance, darkTheme) {
        val accent = accents[appearance.accent].color(darkTheme)
        val surface = if (darkTheme) Color(0xFF1B2638) else Color.White
        val ink = if (darkTheme) Color(0xFFF2F6FF) else Color(0xFF14243B)
        val tinted = lerp(surface, accent, if (darkTheme) .17f else .10f)
        val base = if (darkTheme) darkColorScheme() else lightColorScheme()
        base.copy(
            primary = accent,
            onPrimary = if (darkTheme) Color(0xFF101D2E) else Color.White,
            primaryContainer = tinted,
            onPrimaryContainer = accent,
            secondary = accent,
            secondaryContainer = tinted,
            onSecondaryContainer = accent,
            background = backgrounds[appearance.background].color(darkTheme),
            onBackground = ink,
            surface = surface,
            onSurface = ink,
            surfaceVariant = lerp(surface, ink, .065f),
            onSurfaceVariant = if (darkTheme) Color(0xFFB7C5D9) else Color(0xFF54657D),
            outlineVariant = lerp(surface, ink, .13f),
            surfaceContainer = surface,
            surfaceContainerHigh = surface
        )
    }
    MaterialTheme(colorScheme = scheme, typography = Typography, content = content)
}
