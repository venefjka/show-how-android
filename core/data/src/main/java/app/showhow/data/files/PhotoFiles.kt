package app.showhow.data.files

import java.io.File

/**
 * Where user photos live. Paths in the database are relative to [root] so the
 * library survives a moved data directory.
 */
class PhotoFiles(val root: File, private val cacheDir: File) {
    val originals = File(root, ORIGINALS)
    val rendered = File(root, RENDERED)
    val importTmp = File(cacheDir, "import")

    fun file(relativePath: String) = File(root, relativePath)

    companion object {
        const val ORIGINALS = "originals"
        const val RENDERED = "rendered"
    }
}
