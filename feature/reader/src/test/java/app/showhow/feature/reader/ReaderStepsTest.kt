package app.showhow.feature.reader

import app.showhow.model.Block
import app.showhow.model.StepPhoto
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderStepsTest {
    @Test fun onlyStepsWithPhotosAndBothTextFieldsBlankUseThePhotoOnlyLayout() {
        val photo = StepPhoto("photo", "asset", "", "", 300, 600, null, 0)
        val step = Block.Step("step", " ", "\n\t", listOf(photo))
        assertEquals(true, ReadStep(step, "Раздел").isPhotoOnly)
        assertEquals(false, ReadStep(step.copy(title = "Заголовок"), null).isPhotoOnly)
        assertEquals(false, ReadStep(step.copy(description = "Одна строка"), null).isPhotoOnly)
        assertEquals(false, ReadStep(step.copy(photos = emptyList()), null).isPhotoOnly)
    }

    @Test
    fun sectionHeadingsAndEmptyStepsDoNotOccupyReadingPositions() {
        val blocks = listOf(
            Block.Step("first", "Подготовьте инструменты", "", emptyList()),
            Block.Section("section", "Очистка"),
            Block.Step("blank", " ", "", emptyList()),
            Block.Step("second", "", "Промойте поддон", emptyList()),
        )
        val steps = readingSteps(blocks)
        assertEquals(listOf("first", "second"), steps.map { it.step.id })
        assertEquals(listOf(null, "Очистка"), steps.map { it.section })
        assertEquals(1, resumeStepIndex(steps, "second"))
        assertEquals(0, resumeStepIndex(steps, "blank"))
    }
}
