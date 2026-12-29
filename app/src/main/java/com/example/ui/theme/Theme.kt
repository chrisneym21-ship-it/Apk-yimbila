package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalRefrainAccent = compositionLocalOf { RefrainGoldLight }
val LocalActiveThemePreset = compositionLocalOf { AppThemePreset.SANCTUAIRE }

@Composable
fun YimbilaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themePreset: AppThemePreset = AppThemePreset.SANCTUAIRE,
    readingFont: ReadingFont = ReadingFont.LORA,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(themePreset, darkTheme) {
        themePreset.colorScheme(darkTheme)
    }
    val refrainAccent = remember(themePreset, darkTheme) {
        themePreset.refrainAccent(darkTheme)
    }
    val typography = remember(readingFont) { buildAppTypography(readingFont) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalRefrainAccent provides refrainAccent,
        LocalActiveThemePreset provides themePreset,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
