package app.showhow.data.repo

import androidx.room.withTransaction
import app.showhow.data.db.BlockEntity
import app.showhow.data.db.FolderEntity
import app.showhow.data.db.GuideEntity
import app.showhow.data.db.PhotoAssetEntity
import app.showhow.data.db.PhotoRow
import app.showhow.data.db.RenderedImageEntity
import app.showhow.data.db.ShowHowDatabase
import app.showhow.data.db.SnapshotAssetEntity
import app.showhow.data.db.SnapshotEntity
import app.showhow.data.db.SnapshotRenderedEntity
import app.showhow.data.db.StepPhotoEntity
import app.showhow.data.files.PhotoFiles
import app.showhow.data.files.PhotoImporter
import app.showhow.data.files.PreparedPhoto
import app.showhow.model.Block
import app.showhow.model.Guide
import app.showhow.model.GuideRules
import app.showhow.model.GuideStatus
import app.showhow.model.GuideSummary
import app.showhow.model.SortKeys
import app.showhow.model.StepPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.IOException
import java.io.File

/** Where a new block goes. */
sealed interface InsertAt {
    data object End : InsertAt
    data class After(val blockId: String) : InsertAt
    data class Before(val blockId: String) : InsertAt
}

enum class CompleteResult { DONE, MISSING_TITLE, NO_STEPS }
data class PhotoStepImport(val ids: List<String>, val failed: Int)
data class PhotoStepSource(val stepId: String? = null, val open: () -> InputStream)
data class StarterGuideSection(val title: String, val steps: List<StarterGuideStep>)
data class StarterGuideStep(val title: String, val description: String, val photos: List<StarterGuidePhoto>)
data class StarterGuidePhoto(val open: () -> InputStream, val editJson: String)

private data class PreparedStarterPhoto(
    val original: PreparedPhoto,
    val editJson: String,
    val renderedPath: String,
)

class StepFullException : IllegalStateException("A step holds at most ${GuideRules.MAX_PHOTOS_PER_STEP} photos")

data class PhotoEditSource(val original: File, val editJson: String?, val revision: Int, val pending: Boolean)
data class PendingPhotoEdit(val id: String, val revision: Int, val editJson: String)

/**
 * Guides, their blocks and photos. Every write is one transaction; a failed write
 * leaves the previous data intact. Lifecycle rules live here, not in screens:
 * - opening never changes status; a meaningful change turns READY into DRAFT;
 * - «Готово» needs a title and a valid step, drops empty sections and stores the restore point;
 * - files are deleted only when nothing references them.
 */
