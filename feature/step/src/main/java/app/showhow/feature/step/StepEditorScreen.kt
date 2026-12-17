package app.showhow.feature.step

import android.os.SystemClock
import app.showhow.designsystem.component.DeletionUndoTiming

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import app.showhow.designsystem.component.DescriptionTypography
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import app.showhow.designsystem.component.rememberCursorVisibility
import app.showhow.designsystem.component.editorSwipe
import app.showhow.designsystem.component.rememberUndoFade
import app.showhow.designsystem.component.StagePill
import app.showhow.designsystem.component.StagePhotoEdge
import app.showhow.designsystem.component.StagePhotoFrame
import app.showhow.designsystem.component.stageBackdrop
import app.showhow.designsystem.component.photoHeight
import app.showhow.designsystem.component.LightStatusIcons
import app.showhow.designsystem.component.Header
import app.showhow.designsystem.component.HeaderHeight
import app.showhow.designsystem.component.HeaderStyle
import app.showhow.designsystem.component.StepSheetEdge
import app.showhow.designsystem.component.StepSheetFrame
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.RoundButtonStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.showhow.designsystem.component.Capsule
import app.showhow.designsystem.component.CapsuleNotice
import app.showhow.designsystem.component.CapsuleStyle
import app.showhow.designsystem.component.CapsuleTool
import app.showhow.designsystem.component.Icon
import app.showhow.designsystem.component.LetterboxPhoto
import app.showhow.designsystem.component.MenuItem
import app.showhow.designsystem.component.PopupPanel
import app.showhow.designsystem.component.PrimaryButton
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.model.GuideRules

enum class StepCameraResult { PhotosAdded, OpenGallery }

/** S06 Step editor. [onLeave] gets whether the guide was removed because it stayed empty. */
@Composable
fun StepEditorScreen(
    onLeave: (guideRemoved: Boolean) -> Unit,
    onAllSteps: (guideRemoved: Boolean) -> Unit,
    onCamera: (stepId: String) -> Unit,
    onEditPhoto: (photoId: String) -> Unit,
    cameraResult: StepCameraResult? = null,
    onCameraResultConsumed: () -> Unit = {},
    vm: StepEditorViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCameraStep by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        val requestedStep = pendingCameraStep
        pendingCameraStep = null
        if (allowed) vm.openCamera(requestedStep, onCamera)
        else cameraNotice = "Доступ к камере не выдан. Разрешите его в настройках Android или добавьте фото из галереи."
    }
    // Gallery: the system Photo Picker, limited to what the step still holds (no storage permission).
    val pickMany = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(state.remaining.coerceAtLeast(2)),
    ) { vm.addPhotos(it.take(state.remaining.coerceAtLeast(0))) }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> vm.addPhotos(listOf(u)) } }
    val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val launchGallery: () -> Unit = {
        if (state.remaining > 1) pickMany.launch(request)
        else if (state.remaining == 1) pickOne.launch(request)
    }
    val currentGallery by rememberUpdatedState(launchGallery)
    LaunchedEffect(cameraResult, state.stepId) {
        if (cameraResult != null && state.stepId != null) {
            onCameraResultConsumed()
            when (cameraResult) {
                StepCameraResult.PhotosAdded -> vm.onCameraPhotosAdded()
                StepCameraResult.OpenGallery -> currentGallery()
            }
        }
    }
    BackHandler { vm.leave(then = onLeave) }
    StepEditorContent(
        state, cameraNotice ?: notice,
        StepEditorActions(
            onAllSteps = { vm.leave(keepGuide = true, then = onAllSteps) },
            onTitle = vm::onTitle, onDescription = vm::onDescription,
            onPrev = { vm.go(state.stepId, -1) }, onNext = { vm.go(state.stepId, 1) }, onNewStep = { vm.newStep() },
            onSelect = vm::select, onMove = vm::movePhoto, onRemove = { vm.removeSelected() }, onUndo = vm::undoRemoval,
            onCamera = {
                state.stepId?.let { step ->
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        vm.openCamera(step, onCamera)
                    } else if (pendingCameraStep == null) {
                        pendingCameraStep = step
                        cameraPermission.launch(Manifest.permission.CAMERA)
                    }
                }
            },
            onGallery = launchGallery,
            onEditPhoto = onEditPhoto,
            onDismissNotice = { if (cameraNotice != null) cameraNotice = null else vm.dismissNotice() },
        ),
    )
}

