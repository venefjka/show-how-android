package app.showhow.feature.onboarding

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.showhow.designsystem.component.Icon
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.ShowHow
import coil3.compose.AsyncImage

/*
 * S01 illustrations (Figma «Onboarding Illustration», prototype m-onboarding.html): drawn on a 300 × 300
 * stage, scaled to the free space. They stay light in the dark theme, except the
 * camera button, which turns white with an ink icon there. Each page is a list of pieces; the screen moves
 * them one after another, so they leave and arrive in turn.
 */

/** One piece of a scene: its place on the 300 stage and its drawing. */
class Piece(val x: Dp, val y: Dp, val content: @Composable () -> Unit)

private val Ink = Color(0xFF151515)
private val Muted = Color(0xFF696969)
private val LineGray = Color(0xFFE8E8E6)
private val Coral = Color(0xFFE75B50)
private val Annotation = Color(0xFFFF3B2F)

private fun Modifier.cardShadow(shape: Shape) = this
    .dropShadow(shape, Shadow(3.dp, Ink.copy(alpha = .05f), offset = DpOffset(0.dp, 1.dp)))
    .dropShadow(shape, Shadow(28.dp, Ink.copy(alpha = .10f), offset = DpOffset(0.dp, 10.dp)))

private fun Modifier.softShadow(shape: Shape, blur: Dp, y: Dp, color: Color) = dropShadow(shape, Shadow(blur, color, offset = DpOffset(0.dp, y)))

@Composable
private fun Photo(@DrawableRes res: Int, modifier: Modifier, alignmentY: Float = 0f) {
    AsyncImage(
        model = res, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop,
        alignment = androidx.compose.ui.BiasAlignment(0f, alignmentY),
    )
}

private fun style(size: Float, line: Float, weight: androidx.compose.ui.text.font.FontWeight, base: TextStyle) =
    base.copy(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

@Composable
private fun Badge(n: Int, coral: Boolean = false) {
    val t = ShowHow.type
    Box(
        Modifier.size(30.dp)
            .softShadow(CircleShape, if (coral) 10.dp else 6.dp, if (coral) 4.dp else 2.dp, if (coral) Color(0x4DB83B34) else Ink.copy(alpha = .16f))
            .background(if (coral) Coral else Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("$n", style = t.illustrationBadge, color = if (coral) Color.White else Ink) }
}

@Composable
private fun Line(width: Float = 1f, height: Dp = 5.dp, top: Dp = 8.dp) =
    Box(Modifier.padding(top = top).fillMaxWidth(width).height(height).background(LineGray, RoundedCornerShape(height / 2)))

/** Page 1: a series of shots — a photo, a photo with text, text only — and the camera button. */
fun shotsPieces(dark: Boolean): List<Piece> = listOf(
    Piece(6.dp, 64.dp) {
        Box(Modifier.rotate(-7f)) {
            Photo(R.drawable.onboarding_coffee, Modifier.size(132.dp, 176.dp).cardShadow(RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)))
            Box(Modifier.offset((-8).dp, (-8).dp)) { Badge(1) }
        }
    },
    Piece(84.dp, 34.dp) {
        val t = ShowHow.type
        Box(Modifier.rotate(1f)) {
            Column(Modifier.size(132.dp, 176.dp).cardShadow(RoundedCornerShape(16.dp)).background(Color.White, RoundedCornerShape(16.dp))) {
                Photo(R.drawable.onboarding_tray, Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(16.dp, 16.dp, 0.dp, 0.dp)), alignmentY = .76f)
                Text("Извлечь поддон", style = t.illustrationCardTitle, color = Ink, modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp))
                Box(Modifier.padding(horizontal = 12.dp)) { Line(.44f) }
            }
            Box(Modifier.offset((-8).dp, (-8).dp)) { Badge(2) }
        }
    },
    Piece(162.dp, 70.dp) {
        val t = ShowHow.type
        Box(Modifier.rotate(7f)) {
            Column(
                Modifier.size(132.dp, 176.dp).cardShadow(RoundedCornerShape(16.dp)).background(Color.White, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 16.dp),
            ) {
                Text("Промыть под водой", style = t.illustrationCardTitle, color = Ink, modifier = Modifier.padding(top = 8.dp))
                Line(); Line(.8f); Line(.6f)
            }
            Box(Modifier.offset((-8).dp, (-8).dp)) { Badge(3, coral = true) }
        }
    },
    Piece(122.dp, 254.dp) {
        // Dark theme: the one piece that changes — white with an ink icon.
        Box(
            Modifier.size(56.dp).softShadow(CircleShape, 16.dp, 6.dp, Ink.copy(alpha = .25f)).background(if (dark) Color.White else Ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(ShIcons.Camera, null, if (dark) Ink else Color.White, size = 24.dp) }
    },
)

