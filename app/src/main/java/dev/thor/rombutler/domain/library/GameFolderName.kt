package dev.thor.rombutler.domain.library

import java.io.File

/**
 * Folder name for one game on systems that keep every game in its own folder.
 *
 * Usually that is the name of the main file. Many Dreamcast dumps, however,
 * are all called `disc.gdi`; they would end up in the same `disc` folder and
 * block each other. Such generic names are replaced by the nearest name that
 * says something: the folder inside the archive, the archive itself, or the
 * download folder the files are in.
 */
object GameFolderName {

    /**
     * @param primaryName main file of the ROM group.
     * @param entryPath path of that file inside the archive.
     * @param archivePath absolute path of the archive.
     * @param onlyRom the archive holds just this ROM, so the archive name is
     *   preferred over the (often abbreviated) folders inside it.
     * @param sourceRoots scanned folders; their own names say nothing.
     */
    fun forArchive(
        primaryName: String,
        entryPath: String,
        archivePath: String,
        onlyRom: Boolean,
        sourceRoots: List<String>,
    ): String {
        val inside = entryPath.replace('\\', '/').split('/').dropLast(1)
            .filter { !onlyRom || isGeneric(it) }
        val archiveStem = archivePath.replace('\\', '/').substringAfterLast('/').stem()
        return resolve(primaryName, foldersBelowRoot(archivePath, sourceRoots) + archiveStem + inside)
    }

    /** Same for loose files; [path] is the absolute path of the main file. */
    fun forLooseFile(primaryName: String, path: String, sourceRoots: List<String>): String =
        resolve(primaryName, foldersBelowRoot(path, sourceRoots))

    /** @param parents surrounding names, outermost first. */
    private fun resolve(primaryName: String, parents: List<String>): String {
        val stem = primaryName.stem()
        if (!isGeneric(stem)) return stem
        val usable = parents.map { it.trim().trimEnd('.', ' ') }
            .filter { it.isNotEmpty() && !it.startsWith('.') && it.none(Char::isISOControl) }
        val index = usable.indexOfLast { !isGeneric(it) }
        if (index < 0) return stem

        // "Game/Disc 2/disc.gdi": the disc number must survive
        val base = usable[index]
        val disc = (listOf(stem) + usable.drop(index + 1).asReversed()).firstNotNullOfOrNull(::discNumberIn)
        return if (disc == null || discNumberIn(base) != null) base else "$base (Disc $disc)"
    }

    private fun foldersBelowRoot(path: String, sourceRoots: List<String>): List<String> {
        val file = File(path)
        val root = sourceRoots.map(::File)
            .filter { file.startsWith(it) }
            .maxByOrNull { it.path.length }
            ?: return emptyList()
        return file.relativeTo(root).invariantSeparatorsPath.split('/').dropLast(1)
    }

    private fun isGeneric(name: String): Boolean = GENERIC_NAME.matches(name.trim())

    private fun discNumberIn(name: String): Int? =
        DISC_NUMBER.find(name)?.groupValues?.get(1)?.toIntOrNull()

    private fun String.stem(): String = substringBeforeLast('.')

    /** `disc`, `Disc 1`, `(Disc 1 of 2)`, `game`, `track01`, `1`, ... */
    private val GENERIC_NAME = Regex(
        """[(\[]?(disc|disk|disque|cd|gd|gdi|cdi|game|track|image|rom|dump|dreamcast|dc)?""" +
            """[\s_-]*\d{0,2}(\s*of\s*\d{1,2})?[)\]]?""",
        RegexOption.IGNORE_CASE,
    )

    private val DISC_NUMBER =
        Regex("""(?<![a-z])(?:disc|disk|disque|cd|gd)[\s_-]*(\d{1,2})(?!\d)""", RegexOption.IGNORE_CASE)
}
