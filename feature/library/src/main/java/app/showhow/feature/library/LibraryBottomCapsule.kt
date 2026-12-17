package app.showhow.feature.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.showhow.designsystem.component.Capsule
import app.showhow.designsystem.component.CapsuleTool
import app.showhow.designsystem.component.ConfirmPanel
import app.showhow.designsystem.component.FloatingFieldBar
import app.showhow.designsystem.component.FloatingFieldPlaceholder
import app.showhow.designsystem.component.FloatingNameField
import app.showhow.designsystem.component.FolderChooser
import app.showhow.designsystem.component.FolderChooserAction
import app.showhow.designsystem.component.FolderChooserRow
import app.showhow.designsystem.component.hugAway
import app.showhow.designsystem.component.hugTarget
import app.showhow.designsystem.component.Icon
import app.showhow.designsystem.component.LibraryCapsule
import app.showhow.designsystem.component.LocalSurfaceFade
import app.showhow.designsystem.component.PopupPanel
import app.showhow.designsystem.component.rememberCapsuleHug
import app.showhow.designsystem.component.RoundButtonStyle
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.component.SurfaceFade
import app.showhow.designsystem.theme.elevation
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.ShowHow
import app.showhow.model.FolderNameProblem

private enum class Bottom { CAPSULE, FOLDER, SEARCH, NAMING, CONFIRM, SELECTION }

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
internal fun BoxScope.LibraryBottomCapsule(
    state: LibraryState,
    actions: LibraryActions,
    capsuleBlur: Dp,
) {
    val folder = state.folder
    // The chooser popups rise above their capsule in 220 ms, 10 dp above it.
    // Drawn before the capsule, so the capsule sits over the popup's shadow, not under it.
    BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
        val maxPanel = maxHeight * 0.6f
        val above = Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, bottom = 10.dp + 64.dp + 10.dp)
        // Opacity is animated here without an offscreen layer (fadeIn would clip the popup shadow).
        val rise = slideInVertically(tween(220, easing = Emphasized)) { it / 8 }
        AnimatedVisibility(state.overlay == Overlay.CHOOSER, above, enter = rise, exit = ExitTransition.None) {
            Box(Modifier.popupFade(this)) { FolderChooserPanel(state, actions, maxPanel) }
        }
        AnimatedVisibility(state.overlay == Overlay.MOVE_SELECTION, above, enter = rise, exit = ExitTransition.None) {
            Box(Modifier.popupFade(this)) { SelectionMovePanel(state, actions, maxPanel) }
        }
    }

    // The folder choosers keep their capsule in place: it only pulls in around its trigger.
    val hugging = state.overlay == Overlay.CHOOSER || state.overlay == Overlay.MOVE_SELECTION
    val bottom = when (state.overlay) {
        Overlay.NEW_FOLDER, Overlay.RENAME_FOLDER -> Bottom.NAMING
        Overlay.DELETE_FOLDER, Overlay.DELETE_GUIDE, Overlay.REVERT_GUIDE, Overlay.DELETE_SELECTION -> Bottom.CONFIRM
        Overlay.NONE, Overlay.GUIDE_MENU, Overlay.MOVE_GUIDE, Overlay.CHOOSER, Overlay.MOVE_SELECTION -> when {
            state.selecting -> Bottom.SELECTION
            state.searching -> Bottom.SEARCH
            folder != null -> Bottom.FOLDER
            else -> Bottom.CAPSULE
        }
    }
    // When a field closes, drop its focus so it does not land on a header control.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(bottom) { if (bottom != Bottom.SEARCH && bottom != Bottom.NAMING) focusManager.clearFocus() }
    val keyboardGap = if (WindowInsets.isImeVisible) 8.dp else 16.dp
    // Which way the capsule moves: growing into a popup or a confirmation,
    // folding back from one, or a swap between two capsule states.
    val previous = remember { mutableStateOf(bottom) }
    val motion = remember(bottom) {
        when {
            bottom in GROWN -> MorphMotion.OPEN
            previous.value in GROWN -> MorphMotion.CLOSE
            else -> MorphMotion.SWAP
        }
    }
    SideEffect { previous.value = bottom }
    val deletion = state.overlay == Overlay.DELETE_GUIDE || state.overlay == Overlay.DELETE_SELECTION
    val deleteTransition = updateTransition(deletion, label = "delete confirmation")
    val unfold = deleteTransition.animateFloat(
        transitionSpec = {
            if (targetState) tween(300, delayMillis = if (state.selecting) 140 else 0, easing = Emphasized)
            else tween(240, easing = Fold)
        },
        label = "unfold",
    ) { if (it) 1f else 0f }
    val actionBounds = remember { mutableStateMapOf<Bottom, Rect>() }
    if (deletion || deleteTransition.currentState || deleteTransition.isRunning) {
        val live = if (deletion) confirmContent(state, actions) else null
        var retained by remember { mutableStateOf(live) }
        if (live != null) SideEffect { retained = live }
        val content = live ?: retained
        if (content != null) {
            val origin = when {
                state.selecting -> Bottom.SELECTION
                state.searching -> Bottom.SEARCH
                folder != null -> Bottom.FOLDER
                else -> Bottom.CAPSULE
            }
            DeleteMorph(
                content, { unfold.value }, origin, actionBounds[origin], deletion, actions.closeOverlay,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
            )
        }
    } else {
    // The area is the whole screen, so its size never changes and every state keeps its place on
    // the bottom edge (an area that grew with the chooser moved the capsule while it narrowed).
    SharedTransitionLayout(Modifier.fillMaxSize()) {
    AnimatedContent(
        targetState = bottom,
        transitionSpec = {
            // Capsule states morph through shared elements; the search and name fields only fade.
            if (initialState in MORPHING && targetState in MORPHING) {
                EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
            } else {
                fadeIn(tween(200)) togetherWith fadeOut(tween(200))
            }
        },
        // Both states sit on the bottom edge: the capsule never slides up from below while the area grows.
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier.fillMaxSize(),
        label = "capsule",
    ) { mode ->
      // The surfaces cross over by shadow and fill separately (see SurfaceFade): no doubled shadow,
      // no see-through moment, no shadow cut off by a fading layer.
      val presence = transition.animateFloat({ tween(200) }, label = "surface") { if (it == EnterExitState.Visible) 1f else 0f }
      val fade = remember(presence) { SurfaceFade(shadow = { presence.value }, fill = { (presence.value * 2f).coerceAtMost(1f) }) }
      CompositionLocalProvider(
            LocalMorph provides Morph(this@SharedTransitionLayout, this@AnimatedContent, motion) {
                if (mode == bottom && mode != Bottom.CONFIRM) actionBounds[mode] = it
            },
          LocalSurfaceFade provides fade,
      ) {
      // Move the capsule with the IME inside the full-screen fade layer so its shadow can
      // extend below the capsule without being cut at the keyboard inset boundary.
      Box(
        Modifier.fillMaxSize().navigationBarsPadding().imePadding(),
        contentAlignment = Alignment.BottomCenter,
      ) {
        val side = Modifier.padding(start = 20.dp, end = 20.dp)
        // Give the blur layer room for the shadow outside the capsule's layout bounds.
        // Report the original size so the capsule and its controls stay in place.
        val capsuleSide = if (capsuleBlur > 0.dp && mode != Bottom.CONFIRM) {
            val shadowSpace = 64.dp
            side.layout { measurable, constraints ->
                val inset = shadowSpace.roundToPx()
                val layer = measurable.measure(constraints.offset(inset * 2, inset * 2))
                layout(layer.width - inset * 2, layer.height - inset * 2) {
                    layer.placeRelative(-inset, -inset)
                }
            }.blur(capsuleBlur, BlurredEdgeTreatment.Unbounded).padding(shadowSpace)
        } else {
            side
        }
        when (mode) {
            Bottom.CAPSULE -> LibraryCapsule(
                actions.openSearch, if (hugging) actions.closeOverlay else actions.openChooser, actions.create,
                capsuleSide.padding(bottom = 10.dp),
                surfaceModifier = Modifier.morphSurface(),
                createModifier = Modifier.morphAction(),
                searchModifier = Modifier.morphFade(Fade.TOOL),
                foldersModifier = Modifier.morphFade(Fade.TOOL),
                hugging = hugging,
            )
            Bottom.FOLDER -> FolderCapsule(folder?.name.orEmpty(), actions, capsuleSide.padding(bottom = 10.dp), hugging)
            // Figma «S02 / Search»: 8 dp above the keyboard; without it, where the capsule's field would sit.
            Bottom.SEARCH -> SearchBar(state.query, actions.query, actions.closeSearch, capsuleSide.padding(bottom = keyboardGap))
            Bottom.NAMING -> NameBar(state, actions, side.padding(bottom = keyboardGap))
            Bottom.SELECTION -> SelectionBar(state, actions, capsuleSide.padding(bottom = 10.dp), hugging)
            Bottom.CONFIRM -> {
                // Texts are fixed when the panel opens: after «Удалить» the guides are gone while it folds back.
                val content = remember { confirmContent(state, actions) }
                if (content == null) Spacer(Modifier) else ConfirmPanel(
                    title = content.title,
                    note = content.note,
                    confirmLabel = content.confirmLabel,
                    onConfirm = content.onConfirm,
                    onCancel = actions.closeOverlay,
                    modifier = side.padding(bottom = 10.dp).morphSurface(),
                    contentModifier = Modifier.morphFade(Fade.TEXT),
                    confirmModifier = Modifier.morphAction(),
                )
            }
        }
      }
      }
    }
    }

    }
}

