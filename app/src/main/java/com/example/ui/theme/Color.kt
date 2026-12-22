package com.example.ui.theme

import androidx.compose.ui.graphics.Color

data class Swatch(val name: String, val light: Color, val dark: Color) {
    fun color(darkMode: Boolean) = if (darkMode) dark else light
}

// Keep the indices stable: they are the values stored by previous versions.
val accents = listOf(
    Swatch("蔚藍海", Color(0xFF245BA0), Color(0xFFACD0FF)),
    Swatch("蜜桃橘", Color(0xFFB1442C), Color(0xFFFFB59E)),
    Swatch("晴空綠", Color(0xFF206C50), Color(0xFF90DCBB)),
    Swatch("薰衣草", Color(0xFF6747A5), Color(0xFFD1B9FF)),
    Swatch("煙燻灰", Color(0xFF42556A), Color(0xFFBFD1E4))
)

val backgrounds = listOf(
    Swatch("預設藍灰", Color(0xFFF3F6FB), Color(0xFF0F172A)),
    Swatch("極簡純粹", Color.White, Color(0xFF0A0A0A)),
    Swatch("溫暖杏色", Color(0xFFFAF6EE), Color(0xFF1C1A17)),
    Swatch("雅緻粉櫻", Color(0xFFFFF0F5), Color(0xFF1E121E)),
    Swatch("清新薄荷", Color(0xFFF2F9F3), Color(0xFF0E1A11)),
    Swatch("靜謐冰藍", Color(0xFFF0F5FA), Color(0xFF0B132B))
)
