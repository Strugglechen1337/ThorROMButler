package dev.thor.rombutler.domain.detection

import javax.inject.Inject
import javax.inject.Singleton

/**
 * A set of files that belong to one game and must be moved together,
 * e.g. `game.cue` + `game.bin` or an `.m3u` playlist with its discs.
 *
 * @property primary the file that drives detection and naming
 *   (`.m3u` > `.gdi` > `.cue` > the file itself).
 * @property members all files of the group including [primary].
 */
data class RomFileGroup(
    val primary: String,
    val members: List<String>,
)

/**
 * Groups multi-file ROMs so scanner and mover treat them as one unit.
 *
 * Grouping rules (in priority order):
 * 1. `.m3u` playlists claim every file they reference (content provided)
 *    plus, as fallback, all `.cue`/`.chd` files sharing their base name.
 * 2. `.gdi` sheets (Dreamcast) claim the `.bin`/`.raw` tracks they reference,
 *    plus a `.cue` describing the same tracks.
 * 3. `.cue` sheets claim the `.bin` tracks they reference (content
 *    provided) or, as fallback, all `.bin` files sharing their base name.
 * 4. Everything else forms a single-file group.
 */
@Singleton
class RomFileGrouper @Inject constructor() {

    /**
     * @param fileNames plain file names (no paths) of one folder/archive.
     * @param textContents optional contents of small text-based files
     *   ([DESCRIPTOR_EXTENSIONS]), keyed by file name — enables exact reference
     *   resolution instead of the base-name heuristic.
     */
    fun group(
        fileNames: List<String>,
        textContents: Map<String, String> = emptyMap(),
    ): List<RomFileGroup> {
        val remaining = fileNames.toMutableList()
        val groups = mutableListOf<RomFileGroup>()

        // Pass 1: m3u playlists
        for (m3u in fileNames.filter { it.hasExtension("m3u") }) {
            if (m3u !in remaining) continue
            val referenced = textContents[m3u]
                ?.let(::parsePlaylistReferences)
                ?.mapNotNull { ref -> remaining.findByNameIgnoreCase(ref) }
                .orEmpty()
                .ifEmpty {
                    remaining.filter {
                        it != m3u && it.baseName() == m3u.baseName() &&
                            (it.hasExtension("cue") || it.hasExtension("chd") ||
                                it.hasExtension("bin") || it.hasExtension("gdi"))
                    }
                }
            // Pull in the tracks of referenced cue/gdi sheets as well
            val withTracks = referenced + referenced.flatMap { sheet ->
                when {
                    sheet.hasExtension("cue") -> cueMembers(sheet, remaining, textContents)
                    sheet.hasExtension("gdi") -> gdiMembers(sheet, remaining, textContents)
                    else -> emptyList()
                }
            }
            val members = (listOf(m3u) + withTracks).distinct()
            groups += RomFileGroup(primary = m3u, members = members)
            remaining.removeAll(members)
        }

        // Pass 2: gdi sheets — before cue, because some dumps ship both
        for (gdi in fileNames.filter { it.hasExtension("gdi") }) {
            if (gdi !in remaining) continue
            val tracks = gdiMembers(gdi, remaining, textContents)
            val sameTracksCues = remaining.filter { it.hasExtension("cue") }.filter { cue ->
                val cueTracks = cueMembers(cue, remaining, textContents)
                cueTracks.isNotEmpty() && tracks.containsAll(cueTracks)
            }
            val members = (listOf(gdi) + tracks + sameTracksCues).distinct()
            groups += RomFileGroup(primary = gdi, members = members)
            remaining.removeAll(members)
        }

        // Pass 3: cue sheets
        for (cue in fileNames.filter { it.hasExtension("cue") }) {
            if (cue !in remaining) continue
            val members = (listOf(cue) + cueMembers(cue, remaining, textContents)).distinct()
            groups += RomFileGroup(primary = cue, members = members)
            remaining.removeAll(members)
        }

        // Pass 4: everything else stands alone
        for (file in remaining) {
            groups += RomFileGroup(primary = file, members = listOf(file))
        }
        return groups
    }

