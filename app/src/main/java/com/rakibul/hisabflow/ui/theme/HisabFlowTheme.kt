package com.rakibul.hisabflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** One named theme: a light scheme, a dark scheme and an accent colour. */
data class AppTheme(
    val name: String,
    val light: androidx.compose.material3.ColorScheme,
    val dark: androidx.compose.material3.ColorScheme,
    val accent: Color
)

private fun scheme(
    dark: Boolean,
    primary: Color,
    secondary: Color,
    background: Color,
    surface: Color,
    onPrimary: Color = Color.White,
    onBackground: Color = if (dark) Color(0xFFF2F2F7) else Color(0xFF14141A),
    onSurface: Color = if (dark) Color(0xFFF2F2F7) else Color(0xFF14141A)
) = if (dark) {
    darkColorScheme(
        primary = primary, secondary = secondary, tertiary = secondary,
        background = background, surface = surface,
        onPrimary = onPrimary, onBackground = onBackground, onSurface = onSurface
    )
} else {
    lightColorScheme(
        primary = primary, secondary = secondary, tertiary = secondary,
        background = background, surface = surface,
        onPrimary = onPrimary, onBackground = onBackground, onSurface = onSurface
    )
}

val AppThemes: List<AppTheme> = listOf(
    AppTheme(
        "Midnight Black",
        light = scheme(false, Color(0xFF7C5CFF), Color(0xFF00C2A8), Color(0xFFF7F7FA), Color.White),
        dark = scheme(true, Color(0xFF9D86FF), Color(0xFF2DD4BF), Color(0xFF0B0B12), Color(0xFF16161F)),
        accent = Color(0xFF7C5CFF)
    ),
    AppTheme(
        "Obsidian Dark",
        light = scheme(false, Color(0xFF3D5AFE), Color(0xFF00B8D4), Color(0xFFF5F6F8), Color.White),
        dark = scheme(true, Color(0xFF7C93FF), Color(0xFF26C6DA), Color(0xFF101014), Color(0xFF1B1B21)),
        accent = Color(0xFF3D5AFE)
    ),
    AppTheme(
        "Ocean Blue",
        light = scheme(false, Color(0xFF0277BD), Color(0xFF00ACC1), Color(0xFFEFF7FB), Color.White),
        dark = scheme(true, Color(0xFF4FC3F7), Color(0xFF26C6DA), Color(0xFF071826), Color(0xFF0E2A3D)),
        accent = Color(0xFF0288D1)
    ),
    AppTheme(
        "Emerald Green",
        light = scheme(false, Color(0xFF00897B), Color(0xFF7CB342), Color(0xFFEFF8F3), Color.White),
        dark = scheme(true, Color(0xFF4DB6AC), Color(0xFF9CCC65), Color(0xFF07120F), Color(0xFF0F2420)),
        accent = Color(0xFF009688)
    ),
    AppTheme(
        "Purple Nebula",
        light = scheme(false, Color(0xFF8E24AA), Color(0xFFEC407A), Color(0xFFF9EFFB), Color.White),
        dark = scheme(true, Color(0xFFCE93D8), Color(0xFFF48FB1), Color(0xFF160A1D), Color(0xFF241231)),
        accent = Color(0xFF9C27B0)
    ),
    AppTheme(
        "Sunset Gradient",
        light = scheme(false, Color(0xFFE65100), Color(0xFFFFB300), Color(0xFFFFF6EF), Color.White),
        dark = scheme(true, Color(0xFFFFA726), Color(0xFFFFD54F), Color(0xFF1D0F05), Color(0xFF2E1A0A)),
        accent = Color(0xFFFF6D00)
    ),
    AppTheme(
        "Arctic Light",
        light = scheme(false, Color(0xFF00695C), Color(0xFF5C6BC0), Color(0xFFF4FAF9), Color.White),
        dark = scheme(true, Color(0xFF80CBC4), Color(0xFF9FA8DA), Color(0xFF0B1216), Color(0xFF151F24)),
        accent = Color(0xFF00897B)
    ),
    AppTheme(
        "Pure White",
        light = scheme(false, Color(0xFF212121), Color(0xFF757575), Color(0xFFFFFFFF), Color(0xFFF5F5F5)),
        dark = scheme(true, Color(0xFFE0E0E0), Color(0xFF9E9E9E), Color(0xFF121212), Color(0xFF1E1E1E)),
        accent = Color(0xFF212121)
    )
)

fun themeByName(name: String): AppTheme =
    AppThemes.firstOrNull { it.name == name } ?: AppThemes.first()

@Composable
fun HisabFlowTheme(
    themeName: String = "Midnight Black",
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val theme = themeByName(themeName)
    val colors = if (darkTheme) theme.dark else theme.light
    MaterialTheme(colorScheme = colors, content = content)
}