class StepEditorActions(
    val onAllSteps: () -> Unit = {},
    val onTitle: (String) -> Unit = {},
    val onDescription: (String) -> Unit = {},
    val onPrev: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onNewStep: () -> Unit = {},
    val onSelect: (Int) -> Unit = {},
    val onMove: (Int, Int) -> Unit = { _, _ -> },
    val onRemove: () -> Unit = {},
    val onUndo: (Long) -> Unit = {},
    val onCamera: () -> Unit = {},
    val onGallery: () -> Unit = {},
    val onEditPhoto: (String) -> Unit = {},
    val onDismissNotice: () -> Unit = {},
)

private val Emphasized = CubicBezierEasing(.2f, 0f, 0f, 1f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StepEditorContent(state: StepEditorState, notice: String?, actions: StepEditorActions, imeOpenOverride: Boolean? = null) {
    val c = ShowHow.colors
    val focus = LocalFocusManager.current
    val imeOpen = imeOpenOverride ?: WindowInsets.isImeVisible
    LightStatusIcons()
    var menuAt by remember { mutableStateOf<Rect?>(null) }
    var addAnchor by remember { mutableStateOf(Rect.Zero) }
    val anchor = Modifier.onGloballyPositioned { addAnchor = it.boundsInRoot() }
    val hideKeyboard = { focus.clearFocus() }
    val openMenu: () -> Unit = {
        hideKeyboard()
        if (!imeOpen) menuAt = addAnchor
    }
    val scroll = rememberScrollState()
    var editingViewportHeight by remember { mutableStateOf(0) }
    var stageHeight by remember { mutableStateOf(0) }
    var displayedStep by remember { mutableStateOf(state.stepId) }
    LaunchedEffect(state.stepId) {
        if (displayedStep != null && displayedStep != state.stepId) scroll.scrollTo(0)
        displayedStep = state.stepId
    }
    val canSwipe = !imeOpen && menuAt == null && state.stepId != null && state.importing == 0
    val keyboardSwipe = if (imeOpen && menuAt == null) {
        Modifier.editorSwipe(state.stepId, dismissKeyboard = true) { focus.clearFocus() }
    } else Modifier
    val sheetSwipe = when {
        canSwipe -> Modifier.editorSwipe(state.stepId) { direction ->
            if (direction > 0 && !state.isLast) actions.onNext()
            if (direction < 0 && !state.isFirst) actions.onPrev()
        }
        imeOpen && !scroll.canScrollBackward -> keyboardSwipe
        else -> Modifier
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.bgSurface)
            .stageBackdrop { (stageHeight - scroll.value).toFloat() },
    ) {
        val photoH = photoHeight(maxWidth - 40.dp, maxHeight)
        val narrow = maxWidth <= 370.dp
        val screenW = maxWidth
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val headerBottom = top + HeaderHeight
        val hasPhotoFrame = state.photos.isNotEmpty() || state.importing != 0
        val photoFrameHeight = if (hasPhotoFrame) {
            animateDpAsState(if (imeOpen) 0.dp else photoH, tween(250, easing = Emphasized), label = "photoH").value
        } else 0.dp
        val stageOverlap = with(LocalDensity.current) { StepSheetFrame.StageOverlap.roundToPx() }
        Column(
            Modifier.fillMaxSize().imePadding()
                .onSizeChanged { editingViewportHeight = it.height }
                .verticalScroll(scroll),
        ) {
            // The dark stage: photo, strip, or the empty-step box. A tap here closes the keyboard.
            Column(
                Modifier.fillMaxWidth().onSizeChanged { stageHeight = it.height }.background(StageColors.bgStage)
                    .pointerInput(focus) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            // Let children handle the tap before clearing focus changes the layout.
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                            } while (event.changes.any { it.pressed })
                            focus.clearFocus()
                        }
                    }
                    .padding(top = headerBottom + StagePhotoFrame.HeaderGap, bottom = 40.dp),
            ) {
                if (!hasPhotoFrame) {
                    EmptyMedia(photoH, imeOpen, narrow, actions, onAddKb = hideKeyboard)
                } else {
                    val gap by animateDpAsState(if (imeOpen) 0.dp else 16.dp, tween(250, easing = Emphasized), label = "gap")
                    val photo = state.photos.getOrNull(state.selected)
                    Box(
                        Modifier.padding(horizontal = StagePhotoFrame.SideInset).fillMaxWidth().height(photoFrameHeight)
                            .clip(RoundedCornerShape(StagePhotoFrame.Radius))
                            .background(StageColors.bgStageControl),
                    ) {
                        if (photo != null) {
                            val photoSwipe = if (canSwipe) {
                                Modifier.editorSwipe(photo.id) { direction ->
                                    val target = state.selected + direction
                                    if (target in state.photos.indices) actions.onSelect(target)
                                }
                            } else Modifier
                            LetterboxPhoto(
                                photo.imagePath, null,
                                Modifier.fillMaxSize().then(photoSwipe).clickable(onClickLabel = "Изменить фото", role = Role.Button) { actions.onEditPhoto(photo.id) }
                                    .semantics { contentDescription = "Фото ${state.selected + 1} из ${state.photos.size}" },
                            )
                            PhotoHint(state.hint, Modifier.fillMaxSize())
                            PhotoTrash(actions.onRemove, Modifier.align(Alignment.TopEnd).padding(10.dp))
                        }
                    }
                    Spacer(Modifier.height(gap))
                    PhotoStrip(
                        state.photos, state.selected, state.importing, actions.onSelect, actions.onMove, openMenu,
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp), addAnchor = anchor,
                    )
                }
            }
            // The sheet travels with the photos until its upper edge reaches the fixed header.
            Column(
                Modifier.offset(y = -StepSheetFrame.StageOverlap).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = StepSheetFrame.TopRadius, topEnd = StepSheetFrame.TopRadius))
                    .background(c.bgSurface).then(sheetSwipe).padding(top = 6.dp, start = 20.dp, end = 20.dp),
            ) {
                val desc = remember { FocusRequester() }
                Field("Заголовок", state.title, "Что нужно сделать?", ShowHow.type.editorStepTitle, divider = true,
                    editingViewportHeight = editingViewportHeight.takeIf { imeOpen },
                    stickyHeaderHeight = headerBottom + StepSheetFrame.HeaderGap,
                    onChange = { v -> if ('\n' in v) { actions.onTitle(v.replace("\n", "")); desc.requestFocus() } else actions.onTitle(v) },
                    ime = ImeAction.Next, onIme = { desc.requestFocus() }, heading = true)
                Field("Описание", state.description, "Подробности, если нужны", ShowHow.type.editorStepText, divider = false,
                    editingViewportHeight = editingViewportHeight.takeIf { imeOpen },
                    stickyHeaderHeight = headerBottom + StepSheetFrame.HeaderGap,
                    onChange = actions.onDescription, modifier = Modifier.focusRequester(desc))
                Spacer(Modifier.height(120.dp)) // keeps the last line clear of the capsule
            }
        }

        StagePhotoEdge(headerBottom, { photoFrameHeight }, { scroll.value.toFloat() }, Modifier.matchParentSize())
        StepSheetEdge(
            headerBottom, StageColors.bgStage,
            sheetTopPx = { if (stageHeight == 0) Float.POSITIVE_INFINITY else (stageHeight - stageOverlap - scroll.value).toFloat() },
            modifier = Modifier.matchParentSize(),
        )

        // Header: opaque stage; content scrolls under it.
        Header(HeaderStyle.Stage, modifier = keyboardSwipe) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val label = textWidth("Все шаги", ShowHow.type.labelLarge) + 16.dp + 20.dp + 8.dp + 18.dp
                if (screenW - 40.dp - label - 24.dp >= MinHeaderTitle) StagePill(ShIcons.List, "Все шаги", actions.onAllSteps)
                else StageRound(ShIcons.List, "Все шаги", actions.onAllSteps)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(state.guideTitle, style = ShowHow.type.labelMedium, color = StageColors.textOnStage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (state.section.isNotEmpty()) Text(
                        state.section, style = ShowHow.type.listMeta, color = StageColors.textOnStageMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        CapsuleNotice(notice, actions.onDismissNotice, Modifier.align(Alignment.BottomCenter))

        // The capsule steps aside while typing, so navigation never fires from the keyboard.
        AnimatedVisibility(
            !imeOpen, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            enter = fadeIn(tween(180)) + slideInVertically(tween(250, easing = Emphasized)) { it / 3 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(250, easing = Emphasized)) { it / 3 },
        ) { StepCapsule(state, actions) }

        menuAt?.let { a -> AddMenu(a, onDismiss = { menuAt = null }, onCamera = { menuAt = null; actions.onCamera() }, onGallery = { menuAt = null; actions.onGallery() }) }
    }
}


