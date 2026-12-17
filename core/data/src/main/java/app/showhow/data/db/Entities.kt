package app.showhow.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.ForeignKey.Companion.CASCADE
import androidx.room.ForeignKey.Companion.RESTRICT
import androidx.room.ForeignKey.Companion.SET_NULL
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folder")
data class FolderEntity(@PrimaryKey val id: String, val name: String, val createdAt: Long)

@Entity(
    tableName = "guide",
    foreignKeys = [ForeignKey(FolderEntity::class, ["id"], ["folderId"], onDelete = SET_NULL)], // deleting a folder unfiles
    indices = [Index("folderId")],
)
data class GuideEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val status: String, // GuideStatus.name
    val folderId: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "block",
    foreignKeys = [ForeignKey(GuideEntity::class, ["id"], ["guideId"], onDelete = CASCADE)],
    indices = [Index(value = ["guideId", "sortKey"])],
)
data class BlockEntity(
    @PrimaryKey val id: String,
    val guideId: String,
    val sortKey: Long,
    val kind: String, // STEP | SECTION
    val title: String,
    val description: String,
)

/** Immutable original, already downscaled and upright. Shared by reference. */
@Entity(tableName = "photo_asset", indices = [Index(value = ["contentHash"], unique = true)])
data class PhotoAssetEntity(
    @PrimaryKey val id: String,
    val relativePath: String,
    val width: Int,
    val height: Int,
    val contentHash: String,
    val createdAt: Long,
)

/** A photo with its edits baked in, made on Apply. Immutable; a new edit makes a new one. */
@Entity(tableName = "rendered_image")
data class RenderedImageEntity(@PrimaryKey val id: String, val relativePath: String, val width: Int, val height: Int)

@Entity(
    tableName = "step_photo",
    foreignKeys = [
        ForeignKey(BlockEntity::class, ["id"], ["stepId"], onDelete = CASCADE),
        ForeignKey(PhotoAssetEntity::class, ["id"], ["assetId"], onDelete = RESTRICT),
        ForeignKey(RenderedImageEntity::class, ["id"], ["renderedId"], onDelete = RESTRICT),
    ],
    indices = [Index(value = ["stepId", "sortKey"]), Index("assetId"), Index("renderedId")],
)
data class StepPhotoEntity(
    @PrimaryKey val id: String,
    val stepId: String,
    val sortKey: Long,
    val assetId: String,
    val editJson: String?,
    val editRevision: Int,
    val renderedId: String?,
)

/** The last completed content of a guide, for «Отменить правки». */
@Entity(
    tableName = "snapshot",
    foreignKeys = [ForeignKey(GuideEntity::class, ["id"], ["guideId"], onDelete = CASCADE)],
)
data class SnapshotEntity(@PrimaryKey val guideId: String, val json: String, val createdAt: Long)

/**
 * Files a snapshot still needs. Together with `step_photo` these rows are the reference count:
 * a file is deleted only when nothing references it, and RESTRICT keeps a row from
 * disappearing under a reference.
 */
@Entity(
    tableName = "snapshot_asset",
    primaryKeys = ["guideId", "assetId"],
    foreignKeys = [
        ForeignKey(SnapshotEntity::class, ["guideId"], ["guideId"], onDelete = CASCADE),
        ForeignKey(PhotoAssetEntity::class, ["id"], ["assetId"], onDelete = RESTRICT),
    ],
    indices = [Index("assetId")],
)
data class SnapshotAssetEntity(val guideId: String, val assetId: String)

@Entity(
    tableName = "snapshot_rendered",
    primaryKeys = ["guideId", "renderedId"],
    foreignKeys = [
        ForeignKey(SnapshotEntity::class, ["guideId"], ["guideId"], onDelete = CASCADE),
        ForeignKey(RenderedImageEntity::class, ["id"], ["renderedId"], onDelete = RESTRICT),
    ],
    indices = [Index("renderedId")],
)
data class SnapshotRenderedEntity(val guideId: String, val renderedId: String)

/* ---- query rows ---- */

data class PhotoRow(
    val id: String,
    val stepId: String,
    val sortKey: Long,
    val assetId: String,
    val originalPath: String,
    val renderedPath: String?,
    val width: Int,
    val height: Int,
    val renderedWidth: Int?,
    val renderedHeight: Int?,
    val editJson: String?,
    val editRevision: Int,
)

data class LibraryRow(
    val id: String,
    val title: String,
    val status: String,
    val folderId: String?,
    val folderName: String?,
    val updatedAt: Long,
    val coverPath: String?,
    val stepCount: Int,
    val hasRestorePoint: Boolean,
)

data class FolderRow(val id: String, val name: String, val guideCount: Int)

data class FileRow(val id: String, val relativePath: String)
