package app.showhow.feature.constructor

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.ShowHow
import app.showhow.model.Block

internal data class InsertActions(
    val newStep: (Insertion) -> Unit,
    val newSection: (Insertion) -> Unit,
    val fromPhotos: () -> Unit,
    val back: () -> Unit,
    val capture: (Insertion) -> Unit,
    val gallery: (Insertion) -> Unit,
)

@Composable
internal fun InsertGap(
    at: Insertion,
    end: Boolean,
    drawRail: Boolean,
    label: Boolean,
    open: Boolean,
    photos: Boolean,
    enabled: Boolean,
    toggle: () -> Unit,
    actions: InsertActions,
) {
    val c = ShowHow.colors
    val closedHeight = if (end) 56.dp else 24.dp
    val closedHeightPx = with(LocalDensity.current) { closedHeight.toPx() }
    var gapHeight by remember { mutableIntStateOf(closedHeightPx.toInt()) }
    val expansion by animateFloatAsState(if (open) 1f else 0f, tween(200), label = "insert position")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val active = !end && (open || pressed)
    val scale by animateFloatAsState(if (active) 1.12f else 1f, tween(150), label = "insert press")
    val centerShift = { -(gapHeight - closedHeightPx).coerceAtLeast(0f) * (1f - expansion) / 2f }
    val bringIntoView = remember { BringIntoViewRequester() }
    var panelSize by remember { mutableStateOf(IntSize.Zero) }
    val capsuleSpace = with(LocalDensity.current) { 88.dp.toPx() }
    LaunchedEffect(open, photos, panelSize, capsuleSpace) {
        if (open && panelSize.height > 0) bringIntoView.bringIntoView(
            Rect(0f, 0f, panelSize.width.toFloat(), panelSize.height + capsuleSpace),
        )
    }
    Row(
        (if (drawRail) feedRail(endAtCenter = end, centerShift = centerShift) else Modifier.fillMaxWidth())
            .onSizeChanged { gapHeight = it.height }.padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (end) {
            Box(Modifier.height(56.dp).graphicsLayer { translationY = centerShift() }, contentAlignment = Alignment.Center) {
                RoundIconButton(ShIcons.Plus, "Добавить", toggle, style = RoundButtonStyle.Accent, size = 40.dp, enabled = enabled)
            }
        } else {
            Box(Modifier.size(40.dp, closedHeight).graphicsLayer { translationY = centerShift() }
                .clickable(interactionSource = interaction, indication = null, enabled = enabled,
                    role = Role.Button, onClick = toggle), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                        .background(if (active) c.textPrimary else c.bgCanvas, CircleShape)
                        .border(1.5.dp, if (active) c.textPrimary else c.borderMarker, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(ShIcons.Plus, "Добавить", if (active) c.bgCanvas else c.borderOutline, size = 14.dp)
                }
            }
        }
        if (open) {
            PopupPanel(Modifier.weight(1f).onSizeChanged { panelSize = it }.bringIntoViewRequester(bringIntoView),
                radius = 20.dp) {
                if (photos) {
                    MenuItem(ShIcons.Camera, "Снять серию", { actions.capture(at) })
                    MenuItem(ShIcons.Images, "Из галереи", { actions.gallery(at) })
                    MenuNote("Текст к шагам можно дописать позже")
                    PopupSeparator()
                    MenuItem(ShIcons.Back, "Назад", actions.back)
                } else {
                    MenuItem(ShIcons.Plus, "Новый шаг", { actions.newStep(at) })
                    MenuItem(ShIcons.ListPlus, "Новый раздел", { actions.newSection(at) })
                    PopupSeparator()
                    MenuItem(ShIcons.Images, "Шаги из фото", actions.fromPhotos)
                    MenuNote("Каждое фото станет отдельным шагом")
                }
            }
        } else if (label) {
            Text("Добавить", Modifier.clickable(enabled, onClick = toggle),
                style = ShowHow.type.labelLarge, color = c.textPrimary)
        }
    }
}

@Composable
internal fun ConstructorRowMenu(
    block: Block,
    hasHeadingAbove: Boolean,
    onOpen: () -> Unit,
    onNextStep: () -> Unit,
    onDuplicate: () -> Unit,
    onSection: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    PopupPanel(Modifier.fillMaxWidth(), radius = 20.dp, shadow = false) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (block is Block.Step) {
                MenuItem(ShIcons.Pencil, "Открыть", onOpen)
                MenuItem(ShIcons.Plus, "Шаг ниже", onNextStep)
                MenuItem(ShIcons.Copy, "Дублировать", onDuplicate)
                if (!hasHeadingAbove) MenuItem(ShIcons.ListPlus, "Раздел перед шагом", onSection)
            } else {
                MenuItem(ShIcons.Pencil, "Переименовать", onSection)
            }
            MenuItem(ShIcons.Sort, "Переместить", onMove)
            PopupSeparator()
            MenuItem(ShIcons.Trash, if (block is Block.Step) "Удалить" else "Удалить раздел", onDelete, destructive = true)
            if (block is Block.Section) MenuNote("Шаги раздела останутся на месте")
        }
    }
}

@Composable
private fun MenuNote(message: String) {
    Text(message, Modifier.padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
        style = ShowHow.type.bodyDefault.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = ShowHow.colors.textSecondary)
}
