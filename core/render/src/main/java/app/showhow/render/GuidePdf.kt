package app.showhow.render

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import app.showhow.model.Block
import app.showhow.model.Guide
import app.showhow.model.GuideStatus
import app.showhow.model.StepPhoto
import java.io.File
import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

const val A4_WIDTH = 595
const val A4_HEIGHT = 842
private const val UNTITLED_PDF_GUIDE = "Без названия"
private const val MAX_FILE_NAME_BYTES = 251 // Leave 4 bytes for the extension.
private val invalidFileNameChars = Regex("""[\s\p{Z}/\\:*?"<>|\p{Cc}]+""")

fun pdfFileName(title: String): String {
    val safe = title.trim().replace(invalidFileNameChars, "_").trim('.')
    val codePoints = safe.codePoints().iterator()
    var bytes = 0
    val name = buildString {
        while (codePoints.hasNext()) {
            val point = String(Character.toChars(codePoints.nextInt()))
            bytes += point.toByteArray().size
            if (bytes > MAX_FILE_NAME_BYTES) break
            append(point)
        }
    }.trimEnd('.')
    return (name.ifBlank { "Без_названия" }) + ".pdf"
}

class PdfPhotoException : IOException()

/** Canvas coordinates are PDF points. Call from an I/O dispatcher. */
suspend fun writeGuidePdf(
    guide: Guide,
    file: File,
    regular: Typeface,
    bold: Typeface,
    medium: Typeface,
    semibold: Typeface,
): Int {
    val coroutine = currentCoroutineContext()
    val pages = layoutGuidePdf(guide, regular, bold, medium, semibold) { coroutine.ensureActive() }
    val document = PdfDocument()
    try {
        pages.draw(document, guide.status == GuideStatus.DRAFT)
        coroutine.ensureActive()
        file.outputStream().buffered().use { document.writeTo(it) }
        coroutine.ensureActive()
        return pages.count
    } finally {
        document.close()
    }
}

internal fun layoutGuidePdf(
    guide: Guide,
    regular: Typeface,
    bold: Typeface,
    medium: Typeface = regular,
    semibold: Typeface = bold,
    checkCancelled: () -> Unit = {},
): GuidePages {
    val pages = GuidePages(regular, bold, semibold, checkCancelled)
    val stepCount = guide.blocks.count { it is Block.Step }
    val steps = when {
        stepCount % 100 in 11..14 -> "шагов"
        stepCount % 10 == 1 -> "шаг"
        stepCount % 10 in 2..4 -> "шага"
        else -> "шагов"
    }
    val meta = measurePdfText("$stepCount $steps",
        420, medium, 9f, 12f, META_INK, 0.01f)
    val introTitle = measurePdfText(guide.title.trim().ifBlank { UNTITLED_PDF_GUIDE },
        499, bold, 24f, 29f, INK, -0.02f)
    val introDescription = measurePdfText(guide.description.trim(), 420, regular, 10.5f, 15.5f, INK)
    pages.intro(meta, introTitle, introDescription)
    var number = 0
    var pendingSection: PdfText? = null
    guide.blocks.forEach { block ->
        checkCancelled()
        when (block) {
            is Block.Section -> {
                pendingSection?.let(pages::section)
                pendingSection = measurePdfText(block.title.trim(), 484, bold, 13f, 17f, INK, -0.005f)
                    .takeUnless { it.isEmpty }
            }
            is Block.Step -> {
                val label = measurePdfText("Шаг ${++number}", 484, semibold, 9f, 12f, CORAL, 0.01f)
                val title = measurePdfText(block.title.trim(), 484, semibold, 12.5f, 16f, INK)
                val description = measurePdfText(block.description.trim(), 484, regular, 10f, 15f, INK, paragraphGap = 5f)
                pages.step(pendingSection, label, title, description, block.photos)
                pendingSection = null
            }
        }
    }
    pendingSection?.let(pages::section)
    pages.finish()
    return pages
}

private val INK = 0xFF151515.toInt()
private val META_INK = 0xFF696969.toInt()
private val CORAL = 0xFFE75B50.toInt()

internal class PdfText(val lines: List<PdfLine>) {
    val height = lines.sumOf { it.height.toDouble() }.toFloat()
    val firstHeight get() = lines.firstOrNull()?.height ?: 0f
    val isEmpty get() = lines.isEmpty()
}

internal class PdfLine(
    private val layout: StaticLayout,
    private val index: Int,
    private val lineHeight: Float,
    private val paragraphGap: Float,
) {
    val height get() = lineHeight + paragraphGap

    fun draw(canvas: Canvas, x: Float, y: Float) {
        val top = layout.getLineTop(index)
        val bottom = layout.getLineBottom(index)
        val offset = y + (lineHeight - (bottom - top)) / 2f - top
        canvas.save()
        canvas.translate(x, offset)
        canvas.clipRect(0, top, layout.width, bottom)
        layout.draw(canvas)
        canvas.restore()
    }
}

