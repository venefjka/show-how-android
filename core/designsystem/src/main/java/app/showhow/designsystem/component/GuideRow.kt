package app.showhow.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.Radius
import app.showhow.designsystem.theme.ShowHow

/** Meta line content of a library row. */
sealed interface GuideMeta {
    data class Draft(val date: String) : GuideMeta
    data class Ready(val folder: String?, val date: String) : GuideMeta
}

/**
 * A library row (Figma «List Row»): 64 dp cover, title, meta line, ⋮.
 * [cover] draws the photo or the no-cover tile; the row clips it to radius 12.
 */
@Composable
fun GuideRow(
    title: String,
    meta: GuideMeta,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    untitled: Boolean = false,
    /** Off for the last row. */
    showDivider: Boolean = true,
    /** Long press opens the same card menu as ⋮. */
    onLongClick: (() -> Unit)? = null,
    /**
     * The focus card copy of the row: no ⋮ and no divider, content
     * 8 dp in from the card edge, not clickable.
     */
    lifted: Boolean = false,
    /**
     * Selection mode: null is normal; true/false replaces ⋮ with a 22 dp circle,
     * coral with a white check when selected. A tap anywhere on the row toggles it ([onClick]).
     */
    checked: Boolean? = null,
    cover: @Composable () -> Unit = { NoCover() },
) {
    val c = ShowHow.colors
    val t = ShowHow.type
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .then(
                if (lifted) Modifier
                else if (checked != null) Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = { onClick() })
                else Modifier.combinedClickable(role = Role.Button, onLongClickLabel = "Действия", onLongClick = onLongClick, onClick = onClick),
            )
            .padding(start = if (lifted) 8.dp else 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(Radius.sm))) { cover() }
        Spacer(Modifier.width(12.dp))
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 84.dp)
                .drawBehind {
                    // Figma: from the title to 20 dp before the screen edge (the ⋮ button sits 8 dp in).
                    if (showDivider && !lifted) {
                        val y = size.height - 0.5.dp.toPx()
                        drawLine(c.borderDivider, Offset(0f, y), Offset(size.width - 12.dp.toPx(), y), 1.dp.toPx())
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    title, style = t.listTitle, color = if (untitled) c.textSecondary else c.textPrimary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                when (meta) {
                    is GuideMeta.Draft -> MetaLine(
                        lead = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(c.accentPrimary))
                                Text("Черновик", style = t.listMetaStrong, color = c.textAccent, maxLines = 1)
                            }
                        },
                        date = meta.date, shrinkLead = false,
                    )
                    is GuideMeta.Ready -> if (meta.folder == null) {
                        Text(meta.date, style = t.listMeta, color = c.textSecondary)
                    } else MetaLine(
                        lead = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(ShIcons.Folder, null, c.iconSecondary, size = 14.dp)
                                Text(meta.folder, style = t.listMeta, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        },
                        date = meta.date, shrinkLead = true,
                    )
                }
            }
            if (checked != null) Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape)
                        .then(
                            if (checked) Modifier.background(c.accentPrimary)
                            else Modifier.border(1.5.dp, c.borderOutline, CircleShape),
                        ),
                    contentAlignment = Alignment.Center,
                ) { if (checked) Icon(ShIcons.Check, null, c.iconOnAccent, size = 16.dp) }
            } else if (!lifted) Box(
                Modifier.size(width = 48.dp, height = 48.dp).clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Действия", onClick = onMore),
                contentAlignment = Alignment.Center,
            ) { Icon(ShIcons.More, "Действия: $title", c.iconSecondary, size = 20.dp) }
        }
    }
}

/** Cover tile for a guide without photos: a miniature page with a coral heading line. */
@Composable
fun NoCover(modifier: Modifier = Modifier) {
    val c = ShowHow.colors
    Box(modifier.fillMaxWidth().heightIn(min = 64.dp).background(c.bgSubtle), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(34.dp, 44.dp).clip(RoundedCornerShape(4.dp)).background(c.coverPage).padding(horizontal = 5.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(24 to c.accentPrimary, 18 to c.coverLine, 24 to c.coverLine, 20 to c.coverLine).forEach { (w, col) ->
                Box(Modifier.size(w.dp, 3.dp).clip(CircleShape).background(col))
            }
        }
    }
}

/**
 * «Черновик · дата» or «папка · дата» on one line; the folder name is truncated first (to no less
 * than [MinLead]). When even that does not fit (large text, narrow screen), the date goes whole to
 * the next line without the dot, instead of breaking letter by letter.
 */
@Composable
private fun MetaLine(lead: @Composable () -> Unit, date: String, shrinkLead: Boolean) {
    val c = ShowHow.colors
    val t = ShowHow.type
    Layout(
        content = {
            lead()
            Text("·", style = t.listMeta, color = c.textSecondary)
            Text(date, style = t.listMeta, color = c.textSecondary)
        },
    ) { m, constraints ->
        val w = constraints.maxWidth
        val space = 6.dp.roundToPx()
        val dot = m[1].measure(Constraints())
        val dateW = m[2].maxIntrinsicWidth(Int.MAX_VALUE)
        val leadW = m[0].maxIntrinsicWidth(Int.MAX_VALUE)
        val leftForLead = w - dateW - dot.width - 2 * space
        val oneLine = leadW <= leftForLead || (shrinkLead && leftForLead >= MinLead.roundToPx())
        if (oneLine) {
            val l = m[0].measure(Constraints(maxWidth = minOf(leadW, leftForLead).coerceAtLeast(0)))
            val d = m[2].measure(Constraints(maxWidth = dateW))
            val hgt = maxOf(l.height, dot.height, d.height)
            layout(minOf(w, l.width + 2 * space + dot.width + d.width), hgt) {
                l.place(0, (hgt - l.height) / 2)
                dot.place(l.width + space, (hgt - dot.height) / 2)
                d.place(l.width + 2 * space + dot.width, (hgt - d.height) / 2)
            }
        } else {
            val l = m[0].measure(Constraints(maxWidth = w))
            val d = m[2].measure(Constraints(maxWidth = w))
            val gapY = 2.dp.roundToPx()
            layout(maxOf(l.width, d.width), l.height + gapY + d.height) {
                l.place(0, 0)
                d.place(0, l.height + gapY)
            }
        }
    }
}

private val MinLead = 64.dp
