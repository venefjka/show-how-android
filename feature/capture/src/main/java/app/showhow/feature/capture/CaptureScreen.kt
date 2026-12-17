package app.showhow.feature.capture

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

internal enum class CameraStatus { Loading, Ready, Unavailable }

@Composable
fun CaptureScreen(
    onClose: () -> Unit,
    onApplied: (addedPhotos: Boolean) -> Unit,
    onGallery: () -> Unit,
    vm: CaptureViewModel = hiltViewModel(),
    onSeriesApplied: (app.showhow.data.repo.PhotoStepImport) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val windowView = LocalView.current
    val lifecycle = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val state by vm.state.collectAsStateWithLifecycle()
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    LifecycleResumeEffect(activity, windowView) {
        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val bars = activity?.let { WindowCompat.getInsetsController(it.window, windowView) }
        val wasLightStatus = bars?.isAppearanceLightStatusBars ?: false
        val wasLightNavigation = bars?.isAppearanceLightNavigationBars ?: false
        bars?.isAppearanceLightStatusBars = false
        bars?.isAppearanceLightNavigationBars = false
        onPauseOrDispose {
            bars?.isAppearanceLightStatusBars = wasLightStatus
            bars?.isAppearanceLightNavigationBars = wasLightNavigation
        }
    }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var front by rememberSaveable { mutableStateOf(false) }
    var flash by rememberSaveable { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var canSwitch by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var frozen by remember { mutableStateOf<Bitmap?>(null) }
    var cameraPausedForReview by remember { mutableStateOf(reviewing) }
    var awaitingCameraAfterReview by remember { mutableStateOf(reviewing) }
    val camera = remember(context) {
        val ratio = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .build()
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            previewResolutionSelector = ratio
            imageCaptureResolutionSelector = ratio
        }
    }
    val view = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var streaming by remember(view) { mutableStateOf(false) }
    DisposableEffect(view, lifecycle) {
        val observer = Observer<PreviewView.StreamState> { streaming = it == PreviewView.StreamState.STREAMING }
        view.previewStreamState.observe(lifecycle, observer)
        onDispose { view.previewStreamState.removeObserver(observer) }
    }

    DisposableEffect(granted, camera, lifecycle, front, retry, cameraPausedForReview) {
        var active = true
        var bound = false
        var observed: androidx.lifecycle.LiveData<CameraState>? = null
        val observer = Observer<CameraState> { cameraState ->
            failed = cameraState.error != null
            ready = cameraState.type == CameraState.Type.OPEN && !failed
        }
        ready = false
        if (granted && !cameraPausedForReview) {
            failed = false
            val initialization = camera.initializationFuture
            initialization.addListener({
                if (active) {
                    try {
                        initialization.get()
                        val rearAvailable = camera.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                        val frontAvailable = camera.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                        if (!rearAvailable && !frontAvailable) {
                            failed = true
                        } else {
                            val useFront = if (front) frontAvailable else !rearAvailable
                            camera.cameraSelector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                            camera.bindToLifecycle(lifecycle)
                            bound = true
                            view.controller = camera
                            canSwitch = rearAvailable && frontAvailable
                            hasFlash = camera.cameraInfo?.hasFlashUnit() == true
                            observed = camera.cameraInfo?.cameraState
                            observed?.observe(lifecycle, observer)
                        }
                    } catch (_: Exception) {
                        failed = true
                    }
                }
            }, executor)
        }
        onDispose {
            active = false
            observed?.removeObserver(observer)
            view.controller = null
            if (bound) camera.unbind()
        }
    }
    LaunchedEffect(camera, flash, hasFlash, ready) {
        if (ready) camera.imageCaptureFlashMode = if (flash && hasFlash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }
    // Camera OPEN is only the device state. Keep the still until PreviewView has a frame.
    val livePreview = granted && !cameraPausedForReview && ready && streaming
    val clearFrozen = !reviewing && !cameraPausedForReview && (!granted || failed || livePreview)
    LaunchedEffect(clearFrozen) {
        if (clearFrozen) {
            awaitingCameraAfterReview = false
            frozen = null
        }
    }
    LaunchedEffect(reviewing) {
        if (reviewing && !cameraPausedForReview) {
            if (frozen == null) {
                withFrameNanos { }
                frozen = view.bitmap
            }
            if (frozen != null) {
                // Present the still before detaching the live stream underneath it.
                withFrameNanos { }
                withFrameNanos { }
                streaming = false
                cameraPausedForReview = true
            }
        }
    }
    LaunchedEffect(state.ready, state.photos.isEmpty()) {
        if (state.ready && state.photos.isEmpty()) reviewing = false
    }
    BackHandler {
        if (reviewing) reviewing = false else vm.close(onClose)
    }

    val status = when {
        !granted || failed -> CameraStatus.Unavailable
        livePreview -> CameraStatus.Ready
        else -> CameraStatus.Loading
    }
    CaptureContent(
        state = state,
        status = status,
        reviewing = reviewing && (!state.ready || state.photos.isNotEmpty()),
        resumingPreview = awaitingCameraAfterReview && !clearFrozen,
        canSwitch = canSwitch,
        hasFlash = hasFlash,
        flash = flash && hasFlash,
        onClose = { vm.close(onClose) },
        onDone = { vm.confirm(onApplied, onSeriesApplied) },
        onRetry = {
            granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            retry++
        },
        onGallery = { vm.close(onGallery) },
        onShutter = {
            vm.capture { output, complete ->
                camera.takePicture(
                    ImageCapture.OutputFileOptions.Builder(output).build(), executor,
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) = complete(true)
                        override fun onError(exception: ImageCaptureException) = complete(false)
                    },
                )
            }
        },
        onFlash = { flash = !flash },
        onSwitch = { front = !front; flash = false },
        onReview = {
            frozen = view.bitmap
            awaitingCameraAfterReview = true
            reviewing = true
        },
        onResume = { reviewing = false },
        onReviewClosed = { cameraPausedForReview = false },
        onRemove = vm::remove,
        onDismissError = vm::dismissError,
        frozenPreview = {
            frozen?.takeUnless { clearFrozen }?.let { bitmap ->
                val still = remember(bitmap) { bitmap.asImageBitmap() }
                // A bounded blur samples the edge pixels of the still across the full viewfinder.
                Image(
                    still, null,
                    Modifier.fillMaxSize().blur(22.dp),
                    contentScale = ContentScale.Crop,
                )
            }
        },
        preview = {
            if (granted) {
                AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
            }
        },
    )
}
