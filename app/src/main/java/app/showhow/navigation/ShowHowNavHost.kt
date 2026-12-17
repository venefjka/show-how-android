package app.showhow.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import app.showhow.DebugLaunchMode
import app.showhow.MainActivity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.content.pm.ApplicationInfo
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.toRoute
import app.showhow.feature.library.LibraryScreen
import app.showhow.feature.capture.CaptureScreen
import app.showhow.feature.constructor.ConstructorScreen
import app.showhow.feature.reader.ReaderScreen
import app.showhow.feature.pdf.PdfPreview
import app.showhow.feature.settings.LicenseScreen
import app.showhow.feature.settings.LicensesScreen
import app.showhow.feature.settings.PrivacyScreen
import app.showhow.feature.settings.SettingsScreen
import app.showhow.feature.onboarding.OnboardingScreen
import app.showhow.feature.step.StepEditorScreen
import app.showhow.feature.step.StepCameraResult
import app.showhow.feature.photoeditor.PhotoEditorScreen
import androidx.navigation.NavDestination.Companion.hasRoute
import app.showhow.model.GuideStatus
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavHostController
import app.showhow.designsystem.component.ComponentGallery as Gallery
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.SettingsPage
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.component.TextAction
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.ThemeMode

@Composable
fun ShowHowNavHost(
    nav: NavHostController,
    startOnboarding: Boolean,
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode, onFailure: () -> Unit) -> Unit,
) {
    val debuggable = LocalContext.current.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    NavHost(nav, startDestination = if (startOnboarding) Onboarding() else Library) {
        composable<Library> {
            var pdfGuide by rememberSaveable { mutableStateOf<String?>(null) }
            LibraryScreen(
                onOpenGuide = { g ->
                    if (g.status == GuideStatus.DRAFT && g.stepCount == 0) nav.navigate(Constructor(g.id))
                    else nav.navigate(Reader(g.id))
                },
                onCreated = { id -> nav.navigate(Constructor(id)) },
                onSettings = { nav.navigate(Settings) },
                onExport = { pdfGuide = it },
            )
            pdfGuide?.let { PdfPreview(it, onClose = { pdfGuide = null }) }
        }
        composable<Onboarding> { entry ->
            val replay = entry.toRoute<Onboarding>().replay
            OnboardingScreen(replay, onDone = {
                if (replay) nav.popBackStack()
                else nav.navigate(Library) { popUpTo<Onboarding> { inclusive = true } }
            })
        }
        composable<Capture> { entry ->
            val route = entry.toRoute<Capture>()
            fun returnToStep(result: StepCameraResult? = null) {
                if (result != null) nav.previousBackStackEntry?.savedStateHandle?.set(CameraResultKey, result.name)
                nav.popBackStack()
            }
            CaptureScreen(
                onClose = { returnToStep() },
                onApplied = { added -> returnToStep(StepCameraResult.PhotosAdded.takeIf { added }) },
                onGallery = {
                    if (route.stepId == null) {
                        nav.previousBackStackEntry?.savedStateHandle?.set(ConstructorGalleryKey, true)
                        nav.popBackStack()
                    } else returnToStep(StepCameraResult.OpenGallery)
                },
                onSeriesApplied = { result ->
                    nav.previousBackStackEntry?.savedStateHandle?.apply {
                        set(ConstructorCaptureFailedKey, result.failed)
                        set(ConstructorCaptureKey, ArrayList(result.ids))
                    }
                    nav.popBackStack()
                },
            )
        }
        composable<Constructor> { entry ->
            val id = entry.toRoute<Constructor>().guideId
            var showPdf by rememberSaveable { mutableStateOf(false) }
            val shots by entry.savedStateHandle.getStateFlow<ArrayList<String>?>(ConstructorCaptureKey, null).collectAsStateWithLifecycle()
            val openGallery by entry.savedStateHandle.getStateFlow(ConstructorGalleryKey, false).collectAsStateWithLifecycle()
            ConstructorScreen(
                onBack = { nav.popBackStack() },
                onOpenStep = { stepId ->
                    nav.navigate(StepEditor(id, stepId = stepId, fromConstructor = true)) { launchSingleTop = true }
                },
                onNewStep = { anchor, before ->
                    nav.navigate(StepEditor(id, newStep = true, anchorId = anchor, before = before, fromConstructor = true))
                },
                onCapture = { anchor, before -> nav.navigate(Capture(id, anchorId = anchor, before = before)) },
                onPreview = { showPdf = true },
                onComplete = {
                    val reader = nav.previousBackStackEntry?.let { previous ->
                        previous.destination.hasRoute<Reader>() && previous.toRoute<Reader>().guideId == id
                    } == true
                    nav.navigate(Reader(id)) {
                        if (reader) popUpTo<Reader> { inclusive = true }
                        else popUpTo<Constructor> { inclusive = true }
                    }
                },
                capturedSteps = shots,
                failedCaptures = entry.savedStateHandle.get<Int>(ConstructorCaptureFailedKey) ?: 0,
                onCaptureConsumed = { entry.savedStateHandle.set<ArrayList<String>?>(ConstructorCaptureKey, null) },
                openGallery = openGallery,
                onGalleryConsumed = { entry.savedStateHandle[ConstructorGalleryKey] = false },
            )
            if (showPdf) PdfPreview(id, onClose = { showPdf = false })
        }
        composable<StepEditor> { entry ->
            val id = entry.toRoute<StepEditor>().guideId
            val cameraResult by entry.savedStateHandle.getStateFlow<String?>(CameraResultKey, null).collectAsStateWithLifecycle()
            StepEditorScreen(
                onLeave = { nav.popBackStack() },
                // «Все шаги»: return to the existing constructor or open it from a step opened elsewhere.
                onAllSteps = { removed ->
                    val previous = nav.previousBackStackEntry
                    when {
                        removed -> nav.popBackStack()
                        previous?.destination?.hasRoute<Constructor>() == true -> nav.popBackStack()
                        previous?.destination?.hasRoute<Reader>() == true && previous.toRoute<Reader>().guideId == id ->
                            nav.navigate(Constructor(id)) { popUpTo<Reader> { inclusive = true } }
                        else -> nav.navigate(Constructor(id)) { popUpTo<StepEditor> { inclusive = true } }
                    }
                },
                onCamera = { stepId -> nav.navigate(Capture(id, stepId)) { launchSingleTop = true } },
                onEditPhoto = { photoId -> nav.navigate(PhotoEditor(photoId)) { launchSingleTop = true } },
                cameraResult = cameraResult?.let(StepCameraResult::valueOf),
                onCameraResultConsumed = { entry.savedStateHandle.set<String?>(CameraResultKey, null) },
            )
        }
        composable<PhotoEditor> { entry ->
            PhotoEditorScreen(entry.toRoute<PhotoEditor>().photoId, onClose = { nav.popBackStack() })
        }
        composable<Reader> { entry ->
            val id = entry.toRoute<Reader>().guideId
            var showPdf by rememberSaveable { mutableStateOf(false) }
            ReaderScreen(
                onBack = { nav.popBackStack() },
                onPreview = { showPdf = true },
                onEditGuide = { nav.navigate(Constructor(id)) { popUpTo<Reader> { inclusive = true } } },
                onEditStep = { stepId -> nav.navigate(StepEditor(id, stepId = stepId)) },
            )
            if (showPdf) PdfPreview(id, onClose = { showPdf = false })
        }
        composable<Settings> {
            SettingsScreen(
                theme = themeMode,
                onTheme = onThemeMode,
                onBack = { nav.popBackStack() },
                onReplay = { nav.navigate(Onboarding(replay = true)) },
                onPrivacy = { nav.navigate(PrivacyPolicy) },
                onLicenses = { nav.navigate(Licenses) },
                onDebug = if (debuggable) ({ nav.navigate(DebugSettings) }) else null,
            )
        }
        composable<PrivacyPolicy> { PrivacyScreen { nav.popBackStack() } }
        composable<Licenses> {
            LicensesScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(LicenseDetails(it)) })
        }
        composable<LicenseDetails> { entry ->
            LicenseScreen(entry.toRoute<LicenseDetails>().id, onBack = { nav.popBackStack() })
        }
        if (debuggable) composable<DebugSettings> { DebugSettingsScreen(nav) }
        composable<RenderSpike> { app.showhow.spike.RenderSpikeScreen(onBack = { nav.popBackStack() }) }
        composable<ComponentGallery> {
            ScreenFrame("Компоненты", nav) { Gallery(Modifier.fillMaxWidth()) }
        }
    }
}

