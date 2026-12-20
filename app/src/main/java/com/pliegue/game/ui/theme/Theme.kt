package com.pliegue.game.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.pliegue.game.R

@Immutable
data class Palette(
    val background: Color,
    val paper: Color,
    val flap: Color,
    val ink: Color,
    val crease: Color,
    val creaseFold: Color,
    val accent: Color,
    val stain: Color,
    val quiet: Color,
)

val LightPalette = Palette(
    background = Color(0xFFDCD4C5),
    paper = Color(0xFFF4F0E7),
    flap = Color(0xFFE8E0D0),
    ink = Color(0xFF1E1D1B),
    crease = Color(0xFFCBC3B4),
    creaseFold = Color(0xFFB9B0A0),
    accent = Color(0xFFD4532F),
    stain = Color(0xFF6B665E),
    quiet = Color(0xFF8A8479),
)

val DarkPalette = Palette(
    background = Color(0xFF121110),
    paper = Color(0xFF1B1A18),
    flap = Color(0xFF262421),
    ink = Color(0xFFEDE8DE),
    crease = Color(0xFF3A3732),
    creaseFold = Color(0xFF4A463F),
    accent = Color(0xFFE26B47),
    stain = Color(0xFF8C857A),
    quiet = Color(0xFF8F887C),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

object Fonts {
    val display = FontFamily(Font(R.font.inter_display_light, FontWeight.Light))
    val text = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
    )
}

@Composable
fun PliegueTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides if (dark) DarkPalette else LightPalette, content = content)
}
