package app.showhow.feature.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.showhow.designsystem.component.NoCover
import coil3.compose.AsyncImage
import java.io.File

@Composable
internal fun LibraryCover(path: String?) {
    if (path == null) NoCover()
    else AsyncImage(model = File(path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
}