private const val CameraResultKey = "cameraResult"
private const val ConstructorCaptureKey = "constructorCapture"
private const val ConstructorCaptureFailedKey = "constructorCaptureFailed"
private const val ConstructorGalleryKey = "constructorGallery"

@Composable
private fun DebugSettingsScreen(nav: NavController) {
    SettingsPage("Дебаг-настройки", { nav.popBackStack() }) {
        val c = ShowHow.colors
        val dev: DevViewModel = hiltViewModel()
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            val activity = LocalActivity.current as? MainActivity
            if (activity != null) {
                var selected by remember(activity) { mutableStateOf(activity.debugLaunchMode) }
                Spacer(Modifier.height(24.dp))
                Text("Тест загрузки при следующем запуске", style = ShowHow.type.labelMedium, color = c.textPrimary)
                DebugLaunchMode.entries.forEach { option ->
                    val active = option == selected
                    TextAction(if (active) "● ${option.label}" else option.label, {
                        activity.debugLaunchMode = option
                        selected = option
                    }, color = if (active) c.textAccent else c.textPrimary)
                }
            }
            Spacer(Modifier.height(24.dp))
            TextAction("Заполнить примерами", { dev.seedSamples { nav.popBackStack<Library>(inclusive = false) } }, color = c.textAccent)
            listOf(
                "Компоненты" to ComponentGallery, "Спайк рендера" to RenderSpike,
            ).forEach { (label, route) -> TextAction(label, { nav.navigate(route) }, color = c.textPrimary) }
        }
    }
}

@Composable
private fun ScreenFrame(title: String, nav: NavController, content: @Composable () -> Unit) {
    val c = ShowHow.colors
    Column(Modifier.fillMaxSize().background(c.bgCanvas).statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RoundIconButton(ShIcons.Back, "Назад", { nav.popBackStack() })
            Text(title, style = ShowHow.type.labelLarge, color = c.textPrimary)
        }
        content()
    }
}
