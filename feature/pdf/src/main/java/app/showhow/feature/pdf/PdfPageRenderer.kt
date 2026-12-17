package app.showhow.feature.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val pdfPreviewDispatcher = Dispatchers.IO.limitedParallelism(1)

internal suspend fun renderPage(file: File, index: Int, width: Int): Bitmap = withContext(pdfPreviewDispatcher) {
    val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = try {
        PdfRenderer(descriptor)
    } catch (failure: Exception) {
        descriptor.close()
        throw failure
    }
    renderer.use { document ->
        document.openPage(index).use { page ->
            val height = (page.height.toLong() * width / page.width).toInt().coerceAtLeast(1)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.WHITE)
                page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }
}
