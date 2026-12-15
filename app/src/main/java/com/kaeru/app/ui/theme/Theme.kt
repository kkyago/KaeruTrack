package com.kaeru.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme

val DefaultThemeColor = Color(0xFF006C4C)

enum class KaeruPaletteStyle {
    TONAL_SPOT,
    VIBRANT,
    EXPRESSIVE,
    RAINBOW,
    FRUIT_SALAD,
    MONOCHROME,
    NEUTRAL,
    CONTENT;

    fun toMaterialKolor(): PaletteStyle = when (this) {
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

@Composable
fun KaeruTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    seedColor: Color? = null,
    paletteStyle: KaeruPaletteStyle = KaeruPaletteStyle.TONAL_SPOT,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val systemScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    val themeColor = seedColor ?: DefaultThemeColor
    val resolvedStyle = paletteStyle.toMaterialKolor()
    // TonalSpot with the default color follows the system wallpaper theme instead of a palette generated from green.
    val useSystemDynamicColor =
        themeColor == DefaultThemeColor &&
            resolvedStyle == PaletteStyle.TonalSpot &&
            systemScheme != null

    // Other styles must still start from the wallpaper color when the user did not pick one.
    val effectiveSeed = if (themeColor == DefaultThemeColor && systemScheme != null) {
        systemScheme.primary
    } else {
        themeColor
    }
    val baseColorScheme = if (useSystemDynamicColor) {
        systemScheme!!
    } else {
        rememberDynamicColorScheme(
            seedColor = effectiveSeed,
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