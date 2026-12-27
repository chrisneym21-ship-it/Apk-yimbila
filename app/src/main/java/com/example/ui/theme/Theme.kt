package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalRefrainAccent = compositionLocalOf { RefrainGoldLight }
val LocalActiveThemePreset = compositionLocalOf { AppThemePreset.SANCTUAIRE }

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 260)
    return target.copy(
        primary = animateColorAsState(target.primary, spec, label = "c_primary").value,
        onPrimary = animateColorAsState(target.onPrimary, spec, label = "c_onPrimary").value,
        primaryContainer = animateColorAsState(target.primaryContainer, spec, label = "c_primaryContainer").value,
        onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, spec, label = "c_onPrimaryContainer").value,
        secondary = animateColorAsState(target.secondary, spec, label = "c_secondary").value,
        onSecondary = animateColorAsState(target.onSecondary, spec, label = "c_onSecondary").value,
        secondaryContainer = animateColorAsState(target.secondaryContainer, spec, label = "c_secondaryContainer").value,
        onSecondaryContainer = animateColorAsState(target.onSecondaryContainer, spec, label = "c_onSecondaryContainer").value,
        tertiary = animateColorAsState(target.tertiary, spec, label = "c_tertiary").value,
        onTertiary = animateColorAsState(target.onTertiary, spec, label = "c_onTertiary").value,
        tertiaryContainer = animateColorAsState(target.tertiaryContainer, spec, label = "c_tertiaryContainer").value,
        onTertiaryContainer = animateColorAsState(target.onTertiaryContainer, spec, label = "c_onTertiaryContainer").value,
        background = animateColorAsState(target.background, spec, label = "c_background").value,
        onBackground = animateColorAsState(target.onBackground, spec, label = "c_onBackground").value,
        surface = animateColorAsState(target.surface, spec, label = "c_surface").value,
        onSurface = animateColorAsState(target.onSurface, spec, label = "c_onSurface").value,
        surfaceVariant = animateColorAsState(target.surfaceVariant, spec, label = "c_surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, spec, label = "c_onSurfaceVariant").value,
        surfaceContainerLowest = animateColorAsState(target.surfaceContainerLowest, spec, label = "c_scLowest").value,
        surfaceContainerLow = animateColorAsState(target.surfaceContainerLow, spec, label = "c_scLow").value,
        surfaceContainer = animateColorAsState(target.surfaceContainer, spec, label = "c_sc").value,
        surfaceContainerHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "c_scHigh").value,
        surfaceContainerHighest = animateColorAsState(target.surfaceContainerHighest, spec, label = "c_scHighest").value,
        outline = animateColorAsState(target.outline, spec, label = "c_outline").value,
        outlineVariant = animateColorAsState(target.outlineVariant, spec, label = "c_outlineVariant").value,
    )
}

@Composable
fun YimbilaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themePreset: AppThemePreset = AppThemePreset.SANCTUAIRE,
    readingFont: ReadingFont = ReadingFont.LORA,
    content: @Composable () -> Unit,
) {
    val targetScheme = themePreset.colorScheme(darkTheme)
    val colorScheme = animateColorScheme(targetScheme)
    val refrainAccent = animateColorAsState(
        targetValue = themePreset.refrainAccent(darkTheme),
        animationSpec = tween(durationMillis = 260),
        label = "c_refrainAccent",
    ).value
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
