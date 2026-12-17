package app.showhow.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/** Print logo paths in points, copied from the approved artwork. */
internal object PdfPrintMark {
    private val faces = listOf(
        Face(
            polygon(0.805054f, 8.73646f, 6.28269f, 5.71094f, 11.8051f, 8.8013f, 6.32742f, 11.8052f),
            shader = LinearGradient(6.28269f, 7.93687f, 5.08261f, 11.313f,
                intArrayOf(0xFFB6483F.toInt(), 0xFFC44D44.toInt(), 0xFFDB564C.toInt(), 0xFFE3594F.toInt()),
                floatArrayOf(0f, 0.32f, 0.72f, 1f), Shader.TileMode.CLAMP),
        ),
        Face(
            polygon(6.32739f, 9.77339f, 9.99406f, 7.78516f, 11.805f, 8.80088f),
            shader = LinearGradient(6.86397f, 9.6221f, 10.8479f, 7.92768f,
                intArrayOf(0xFFA03F37.toInt(), 0xFFBC4A41.toInt(), 0xFFDA564B.toInt()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP),
        ),
        Face(
            polygon(0.805054f, 6.70524f, 6.28269f, 3.67969f, 11.8051f, 6.77007f, 6.32742f, 9.774f),
            shader = LinearGradient(6.28269f, 5.90562f, 5.08261f, 9.28176f,
                intArrayOf(0xFFB6483F.toInt(), 0xFFC44D44.toInt(), 0xFFDB564C.toInt(), 0xFFE3594F.toInt()),
                floatArrayOf(0f, 0.32f, 0.72f, 1f), Shader.TileMode.CLAMP),
        ),
        Face(
            polygon(6.32739f, 7.74211f, 9.99406f, 5.75391f, 11.805f, 6.76963f),
            shader = LinearGradient(6.86397f, 7.59085f, 10.8479f, 5.89643f,
                intArrayOf(0xFFA03F37.toInt(), 0xFFBC4A41.toInt(), 0xFFDA564B.toInt()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP),
        ),
        Face(
            polygon(0.805054f, 4.67305f, 4.40465f, 2.68484f, 6.23798f, 0.804688f, 11.8051f, 3.89505f, 9.99409f, 5.75361f, 6.32742f, 7.74182f),
            color = 0xFFE1594E.toInt(),
        ),
        Face(
            polygon(4.40466f, 2.68484f, 6.238f, 0.804688f, 11.8051f, 3.89505f, 9.9941f, 5.75361f),
            shader = LinearGradient(4.42703f, 2.70644f, 7.22561f, 1.22461f,
                intArrayOf(0xFFDC574C.toInt(), 0xFFE55A4F.toInt(), 0xFFE75B50.toInt()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP),
        ),
        Face(
            polygon(0.805054f, 4.67375f, 4.40464f, 2.68555f, 9.99409f, 5.75431f, 6.32742f, 7.74252f),
            shader = LinearGradient(7.02049f, 4.11188f, 4.96754f, 6.98796f,
                intArrayOf(0xFFD7554A.toInt(), 0xFFE0584E.toInt(), 0xFFE75B50.toInt()),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP),
        ),
    )

    private val arrow = Path().apply {
        moveTo(6.14856f, 1.79921f)
        lineTo(6.75222f, 2.1666f)
        moveTo(6.70748f, 1.73438f)
        lineTo(6.75222f, 2.1666f)
        lineTo(6.30505f, 2.23142f)
    }

    fun draw(canvas: Canvas, x: Float, y: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.save()
        canvas.translate(x, y)
        for (face in faces) {
            paint.color = face.color
            paint.shader = face.shader
            canvas.drawPath(face.path, paint)
        }
        paint.shader = null
        paint.color = Color.WHITE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.39f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(arrow, paint)
        canvas.restore()
    }

    private class Face(val path: Path, val color: Int = Color.BLACK, val shader: Shader? = null)

    private fun polygon(vararg coordinates: Float) = Path().apply {
        moveTo(coordinates[0], coordinates[1])
        for (index in 2 until coordinates.size step 2) lineTo(coordinates[index], coordinates[index + 1])
        close()
    }
}