/** Selection bar (Figma «S02 / Selection»): two equal halves, «В папку» and «Удалить» with a coral trash. */
@Composable
private fun SelectionBar(state: LibraryState, actions: LibraryActions, modifier: Modifier = Modifier, hugging: Boolean = false) {
    val any = state.selected.isNotEmpty()
    val hug = rememberCapsuleHug()
    Capsule(modifier.morphSurface().fillMaxWidth(), spacing = 0.dp, hug = hug, hugging = hugging) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            CapsuleTool(
                "В папку", if (hugging) actions.closeOverlay else actions.requestMoveSelection, Modifier.morphFade(Fade.TOOL).hugTarget(hug),
                icon = ShIcons.Folder, enabled = any, ripple = false,
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            CapsuleTool("Удалить", actions.requestDeleteSelection, Modifier.morphAction().hugAway(hugging), icon = ShIcons.Trash, iconTint = ShowHow.colors.iconAccent, enabled = any)
        }
    }
}

/**
 * Moving a selection (Figma «S02 / Selection — Move to Folder»): the folder list without a current mark
 * and «Без папки» under a divider; the selection bar below pulls in around «В папку».
 */
@Composable
private fun SelectionMovePanel(state: LibraryState, actions: LibraryActions, maxPanel: androidx.compose.ui.unit.Dp) {
    PopupPanel(Modifier.heightIn(max = maxPanel).semantics { paneTitle = "Поместить выбранные инструкции в папку" }) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            state.folders.forEach { item -> FolderRow(item, current = false) { actions.moveSelection(item.folder.id) } }
        }
        FolderChooserAction("Без папки", ShIcons.Folder, separated = state.folders.isNotEmpty(),
            onClick = { actions.moveSelection(null) })
    }
}

