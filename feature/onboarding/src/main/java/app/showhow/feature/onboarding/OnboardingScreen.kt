package app.showhow.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.showhow.designsystem.component.Icon
import app.showhow.designsystem.component.PaperStackMark
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.ShIcons
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.elevation
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/** S01 Onboarding: first launch, or a replay from S10 ([replay]: «Закрыть», «Готово», back to settings). */
@Composable
fun OnboardingScreen(replay: Boolean, onDone: () -> Unit, vm: OnboardingViewModel = hiltViewModel()) {
    OnboardingContent(replay, finish = { vm.finish(onDone) })
}

private val Emphasized = CubicBezierEasing(.2f, 0f, 0f, 1f)

// One sentence across the pages (Figma «S01 / Page 1–3»).
private val HEADS = listOf("Сфотографировали,", "обвели главное —", "и PDF готов")
private val TEXTS = listOf(
    "Инструкцию проще показать, чем описать: к каждому шагу — ваши фото и короткое пояснение.",
    "Обводка на снимке показывает нужную деталь и сохраняется в готовой инструкции.",
    "Файл откроется на любом телефоне и компьютере, его можно отправить или распечатать.",
).map(::tie)

/** Russian typesetting: a one- or two-letter word never ends a line (no-break space after it). */
private fun tie(s: String) = Regex("(?<=^|[\\s(«])([А-Яа-яЁё]{1,2}) ").replace(s) { it.groupValues[1] + " " }

/**
 * Pages are stacked; only their pieces move (prototype m-onboarding.html). Each illustration piece has
 * its own travel (1 + 0.22 k), so they leave and arrive one after another and follow the finger while
 * swiping; the copy fades and slides a little. One shared progress row only recolours.
 */