@Composable
private fun Field(
    label: String, value: String, placeholder: String, style: androidx.compose.ui.text.TextStyle, divider: Boolean,
    editingViewportHeight: Int?,
    stickyHeaderHeight: Dp,
    onChange: (String) -> Unit, modifier: Modifier = Modifier, ime: ImeAction = ImeAction.Default, onIme: () -> Unit = {}, heading: Boolean = false,
) {
    val c = ShowHow.colors
    var input by remember { mutableStateOf(TextFieldValue(value)) }
    val fieldValue = input.copy(text = value)
    SideEffect { if (input != fieldValue) input = fieldValue }
    val visibility = rememberCursorVisibility(fieldValue, editingViewportHeight, stickyHeaderHeight)
    val descriptionStyle = ShowHow.type.editorStepText
    val typography = remember(descriptionStyle) { DescriptionTypography(descriptionStyle) }
    val halfGap = with(LocalDensity.current) { typography.paragraphGap.toDp() / 2 }
    Column(Modifier.fillMaxWidth().padding(top = if (heading) 12.dp else halfGap, bottom = if (heading) halfGap else 14.dp)) {
        Text(label, style = ShowHow.type.editorFieldLabel, color = c.textSecondary)
        BasicTextField(
            value = fieldValue,
            visualTransformation = if (heading) VisualTransformation.None else typography,
            onValueChange = { edited ->
                input = edited
                if (edited.text != value) onChange(edited.text)
            },
            modifier = modifier.fillMaxWidth().padding(top = 4.dp)
                .then(visibility.modifier)
                .semantics { contentDescription = label; if (heading) heading() },
            onTextLayout = visibility::onTextLayout,
            textStyle = style.copy(color = c.textPrimary),
            cursorBrush = SolidColor(if (c.isDark) c.accentStrong else c.accentPrimary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ime),
            keyboardActions = KeyboardActions(onNext = { onIme() }),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = style, color = c.textPlaceholder)
                    inner()
                }
            },
        )
    }
    if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderDivider))
}

