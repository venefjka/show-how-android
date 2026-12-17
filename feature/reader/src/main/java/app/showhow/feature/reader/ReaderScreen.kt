package app.showhow.feature.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.model.Block
import app.showhow.model.Guide

@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onPreview: () -> Unit,
    onEditGuide: () -> Unit,
    onEditStep: (String) -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val currentId by viewModel.currentStep.collectAsStateWithLifecycle()
    val lastId by viewModel.lastStep.collectAsStateWithLifecycle()
    val notice by viewModel.positionNotice.collectAsStateWithLifecycle()
    val guide = data?.guide
    LightStatusIcons()
    if (guide == null) {
        Box(Modifier.fillMaxSize().background(ShowHow.colors.bgSurface)) {
            ReaderHeader(false, false, onBack, onPreview, onEditGuide, editEnabled = false)
            if (data != null) Text("Инструкция недоступна", Modifier.align(Alignment.Center).padding(horizontal = 20.dp),
                style = ShowHow.type.bodyDefault, color = ShowHow.colors.textSecondary)
        }
        return
    }

    val blocks = remember(guide.blocks) { readableBlocks(guide.blocks) }
    val steps = remember(blocks) { readingSteps(blocks) }
    val rows = remember(blocks) { feedRows(blocks) }
    val index = steps.indexOfFirst { it.step.id == currentId }
    val item = steps.getOrNull(index)
    val back = if (item == null) onBack else viewModel::showContents
    val previous: () -> Unit = {
        if (index > 0) viewModel.openStep(steps[index - 1].step.id) else viewModel.showContents()
    }
    val next: () -> Unit = {
        if (index < steps.lastIndex) viewModel.openStep(steps[index + 1].step.id)
        else viewModel.finishReading()
    }
    BackHandler(enabled = item != null, onBack = back)

    key(item?.step?.id) {
        ReaderPage(
            guide, data?.folderName, rows, steps, index,
            resumeIndex = resumeStepIndex(steps, lastId),
            onBack = back,
            onPreview = onPreview,
            onEdit = { if (item == null) onEditGuide() else onEditStep(item.step.id) },
            onOpenStep = viewModel::openStep, onPrevious = previous, onNext = next,
            notice = notice, dismissNotice = { viewModel.positionNotice.value = null },
        )
    }
}

private const val StageItemKey = "reader-stage"

