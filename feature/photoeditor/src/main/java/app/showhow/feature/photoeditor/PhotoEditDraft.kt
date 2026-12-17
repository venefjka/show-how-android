package app.showhow.feature.photoeditor

import android.util.AtomicFile
import app.showhow.render.EditModel
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Unconfirmed edits belong to the navigation entry, even when Android recreates its process. */
internal class PhotoEditDraft(directory: () -> File, id: String) {
    private val file by lazy { AtomicFile(File(directory(), "$id.edit")) }

    suspend fun read(revision: Int): EditModel? = withContext(Dispatchers.IO) {
        try {
            file.openRead().bufferedReader().use { reader ->
                if (reader.readLine()?.toIntOrNull() != revision) null else EditModel.fromJson(reader.readText())
            }
        } catch (_: FileNotFoundException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IOException) {
            null
        }
    }

    suspend fun write(revision: Int, model: EditModel) = withContext(Dispatchers.IO) {
        val out = file.startWrite()
        try {
            out.write("$revision\n${model.toJson()}".toByteArray())
            file.finishWrite(out)
        } catch (failure: Exception) {
            file.failWrite(out)
            throw failure
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) { file.delete() }
}
