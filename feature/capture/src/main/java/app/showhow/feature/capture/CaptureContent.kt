package app.showhow.feature.capture

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import app.showhow.designsystem.component.Notice
import app.showhow.designsystem.component.LetterboxPhoto
import app.showhow.designsystem.component.PrimaryButton
import app.showhow.designsystem.component.RoundButtonStyle
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.component.TextAction
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.StageColors
import app.showhow.designsystem.theme.ThemeMode
import coil3.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.delay

@Composable
internal fun CaptureContent(
    state: CaptureState,
    status: CameraStatus,
    reviewing: Boolean = false,
    resumingPreview: Boolean = false,
    canSwitch: Boolean = false,
    hasFlash: Boolean = false,
    flash: Boolean = false,
    onClose: () -> Unit = {},
    onDone: () -> Unit = {},
    onRetry: () -> Unit = {},
    onGallery: () -> Unit = {},
    onShutter: () -> Unit = {},
    onFlash: () -> Unit = {},
    onSwitch: () -> Unit = {},
    onReview: () -> Unit = {},
    onResume: () -> Unit = {},
    onRemove: (CapturePhoto) -> Unit = {},
    onDismissError: () -> Unit = {},
    onReviewClosed: () -> Unit = {},
    frozenPreview: @Composable () -> Unit = {},
    preview: @Composable () -> Unit,
) {
    val accent = ShowHow.colors.accentPrimary
    val transition = updateTransition(reviewing, label = "shot stack")
    val expansion by transition.animateFloat(
        transitionSpec = {
            if (targetState) tween(300, easing = CubicBezierEasing(.2f, 0f, 0f, 1f))
            else tween(240, easing = CubicBezierEasing(.3f, 0f, .8f, .15f))
        },
        label = "stack expansion",
    ) { open -> if (open) 1f else 0f }
    val reviewVisible = reviewing || expansion > 0f
    val backdropActive = reviewVisible || resumingPreview
    val backdropAmount by animateFloatAsState(
        targetValue = if (backdropActive) 1f else 0f,
        animationSpec = tween(if (backdropActive) 150 else 120),
        label = "camera review backdrop",
    )
    val showCameraControls = status == CameraStatus.Ready || backdropActive
    // Let the frozen background and the closing photo finish before restarting CameraX.
    LaunchedEffect(reviewVisible) {
        if (!reviewVisible) onReviewClosed()
    }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(700)
            focusPoint = null
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val viewfinderHeight = maxWidth * (4f / 3f)
        val screenHeight = maxHeight
        val headerBottom = topInset + 64.dp
        val bottom = bottomInset + 24.dp
        val shutterTop = screenHeight - bottom - 76.dp
        val centeredTop = (headerBottom + shutterTop - 24.dp - viewfinderHeight) / 2
        val compact = centeredTop < headerBottom
        val compactTop = shutterTop - 12.dp - viewfinderHeight
        val frameTop = when {
            !compact -> centeredTop
            compactTop <= topInset + 24.dp -> 0.dp
            else -> compactTop
        }
        val controlStyle = if (compact) RoundButtonStyle.Glass else RoundButtonStyle.Stage
        Box(
            Modifier.offset(y = frameTop).fillMaxWidth().height(viewfinderHeight)
                .pointerInput(status, backdropActive) {
                    if (status != CameraStatus.Ready || backdropActive) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val up = waitForUpOrCancellation(PointerEventPass.Initial)
                        if (up != null && (up.position - down.position).getDistance() <= viewConfiguration.touchSlop) {
                            focusPoint = up.position
                        }
                    }
                },
        ) {
            preview()
            frozenPreview()
        }

        // The viewfinder switches frames independently of the controls' blur animation.
        Box(
            Modifier.fillMaxSize()
                .then(if (backdropAmount > 0f) Modifier.blur(22.dp * backdropAmount) else Modifier)
                .then(if (backdropActive) Modifier.semantics { hideFromAccessibility() } else Modifier),
        ) {
            Box(Modifier.offset(y = frameTop).fillMaxWidth().height(viewfinderHeight)) {
                if (compact) CameraScrims()
                if (!backdropActive) focusPoint?.let { point ->
                    Canvas(Modifier.matchParentSize()) {
                        drawCircle(Color.White, radius = 22.dp.toPx(), center = point, style = Stroke(1.5.dp.toPx()))
                    }
                }
            }

            Row(
                Modifier.align(Alignment.TopStart).padding(top = topInset).height(64.dp).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(
                    ShIcons.X, "Закрыть съёмку", onClose, style = controlStyle,
                    enabled = !backdropActive && !state.busy, dimWhenDisabled = state.busy,
                )
                if (hasFlash && showCameraControls) ShowHowTheme(if (flash) ThemeMode.Light else ThemeMode.Dark) {
                    RoundIconButton(
                        if (flash) ShIcons.Flash else ShIcons.FlashOff,
                        if (flash) "Выключить вспышку" else "Включить вспышку",
                        onFlash, style = if (flash) RoundButtonStyle.Surface else controlStyle,
                        enabled = !backdropActive && !state.busy,
                        dimWhenDisabled = state.busy,
                    )
                }
            }
            if (showCameraControls) {
                if (!state.series) {
                    // Anchor the caption by its bottom edge so larger text grows away from the shutter.
                    val captionBottom = if (compact) {
                        minOf(frameTop + viewfinderHeight - 10.dp, shutterTop - 6.dp)
                    } else shutterTop - 6.dp
                    Text(
                        if (state.remaining == 0) "Шаг заполнен" else "Ещё ${state.remaining} фото",
                        Modifier.align(Alignment.BottomCenter).padding(
                            start = 24.dp, end = 24.dp, bottom = (screenHeight - captionBottom).coerceIn(0.dp, screenHeight),
                        ),
                        color = if (state.remaining == 0) accent else StageColors.textOnStageMuted,
                        style = ShowHow.type.listMeta,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(start = 28.dp, end = 28.dp, bottom = bottom)
                        .fillMaxWidth().height(76.dp),
                ) {
                    val last = state.photos.lastOrNull()
                    if (last == null) {
                        Box(Modifier.align(Alignment.CenterStart).size(56.dp).drawBehind {
                            drawRoundRect(
                                StageColors.borderStageOutline,
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(
                                    1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                                ),
                            )
                        })
                    } else if (!reviewVisible) {
                        PhotoStack(last, state.photos.size, onReview, !backdropActive && !state.busy, Modifier.align(Alignment.CenterStart))
                    }
                    Shutter(
                        enabled = !backdropActive && state.ready && !state.busy && state.remaining > 0,
                        busy = state.busy,
                        onClick = onShutter,
                        modifier = Modifier.align(Alignment.Center),
                        dimWhenDisabled = !state.ready || state.remaining == 0,
                    )
                    RoundIconButton(
                        ShIcons.SwitchCam, "Переключить камеру", onSwitch,
                        Modifier.align(Alignment.CenterEnd), style = controlStyle, size = 56.dp,
                        enabled = !backdropActive && canSwitch && !state.busy,
                        dimWhenDisabled = !canSwitch || state.busy,
                    )
                }
            } else {
                Column(
                    Modifier.align(Alignment.Center).widthIn(max = 360.dp).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (status) {
                        CameraStatus.Loading -> {
                            // A quick start should never flash an indicator for a single frame.
                            var showProgress by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) {
                                delay(250)
                                showProgress = true
                            }
                            if (showProgress) CircularProgressIndicator(
                                modifier = Modifier.size(36.dp).semantics { contentDescription = "Открываем камеру" },
                                color = accent,
                            )
                        }
                        CameraStatus.Unavailable -> {
                            Notice("Не удалось открыть камеру. Повторите попытку или добавьте фото из галереи.")
                            PrimaryButton("Повторить", onRetry)
                            TextAction("Из галереи", onGallery, color = Color.White)
                        }
                        CameraStatus.Ready -> Unit
                    }
                }
            }
        }

        if (backdropActive && backdropAmount > 0f) {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .42f * backdropAmount)))
        }

        if (reviewVisible && state.photos.isNotEmpty()) {
            CaptureReview(state.photos, state.busy, onResume, onRemove, headerBottom, bottom, expansion)
        }

        if (state.changed) {
            val confirm = Modifier.align(Alignment.TopEnd).padding(top = topInset + 8.dp, end = 20.dp)
            RoundIconButton(ShIcons.Check, "Готово", onDone, confirm, RoundButtonStyle.Accent, enabled = !state.busy)
        }
        state.error?.let {
            Notice(it, Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, bottom = bottom + 106.dp), onDismissError)
        }
    }
}

