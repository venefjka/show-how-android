package app.showhow.feature.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderPhotoGeometryTest {
    @Test fun portraitFitsWithoutCroppingAndPansOnlyWhereLargerThanViewport() {
        val viewport = Size(360f, 480f)
        val photo = fittedPhoto(viewport, Size(300f, 600f))
        assertEquals(Size(240f, 480f), photo)
        assertEquals(Offset.Zero, photoPan(Offset(200f, -300f), viewport, photo, 1f))
        assertEquals(Offset(60f, -240f), photoPan(Offset(200f, -300f), viewport, photo, 2f))
    }

    @Test fun zoomKeepsTheImagePointUnderTheTap() {
        val tap = Offset(20f, -40f)
        val enlarged = photoZoomPan(Offset.Zero, tap, 1f, 2.5f)
        assertEquals(Offset(-30f, 60f), enlarged)
        assertEquals(Offset.Zero, photoZoomPan(enlarged, tap, 2.5f, 1f))
    }

    @Test fun pageThresholdAcceptsDistanceOrVelocityInTheDragDirection() {
        assertEquals(0, pageDirection(-70f, 0f, 360f, 650f))
        assertEquals(1, pageDirection(-73f, 0f, 360f, 650f))
        assertEquals(-1, pageDirection(20f, 700f, 360f, 650f))
        assertEquals(0, pageDirection(20f, -700f, 360f, 650f))
    }

    @Test fun transitionFitsTheFullPhotoInTheStepBounds() {
        val source = Rect(20f, 80f, 340f, 240f)
        val viewport = Rect(0f, 80f, 360f, 560f)
        assertEquals(Offset(0f, -160f) to 1f / 3f, photoOrigin(source, viewport, Size(360f, 480f)))
    }
}
