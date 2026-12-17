package app.showhow.feature.photoeditor

import android.graphics.Bitmap
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.*
import app.showhow.render.EditObject
import app.showhow.render.NPoint
import app.showhow.render.PhotoRenderer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun PhotoEditorScreen(id: String, onClose: () -> Unit, viewModel: PhotoEditorViewModel = hiltViewModel()) {
    val activity = LocalActivity.current
    val view = LocalView.current
    LifecycleResumeEffect(activity, view) {
        val bars = activity?.let { WindowCompat.getInsetsController(it.window, view) }
        val status = bars?.isAppearanceLightStatusBars ?: false
        val navigation = bars?.isAppearanceLightNavigationBars ?: false
        bars?.isAppearanceLightStatusBars = false
        bars?.isAppearanceLightNavigationBars = false
        onPauseOrDispose {
            bars?.isAppearanceLightStatusBars = status
            bars?.isAppearanceLightNavigationBars = navigation
        }
    }
    val accent = StageColors.annotationCoral.toArgb()
    LaunchedEffect(id) { viewModel.open(id, accent) }
    LaunchedEffect(viewModel.done) { if (viewModel.done) onClose() }
    val session = viewModel.session
    val bitmap = viewModel.bitmap
    if (session != null && bitmap != null) {
        PhotoEditorContent(
            session, bitmap, viewModel.renderer, viewModel::leave, { viewModel.apply(id) },
            blocked = viewModel.saving || viewModel.opening || viewModel.pendingApply,
            saving = viewModel.saving || viewModel.opening,
            pending = viewModel.pendingApply,
            error = viewModel.error,
            onClearError = viewModel::clearError,
        )
    } else {
        Box(Modifier.fillMaxSize().background(StageColors.bgCamera).statusBarsPadding().navigationBarsPadding()) {
            RoundIconButton(ShIcons.X, "Закрыть", onClose, Modifier.padding(20.dp), style = RoundButtonStyle.Stage)
            Column(Modifier.align(Alignment.Center).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(viewModel.error ?: "Открываем фото…", color = Color.White, style = ShowHow.type.bodyDefault)
                if (viewModel.error != null) StageAction("Повторить", { viewModel.open(id, accent) })
            }
        }
    }
}