@Composable
private fun BoxScope.CameraScrims() {
    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(120.dp)
        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .55f), Color.Transparent))))
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(56.dp)
        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .55f)))))
}

@Composable
private fun Shutter(enabled: Boolean, busy: Boolean, onClick: () -> Unit, modifier: Modifier, dimWhenDisabled: Boolean) {
    Box(
        modifier.size(76.dp).alpha(if (enabled || busy || !dimWhenDisabled) 1f else .35f)
            .clip(CircleShape).border(4.dp, Color.White, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Снять фото" },
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(36.dp), color = Color.White)
        else Box(Modifier.size(60.dp).background(Color.White, CircleShape))
    }
}

@Composable
private fun PhotoStack(last: CapturePhoto, count: Int, onClick: () -> Unit, enabled: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.size(56.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = "Снимки: $count" }) {
        AsyncImage(File(last.path), null, Modifier.fillMaxSize().clip(shape).border(2.dp, Color.White, shape),
            contentScale = ContentScale.Crop)
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp)
                .sizeIn(minWidth = 22.dp, minHeight = 22.dp)
                .background(ShowHow.colors.accentPrimary, CircleShape)
                .layout { measurable, constraints ->
                    val content = measurable.measure(constraints)
                    // A short count stays circular as the font grows. Longer counts can grow into a pill.
                    val width = constraints.constrainWidth(maxOf(content.width, content.height))
                    layout(width, content.height) { content.placeRelative((width - content.width) / 2, 0) }
                }
                .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(count.toString(), color = Color.White, style = ShowHow.type.listMeta)
        }
    }
}

