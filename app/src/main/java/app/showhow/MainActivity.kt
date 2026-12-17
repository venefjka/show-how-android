package app.showhow

import android.animation.ValueAnimator
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val app: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val launchedAt = SystemClock.uptimeMillis()
        val splash = installSplashScreen()
        val splashVisible = mutableStateOf(true)
        super.onCreate(savedInstanceState)
        val minimumMs = if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            intent.getLongExtra("debugSlowStartMs", debugLaunchMode.minimumMs)
        } else 0L
        val playUnfold = savedInstanceState == null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ValueAnimator.areAnimatorsEnabled()
        app.initialize(launchedAt, minimumMs)
        splash.setKeepOnScreenCondition {
            keepSystemSplash(SystemClock.uptimeMillis() - launchedAt, app.start.value != null, playUnfold)
        }
        splash.setOnExitAnimationListener { provider ->
            splashVisible.value = false
            provider.remove()
        }
        enableEdgeToEdge()
        setContent { ShowHowApp(app, launchedAt, splashVisible.value) }
    }

    internal var debugLaunchMode: DebugLaunchMode
        get() {
            val saved = getPreferences(MODE_PRIVATE).getString("debugLaunchMode", null)
            return DebugLaunchMode.entries.firstOrNull { it.name == saved } ?: DebugLaunchMode.FAST
        }
        set(value) {
            getPreferences(MODE_PRIVATE).edit().putString("debugLaunchMode", value.name).apply()
    }
}

// Match the animated launch icon's 800 ms timeline. Longer startup moves to the loading screen.
internal fun keepSystemSplash(elapsedMs: Long, libraryReady: Boolean, playUnfold: Boolean): Boolean =
    (playUnfold && elapsedMs < 800L) || (!libraryReady && elapsedMs < 1000L)
