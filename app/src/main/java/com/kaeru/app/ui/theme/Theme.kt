package com.kaeru.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.rememberDynamicColorScheme

val DefaultThemeColor = Color(0xFF006C4C)

enum class KaeruPaletteStyle {
    DYNAMIC,
    TONAL_SPOT,
    VIBRANT,
    EXPRESSIVE,
    RAINBOW,
    FRUIT_SALAD,
    MONOCHROME,
    NEUTRAL,
    CONTENT;

    fun toMaterialKolor(seedColor: Color): PaletteStyle = when (this) {
        DYNAMIC -> dynamicPaletteStyle(seedColor)
        TONAL_SPOT -> PaletteStyle.TonalSpot
        VIBRANT -> PaletteStyle.Vibrant
        EXPRESSIVE -> PaletteStyle.Expressive
        RAINBOW -> PaletteStyle.Rainbow
        FRUIT_SALAD -> PaletteStyle.FruitSalad
        MONOCHROME -> PaletteStyle.Monochrome
        NEUTRAL -> PaletteStyle.Neutral
        CONTENT -> PaletteStyle.Content
    }
}

// Metrolist's DYNAMIC style picks a palette from the seed's chroma (its artwork seed);
// KaeruTrack has no artwork, so the selected seed plays that role.
private fun dynamicPaletteStyle(seedColor: Color): PaletteStyle {
    val chroma = Hct.fromInt(seedColor.toArgb()).chroma
    return when {
        chroma < 24.0 -> PaletteStyle.Neutral
        chroma < 48.0 -> PaletteStyle.TonalSpot
        else -> PaletteStyle.Vibrant
    }
}

@Composable
fun KaeruTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    seedColor: Color? = null,
    paletteStyle: KaeruPaletteStyle = KaeruPaletteStyle.TONAL_SPOT,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val themeColor = seedColor ?: DefaultThemeColor
    // With no custom color selected, Metrolist resolves DYNAMIC to TonalSpot (it has no artwork seed here).
    val resolvedStyle = if (themeColor == DefaultThemeColor && paletteStyle == KaeruPaletteStyle.DYNAMIC) {
        PaletteStyle.TonalSpot
    } else {
        paletteStyle.toMaterialKolor(themeColor)
    }
    // TonalSpot with the default color is the system wallpaper theme, not a palette generated from green.
    val useSystemDynamicColor =
        themeColor == DefaultThemeColor &&
            resolvedStyle == PaletteStyle.TonalSpot &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseColorScheme = if (useSystemDynamicColor) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        rememberDynamicColorScheme(
            seedColor = themeColor,
            isDark = darkTheme,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
            style = resolvedStyle
        )
    }

    val colorScheme = remember(baseColorScheme, pureBlack, darkTheme) {
        if (darkTheme && pureBlack) {
            baseColorScheme.pureBlack(true)
        } else {
            baseColorScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

fun ColorScheme.pureBlack(apply: Boolean) =
    if (apply) copy(
        surface = Color.Black,
        background = Color.Black,
        surfaceContainer = Color.Black,
        surfaceContainerLowest = Color.Black
    ) else this