    /** Bin tracks belonging to [cue]: referenced in content, else same stem. */
    private fun cueMembers(
        cue: String,
        pool: List<String>,
        textContents: Map<String, String>,
    ): List<String> {
        val referenced = textContents[cue]
            ?.let(::parseCueReferences)
            ?.mapNotNull { ref -> pool.findByNameIgnoreCase(ref) }
            .orEmpty()
        if (referenced.isNotEmpty()) return referenced
        return pool.filter { it != cue && it.hasExtension("bin") && it.baseName() == cue.baseName() }
    }

    /** Tracks belonging to [gdi]: referenced in content, else by name. */
    private fun gdiMembers(
        gdi: String,
        pool: List<String>,
        textContents: Map<String, String>,
    ): List<String> {
        val referenced = textContents[gdi]
            ?.let(::parseGdiReferences)
            ?.mapNotNull { ref -> pool.findByNameIgnoreCase(ref) }
            .orEmpty()
        if (referenced.isNotEmpty()) return referenced
        val tracks = pool.filter { it.hasExtension("bin") || it.hasExtension(GDI_TRACK_EXTENSION) }
        val sameStem = tracks.filter { it.startsWith(gdi.baseName(), ignoreCase = true) }
        val onlyGdi = pool.count { it.hasExtension("gdi") } == 1
        return if (sameStem.isEmpty() && onlyGdi) {
            tracks.filter { GENERIC_TRACK_NAME.containsMatchIn(it) }
        } else {
            sameStem
        }
    }

    companion object {
        /** Small text files listing the other files of a game. */
        val DESCRIPTOR_EXTENSIONS = setOf("cue", "m3u", "gdi")

        /**
         * Dreamcast audio tracks. The extension alone says nothing (camera
         * images use it too), so it only counts next to a `.gdi`.
         */
        private const val GDI_TRACK_EXTENSION = "raw"

        private val GENERIC_TRACK_NAME = Regex("""^track\s*\d+""", RegexOption.IGNORE_CASE)

        /** `<track> <lba> <type> <sector size> <file> <offset>` */
        private val GDI_TRACK_LINE =
            Regex("""^\d+\s+\d+\s+\d+\s+\d+\s+(?:"([^"]+)"|(.+?))\s+-?\d+$""")

        /** File names referenced by the track lines of a gdi sheet. */
        fun parseGdiReferences(gdiContent: String): List<String> =
            gdiContent.lineSequence()
                .mapNotNull { GDI_TRACK_LINE.find(it.trim()) }
                .map { match -> match.groupValues[1].ifEmpty { match.groupValues[2] }.trim() }
                .toList()

        /** References of any descriptor file, chosen by [extension]. */
        fun parseReferences(extension: String, content: String): List<String> =
            when (extension.lowercase()) {
                "m3u" -> parsePlaylistReferences(content)
                "cue" -> parseCueReferences(content)
                "gdi" -> parseGdiReferences(content)
                else -> emptyList()
            }

        /** Whether a folder with [fileNames] can contain `.raw` game tracks. */
        fun hasGdiSheet(fileNames: Iterable<String>): Boolean =
            fileNames.any { it.hasExtension("gdi") }

        fun isGdiTrackName(fileName: String): Boolean = fileName.hasExtension(GDI_TRACK_EXTENSION)

        private val CUE_FILE_LINE = Regex(
            pattern = """^\s*FILE\s+(?:"([^"]+)"|(\S+))""",
            options = setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
        )

        /** File names referenced by `FILE "..."` lines of a cue sheet. */
        fun parseCueReferences(cueContent: String): List<String> =
            CUE_FILE_LINE.findAll(cueContent)
                .map { match ->
                    (match.groupValues[1].ifEmpty { match.groupValues[2] }).trim()
                }
                .toList()

        /** Non-comment, non-blank lines of an m3u playlist. */
        fun parsePlaylistReferences(m3uContent: String): List<String> =
            m3uContent.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .toList()

        private fun String.hasExtension(ext: String): Boolean =
            substringAfterLast('.', "").equals(ext, ignoreCase = true)

        private fun String.baseName(): String = substringBeforeLast('.')

        /** Case-insensitive lookup, tolerating path prefixes in references. */
        private fun List<String>.findByNameIgnoreCase(reference: String): String? {
            val refName = reference.replace('\\', '/').substringAfterLast('/')
            return find { it.equals(refName, ignoreCase = true) }
        }
    }
}