/** S03 capsule (Figma «S03 / Default»): back, the centred folder name (opens the chooser), a compact «+». */
@Composable
private fun FolderCapsule(name: String, actions: LibraryActions, modifier: Modifier = Modifier, hugging: Boolean = false) {
    val hug = rememberCapsuleHug()
    Capsule(modifier.morphSurface().fillMaxWidth(), spacing = 8.dp, hug = hug, hugging = hugging) {
        RoundIconButton(ShIcons.Back, "Все инструкции", actions.showAll, Modifier.morphFade(Fade.TOOL).hugAway(hugging), style = RoundButtonStyle.Control)
        Box(
            Modifier.weight(1f).height(48.dp).morphFade(Fade.TOOL).clip(CircleShape)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClickLabel = "Сменить папку", onClick = if (hugging) actions.closeOverlay else actions.openChooser)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            // The pill hugs the name itself, with the box's 12 dp padding.
            Text(
                name, style = ShowHow.type.labelLarge, color = ShowHow.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.hugTarget(hug, extra = 12.dp),
            )
        }
        RoundIconButton(ShIcons.Plus, "Создать инструкцию в папке «$name»", actions.create, Modifier.morphAction().hugAway(hugging), style = RoundButtonStyle.Accent)
    }
}

/**
 * Folder chooser (Figma «S02 / Folder Chooser», «S03 / Switch Folder»): the popup above the capsule
 * lists folders and «Новая папка»; the capsule below pulls in around its trigger. No heading, no
 * «Все инструкции» row.
 */
