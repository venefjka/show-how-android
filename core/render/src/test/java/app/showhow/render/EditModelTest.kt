package app.showhow.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditModelTest {
    @Test fun jsonRoundTripKeepsEveryObject() {
        val m = SpikeScene.model(rotation = 1, mirror = true)
        assertEquals(m, EditModel.fromJson(m.toJson()))
    }

    /** Version 1 as written today must keep opening after updates. Unknown keys are ignored. */
    @Test fun version1KeepsOpening() {
        val json = """{"version":1,"rotation":2,"objects":[{"t":"arrow","id":3,"from":{"x":0.1,"y":0.2},"to":{"x":0.5,"y":0.6},"color":-1,"width":0.01,"future":true}]}"""
        val m = EditModel.fromJson(json)
        assertEquals(2, m.rotation)
        assertEquals(EditObject.Arrow(3, NPoint(0.1f, 0.2f), NPoint(0.5f, 0.6f), -1, 0.01f), m.objects.single())
    }

    @Test fun outputSizeFollowsCropAndRotation() {
        val r = PhotoRenderer()
        val m = EditModel(crop = NRect(0f, 0f, 0.5f, 1f), rotation = 1)
        assertEquals(1000 to 1000, r.outputSize(m, 2000, 1000))
        assertEquals(1000 to 2000, r.outputSize(EditModel(rotation = 1), 2000, 1000))
    }

    @Test fun hitTestFindsTopmostAndIgnoresEmptySpace() {
        val rect = EditObject.Rect(1, NRect(0.1f, 0.1f, 0.5f, 0.5f), 0, 0.01f)
        val pen = EditObject.Pen(2, listOf(NPoint(0.2f, 0.2f), NPoint(0.4f, 0.4f)), 0, 0.01f)
        val m = EditModel(objects = listOf(rect, pen))
        assertEquals(pen, HitTest.find(m, 300f, 300f, 1000, 1000, 10f) { 0f })
        assertNotNull(HitTest.find(m, 450f, 150f, 1000, 1000, 10f) { 0f })
        assertNull(HitTest.find(m, 900f, 900f, 1000, 1000, 10f) { 0f })
    }

    @Test fun eraserOnlyHidesPenStrokesPaintedBeforeIt() {
        val rect = EditObject.Rect(1, NRect(.1f, .1f, .5f, .5f), -1, .01f)
        val points = listOf(NPoint(.2f, .2f), NPoint(.4f, .4f))
        val pen = EditObject.Pen(2, points, -1, .01f)
        val eraser = EditObject.Eraser(3, points, .03f)
        val laterPen = pen.copy(id = 4)
        fun hit(vararg marks: EditObject) = HitTest.find(
            EditModel(objects = marks.toList()), 300f, 300f, 1000, 1000, 10f,
        ) { 0f }
        assertEquals(rect, hit(rect, pen, eraser))
        assertEquals(laterPen, hit(rect, pen, eraser, laterPen))
    }

    @Test fun legacyErasuresSplitOnlyEarlierInkAndKeepDrawingOrder() {
        val points = listOf(NPoint(.1f, .5f), NPoint(.9f, .5f))
        val pen = EditObject.Pen(1, points, -1, .01f)
        val rect = EditObject.Rect(2, NRect(.1f, .1f, .9f, .9f), -1, .01f)
        val eraser = EditObject.Eraser(3, listOf(NPoint(.5f, .2f), NPoint(.5f, .8f)), .04f)
        val laterPen = pen.copy(id = 4)
        val result = EditModel(objects = listOf(pen, rect, eraser, laterPen)).resolveErasures(900, 1200)
        val first = result.objects[0] as EditObject.Pen
        val second = result.objects[1] as EditObject.Pen
        assertEquals(pen.id, first.id)
        assertTrue(second.id > laterPen.id)
        assertTrue(first.points.last().x < .5f)
        assertTrue(second.points.first().x > .5f)
        assertEquals(listOf(rect, laterPen), result.objects.drop(2))
    }

    @Test fun rotationUsesPhotoPixelsAndHitTestingFollowsTheRotatedObject() {
        val center = NPoint(.5f, .5f)
        val width = 1000
        val height = 2000
        val pen = EditObject.Pen(1, listOf(NPoint(.3f, .5f), NPoint(.7f, .5f)), -1, .01f)
        val turned = pen.turned(center, 90f, width, height) as EditObject.Pen
        assertEquals(.5f, turned.points.first().x, .0001f)
        assertEquals(.4f, turned.points.first().y, .0001f)
        val rect = EditObject.Rect(2, NRect(.2f, .45f, .8f, .55f), -1, .01f, angleDegrees = 90f)
        val edit = EditModel(objects = listOf(rect))
        assertEquals(rect, HitTest.find(edit, 500f, 760f, width, height, 0f) { 0f })
        assertNull(HitTest.find(edit, 740f, 1000f, width, height, 0f) { 0f })
    }
}
