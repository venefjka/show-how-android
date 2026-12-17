package app.showhow.designsystem.component

import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.designsystem.theme.elevation
import app.showhow.designsystem.theme.innerEdge

/** Round icon button materials, as the Figma «Icon Button» set. */
enum class RoundButtonStyle {
    /** White raised button with «Lift Soft» (headers on light screens). 40 or 48 dp. */
    Surface,
    /** Header action with a 48 dp touch target and a transparent surface. */
    Transparent,
    /** Surface with the same outer shadow and edge as a popup panel. */
    Popup,
    /** White button with the «Floating» shadow, above content. 52 dp. */
    Floating,
    /** Flat `bgControl` fill, no shadow (move up/down in the constructor). */
    Control,
    /** Coral with the «Create» shadow. */
    Accent,
    /** Dark glass on the photo stage (#2C2C2C 62 %, white 14 % edge). 40, 48 or 56 dp. */
    Glass,
    /** Solid #232323 control on the photo stage. 40, 48 or 56 dp. */
    Stage,
}

/** Icon size by button size and style. */
private fun iconSizeFor(style: RoundButtonStyle, size: Dp): Dp = when {
    size >= 56.dp -> 22.dp
    size >= 52.dp -> 20.dp
    size >= 48.dp -> if (style == RoundButtonStyle.Surface || style == RoundButtonStyle.Popup || style == RoundButtonStyle.Transparent) 18.dp else 20.dp
    style == RoundButtonStyle.Stage -> 20.dp
    else -> 18.dp
}

@Composable
fun RoundIconButton(
    icon: ShIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: RoundButtonStyle = RoundButtonStyle.Surface,
    size: Dp = if (style == RoundButtonStyle.Floating) 52.dp else 48.dp,
    destructive: Boolean = false,
    enabled: Boolean = true,
    shadow: Boolean = true,
    dimWhenDisabled: Boolean = true,
) {
    val c = ShowHow.colors
    val (bg, baseTint) = when (style) {
        RoundButtonStyle.Surface, RoundButtonStyle.Popup -> c.bgSurface to c.iconPrimary
        RoundButtonStyle.Transparent -> Color.Transparent to c.iconPrimary
        RoundButtonStyle.Floating -> c.bgRaised to c.iconPrimary
        RoundButtonStyle.Control -> c.bgControl to c.iconPrimary
        RoundButtonStyle.Accent -> c.accentPrimary to c.iconOnAccent
        RoundButtonStyle.Glass -> StageColors.bgGlassDark to StageColors.iconOnStage
        RoundButtonStyle.Stage -> StageColors.bgStageControl to StageColors.iconOnStage
    }
    val tint = if (destructive) c.accentPrimary else baseTint
    val lifted = when (style) {
        RoundButtonStyle.Surface -> modifier.elevation(Elevation.LiftSoft, CircleShape)
        RoundButtonStyle.Popup -> modifier.elevation(if (c.isDark) Elevation.PopupDark else Elevation.Popup, CircleShape)
        RoundButtonStyle.Floating -> modifier.elevation(Elevation.Floating, CircleShape)
        RoundButtonStyle.Accent -> modifier.elevation(Elevation.Create, CircleShape)
        else -> modifier
    }
    val edge = when (style) {
        RoundButtonStyle.Surface -> Color(0x0D151515)
        RoundButtonStyle.Floating -> floatingFieldEdge()
        RoundButtonStyle.Glass -> StageColors.borderGlassDarkEdge
        else -> Color.Transparent
    }
    Box(
        (if (!enabled && dimWhenDisabled) modifier.alpha(0.4f) else if (shadow) lifted else modifier)
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .innerEdge(CircleShape, edge)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, size = iconSizeFor(style, size))
    }
}

/** The coral pill: «Создать», «Готово», «Шаг 4 →». [enabled] = false dims it to 40 %. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ShIcon? = null,
    trailingIcon: ShIcon? = null,
    enabled: Boolean = true,
    /** Padding on the icon side: 14 in the Figma «Button», 16 in the capsule «Создать» and «Шаг 4 →». */
    iconSidePadding: Dp = 14.dp,
) = PillButton(text, onClick, modifier, leadingIcon, trailingIcon, enabled, iconSidePadding)

