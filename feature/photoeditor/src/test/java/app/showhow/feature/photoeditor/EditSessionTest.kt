package app.showhow.feature.photoeditor

import app.showhow.render.EditModel
import app.showhow.render.EditObject
import app.showhow.render.NPoint
import app.showhow.render.NRect
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditSessionTest {
    @get:Rule val folder = TemporaryFolder()
    private val accent = 0xffe75b50.toInt()
    private val position = NPoint(.3f, .4f)
    private val line = listOf(position, NPoint(.7f, .8f))

    @Test fun oneUndoPerGestureAndResetRestoresExistingEditableObjects() {
        val label = EditObject.Text(12, position, "Поддон", accent, .05f, true)
        val original = EditModel(objects = listOf(label))
        val session = EditSession(original, accent)
        session.draw(line.take(1))
        session.draw(line)
        session.completeDrawing(1000, 1000)
        val withPen = session.model
        assertEquals(2, withPen.objects.size)
        session.use(Tool.Eraser)
        session.draw(line)
        session.completeDrawing(1000, 1000)
        assertEquals(listOf(label), session.model.objects)
        session.undo()
        assertEquals(withPen, session.model)
        session.reset()
        assertEquals(EditModel(), session.model)
        session.undo()
        assertEquals(withPen, session.model)
        session.undo()
        assertEquals(original, session.model)
        session.redo()
        assertEquals(withPen, session.model)
        assertEquals(withPen, EditModel.fromJson(withPen.toJson()))
    }

    @Test fun fragmentsStayCutAfterMovingAndReopening() {
        val session = EditSession(EditModel(), accent)
        session.draw(listOf(NPoint(.1f, .5f), NPoint(.9f, .5f)))
        session.completeDrawing(1000, 2000)
        session.use(Tool.Eraser)
        session.draw(listOf(NPoint(.5f, .4f), NPoint(.5f, .6f)))
        session.completeDrawing(1000, 2000)
        val fragments = session.model.objects.filterIsInstance<EditObject.Pen>()
        assertEquals(2, fragments.size)
        assertTrue(fragments[0].points.last().x < .5f)
        assertTrue(fragments[1].points.first().x > .5f)
        assertEquals(2, fragments.map { it.id }.distinct().size)
        session.move(fragments[0], 0f, .1f)
        session.finishGesture(true)
        val restored = EditModel.fromJson(session.model.toJson())
        val moved = restored.objects.first() as EditObject.Pen
        assertEquals(.6f, moved.points.last().y, .0001f)
        assertEquals(fragments[0].points.last().x, moved.points.last().x, .0001f)
        assertEquals(fragments[1], restored.objects.last())
        session.undo()
        assertEquals(fragments, session.model.objects)
        session.undo()
        assertEquals(1, session.model.objects.size)
    }

    @Test fun newLabelStartsHorizontalAfterTurningAndMirroringThePhoto() {
        for (mirror in listOf(false, true)) {
            val session = EditSession(EditModel(rotation = 1, mirror = mirror), accent)
            session.saveText(null, position, "Поддон")
            val label = session.selected as EditObject.Text
            assertEquals(if (mirror) 1 else 3, label.rotation)
            session.saveText(label, position, "Решётка")
            assertEquals(label.rotation, (session.selected as EditObject.Text).rotation)
        }
    }

    @Test fun rotationPreviewCommitsOnceAndSurvivesReopening() {
        val rectangle = EditObject.Rect(1, NRect(.2f, .4f, .8f, .6f), accent, .01f)
        val initial = EditModel(objects = listOf(rectangle))
        val session = EditSession(initial, accent)
        session.select(rectangle)
        val center = NPoint(.5f, .5f)
        session.turnMark(rectangle, center, 18f, 900, 1200)
        session.turnMark(rectangle, center, 63f, 900, 1200)
        assertEquals(initial, session.model)
        session.finishGesture(true)
        val restored = EditModel.fromJson(session.model.toJson())
        assertEquals(rectangle.copy(angleDegrees = 63f), restored.objects.single())
        session.undo()
        assertEquals(initial, session.model)
        assertFalse(session.canUndo)
    }

    @Test fun cropCanBeCancelledOrAppliedAsOneSnapshot() {
        val session = EditSession(EditModel(), accent)
        val cropped = EditModel(crop = NRect(.1f, .2f, .9f, .9f), rotation = 1, mirror = true)
        session.enterCrop()
        session.geometry(cropped)
        session.finishCrop(false)
        assertFalse(session.canUndo)
        session.enterCrop()
        session.geometry(cropped)
        session.finishCrop(true)
        assertEquals(cropped, session.model)
        session.undo()
        assertEquals(EditModel(), session.model)
    }

    @Test fun selectionKeepsIdAndColorAndWhitespaceDoesNotCreateALabel() {
        val session = EditSession(EditModel(), accent)
        session.use(Tool.Text)
        session.saveText(null, position, " \n ")
        assertTrue(session.model.objects.isEmpty())
        session.saveText(null, position, "Поддон")
        val label = session.selected as EditObject.Text
        session.saveText(label, position, "Решётка")
        session.toggleBackground()
        session.recolor(0xff00ff00.toInt(), false)
        session.recolor(0xff00ee00.toInt(), true)
        val changed = session.selected as EditObject.Text
        assertEquals(label.id, changed.id)
        assertEquals("Решётка", changed.text)
        assertFalse(changed.background)
        assertEquals(changed.color, session.color)
        session.undo()
        assertEquals(label.color, (session.model.objects.single() as EditObject.Text).color)
    }

    @Test fun displayRatioUsesRotatedOriginalCoordinates() {
        val crop = ratioCrop(EditModel(rotation = 1), .75f, 900, 1200)
        assertEquals(.75f, crop.height * 1200 / (crop.width * 900), .001f)
        assertEquals(.5f, (crop.left + crop.right) / 2, .001f)
    }

    @Test fun draftRestoresOnlyForItsCommittedRevision() = runBlocking {
        val root = folder.newFolder()
        val draft = PhotoEditDraft({ root }, "editor")
        val model = EditModel(mirror = true)
        draft.write(7, model)
        assertEquals(model, PhotoEditDraft({ root }, "editor").read(7))
        assertNull(draft.read(8))
        draft.clear()
        assertNull(draft.read(7))
    }
}
