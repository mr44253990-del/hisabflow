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
    tertiary: Color = secondary,
    onPrimary: Color = Color.White,
    onBackground: Color = if (dark) Color(0xFFF2F2F7) else Color(0xFF14141A),
    onSurface: Color = if (dark) Color(0xFFF2F2F7) else Color(0xFF14141A)
) = if (dark) {
    darkColorScheme(
        primary = primary, secondary = secondary, tertiary = tertiary,
        background = background, surface = surface,
        onPrimary = onPrimary, onBackground = onBackground, onSurface = onSurface
    )
} else {
    lightColorScheme(
        primary = primary, secondary = secondary, tertiary = tertiary,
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
    ),
    AppTheme(
        "Aurora",
        light = scheme(
            false, Color(0xFF00897B), Color(0xFF7C4DFF), Color(0xFFEFFAF6), Color.White,
            tertiary = Color(0xFF00ACC1)
        ),
        dark = scheme(
            true, Color(0xFF4DB6AC), Color(0xFFB39DDB), Color(0xFF06131A), Color(0xFF0E2230),
            tertiary = Color(0xFF4DD0E1)
        ),
        accent = Color(0xFF00BFA5)
    ),
    AppTheme(
        "Rose Gold",
        light = scheme(
            false, Color(0xFFB76E79), Color(0xFFD8A0A8), Color(0xFFFDF6F3), Color.White,
            tertiary = Color(0xFFF2A65A)
        ),
        dark = scheme(
            true, Color(0xFFE8A0A8), Color(0xFFD8A0A8), Color(0xFF1C1214), Color(0xFF2A1A1E),
            tertiary = Color(0xFFFFC08A)
        ),
        accent = Color(0xFFB76E79)
    ),
    AppTheme(
        "Midnight Neon",
        light = scheme(
            false, Color(0xFF0097A7), Color(0xFFD81B60), Color(0xFFEFFAFC), Color.White,
            tertiary = Color(0xFF7C4DFF)
        ),
        dark = scheme(
            true, Color(0xFF00E5FF), Color(0xFFFF2E9A), Color(0xFF050510), Color(0xFF0E0E22),
            tertiary = Color(0xFF9D86FF)
        ),
        accent = Color(0xFF00E5FF)
    ),
    AppTheme(
        "Candy Pop",
        light = scheme(
            false, Color(0xFFEC407A), Color(0xFFFFB300), Color(0xFFFFF5FA), Color.White,
            tertiary = Color(0xFF7C5CFF)
        ),
        dark = scheme(
            true, Color(0xFFFF7AC0), Color(0xFFFFD54F), Color(0xFF1A0A18), Color(0xFF2B1226),
            tertiary = Color(0xFFB39DDB)
        ),
        accent = Color(0xFFFF5CA8)
    ),
    AppTheme(
        "Lime Zest",
        light = scheme(
            false, Color(0xFF689F38), Color(0xFF00897B), Color(0xFFF6FBEE), Color.White,
            tertiary = Color(0xFFF9A825)
        ),
        dark = scheme(
            true, Color(0xFFAED581), Color(0xFF4DB6AC), Color(0xFF0D1408), Color(0xFF1A2412),
            tertiary = Color(0xFFFFD600)
        ),
        accent = Color(0xFF8BC34A)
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
