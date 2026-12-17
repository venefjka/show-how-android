package app.showhow.data.repo

import androidx.room.withTransaction
import app.showhow.data.db.ShowHowDatabase
import app.showhow.data.files.PhotoFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Deletes photo files nobody references. Rows go inside the caller's transaction; files go after
 * the commit, so a crash in between leaves only orphan files, which [sweepOrphans] clears at start.
 */
class FileSweeper(private val db: ShowHowDatabase, private val files: PhotoFiles) {

    /** Call inside a transaction; returns the files to delete once it commits. */
    internal suspend fun collectUnreferenced(): List<String> {
        val dao = db.files()
        val assets = dao.unreferencedAssets()
        val rendered = dao.unreferencedRendered()
        if (rendered.isNotEmpty()) dao.deleteRendered(rendered.map { it.id })
        if (assets.isNotEmpty()) dao.deleteAssets(assets.map { it.id })
        return (assets + rendered).map { it.relativePath }
    }

    internal suspend fun deleteFiles(paths: List<String>) = withContext(Dispatchers.IO) {
        paths.forEach { files.file(it).delete() }
    }

    /**
     * At app start: unreferenced rows, files without rows, interrupted temp files. Only files older
     * than [olderThan] are touched, so a photo being imported right now (written, not yet committed)
     * is never taken for an orphan.
     */
    suspend fun sweepOrphans(olderThan: Long = System.currentTimeMillis()) {
        val freed = db.withTransaction { collectUnreferenced() }
        deleteFiles(freed)
        withContext(Dispatchers.IO) {
            val known = db.files().allPaths().map { files.file(it).canonicalPath }.toSet()
            listOf(files.originals, files.rendered).forEach { dir ->
                dir.listFiles()?.forEach { f -> if (f.lastModified() < olderThan && f.canonicalPath !in known) f.delete() }
            }
            files.importTmp.listFiles()?.forEach { if (it.lastModified() < olderThan) it.delete() }
        }
    }
}