/** Page 2: the marked photo, the pen and the step tag. */
fun markPieces(): List<Piece> = listOf(
    Piece(62.dp, 12.dp) {
        Box(Modifier.size(176.dp, 235.dp).softShadow(RoundedCornerShape(16.dp), 28.dp, 10.dp, Ink.copy(alpha = .16f)).clip(RoundedCornerShape(16.dp))) {
            Photo(R.drawable.onboarding_tray, Modifier.fillMaxSize())
            // The drip tray ring, as the photo editor stores it (normalised ellipse): white halo under red.
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width * .435f; val cy = size.height * .785f
                val rx = size.width * .39f; val ry = size.height * .115f
                rotate(3f, Offset(cx, cy)) {
                    val tl = Offset(cx - rx, cy - ry); val s = Size(rx * 2, ry * 2)
                    drawOval(Color.White.copy(alpha = .9f), tl, s, style = Stroke(7.dp.toPx()))
                    drawOval(Annotation, tl, s, style = Stroke(3.5.dp.toPx()))
                }
            }
        }
    },
    Piece(226.dp, 40.dp) {
        Box(
            Modifier.size(44.dp).softShadow(CircleShape, 16.dp, 6.dp, Ink.copy(alpha = .16f)).background(Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(ShIcons.Pencil, null, Annotation, size = 20.dp) }
    },
    // 16 above the stage's bottom edge (the tag is 56 tall).
    Piece(14.dp, 228.dp) {
        val t = ShowHow.type
        Column(
            Modifier.cardShadow(RoundedCornerShape(16.dp)).background(Color.White, RoundedCornerShape(16.dp))
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 11.dp),
        ) {
            Text("Шаг 2 из 6", style = t.illustrationCaption, color = Muted)
            Text("Извлечь поддон", style = t.illustrationTagTitle, color = Ink, modifier = Modifier.padding(top = 2.dp))
        }
    },
)

/** Page 3: the PDF page, the file chip and the share button. */
fun pdfPieces(): List<Piece> = listOf(
    Piece(66.dp, 6.dp) {
        val t = ShowHow.type
        Column(
            Modifier.rotate(-3f).size(168.dp, 226.dp)
                .softShadow(RoundedCornerShape(4.dp), 2.dp, 1.dp, Ink.copy(alpha = .06f))
                .softShadow(RoundedCornerShape(4.dp), 30.dp, 12.dp, Ink.copy(alpha = .14f))
                .background(Color.White, RoundedCornerShape(4.dp)).padding(start = 12.dp, end = 12.dp, top = 14.dp),
        ) {
            Text("Очистка кофемашины", style = t.illustrationPageTitle, color = Ink)
            PdfStep(1, "Снять резервуар", R.drawable.onboarding_coffee, listOf(1f, .7f))
            PdfStep(2, "Извлечь поддон", R.drawable.onboarding_tray, listOf(1f, 1f, .55f))
            PdfStep(3, "Промыть под водой", null, listOf(1f, .8f))
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(.5.dp).background(Color(0xFFE2E2DF)))
            Row(Modifier.fillMaxWidth().height(22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(ShIcons.Mark, null, Coral, size = 6.dp)
                    Text("Show How", style = t.illustrationPageFooter.copy(fontSize = 5.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = Ink)
                }
                Text("1 / 3", style = t.illustrationPageFooter, color = Muted)
            }
        }
    },
    Piece(18.dp, 248.dp) {
        val t = ShowHow.type
        Row(
            Modifier.height(44.dp).cardShadow(RoundedCornerShape(24.dp)).background(Color.White, RoundedCornerShape(24.dp))
                .padding(start = 10.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(ShIcons.FilePdf, null, Coral, size = 20.dp)
            Text("Очистка_кофемашины.pdf", style = t.illustrationChip, color = Ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
        }
    },
    Piece(226.dp, 180.dp) {
        Box(
            Modifier.size(44.dp).softShadow(CircleShape, 16.dp, 6.dp, Color(0x52B83B34)).background(Coral, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(ShIcons.Share, null, Color.White, size = 20.dp) }
    },
)

@Composable
private fun PdfStep(n: Int, title: String, @DrawableRes photo: Int?, lines: List<Float>) {
    val t = ShowHow.type
    Row(Modifier.padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(if (photo != null) 7.dp else 0.dp)) {
        if (photo != null) {
            val thumbnail = Modifier.size(52.dp, 40.dp).clip(RoundedCornerShape(3.dp))
            Photo(
                photo,
                if (n == 2) thumbnail.pdfTrayMark() else thumbnail,
                alignmentY = if (n == 2) .76f else 0f,
            )
        }
        Column(Modifier.weight(1f)) {
            Row {
                Text("$n ", style = t.illustrationPageStep, color = Coral)
                Text(title, style = t.illustrationPageStep, color = Ink)
            }
            lines.forEach { Line(it, height = 3.dp, top = 3.dp) }
        }
    }
}

// The PDF thumbnail uses a tighter crop and two half-opacity strokes.
private fun Modifier.pdfTrayMark() = drawWithContent {
    drawContent()
    val unit = size.width / 52f
    val origin = Offset(2.487f * unit, 19.531f * unit)
    val oval = Size(40f * unit, 15.749f * unit)
    rotate(1f, origin) {
        drawOval(Color.White.copy(alpha = .45f), origin, oval, style = Stroke(2.4f * unit))
        drawOval(Annotation.copy(alpha = .5f), origin, oval, style = Stroke(1.2f * unit))
    }
}