@Composable
fun OnboardingContent(replay: Boolean, finish: () -> Unit, startPage: Int = 0) {
    val c = ShowHow.colors
    val count = HEADS.size
    var page by rememberSaveable { mutableIntStateOf(startPage) }
    val pos = remember { Animatable(page.toFloat()) }
    val scope = rememberCoroutineScope()
    fun go(to: Int) {
        if (to < 0) return
        if (to >= count) { finish(); return }
        page = to
        scope.launch { pos.animateTo(to.toFloat(), tween(480, easing = Emphasized)) }
    }
    BackHandler(page > 0) { go(page - 1) }
    val scenes = remember(c.isDark) { listOf(shotsPieces(c.isDark), markPieces(), pdfPieces()) }
    // Each drawing is shifted so its visible bounds sit on the screen's centre line.
    val shift = listOf(4.5f to -18f, 8f to 0f, 6f to 0f)

    BoxWithConstraints(Modifier.fillMaxSize().background(c.bgOnboarding)) {
        val compact = maxHeight < 700.dp
        val side = if (maxWidth < 360.dp) 16.dp else 20.dp
        val widthPx = constraints.maxWidth.toFloat()
        val density = LocalDensity.current
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(start = side, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // The wordmark is a logo and keeps its size; «Пропустить» gets the rest of the row.
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) { Wordmark() }
                Box(
                    Modifier.padding(start = 12.dp).weight(1f, fill = false).height(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = finish).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { FitText(if (replay) "Закрыть" else "Пропустить", ShowHow.type.labelMedium, c.textSecondary) }
            }
            // Stage: illustrations over the copy; a horizontal drag turns the page.
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = side).pointerInput(count) {
                    val tracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = { tracker.resetTracking() },
                        onHorizontalDrag = { change, dx ->
                            tracker.addPosition(change.uptimeMillis, change.position)
                            var next = pos.value - dx / widthPx
                            // Past the first and last page the drag only stretches a little (rubber band).
                            if (next < 0f || next > count - 1f) next = pos.value - dx / widthPx / 4
                            scope.launch { pos.snapTo(next.coerceIn(-.25f, count - 1 + .25f)) }
                        },
                        onDragEnd = {
                            val v = tracker.calculateVelocity().x / 1000f // px per ms
                            val moved = pos.value - page
                            val target = when {
                                abs(moved) > .2f -> page + sign(moved).toInt()
                                abs(v) > .5f -> page - sign(v).toInt()
                                else -> page
                            }.coerceIn(0, count - 1)
                            if (target == page) scope.launch { pos.animateTo(page.toFloat(), tween(480, easing = Emphasized)) } else go(target)
                        },
                        onDragCancel = { scope.launch { pos.animateTo(page.toFloat(), tween(480, easing = Emphasized)) } },
                    )
                },
            ) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clearAndSetSemantics { }) {
                    val s = min(maxWidth.value / 320f, maxHeight.value / 312f)
                    // Large text leaves the drawing too little room: below half size it is left out (it is
                    // decorative; the copy carries the meaning), rather than shrunk to a speck.
                    if (s >= .5f) CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                    // The drawing's own labels keep their size: it is a picture, not text to read.
                    scenes.forEachIndexed { i, pieces ->
                        val d = i - pos.value
                        if (abs(d) >= 1f) return@forEachIndexed
                        Box(
                            Modifier.align(Alignment.Center)
                                .offset((shift[i].first * s).dp, (shift[i].second * s).dp)
                                .size(300.dp).graphicsLayer { scaleX = s; scaleY = s },
                        ) {
                            pieces.forEachIndexed { k, p ->
                                val f = 1 + k * .22f
                                Box(
                                    Modifier.offset(p.x, p.y).graphicsLayer {
                                        translationX = sign(d) * widthPx * 1.15f * f * min(1f, abs(d) * f) / s
                                    },
                                ) { p.content() }
                            }
                        }
                    }
                    }
                }
                // Copy: every page's text in one box, so the box takes the tallest and the bars never move.
                Box(Modifier.fillMaxWidth().padding(top = if (compact) 8.dp else 12.dp, bottom = if (compact) 14.dp else 20.dp)) {
                    HEADS.indices.forEach { i ->
                        val d = i - pos.value
                        Column(
                            Modifier.then(
                                if (i == page) Modifier.semantics(mergeDescendants = true) { stateDescription = "${i + 1} из $count" }
                                else Modifier.clearAndSetSemantics { },
                            ),
                        ) {
                            Spacer(Modifier.height(4.dp + if (compact) 12.dp else 16.dp))
                            listOf<@Composable (Modifier) -> Unit>(
                                { m -> FitText(HEADS[i], if (compact) ShowHow.type.onboardingTitleCompact else ShowHow.type.onboardingTitle,
                                    c.textPrimary, m.semantics { heading() }) },
                                { m -> Text(TEXTS[i], style = if (compact) ShowHow.type.onboardingTextCompact else ShowHow.type.onboardingText,
                                    color = c.textSecondary, modifier = m.padding(top = 8.dp).widthIn(max = 336.dp) /* ≈ 36 characters */) },
                            ).forEachIndexed { k, line ->
                                line(Modifier.graphicsLayer {
                                    alpha = (1 - abs(d) * 1.6f).coerceAtLeast(0f)
                                    translationX = sign(d) * 28.dp.toPx() * min(1f, abs(d)) * (1 + k * .4f)
                                })
                            }
                        }
                    }
                    Bars(page, count)
                }
            }
            Controls(page, count, replay, side, onBack = { go(page - 1) }, onNext = { go(page + 1) })
        }
    }
}

@Composable
private fun Wordmark() {
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = "Show How" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PaperStackMark()
        Text("Show How", style = ShowHow.type.settingsWordmark, color = ShowHow.colors.textPrimary)
    }
}

/** Progress: three 4 dp bars, coral up to the current page. */
@Composable
private fun Bars(page: Int, count: Int) {
    val off = if (ShowHow.colors.isDark) Color.White.copy(alpha = .12f) else Color(0xFF151515).copy(alpha = .10f)
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { k ->
            val color by animateColorAsState(if (k <= page) ShowHow.colors.accentPrimary else off, tween(250), label = "bar")
            Box(Modifier.weight(1f).height(4.dp).background(color, RoundedCornerShape(2.dp)))
        }
    }
}

/**
 * A white back circle and one coral pill (Figma «S01 / Page 1–3»). On page 1 the pill stands at the left;
 * from page 2 it rides to the right edge and the back circle grows in where it was. On the last page the
 * pill's label turns from «Далее →» into «Начать» («Готово» on a replay), its right edge staying put.
 */
