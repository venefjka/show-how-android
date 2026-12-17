package app.showhow.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import java.io.File

fun Modifier.stepPhotoSelection(highlighted: Boolean, showRing: Boolean): Modifier =
    graphicsLayer { alpha = if (highlighted) 1f else .6f }
        .drawBehind {
            if (showRing) drawRoundRect(
                Color.White, Offset(-3.dp.toPx(), -3.dp.toPx()), Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                CornerRadius(15.dp.toPx()), style = Stroke(2.dp.toPx()),
            )
        }

@Composable
fun StepPhotoThumbImage(path: String) {
    val context = LocalContext.current
    AsyncImage(
        model = remember(context, path) { ImageRequest.Builder(context).data(File(path)).size(168).build() },
        contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
    )
}
