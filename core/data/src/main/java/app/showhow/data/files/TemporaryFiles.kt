package app.showhow.data.files

import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Only this app's regenerable files. Capture, import and user data live outside these roots. */
@Singleton
class TemporaryFiles internal constructor(cache: File, private val bootCount: () -> Int = { -1 }) {
    @Inject constructor(@ApplicationContext context: Context) : this(context.cacheDir, {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    })

    private val derived = File(cache, "derived")
    // Older exports have no ownership marker and may still have outstanding URI grants.
    private val managedExports = File(cache, "export/managed")
    private val active = mutableSetOf<File>()
    private val lock = Mutex()

    enum class PdfUse(val marker: String) { SHARE(".shared"), SAVE(".saving") }
    data class ClearResult(val freedBytes: Long, val remaining: Long, val failed: Boolean)

    fun newPdf(name: String): File = File(File(managedExports, UUID.randomUUID().toString()), name)

    suspend fun preparePdf(file: File): Unit = access {
        val directory = exportDirectory(file)
        if (!directory.mkdirs()) throw IOException("Cannot create PDF cache directory")
        active.add(directory)
    }

    suspend fun protectPdf(file: File, use: PdfUse): Boolean = access {
        val directory = exportDirectory(file)
        if (!file.isFile) throw IOException("PDF is unavailable")
        val marker = File(directory, use.marker)
        val created = marker.createNewFile()
        if (!created && !marker.isFile) throw IOException("Cannot protect PDF")
        if (created && use == PdfUse.SHARE) {
            try {
                bootCount().takeIf { it >= 0 }?.let { marker.writeText(it.toString()) }
            } catch (error: Exception) {
                marker.delete()
                throw error
            }
        }
        created
    }

    suspend fun releaseProtection(file: File, use: PdfUse): Unit = access {
        val directory = file.parentFile?.takeIf { it.parentFile == managedExports } ?: return@access
        File(directory, use.marker).delete()
    }

    suspend fun releasePdf(file: File): Unit = access {
        val directory = file.parentFile?.takeIf { it.parentFile == managedExports } ?: return@access
        active.remove(directory)
        if (!protected(directory)) {
            file.delete()
            directory.delete()
        }
    }

    suspend fun size(): Long = access { candidates().sumOf(File::length) }

    suspend fun sweepSharedPdfs(): Unit = access {
        // A recipient can reopen a shared URI while its temporary grant is valid.
        // These intent grants do not survive a device reboot.
        val currentBoot = bootCount()
        if (currentBoot < 0) return@access
        inactivePdfDirectories().forEach { directory ->
            val marker = File(directory, PdfUse.SHARE.marker)
            if (!marker.isFile || Files.isSymbolicLink(marker.toPath())) return@forEach
            val sharedBoot = marker.readText().toIntOrNull()
            if (sharedBoot == null) {
                // Older versions left an empty marker. Keep it until a reboot we can verify.
                marker.writeText(currentBoot.toString())
            } else if (sharedBoot in 0 until currentBoot) {
                val pdfs = directory.listFiles { file ->
                    file.extension == "pdf" && file.isFile && !Files.isSymbolicLink(file.toPath())
                } ?: return@forEach
                if (pdfs.all { it.delete() || !it.exists() }) {
                    File(directory, PdfUse.SAVE.marker).delete()
                    marker.delete()
                    directory.delete()
                }
            }
        }
    }

    suspend fun clear(): ClearResult = access {
        val files = candidates()
        var failed = false
        var freedBytes = 0L
        files.forEach {
            val size = it.length()
            if (it.delete()) freedBytes += size else if (it.exists()) failed = true
        }
        idlePdfDirectories().forEach { directory ->
            // A failed PDF deletion must leave its marker available for a later retry.
            if (directory.list()?.all { it == PdfUse.SHARE.marker } == true) {
                File(directory, PdfUse.SHARE.marker).delete()
                directory.delete()
            }
        }
        ClearResult(freedBytes, candidates().sumOf(File::length), failed)
    }

    private fun candidates() = derived.walkTopDown()
        .onEnter { !Files.isSymbolicLink(it.toPath()) }
        .onFail { _, error -> throw error }
        .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }
        .toList() + idlePdfDirectories().flatMap { directory ->
            directory.listFiles()?.filter { it.extension == "pdf" && it.isFile && !Files.isSymbolicLink(it.toPath()) }
                ?: throw IOException("Cannot read PDF cache")
        }

    // An explicit cleanup can remove a shared copy after its preview closes.
    // An in-progress save still needs the file as its source.
    private fun idlePdfDirectories() = inactivePdfDirectories().filterNot {
        File(it, PdfUse.SAVE.marker).exists()
    }

    private fun inactivePdfDirectories() = (if (!managedExports.exists()) emptyList() else {
        managedExports.listFiles()?.toList() ?: throw IOException("Cannot read export cache")
    }).filter { it.isDirectory && !Files.isSymbolicLink(it.toPath()) && it !in active }

    private fun protected(directory: File) = PdfUse.entries.any { File(directory, it.marker).exists() }

    private fun exportDirectory(file: File): File =
        requireNotNull(file.parentFile?.takeIf { it.parentFile == managedExports })

    private suspend fun <T> access(block: () -> T): T = withContext(Dispatchers.IO) { lock.withLock { block() } }
}
