package app.showhow.feature.constructor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.ShowHow
import app.showhow.model.Block
import app.showhow.model.GuideRules
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConstructorScreen(
    onBack: () -> Unit,
    onOpenStep: (String) -> Unit,
    onNewStep: (String?, Boolean) -> Unit,
    onCapture: (String?, Boolean) -> Unit,
    onPreview: () -> Unit,
    onComplete: () -> Unit,
    capturedSteps: List<String>?,
    failedCaptures: Int,
    onCaptureConsumed: () -> Unit,
    openGallery: Boolean,
    onGalleryConsumed: () -> Unit,
    viewModel: ConstructorViewModel = hiltViewModel(),
) {
    val guide by viewModel.guide.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val pendingTitle by viewModel.title.collectAsStateWithLifecycle()
    val pendingDescription by viewModel.description.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    val undo by viewModel.undo.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val colors = ShowHow.colors
    val type = ShowHow.type
    val list = rememberLazyListState()
    val headerThreshold = with(LocalDensity.current) { 70.dp.toPx() }
    val dragThreshold = with(LocalDensity.current) { 8.dp.toPx() }
    val dragGap = with(LocalDensity.current) { 24.dp.toPx() }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val titleField = remember { FocusRequester() }
    val descriptionField = remember { FocusRequester() }
    var titleFocused by remember { mutableStateOf(false) }
    var descriptionFocused by remember { mutableStateOf(false) }
    var viewportHeight by remember { mutableIntStateOf(0) }
    val imeVisible = WindowInsets.isImeVisible
    val editingViewport = viewportHeight.takeIf { imeVisible }
    val hideCapsule = imeVisible && (titleFocused || descriptionFocused)
    val shake = remember { Animatable(0f) }
    var titleWarning by remember { mutableIntStateOf(0) }
    var cameraNotice by rememberSaveable { mutableStateOf<String?>(null) }
    NoticeTimeout(cameraNotice) { cameraNotice = null }
    var insertSlot by rememberSaveable { mutableStateOf<String?>(null) }
    var photoMenu by rememberSaveable { mutableStateOf(false) }
    var rowMenu by rememberSaveable { mutableStateOf<String?>(null) }
    var moving by rememberSaveable { mutableStateOf<String?>(null) }
    var foldersOpen by rememberSaveable { mutableStateOf(false) }
    var sectionName by rememberSaveable { mutableStateOf<String?>(null) }
    var sectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var sectionAnchor by rememberSaveable { mutableStateOf<String?>(null) }
    var sectionBefore by rememberSaveable { mutableStateOf(false) }
    var photoAnchor by rememberSaveable { mutableStateOf<String?>(null) }
    var photoBefore by rememberSaveable { mutableStateOf(false) }
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragOrigin by remember { mutableFloatStateOf(0f) }
    var dragPitch by remember { mutableFloatStateOf(0f) }
    var didDrag by remember { mutableStateOf(false) }
    var pendingDrop by remember { mutableStateOf<RowDrop?>(null) }
    val rowTops = remember { mutableStateMapOf<String, Float>() }
    val rowHeights = remember { mutableStateMapOf<String, Int>() }
    val rowShifts = remember { mutableStateMapOf<String, State<Float>>() }
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible && (titleFocused || descriptionFocused)) focus.clearFocus()
        wasImeVisible = imeVisible
    }
    var rootTop by remember { mutableFloatStateOf(0f) }
    val current = guide
    val persisted = remember(current?.blocks, hidden) {
        current?.blocks.orEmpty().filterNot { it.id in hidden || (it is Block.Step && GuideRules.isStepEmpty(it)) }
    }
    val blocks = remember(persisted, sectionName, sectionId, sectionAnchor, sectionBefore) {
        val name = sectionName ?: return@remember persisted
        val heading = Block.Section(sectionId ?: NewSection, name)
        if (sectionId != null) persisted.map { if (it.id == sectionId) heading else it }
        else persisted.toMutableList().apply {
            val anchor = indexOfFirst { it.id == sectionAnchor }
            add(if (anchor < 0) size else if (sectionBefore) anchor else anchor + 1, heading)
        }
    }
    val rows = remember(blocks) { feedRows(blocks) }
    val valid = persisted.any { it is Block.Step }
    val title = pendingTitle ?: current?.title.orEmpty()
    val description = pendingDescription ?: current?.description.orEmpty().ifBlank { "" }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        viewModel.importGallery(Insertion(photoAnchor, photoBefore), uris)
    }
    fun launchPicker() = picker.launch(
        PickVisualMediaRequest.Builder().setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly)
            .setOrderedSelection(true).build(),
    )
    LaunchedEffect(openGallery) {
        if (openGallery) {
            onGalleryConsumed()
            launchPicker()
        }
    }
    LaunchedEffect(capturedSteps) {
        if (capturedSteps != null) {
            viewModel.acceptCapture(capturedSteps, failedCaptures)
            onCaptureConsumed()
        }
    }
    LaunchedEffect(current?.id, persisted.isEmpty()) {
        if (current != null && persisted.isEmpty()) insertSlot = EndSlot
    }
    LaunchedEffect(titleWarning) {
        if (titleWarning > 0) {
            list.scrollToItem(0)
            withFrameNanos { }
            titleField.requestFocus()
            keyboard?.show()
            shake.animateTo(0f, keyframes {
                durationMillis = 500
                0f at 0
                1f at 65
                -1f at 130
                0.7f at 200
                -0.5f at 285
            })
        }
    }
    fun closeInsert() {
        insertSlot = null
        photoMenu = false
    }
    fun dismissSection() {
        keyboard?.hide()
        focus.clearFocus()
        sectionName = null
        sectionId = null
    }
    fun startSection(at: Insertion, section: Block.Section? = null) {
        closeInsert()
        rowMenu = null
        sectionId = section?.id
        sectionAnchor = at.anchorId
        sectionBefore = at.before
        sectionName = section?.title.orEmpty()
    }
    val requestSeries = rememberSeriesCameraRequest(
        onGranted = { at ->
            photoAnchor = at.anchorId
            photoBefore = at.before
            closeInsert()
            viewModel.navigate { onCapture(at.anchorId, at.before) }
        },
        onDenied = {
            cameraNotice = "Доступ к камере не выдан. Разрешите его в настройках Android или выберите фото из галереи."
        },
    )
    val insertActions = InsertActions(
        newStep = { at -> closeInsert(); viewModel.navigate { onNewStep(at.anchorId, at.before) } },
        newSection = { startSection(it) },
        fromPhotos = { photoMenu = true },
        back = { photoMenu = false },
        capture = requestSeries,
        gallery = { at ->
            photoAnchor = at.anchorId
            photoBefore = at.before
            closeInsert()
            launchPicker()
        },
    )
    fun leave() {
        focus.clearFocus()
        viewModel.leave(onBack)
    }
    BackHandler {
        when {
            sectionName != null -> dismissSection()
            foldersOpen -> foldersOpen = false
            rowMenu != null -> rowMenu = null
            moving != null -> moving = null
            insertSlot != null && persisted.isNotEmpty() -> closeInsert()
            else -> leave()
        }
    }

    val scrollDirection by remember {
        derivedStateOf {
            val center = dragOrigin + dragOffset
            val info = list.layoutInfo
            when {
                dragId == null || !didDrag || pendingDrop != null -> 0
                center < info.viewportStartOffset + 70 -> -1
                center > info.viewportEndOffset - 108 -> 1
                else -> 0
            }
        }
    }
    LaunchedEffect(scrollDirection, dragId) {
        while (scrollDirection != 0 && dragId != null) {
            list.scrollBy(scrollDirection * 8f)
            delay(16)
        }
    }

    val condensed by remember(headerThreshold) {
        derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > headerThreshold }
    }
    fun dragTarget(): Int {
        val center = dragOrigin + dragOffset
        val source = rows.indexOfFirst { it.block.id == dragId }
        val visible = list.layoutInfo.visibleItemsInfo.filter { it.index in 1..rows.size }
        val first = visible.firstOrNull()?.let { it.index - 1 } ?: return source
        val preceding = first - if (source in 0 until first) 1 else 0
        return (preceding + visible.count { item ->
            item.key != dragId && center > item.offset + (rowHeights[item.key as String] ?: item.size) / 2f
        }).coerceIn(0, rows.lastIndex)
    }

    val rowIndex = rows.indexOfFirst { it.block.id == moving }
    val draggedIndex = rows.indexOfFirst { it.block.id == dragId }
    val drop = pendingDrop
    val targetIndex = when {
        draggedIndex < 0 -> -1
        drop == null -> dragTarget()
        drop.targetId == null -> draggedIndex
        else -> rows.indexOfFirst { it.block.id == drop.targetId }
    }
    val dropCommitted = drop?.isCommitted(draggedIndex, targetIndex) == true
    val dragging = dragId != null && didDrag && !dropCommitted
    if (dropCommitted && drop != null) {
        SideEffect {
            // Hold the landing position through the keyed list's change of order.
            list.requestScrollToItem(draggedIndex + 1, drop.scrollOffset(dragPitch - dragGap).roundToInt())
            dragId = null
            pendingDrop = null
        }
    }
    LaunchedEffect(drop, draggedIndex < 0, targetIndex < 0) {
        if (drop != null && (draggedIndex < 0 || targetIndex < 0)) {
            dragId = null
            pendingDrop = null
        }
    }
    LaunchedEffect(drop) {
        val sourceId = dragId ?: return@LaunchedEffect
        val landing = drop ?: return@LaunchedEffect
        Animatable(dragOffset).animateTo(landing.center - dragOrigin, tween(200)) { dragOffset = value }
        val targetId = landing.targetId
        if (targetId == null) {
            dragId = null
            pendingDrop = null
        } else {
            viewModel.move(sourceId, targetId, landing.before) {
                val info = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == sourceId }
                val center = info?.let { it.offset + (rowHeights[sourceId] ?: it.size) / 2f } ?: dragOrigin
                pendingDrop = RowDrop(targetId = null, before = false, center = center)
            }
        }
    }
    val dragRailId = dragId?.takeIf { dragging }
    val rowIds = remember(rows) { rows.map { it.block.id } }
    val railHasEndInsert = moving == null && !dragging
    LaunchedEffect(rowIndex) {
        if (rowIndex >= 0 && list.layoutInfo.visibleItemsInfo.none { it.key == moving }) {
            list.animateScrollToItem(rowIndex + 1)
        }
    }
    val modal = rowMenu != null || foldersOpen || sectionName != null
    val focusMenuId = rowMenu ?: dragId?.takeUnless { didDrag }
    val visuallyModal = modal || focusMenuId != null
    val listBlur by animateDpAsState(if (visuallyModal) 6.dp else 0.dp, tween(200), label = "constructor scrim blur")
    val capsuleBlur by animateDpAsState(if (focusMenuId != null) 6.dp else 0.dp, tween(200), label = "constructor capsule blur")
    Box(Modifier.fillMaxSize().background(colors.bgCanvas).navigationBarsPadding().imePadding()) {
        Box(Modifier.fillMaxSize().then(if (listBlur > 0.dp) Modifier.blur(listBlur) else Modifier)) {
            if (current != null) LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding().onSizeChanged { viewportHeight = it.height }
                    .then(if (imeVisible && !modal && !list.canScrollBackward) {
                        Modifier.editorSwipe(current.id, dismissKeyboard = true) { focus.clearFocus(); keyboard?.hide() }
                    } else Modifier)
                    .then(if (dragRailId != null) {
                        Modifier.dragRail(list, rowIds, dragRailId, rowHeights, rowShifts, colors.borderRail)
                    } else Modifier),
                state = list, userScrollEnabled = pendingDrop == null,
                contentPadding = PaddingValues(top = HeaderHeight, bottom = if (hideCapsule) 16.dp else 94.dp),
            ) {
                item("guide-fields") {
                    val descriptionStyle = type.bodyDefault.copy(lineHeight = 23.sp)
                    val typography = remember(descriptionStyle) { DescriptionTypography(descriptionStyle) }
                    val fieldGap = with(LocalDensity.current) { typography.paragraphGap.toDp() }
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(fieldGap)) {
                        ConstructorField(title, viewModel::editTitle, "Название инструкции",
                            type.labelLarge.copy(fontSize = 28.sp, lineHeight = 34.sp,
                                letterSpacing = (-0.02f).em, fontWeight = FontWeight.Bold),
                            Modifier.focusRequester(titleField).onFocusChanged { titleFocused = it.isFocused }
                                .graphicsLayer { translationX = shake.value * 5.dp.toPx() },
                            editingViewportHeight = editingViewport,
                            onNext = { descriptionField.requestFocus() })
                        ConstructorField(description, viewModel::editDescription, "Описание, если нужно",
                            descriptionStyle,
                            Modifier.focusRequester(descriptionField).onFocusChanged { descriptionFocused = it.isFocused },
                            editingViewportHeight = editingViewport, transformation = typography)
                    }
                }
                itemsIndexed(rows, key = { _, row -> row.block.id }) { index, row ->
                    val block = row.block
                    val selected = moving == block.id || (dragging && dragId == block.id)
                    val displacement = animateFloatAsState(
                        when {
                            targetIndex < 0 || draggedIndex < 0 -> 0f
                            index > draggedIndex && index <= targetIndex -> -dragPitch
                            index < draggedIndex && index >= targetIndex -> dragPitch
                            else -> 0f
                        },
                        tween(200), label = "constructor row",
                    )
                    val displaced by displacement
                    DisposableEffect(block.id, displacement) {
                        rowShifts[block.id] = displacement
                        onDispose { rowShifts.remove(block.id); rowHeights.remove(block.id) }
                    }
                    val offset = if (!dragging) 0f else if (dragId == block.id) {
                        val info = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == block.id }
                        dragOrigin + dragOffset - (info?.let { it.offset + (rowHeights[block.id] ?: it.size) / 2f } ?: dragOrigin)
                    } else displaced
                    val actions = RowActions(
                        onOpen = {
                            if (imeVisible) {
                                focus.clearFocus()
                                keyboard?.hide()
                            } else if (block is Block.Step && moving == null) {
                                viewModel.navigate { onOpenStep(block.id) }
                            }
                        },
                        onMenu = {
                            if (moving == null) {
                                focus.clearFocus()
                                closeInsert()
                                rowMenu = block.id
                            }
                        },
                        onDragStart = {
                            val info = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == block.id }
                            if (!busy && moving == null && pendingDrop == null && info != null) {
                                closeInsert()
                                val height = rowHeights[block.id] ?: info.size
                                dragOrigin = info.offset + height / 2f
                                dragOffset = 0f
                                didDrag = false
                                dragPitch = height + dragGap
                                dragId = block.id
                            }
                        },
                        onDrag = {
                            if (dragId == block.id && pendingDrop == null) {
                                dragOffset += it
                                if (kotlin.math.abs(dragOffset) >= dragThreshold) didDrag = true
                            }
                        },
                        onDragEnd = { cancelled ->
                            if (dragId == block.id && pendingDrop == null) {
                                val destination = dragTarget()
                                if (!didDrag) {
                                    if (!cancelled) {
                                        focus.clearFocus()
                                        rowMenu = block.id
                                    }
                                    dragId = null
                                } else {
                                    val target = rows.getOrNull(destination)?.block?.id?.takeIf { !cancelled && it != block.id }
                                    val info = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == (target ?: block.id) }
                                    val height = dragPitch - dragGap
                                    val before = destination < index
                                    val center = info?.let {
                                        val targetHeight = rowHeights[target ?: block.id] ?: it.size
                                        landingCenter(it.offset, targetHeight, height, after = target != null && !before)
                                    }
                                    pendingDrop = RowDrop(target?.takeIf { center != null }, before, center ?: dragOrigin)
                                }
                            }
                        },
                    )
                    Column(Modifier.zIndex(if (dragging && dragId == block.id) 1f else 0f)) {
                        Box(Modifier.onGloballyPositioned {
                            rowTops[block.id] = it.positionInRoot().y
                            rowHeights[block.id] = it.size.height
                        }) {
                            GuideFeedRow(row, index == 0, selected, block.id in recent, offset, actions,
                                showMenu = moving == null && sectionName == null, enabled = !busy && !modal,
                                drawRail = !dragging && (rows.size > 1 || railHasEndInsert),
                                last = !railHasEndInsert && index == rows.lastIndex, animateLift = true)
                        }
                        if (index < rows.lastIndex && moving == null && dragging) {
                            Spacer(Modifier.height(24.dp))
                        } else if (index < rows.lastIndex && moving == null) {
                            InsertGap(
                                Insertion(block.id), end = false, drawRail = true, label = false,
                                open = insertSlot == block.id, photos = photoMenu, enabled = !busy,
                                toggle = {
                                    focus.clearFocus()
                                    photoMenu = false
                                    insertSlot = if (insertSlot == block.id) null else block.id
                                },
                                actions = insertActions,
                            )
                        }
                    }
                }
                if (moving == null && !dragging) item(EndSlot) {
                    InsertGap(
                        Insertion(), end = true, drawRail = rows.isNotEmpty(), label = rows.size <= 1,
                        open = insertSlot == EndSlot, photos = photoMenu, enabled = !busy,
                        toggle = {
                            focus.clearFocus()
                            photoMenu = false
                            insertSlot = if (insertSlot == EndSlot && rows.isNotEmpty()) null else EndSlot
                        },
                        actions = insertActions,
                    )
                }
            }
            val headerStyle = if (condensed) HeaderStyle.Scrolled else HeaderStyle.Canvas
            val buttonStyle = headerStyle.canvasActionStyle(colors.isDark)
            Header(headerStyle) {
                RoundIconButton(ShIcons.Back, "Назад", ::leave, Modifier.align(Alignment.CenterStart).padding(start = 20.dp), style = buttonStyle, enabled = !busy)
                RoundIconButton(ShIcons.FileText, "Предпросмотр PDF", {
                    focus.clearFocus()
                    viewModel.navigate(onPreview)
                }, Modifier.align(Alignment.CenterEnd).padding(end = 20.dp), style = buttonStyle, enabled = !busy && current != null)
                if (condensed) {
                    Text(title.ifBlank { "Без названия" }, Modifier.align(Alignment.Center).padding(horizontal = 80.dp),
                        style = type.labelMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Box(Modifier.matchParentSize().statusBarsPadding()) {
            Box(Modifier.matchParentSize().onGloballyPositioned { rootTop = it.positionInRoot().y })
            AnimatedVisibility(
                visible = visuallyModal,
                modifier = Modifier.matchParentSize().zIndex(if (focusMenuId != null) 1f else 0f),
                enter = fadeIn(tween(220, easing = FocusMenuEasing)),
                exit = fadeOut(tween(240)),
            ) {
                val dismiss = if (modal) Modifier.clickable(interactionSource = null, indication = null, onClickLabel = "Закрыть") {
                    when {
                        sectionName != null -> dismissSection()
                        foldersOpen -> foldersOpen = false
                        else -> rowMenu = null
                    }
                } else Modifier
                Box(Modifier.fillMaxSize().background(colors.bgScrim).then(dismiss))
            }
            val liftedIndex = rows.indexOfFirst { it.block.id == focusMenuId }
            val lifted = rows.getOrNull(liftedIndex)
            val liftedTop = focusMenuId?.let(rowTops::get)
            if (lifted != null && liftedTop != null) {
                val block = lifted.block
                val shift = remember(block.id) { Animatable(-8f) }
                val density = LocalDensity.current
                LaunchedEffect(shift) { shift.animateTo(0f, tween(200, easing = FocusMenuEasing)) }
                FocusMenuLayout(
                    (liftedTop - rootTop).roundToInt(), 72.dp, 20.dp, 88.dp,
                    menuWidth = if (block is Block.Step) 232.dp else 248.dp,
                    modifier = Modifier.zIndex(2f),
                    card = {
                        GuideFeedRow(lifted, first = false, selected = true, recent = false, offset = 0f,
                            actions = RowActions({}, {}, {}, {}, {}), showMenu = false, enabled = false,
                            drawRail = false, liftShadow = false,
                            contentShift = { with(density) { shift.value.dp.toPx() } })
                    },
                    menu = {
                        ConstructorRowMenu(block, liftedIndex > 0 && rows[liftedIndex - 1].block is Block.Section,
                            onOpen = { rowMenu = null; viewModel.navigate { onOpenStep(block.id) } },
                            onNextStep = { rowMenu = null; viewModel.navigate { onNewStep(block.id, false) } },
                            onDuplicate = { rowMenu = null; viewModel.duplicate(block.id) },
                            onSection = {
                                if (block is Block.Section) startSection(Insertion(), block)
                                else startSection(Insertion(block.id, true))
                            },
                            onMove = { rowMenu = null; moving = block.id },
                            onDelete = { rowMenu = null; viewModel.delete(block) })
                    },
                )
            }
            val capsuleBottom = when {
                sectionName == null -> 10.dp
                imeVisible -> 8.dp
                else -> 16.dp
            }
            if (current != null) Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .then(if (capsuleBlur > 0.dp) Modifier.blur(capsuleBlur, BlurredEdgeTreatment.Unbounded) else Modifier)
                    .padding(horizontal = 20.dp).padding(bottom = capsuleBottom),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val warning = cameraNotice ?: error ?: if (titleWarning > 0 && title.isBlank()) "Назовите инструкцию, чтобы закончить" else null
                if (warning != null) Notice(warning, Modifier.fillMaxWidth(), onDismiss = {
                    if (cameraNotice != null) cameraNotice = null
                    else {
                        viewModel.error.value = null
                        titleWarning = 0
                    }
                })
                val editingSection = sectionName
                val moved = rows.getOrNull(rowIndex)
                when {
                    editingSection != null -> FloatingNameField(
                        name = editingSection,
                        placeholder = "Название раздела",
                        inputLabel = "Название раздела",
                        cancelLabel = if (sectionId == null) "Отменить создание раздела" else "Отменить переименование раздела",
                        maxLength = 40,
                        blankMessage = "Введите название раздела",
                        onNameChange = { sectionName = it },
                        onCancel = ::dismissSection,
                        onDone = { name ->
                            viewModel.saveSection(sectionId, Insertion(sectionAnchor, sectionBefore), name, ::dismissSection)
                        },
                    )
                    moved != null -> MoveCapsule(
                        label = (moved.block as? Block.Section)?.title ?: "Шаг ${moved.count}",
                        up = rows.getOrNull(rowIndex - 1)?.let { target ->
                            { viewModel.move(moved.block.id, target.block.id, true) }
                        },
                        down = rows.getOrNull(rowIndex + 1)?.let { target ->
                            { viewModel.move(moved.block.id, target.block.id, false) }
                        },
                        done = { moving = null },
                    )
                    hideCapsule -> Unit
                    undo != null -> {
                        val action = checkNotNull(undo)
                        key(action) { ConstructorUndoCapsule(action) { viewModel.undo(action) } }
                    }
                    else -> {
                        if (foldersOpen) FolderPanel(current.folderId, folders) { folder ->
                            foldersOpen = false
                            viewModel.setFolder(folder)
                        }
                        ConstructorCapsule(
                            folders.firstOrNull { it.folder.id == current.folderId }?.folder?.name ?: "Без папки",
                            enabled = !busy && valid,
                            hugging = foldersOpen,
                            onFolder = { focus.clearFocus(); closeInsert(); foldersOpen = !foldersOpen },
                            done = {
                                focus.clearFocus()
                                viewModel.complete(onComplete) { titleWarning++ }
                            },
                        )
                    }
                }
            }
        }
    }
}

private const val EndSlot = "end-of-guide"
private const val NewSection = "new-section"

