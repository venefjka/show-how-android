package app.showhow.designsystem

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.StagePhotoEdge
import app.showhow.designsystem.component.stageBackdrop
import app.showhow.designsystem.theme.StageColors
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class StagePhotoEdgeTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var hostView: View

    // Draw the Compose host directly because Robolectric's window capture can time out.
    private fun pixelsOf(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.let { bounds ->
        compose.runOnIdle {
            Bitmap.createBitmap(bounds.width.toInt(), bounds.height.toInt(), Bitmap.Config.ARGB_8888)
                .also { bitmap ->
                    val canvas = Canvas(bitmap)
                    canvas.translate(-bounds.left, -bounds.top)
                    hostView.draw(canvas)
                }.asImageBitmap().toPixelMap()
        }
    }

    @Test fun exposedViewportUsesStageColorOnlyAboveTheStageBottom() {
        compose.setContent {
            hostView = LocalView.current
            val density = LocalDensity.current
            Box(
                Modifier.size(100.dp).background(Color.White)
                    .stageBackdrop { with(density) { 40.dp.toPx() } }
                    .testTag("viewport"),
            )
        }
        val pixels = pixelsOf("viewport")
        val inStage = pixels.height / 5
        val belowStage = pixels.height / 2
        assertEquals(StageColors.bgStage, pixels[0, inStage])
        assertEquals(StageColors.bgStage, pixels[pixels.width - 1, inStage])
        assertEquals(Color.White, pixels[0, belowStage])
        assertEquals(Color.White, pixels[pixels.width - 1, belowStage])
    }

    @Test fun masksOnlyPhotoCornersAndStopsWhenPhotoIsHidden() {
        val scroll = mutableFloatStateOf(24f)
        compose.setContent {
            hostView = LocalView.current
            val density = LocalDensity.current
            Box(Modifier.size(100.dp).background(Color.White).testTag("stage")) {
                StagePhotoEdge(
                    headerBottom = 20.dp,
                    photoHeight = { 60.dp },
                    scrollUpPx = { with(density) { scroll.floatValue.dp.toPx() } },
                    modifier = Modifier.matchParentSize(),
                )
            }
        }

        val visible = pixelsOf("stage")
        val y = visible.height * 22 / 100
        val left = visible.width * 22 / 100
        val right = visible.width - left - 1
        assertEquals(StageColors.bgStage, visible[left, y])
        assertEquals(StageColors.bgStage, visible[right, y])
        assertEquals(Color.White, visible[visible.width / 2, y])
        assertEquals(Color.White, visible[0, y])
        assertEquals(Color.White, visible[visible.width - 1, y])

        compose.runOnIdle { scroll.floatValue = 70f }
        val hidden = pixelsOf("stage")
        assertEquals(Color.White, hidden[left, y])
        assertEquals(Color.White, hidden[right, y])
    }
}
