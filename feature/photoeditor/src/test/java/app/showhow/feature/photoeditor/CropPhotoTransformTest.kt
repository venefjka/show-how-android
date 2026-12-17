package app.showhow.feature.photoeditor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class CropPhotoTransformTest {
    private val frame = Rect(100f, 100f, 300f, 300f)
    private val photo = Rect(0f, 0f, 400f, 400f)

    @Test fun dragMovesPhotoWithFingerUnderStationaryFrame() {
        val moved = transformCropPhoto(photo, frame, frame.center, Offset(40f, -30f), 1f, 3200f)
        assertEquals(Rect(40f, -30f, 440f, 370f), moved)
        assertEquals(Rect(60f, 130f, 260f, 330f), cropInStartingProjection(frame, photo, moved))
    }

    @Test fun pinchKeepsPhotoPointAtMovingFingerMidpoint() {
        val anchor = Offset(160f, 220f)
        val movement = Offset(10f, -20f)
        val zoomed = transformCropPhoto(photo, frame, anchor, movement, 2f, 3200f)
        assertEquals(800f, zoomed.width, .001f)
        assertEquals(anchor + movement, zoomed.topLeft + anchor * 2f)
        assertEquals(100f, cropInStartingProjection(frame, photo, zoomed).width, .001f)
    }

    @Test fun zoomOutAndPanCannotExposeBackgroundInsideFrame() {
        val moved = transformCropPhoto(photo, frame, frame.center, Offset(900f, -900f), .1f, 3200f)
        assertEquals(frame, moved)
        val zoomed = transformCropPhoto(photo, frame, frame.center, Offset.Zero, 20f, 3200f)
        assertEquals(3200f, zoomed.width, .001f)
    }
}