private fun measurePdfText(
    value: String,
    width: Int,
    typeface: Typeface,
    size: Float,
    lineHeight: Float,
    color: Int,
    tracking: Float = 0f,
    paragraphGap: Float = 0f,
): PdfText {
    if (value.isBlank()) return PdfText(emptyList())
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.typeface = typeface
        textSize = size
        letterSpacing = tracking
    }
    val paragraphs = value.split('\n')
    return PdfText(paragraphs.flatMapIndexed { paragraphIndex, paragraph ->
        val layout = StaticLayout.Builder.obtain(paragraph, 0, paragraph.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
        List(layout.lineCount) { index ->
            val gap = if (index == layout.lineCount - 1 && paragraphIndex < paragraphs.lastIndex) paragraphGap else 0f
            PdfLine(layout, index, lineHeight, gap)
        }
    })
}

internal class GuidePages(
    private val regular: Typeface,
    private val bold: Typeface,
    private val semibold: Typeface,
    private val checkCancelled: () -> Unit,
) {
    private val left = 48f
    private val width = A4_WIDTH - 2 * left
    private val top = 48f
    private val bottom = 796f
    private val stepInset = 15f
    private val pages = mutableListOf<List<(Canvas) -> Unit>>()
    private var page = mutableListOf<(Canvas) -> Unit>()
    private var y = top
    val count get() = pages.size

    private fun ensureRoom(height: Float) {
        if (page.isNotEmpty() && y + height > bottom) finish()
    }

    fun intro(meta: PdfText, title: PdfText, description: PdfText) {
        text(meta)
        y += 6f
        text(title, keepAfter = if (description.isEmpty) 18f else 7f + description.firstHeight)
        if (!description.isEmpty) {
            y += 7f
            text(description, keepAfter = 18f)
        }
        y += 16f
        val ruleY = y
        page.add { canvas -> canvas.drawRoundRect(left, ruleY, left + 28f, ruleY + 2f, 1f, 1f, fill(CORAL)) }
        y += 20f
    }

    fun section(heading: PdfText, keepAfter: Float = 0f) {
        val height = 18f + heading.height + keepAfter
        ensureRoom(if (height <= bottom - top) height else 10f + heading.firstHeight)
        y += 10f
        text(heading, indent = stepInset, keepAfter = 8f + keepAfter, marker = true)
        y += 8f
    }

    fun step(section: PdfText?, label: PdfText, title: PdfText, description: PdfText, photos: List<StepPhoto>) {
        val texts = listOf(label, title, description).filterNot { it.isEmpty }
        val textHeight = texts.sumOf { it.height.toDouble() }.toFloat() + 2f * (texts.size - 1)
        val sectionHeight = if (section == null) 0f else section.height + 18f
        val groups = photoGroups(photos)
        val normalRows = groups.map { it.fit() }
        val fixedHeight = sectionHeight + 20f + textHeight + if (groups.isEmpty()) 0f else 10f
        fun rowsHeight(rows: List<PhotoRow>) = rows.sumOf { it.height.toDouble() }.toFloat() +
            8f * (rows.size - 1).coerceAtLeast(0)
        fun fitRows(available: Float): List<PhotoRow>? {
            if (fixedHeight + rowsHeight(normalRows) <= available) return normalRows
            if (groups.isEmpty()) return null
            // Tight pages can use a slightly shorter photo row before moving a full step.
            for (cap in 162 downTo 132 step 6) {
                val rows = groups.map { it.fit(cap.toFloat()) }
                if (fixedHeight + rowsHeight(rows) <= available - 8f) return rows
            }
            return null
        }
        val rows = fitRows(bottom - y) ?: fitRows(bottom - top)?.also { finish() } ?: normalRows
        val firstContent = if (!title.isEmpty) 2f + title.firstHeight else if (!description.isEmpty) {
            2f + description.firstHeight
        } else {
            rows.firstOrNull()?.let { 10f + it.height } ?: 0f
        }
        val stepOpening = 8f + label.height + firstContent
        if (section == null) ensureRoom(stepOpening) else this.section(section, keepAfter = stepOpening)
        y += 8f
        texts.forEachIndexed { index, text ->
            val next = texts.getOrNull(index + 1)
            val keepAfter = when {
                next != null -> 2f + next.firstHeight
                rows.isNotEmpty() -> 10f + rows.first().height
                else -> 0f
            }
            this.text(text, indent = stepInset, keepAfter = keepAfter)
            if (next != null) y += 2f
        }
        if (rows.isNotEmpty()) y += 10f
        rows.forEachIndexed { index, row ->
            photo(row)
            if (index < rows.lastIndex) y += 8f
        }
        y += 12f
    }

    private fun text(block: PdfText, indent: Float = 0f, keepAfter: Float = 0f, marker: Boolean = false) {
        block.lines.forEachIndexed { index, line ->
            checkCancelled()
            val remaining = if (index == block.lines.lastIndex) line.height + keepAfter else line.height
            ensureRoom(if (remaining <= bottom - top) remaining else line.height)
            val position = y
            page.add { canvas ->
                if (marker && index == 0) {
                    canvas.drawRoundRect(left, position + 5f, left + 7f, position + 12f, 2f, 2f, fill(INK))
                }
                line.draw(canvas, left + indent, position)
            }
            y += line.height
        }
    }

    private data class Source(val path: String, val width: Int, val height: Int) {
        val ratio get() = width.toFloat() / height
    }

    private data class PhotoRow(val photos: List<Source>, val height: Float)

    private fun List<Source>.fit(cap: Float = 168f): PhotoRow {
        val fit = (width - stepInset - 8f * (size - 1)) / sumOf { it.ratio.toDouble() }
        return PhotoRow(this, minOf(cap, fit.toFloat()))
    }

    private fun photoGroups(photos: List<StepPhoto>): List<List<Source>> {
        val sources = photos.map {
            checkCancelled()
            if (it.editRevision > 0 && !it.editJson.isNullOrBlank() && it.imagePath == it.originalPath) {
                throw PdfPhotoException()
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(it.imagePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw PdfPhotoException()
            Source(it.imagePath, bounds.outWidth, bounds.outHeight)
        }
        val rows = mutableListOf<List<Source>>()
        var index = 0
        while (index < sources.size) {
            var group = sources.subList(index, (index + 3).coerceAtMost(sources.size))
            while (group.size > 1 && group.fit().height < 132f) group = group.dropLast(1)
            rows.add(group)
            index += group.size
        }
        return rows
    }

    private fun photo(row: PhotoRow) {
        ensureRoom(row.height)
        var x = left + stepInset
        for (photo in row.photos) {
            val drawWidth = row.height * photo.ratio
            val rect = RectF(x, y, x + drawWidth, y + row.height)
            page.add { drawPhoto(it, photo, rect) }
            x += drawWidth + 8
        }
        y += row.height
    }

    private fun drawPhoto(canvas: Canvas, photo: Source, rect: RectF) {
        checkCancelled()
        var sample = 1
        val targetWidth = rect.width() * 3f
        val targetHeight = rect.height() * 3f
        while (photo.width / (sample * 2) >= targetWidth && photo.height / (sample * 2) >= targetHeight) sample *= 2
        val bitmap = BitmapFactory.decodeFile(photo.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw PdfPhotoException()
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(rect, 5f, 5f, Path.Direction.CW) })
        canvas.drawBitmap(bitmap, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }

    fun finish() {
        if (page.isNotEmpty()) pages.add(page)
        page = mutableListOf()
        y = top
    }

    fun draw(document: PdfDocument, draft: Boolean) {
        pages.indices.forEach { index ->
            checkCancelled()
            val current = document.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, index + 1).create())
            try {
                drawPage(current.canvas, index, draft)
            } finally {
                document.finishPage(current)
            }
        }
    }

    internal fun drawPage(canvas: Canvas, index: Int, draft: Boolean) {
        canvas.drawColor(Color.WHITE)
        pages[index].forEach { it(canvas) }
        footer(canvas, index + 1, draft)
    }

    private fun footer(canvas: Canvas, number: Int, draft: Boolean) {
        canvas.drawRect(left, bottom, left + width, bottom + 0.75f, fill(0xFFE8E8E8.toInt()))
        PdfPrintMark.draw(canvas, left, 812.47f)
        val wordmark = footerPaint(bold, 10f, INK, -0.01f)
        val wordmarkX = left + 15.61f
        footerText(canvas, "Show How", wordmarkX, wordmark)
        if (draft) {
            val badge = footerPaint(semibold, 7.5f, META_INK, 0.02f)
            val badgeX = wordmarkX + wordmark.measureText("Show How") + 8f
            val outline = fill(0xFF858585.toInt()).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.75f
            }
            canvas.drawRoundRect(badgeX, 812.125f, badgeX + badge.measureText("Черновик") + 11.5f, 826.625f, 3f, 3f, outline)
            footerText(canvas, "Черновик", badgeX + 5.75f, badge)
        }
        val pagination = footerPaint(regular, 8.5f, META_INK).apply { textAlign = Paint.Align.RIGHT }
        footerText(canvas, "$number / $count", left + width, pagination)
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun footerPaint(face: Typeface, size: Float, color: Int, tracking: Float = 0f) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            textSize = size
            this.color = color
            letterSpacing = tracking
        }

    private fun footerText(canvas: Canvas, value: String, x: Float, paint: TextPaint) {
        val metrics = paint.fontMetrics
        canvas.drawText(value, x, 819.375f - (metrics.ascent + metrics.descent) / 2f, paint)
    }
}
