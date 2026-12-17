package app.showhow.feature.constructor

internal data class RowDrop(val targetId: String?, val before: Boolean, val center: Float) {
    fun isCommitted(sourceIndex: Int, targetIndex: Int): Boolean =
        targetId != null && sourceIndex >= 0 && targetIndex >= 0 &&
            sourceIndex == targetIndex + (if (before) -1 else 1)

    fun scrollOffset(rowHeight: Float): Float = rowHeight / 2f - center
}

internal fun landingCenter(targetTop: Int, targetHeight: Int, rowHeight: Float, after: Boolean): Float =
    targetTop + if (after) targetHeight - rowHeight / 2f else rowHeight / 2f
