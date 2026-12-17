package app.showhow.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.Radius
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.elevation

/**
 * Popups use an opaque surface panel with 8 dp padding and
 * the popup shadow. 28 dp corners for the folder chooser and confirmations, 20 dp for the row menu.
 */
@Composable
fun PopupPanel(
    modifier: Modifier = Modifier,
    radius: androidx.compose.ui.unit.Dp = Radius.sheet,
    padding: androidx.compose.ui.unit.Dp = 8.dp,
    /** A menu that opens over a sheet uses raised (e.g. «Добавить фото» in S06). */
    raised: Boolean = false,
    shadow: Boolean = true,
    /** Progress from the 64 dp library capsule to the fully measured panel. */
    unfold: (() -> Float)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ShowHow.colors
    val fill = if (raised) c.bgRaised else c.bgSurface
    val shape = RoundedCornerShape(radius)
    val elevation = if (c.isDark) Elevation.PopupDark else Elevation.Popup
    val fade = LocalSurfaceFade.current
    if (unfold != null) {
        val capsuleHeight = 64.dp
        Box(modifier.fillMaxWidth()) {
            Box(Modifier.matchParentSize().graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                val folded = (capsuleHeight.toPx() / size.height.coerceAtLeast(1f)).coerceAtMost(1f)
                scaleY = folded + (1f - folded) * unfold()
            }.then(if (shadow) Modifier.elevation(elevation, shape) else Modifier).drawBehind {
                if (size.height <= 0f || size.width <= 0f) return@drawBehind
                val progress = unfold()
                val foldedHeight = capsuleHeight.toPx().coerceAtMost(size.height)
                val visibleHeight = foldedHeight + (size.height - foldedHeight) * progress
                val foldedRadius = minOf(foldedHeight, size.width) / 2f
                val openRadius = radius.toPx().coerceAtMost(minOf(size.height, size.width) / 2f)
                val visibleRadius = foldedRadius + (openRadius - foldedRadius) * progress
                // Compensate for layer scaling so the visible corners stay circular.
                // Keep the shadow outline stable to avoid regenerating it on every frame.
                drawRoundRect(fill, cornerRadius = CornerRadius(visibleRadius, visibleRadius * size.height / visibleHeight))
            })
            Column(Modifier.fillMaxWidth().clip(shape).drawWithContent {
                val top = (size.height - capsuleHeight.toPx()).coerceAtLeast(0f) * (1f - unfold())
                clipRect(top = top) { this@drawWithContent.drawContent() }
            }.padding(padding), content = content)
        }
        return
    }
    if (fade == null) {
        Column(
            modifier.fillMaxWidth().then(if (shadow) Modifier.elevation(elevation, shape) else Modifier)
                .clip(shape).background(fill).padding(padding),
            content = content,
        )
        return
    }
    Box(modifier.fillMaxWidth(), propagateMinConstraints = true) {
        if (shadow) Box(Modifier.matchParentSize().fadeLayer(fade.shadow).elevation(elevation, shape))
        Box(Modifier.matchParentSize().fadeLayer(fade.fill).background(fill, shape))
        Column(Modifier.clip(shape).padding(padding), content = content)
    }
}

/**
 * Confirmation in the capsule's place (Figma «Delete Folder Dialog»): 17/22 title, 13/18 note,
 * a plain «Отмена» and the coral action, both 48 dp.
 */
@Composable
fun ConfirmPanel(
    title: String,
    note: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    /** Transition hooks: the texts and «Отмена» fade, the coral action morphs from the capsule's button. */
    contentModifier: Modifier = Modifier,
    confirmModifier: Modifier = Modifier,
    unfold: (() -> Float)? = null,
    action: (@Composable (Modifier) -> Unit)? = null,
) {
    val c = ShowHow.colors
    PopupPanel(modifier.semantics { paneTitle = title }, unfold = unfold) {
        Column(contentModifier.padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = ShowHow.type.menuTitle, color = c.textPrimary, modifier = Modifier.semantics { heading() })
            Text(note, style = ShowHow.type.menuCaption, color = c.textSecondary)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.weight(1f).then(contentModifier).height(48.dp).clip(CircleShape).background(c.bgSurface)
                    .clickable(role = Role.Button, onClick = onCancel),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) { Text("Отмена", style = ShowHow.type.labelLarge, color = c.textPrimary) }
            val button = Modifier.weight(1f).then(confirmModifier)
            if (action == null) PrimaryButton(confirmLabel, onConfirm, button) else action(button)
        }
    }
}

/**
 * A row of the compact card menu (Figma «Menu Item»): 18 dp line icon, 15/20 SemiBold label, 40 dp
 * minimum height. [destructive] colours icon and label with `text/action-destructive`.
 */
@Composable
fun MenuItem(
    icon: ShIcon,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    checked: Boolean = false,
) {
    val c = ShowHow.colors
    val tint = if (destructive) c.textActionDestructive else c.iconPrimary
    Row(
        modifier.fillMaxWidth().heightIn(min = 40.dp).clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (checked) selected = true }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint, size = 18.dp)
        Text(
            // Large text: a word too long for the line is hyphenated («Экспорти-ровать»), not cut anywhere.
            label, style = ShowHow.type.labelMedium.copy(hyphens = Hyphens.Auto, localeList = RuLocale), color = if (destructive) c.textActionDestructive else c.textPrimary,
            modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        if (checked) Icon(ShIcons.Check, null, c.iconPrimary, size = 20.dp)
    }
}

/** Divider between choices and a utility row in popups (Figma «Separator»: 4 dp above and below, 12 dp in). */
@Composable
fun PopupSeparator() {
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).height(1.dp).background(ShowHow.colors.borderDivider),
    )
}

/** Russian hyphenation patterns whatever the phone's language (the interface is Russian only). */
private val RuLocale = androidx.compose.ui.text.intl.LocaleList("ru")
