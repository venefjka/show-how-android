package app.showhow.designsystem

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import app.showhow.designsystem.component.DescriptionTypography
import org.junit.Assert.assertEquals
import org.junit.Test

class DescriptionTypographyTest {
    private val typography = DescriptionTypography(TextStyle(fontSize = 18.sp, lineHeight = 27.sp))

    @Test fun ordinaryBreaksKeepTheOriginalText() {
        val value = AnnotatedString("Первая строка\nВторая строка")
        assertEquals(value, typography.filter(value).text)
    }

    @Test fun repeatedBlankLinesKeepEditingOffsets() {
        val value = AnnotatedString("Начало\n\n \nКонец")
        val display = typography.filter(value)
        assertEquals(value.length, display.text.length)
        assertEquals(listOf(7, 8), display.text.paragraphStyles.map { it.start })
        for (index in 0..value.length) {
            assertEquals(index, display.offsetMapping.originalToTransformed(index))
            assertEquals(index, display.offsetMapping.transformedToOriginal(index))
        }
    }
}
