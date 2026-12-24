package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = BlueprintTeal,
    onPrimary = Color.White,
    primaryContainer = BlueprintTealLight,
    onPrimaryContainer = BlueprintTealDark,
    secondary = TerracottaAccent,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    tertiary = ArchitecturalSage,
    onTertiary = Color.White,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = Color(0xFF133325),
    background = AlabasterCanvas,
    onBackground = SlateInk,
    surface = AlabasterCanvas,
    onSurface = SlateInk,
    surfaceVariant = LinenSurface,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = WarmPaper,
    surfaceContainerLow = Color(0xFFFBF8F2),
    surfaceContainer = LinenSurface,
    surfaceContainerHigh = LinenHigh,
    surfaceContainerHighest = LinenHighest,
    outline = Color(0xFFBDB4A5),
    outlineVariant = BlueprintHairline,
    error = SemanticError,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = CyanBlueprintDark,
    onPrimary = BlueprintTealDark,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = Color(0xFFC2ECFA),
    secondary = TerracottaDark,
    onSecondary = Color(0xFF471807),
    secondaryContainer = TerracottaContainerDark,
    onSecondaryContainer = Color(0xFFFFD8C8),
    tertiary = SageDark,
    onTertiary = Color(0xFF113525),
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = Color(0xFFBCE6D1),
    background = ObsidianCanvas,
    onBackground = PaperInkDark,
    surface = ObsidianCanvas,
    onSurface = PaperInkDark,
    surfaceVariant = ObsidianHigh,
    onSurfaceVariant = PaperMutedDark,
    surfaceContainerLowest = Color(0xFF0C1117),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianHigh,
    surfaceContainerHigh = Color(0xFF253241),
    surfaceContainerHighest = ObsidianHighest,
    outline = Color(0xFF475769),
    outlineVariant = BlueprintHairlineDark,
    error = SemanticErrorDark,
    onError = Color(0xFF690005),
)

@Composable
fun KHBuilderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KHBuilderTypography,
        shapes = KHBuilderShapes,
        content = content,
    )
}
