package app.showhow.data.repo

import androidx.room.withTransaction
import app.showhow.data.db.FolderEntity
import app.showhow.data.db.ShowHowDatabase
import app.showhow.model.Folder
import app.showhow.model.FolderNameProblem
import app.showhow.model.GuideRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface FolderResult {
    data class Ok(val id: String) : FolderResult
    data class Invalid(val problem: FolderNameProblem) : FolderResult
}

/** Flat folders, no nesting. Deleting a folder unfiles its guides. */
class FolderRepository(
    private val db: ShowHowDatabase,
    private val clock: Clock = Clock.System,
    private val ids: IdGenerator = IdGenerator.Uuid,
) {
    fun observeFolders(): Flow<List<Folder>> = db.folders().observe().map { rows -> rows.map { Folder(it.id, it.name, it.guideCount) } }

    suspend fun create(name: String): FolderResult = db.withTransaction {
        GuideRules.folderNameProblem(name, db.folders().namesExcept(""))?.let { return@withTransaction FolderResult.Invalid(it) }
        val id = ids.next()
        db.folders().insert(FolderEntity(id, name.trim(), clock.now()))
        FolderResult.Ok(id)
    }

    suspend fun rename(id: String, name: String): FolderResult = db.withTransaction {
        GuideRules.folderNameProblem(name, db.folders().namesExcept(id))?.let { return@withTransaction FolderResult.Invalid(it) }
        db.folders().rename(id, name.trim())
        FolderResult.Ok(id)
    }

    /** Guides inside are kept and moved to «Без папки» (foreign key ON DELETE SET NULL). */
    suspend fun delete(id: String) = db.folders().delete(id)
}
