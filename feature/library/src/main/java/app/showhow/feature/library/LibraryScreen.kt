package app.showhow.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.showhow.designsystem.component.CapsuleNotice
import app.showhow.designsystem.component.GuideMeta
import app.showhow.designsystem.component.GuideRow
import app.showhow.designsystem.component.Icon
import app.showhow.designsystem.component.PrimaryButton
import app.showhow.designsystem.component.canvasActionStyle
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.Header
import app.showhow.designsystem.component.HeaderHeight
import app.showhow.designsystem.component.HeaderStyle
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.ShowHow
import app.showhow.model.GuideStatus
import app.showhow.model.GuideSummary
import app.showhow.model.LibrarySort
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback

/** S02 Library with the S03 folder view as its state (Figma «S02 / …», «S03 / …»). */
@Composable
fun LibraryScreen(
    onOpenGuide: (GuideSummary) -> Unit,
    onCreated: (guideId: String) -> Unit,
    onSettings: () -> Unit,
    onExport: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reveal by viewModel.reveal.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    LibraryContent(
        state = state,
        reveal = reveal,
        notice = notice,
        actions = LibraryActions(
            openGuide = onOpenGuide,
            create = { viewModel.create(onCreated) },
            settings = onSettings,
            toggleSort = viewModel::toggleSort,
            openSearch = viewModel::openSearch,
            query = viewModel::setQuery,
            closeSearch = viewModel::closeSearch,
            retry = viewModel::retry,
            openChooser = viewModel::openChooser,
            closeOverlay = viewModel::closeOverlay,
            openFolder = viewModel::openFolder,
            showAll = viewModel::showAll,
            newFolder = viewModel::startNewFolder,
            rename = viewModel::startRename,
            draft = viewModel::setDraft,
            saveName = { viewModel.saveName() },
            requestDelete = viewModel::requestDeleteFolder,
            delete = viewModel::deleteFolder,
            back = { viewModel.back() },
            openMenu = viewModel::openMenu,
            moveChoices = viewModel::showMoveChoices,
            menuBack = viewModel::menuBack,
            moveTo = viewModel::moveTo,
            duplicate = viewModel::duplicate,
            export = onExport,
            requestDeleteGuide = viewModel::requestDeleteGuide,
            deleteGuide = viewModel::deleteGuide,
            requestRevert = viewModel::requestRevert,
            revert = viewModel::revertGuide,
            revealed = viewModel::revealed,
            startSelection = viewModel::startSelection,
            toggleSelected = viewModel::toggleSelected,
            endSelection = viewModel::endSelection,
            requestMoveSelection = viewModel::requestMoveSelection,
            moveSelection = viewModel::moveSelection,
            requestDeleteSelection = viewModel::requestDeleteSelection,
            deleteSelection = viewModel::deleteSelection,
            dismissNotice = viewModel::dismissNotice,
        ),
    )
}

class LibraryActions(
    val openGuide: (GuideSummary) -> Unit = {},
    val create: () -> Unit = {},
    val settings: () -> Unit = {},
    val toggleSort: () -> Unit = {},
    val openSearch: () -> Unit = {},
    val query: (String) -> Unit = {},
    val closeSearch: () -> Unit = {},
    val retry: () -> Unit = {},
    val openChooser: () -> Unit = {},
    val closeOverlay: () -> Unit = {},
    val openFolder: (String) -> Unit = {},
    val showAll: () -> Unit = {},
    val newFolder: () -> Unit = {},
    val rename: () -> Unit = {},
    val draft: (String) -> Unit = {},
    val saveName: () -> Unit = {},
    val requestDelete: () -> Unit = {},
    val delete: () -> Unit = {},
    val back: () -> Unit = {},
    val openMenu: (String) -> Unit = {},
    val moveChoices: () -> Unit = {},
    val menuBack: () -> Unit = {},
    val moveTo: (String?) -> Unit = {},
    val duplicate: () -> Unit = {},
    val export: (String) -> Unit = {},
    val requestDeleteGuide: () -> Unit = {},
    val deleteGuide: () -> Unit = {},
    val requestRevert: () -> Unit = {},
    val revert: () -> Unit = {},
    val revealed: () -> Unit = {},
    val startSelection: () -> Unit = {},
    val toggleSelected: (String) -> Unit = {},
    val endSelection: () -> Unit = {},
    val requestMoveSelection: () -> Unit = {},
    val moveSelection: (String?) -> Unit = {},
    val requestDeleteSelection: () -> Unit = {},
    val deleteSelection: () -> Unit = {},
    val dismissNotice: () -> Unit = {},
)