@Composable
private fun FolderChooserPanel(state: LibraryState, actions: LibraryActions, maxPanel: androidx.compose.ui.unit.Dp) {
    FolderChooser(Modifier.heightIn(max = maxPanel), folders = {
        state.folders.forEach { item ->
            FolderRow(item, current = item.folder.id == state.folder?.id) { actions.openFolder(item.folder.id) }
        }
    }) {
        FolderChooserAction("Новая папка", ShIcons.FolderPlus, separated = state.folders.isNotEmpty(), onClick = actions.newFolder)
    }
}

@Composable
private fun FolderRow(item: FolderItem, current: Boolean, onClick: () -> Unit) {
    FolderChooserRow(item.folder.name, guidesCount(item.folder.guideCount), item.folder.guideCount > 0,
        item.coverPath, current, onClick)
}

private class ConfirmContent(val title: String, val note: String, val confirmLabel: String, val onConfirm: () -> Unit)

/** One measured panel and action for the whole fold. Layer updates leave the text layout at its final size. */
@Composable
private fun DeleteMorph(
    content: ConfirmContent,
    progress: () -> Float,
    origin: Bottom,
    source: Rect?,
    open: Boolean,
    cancel: () -> Unit,
    modifier: Modifier,
) {
    var target by remember { mutableStateOf(Rect.Zero) }
    val c = ShowHow.colors
    val sourceLabel by remember(open, origin, progress) {
        derivedStateOf { origin != Bottom.SEARCH && (!open || origin == Bottom.SELECTION) && progress() < 0.25f }
    }
    fun widthScale(f: Float): Float = if (target.width > 0f && source != null && source.width > 0f)
        1f + (source.width / target.width - 1f) * (1f - f) else 1f
    ConfirmPanel(
        title = content.title, note = content.note, confirmLabel = content.confirmLabel,
        onConfirm = { if (open) content.onConfirm() }, onCancel = { if (open) cancel() },
        modifier = modifier,
        unfold = progress,
        contentModifier = Modifier.graphicsLayer {
            alpha = ((progress() - 0.45f) / 0.55f).coerceIn(0f, 1f)
        },
        action = { slot ->
            val offset = { if (source != null && target.width > 0f) (source.center.x - target.center.x) * (1f - progress()) else 0f }
            Box(slot.height(48.dp).onGloballyPositioned { target = it.boundsInRoot() }
                .clickable(enabled = open, role = Role.Button, onClick = content.onConfirm), contentAlignment = Alignment.Center) {
                Box(Modifier.matchParentSize().graphicsLayer {
                    scaleX = widthScale(progress())
                    translationX = offset()
                    if (origin == Bottom.SELECTION) alpha = (progress() * 4f).coerceIn(0f, 1f)
                }.elevation(Elevation.Create, CircleShape).background(c.accentPrimary, CircleShape))
                Row(Modifier.graphicsLayer {
                    translationX = offset()
                    alpha = if (sourceLabel) 1f else 0.5f + 0.5f * progress()
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sourceLabel) Icon(if (origin == Bottom.SELECTION) ShIcons.Trash else ShIcons.Plus, null,
                        if (origin == Bottom.SELECTION) c.iconAccent else c.iconOnAccent, size = 20.dp)
                    val compact = origin == Bottom.FOLDER || (source?.width ?: 0f) <= with(LocalDensity.current) { 48.dp.toPx() }
                    if (!sourceLabel || origin == Bottom.SELECTION || !compact) Text(
                        if (sourceLabel && origin != Bottom.SELECTION) "Создать" else content.confirmLabel,
                        style = ShowHow.type.labelLarge,
                        color = if (sourceLabel && origin == Bottom.SELECTION) c.textPrimary else c.textOnAccent,
                        maxLines = 1, softWrap = false,
                    )
                }
            }
        },
    )
}

/**
 * The confirmation in the capsule's place: a folder with guides, one guide (card menu), a selection
 * (Figma «S02 / Delete Confirmation», «Delete Selection Confirmation»), or «Отменить правки».
 */