/** No photo yet: a dashed box as tall as photo + strip; with the keyboard open it shrinks to the strip. */
@Composable
private fun EmptyMedia(photoH: Dp, imeOpen: Boolean, narrow: Boolean, actions: StepEditorActions, onAddKb: () -> Unit) {
    val h by animateDpAsState(if (imeOpen) 56.dp else photoH + 72.dp, tween(250, easing = Emphasized), label = "emptyH")
    Box(
        // At least photo + strip; large text may need more, so the box grows rather than clipping its buttons.
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().then(if (imeOpen) Modifier.height(h) else Modifier.heightIn(min = h))
            .dashedOutline(16.dp).clip(RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(imeOpen, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) }, label = "empty") { kb ->
            if (kb) {
                Row(
                    Modifier.fillMaxSize().clickable(role = Role.Button, onClick = onAddKb),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(ShIcons.Plus, null, StageColors.iconOnStage, size = 20.dp)
                    Text("Добавить фото", style = ShowHow.type.labelMedium, color = StageColors.textOnStage)
                }
            } else {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Добавьте до ${GuideRules.MAX_PHOTOS_PER_STEP}\u00A0фото\nили опишите шаг текстом",
                        style = ShowHow.type.bodyDefault.copy(fontSize = ShowHow.type.labelMedium.fontSize, lineHeight = ShowHow.type.editorStepText.lineHeight * (21f / 25f)),
                        color = StageColors.textOnStageMuted, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    if (narrow) {
                        Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            StagePill(ShIcons.Camera, "Снять", actions.onCamera, Modifier.fillMaxWidth(), primary = true)
                            StagePill(ShIcons.Images, "Из галереи", actions.onGallery, Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StagePill(ShIcons.Camera, "Снять", actions.onCamera, primary = true)
                            StagePill(ShIcons.Images, "Из галереи", actions.onGallery)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The ink capsule: «‹ Шаг N» and a coral «Шаг N →»; on the first step a muted «Шаг 1» (position, not a
 * button); on the last step «Новый шаг +», dimmed while the step is empty. After a photo removal it
 * shows «Фото удалено · Отменить» with the shared deletion timeout.
 */
@Composable
private fun StepCapsule(state: StepEditorState, actions: StepEditorActions) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val maxCapsuleWidth = maxWidth
    val visibleUndo = if (state.undo) state.undoId ?: 0L else null
    Capsule(Modifier.fillMaxWidth(), style = CapsuleStyle.Strong, arrangement = Arrangement.SpaceBetween) {
        AnimatedContent(
            visibleUndo, Modifier.fillMaxWidth(),
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(if (targetState != null) 120 else 0)) }, label = "capsule",
        ) { undoId ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (undoId != null) {
                    val deadline = state.undoVisibleUntil
                    val remaining = remember(deadline) {
                        deadline?.let { (it - SystemClock.elapsedRealtime()).coerceAtLeast(0) } ?: DeletionUndoTiming.TOTAL_MS
                    }
                    val fade = rememberUndoFade(undoId, remaining, DeletionUndoTiming.FADE_MS)
                    Text("Фото удалено", style = ShowHow.type.labelMedium, color = c().textOnCapsuleStrong,
                        modifier = Modifier.padding(start = 12.dp).then(fade).semantics { liveRegion = LiveRegionMode.Polite })
                    Row(
                        fade.height(48.dp).clip(RoundedCornerShape(24.dp))
                            .clickable(enabled = undoId == visibleUndo, role = Role.Button) { actions.onUndo(undoId) }
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(ShIcons.Undo, null, c().accentPrimary, size = 18.dp)
                        Text("Отменить", style = ShowHow.type.labelLarge, color = c().accentPrimary)
                    }
                } else {
                    // Large text: the coral label gives way to its icon first, then the left label to its arrow.
                    val t = ShowHow.type.labelLarge
                    val leftText = if (state.isFirst) "Шаг 1" else "Шаг ${state.index}"
                    val rightText = if (state.isLast) "Новый шаг" else "Шаг ${state.index + 2}"
                    val leftW = textWidth(leftText, t) + if (state.isFirst) 14.dp else 10.dp + 20.dp + 4.dp + 16.dp
                    val rightW = textWidth(rightText, t) + 20.dp + 8.dp + 20.dp + 16.dp
                    val room = maxCapsuleWidth - 16.dp - 8.dp
                    val rightFull = leftW + rightW <= room
                    val leftFull = rightFull || leftW + 48.dp <= room
                    when {
                        state.isFirst -> Text(
                            "Шаг 1", style = t, color = StageColors.textOnStageMuted, maxLines = 1,
                            modifier = Modifier.padding(start = 14.dp).semantics { contentDescription = "Шаг 1 из ${state.count}" },
                        )
                        else -> CapsuleTool(leftText, actions.onPrev, icon = ShIcons.ChevronLeft, onStrong = true, showLabel = leftFull)
                    }
                    val rightIcon = if (state.isLast) ShIcons.Plus else ShIcons.Forward
                    val onRight = if (state.isLast) actions.onNewStep else actions.onNext
                    val enabled = !(state.isLast && state.isEmpty)
                    if (rightFull) PrimaryButton(rightText, onRight, trailingIcon = rightIcon, enabled = enabled, iconSidePadding = 16.dp)
                    else RoundIconButton(rightIcon, rightText, onRight, Modifier.then(if (enabled) Modifier else Modifier.graphicsLayer { alpha = .4f }),
                        style = RoundButtonStyle.Accent, enabled = enabled)
                }
            }
        }
    }
}

@Composable private fun c() = ShowHow.colors

/** «Снять» / «Из галереи» under the «+» tile: the library card-menu rows. */
@Composable
private fun AddMenu(anchor: Rect, onDismiss: () -> Unit, onCamera: () -> Unit, onGallery: () -> Unit) {
    val d = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Закрыть", onClick = onDismiss))
        BackHandler(onBack = onDismiss)
        val w = 220.dp
        val x = with(d) { anchor.left.toDp() }.coerceAtMost(maxWidth - w - 20.dp).coerceAtLeast(20.dp)
        val y = with(d) { anchor.bottom.toDp() } + 8.dp
        PopupPanel(Modifier.offset { IntOffset(x.roundToPx(), y.roundToPx()) }.width(w), radius = 20.dp, padding = 6.dp, raised = c().isDark) {
            MenuItem(ShIcons.Camera, "Снять", onCamera)
            MenuItem(ShIcons.Images, "Из галереи", onGallery)
        }
    }
}



private val MinHeaderTitle = 96.dp

@Composable
private fun textWidth(text: String, style: androidx.compose.ui.text.TextStyle): Dp {
    val m = rememberTextMeasurer()
    return with(LocalDensity.current) { m.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp() }
}

/** The icon-only «Все шаги» for large text: a 48 dp `stageControl` circle. */
@Composable
private fun StageRound(icon: app.showhow.designsystem.component.ShIcon, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).background(StageColors.bgStageControl)
            .clickable(role = Role.Button, onClickLabel = null, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, StageColors.iconOnStage, size = 20.dp) }
}
