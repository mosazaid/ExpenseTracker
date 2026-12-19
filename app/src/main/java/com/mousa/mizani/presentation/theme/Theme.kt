package com.mousa.mizani.presentation.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.mousa.mizani.data.preferences.ThemePalette

fun buildThemeColorScheme(darkTheme: Boolean, palette: ThemePalette): ColorScheme {
    return when (palette) {
        ThemePalette.EMERALD -> if (darkTheme) EmeraldDarkColorScheme else EmeraldLightColorScheme
        ThemePalette.BLUE_GOLD -> if (darkTheme) BlueGoldDarkColorScheme else BlueGoldLightColorScheme
        ThemePalette.WARM_EARTH -> if (darkTheme) WarmEarthDarkColorScheme else WarmEarthLightColorScheme
        ThemePalette.SLATE_TEAL -> if (darkTheme) SlateTealDarkColorScheme else SlateTealLightColorScheme
        ThemePalette.AMETHYST_VIOLET -> if (darkTheme) AmethystDarkColorScheme else AmethystLightColorScheme
        ThemePalette.CRIMSON_BURGUNDY -> if (darkTheme) CrimsonDarkColorScheme else CrimsonLightColorScheme
        ThemePalette.MIDNIGHT_OCEAN -> if (darkTheme) MidnightDarkColorScheme else MidnightLightColorScheme
        ThemePalette.FOREST_MINT -> if (darkTheme) ForestDarkColorScheme else ForestLightColorScheme
        ThemePalette.ROSE_GOLD -> if (darkTheme) RoseGoldDarkColorScheme else RoseGoldLightColorScheme
        ThemePalette.OBSIDIAN_GOLD -> if (darkTheme) ObsidianDarkColorScheme else ObsidianLightColorScheme
        ThemePalette.NORDIC_FROST -> if (darkTheme) NordicDarkColorScheme else NordicLightColorScheme
        ThemePalette.ESPRESSO_MOCHA -> if (darkTheme) EspressoDarkColorScheme else EspressoLightColorScheme
    }
}

@Composable
fun MizaniTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.EMERALD,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> buildThemeColorScheme(darkTheme = darkTheme, palette = palette)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.surface.toArgb()
            window.navigationBarColor = colorScheme.surface.toArgb()
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
