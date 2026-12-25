package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val KhDarkColors = darkColorScheme(
    primary = KhSilverAccent,
    onPrimary = KhSilverInk,
    primaryContainer = KhSilverContainer,
    onPrimaryContainer = KhTextPrimary,
    secondary = KhSage,
    onSecondary = KhSageInk,
    secondaryContainer = KhSageContainer,
    onSecondaryContainer = KhSage,
    tertiary = KhInfo,
    onTertiary = KhSilverInk,
    tertiaryContainer = KhInfoContainer,
    onTertiaryContainer = KhInfo,
    background = KhObsidianBg,
    onBackground = KhTextPrimary,
    surface = KhObsidianBg,
    onSurface = KhTextPrimary,
    surfaceVariant = KhSurfaceElevated,
    onSurfaceVariant = KhTextSecondary,
    surfaceContainerLowest = KhObsidianBg,
    surfaceContainerLow = KhSurface,
    surfaceContainer = KhSurface,
    surfaceContainerHigh = KhSurfaceElevated,
    surfaceContainerHighest = KhSurfaceHighest,
    outline = KhBorderStrong,
    outlineVariant = KhBorder,
    error = KhDanger,
    onError = KhSilverInk,
    errorContainer = KhDangerContainer,
    onErrorContainer = KhDanger,
)

@Composable
fun KHEngenhariaTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = KhDarkColors,
        typography = KHEngenhariaTypography,
        shapes = KHBuilderShapes,
        content = content,
    )
}

@Composable
fun KHBuilderTheme(
    content: @Composable () -> Unit,
) {
    KHEngenhariaTheme(content = content)
}
