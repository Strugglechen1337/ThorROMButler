package dev.thor.rombutler.data.files

import dev.thor.rombutler.di.IoDispatcher
import dev.thor.rombutler.domain.detection.RomFileGrouper
import dev.thor.rombutler.domain.repository.ExactDuplicateGroup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** Outcome of a duplicate cleanup run. */
data class DuplicateCleanupResult(
    val movedFiles: Int,
    val movedBytes: Long,
    /** Files left untouched because a playlist / cue sheet still references them. */
    val skippedReferenced: Int,
    /** Files left untouched because they changed or could not be moved. */
    val failed: Int,
    /** Folder holding the moved files, null when nothing was moved. */
    val trashPath: String?,
)

/**
 * Removes byte-identical duplicates by MOVING them into a hidden
 * `.thor_duplicates/<timestamp>/` folder below the ROM base folder — nothing
 * is deleted, so the user can restore files by hand.
 *
 * Safety rules: a group is only touched while the file to keep is still in
 * place, a file is only moved while its size still matches the scan, and
 * files referenced by an `.m3u` / `.cue` / `.gdi` in the same folder are
 * skipped, as are those descriptors themselves: different games can share
 * identical tracks and even identical `.gdi` sheets.
 */
class DuplicateCleaner @Inject constructor(
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * @param keep relative path to keep per [ExactDuplicateGroup.sha256];
     *   groups without an entry fall back to [suggestKeep].
     */
    suspend fun clean(
        base: File,
        groups: List<ExactDuplicateGroup>,
        keep: Map<String, String>,
    ): DuplicateCleanupResult = withContext(ioDispatcher) {
        val baseCanonical = base.canonicalFile
        val trashRoot = File(File(baseCanonical, TRASH_DIR_NAME), timestamp())
        var moved = 0
        var movedBytes = 0L
        var skipped = 0
        var failed = 0

        for (group in groups) {
            val kept = keep[group.sha256]?.takeIf { it in group.files } ?: suggestKeep(group.files)
            val keptFile = File(baseCanonical, kept)
            if (!keptFile.isFile || keptFile.length() != group.sizeBytes) {
                failed += group.files.size - 1
                continue
            }
            for (relative in group.files) {
                if (relative == kept) continue
                val file = File(baseCanonical, relative)
                val inside = runCatching {
                    file.canonicalFile.toPath().startsWith(baseCanonical.toPath())
                }.getOrDefault(false)
                if (!inside || !file.isFile || file.length() != group.sizeBytes) {
                    failed++
                    continue
                }
                if (isReferenced(file) || describesPresentFiles(file)) {
                    skipped++
                    continue
                }
                val target = File(trashRoot, relative)
                if (moveFile(file, target)) {
                    moved++
                    movedBytes += group.sizeBytes
                } else {
                    failed++
                }
            }
        }
        DuplicateCleanupResult(
            movedFiles = moved,
            movedBytes = movedBytes,
            skippedReferenced = skipped,
            failed = failed,
            trashPath = if (moved > 0) trashRoot.absolutePath else null,
        )
    }

    private fun moveFile(source: File, target: File): Boolean = try {
        target.parentFile?.mkdirs()
        if (target.exists()) {
            false
        } else if (source.renameTo(target)) {
            true
        } else {
            source.copyTo(target)
            if (target.length() == source.length()) {
                source.delete()
            } else {
                target.delete()
                false
            }
        }
    } catch (_: IOException) {
        target.delete()
        false
    }

    /** True when a descriptor (`.m3u`, `.cue`, `.gdi`) next to [file] mentions it. */
    private fun isReferenced(file: File): Boolean {
        val name = file.name.lowercase()
        return file.parentFile?.listFiles().orEmpty().any { name in referencedNames(it) }
    }

    /** True when [file] is a descriptor whose game files still sit next to it. */
    private fun describesPresentFiles(file: File): Boolean {
        val references = referencedNames(file)
        if (references.isEmpty()) return false
        return file.parentFile?.listFiles().orEmpty().any { it.name.lowercase() in references }
    }

    /** Lowercase file names listed in [descriptor]; empty for any other file. */
    private fun referencedNames(descriptor: File): Set<String> {
        if (descriptor.extension.lowercase() !in RomFileGrouper.DESCRIPTOR_EXTENSIONS ||
            !descriptor.isFile || descriptor.length() > MAX_DESCRIPTOR_BYTES
        ) {
            return emptySet()
        }
        val content = runCatching { descriptor.readText() }.getOrNull() ?: return emptySet()
        return RomFileGrouper.parseReferences(descriptor.extension, content)
            .map { it.trim().replace('\\', '/').substringAfterLast('/').lowercase() }
            .toSet()
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())

    companion object {
        const val TRASH_DIR_NAME = ".thor_duplicates"
        private const val MAX_DESCRIPTOR_BYTES = 1024L * 1024L
        private val COPY_MARKER = Regex(
            """(\(\d+\)|\bcopy\b|\bkopie\b|\bduplicate\b|\bbackup\b)""",
            RegexOption.IGNORE_CASE,
        )

        /**
         * Default file to keep: prefers names without copy markers such as
         * "(1)" or "Kopie", then the shallowest path, then the shortest name.
         */
        fun suggestKeep(files: List<String>): String = files.minWith(
            compareBy<String> { COPY_MARKER.containsMatchIn(it) }
                .thenBy { it.count { c -> c == '/' } }
                .thenBy { it.length }
                .thenBy { it },
        )
    }
}
