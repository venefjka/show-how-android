package app.showhow.model

/** Ids are UUID strings; displayed step numbers are computed, never stored. */

enum class GuideStatus { DRAFT, READY }

data class Folder(val id: String, val name: String, val guideCount: Int = 0)

data class Guide(
    val id: String,
    val title: String,
    val description: String,
    val status: GuideStatus,
    val folderId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val hasRestorePoint: Boolean,
    val blocks: List<Block>,
)

/** One flat ordered list: a section groups the steps that follow it until the next section. */
sealed interface Block {
    val id: String

    data class Step(
        override val id: String,
        val title: String,
        val description: String,
        val photos: List<StepPhoto>,
    ) : Block

    data class Section(override val id: String, val title: String) : Block
}

/**
 * A photo of a step. [imagePath] is what every surface shows: the rendered image when the photo
 * is edited, otherwise the original. [originalPath] is only for the photo editor.
 */
data class StepPhoto(
    val id: String,
    val assetId: String,
    val originalPath: String,
    val imagePath: String,
    val width: Int,
    val height: Int,
    val editJson: String?,
    val editRevision: Int,
)

data class PhotoAsset(val id: String, val relativePath: String, val width: Int, val height: Int)

/** A library card. */
data class GuideSummary(
    val id: String,
    val title: String,
    val status: GuideStatus,
    val folderId: String?,
    val folderName: String?,
    val updatedAt: Long,
    val coverPath: String?,
    val stepCount: Int,
    /** A draft of a guide that was completed before: «Отменить правки» can bring that version back. */
    val hasRestorePoint: Boolean = false,
)

enum class LibrarySort { RECENT, TITLE }

enum class ThemePreference { SYSTEM, LIGHT, DARK }
