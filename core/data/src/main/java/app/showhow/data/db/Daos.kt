package app.showhow.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface GuideDao {
    // Match Kotlin's isBlank() so the library counts the same steps the reader displays.
    @Query(
        """
        SELECT g.id, g.title, g.status, g.folderId, f.name AS folderName, g.updatedAt,
          (SELECT COALESCE(r.relativePath, a.relativePath) FROM block b
             JOIN step_photo p ON p.stepId = b.id
             JOIN photo_asset a ON a.id = p.assetId
             LEFT JOIN rendered_image r ON r.id = p.renderedId
           WHERE b.guideId = g.id ORDER BY b.sortKey, p.sortKey LIMIT 1) AS coverPath,
          (SELECT COUNT(*) FROM block b
           CROSS JOIN (SELECT char(9,10,11,12,13,28,29,30,31,32,160,5760,
                                   8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,
                                   8232,8233,8239,8287,12288) AS whitespace) w
           WHERE b.guideId = g.id AND b.kind = 'STEP'
             AND (trim(b.title, w.whitespace) != '' OR trim(b.description, w.whitespace) != ''
                  OR EXISTS(SELECT 1 FROM step_photo p WHERE p.stepId = b.id))) AS stepCount,
          EXISTS(SELECT 1 FROM snapshot s WHERE s.guideId = g.id) AS hasRestorePoint
        FROM guide g LEFT JOIN folder f ON f.id = g.folderId
        """,
    )
    fun observeLibrary(): Flow<List<LibraryRow>>

    @Query("SELECT title FROM guide") suspend fun allTitles(): List<String>
    @Query("SELECT id FROM guide") suspend fun allIds(): List<String>
    @Query("SELECT * FROM guide WHERE id = :id") fun observe(id: String): Flow<GuideEntity?>
    @Query("SELECT * FROM guide WHERE id = :id") suspend fun get(id: String): GuideEntity?
    @Insert suspend fun insert(guide: GuideEntity)
    @Query("UPDATE guide SET title = :title, description = :description WHERE id = :id")
    suspend fun updateMeta(id: String, title: String, description: String)
    @Query("UPDATE guide SET folderId = :folderId WHERE id = :id") suspend fun setFolder(id: String, folderId: String?)
    @Query("UPDATE guide SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: String, status: String, now: Long)
    @Query("DELETE FROM guide WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface BlockDao {
    @Query("SELECT * FROM block WHERE guideId = :guideId ORDER BY sortKey")
    fun observe(guideId: String): Flow<List<BlockEntity>>
    @Query("SELECT * FROM block WHERE guideId = :guideId ORDER BY sortKey") suspend fun list(guideId: String): List<BlockEntity>
    @Query("SELECT * FROM block WHERE id = :id") suspend fun get(id: String): BlockEntity?
    @Insert suspend fun insert(block: BlockEntity)
    @Insert suspend fun insertAll(blocks: List<BlockEntity>)
    @Query("UPDATE block SET title = :title, description = :description WHERE id = :id")
    suspend fun updateText(id: String, title: String, description: String)
    @Query("UPDATE block SET sortKey = :sortKey WHERE id = :id") suspend fun setSortKey(id: String, sortKey: Long)
    @Query("DELETE FROM block WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM block WHERE guideId = :guideId") suspend fun deleteAll(guideId: String)
}

private const val GUIDE_PHOTOS = """
    SELECT p.id, p.stepId, p.sortKey, p.assetId, a.relativePath AS originalPath, r.relativePath AS renderedPath,
           a.width, a.height, r.width AS renderedWidth, r.height AS renderedHeight, p.editJson, p.editRevision
    FROM step_photo p JOIN block b ON b.id = p.stepId
      JOIN photo_asset a ON a.id = p.assetId
      LEFT JOIN rendered_image r ON r.id = p.renderedId
    WHERE b.guideId = :guideId ORDER BY p.sortKey
"""

@Dao
interface PhotoDao {
    @Query(GUIDE_PHOTOS)
    fun observeForGuide(guideId: String): Flow<List<PhotoRow>>

    @Query(GUIDE_PHOTOS)
    suspend fun getForGuide(guideId: String): List<PhotoRow>

    @Query("SELECT p.* FROM step_photo p JOIN block b ON b.id = p.stepId WHERE b.guideId = :guideId ORDER BY p.sortKey")
    suspend fun listForGuide(guideId: String): List<StepPhotoEntity>
    @Query("SELECT * FROM step_photo WHERE stepId = :stepId ORDER BY sortKey") suspend fun listForStep(stepId: String): List<StepPhotoEntity>
    @Query("SELECT * FROM step_photo WHERE id = :id") suspend fun get(id: String): StepPhotoEntity?
    @Query("SELECT * FROM step_photo WHERE editJson IS NOT NULL") suspend fun editedPhotos(): List<StepPhotoEntity>
    @Insert suspend fun insert(photo: StepPhotoEntity)
    @Insert suspend fun insertAll(photos: List<StepPhotoEntity>)
    @Query("UPDATE step_photo SET sortKey = :sortKey WHERE id = :id") suspend fun setSortKey(id: String, sortKey: Long)
    @Query("UPDATE step_photo SET editJson = :editJson, renderedId = :renderedId, editRevision = editRevision + 1 WHERE id = :id")
    suspend fun setEdit(id: String, editJson: String?, renderedId: String?)
    @Query("UPDATE step_photo SET renderedId = :renderedId WHERE id = :id")
    suspend fun setRendered(id: String, renderedId: String)
    @Query("DELETE FROM step_photo WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface FileDao {
    @Query("SELECT * FROM photo_asset WHERE contentHash = :hash") suspend fun assetByHash(hash: String): PhotoAssetEntity?
    @Query("SELECT * FROM photo_asset WHERE id = :id") suspend fun asset(id: String): PhotoAssetEntity?
    @Insert suspend fun insertAsset(asset: PhotoAssetEntity)
    @Insert suspend fun insertRendered(image: RenderedImageEntity)

    @Query(
        """SELECT id, relativePath FROM photo_asset WHERE id NOT IN (SELECT assetId FROM step_photo)
           AND id NOT IN (SELECT assetId FROM snapshot_asset)""",
    )
    suspend fun unreferencedAssets(): List<FileRow>
    @Query(
        """SELECT id, relativePath FROM rendered_image WHERE id NOT IN (SELECT renderedId FROM step_photo WHERE renderedId IS NOT NULL)
           AND id NOT IN (SELECT renderedId FROM snapshot_rendered)""",
    )
    suspend fun unreferencedRendered(): List<FileRow>
    @Query("DELETE FROM photo_asset WHERE id IN (:ids)") suspend fun deleteAssets(ids: List<String>)
    @Query("DELETE FROM rendered_image WHERE id IN (:ids)") suspend fun deleteRendered(ids: List<String>)
    @Query("SELECT relativePath FROM photo_asset UNION ALL SELECT relativePath FROM rendered_image")
    suspend fun allPaths(): List<String>
}

@Dao
interface SnapshotDao {
    @Query("SELECT * FROM snapshot WHERE guideId = :guideId") suspend fun get(guideId: String): SnapshotEntity?
    @Query("SELECT EXISTS(SELECT 1 FROM snapshot WHERE guideId = :guideId)") fun observeExists(guideId: String): Flow<Boolean>
    @Upsert suspend fun upsert(snapshot: SnapshotEntity)
    @Query("DELETE FROM snapshot_asset WHERE guideId = :guideId") suspend fun clearAssetRefs(guideId: String)
    @Query("DELETE FROM snapshot_rendered WHERE guideId = :guideId") suspend fun clearRenderedRefs(guideId: String)
    @Insert suspend fun insertAssetRefs(refs: List<SnapshotAssetEntity>)
    @Insert suspend fun insertRenderedRefs(refs: List<SnapshotRenderedEntity>)
}

@Dao
interface FolderDao {
    @Query(
        """SELECT f.id, f.name, (SELECT COUNT(*) FROM guide g WHERE g.folderId = f.id) AS guideCount
           FROM folder f ORDER BY f.name COLLATE NOCASE""",
    )
    fun observe(): Flow<List<FolderRow>>
    @Query("SELECT * FROM folder") suspend fun all(): List<FolderEntity>
    @Query("SELECT name FROM folder WHERE id != :exceptId") suspend fun namesExcept(exceptId: String): List<String>
    @Insert suspend fun insert(folder: FolderEntity)
    @Query("UPDATE folder SET name = :name WHERE id = :id") suspend fun rename(id: String, name: String)
    @Query("DELETE FROM folder WHERE id = :id") suspend fun delete(id: String)
}
