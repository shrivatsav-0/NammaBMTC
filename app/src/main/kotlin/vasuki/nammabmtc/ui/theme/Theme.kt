package vasuki.nammabmtc.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode {
    System,
    Light,
    Dark
}

val LocalNammaColors = staticCompositionLocalOf { DarkNammaColors }
val LocalNammaTypography = staticCompositionLocalOf { DefaultNammaTypography }

object NammaTheme {
    val colors: NammaColors
        @Composable
        @ReadOnlyComposable
        get() = LocalNammaColors.current

    val typography: NammaTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalNammaTypography.current
}

private fun NammaColors.toMaterialColorScheme(): ColorScheme = if (isDark) {
    darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = surface2,
        onPrimaryContainer = text,
        secondary = muted,
        onSecondary = ink,
        secondaryContainer = surface2,
        onSecondaryContainer = text,
        tertiary = accentText,
        onTertiary = ink,
        background = ink,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surface2,
        onSurfaceVariant = muted,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = ink,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = navActive,
        outline = border,
        outlineVariant = borderStrong,
        error = text,
        onError = ink,
        errorContainer = surface2,
        onErrorContainer = text
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = surface2,
        onPrimaryContainer = text,
        secondary = muted,
        onSecondary = ink,
        secondaryContainer = surface2,
        onSecondaryContainer = text,
        tertiary = accentText,
        onTertiary = ink,
        background = ink,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surface2,
        onSurfaceVariant = muted,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = ink,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = navActive,
        outline = border,
        outlineVariant = borderStrong,
        error = text,
        onError = ink,
        errorContainer = surface2,
        onErrorContainer = text
    )
}

@Composable
fun NammaBmtcTheme(
    themeMode: ThemeMode = ThemeMode.Dark,
    @Suppress("UNUSED_PARAMETER")
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

    val nammaColors = if (darkTheme) DarkNammaColors else LightNammaColors
    val nammaTypography = DefaultNammaTypography
    val colorScheme = nammaColors.toMaterialColorScheme()
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalNammaColors provides nammaColors,
        LocalNammaTypography provides nammaTypography
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
