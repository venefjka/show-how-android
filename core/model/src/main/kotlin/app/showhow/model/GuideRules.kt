package app.showhow.model

/** Pure content rules; the repository applies them inside transactions. */
object GuideRules {
    /** A valid step needs a photo or non-blank text. */
    fun isStepEmpty(title: String, description: String, photoCount: Int): Boolean =
        photoCount == 0 && title.isBlank() && description.isBlank()

    fun isStepEmpty(step: Block.Step) = isStepEmpty(step.title, step.description, step.photos.size)

    /** A section heading is enough to keep a draft, even without steps. */
    fun isGuideEmpty(title: String, description: String, blocks: List<Block>): Boolean =
        title.isBlank() && description.isBlank() && blocks.all { it is Block.Step && isStepEmpty(it) }

    /** Sections with no step before the next section (or the end) are removed at «Готово». */
    fun emptySectionIds(blocks: List<Block>): List<String> = blocks.indices
        .filter { i -> blocks[i] is Block.Section && (i + 1 == blocks.size || blocks[i + 1] is Block.Section) }
        .map { blocks[it].id }

    /** Displayed numbers run through the whole guide, sections included in between. */
    fun stepNumbers(blocks: List<Block>): Map<String, Int> {
        var n = 0
        return blocks.filterIsInstance<Block.Step>().associate { it.id to ++n }
    }

    /** Photos per step at launch; series import into the constructor has no limit. */
    const val MAX_PHOTOS_PER_STEP = 4

    /** «Название — копия», then «— копия 2», «— копия 3» while taken (prototype js/m.js). */
    fun copyTitle(source: String, untitledLabel: String, taken: Set<String>): String {
        // An untitled guide's copy stays untitled (decided 2026-12-09): it gets its name when finished.
        if (source.isBlank()) return ""
        val base = "$source — копия"
        if (base !in taken) return base
        var n = 2
        while ("$base $n" in taken) n++
        return "$base $n"
    }

    /** Folder names: non-blank and unique ignoring case and surrounding spaces. */
    fun folderNameProblem(name: String, existing: Collection<String>): FolderNameProblem? = when {
        name.isBlank() -> FolderNameProblem.BLANK
        existing.any { it.trim().equals(name.trim(), ignoreCase = true) } -> FolderNameProblem.DUPLICATE
        else -> null
    }
}

enum class FolderNameProblem { BLANK, DUPLICATE }

/**
 * Sort keys with gaps, so reordering touches one row. [between] returns null when the gap is used
 * up; the caller then renumbers the list ([spread]).
 */
object SortKeys {
    const val GAP = 1L shl 20

    fun after(last: Long?): Long = (last ?: 0L) + GAP

    fun between(before: Long?, after: Long?): Long? {
        val lo = before ?: ((after ?: GAP) - 2 * GAP)
        val hi = after ?: (lo + 2 * GAP)
        return if (hi - lo >= 2) lo + (hi - lo) / 2 else null
    }

    fun spread(count: Int): List<Long> = List(count) { (it + 1) * GAP }
}
