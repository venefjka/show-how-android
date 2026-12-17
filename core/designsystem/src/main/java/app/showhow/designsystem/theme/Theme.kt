package app.showhow.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** Theme setting from S10: system, light or dark. */
enum class ThemeMode { System, Light, Dark }

@Composable
fun ShowHowTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val colors = if (dark) DarkColors else LightColors
    // Material 3 components that stay in use (ripple, text selection, dialogs) read these.
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accentPrimary, onPrimary = colors.textOnAccent,
            background = colors.bgCanvas, onBackground = colors.textPrimary,
            surface = colors.bgSurface, onSurface = colors.textPrimary,
            onSurfaceVariant = colors.textSecondary, outline = colors.borderOutline,
            outlineVariant = colors.borderDivider, error = colors.statusError, scrim = colors.bgScrim,
        )
    } else {
        lightColorScheme(
            primary = colors.accentPrimary, onPrimary = colors.textOnAccent,
            background = colors.bgCanvas, onBackground = colors.textPrimary,
            surface = colors.bgSurface, onSurface = colors.textPrimary,
            onSurfaceVariant = colors.textSecondary, outline = colors.borderOutline,
            outlineVariant = colors.borderDivider, error = colors.statusError, scrim = colors.bgScrim,
        )
    }
    val type = ShowHowTypography()
    CompositionLocalProvider(LocalShowHowColors provides colors, LocalShowHowTypography provides type) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Access point: `ShowHow.colors`, `ShowHow.type`. */
object ShowHow {
    val colors: ShowHowColors @Composable @ReadOnlyComposable get() = LocalShowHowColors.current
    val type: ShowHowTypography @Composable @ReadOnlyComposable get() = LocalShowHowTypography.current
}
