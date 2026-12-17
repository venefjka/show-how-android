package app.showhow

import android.content.res.Resources
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** White paper in both themes. The SVG's geometry AND lighting share one 2.4 s timeline. */
@Composable
internal fun PaperStack(progress: State<Float>, modifier: Modifier = Modifier, onReady: () -> Unit = {}) {
    val resources = LocalContext.current.resources
    val model = produceState<PaperStackModel?>(null, resources) {
        value = withContext(Dispatchers.IO) { PaperStackModel.load(resources) }
    }.value
    LaunchedEffect(model) {
        if (model != null) onReady()
    }
    if (model == null) {
        Image(painterResource(R.drawable.splash_mark), contentDescription = null, modifier = modifier)
    } else {
        Canvas(modifier) {
            val position = progress.value.coerceIn(0f, 1f) * 100f
            scale(size.width / 108f, size.height / 108f, pivot = Offset.Zero) {
                model.paths.forEach { sheet ->
                    sheet.path.rewind()
                    var cursor = 0
                    sheet.commands.forEach { command ->
                        if (command == 'Z') sheet.path.close() else {
                            val x = sample(sheet.coordinates[cursor++], position)
                            val y = sample(sheet.coordinates[cursor++], position)
                            if (command == 'M') sheet.path.moveTo(x, y) else sheet.path.lineTo(x, y)
                        }
                    }
                    val gradient = sheet.gradient
                    if (gradient != null) {
                        val brush = Brush.linearGradient(
                            *gradient.stops.map { stop ->
                                stop.offset to sampleColor(stop.colors, position)
                            }.toTypedArray(),
                            start = Offset(sample(gradient.points[0], position), sample(gradient.points[1], position)),
                            end = Offset(sample(gradient.points[2], position), sample(gradient.points[3], position)),
                        )
                        drawPath(sheet.path, brush)
                    } else if (sheet.fill != Color.Transparent) drawPath(sheet.path, sheet.fill)
                    sheet.stroke?.let {
                        drawPath(sheet.path, it, style = Stroke(sheet.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}

private fun sample(values: FloatArray, position: Float): Float {
    val i = position.toInt().coerceAtMost(values.lastIndex)
    return values[i] + (values[(i + 1).coerceAtMost(values.lastIndex)] - values[i]) * (position - position.toInt())
}

private fun sampleColor(values: List<Color>, position: Float): Color {
    val i = position.toInt().coerceAtMost(values.lastIndex)
    return lerp(values[i], values[(i + 1).coerceAtMost(values.lastIndex)], position - position.toInt())
}

private data class PaperStop(val offset: Float, val colors: List<Color>)
private data class PaperGradient(val points: List<FloatArray>, val stops: List<PaperStop>)
private data class PaperPath(
    val commands: List<Char>, val coordinates: List<FloatArray>, val fill: Color,
    val gradient: PaperGradient?, val stroke: Color?, val width: Float,
    val path: Path = Path(),
)

private class PaperStackModel(val paths: List<PaperPath>) {
    companion object {
        // Parsing and resource I/O run off the UI thread; paths are local to this screen.
        fun load(resources: Resources): PaperStackModel {
            val json = resources.openRawResource(R.raw.paper_stack).bufferedReader().use { JSONObject(it.readText()) }
            val gradients = json.getJSONArray("gradients").objects().associate { g ->
                g.getString("id") to PaperGradient(
                    g.getJSONArray("points").let { a -> List(a.length()) { a.getJSONArray(it).floats() } },
                    g.getJSONArray("stops").objects().map { s ->
                        PaperStop(s.getDouble("offset").toFloat(), s.getJSONArray("colors").let { a ->
                            List(a.length()) { Color(AndroidColor.parseColor(a.getString(it))) }
                        })
                    },
                )
            }
            val number = Regex("-?\\d+(?:\\.\\d+)?")
            return PaperStackModel(json.getJSONArray("paths").objects().map { p ->
                val data = p.getJSONArray("data")
                val frames = List(data.length()) { index -> number.findAll(data.getString(index)).map { it.value.toFloat() }.toList() }
                val fill = p.getString("fill")
                PaperPath(
                    data.getString(0).filter { it in "MLZ" }.toList(),
                    frames.first().indices.map { coordinate -> FloatArray(frames.size) { frames[it][coordinate] } },
                    if (fill.startsWith("#")) Color(AndroidColor.parseColor(fill)) else Color.Transparent,
                    gradients[fill.removePrefix("url(#").removeSuffix(")")],
                    if (p.has("stroke")) Color(AndroidColor.parseColor(p.getString("stroke"))) else null,
                    p.getDouble("width").toFloat(),
                )
            })
        }
    }
}

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
private fun JSONArray.floats() = FloatArray(length()) { getDouble(it).toFloat() }
