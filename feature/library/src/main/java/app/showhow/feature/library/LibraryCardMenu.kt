package app.showhow.feature.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.zIndex
import app.showhow.designsystem.component.focusMenuCardTop
import app.showhow.designsystem.component.FocusMenuEasing
import app.showhow.designsystem.component.focusMenuShadow
import app.showhow.designsystem.component.GuideMeta
import app.showhow.designsystem.component.GuideRow
import app.showhow.designsystem.component.MenuItem
import app.showhow.designsystem.component.PopupPanel
import app.showhow.designsystem.component.PopupSeparator
import app.showhow.designsystem.component.RoundButtonStyle
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.elevation
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.ShowHow
import app.showhow.model.GuideStatus
import app.showhow.model.GuideSummary

@Composable
internal fun LibraryCardMenu(
    menuOpen: Boolean,
    anchor: Rect?,
    state: LibraryState,
    actions: LibraryActions,
    now: Long,
) {
    val menuGuide = state.menuGuide
    // Kept while the menu fades out, so it does not vanish with the guide it belonged to.
    var shownMenu by remember { mutableStateOf<Triple<GuideSummary, Rect, LibraryState>?>(null) }
    if (menuOpen && menuGuide != null && anchor != null) shownMenu = Triple(menuGuide, anchor, state)
    val visibleMenu = shownMenu?.takeIf { !menuOpen || it.first.id == menuGuide?.id }
    // A different card starts a new transition. Only closing may keep the previous content.
    key(visibleMenu?.first?.id) {
        AnimatedVisibility(
            menuOpen && visibleMenu != null,
            modifier = Modifier.zIndex(2f),
            enter = fadeIn(tween(220, easing = Emphasized)),
            exit = fadeOut(tween(150)),
        ) {
            visibleMenu?.let { (g, row, menuState) -> CardMenu(g, row, menuState, actions, now) }
        }
    }
}

/**
 * Card menu: the row lifts onto an opaque focus card inside the 20 dp
 * margins; the panel (70 % of the width, right-aligned) sits 8 dp below it, or above when there is no
 * room. «Поместить в папку» swaps the actions for destinations and adds a round Back on the left.
 */
