package app.showhow.designsystem.component

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size as CoilSize
import coil3.transform.Transformation
import java.io.File

/**
 * The selected photo shown whole; the rest of the box is the same photo enlarged, blurred and darkened
 * The backdrop is a tiny pre-blurred bitmap, not a live blur.
 */
@Composable
fun LetterboxPhoto(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    decodeSize: IntSize? = null,
) {
    val context = LocalContext.current
    Box(modifier.clipToBounds().background(Color(0xFF222222))) {
        AsyncImage(
            model = remember(path) { ImageRequest.Builder(context).data(File(path)).size(48).transformations(BlurBackdrop).build() },
            contentDescription = null, contentScale = ContentScale.Crop,
            colorFilter = Darken, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.15f; scaleY = 1.15f },
        )
        AsyncImage(
            model = remember(context, path, decodeSize) {
                ImageRequest.Builder(context).data(File(path)).apply {
                    if (decodeSize != null) size(decodeSize.width, decodeSize.height)
                }.build()
            },
            contentDescription = contentDescription, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Prototype: brightness ×0.72. */
private val Darken = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(.72f, .72f, .72f, 1f) })

/** Three box-blur passes on a 48 px copy ≈ the prototype's blur 24 at screen size. */
private object BlurBackdrop : Transformation() {
    override val cacheKey = "letterbox-blur-1"
    override suspend fun transform(input: Bitmap, size: CoilSize): Bitmap {
        val w = input.width; val h = input.height
        val px = IntArray(w * h).also { input.getPixels(it, 0, w, 0, 0, w, h) }
        repeat(3) { boxBlur(px, w, h, 3) }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(px.size)
        pass(px, tmp, w, h, r, horizontal = true)
        pass(tmp, px, w, h, r, horizontal = false)
    }

    private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        for (l in 0 until lines) {
            for (i in 0 until len) {
                var a = 0; var rr = 0; var g = 0; var b = 0; var n = 0
                for (k in -r..r) {
                    val j = (i + k).coerceIn(0, len - 1)
                    val c = src[if (horizontal) l * w + j else j * w + l]
                    a += c ushr 24; rr += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF; n++
                }
                dst[if (horizontal) l * w + i else i * w + l] = ((a / n) shl 24) or ((rr / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
        }
    }
}



