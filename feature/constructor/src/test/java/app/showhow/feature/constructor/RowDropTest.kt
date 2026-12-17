package app.showhow.feature.constructor

import org.junit.Assert.*
import org.junit.Test

class RowDropTest {
    @Test fun rowKeepsItsPreviewUntilTheSavedOrderPutsItNextToTheTarget() {
        val drop = RowDrop(targetId = "target", before = false, center = 200f)
        assertFalse(drop.isCommitted(sourceIndex = 0, targetIndex = 2))
        assertFalse(drop.isCommitted(sourceIndex = -1, targetIndex = 0))
        assertTrue(drop.isCommitted(sourceIndex = 2, targetIndex = 1))
        assertFalse(drop.copy(targetId = null).isCommitted(sourceIndex = 2, targetIndex = 1))
    }

    @Test fun landingAccountsForRowsOfDifferentHeights() {
        val before = landingCenter(targetTop = 100, targetHeight = 60, rowHeight = 72f, after = false)
        val after = landingCenter(targetTop = 100, targetHeight = 60, rowHeight = 72f, after = true)
        assertEquals(136f, before, .001f)
        assertEquals(124f, after, .001f)
        assertEquals(-88f, RowDrop("target", before = false, center = after).scrollOffset(72f), .001f)
    }
}