@Composable
private fun AnimatedVisibilityScope.CardMenu(g: GuideSummary, row: Rect, state: LibraryState, actions: LibraryActions, now: Long) {
    val c = ShowHow.colors
    val density = LocalDensity.current
    val moving = state.overlay == Overlay.MOVE_GUIDE
    val menuTransition = updateTransition(moving, label = "menuList")
    val showsFolders = moving || menuTransition.currentState
    val folderRows = if (showsFolders) state.folders.map { it.folder.id to it.folder.name } else emptyList()
    // Keep the preferred width while the same rows are being positioned or animated.
    // Recalculate when either list changes or the outgoing list leaves the transition.
    val preferredWidths = remember(
        density, LocalLayoutDirection.current, ShowHow.type.labelMedium,
        moving, menuTransition.currentState, folderRows, g.folderId, g.status, g.hasRestorePoint,
    ) { mutableMapOf<Constraints, Int>() }
    val popupElevation = if (c.isDark) Elevation.PopupDark else Elevation.Popup
    val popupShape = RoundedCornerShape(20.dp)
    // The lifted row is inset by 8 dp. Start with its content aligned to the original row.
    val focusContentShift = transition.animateFloat(
        transitionSpec = { tween(if (targetState == EnterExitState.PostExit) 150 else 200, easing = FocusMenuEasing) },
        label = "focus card content",
    ) { if (it == EnterExitState.Visible) 0f else -8f }
    val panelRise = transition.animateFloat(
        transitionSpec = { tween(220, easing = Emphasized) },
        label = "panel rise",
    ) { if (it == EnterExitState.PreEnter) 1f else 0f }
    val backEnter = tween<Float>(105, delayMillis = 70)
    val backExit = tween<Float>(90)
    val backShadowAlpha = animateFloatAsState(
        if (moving) 1f else 0f,
        animationSpec = if (moving) backEnter else backExit,
        label = "back shadow",
    )
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            // Focus card: concentric with the 64 dp cover, 2 dp inside the row top and bottom.
            Box(
                Modifier.clip(popupShape).background(c.bgSurface),
                contentAlignment = Alignment.Center,
            ) {
                GuideRow(
                    title = g.title.ifBlank { LibraryViewModel.UNTITLED },
                    untitled = g.title.isBlank(),
                    meta = LibraryDates.format(g.updatedAt, now).let { date ->
                        if (g.status == GuideStatus.DRAFT) GuideMeta.Draft(date)
                        else GuideMeta.Ready(if (state.folder != null) null else g.folderName, date)
                    },
                    onClick = {}, onMore = {}, lifted = true,
                    modifier = Modifier.wrapContentHeight(unbounded = true)
                        .graphicsLayer { translationX = focusContentShift.value.dp.toPx() }
                        .clearAndSetSemantics { },
                    cover = { LibraryCover(g.coverPath) },
                )
            }
            // The panel rises (220 ms); the focus card stays on its row.
            PopupPanel(
                radius = 20.dp, padding = 6.dp, shadow = false,
                modifier = Modifier.semantics { paneTitle = "Действия инструкции" },
            ) {
                // «Поместить в папку» swaps the list in place: the panel resizes and the lists cross-fade.
                Column(
                    Modifier.weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                  // One after the other: overlapped, the two lists read as a jumble of rows.
                  menuTransition.AnimatedContent(
                      transitionSpec = {
                          fadeIn(tween(100, delayMillis = 70)) togetherWith fadeOut(tween(70)) using
                              SizeTransform(clip = false) { _, _ -> tween(175, easing = Emphasized) }
                      },
                  ) { moving ->
                   Column {
                    if (moving) {
                        state.folders.forEach { f ->
                            MenuItem(ShIcons.Folder, f.folder.name, { actions.moveTo(f.folder.id) }, checked = f.folder.id == g.folderId)
                        }
                        if (state.folders.isNotEmpty()) PopupSeparator()
                        MenuItem(ShIcons.Folder, "Без папки", { actions.moveTo(null) }, checked = g.folderId == null)
                    } else {
                        MenuItem(ShIcons.CircleCheck, "Выбрать", actions.startSelection)
                        MenuItem(ShIcons.Folder, "Поместить в папку", actions.moveChoices)
                        MenuItem(ShIcons.Copy, "Создать копию", actions.duplicate)
                        MenuItem(ShIcons.ExportUp, "Экспортировать", { actions.export(g.id) })
                        if (g.status == GuideStatus.DRAFT && g.hasRestorePoint) {
                            MenuItem(ShIcons.Undo, "Отменить правки", actions.requestRevert)
                        }
                        MenuItem(ShIcons.Trash, "Удалить", actions.requestDeleteGuide, destructive = true)
                    }
                   }
                  }
                }
            }
            Box {
                AnimatedVisibility(moving, enter = fadeIn(backEnter), exit = fadeOut(backExit)) {
                    RoundIconButton(ShIcons.Back, "Назад к действиям", actions.menuBack, style = RoundButtonStyle.Popup, shadow = false)
                }
            }
            Box(Modifier.focusMenuShadow())
            Box(Modifier.focusMenuShadow())
            Box(
                Modifier.graphicsLayer {
                    alpha = backShadowAlpha.value
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }.elevation(popupElevation, CircleShape),
            )
        },
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val margin = with(density) { 20.dp.roundToPx() }
        val gap = with(density) { 8.dp.roundToPx() }
        val inset = with(density) { 2.dp.roundToPx() }
        val cardH = (row.height.toInt() - 2 * inset).coerceAtLeast(0)
        val card = measurables[0].measure(Constraints.fixed(w - 2 * margin, cardH))
        val back = measurables[2].measure(Constraints()).takeIf { it.width > 0 }
        val minTop = with(density) { (statusTop + 8.dp).roundToPx() }
        val maxBottom = h - with(density) { (navBottom + 8.dp).roundToPx() }
        // 70 % wide, wider when the labels would wrap (large text), up to the margins and the Back button.
        val widest = (w - 2 * margin - (back?.let { it.width + gap } ?: 0)).coerceAtLeast(0)
        val preferredWidth = preferredWidths.getOrPut(constraints) { measurables[1].maxIntrinsicWidth(h) }
        val panelW = maxOf((w * 0.7f).toInt(), preferredWidth).coerceAtMost(widest)
        var cardTop = row.top.toInt() + inset
        val below = maxBottom - (cardTop + cardH + gap)
        val above = cardTop - gap - minTop
        val shiftedRoom = maxBottom - (minTop + cardH + gap)
        // Measure once with the most room we can give the scrollable panel. Its measured
        // height is enough to choose a side, even when the content is taller than the viewport.
        val panel = measurables[1].measure(
            Constraints(minWidth = panelW, maxWidth = panelW, maxHeight = maxOf(0, below, above, shiftedRoom)),
        )
        val placeBelow: Boolean
        if (panel.height <= below || panel.height <= above) {
            placeBelow = panel.height <= below
        } else {
            // Fits on neither side of the row: the card moves up so the whole menu fits under it;
            // with even that too tall (large text), the card goes to the top and the list scrolls.
            placeBelow = true
            cardTop = focusMenuCardTop(cardTop, cardH, panel.height, minTop, maxBottom, gap)
        }
        val cardShadow = measurables[3].measure(Constraints.fixed(card.width, card.height))
        val panelShadow = measurables[4].measure(Constraints.fixed(panel.width, panel.height))
        val backShadow = back?.let { measurables[5].measure(Constraints.fixed(it.width, it.height)) }
        layout(w, h) {
            val panelX = w - margin - panelW
            // Move the panel and its shadow as siblings, outside any panel-sized animation layer.
            val panelY = (if (placeBelow) cardTop + cardH + gap else cardTop - gap - panel.height) +
                (panelRise.value * panel.height / 8f).roundToInt()
            cardShadow.place(margin, cardTop)
            panelShadow.place(panelX, panelY)
            if (back != null) backShadow?.place(panelX - gap - back.width, panelY + inset)
            card.place(margin, cardTop)
            panel.place(panelX, panelY)
            back?.place(panelX - gap - back.width, panelY + inset)
        }
    }
}
