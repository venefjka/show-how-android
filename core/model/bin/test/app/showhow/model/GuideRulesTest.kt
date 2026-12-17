package app.showhow.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideRulesTest {
    private fun step(id: String, title: String = "", text: String = "", photos: Int = 0) =
        Block.Step(id, title, text, List(photos) { StepPhoto("$id-p$it", "a", "o", "o", 1, 1, null, 0) })
    private fun section(id: String) = Block.Section(id, "Раздел")

    @Test fun stepNeedsPhotoOrText() {
        assertTrue(GuideRules.isStepEmpty(step("s", title = "  ", text = "\n")))
        assertFalse(GuideRules.isStepEmpty(step("s", title = "Снять крышку")))
        assertFalse(GuideRules.isStepEmpty(step("s", text = "Только текст")))
        assertFalse(GuideRules.isStepEmpty(step("s", photos = 1)))
    }

    @Test fun emptyGuideLeavesNoCard() {
        assertTrue(GuideRules.isGuideEmpty(" ", "\n", listOf(step("a"))))
        assertFalse(GuideRules.isGuideEmpty("", "", listOf(step("a", photos = 1))))
        assertFalse(GuideRules.isGuideEmpty("Название", "", emptyList()))
    }

    @Test fun sectionWithoutStepsKeepsUnnamedDraft() {
        assertFalse(GuideRules.isGuideEmpty("", "", listOf(section("a"))))
    }

    @Test fun emptySectionsAreFound() {
        val blocks = listOf(section("x"), section("y"), step("1", "a"), section("z"))
        assertEquals(listOf("x", "z"), GuideRules.emptySectionIds(blocks))
    }

    @Test fun numbersSkipSections() {
        val blocks = listOf(step("1", "a"), section("s"), step("2", "b"))
        assertEquals(mapOf("1" to 1, "2" to 2), GuideRules.stepNumbers(blocks))
    }

    @Test fun folderNames() {
        assertEquals(FolderNameProblem.BLANK, GuideRules.folderNameProblem("  ", emptyList()))
        assertEquals(FolderNameProblem.DUPLICATE, GuideRules.folderNameProblem(" дом ", listOf("Дом")))
        assertNull(GuideRules.folderNameProblem("Кухня", listOf("Дом")))
    }

    @Test fun sortKeysLeaveRoomAndReportExhaustion() {
        val a = SortKeys.after(null)
        val b = SortKeys.after(a)
        val mid = SortKeys.between(a, b)!!
        assertTrue(mid in (a + 1) until b)
        assertTrue(SortKeys.between(null, a)!! < a)
        assertNull(SortKeys.between(5, 6))
    }
}
