package app.showhow.feature.constructor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
internal fun rememberSeriesCameraRequest(
    onGranted: (Insertion) -> Unit,
    onDenied: () -> Unit,
): (Insertion) -> Unit {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf(false) }
    var anchor by rememberSaveable { mutableStateOf<String?>(null) }
    var before by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (pending) {
            pending = false
            if (allowed) onGranted(Insertion(anchor, before)) else onDenied()
        }
    }
    return { position ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            onGranted(position)
        } else if (!pending) {
            anchor = position.anchorId
            before = position.before
            pending = true
            launcher.launch(Manifest.permission.CAMERA)
        }
    }
}