@Composable
internal fun PhotoEditorContent(
    session: EditSession,
    bitmap: Bitmap,
    renderer: PhotoRenderer,
    onClose: () -> Unit,
    onApply: () -> Unit,
    blocked: Boolean = false,
    saving: Boolean = false,
    pending: Boolean = false,
    error: String? = null,
    onClearError: () -> Unit = {},
) {
    var discard by rememberSaveable { mutableStateOf(false) }
    var inputX by rememberSaveable { mutableStateOf<Float?>(null) }
    var inputY by rememberSaveable { mutableStateOf(0f) }
    var inputId by rememberSaveable { mutableStateOf<Long?>(null) }
    var input by rememberSaveable { mutableStateOf("") }
    var railPulse by remember { mutableIntStateOf(0) }
    val pulse = remember { Animatable(0f) }
    val keyboard = LocalSoftwareKeyboardController.current
    val typing = inputX != null
    val panel = session.panel
    val colorOpen = panel == Panel.Color
    val colorTransition = remember { MutableTransitionState(colorOpen) }
    colorTransition.targetState = colorOpen
    val colorVisible = colorTransition.currentState || colorOpen
    val blurRadius by animateDpAsState(if (colorOpen) 14.dp else 0.dp, tween(320), label = "color blur")
    val scrim by animateFloatAsState(if (colorOpen) StageColors.bgEditorBlur.alpha else 0f,
        tween(320), label = "color scrim")
    fun enterText(at: NPoint, mark: EditObject.Text? = null) {
        inputX = at.x
        inputY = at.y
        inputId = mark?.id
        input = mark?.text.orEmpty()
    }
    fun finishText() {
        val x = inputX ?: return
        val mark = session.model.objects.firstOrNull { it.id == inputId } as? EditObject.Text
        session.saveText(mark, NPoint(x, inputY), input) {
            renderer.placeLabel(it, session.model, bitmap.width, bitmap.height)
        }
        inputX = null
        input = ""
        keyboard?.hide()
    }
    fun close() {
        when {
            saving -> Unit
            pending -> onClose()
            discard -> discard = false
            typing -> finishText()
            panel == Panel.Color -> { session.finishColor(); session.panel = Panel.Tools }
            panel == Panel.Crop -> session.finishCrop(false)
            panel == Panel.Eyedropper || panel == Panel.Shapes -> session.panel = Panel.Tools
            session.dirty -> discard = true
            else -> onClose()
        }
    }
    BackHandler { close() }
    LaunchedEffect(railPulse) {
        if (railPulse != 0) {
            pulse.animateTo(1f, tween(180))
            pulse.animateTo(0f, tween(320))
        }
    }
    LaunchedEffect(error, pending) {
        if (error != null && !pending) {
            delay(4000)
            onClearError()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(StageColors.bgCamera).statusBarsPadding().navigationBarsPadding()
        .semantics { paneTitle = "Редактор фото" }) {
        val width = maxWidth
        val gutters = if (width < 340.dp) 12.dp else if (width < 370.dp) 16.dp else 20.dp
        val compact = maxHeight < 650.dp
        val density = LocalDensity.current
        val canvasBottom = 136.dp
        Box(Modifier.fillMaxSize().then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(top = HeaderHeight, bottom = canvasBottom).clipToBounds()
                .background(Color.Black)) {
                EditorCanvas(
                    bitmap, session, renderer, Modifier.fillMaxSize(), { enterText(it) },
                    onBackdrop = { viewport, colorAt ->
                        if (panel in listOf(Panel.Tools, Panel.Shapes, Panel.Color)) {
                            SizeRail(session, Modifier.align(Alignment.CenterStart)
                                .height(minOf(176.dp, maxHeight / 2)), pulse.value, viewport, colorAt)
                        }
                    },
                ) { bounds, viewport ->
                    val mark = session.selected ?: return@EditorCanvas
                    val barWidth = with(density) {
                        (when (mark) {
                            is EditObject.Text -> 136.dp
                            is EditObject.Rect, is EditObject.Ellipse -> 92.dp
                            else -> 48.dp
                        }).toPx()
                    }
                    val barHeight = with(density) { 48.dp.toPx() }
                    val gap = with(density) { 13.dp.toPx() }
                    val x = (bounds.center.x - barWidth / 2).coerceIn(0f, (viewport.width - barWidth).coerceAtLeast(0f))
                    val above = bounds.top - barHeight - gap
                    val y = (if (above >= 0) above else bounds.bottom + gap)
                        .coerceIn(0f, (viewport.height - barHeight).coerceAtLeast(0f))
                    ObjectBar(mark, { (mark as? EditObject.Text)?.let { enterText(it.at, it) } },
                        session::toggleBackground, session::deleteSelection,
                        Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) })
                }
            }
            // S07 uses the same black surface for the header and the photo workspace.
            Header(HeaderStyle.Stage, Modifier.background(StageColors.bgCamera).padding(horizontal = gutters)) {
                if (panel == Panel.Crop) {
                    fun rotate(delta: Int) {
                        val model = session.current.copy(rotation = (session.current.rotation + delta + 4) % 4)
                        val ratio = session.cropRatio
                        session.geometry(if (ratio == null) model else
                            model.copy(crop = ratioCrop(model, ratio, bitmap.width, bitmap.height)))
                    }
                    Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoundIconButton(ShIcons.RotateLeft, "Повернуть влево", { rotate(-1) }, style = RoundButtonStyle.Stage)
                        RoundIconButton(ShIcons.RotateRight, "Повернуть вправо", { rotate(1) }, style = RoundButtonStyle.Stage)
                    }
                    RoundIconButton(ShIcons.Mirror, "Отразить по горизонтали", {
                        val current = session.current
                        // The renderer mirrors in original space, before it rotates the photo.
                        session.geometry(current.copy(mirror = !current.mirror, rotation = (4 - current.rotation) % 4))
                    }, Modifier.align(Alignment.CenterEnd), style = RoundButtonStyle.Stage)
                } else {
                    val enabled = !colorVisible && panel != Panel.Eyedropper && !typing && !blocked
                    RoundIconButton(ShIcons.X, "Закрыть редактор", { if (session.dirty) discard = true else onClose() }, Modifier.align(Alignment.CenterStart),
                        style = RoundButtonStyle.Stage, enabled = enabled)
                    Box(Modifier.align(Alignment.Center)) {
                        StageAction("Сбросить", session::reset, enabled && session.model != app.showhow.render.EditModel())
                    }
                    RoundIconButton(ShIcons.Check, "Применить правки", onApply, Modifier.align(Alignment.CenterEnd),
                        style = RoundButtonStyle.Accent, enabled = enabled)
                }
            }
        }
        EditorControls(session, Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .padding(start = gutters, end = gutters, bottom = 4.dp), width < 360.dp, { ratio ->
            session.ratio(ratio)
            val model = session.current
            session.cropRatio?.let {
                session.geometry(model.copy(crop = ratioCrop(model, it, bitmap.width, bitmap.height)))
            }
        }, onRepeatTool = { railPulse++ })
        if (colorVisible || scrim > 0f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim)).clickable(
                interactionSource = null,
                indication = null,
            ) {
                if (colorOpen) {
                    session.finishColor()
                    session.panel = Panel.Tools
                }
            }.semantics { contentDescription = "Закрыть выбор цвета" })
        }
        AnimatedVisibility(
            visibleState = colorTransition,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = gutters, end = gutters, bottom = 4.dp),
            enter = expandVertically(expandFrom = Alignment.Bottom, animationSpec = tween(320)),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom, animationSpec = tween(320)),
        ) { EditorColorSheet(session, compact, Modifier.fillMaxWidth()) }
        if (typing) {
            Box(Modifier.fillMaxSize().background(StageColors.bgTextEntryScrim).clickable(onClick = ::finishText)
                .semantics { contentDescription = "Завершить ввод подписи" })
            Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
                val focus = remember { FocusRequester() }
                val mark = session.selected as? EditObject.Text
                val bg = mark?.background ?: true
                val color = Color(mark?.color ?: session.color)
                val ink = if (!bg) color else if (color.luminance() > .179f) Color.Black else Color.White
                BasicTextField(input, { input = it }, Modifier.widthIn(min = 60.dp, max = width - gutters * 2)
                    .background(if (bg) color else Color.Transparent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp).focusRequester(focus)
                    .semantics { contentDescription = "Подпись" },
                    textStyle = ShowHow.type.labelLarge.copy(color = ink),
                    singleLine = true,
                    cursorBrush = SolidColor(ink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { finishText() }),
                )
                LaunchedEffect(focus) {
                    focus.requestFocus()
                    keyboard?.show()
                }
            }
        }
        if (discard) {
            Box(Modifier.fillMaxSize().background(StageColors.bgStageScrim).clickable { discard = false })
            ShowHowTheme(ThemeMode.Dark) {
                ConfirmPanel("Выйти без сохранения?", "Изменения этого фото не сохранятся.", "Выйти",
                    onClose, { discard = false }, Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .padding(horizontal = 16.dp).padding(bottom = 12.dp))
            }
        }
        if (blocked) Box(Modifier.fillMaxSize().clickable(enabled = true, onClick = {}))
        if (saving || error != null) {
            Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = gutters).padding(bottom = if (pending) 20.dp else 78.dp)
                .background(StageColors.bgStageControl, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (saving) "Готовим превью…" else error.orEmpty(), color = Color.White, style = ShowHow.type.labelMedium)
                if (pending && !saving) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StageAction("Назад", onClose)
                    StageAction("Повторить", onApply)
                }
            }
        }
    }
}
