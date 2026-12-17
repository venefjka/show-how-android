package app.showhow.feature.pdf

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.showhow.designsystem.component.DockButton
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.render.A4_HEIGHT
import app.showhow.render.A4_WIDTH
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

@Composable
fun PdfPreview(guideId: String, onClose: () -> Unit, viewModel: PdfPreviewViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf"), viewModel::saveResult)
    val currentClose by rememberUpdatedState(onClose)
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    val close: () -> Unit = {
        if (!state.saving && !state.sharing) {
            viewModel.cancelGeneration()
            visible.targetState = false
        }
    }
    LaunchedEffect(guideId) { viewModel.open(guideId) }
    LaunchedEffect(visible.isIdle, visible.targetState) {
        if (visible.isIdle && !visible.targetState) {
            viewModel.close()
            currentClose()
        }
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.let {
                // Only the sheet slides. The dialog window also contains the full-screen scrim.
                it.setWindowAnimations(0)
                it.setDimAmount(0f)
                WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightStatusBars = false
            }
        }
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp
        val scrim by animateFloatAsState(if (visible.targetState) 1f else 0f, tween(200), label = "PDF scrim")
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = scrim }.background(StageColors.bgStageScrim))
            Box(Modifier.fillMaxWidth().height(top).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close,
            ))
            AnimatedVisibility(
                visibleState = visible,
                modifier = Modifier.fillMaxSize().padding(top = top),
                enter = slideInVertically(tween(260)) { it },
                exit = slideOutVertically(tween(220)) { it },
            ) {
                PdfSheet(
                    state = state,
                    onClose = close,
                    onSave = { if (visible.targetState) viewModel.beginSave { save.launch(it) } },
                    onShare = { if (visible.targetState) viewModel.share { context.startActivity(it) } },
                    onRetry = viewModel::retry,
                    onRenderFailure = viewModel::previewFailed,
                    onPageRendered = viewModel::pageRendered,
                )
            }
        }
    }
}

@Composable
internal fun PdfSheet(
    state: PdfPreviewState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onRenderFailure: (PdfExport) -> Unit,
    onPageRendered: (PdfExport) -> Unit,
    loadPage: suspend (File, Int, Int) -> Bitmap = ::renderPage,
) {
    val colors = ShowHow.colors
    val density = LocalDensity.current
    val export = state.export
    val listState = rememberLazyListState()
    var positionedFile by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(export) {
        if (export != null && positionedFile != export.file.path) {
            listState.scrollToItem(0)
            positionedFile = export.file.path
        }
    }
    val page by remember(listState) { derivedStateOf { currentPage(listState) } }
    val close by rememberUpdatedState(onClose)
    var drag by remember { mutableFloatStateOf(0f) }
    val threshold = with(density) { 72.dp.toPx() }
    val busy = state.saving || state.sharing
    val available = state.previewed && state.failure == null && !busy
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .offset { IntOffset(0, drag.roundToInt()) }
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(colors.bgPreview)
            .semantics { paneTitle = "Предпросмотр PDF" },
    ) {
        val gutter = if (maxWidth < 360.dp) 16.dp else 20.dp
        val icons = maxWidth >= 360.dp && density.fontScale <= 1.15f
        val placeholder = Color.White.copy(alpha = if (colors.isDark) 0.13f else 0.53f)
        val status = when {
            state.saving -> "Сохраняем PDF…"
            state.failure != null -> "PDF недоступен"
            export == null || !state.previewed -> "Собираем PDF…"
            else -> "Стр. ${(page + 1).coerceAtMost(export.pages)} из ${export.pages}"
        }
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxWidth()
                    .pointerInput(busy, threshold) {
                        if (!busy) detectVerticalDragGestures(
                            onDragEnd = {
                                val dismiss = drag >= threshold
                                if (dismiss) close() else drag = 0f
                            },
                            onDragCancel = { drag = 0f },
                        ) { change, delta ->
                            change.consume()
                            drag = (drag + delta).coerceAtLeast(0f)
                        }
                    }
                    .padding(start = gutter, end = gutter, bottom = 12.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(colors.bgSheetHandle))
                }
                Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        if (state.name.isNotEmpty()) {
                            Text(state.name, color = colors.textPrimary, style = ShowHow.type.labelLarge,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(status, color = colors.textSecondary, style = ShowHow.type.listMeta,
                            modifier = Modifier.semantics {
                                if (!state.previewed || busy || state.failure != null) liveRegion = LiveRegionMode.Polite
                            })
                    }
                    RoundIconButton(ShIcons.X, "Закрыть предпросмотр PDF", onClose, enabled = !busy)
                }
            }
            val failure = state.failure
            if (failure != null) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = gutter),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(failure, style = ShowHow.type.bodyDefault, color = colors.textPrimary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    DockButton("Повторить", onRetry, enabled = !busy)
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    state = listState,
                    contentPadding = PaddingValues(start = gutter, end = gutter, top = 4.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(export?.pages ?: 2) { index ->
                        if (export != null) {
                            PreviewPage(export, index, placeholder, onRenderFailure, onPageRendered, loadPage)
                        } else {
                            PageFrame(placeholder) {}
                        }
                    }
                }
            }
            Column(Modifier.navigationBarsPadding().padding(start = gutter, end = gutter, top = 12.dp, bottom = 8.dp)) {
                state.notice?.let {
                    Text(it, color = colors.textPrimary, style = ShowHow.type.bodyDefault,
                        modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
                }
                // Both buttons fill the dock equally in both themes.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DockButton("Сохранить", onSave, Modifier.weight(1f), ShIcons.Download.takeIf { icons }, enabled = available)
                    DockButton("Поделиться", onShare, Modifier.weight(1f), ShIcons.Share.takeIf { icons }, enabled = available, primary = true)
                }
            }
        }
    }
}

