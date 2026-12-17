package app.showhow.feature.reader

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore.Images.Media
import android.provider.MediaStore.MediaColumns
import android.provider.DocumentsContract
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal suspend fun saveReaderPhoto(context: Context, path: String, document: Uri? = null): Boolean =
    withContext(Dispatchers.IO + NonCancellable) {
        val source = File(path)
        val resolver = context.contentResolver
        var pending: Uri? = document
        try {
            source.inputStream().use { input ->
                val destination = document ?: run {
                    check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    val values = ContentValues().apply {
                        put(MediaColumns.DISPLAY_NAME, readerPhotoName(path))
                        put(MediaColumns.MIME_TYPE, readerPhotoMimeType(path))
                        put(MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Show How")
                        put(MediaColumns.IS_PENDING, 1)
                    }
                    (resolver.insert(Media.EXTERNAL_CONTENT_URI, values) ?: throw IOException()).also { pending = it }
                }
                resolver.openOutputStream(destination, "w")?.use { input.copyTo(it) } ?: throw IOException()
                if (document == null) {
                    val values = ContentValues().apply { put(MediaColumns.IS_PENDING, 0) }
                    if (resolver.update(destination, values, null, null) != 1) throw IOException()
                }
                pending = null
            }
            true
        } catch (_: IOException) {
            false
        } catch (_: RuntimeException) {
            false
        } finally {
            pending?.let {
                runCatching {
                    if (document == null) resolver.delete(it, null, null)
                    else DocumentsContract.deleteDocument(resolver, it)
                }
            }
        }
    }

internal fun readerPhotoMimeType(path: String) = if (path.endsWith(".png")) "image/png" else "image/jpeg"

internal fun readerPhotoName(path: String) =
    "ShowHow-${System.currentTimeMillis()}.${if (path.endsWith(".png")) "png" else "jpg"}"
