package dev.thor.rombutler.data.files

import dev.thor.rombutler.R
import dev.thor.rombutler.di.IoDispatcher
import dev.thor.rombutler.domain.model.UndoInfo
import dev.thor.rombutler.domain.model.UndoKind
import dev.thor.rombutler.domain.text.UserFacingException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reverts logged sort actions.
 *
 * - [UndoKind.EXTRACTED]: deletes the extracted files — but ONLY while the
 *   source archive still exists, otherwise the extracted copy is the only
 *   one and deleting it would lose the ROM. An archive in the trash is put
 *   back first, because the trash is emptied after a few days.
 * - [UndoKind.MOVED]: moves the files back to their original paths
 *   (rename fast path, verified copy+delete across volumes). All or
 *   nothing: conflicts are checked first and a failure puts files back.
 */
@Singleton
class UndoManager @Inject constructor(
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun undo(info: UndoInfo): Result<Unit> = undoAll(listOf(info)).single()

    /**
     * Reverts [infos] one after the other; a failure does not stop the rest.
     * Folder-wide work is done once for all of them, so reverting hundreds of
     * ROMs does not read the same large folders again and again.
     *
     * @param onProgress gets the number of finished actions; `false` stops.
     * @return one result per finished action, in the order of [infos].
     */
    suspend fun undoAll(
        infos: List<UndoInfo>,
        onProgress: (Int) -> Boolean = { true },
    ): List<Result<Unit>> = withContext(ioDispatcher) {
        val batch = Batch()
        val results = mutableListOf<Result<Unit>>()
        for (info in infos) {
            results += runCatching {
                when (info.kind) {
                    UndoKind.EXTRACTED -> undoExtraction(info, batch)
                    UndoKind.MOVED -> undoMove(info, batch)
                }
            }
            if (!onProgress(results.size)) break
        }
        // A generated .m3u that now references a deleted disc would be a
        // dangling playlist — remove it as part of the undo.
        removeStalePlaylists(batch.removed)
        batch.dirs.filter { it.list()?.isEmpty() == true }.forEach { it.delete() }
        results
    }

    /** State shared by all actions of one [undoAll] call. */
    private class Batch {
        /** Files that left their target folder. */
        val removed = mutableListOf<File>()

        /** Folders to delete in the end when nothing is left in them. */
        val dirs = linkedSetOf<File>()

        private val trash = HashMap<File, Map<String, List<File>>>()

        fun trashed(original: File): List<File> {
            val dir = original.parentFile ?: return emptyList()
            return trash.getOrPut(dir) { ArchiveTrash.index(dir) }[original.name].orEmpty()
        }
    }

    private fun undoExtraction(info: UndoInfo, batch: Batch) {
        val original = info.sourceArchivePath?.let(::File)
            ?: throw UserFacingException(R.string.error_undo_archive_missing)
        fun isSource(file: File) = file.isFile &&
            (info.sourceArchiveBytes == null || file.length() == info.sourceArchiveBytes)

        if (!isSource(original)) {
            val trashed = batch.trashed(original).firstOrNull(::isSource)
                ?: throw UserFacingException(R.string.error_undo_archive_missing)
            ArchiveTrash.restore(trashed, original)
                ?: throw UserFacingException(R.string.error_undo_archive_not_restored, original.name)
        }

        val files = info.createdFiles.map(::File)
        for (file in files) {
            if (!file.delete() && file.exists()) {
                throw UserFacingException(R.string.error_file_not_deleted, file.absolutePath)
            }
            batch.removed += file
        }
        // A per-game subfolder (Dreamcast etc.) goes once it is empty
        files.firstOrNull()?.parentFile?.let { batch.dirs += it }
    }

    private fun undoMove(info: UndoInfo, batch: Batch) {
        val moves = info.createdFiles.map(::File).zip(info.restoreTo.map(::File))
            // Already back in place: left over from an interrupted undo
            .filterNot { (target, original) -> !target.exists() && original.isFile }
        for ((target, original) in moves) {
            if (!target.isFile) {
                throw UserFacingException(R.string.error_undo_file_missing, target.absolutePath)
            }
            if (original.exists()) {
                throw UserFacingException(R.string.error_undo_origin_taken, original.absolutePath)
            }
        }

        val done = mutableListOf<Pair<File, File>>()
        try {
            for ((target, original) in moves) {
                moveVerified(target, original)
                done += target to original
            }
        } catch (error: Exception) {
            for ((target, original) in done.asReversed()) {
                runCatching { moveVerified(original, target) }
            }
            throw error
        }
        batch.removed += info.createdFiles.map(::File)
        info.createdDir?.let { batch.dirs += File(it) }
    }

    /** Moves [from] to the free path [to]; [from] survives any failure. */
    private fun moveVerified(from: File, to: File) {
        to.parentFile?.mkdirs()
        if (from.renameTo(to)) return
        try {
            from.copyTo(to)
            if (to.length() != from.length()) {
                throw UserFacingException(R.string.error_copy_incomplete)
            }
            if (!from.delete()) {
                throw UserFacingException(R.string.error_file_not_deleted, from.absolutePath)
            }
        } catch (error: Exception) {
            if (from.isFile) to.delete()
            throw error
        }
    }

    /**
     * Deletes `.m3u` playlists next to [removedFiles] that reference any of
     * those (now-missing) file names, so undo does not leave dangling
     * multi-disc playlists behind.
     */
    private fun removeStalePlaylists(removedFiles: List<File>) {
        removedFiles.groupBy { it.parentFile }.forEach { (dir, files) ->
            if (dir == null) return@forEach
            val removedNames = files.map { it.name.lowercase() }.toSet()
            dir.listFiles { f: File -> f.extension.equals("m3u", ignoreCase = true) && f.isFile }
                .orEmpty()
                .forEach { playlist ->
                    val references = runCatching { playlist.readLines() }
                        .getOrDefault(emptyList())
                        .map {
                            it.trim().replace('\\', '/').substringAfterLast('/').lowercase()
                        }
                    if (references.any { it in removedNames }) {
                        playlist.delete()
                    }
                }
        }
    }
}