private fun confirmContent(state: LibraryState, actions: LibraryActions): ConfirmContent? {
    val one = "Шаги и фото удалятся вместе с инструкцией. Вернуть её будет нельзя."
    fun guideTitle(title: String) =
        if (title.isBlank()) "Удалить инструкцию без названия?" else "Удалить «$title»?" // prototype wording
    return when (state.overlay) {
        Overlay.DELETE_FOLDER -> state.folder?.let {
            ConfirmContent(
                "Удалить папку «${it.name}»?",
                "${guidesCount(it.guideCount)} ${if (it.guideCount % 10 == 1 && it.guideCount % 100 != 11) "останется" else "останутся"} в библиотеке, просто без папки.",
                "Удалить", actions.delete,
            )
        }
        Overlay.DELETE_SELECTION -> {
            val n = state.selected.size
            // One guide is named, as from its card menu; a count would read «Удалить 1 инструкция?».
            if (n == 1) ConfirmContent(guideTitle(state.items.firstOrNull { it.id in state.selected }?.title.orEmpty()), one, "Удалить", actions.deleteSelection)
            else ConfirmContent("Удалить ${guidesCount(n)}?", "Шаги и фото удалятся вместе с инструкциями. Вернуть их будет нельзя.", "Удалить", actions.deleteSelection)
        }
        Overlay.DELETE_GUIDE -> state.menuGuide?.let { ConfirmContent(guideTitle(it.title), one, "Удалить", actions.deleteGuide) }
        // Not in Figma yet (card menu placement is still to be tested).
        Overlay.REVERT_GUIDE -> state.menuGuide?.let {
            ConfirmContent(
                "Вернуть готовую версию?",
                "Правки черновика «${it.title.ifBlank { LibraryViewModel.UNTITLED }}» пропадут, инструкция снова станет готовой.",
                "Вернуть", actions.revert,
            )
        }
        else -> null
    }
}

/** Search mode of the capsule (Figma «S02 / Search»): 52 dp field and a separate round reset button. */
@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    FloatingFieldBar(
        icon = ShIcons.Search, closeLabel = "Сбросить поиск", onClose = onClose, modifier = modifier,
    ) { focus ->
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = ShowHow.type.bodyDefault.copy(color = ShowHow.colors.textPrimary),
            cursorBrush = SolidColor(ShowHow.colors.accentPrimary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                focusManager.clearFocus()
                if (query.isBlank()) onClose()
            }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Поиск инструкций" },
            decorationBox = { inner -> FloatingFieldPlaceholder(query.isEmpty(), "Поиск инструкций", inner) },
        )
    }
}

/**
 * Naming a folder (Figma «S02 / New Folder», «S03 / Rename»): the capsule becomes a focused field above
 * the keyboard; ✓ on the keyboard saves, ✕ or the scrim cancels. Renaming starts with the caret at the end.
 */
@Composable
private fun NameBar(state: LibraryState, actions: LibraryActions, modifier: Modifier = Modifier) {
    val creating = state.overlay == Overlay.NEW_FOLDER
    val blankMessage = "Введите название папки"
    Column(modifier.fillMaxWidth()) {
        FloatingNameField(
            name = state.nameDraft,
            placeholder = "Название папки",
            inputLabel = if (creating) "Название новой папки" else "Название папки",
            cancelLabel = if (creating) "Отменить создание папки" else "Отменить переименование",
            maxLength = LibraryViewModel.MAX_NAME,
            blankMessage = blankMessage,
            onNameChange = actions.draft,
            onCancel = actions.closeOverlay,
            onDone = { actions.saveName() },
            validationMessage = when (state.nameProblem) {
                FolderNameProblem.BLANK -> blankMessage
                FolderNameProblem.DUPLICATE -> "Папка «${state.nameDraft.trim()}» уже есть"
                null -> null
            },
        )
    }
}

/* ---------------- capsule transitions ---------------- */

/** States whose surface grows out of the capsule. */
private val GROWN = setOf(Bottom.CONFIRM)
/** States that morph into each other through shared elements; the search and name fields only fade. */
private val MORPHING = setOf(Bottom.CAPSULE, Bottom.FOLDER, Bottom.CONFIRM, Bottom.SELECTION)

private enum class MorphMotion { OPEN, CLOSE, SWAP }
private enum class Fade { TOOL, TEXT, POPUP }

internal val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
/** The prototype's fold: accelerating, so the panel leaves quickly at the end. */
internal val Fold = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

