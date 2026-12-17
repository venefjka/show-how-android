package app.showhow

import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import app.showhow.model.ThemePreference
import androidx.activity.compose.LocalActivity
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import app.showhow.navigation.ShowHowNavHost

@Composable
fun ShowHowApp(vm: AppViewModel, launchedAt: Long, splashVisible: Boolean = false) {
    val pref by vm.theme.collectAsStateWithLifecycle()
    val start by vm.start.collectAsStateWithLifecycle()
    // Keep the back stack's saveable state available even while startup is still loading.
    val nav = rememberNavController()
    val themeMode = when (pref) {
        null, ThemePreference.SYSTEM -> ThemeMode.System
        ThemePreference.LIGHT -> ThemeMode.Light
        ThemePreference.DARK -> ThemeMode.Dark
    }
    ShowHowTheme(themeMode) {
        val dark = ShowHow.colors.isDark
        val activity = LocalActivity.current as? ComponentActivity
        val loading = start == null
        LaunchedEffect(activity, dark, loading) {
            val transparent = android.graphics.Color.TRANSPARENT
            // S00 is coral in light: white status icons there too.
            val bars = if (dark || loading) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
            activity?.enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        }
        // The loading screen gives way with a 300 ms fade (prototype m-splash).
        Crossfade(start, animationSpec = tween(300), label = "start") { first ->
            if (first == null) {
                LoadingScreen(launchedAt, animate = !splashVisible)
            } else {
                ShowHowNavHost(
                    nav = nav,
                    startOnboarding = first == StartScreen.ONBOARDING,
                    themeMode = themeMode,
                    onThemeMode = { mode, onFailure ->
                        vm.setTheme(when (mode) {
                            ThemeMode.System -> ThemePreference.SYSTEM
                            ThemeMode.Light -> ThemePreference.LIGHT
                            ThemeMode.Dark -> ThemePreference.DARK
                        }, onFailure)
                    },
                )
            }
        }
    }
}
