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
 * Reverts a logged sort action.
 *
 * - [UndoKind.EXTRACTED]: deletes the extracted files — but ONLY while the
 *   source archive still exists, otherwise the extracted copy is the only
 *   one and deleting it would lose the ROM.
 * - [UndoKind.MOVED]: moves the files back to their original paths
 *   (rename fast path, verified copy+delete across volumes). All or
 *   nothing: conflicts are checked first and a failure puts files back.
 */
@Singleton
class UndoManager @Inject constructor(
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun undo(info: UndoInfo): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            when (info.kind) {
                UndoKind.EXTRACTED -> undoExtraction(info)
                UndoKind.MOVED -> undoMove(info)
            }
        }
    }

    private fun undoExtraction(info: UndoInfo) {
        val original = info.sourceArchivePath?.let(::File)
        val archiveExists = original != null &&
            (listOf(original) + ArchiveTrash.candidatesFor(original)).any {
                it.isFile && (info.sourceArchiveBytes == null || it.length() == info.sourceArchiveBytes)
            }
        if (!archiveExists) {
            throw UserFacingException(R.string.error_undo_archive_missing)
        }
        val removed = info.createdFiles.map(::File)
        removed.forEach { it.delete() }
        // A generated .m3u that now references a deleted disc would be a
        // dangling playlist — remove it as part of the undo.
        removeStalePlaylists(removed)
        // Remove a now-empty per-game subfolder (Dreamcast etc.)
        removed.firstOrNull()?.parentFile
            ?.takeIf { it.listFiles()?.isEmpty() == true }
            ?.delete()
    }

    private fun undoMove(info: UndoInfo) {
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
        // The files left their targets — drop playlists that referenced them.
        removeStalePlaylists(info.createdFiles.map(::File))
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
            dir.listFiles { f: File -> f.isFile && f.extension.equals("m3u", ignoreCase = true) }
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
