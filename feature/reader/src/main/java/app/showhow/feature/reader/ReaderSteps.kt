package app.showhow.feature.reader

import app.showhow.model.Block
import app.showhow.model.GuideRules

internal data class ReadStep(val step: Block.Step, val section: String?) {
    val isPhotoOnly: Boolean
        get() = step.photos.isNotEmpty() && step.title.isBlank() && step.description.isBlank()
}

internal fun readableBlocks(blocks: List<Block>): List<Block> =
    blocks.filterNot { it is Block.Step && GuideRules.isStepEmpty(it) }

internal fun readingSteps(blocks: List<Block>): List<ReadStep> = buildList {
    var section: String? = null
    for (block in blocks) {
        when (block) {
            is Block.Section -> section = block.title
            is Block.Step -> if (!GuideRules.isStepEmpty(block)) add(ReadStep(block, section))
        }
    }
}

internal fun resumeStepIndex(steps: List<ReadStep>, lastStepId: String?): Int =
    steps.indexOfFirst { it.step.id == lastStepId }.coerceAtLeast(0)
