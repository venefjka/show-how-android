package app.showhow.data.files

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A photo file written to `originals/`, not yet referenced by the database. */
data class PreparedPhoto(val id: String, val relativePath: String, val width: Int, val height: Int, val contentHash: String)

class UnreadableImageException(message: String) : IOException(message)

/**
 * Turns a camera or gallery image into a stored original: upright, long side
 * ≤ [MAX_LONG_SIDE], JPEG q[QUALITY], no metadata. Runs off the main thread. A failure leaves no
 * file behind; the existing library is untouched.
 */
class PhotoImporter(private val files: PhotoFiles) {

    /** [knownHash] lets the caller skip work for a photo that is already stored (dedupe by source bytes). */
    suspend fun prepare(open: () -> InputStream, isKnown: suspend (hash: String) -> Boolean): Result = withContext(Dispatchers.IO) {
        files.importTmp.mkdirs()
        val tmp = File(files.importTmp, "src-${UUID.randomUUID()}")
        try {
            val hash = copyHashing(open, tmp)
            if (isKnown(hash)) return@withContext Result.Known(hash)
            Result.New(store(tmp, hash))
        } finally {
            tmp.delete()
        }
    }

    sealed interface Result {
        data class Known(val contentHash: String) : Result
        data class New(val photo: PreparedPhoto) : Result
    }

    /** Bundled screenshots are already upright and sized for the app. Keep their encoded bytes. */
    internal fun copyBundledScreenshot(open: () -> InputStream): PreparedPhoto {
        files.originals.mkdirs()
        val id = UUID.randomUUID().toString()
        val part = File(files.originals, "$id.part")
        try {
            val hash = copyHashing(open, part, durable = true)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(part.path, bounds)
            val extension = when (bounds.outMimeType) {
                "image/jpeg" -> "jpg"
                "image/png" -> "png"
                else -> throw UnreadableImageException("Unsupported bundled screenshot")
            }
            if (bounds.outWidth !in 1..MAX_LONG_SIDE || bounds.outHeight !in 1..MAX_LONG_SIDE) {
                throw UnreadableImageException("Invalid bundled screenshot dimensions")
            }
            val relative = "${PhotoFiles.ORIGINALS}/$id.$extension"
            if (!part.renameTo(files.file(relative))) throw IOException("Could not store the bundled screenshot")
            return PreparedPhoto(id, relative, bounds.outWidth, bounds.outHeight, hash)
        } finally {
            part.delete()
        }
    }

    /** Removes a prepared file whose database write failed. */
    fun discard(photo: PreparedPhoto) {
        files.file(photo.relativePath).delete()
    }

    private fun copyHashing(open: () -> InputStream, target: File, durable: Boolean = false): String {
        val digest = MessageDigest.getInstance("SHA-256")
        open().use { input ->
            FileOutputStream(target).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    digest.update(buf, 0, n)
                    out.write(buf, 0, n)
                }
                if (durable) out.fd.sync()
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun store(source: File, hash: String): PreparedPhoto {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        source.inputStream().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw UnreadableImageException("Not a supported image")
        val orientation = ExifInterface(source.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_LONG_SIDE) sample *= 2
        // A 50 MP photo on a low-end phone may not fit in memory at the first sample size: halve and retry.
        while (true) {
            try {
                return encode(source, sample, orientation, hash)
            } catch (oom: OutOfMemoryError) {
                if (sample >= 16) throw IOException("Not enough memory to import this photo", oom)
                sample *= 2
            }
        }
    }

    /**
     * Decode once, then orient, downscale and flatten onto white in a single draw, so at most two
     * bitmaps are alive. Bitmap.compress writes no metadata (GPS etc. are dropped).
     */
    private fun encode(source: File, sample: Int, orientation: Int, hash: String): PreparedPhoto {
        val decoded = source.inputStream().use { input ->
            BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
            ?: throw UnreadableImageException("Decoding failed")
        var out: Bitmap? = null
        try {
            val k = min(1f, MAX_LONG_SIDE.toFloat() / max(decoded.width, decoded.height))
            val m = orientationMatrix(orientation).apply { postScale(k, k) }
            val box = RectF(0f, 0f, decoded.width.toFloat(), decoded.height.toFloat()).also(m::mapRect)
            m.postTranslate(-box.left, -box.top)
            out = Bitmap.createBitmap(box.width().roundToInt(), box.height().roundToInt(), Bitmap.Config.ARGB_8888)
            Canvas(out).apply {
                drawColor(Color.WHITE) // transparent PNG areas become white, not black, in the JPEG
                drawBitmap(decoded, m, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            decoded.recycle()

            val id = UUID.randomUUID().toString()
            val relative = "${PhotoFiles.ORIGINALS}/$id.jpg"
            files.originals.mkdirs()
            val part = File(files.originals, "$id.jpg.part")
            try {
                FileOutputStream(part).use { stream ->
                    if (!out.compress(Bitmap.CompressFormat.JPEG, QUALITY, stream)) throw IOException("JPEG encoding failed")
                    stream.fd.sync() // durable before the database points at it
                }
                if (!part.renameTo(files.file(relative))) throw IOException("Could not move the photo into place")
            } catch (e: Throwable) {
                part.delete()
                throw e
            }
            return PreparedPhoto(id, relative, out.width, out.height, hash)
        } finally {
            decoded.recycle()
            out?.recycle()
        }
    }

    private fun orientationMatrix(orientation: Int) = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
        }
    }

    companion object {
        /** Starting values; confirm by measurement before Phase 5 ends. */
        const val MAX_LONG_SIDE = 3072
        const val QUALITY = 85
    }
}