@Composable
private fun CaptureReview(
    photos: List<CapturePhoto>,
    busy: Boolean,
    onResume: () -> Unit,
    onRemove: (CapturePhoto) -> Unit,
    headerBottom: Dp,
    bottom: Dp,
    expansion: Float,
) {
    val currentPhotos by rememberUpdatedState(photos)
    val pager = rememberPagerState(initialPage = photos.lastIndex) { currentPhotos.size }
    LaunchedEffect(photos.size) {
        if (pager.currentPage > photos.lastIndex) pager.scrollToPage(photos.lastIndex)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = null,
                indication = null,
                enabled = !busy,
                onClickLabel = "К съёмке",
                onClick = onResume,
            ),
        )
        val density = androidx.compose.ui.platform.LocalDensity.current
        val width = minOf(400.dp, maxWidth - 40.dp, (maxHeight - headerBottom - bottom - 12.dp).coerceAtLeast(0.dp) * .75f)
        // Coil resolves the first request while the pager is still thumbnail-sized.
        // Decode for the final viewport so the same bitmap stays sharp as it expands.
        val decodeSize = with(density) {
            IntSize(width.roundToPx().coerceAtLeast(56.dp.roundToPx()), (width / .75f).roundToPx().coerceAtLeast(56.dp.roundToPx()))
        }
        val shape = RoundedCornerShape(lerp(12.dp, 28.dp, expansion))
        val controlsAlpha = ((expansion - .55f) / .45f).coerceIn(0f, 1f)
        Box(
            Modifier.align(Alignment.BottomStart)
                .offset(x = lerp(28.dp, (maxWidth - width) / 2, expansion), y = -lerp(bottom + 10.dp, bottom, expansion))
                .size(lerp(56.dp, width, expansion), lerp(56.dp, width / .75f, expansion))
                .clip(shape).background(Color.Black),
        ) {
            HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = expansion >= 1f, key = { photos[it].id }) { page ->
                val photo = photos[page]
                LetterboxPhoto(photo.path, "Снимок ${page + 1} из ${photos.size}", Modifier.fillMaxSize(), decodeSize)
            }
            photos.getOrNull(pager.currentPage)?.takeIf { controlsAlpha > 0f }?.let { selected ->
                RoundIconButton(
                    ShIcons.Trash, "Удалить снимок", { onRemove(selected) },
                    Modifier.align(Alignment.TopEnd).padding(10.dp).alpha(controlsAlpha), style = RoundButtonStyle.Glass,
                    size = 40.dp, enabled = !busy,
                )
            }
            if (controlsAlpha > 0f) Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().alpha(controlsAlpha)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .55f))))
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp),
            ) {
                if (photos.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    photos.forEachIndexed { index, _ ->
                        Box(Modifier.weight(1f).height(3.dp)
                            .background(Color.White.copy(alpha = if (pager.currentPage == index) 1f else .38f), CircleShape))
                    }
                }
                TextAction("← К съёмке", onResume, color = Color.White)
            }
        }
    }
}