private fun currentPage(state: LazyListState): Int {
    val layout = state.layoutInfo
    val line = layout.viewportStartOffset + (layout.viewportEndOffset - layout.viewportStartOffset) * 0.35f
    return layout.visibleItemsInfo.firstOrNull { it.offset + it.size >= line }?.index
        ?: state.firstVisibleItemIndex
}

@Composable
private fun PageFrame(background: Color, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(A4_WIDTH.toFloat() / A4_HEIGHT)
        .clip(RoundedCornerShape(3.dp)).background(background)) { content() }
}

@Composable
private fun PreviewPage(
    export: PdfExport,
    index: Int,
    placeholder: Color,
    onFailure: (PdfExport) -> Unit,
    onRendered: (PdfExport) -> Unit,
    loadPage: suspend (File, Int, Int) -> Bitmap,
) {
    var bitmap by remember(export, index) { mutableStateOf<Bitmap?>(null) }
    PageFrame(if (bitmap == null) placeholder else Color.White) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            var zoom by remember(export, index) { mutableFloatStateOf(1f) }
            var offset by remember(export, index) { mutableStateOf(Offset.Zero) }
            val failure by rememberUpdatedState(onFailure)
            val rendered by rememberUpdatedState(onRendered)
            val density = LocalDensity.current
            val width = with(density) { maxWidth.toPx() }
            val height = with(density) { maxHeight.toPx() }
            val resolutionScale = when {
                zoom > 2f -> 3f
                zoom > 1f -> 2f
                else -> 1f
            }
            val targetWidth = (width * resolutionScale).roundToInt().coerceIn(1, 2400)
            LaunchedEffect(export, index, targetWidth) {
                try {
                    bitmap = loadPage(export.file, index, targetWidth)
                    rendered(export)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failure(export)
                }
            }
            val transformer = rememberTransformableState { scale, pan, _ ->
                val next = (zoom * scale).coerceIn(1f, 3f)
                val x = width * (next - 1f) / 2f
                val y = height * (next - 1f) / 2f
                offset = Offset((offset.x + pan.x).coerceIn(-x, x), (offset.y + pan.y).coerceIn(-y, y))
                zoom = next
            }
            val toggleZoom = {
                zoom = if (zoom > 1f) 1f else 2f
                offset = Offset.Zero
            }
            Box(
                Modifier.fillMaxSize().transformable(transformer, canPan = { zoom > 1f })
                    .pointerInput(export, index) {
                        detectTapGestures(onDoubleTap = { toggleZoom() })
                    },
            ) {
                bitmap?.let {
                    Image(it.asImageBitmap(), "Страница ${index + 1} из ${export.pages}",
                        modifier = Modifier.fillMaxSize().semantics {
                            customActions = listOf(CustomAccessibilityAction(
                                if (zoom > 1f) "Исходный масштаб" else "Увеличить страницу",
                            ) {
                                toggleZoom()
                                true
                            })
                        }.graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = offset.x
                            translationY = offset.y
                        }, contentScale = ContentScale.FillBounds)
                }
            }
        }
    }
}