/** Full-width action pair in a dock. Multiline labels keep their touch target at large font scales. */
@Composable
fun DockButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ShIcon? = null,
    enabled: Boolean = true,
    primary: Boolean = false,
) = PillButton(text, onClick, modifier, leadingIcon, null, enabled, 14.dp, primary, flexibleLabel = true)

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    leadingIcon: ShIcon?,
    trailingIcon: ShIcon?,
    enabled: Boolean,
    iconSidePadding: Dp,
    primary: Boolean = true,
    flexibleLabel: Boolean = false,
) {
    val c = ShowHow.colors
    // Both large leading-icon variants use 14 dp beside the icon and 20 dp beside the label.
    val horizontal = if (flexibleLabel && leadingIcon == null) 8.dp else 20.dp
    val pad = PaddingValues(
        start = if (leadingIcon != null) iconSidePadding else horizontal,
        end = if (trailingIcon != null) iconSidePadding else horizontal,
        top = if (flexibleLabel) 8.dp else 0.dp,
        bottom = if (flexibleLabel) 8.dp else 0.dp,
    )
    val elevation = if (!primary || flexibleLabel) Elevation.LiftSoft else Elevation.Create
    val iconTint = if (primary) c.iconOnAccent else c.iconPrimary
    val textColor = if (primary) c.textOnAccent else c.textPrimary
    Row(
        (if (enabled) modifier.elevation(elevation, CircleShape) else modifier.alpha(0.4f))
            .then(if (flexibleLabel) Modifier.heightIn(min = 48.dp) else Modifier.height(48.dp))
            .clip(CircleShape)
            .background(if (primary) c.accentPrimary else c.bgSurface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(pad),
        // Centred, so a stretched button (dialog «Удалить») keeps its label in the middle.
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingIcon?.let { Icon(it, null, iconTint, size = 20.dp) }
        Text(text, style = ShowHow.type.labelLarge, color = textColor, textAlign = TextAlign.Center,
            maxLines = if (flexibleLabel) Int.MAX_VALUE else 1, softWrap = flexibleLabel)
        trailingIcon?.let { Icon(it, null, iconTint, size = 20.dp) }
    }
}

/**
 * A text + icon tool inside a capsule: «Поиск», «Папки» (15 SemiBold); on the strong capsule «‹ Шаг 2» (16 SemiBold).
 * [showLabel] = false gives the 48 dp icon-only form for narrow screens; the label stays as the accessibility name.
 */
@Composable
fun CapsuleTool(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ShIcon? = null,
    onStrong: Boolean = false,
    showLabel: Boolean = true,
    /** Icon colour override: the coral trash of «Удалить» in the selection bar. */
    iconTint: androidx.compose.ui.graphics.Color? = null,
    enabled: Boolean = true,
    /** false: no pressed ripple (a trigger whose capsule morphs around it shows the press itself). */
    ripple: Boolean = true,
) {
    val c = ShowHow.colors
    val tint = iconTint ?: if (onStrong) c.iconOnCapsuleStrong else c.iconPrimary
    if (!showLabel && icon != null) {
        Box(
            modifier.size(48.dp).clip(CircleShape).then(if (ripple) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick))
                .semantics { contentDescription = text },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint, size = 20.dp) }
        return
    }
    Row(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .then(if (ripple) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier.clickable(remember { MutableInteractionSource() }, null, enabled = enabled, role = Role.Button, onClick = onClick))
            .then(if (enabled) Modifier else Modifier.alpha(0.4f))
            .padding(start = if (onStrong) 10.dp else 14.dp, end = if (onStrong) 16.dp else 14.dp),
        horizontalArrangement = Arrangement.spacedBy(if (onStrong) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, tint, size = 20.dp) }
        Text(
            text, style = if (onStrong) ShowHow.type.labelLarge else ShowHow.type.labelMedium,
            color = if (onStrong) c.textOnCapsuleStrong else c.textPrimary, maxLines = 1, softWrap = false,
        )
    }
}

/** Plain text action without a plate: «Пропустить», «Очистить», «Сбросить». */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = ShowHow.colors.textSecondary,
    enabled: Boolean = true,
    horizontalPadding: Dp = 8.dp,
) {
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = ShowHow.type.labelMedium, color = color, maxLines = 1, softWrap = false)
    }
}
