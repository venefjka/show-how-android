package app.showhow.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.ThemeMode
import app.showhow.designsystem.theme.elevation

@Composable
fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    scroll: ScrollState = rememberScrollState(),
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ShowHow.colors
    val headerInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + HeaderHeight
    val headerStyle = if (scroll.value > 0) HeaderStyle.Scrolled else HeaderStyle.Canvas
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.bgCanvas).navigationBarsPadding()) {
        // The inset scrolls away with the list so content passes under the header.
        Column(Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight)
            .padding(top = headerInset), content = content)
        overlay()
        Header(headerStyle) {
            Text(title, Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 76.dp).semantics { heading() },
                style = ShowHow.type.menuTitle, color = colors.textPrimary, textAlign = TextAlign.Center,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            RoundIconButton(ShIcons.Back, "Назад", onBack, Modifier.align(Alignment.CenterStart).padding(start = 20.dp),
                style = headerStyle.canvasActionStyle(colors.isDark))
        }
    }
}

@Composable
fun SettingsGroupTitle(text: String, first: Boolean = false) {
    Text(text, Modifier.fillMaxWidth()
        .padding(start = 20.dp, end = 20.dp, top = if (first) 12.dp else 28.dp, bottom = 6.dp)
        .semantics { heading() }, style = ShowHow.type.labelMedium, color = ShowHow.colors.textSecondary)
}

@Composable
fun SettingsThemeSwitch(selected: ThemeMode, onSelect: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
    val colors = ShowHow.colors
    Row(modifier.fillMaxWidth().background(colors.bgControl, RoundedCornerShape(16.dp))
        .padding(4.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ThemeMode.entries.forEach { mode ->
            val label = when (mode) {
                ThemeMode.System -> "Системная"
                ThemeMode.Light -> "Светлая"
                ThemeMode.Dark -> "Тёмная"
            }
            val icon = when (mode) {
                ThemeMode.System -> ShIcons.SunMoon
                ThemeMode.Light -> ShIcons.Sun
                ThemeMode.Dark -> ShIcons.Moon
            }
            val checked = mode == selected
            val shape = RoundedCornerShape(12.dp)
            val tile = if (checked) Modifier.elevation(Elevation.LiftSoft, shape).background(colors.bgSurface, shape)
                else Modifier
            Column(
                Modifier.weight(1f).heightIn(min = 64.dp).then(tile).clip(shape)
                    .selectable(selected = checked, role = Role.RadioButton, onClick = { onSelect(mode) })
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, null, if (checked) colors.iconPrimary else colors.iconMuted, size = 20.dp)
                Text(label, style = ShowHow.type.labelSmall.copy(
                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                    lineHeight = if (checked) 20.sp else 18.sp,
                ), color = if (checked) colors.textPrimary else colors.textSecondary, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun SettingsRow(
    title: String,
    icon: ShIcon? = null,
    subtitle: String? = null,
    divider: Boolean = false,
    onClick: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = ShowHow.colors
    val endPadding: Dp = if (action == null) 20.dp else 8.dp
    val minHeight = if (action == null) 56.dp else 64.dp
    val click = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Box(Modifier.fillMaxWidth().then(click)) {
        if (divider) Box(Modifier.fillMaxWidth().padding(start = if (icon == null) 20.dp else 72.dp, end = 20.dp)
            .height(1.dp).background(colors.borderDivider))
        Row(Modifier.fillMaxWidth().heightIn(min = minHeight)
            .padding(start = 20.dp, end = endPadding, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, null, colors.iconPrimary, size = 22.dp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, style = ShowHow.type.labelLarge, color = colors.textPrimary)
                if (subtitle != null) Text(subtitle, style = ShowHow.type.listMeta, color = colors.textSecondary)
            }
            if (action != null) action()
            else if (onClick != null) Icon(ShIcons.ChevronRight, null, colors.iconMuted, size = 18.dp)
        }
    }
}
