package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DeveloperColors(
    val canvasInset: Color,
    val surfaceRaised: Color,
    val borderMuted: Color,
    val borderSubtle: Color,
    val textTertiary: Color,
    val success: Color,
    val successButton: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val violet: Color,
    val violetContainer: Color,
)

val LocalDeveloperColors = staticCompositionLocalOf {
    DeveloperColors(
        canvasInset = CanvasInset,
        surfaceRaised = SurfaceRaised,
        borderMuted = BorderMuted,
        borderSubtle = BorderSubtle,
        textTertiary = TextTertiary,
        success = EmeraldPrimary,
        successButton = EmeraldButton,
        successContainer = EmeraldContainer,
        onSuccessContainer = EmeraldOnContainer,
        info = CobaltSecondary,
        infoContainer = CobaltContainer,
        onInfoContainer = CobaltOnContainer,
        warning = AmberWarning,
        warningContainer = AmberContainer,
        onWarningContainer = AmberOnContainer,
        danger = CoralError,
        dangerContainer = CoralContainer,
        onDangerContainer = CoralOnContainer,
        violet = VioletAccent,
        violetContainer = VioletContainer,
    )
}

private val ApkUploaderDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF06210E),
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = CobaltSecondary,
    onSecondary = Color(0xFF041D38),
    secondaryContainer = CobaltContainer,
    onSecondaryContainer = CobaltOnContainer,
    tertiary = VioletAccent,
    onTertiary = Color(0xFF210F3D),
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = Color(0xFFDCC6FF),
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianBackground,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceHighest,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = CanvasInset,
    surfaceContainerLow = ObsidianBackground,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceRaised,
    surfaceContainerHighest = SurfaceOverlay,
    outline = BorderMuted,
    outlineVariant = BorderSubtle,
    error = CoralError,
    onError = Color(0xFF3A0808),
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun ApkUploaderTheme(
    content: @Composable () -> Unit,
) {
    val devColors = DeveloperColors(
        canvasInset = CanvasInset,
        surfaceRaised = SurfaceRaised,
        borderMuted = BorderMuted,
        borderSubtle = BorderSubtle,
        textTertiary = TextTertiary,
        success = EmeraldPrimary,
        successButton = EmeraldButton,
        successContainer = EmeraldContainer,
        onSuccessContainer = EmeraldOnContainer,
        info = CobaltSecondary,
        infoContainer = CobaltContainer,
        onInfoContainer = CobaltOnContainer,
        warning = AmberWarning,
        warningContainer = AmberContainer,
        onWarningContainer = AmberOnContainer,
        danger = CoralError,
        dangerContainer = CoralContainer,
        onDangerContainer = CoralOnContainer,
        violet = VioletAccent,
        violetContainer = VioletContainer,
    )

    CompositionLocalProvider(LocalDeveloperColors provides devColors) {
        MaterialTheme(
            colorScheme = ApkUploaderDarkColorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

object DevTheme {
    val colors: DeveloperColors
        @Composable get() = LocalDeveloperColors.current
}
