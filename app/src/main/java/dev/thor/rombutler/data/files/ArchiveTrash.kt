package dev.thor.rombutler.data.files

import java.io.File

/**
 * Hidden `.thor_trash` folder next to processed archives.
 *
 * Every archive gets its own `<epochMillis>` subfolder. That keeps archives
 * with equal names apart and records WHEN something was trashed — the file's
 * own modification date is usually the download date and says nothing about it.
 */
object ArchiveTrash {

    const val DIR_NAME = ".thor_trash"
    const val RETENTION_MILLIS = 7L * 24 * 60 * 60 * 1000

    /** Moves [archive] into the trash next to it. @return true on success. */
    fun put(archive: File, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val root = File(archive.parentFile, DIR_NAME)
        if (!root.isDirectory && !root.mkdirs()) return false
        // mkdir() fails for an existing folder, so each slot is used once
        val slot = (0L until MAX_SLOT_ATTEMPTS)
            .map { File(root, (nowMillis + it).toString()) }
            .firstOrNull { it.mkdir() }
            ?: return false
        if (archive.renameTo(File(slot, archive.name))) return true
        slot.delete()
        return false
    }

    /**
     * Trashed files that were once stored at [original], newest first.
     * Archives trashed by app versions up to 1.10.1 sit directly in the root.
     */
    fun candidatesFor(original: File): List<File> {
        val root = File(original.parentFile, DIR_NAME)
        return (listOf(root) + slots(root).sortedByDescending { it.name.toLong() })
            .map { File(it, original.name) }
            .filter { it.isFile }
    }

    /**
     * Everything in the trash of [sourceDir] by file name, newest first. Reads
     * the trash once; [candidatesFor] would do so for every single archive.
     */
    fun index(sourceDir: File): Map<String, List<File>> {
        val root = File(sourceDir, DIR_NAME)
        return (listOf(root) + slots(root).sortedByDescending { it.name.toLong() })
            .flatMap { dir -> dir.listFiles().orEmpty().filter { it.isFile } }
            .groupBy { it.name }
    }

    /**
     * Moves [trashed] back to [original], or next to it under a free name when
     * another file took its place. @return the restored file, `null` on failure.
     */
    fun restore(trashed: File, original: File): File? {
        val parent = original.parentFile ?: return null
        val target = IncomingFile.uniqueTarget(parent, original.name) ?: return null
        if (!trashed.renameTo(target)) return null
        trashed.parentFile?.takeIf { it.name.toLongOrNull() != null }?.delete() // only when empty
        return target
    }

    /** Deletes everything trashed longer than [RETENTION_MILLIS] ago. */
    fun purge(sourceDir: File, nowMillis: Long = System.currentTimeMillis()) {
        val root = File(sourceDir, DIR_NAME)
        val cutoff = nowMillis - RETENTION_MILLIS
        val slots = slots(root)
        slots.filter { it.name.toLong() < cutoff }.forEach { it.deleteRecursively() }
        root.listFiles().orEmpty()
            .filter { it !in slots && it.lastModified() < cutoff }
            .forEach { it.deleteRecursively() }
    }

    private fun slots(root: File): List<File> = root.listFiles().orEmpty()
        .filter { it.isDirectory && it.name.toLongOrNull() != null }

    private const val MAX_SLOT_ATTEMPTS = 1_000L
}
