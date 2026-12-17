package app.showhow.data.repo

import kotlinx.serialization.Serializable

/** Last completed content of a guide. References files, never copies them. */
@Serializable
internal data class SnapshotContent(
    val title: String,
    val description: String,
    val blocks: List<SnapshotBlock>,
)

@Serializable
internal data class SnapshotBlock(
    val id: String,
    val sortKey: Long,
    val kind: String,
    val title: String,
    val description: String,
    val photos: List<SnapshotPhoto> = emptyList(),
)

@Serializable
internal data class SnapshotPhoto(
    val id: String,
    val sortKey: Long,
    val assetId: String,
    val editJson: String?,
    val editRevision: Int,
    val renderedId: String?,
)