@Composable
private fun Controls(page: Int, count: Int, replay: Boolean, side: androidx.compose.ui.unit.Dp, onBack: () -> Unit, onNext: () -> Unit) {
    val t = ShowHow.type
    val last = page == count - 1
    val finishLabel = if (replay) "Готово" else "Начать"
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val nextW = with(density) { measurer.measure("Далее", t.labelLarge).size.width.toDp() } + 20.dp + 8.dp + 20.dp + 14.dp
    val finW = with(density) { measurer.measure(finishLabel, t.labelLarge).size.width.toDp() } + 40.dp
    BoxWithConstraints(Modifier.fillMaxWidth().height(84.dp).padding(start = side, end = side, bottom = 12.dp)) {
        val w by animateDpAsState(if (last) finW else nextW, tween(440, easing = Emphasized), label = "pillW")
        val x by animateDpAsState(if (page == 0) 0.dp else maxWidth - (if (last) finW else nextW), tween(440, easing = Emphasized), label = "pillX")
        val backOn = page > 0
        val backAlpha by animateFloatAsState(if (backOn) 1f else 0f, if (backOn) tween(220, 120) else tween(140), label = "backA")
        val backScale by animateFloatAsState(if (backOn) 1f else .6f, if (backOn) tween(320, 100, Emphasized) else tween(200), label = "backS")
        if (backAlpha > 0f) {
            RoundIconButton(
                ShIcons.Back, "Назад", { if (backOn) onBack() },
                Modifier.offset(y = 8.dp).graphicsLayer { alpha = backAlpha; scaleX = backScale; scaleY = backScale }
                    .then(if (backOn) Modifier else Modifier.clearAndSetSemantics { }),
            )
        }
        Box(
            Modifier.offset(x = x, y = 8.dp).width(w).height(48.dp)
                .elevation(Elevation.Create, CircleShape).clip(CircleShape).background(ShowHow.colors.accentPrimary)
                .clickable(role = Role.Button, onClick = onNext)
                .semantics(mergeDescendants = true) { contentDescription = if (last) finishLabel else "Далее" },
            contentAlignment = Alignment.Center,
        ) {
            // Both labels live in the pill: the old one shrinks and fades, the new one clears up.
            val goA by animateFloatAsState(if (last) 0f else 1f, if (last) tween(140) else tween(200, 60), label = "goA")
            val goS by animateFloatAsState(if (last) .82f else 1f, if (last) tween(200) else tween(300, 50, Emphasized), label = "goS")
            val finA by animateFloatAsState(if (last) 1f else 0f, if (last) tween(200, 60) else tween(140), label = "finA")
            val finS by animateFloatAsState(if (last) 1f else .82f, if (last) tween(300, 50, Emphasized) else tween(200), label = "finS")
            Row(
                Modifier.clearAndSetSemantics { }.offset(x = 3.dp).graphicsLayer { alpha = goA; scaleX = goS; scaleY = goS },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Далее", style = t.labelLarge, color = Color.White, maxLines = 1, softWrap = false)
                Icon(ShIcons.Forward, null, Color.White, size = 20.dp)
            }
            Text(
                finishLabel, style = t.labelLarge, color = Color.White, maxLines = 1, softWrap = false,
                modifier = Modifier.clearAndSetSemantics { }.graphicsLayer { alpha = finA; scaleX = finS; scaleY = finS },
            )
        }
    }
}

/**
 * Text whose words never break letter by letter: with very large text the size steps down (8 % a step,
 * to 60 % at most) until no line ends inside a word. Checked on the real layout; the
 * text stays invisible until it fits, so no broken word ever shows.
 */
@Composable
private fun FitText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    var fits by remember(text, style) { mutableStateOf(false) }
    Text(
        text, color = color,
        style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
        modifier = modifier.drawWithContent { if (fits) drawContent() },
        onTextLayout = { r ->
            val broken = (0 until r.lineCount - 1).any { line ->
                val end = r.getLineEnd(line)
                end in 1 until text.length && !text[end - 1].isWhitespace() && !text[end].isWhitespace()
            }
            if (broken && scale > .6f) scale *= .92f else fits = true
        },
    )
}