/** What occupies the capsule's place at the bottom. */
@Composable
fun LibraryContent(
    state: LibraryState,
    actions: LibraryActions,
    reveal: String? = null,
    notice: String? = null,
    now: Long = System.currentTimeMillis(),
) {
    val c = ShowHow.colors
    val folder = state.folder
    val covered = state.overlay != Overlay.NONE
    // The card menu lifts one row over the blurred screen, capsule included (Figma «S02 / Card Menu»).
    val menuOpen = state.overlay == Overlay.GUIDE_MENU || state.overlay == Overlay.MOVE_GUIDE
    val rowBounds = remember { mutableStateMapOf<String, Rect>() }
    // The blur comes and goes with the scrim (200 ms), instead of snapping on the first frame.
    val listBlur by animateDpAsState(if (covered) 6.dp else 0.dp, tween(200), label = "listBlur")
    val capsuleBlur by animateDpAsState(if (menuOpen) 6.dp else 0.dp, tween(200), label = "capsuleBlur")
    val haptics = LocalHapticFeedback.current
    BackHandler(enabled = covered || state.selecting || state.searching || folder != null, onBack = actions.back)

    // A new order, query, folder or leaving search starts the list from the top; returning from a guide
    // keeps the scroll. requestScrollToItem applies on the next measure, so the list does not cling by
    // key to the previous first row (it otherwise jumped to the end after a search was reset).
    val listState = rememberLazyListState()
    val dividerThreshold = with(LocalDensity.current) { 4.dp.toPx() }
    val scrolled by remember(listState, dividerThreshold) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > dividerThreshold }
    }
    val viewKey = "${state.sort}|${state.searching}|${state.query}|${folder?.id}"
    var shownKey by rememberSaveable { mutableStateOf(viewKey) }
    if (viewKey != shownKey) {
        shownKey = viewKey
        listState.requestScrollToItem(0)
    }
    // A new copy lands above the rows in view; without this the list keeps clinging to the old row.
    val revealIndex = reveal?.let { id -> state.items.indexOfFirst { it.id == id } } ?: -1
    if (revealIndex >= 0) {
        listState.requestScrollToItem(revealIndex)
        LaunchedEffect(reveal) { actions.revealed() }
    }

    Box(Modifier.fillMaxSize().background(c.bgCanvas)) {
        // Under a popup or the naming field the screen blurs (scrim blur 6 dp).
        // Modifier.blur works from Android 12; earlier versions keep only the scrim tint.
        Box(Modifier.fillMaxSize().then(if (listBlur > 0.dp) Modifier.blur(listBlur) else Modifier)) {
            val hasRows = !state.loading && !state.failed && !state.isEmpty && state.items.isNotEmpty()
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                if (!hasRows) Spacer(Modifier.height(HeaderHeight))
                when {
                    state.loading -> Unit
                    state.failed -> Message("Не удалось открыть библиотеку", "Инструкции на месте, но их не получилось прочитать.") {
                        PrimaryButton("Повторить", actions.retry, Modifier.padding(top = 20.dp))
                    }
                    // A typed query always gets «Ничего не нашлось», even in an empty library (prototype m.js).
                    state.items.isEmpty() && state.searching && state.query.isNotBlank() ->
                        Message("Ничего не нашлось", "По запросу «${state.query.trim()}» инструкций нет.")
                    state.isEmpty -> Message(
                        "Здесь пока пусто",
                        if (folder != null) "В этой папке нет инструкций." else "В библиотеке пока нет инструкций.",
                    )
                    else -> LazyColumn(
                        state = listState,
                        // Set once, not animated: room for the capsule over the last row.
                        contentPadding = PaddingValues(
                            top = if (hasRows) HeaderHeight else 0.dp,
                            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 96.dp,
                        ),
                    ) {
                        itemsIndexed(state.items, key = { _, g -> g.id }) { i, g ->
                            GuideRow(
                                title = g.title.ifBlank { "Без названия" },
                                untitled = g.title.isBlank(),
                                meta = LibraryDates.format(g.updatedAt, now).let { date ->
                                    // The folder name is left out while that folder is open.
                                    if (g.status == GuideStatus.DRAFT) GuideMeta.Draft(date)
                                    else GuideMeta.Ready(if (folder != null) null else g.folderName, date)
                                },
                                onClick = { if (state.selecting) actions.toggleSelected(g.id) else actions.openGuide(g) },
                                onMore = { actions.openMenu(g.id) },
                                checked = if (state.selecting) g.id in state.selected else null,
                                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); actions.openMenu(g.id) },
                                modifier = Modifier.onGloballyPositioned { rowBounds[g.id] = it.boundsInRoot() },
                                showDivider = i < state.items.lastIndex,
                                cover = { LibraryCover(g.coverPath) },
                            )
                        }
                    }
                }
            }
            val headerStyle = if (hasRows && scrolled) HeaderStyle.Scrolled else HeaderStyle.Canvas
            Header(headerStyle) {
                LibraryHeaderControls(state, actions, headerStyle)
            }
        }

        // Scrim: tapping it cancels the chooser, naming or confirmation; it also blocks the controls under it.
        // Keep one scrim when the card menu becomes a confirmation. It moves below the
        // capsule as the panel starts to unfold, with no overlapping scrim fades.
        AnimatedVisibility(
            covered,
            modifier = Modifier.zIndex(if (menuOpen) 1f else 0f),
            enter = fadeIn(tween(220, easing = Emphasized)),
            exit = fadeOut(tween(240, easing = Fold)),
        ) {
            Box(
                Modifier.fillMaxSize().background(c.bgScrim)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClickLabel = "Закрыть", onClick = actions.closeOverlay),
            )
        }

        CapsuleNotice(notice, actions.dismissNotice, Modifier.align(Alignment.BottomCenter))

        LibraryBottomCapsule(state, actions, capsuleBlur)
        LibraryCardMenu(
            menuOpen = menuOpen,
            anchor = state.menuGuide?.let { rowBounds[it.id] },
            state = state,
            actions = actions,
            now = now,
        )
    }
}

