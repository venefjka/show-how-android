package app.showhow.spike

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.os.Build
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.showhow.designsystem.component.CapsuleTool
import app.showhow.designsystem.component.RoundButtonStyle
import app.showhow.designsystem.component.RoundIconButton
import app.showhow.designsystem.component.ShIcons
import app.showhow.render.EditModel
import app.showhow.render.EditObject
import app.showhow.render.HitTest
import app.showhow.render.PhotoRenderer
import app.showhow.render.SpikeScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/** Photo renderer feasibility spike. Debug only (the photo is a debug asset); not a product screen. */
@Composable
fun RenderSpikeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val renderer = remember { PhotoRenderer() }
    var model by remember { mutableStateOf(SpikeScene.model()) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var log by remember { mutableStateOf("Загрузка фото…") }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var drawNs by remember { mutableStateOf(LongArray(0)) }
    var recording by remember { mutableStateOf(false) }

    fun report(s: String) { log = s; Log.i("RenderSpike", s.replace("\n", " | ")) }

    LaunchedEffect(Unit) {
        photo = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("spike.jpg").use { BitmapFactory.decodeStream(it) } }.getOrNull()
        }
        report(photo?.let { "Фото ${it.width}×${it.height}, объектов ${model.objects.size}. Устройство: ${Build.MODEL}, API ${Build.VERSION.SDK_INT}" }
            ?: "Нет spike.jpg (только debug-сборка)")
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF151515)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundIconButton(ShIcons.Back, "Назад", onBack, style = RoundButtonStyle.Stage)
            Text(log, color = Color.White, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f))
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                detectTransformGestures { _, p, z, _ -> zoom = (zoom * z).coerceIn(1f, 8f); pan += p }
            },
        ) {
            val bmp = photo
            if (bmp != null) Canvas(Modifier.fillMaxSize()) {
                val (ow, oh) = renderer.outputSize(model, bmp.width, bmp.height)
                val fit = minOf(size.width / ow, size.height / oh)
                val dw = (ow * fit).toInt(); val dh = (oh * fit).toInt()
                val m = renderer.photoToOutput(model, bmp.width, bmp.height, dw, dh).apply {
                    postTranslate((size.width - dw) / 2, (size.height - dh) / 2)
                    postScale(zoom, zoom, size.width / 2, size.height / 2)
                    postTranslate(pan.x, pan.y)
                }
                drawIntoCanvas {
                    val t = System.nanoTime()
                    renderer.draw(it.nativeCanvas, bmp, model, m, bmp.width, bmp.height)
                    if (recording) drawNs += System.nanoTime() - t
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CapsuleTool("Панорама", onClick = {
                scope.launch {
                    // 4 s of zoom 1→6→1 with a circular pan, one step per frame; frame gaps show dropped frames.
                    drawNs = LongArray(0); recording = true
                    val gaps = ArrayList<Long>()
                    var start = 0L; var last = 0L
                    while (true) {
                        val now = withFrameNanos { it }
                        if (start == 0L) { start = now; last = now; continue }
                        gaps += now - last; last = now
                        val t = (now - start) / 4e9
                        if (t >= 1) break
                        zoom = 1f + 5f * sin(PI * t).toFloat()
                        pan = Offset((200 * sin(2 * PI * t)).toFloat(), (200 * sin(4 * PI * t)).toFloat())
                    }
                    recording = false; zoom = 1f; pan = Offset.Zero
                    val ms = gaps.map { it / 1e6 }.sorted()
                    val draws = drawNs.map { it / 1e6 }.sorted()
                    report("Панорама 4 с: ${ms.size} кадров = ${"%.0f".format(ms.size / 4.0)} к/с; p95 кадра ${"%.1f".format(ms[ms.size * 95 / 100])} мс, макс ${"%.1f".format(ms.last())} мс; " +
                        "кадров > 25 мс: ${ms.count { it > 25 }}\nОтрисовка (CPU) медиана ${"%.2f".format(draws[draws.size / 2])} мс, p95 ${"%.2f".format(draws[draws.size * 95 / 100])} мс")
                }
            }, onStrong = true)
            CapsuleTool("Применить", onClick = {
                val bmp = photo ?: return@CapsuleTool
                scope.launch {
                    report("Рендер…")
                    val src = File(context.cacheDir, "spike-src.jpg")
                    withContext(Dispatchers.IO) { context.assets.open("spike.jpg").use { i -> src.outputStream().use { i.copyTo(it) } } }
                    val runs = (1..3).map {
                        val t = System.nanoTime()
                        val size = renderer.renderToFile(src, model, File(context.cacheDir, "spike-out.jpg"))
                        ((System.nanoTime() - t) / 1e6) to size
                    }
                    val out = File(context.cacheDir, "spike-out.jpg")
                    report("Применить (декод 3072 + 50 объектов + JPEG 85): ${runs.joinToString { "%.0f".format(it.first) }} мс; " +
                        "результат ${runs[0].second.first}×${runs[0].second.second}, ${out.length() / 1024} КБ")
                }
            }, onStrong = true)
            CapsuleTool("Открыть снова", onClick = {
                val bmp = photo ?: return@CapsuleTool
                val json = model.toJson()
                val back = EditModel.fromJson(json)
                val paint = Paint().apply { textSize = 1f }
                // Each object tapped at one of its own points must come back as that object.
                val found = back.objects.count { o ->
                    val (x, y) = when (o) {
                        is EditObject.Pen -> o.points[o.points.size / 2].let { it.x * bmp.width to it.y * bmp.height }
                        is EditObject.Arrow -> o.to.x * bmp.width to o.to.y * bmp.height
                        is EditObject.Rect -> o.box.left * bmp.width to o.box.top * bmp.height
                        is EditObject.Ellipse -> o.box.left * bmp.width to o.box.top * bmp.height
                        is EditObject.Text -> (o.at.x * bmp.width + 2) to (o.at.y * bmp.height + 2)
                        is EditObject.Eraser -> return@count false
                    }
                    HitTest.find(back.copy(objects = listOf(o)), x, y, bmp.width, bmp.height, 24f) { t ->
                        paint.textSize = t.size * bmp.width; t.text.lines().maxOf(paint::measureText)
                    } != null
                }
                val selectable = back.objects.count { it !is EditObject.Eraser }
                model = back
                report("Открыть снова: JSON ${json.length / 1024} КБ, модель совпала: ${back == SpikeScene.model()}; выбираемых объектов найдено $found из $selectable")
            }, onStrong = true)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CapsuleTool("Отразить", onClick = { model = model.copy(mirror = !model.mirror) }, onStrong = true)
            CapsuleTool("↻", onClick = { model = model.copy(rotation = (model.rotation + 1) % 4) }, onStrong = true)
        }
    }
}