@Composable
internal fun ReaderPage(
    guide: Guide,
    folderName: String?,
    rows: List<FeedRow>,
    steps: List<ReadStep>,
    index: Int,
    resumeIndex: Int,
    onBack: () -> Unit,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onOpenStep: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    notice: String?,
    dismissNotice: () -> Unit,
) {
    val colors = ShowHow.colors
    val item = steps.getOrNull(index)
    val contents = item == null
    val cover = remember(steps, contents) {
        if (contents) steps.firstNotNullOfOrNull { it.step.photos.firstOrNull() } else null
    }
    val photos = item?.step?.photos.orEmpty()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedIndex = photos.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    var viewerOpen by rememberSaveable { mutableStateOf(false) }
    // The contents cover opens as a single photo, even when its source step has several.
    val viewerPhotos = if (cover != null) listOf(cover) else photos
    val showViewer = viewerOpen && viewerPhotos.isNotEmpty()
    var photoBounds by remember { mutableStateOf(Rect.Zero) }
    var pageBounds by remember { mutableStateOf(Rect.Zero) }
    val list = rememberLazyListState()
    val headerBottom = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + HeaderHeight
    val headerPx = with(LocalDensity.current) { headerBottom.toPx() }
    val stageBottomPx = {
        val layout = list.layoutInfo
        val stage = layout.visibleItemsInfo.firstOrNull { it.key == StageItemKey }
        if (stage == null) headerPx else (stage.offset + stage.size - layout.viewportStartOffset).toFloat()
    }
    val bottomSpace = 94.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val sheetSwipe = if (item != null) {
        Modifier.editorSwipe(item.step.id) { direction ->
            if (direction < 0) onPrevious() else if (index < steps.lastIndex) onNext()
        }
    } else Modifier

    BoxWithConstraints(Modifier.fillMaxSize().background(colors.bgSurface).stageBackdrop(stageBottomPx)
        .onGloballyPositioned { pageBounds = it.boundsInRoot() }) {
        val frameWidth = maxWidth - StagePhotoFrame.SideInset * 2
        val defaultMediaHeight = photoHeight(frameWidth, maxHeight)
        val mediaSpacing = StagePhotoFrame.HeaderGap + 16.dp + if (photos.size > 1) 72.dp else 0.dp
        val mediaHeight = if (item?.isPhotoOnly == true) {
            val labelLines = if (item.section.isNullOrBlank()) 1 else 2
            // Leave room for the step label, optional section and progress bar above navigation.
            val stepInfoHeight = 30.dp + with(LocalDensity.current) { ShowHow.type.labelSmall.lineHeight.toDp() } * labelLines
            (maxHeight - headerBottom - mediaSpacing - stepInfoHeight - bottomSpace)
                .coerceAtLeast(defaultMediaHeight)
        } else defaultMediaHeight
        val hasMedia = if (contents) cover != null else photos.isNotEmpty()
        val stageHeight = headerBottom + if (hasMedia) {
            mediaHeight + mediaSpacing
        } else StepSheetFrame.HeaderGap
        val minSheetHeight = (maxHeight - stageHeight - bottomSpace).coerceAtLeast(0.dp)
        val readingSemantics = if (showViewer) Modifier.semantics { hideFromAccessibility() } else Modifier
        Box(Modifier.fillMaxSize().then(readingSemantics)) {
            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = bottomSpace)) {
                item(key = StageItemKey) {
                    ReaderStage(
                        cover?.imagePath, photos, selectedIndex, mediaHeight, headerBottom,
                        onSelect = { selectedId = photos[it].id },
                        photoModifier = Modifier.onGloballyPositioned { photoBounds = it.boundsInRoot() },
                        onOpenPhoto = { viewerOpen = true },
                    )
                }
                if (contents) {
                    item("reader-intro") {
                        ReaderSheet {
                            ContentsIntro(guide, folderName)
                            if (steps.isEmpty()) Text("Шагов пока нет", style = ShowHow.type.bodyDefault, color = colors.textSecondary)
                        }
                    }
                    itemsIndexed(rows, key = { _, row -> row.block.id }) { rowIndex, row ->
                        val open = (row.block as? Block.Step)?.let { step -> { onOpenStep(step.id) } }
                        GuideFeedRow(row, first = rowIndex == 0, selected = false, recent = false, offset = 0f,
                            showMenu = false, enabled = true, last = rowIndex == rows.lastIndex,
                            drawRail = rows.size > 1, onRead = open, markerBackground = colors.bgSurface)
                    }
                } else if (item != null) {
                    item("reader-step-text") {
                        ReaderSheet(sheetSwipe.heightIn(min = minSheetHeight)) { StepText(item, index, steps.size) }
                    }
                }
            }
            if (hasMedia) {
                StagePhotoEdge(
                    headerBottom, { mediaHeight },
                    scrollUpPx = {
                        if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat()
                        else Float.POSITIVE_INFINITY
                    },
                    modifier = Modifier.matchParentSize(),
                )
            }
            StepSheetEdge(
                headerBottom, StageColors.bgStage,
                sheetTopPx = { if (list.layoutInfo.visibleItemsInfo.isEmpty()) Float.POSITIVE_INFINITY else stageBottomPx() },
                modifier = Modifier.matchParentSize(),
            )
            ReaderHeader(contents, index > 0, onBack, onPreview, onEdit)
            CapsuleNotice(notice, dismissNotice, Modifier.align(Alignment.BottomCenter))
            Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                if (contents) ContentsCapsule(steps.size, resumeIndex > 0) {
                    steps.getOrNull(resumeIndex)?.step?.id?.let(onOpenStep)
                } else ReadingCapsule(index, steps.size, onPrevious, onNext)
            }
        }
        if (showViewer) {
            ReaderPhotoViewer(
                viewerPhotos, selectedIndex,
                source = photoBounds.translate(-pageBounds.topLeft),
                onSelect = { selectedId = photos[it].id },
                onClose = { viewerOpen = false },
                isCover = contents,
            )
        }
    }
}