/** Header: sort on the left; settings, or rename and delete inside a folder. */
@Composable
private fun LibraryHeaderControls(state: LibraryState, actions: LibraryActions, headerStyle: HeaderStyle) {
    val c = ShowHow.colors
    val label = if (state.sort == LibrarySort.RECENT) "Недавние" else "А–Я"
    val spoken = if (state.sort == LibrarySort.RECENT) "Сортировка: недавние" else "Сортировка: по названию, А–Я"
    if (state.selecting) {
        // Figma «S02 / Selection»: the count on the left, «Отмена» on the right.
        Row(Modifier.fillMaxSize().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Выбрано: ${state.selected.size}", style = ShowHow.type.labelLarge, color = c.textPrimary,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            Box(
                Modifier.height(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = actions.endSelection).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Отмена", style = ShowHow.type.labelMedium, color = c.textPrimary) }
        }
        return
    }
    Row(Modifier.fillMaxSize().padding(start = 8.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.height(48.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Сменить сортировку", onClick = actions.toggleSort)
                .semantics(mergeDescendants = true) { contentDescription = spoken }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ShIcons.Sort, null, c.iconSecondary, size = 19.dp)
            Spacer(Modifier.width(6.dp))
            Text(label, style = ShowHow.type.labelLarge, color = c.textSecondary)
        }
        Spacer(Modifier.weight(1f))
        val buttonStyle = headerStyle.canvasActionStyle(c.isDark)
        if (state.folder != null) {
            RoundIconButton(ShIcons.Pencil, "Переименовать папку", actions.rename, style = buttonStyle)
            Spacer(Modifier.width(8.dp))
            RoundIconButton(ShIcons.Trash, "Удалить папку", actions.requestDelete, style = buttonStyle, destructive = true)
        } else {
            RoundIconButton(ShIcons.Settings, "Настройки", actions.settings, style = buttonStyle)
        }
    }
}

@Composable
private fun Message(title: String, note: String, extra: @Composable () -> Unit = {}) {
    val c = ShowHow.colors
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 40.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = ShowHow.type.headingDialog, color = c.textPrimary)
        Text(note, style = ShowHow.type.bodyDefault, color = c.textSecondary)
        extra()
    }
}
