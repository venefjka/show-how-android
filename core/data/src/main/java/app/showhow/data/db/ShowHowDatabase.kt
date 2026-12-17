package app.showhow.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    version = 1,
    exportSchema = true,
    entities = [
        FolderEntity::class, GuideEntity::class, BlockEntity::class, PhotoAssetEntity::class,
        RenderedImageEntity::class, StepPhotoEntity::class, SnapshotEntity::class,
        SnapshotAssetEntity::class, SnapshotRenderedEntity::class,
    ],
)
abstract class ShowHowDatabase : RoomDatabase() {
    abstract fun guides(): GuideDao
    abstract fun blocks(): BlockDao
    abstract fun photos(): PhotoDao
    abstract fun files(): FileDao
    abstract fun snapshots(): SnapshotDao
    abstract fun folders(): FolderDao

    companion object {
        const val NAME = "showhow.db"
    }
}
