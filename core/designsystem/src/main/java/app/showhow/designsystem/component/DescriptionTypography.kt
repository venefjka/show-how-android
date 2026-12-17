package app.showhow.designsystem.component

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.TextUnit

/** The same paragraph rhythm for reading and editing, scaled with the description typography. */
class DescriptionTypography(private val style: TextStyle) : VisualTransformation {
    val paragraphGap: TextUnit = style.lineHeight * .6f

    fun format(value: String): AnnotatedString = filter(AnnotatedString(value)).text

    override fun filter(text: AnnotatedString): TransformedText {
        val blanks = completedBlankLine.findAll(text.text).toList()
        if (blanks.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

        // ParagraphStyle supplies a break at each end of its range. Neutralize the corresponding
        // newline glyphs to avoid laying out a second break. Every source offset keeps its place.
        val display = StringBuilder(text.text)
        val result = AnnotatedString.Builder()
        for (blank in blanks) {
            val start = blank.range.first
            val end = blank.range.last
            if (start > 0) display[start - 1] = '\u200B'
            if (end < text.lastIndex) display[end] = '\u200B'
        }
        result.append(display.toString())
        for (blank in blanks) {
            val start = blank.range.first
            val end = blank.range.last + 1
            result.addStyle(ParagraphStyle(lineHeight = paragraphGap), start, end)
            result.addStyle(SpanStyle(fontSize = style.fontSize * .6f), start, end)
        }
        return TransformedText(result.toAnnotatedString(), OffsetMapping.Identity)
    }

    private companion object {
        val completedBlankLine = Regex("(?m)^[ \\t]*\\n")
    }
}