@OptIn(ExperimentalSharedTransitionApi::class)
private class Morph(val shared: SharedTransitionScope, val scope: AnimatedVisibilityScope, val motion: MorphMotion, val recordAction: (Rect) -> Unit) {
    /** Open about 300 ms with emphasized easing, close a little faster (240 ms, accelerating). */
    val bounds = BoundsTransform { _, _ ->
        if (motion == MorphMotion.CLOSE) tween(240, easing = Fold) else tween(300, easing = Emphasized)
    }
    val entering get() = scope.transition.targetState == EnterExitState.Visible
}

private val LocalMorph = compositionLocalOf<Morph?> { null }

/**
 * The capsule surface: the capsule, the pill left under a popup, a confirmation panel, the selection bar.
 * One element changes its bounds instead of a new surface appearing. Both backgrounds stay opaque; the
 * new one fades in quickly on top so the old controls dissolve under it, then the old one fades out.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.morphSurface(): Modifier {
    val m = LocalMorph.current ?: return this
    return with(m.shared) {
        this@morphSurface.sharedBounds(
            rememberSharedContentState("surface"), m.scope,
            // The old surface leaves right after the new one has appeared over it: kept to the end, its
            // shadow doubled the new one and dropped away in the last frame (a visible blink).
            // Shadow and fill fade inside the surface (LocalSurfaceFade); the element itself stays.
            enter = EnterTransition.None, exit = ExitTransition.None,
            boundsTransform = m.bounds,
            // Measure each endpoint once so the confirmation text keeps its layout
            // while the capsule changes size.
            resizeMode = if (m.motion == MorphMotion.SWAP) {
                SharedTransitionScope.ResizeMode.RemeasureToBounds
            } else {
                SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillBounds)
            },
            zIndexInOverlay = if (m.entering) 1f else 0f,
        )
    }
}

/** The coral action: «Создать» / «+» stretches into «Удалить» (and the selection bar's «Удалить» gains the fill). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.morphAction(): Modifier {
    val m = LocalMorph.current ?: return this
    return with(m.shared) {
        this@morphAction.onGloballyPositioned { m.recordAction(it.boundsInRoot()) }.sharedBounds(
            rememberSharedContentState("action"), m.scope,
            enter = fadeIn(tween(180, delayMillis = 60)) + scaleIn(tween(240, easing = Emphasized), initialScale = 0.82f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.6f),
            boundsTransform = m.bounds,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            zIndexInOverlay = if (m.entering) 3f else 2f,
        )
    }
}

/** The control that opened a popup stays where it is («Папки», the folder name, «В папку»). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.morphAnchor(key: String): Modifier {
    val m = LocalMorph.current ?: return this
    val state = with(m.shared) { rememberSharedContentState(key) }
    // Without a partner (into or out of a confirmation) it fades like the other tools.
    val alone = if (state.isMatchFound) Modifier else with(m.scope) {
        Modifier.animateEnterExit(fadeIn(tween(180, delayMillis = 120)), fadeOut(tween(100)))
    }
    return with(m.shared) {
        this@morphAnchor.sharedElement(state, m.scope, boundsTransform = m.bounds, zIndexInOverlay = 4f).then(alone)
    }
}

/**
 * The rest fades: neighbouring tools go first and come back late, panel texts appear late and leave
 * with the fold, popups rise in 220 ms.
 */
@Composable
private fun Modifier.morphFade(kind: Fade): Modifier {
    val m = LocalMorph.current ?: return this
    return with(m.scope) {
        when (kind) {
            Fade.TOOL -> this@morphFade.animateEnterExit(fadeIn(tween(180, delayMillis = 120)), fadeOut(tween(100)))
            Fade.TEXT -> this@morphFade.animateEnterExit(fadeIn(tween(220, delayMillis = 80)), fadeOut(tween(180)))
            Fade.POPUP -> this@morphFade.animateEnterExit(
                fadeIn(tween(220)) + slideInVertically(tween(220, easing = Emphasized)) { it / 8 },
                fadeOut(tween(150)),
            )
        }
    }
}

/** Fades a popup in 220 ms and out in 150 ms without an offscreen layer, so its shadow stays whole. */
@Composable
private fun Modifier.popupFade(scope: AnimatedVisibilityScope): Modifier {
    val alpha by scope.transition.animateFloat(
        transitionSpec = { if (targetState == EnterExitState.Visible) tween(220) else tween(150) },
        label = "popupFade",
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    return graphicsLayer { this.alpha = alpha; compositingStrategy = CompositingStrategy.ModulateAlpha }
}