class GuideRepository(
    private val db: ShowHowDatabase,
    private val files: PhotoFiles,
    private val importer: PhotoImporter,
    private val sweeper: FileSweeper,
    private val clock: Clock = Clock.System,
    private val ids: IdGenerator = IdGenerator.Uuid,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val photoRenderLock = Mutex()

    /* ---------------- reading ---------------- */

    suspend fun photoEditSource(id: String): PhotoEditSource? = withContext(Dispatchers.IO) {
        db.withTransaction {
            val photo = db.photos().get(id) ?: return@withTransaction null
            val asset = db.files().asset(photo.assetId) ?: return@withTransaction null
            PhotoEditSource(files.file(asset.relativePath), photo.editJson, photo.editRevision, photo.needsRender())
        }
    }

    suspend fun pendingPhotoEdits(guideId: String? = null): List<PendingPhotoEdit> = withContext(Dispatchers.IO) {
        val photos = if (guideId == null) db.photos().editedPhotos() else db.photos().listForGuide(guideId)
        photos.mapNotNull { photo ->
            photo.editJson?.takeIf { photo.needsRender() }?.let { PendingPhotoEdit(photo.id, photo.editRevision, it) }
        }
    }

    private fun StepPhotoEntity.needsRender() =
        editJson != null && renderedId?.startsWith(renderKey(assetId, editJson)) != true

    suspend fun commitPhotoEdit(
        id: String,
        revision: Int,
        editJson: String?,
        saveLastFrame: suspend (File) -> Pair<Int, Int>,
    ): Int =
        withContext(Dispatchers.IO + NonCancellable) {
            val before = requirePhotoRevision(id, revision)
            if (before.editJson == editJson) return@withContext revision
            val frameId = if (editJson != null && before.renderedId == null) "frame-${ids.next()}" else null
            val path = frameId?.let { "${PhotoFiles.RENDERED}/$it.jpg" }
            val frame = path?.let(files::file)
            var committed = false
            try {
                val size = frame?.let {
                    ensureRenderedDirectory()
                    saveLastFrame(it)
                }
                val freed = db.withTransaction {
                    val photo = requirePhotoRevision(id, revision)
                    if (photo.assetId != before.assetId || photo.editJson != before.editJson) {
                        throw IOException("The photo changed")
                    }
                    val step = db.blocks().get(photo.stepId) ?: throw IOException("The step no longer exists")
                    if (frameId != null && path != null && size != null) {
                        db.files().insertRendered(RenderedImageEntity(frameId, path, size.first, size.second))
                    }
                    db.photos().setEdit(id, editJson, (photo.renderedId ?: frameId).takeIf { editJson != null })
                    markEdited(step.guideId)
                    sweeper.collectUnreferenced()
                }
                committed = true
                sweeper.deleteFiles(freed)
                revision + 1
            } finally {
                if (frame != null) {
                    File(frame.path + ".part").delete()
                    if (!committed) frame.delete()
                }
            }
        }

    suspend fun finishPhotoEdit(id: String, revision: Int, render: suspend (File, File) -> Pair<Int, Int>) =
        withContext(Dispatchers.IO) { photoRenderLock.withLock {
            val photo = requirePhotoRevision(id, revision)
            val editJson = photo.editJson ?: return@withLock
            val key = renderKey(photo.assetId, editJson)
            if (photo.renderedId?.startsWith(key) == true) return@withLock
            val asset = db.files().asset(photo.assetId) ?: throw IOException("The original no longer exists")
            val renderedId = key + ids.next()
            val path = "${PhotoFiles.RENDERED}/$renderedId.jpg"
            val target = files.file(path)
            var committed = false
            try {
                ensureRenderedDirectory()
                val (width, height) = render(files.file(asset.relativePath), target)
                withContext(NonCancellable) {
                    val freed = db.withTransaction {
                        val current = requirePhotoRevision(id, revision)
                        if (current.assetId != photo.assetId || current.editJson != editJson) {
                            throw IOException("The photo changed while rendering")
                        }
                        db.files().insertRendered(RenderedImageEntity(renderedId, path, width, height))
                        db.photos().setRendered(id, renderedId)
                        sweeper.collectUnreferenced()
                    }
                    committed = true
                    sweeper.deleteFiles(freed)
                }
            } finally {
                File(target.path + ".part").delete()
                if (!committed) target.delete()
            }
        } }

    private fun ensureRenderedDirectory() {
        if (!files.rendered.isDirectory && !files.rendered.mkdirs() && !files.rendered.isDirectory) {
            throw IOException("Cannot create the rendered image directory")
        }
    }

    private suspend fun requirePhotoRevision(id: String, revision: Int): StepPhotoEntity {
        val photo = db.photos().get(id)
        if (photo == null || photo.editRevision != revision) throw IOException("The photo changed")
        return photo
    }

    // The fingerprint lets an older committed preview remain referenced until a retry succeeds.
    private fun renderKey(assetId: String, editJson: String): String {
        val bytes = java.security.MessageDigest.getInstance("SHA-256")
            .digest("$assetId\n$editJson".toByteArray())
        return bytes.joinToString("") { "%02x".format(it) } + "-"
    }

    fun observeLibrary(): Flow<List<GuideSummary>> = db.guides().observeLibrary().map { rows ->
        rows.map {
            GuideSummary(it.id, it.title, GuideStatus.valueOf(it.status), it.folderId, it.folderName, it.updatedAt,
                it.coverPath?.let { p -> files.file(p).path }, it.stepCount, it.hasRestorePoint)
        }
    }

    fun observeGuide(id: String): Flow<Guide?> = combine(
        db.guides().observe(id), db.blocks().observe(id), db.photos().observeForGuide(id), db.snapshots().observeExists(id),
    ) { g, blocks, photos, hasSnapshot ->
        g?.let { assembleGuide(it, blocks, photos, hasSnapshot) }
    }

    suspend fun guideForExport(id: String): Guide? = db.withTransaction {
        val guide = db.guides().get(id) ?: return@withTransaction null
        assembleGuide(guide, db.blocks().list(id), db.photos().getForGuide(id), db.snapshots().get(id) != null)
    }

    private fun assembleGuide(g: GuideEntity, blocks: List<BlockEntity>, photos: List<PhotoRow>, hasSnapshot: Boolean): Guide {
        val byStep = photos.groupBy { it.stepId }
        return Guide(
            g.id, g.title, g.description, GuideStatus.valueOf(g.status), g.folderId, g.createdAt, g.updatedAt, hasSnapshot,
            blocks.map { b ->
                if (b.kind == SECTION) Block.Section(b.id, b.title)
                else Block.Step(b.id, b.title, b.description, byStep[b.id].orEmpty().map(::toPhoto))
            },
        )
    }

    private fun toPhoto(r: PhotoRow) = StepPhoto(
        id = r.id, assetId = r.assetId,
        originalPath = files.file(r.originalPath).path,
        imagePath = files.file(r.renderedPath ?: r.originalPath).path,
        width = r.renderedWidth ?: r.width, height = r.renderedHeight ?: r.height,
        editJson = r.editJson, editRevision = r.editRevision,
    )

    suspend fun allGuideIds(): Set<String> = db.guides().allIds().toSet()

    /* ---------------- guide ---------------- */

    /** Publishes the guide, editable marks and restore point together. */
    suspend fun installStarterGuide(
        title: String,
        description: String,
        sections: List<StarterGuideSection>,
        debugGuideId: String? = null,
        folderName: String? = null,
        render: suspend (original: File, editJson: String, target: File) -> Pair<Int, Int>,
    ) = withContext(Dispatchers.IO + NonCancellable) {
        if (!canInstallStarterGuide(debugGuideId)) return@withContext
        require(title.isNotBlank() && sections.isNotEmpty())
        require(sections.all { section ->
            section.title.isNotBlank() && section.steps.isNotEmpty() &&
                section.steps.all { it.photos.size in 1..GuideRules.MAX_PHOTOS_PER_STEP }
        })

        val prepared = mutableListOf<PreparedStarterPhoto>()
        val usedOriginals = mutableSetOf<String>()
        var installed = false
        try {
            ensureRenderedDirectory()
            for (step in sections.flatMap { it.steps }) {
                for (photo in step.photos) {
                    val original = importer.copyBundledScreenshot(photo.open)
                    val path = "${PhotoFiles.RENDERED}/${original.id}.png"
                    prepared += PreparedStarterPhoto(original, photo.editJson, path)
                    val size = render(files.file(original.relativePath), photo.editJson, files.file(path))
                    if (size != (original.width to original.height)) {
                        throw IOException("The screenshot dimensions changed")
                    }
                }
            }

            installed = db.withTransaction {
                if (!canInstallStarterGuide(debugGuideId)) return@withTransaction false
                val guideId = debugGuideId ?: ids.next()
                val now = clock.now()
                val folderId = folderName?.let { name ->
                    val folder = db.folders().all().firstOrNull { it.name.trim().equals(name, ignoreCase = true) }
                    folder?.id ?: ids.next().also { db.folders().insert(FolderEntity(it, name, now)) }
                }
                val guide = GuideEntity(guideId, title, description, GuideStatus.READY.name, folderId, now, now)
                db.guides().insert(guide)
                val keys = SortKeys.spread(sections.size + sections.sumOf { it.steps.size }).iterator()
                val photos = prepared.iterator()
                for (section in sections) {
                    db.blocks().insert(BlockEntity(ids.next(), guideId, keys.next(), SECTION, section.title, ""))
                    for (step in section.steps) {
                        val stepId = ids.next()
                        db.blocks().insert(BlockEntity(stepId, guideId, keys.next(), STEP, step.title, step.description))
                        for (key in SortKeys.spread(step.photos.size)) {
                            insertStarterPhoto(stepId, key, now, photos.next(), usedOriginals)
                        }
                    }
                }
                writeSnapshot(guide)
                true
            }
        } finally {
            for ((original, _, path) in prepared) {
                if (!installed || original.id !in usedOriginals) importer.discard(original)
                if (!installed) {
                    files.file(path).delete()
                    files.file("$path.part").delete()
                }
            }
        }
    }

    private suspend fun canInstallStarterGuide(debugGuideId: String?): Boolean =
        if (debugGuideId == null) db.guides().allIds().isEmpty()
        else db.guides().get(debugGuideId) == null

    private suspend fun insertStarterPhoto(
        stepId: String,
        sortKey: Long,
        now: Long,
        photo: PreparedStarterPhoto,
        usedOriginals: MutableSet<String>,
    ) {
        val (original, editJson, path) = photo
        val assetId = db.files().assetByHash(original.contentHash)?.id ?: original.id.also {
            db.files().insertAsset(PhotoAssetEntity(it, original.relativePath, original.width, original.height, original.contentHash, now))
            usedOriginals += it
        }
        val renderedId = renderKey(assetId, editJson) + original.id
        db.files().insertRendered(RenderedImageEntity(renderedId, path, original.width, original.height))
        db.photos().insert(StepPhotoEntity(ids.next(), stepId, sortKey, assetId, editJson, 1, renderedId))
    }

    suspend fun createGuide(folderId: String?): String {
        val id = ids.next()
        val now = clock.now()
        db.guides().insert(GuideEntity(id, "", "", GuideStatus.DRAFT.name, folderId, now, now))
        return id
    }

    suspend fun updateMeta(guideId: String, title: String, description: String) = db.withTransaction {
        val g = db.guides().get(guideId) ?: return@withTransaction
        if (g.title == title && g.description == description) return@withTransaction
        db.guides().updateMeta(guideId, title, description)
        markEdited(guideId)
    }

    /** Folder is filing, not content: it does not turn a ready guide into a draft. */
    suspend fun setFolder(guideId: String, folderId: String?) = db.guides().setFolder(guideId, folderId)

    /** Leaving a new guide with nothing in it removes it, so it leaves no card. */
    suspend fun discardGuideIfEmpty(guideId: String): Boolean {
        val freed = db.withTransaction {
            val g = db.guides().get(guideId) ?: return@withTransaction null
            // Only a guide that was never completed may vanish; a ready one keeps its restore point.
            if (db.snapshots().get(guideId) != null) return@withTransaction null
            val blocks = loadBlocks(guideId)
            if (!GuideRules.isGuideEmpty(g.title, g.description, blocks)) return@withTransaction null
            db.guides().delete(guideId)
            sweeper.collectUnreferenced()
        } ?: return false
        sweeper.deleteFiles(freed)
        return true
    }

    suspend fun deleteGuide(guideId: String) = deleteGuides(listOf(guideId))

    /** A selection is deleted all or nothing: one transaction, files removed only after it commits. */
    suspend fun deleteGuides(guideIds: Collection<String>) {
        val freed = db.withTransaction {
            guideIds.forEach { db.guides().delete(it) }
            sweeper.collectUnreferenced()
        }
        sweeper.deleteFiles(freed)
    }

    /** Moves a selection all or nothing; filing never turns a ready guide into a draft. */
    suspend fun setFolder(guideIds: Collection<String>, folderId: String?) = db.withTransaction {
        guideIds.forEach { db.guides().setFolder(it, folderId) }
    }

    /** A copy with independent edit state; files are shared by reference. No restore point is copied. */
    suspend fun duplicate(guideId: String, untitledLabel: String): String = db.withTransaction {
        val g = requireNotNull(db.guides().get(guideId))
        val taken = db.guides().allTitles().toSet()
        val copyId = ids.next()
        val now = clock.now()
        db.guides().insert(g.copy(id = copyId, title = GuideRules.copyTitle(g.title, untitledLabel, taken), createdAt = now, updatedAt = now))
        val photos = db.photos().listForGuide(guideId).groupBy { it.stepId }
        for (b in db.blocks().list(guideId)) {
            val newId = ids.next()
            db.blocks().insert(b.copy(id = newId, guideId = copyId))
            photos[b.id]?.let { list -> db.photos().insertAll(list.map { it.copy(id = ids.next(), stepId = newId) }) }
        }
        copyId
    }

    /* ---------------- blocks ---------------- */

    /** A new step starts empty; it changes nothing until it gets content (and is discarded if it never does). */
    suspend fun addStep(guideId: String, at: InsertAt = InsertAt.End): String = db.withTransaction {
        val id = ids.next()
        db.blocks().insert(BlockEntity(id, guideId, keyFor(guideId, at), STEP, "", ""))
        id
    }

    suspend fun addSection(guideId: String, title: String, at: InsertAt): String {
        require(title.isNotBlank()) { "A section needs a name" }
        return db.withTransaction {
            val id = ids.next()
            db.blocks().insert(BlockEntity(id, guideId, keyFor(guideId, at), SECTION, title.trim(), ""))
            markEdited(guideId)
            id
        }
    }

    suspend fun updateBlockText(blockId: String, title: String, description: String) = db.withTransaction {
        val b = db.blocks().get(blockId) ?: return@withTransaction
        if (b.kind == SECTION) require(title.isNotBlank()) { "A section needs a name" }
        if (b.title == title && b.description == description) return@withTransaction
        db.blocks().updateText(blockId, title, description)
        markEdited(b.guideId)
    }

    suspend fun moveBlock(blockId: String, at: InsertAt) = db.withTransaction {
        val b = db.blocks().get(blockId) ?: return@withTransaction
        db.blocks().setSortKey(blockId, keyFor(b.guideId, at, moving = blockId))
        markEdited(b.guideId)
    }

    suspend fun duplicateStep(stepId: String): String = db.withTransaction {
        val b = requireNotNull(db.blocks().get(stepId))
        val copyId = ids.next()
        db.blocks().insert(b.copy(id = copyId, sortKey = keyFor(b.guideId, InsertAt.After(stepId))))
        db.photos().insertAll(db.photos().listForStep(stepId).map { it.copy(id = ids.next(), stepId = copyId) })
        markEdited(b.guideId)
        copyId
    }

    suspend fun deleteBlock(blockId: String) = deleteBlocks(listOf(blockId))

    suspend fun deleteBlocks(blockIds: Collection<String>) {
        val freed = db.withTransaction {
            val edited = mutableSetOf<String>()
            for (id in blockIds) {
                val b = db.blocks().get(id) ?: continue
                val wasEmpty = b.kind == STEP && GuideRules.isStepEmpty(b.title, b.description, db.photos().listForStep(id).size)
                db.blocks().delete(id)
                if (!wasEmpty) edited += b.guideId
            }
            edited.forEach { markEdited(it) }
            sweeper.collectUnreferenced()
        }
        sweeper.deleteFiles(freed)
    }

    /** Leaving a step with no photo and no text removes it. */
    suspend fun discardStepIfEmpty(stepId: String): Boolean = db.withTransaction {
        val b = db.blocks().get(stepId) ?: return@withTransaction false
        if (b.kind != STEP || !GuideRules.isStepEmpty(b.title, b.description, db.photos().listForStep(stepId).size)) {
            return@withTransaction false
        }
        db.blocks().delete(stepId)
        true
    }

    /* ---------------- photos ---------------- */

    /**
     * Imports one image into a step. The file is written first, then referenced in one transaction;
     * if that fails the file is removed and the step is unchanged.
     */
    suspend fun addPhoto(stepId: String, open: () -> InputStream): String =
        applyStepPhotoChanges(stepId, newPhotos = listOf(open)).single()

    /** A photo and its step become visible together. A failed import leaves no empty step. */
    suspend fun importPhotoSteps(
        guideId: String,
        at: InsertAt,
        photos: List<PhotoStepSource>,
    ): PhotoStepImport {
        val firstSaved = photos.mapNotNull { it.stepId }.firstOrNull { stepId ->
            db.blocks().get(stepId)?.let { it.guideId == guideId && it.kind == STEP } == true
        }
        var position = firstSaved?.let { InsertAt.Before(it) } ?: at
        val inserted = mutableListOf<String>()
        var failed = 0
        for (source in photos) {
            try {
                val id = addPhotoStep(guideId, position, source)
                inserted += id
                position = InsertAt.After(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed++
            }
        }
        return PhotoStepImport(inserted, failed)
    }

    private suspend fun addPhotoStep(guideId: String, at: InsertAt, source: PhotoStepSource): String =
        withContext(Dispatchers.IO + NonCancellable) {
            // Camera shots supply a stable ID so a resumed confirmation cannot duplicate a step.
            val step = source.stepId ?: ids.next()
            fun checkExisting(existing: BlockEntity) {
                check(existing.kind == STEP && existing.guideId == guideId)
            }
            db.blocks().get(step)?.let {
                checkExisting(it)
                return@withContext step
            }
            val result = importer.prepare(source.open) { false } as PhotoImporter.Result.New
            val photo = result.photo
            var used = false
            var committed = false
            try {
                val stepId = db.withTransaction {
                    db.blocks().get(step)?.let {
                        checkExisting(it)
                        return@withTransaction step
                    }
                    val assetId = db.files().assetByHash(photo.contentHash)?.id ?: photo.id.also {
                        db.files().insertAsset(PhotoAssetEntity(it, photo.relativePath, photo.width, photo.height, photo.contentHash, clock.now()))
                        used = true
                    }
                    db.blocks().insert(BlockEntity(step, guideId, keyFor(guideId, at), STEP, "", ""))
                    db.photos().insert(StepPhotoEntity(ids.next(), step, SortKeys.after(null), assetId, null, 0, null))
                    markEdited(guideId)
                    step
                }
                committed = true
                stepId
            } finally {
                if (!committed || !used) importer.discard(photo)
            }
        }

    /** Keeps existing rows and their edits, removes the requested rows, then appends the new shots in order. */
    suspend fun applyStepPhotoChanges(
        stepId: String,
        expectedPhotoIds: List<String>? = null,
        removed: Set<String> = emptySet(),
        newPhotos: List<() -> InputStream>,
    ): List<String> = withContext(Dispatchers.IO + NonCancellable) {
        fun checkPhotos(existing: List<StepPhotoEntity>) {
            if (expectedPhotoIds != null && existing.map { it.id } != expectedPhotoIds) {
                throw IOException("The step photos changed while the camera was open")
            }
            if (existing.count { it.id !in removed } + newPhotos.size > GuideRules.MAX_PHOTOS_PER_STEP) {
                throw StepFullException()
            }
        }
        checkPhotos(db.photos().listForStep(stepId))
        val prepared = mutableListOf<PreparedPhoto>()
        val used = mutableSetOf<String>()
        var committed = false
        try {
            val results = newPhotos.map { open ->
                val result = importer.prepare(open) { db.files().assetByHash(it) != null }
                val ready = if (result is PhotoImporter.Result.Known && db.files().assetByHash(result.contentHash) == null) {
                    importer.prepare(open) { false }
                } else result
                if (ready is PhotoImporter.Result.New) prepared += ready.photo
                ready
            }
            val (inserted, freed) = db.withTransaction {
                val step = db.blocks().get(stepId)?.takeIf { it.kind == STEP }
                    ?: throw IOException("The step is no longer available")
                val existing = db.photos().listForStep(stepId)
                checkPhotos(existing)
                val kept = existing.filterNot { it.id in removed }
                existing.filter { it.id in removed }.forEach { db.photos().delete(it.id) }
                var lastKey = kept.lastOrNull()?.sortKey
                val insertedIds = results.map { result ->
                    val assetId = when (result) {
                        is PhotoImporter.Result.Known -> db.files().assetByHash(result.contentHash)?.id
                            ?: throw IOException("The photo changed while it was being added; try again")
                        is PhotoImporter.Result.New -> result.photo.let { photo ->
                            db.files().assetByHash(photo.contentHash)?.id ?: photo.id.also {
                                db.files().insertAsset(PhotoAssetEntity(it, photo.relativePath, photo.width, photo.height, photo.contentHash, clock.now()))
                                used += it
                            }
                        }
                    }
                    val id = ids.next()
                    val sortKey = SortKeys.after(lastKey)
                    db.photos().insert(StepPhotoEntity(id, stepId, sortKey, assetId, null, 0, null))
                    lastKey = sortKey
                    id
                }
                if (insertedIds.isNotEmpty() || kept.size != existing.size) markEdited(step.guideId)
                insertedIds to if (kept.size != existing.size) sweeper.collectUnreferenced() else emptyList()
            }
            committed = true
            sweeper.deleteFiles(freed)
            inserted
        } finally {
            prepared.filter { !committed || it.id !in used }.forEach(importer::discard)
        }
    }

    suspend fun removePhoto(photoId: String) {
        val freed = db.withTransaction {
            val p = db.photos().get(photoId) ?: return@withTransaction emptyList()
            db.photos().delete(photoId)
            markEdited(requireNotNull(db.blocks().get(p.stepId)).guideId)
            sweeper.collectUnreferenced()
        }
        sweeper.deleteFiles(freed)
    }

    /** Moves a photo to [toIndex] among its step's photos. */
    suspend fun movePhoto(photoId: String, toIndex: Int) = db.withTransaction {
        val p = db.photos().get(photoId) ?: return@withTransaction
        val others = db.photos().listForStep(p.stepId).filter { it.id != photoId }
        val i = toIndex.coerceIn(0, others.size)
        val key = SortKeys.between(others.getOrNull(i - 1)?.sortKey, others.getOrNull(i)?.sortKey)
        if (key != null) db.photos().setSortKey(photoId, key)
        else (others.toMutableList().apply { add(i, p) }).zip(SortKeys.spread(others.size + 1))
            .forEach { (ph, k) -> db.photos().setSortKey(ph.id, k) }
        markEdited(requireNotNull(db.blocks().get(p.stepId)).guideId)
    }

    /* ---------------- completion and restore point ---------------- */

    /** «Готово». */
    suspend fun complete(guideId: String): CompleteResult {
        val (result, freed) = db.withTransaction {
            val g = requireNotNull(db.guides().get(guideId))
            if (g.title.isBlank()) return@withTransaction CompleteResult.MISSING_TITLE to emptyList()
            val blocks = loadBlocks(guideId)
            if (blocks.none { it is Block.Step && !GuideRules.isStepEmpty(it) }) {
                return@withTransaction CompleteResult.NO_STEPS to emptyList()
            }
            blocks.filter { it is Block.Step && GuideRules.isStepEmpty(it) }.forEach { db.blocks().delete(it.id) }
            GuideRules.emptySectionIds(loadBlocks(guideId)).forEach { db.blocks().delete(it) }
            writeSnapshot(g.copy())
            db.guides().setStatus(guideId, GuideStatus.READY.name, clock.now())
            CompleteResult.DONE to sweeper.collectUnreferenced()
        }
        sweeper.deleteFiles(freed)
        return result
    }

    /** «Отменить правки»: back to the last completed content, keeping the current folder. */
    suspend fun revertToRestorePoint(guideId: String) {
        val freed = db.withTransaction {
            val snap = requireNotNull(db.snapshots().get(guideId)) { "No restore point" }
            val content = json.decodeFromString<SnapshotContent>(snap.json)
            db.blocks().deleteAll(guideId)
            db.guides().updateMeta(guideId, content.title, content.description)
            db.blocks().insertAll(content.blocks.map { BlockEntity(it.id, guideId, it.sortKey, it.kind, it.title, it.description) })
            db.photos().insertAll(content.blocks.flatMap { b ->
                b.photos.map { StepPhotoEntity(it.id, b.id, it.sortKey, it.assetId, it.editJson, it.editRevision, it.renderedId) }
            })
            db.guides().setStatus(guideId, GuideStatus.READY.name, clock.now())
            sweeper.collectUnreferenced()
        }
        sweeper.deleteFiles(freed)
    }

    private suspend fun writeSnapshot(g: GuideEntity) {
        val blocks = db.blocks().list(g.id)
        val photos = db.photos().listForGuide(g.id).groupBy { it.stepId }
        val content = SnapshotContent(g.title, g.description, blocks.map { b ->
            SnapshotBlock(b.id, b.sortKey, b.kind, b.title, b.description, photos[b.id].orEmpty().map {
                SnapshotPhoto(it.id, it.sortKey, it.assetId, it.editJson, it.editRevision, it.renderedId)
            })
        })
        val all = photos.values.flatten()
        db.snapshots().upsert(SnapshotEntity(g.id, json.encodeToString(SnapshotContent.serializer(), content), clock.now()))
        db.snapshots().clearAssetRefs(g.id)
        db.snapshots().clearRenderedRefs(g.id)
        db.snapshots().insertAssetRefs(all.map { it.assetId }.distinct().map { SnapshotAssetEntity(g.id, it) })
        db.snapshots().insertRenderedRefs(all.mapNotNull { it.renderedId }.distinct().map { SnapshotRenderedEntity(g.id, it) })
    }

    /* ---------------- helpers ---------------- */

    private suspend fun markEdited(guideId: String) = db.guides().setStatus(guideId, GuideStatus.DRAFT.name, clock.now())

    private suspend fun loadBlocks(guideId: String): List<Block> {
        val photos = db.photos().listForGuide(guideId).groupBy { it.stepId }
        return db.blocks().list(guideId).map { b ->
            if (b.kind == SECTION) Block.Section(b.id, b.title)
            else Block.Step(b.id, b.title, b.description, photos[b.id].orEmpty().map {
                StepPhoto(it.id, it.assetId, "", "", 0, 0, it.editJson, it.editRevision)
            })
        }
    }

    /** A sort key for [at]; renumbers the guide when the gap is used up. */
    private suspend fun keyFor(guideId: String, at: InsertAt, moving: String? = null): Long {
        val list = db.blocks().list(guideId).filter { it.id != moving }
        fun indexOf(id: String) = list.indexOfFirst { it.id == id }.also {
            require(it >= 0) { "Anchor block $id is not in this guide (or is the block being moved)" }
        }
        val index = when (at) {
            InsertAt.End -> list.size
            is InsertAt.After -> indexOf(at.blockId) + 1
            is InsertAt.Before -> indexOf(at.blockId)
        }
        SortKeys.between(list.getOrNull(index - 1)?.sortKey, list.getOrNull(index)?.sortKey)?.let { return it }
        // Renumber leaving a hole at index.
        val keys = SortKeys.spread(list.size + 1)
        list.forEachIndexed { i, b -> db.blocks().setSortKey(b.id, keys[if (i < index) i else i + 1]) }
        return keys[index]
    }

    private companion object {
        const val STEP = "STEP"
        const val SECTION = "SECTION"
    }
}
