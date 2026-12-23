package dev.thor.rombutler.data.archive

import dev.thor.rombutler.R
import dev.thor.rombutler.di.IoDispatcher
import dev.thor.rombutler.domain.detection.BiosDetector
import dev.thor.rombutler.domain.detection.DetectionEngine
import dev.thor.rombutler.domain.detection.RomFileGrouper
import dev.thor.rombutler.domain.model.ArchiveAnalysis
import dev.thor.rombutler.domain.model.ArchiveMember
import dev.thor.rombutler.domain.model.ArchiveType
import dev.thor.rombutler.domain.model.Confidence
import dev.thor.rombutler.domain.model.DetectedRom
import dev.thor.rombutler.domain.model.RomArchive
import dev.thor.rombutler.domain.repository.ArchiveAnalyzer
import dev.thor.rombutler.domain.text.UserFacingException
import dev.thor.rombutler.domain.text.UserTexts
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runInterruptible
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [ArchiveAnalyzer] built on Commons Compress / junrar.
 *
 * Reads as little as possible:
 * 1. entry list (archive directory only),
 * 2. text of small `.cue`/`.m3u`/`.gdi` entries for exact grouping,
 * 3. a magic-byte header prefix — only for entries whose extension is
 *    ambiguous and only up to [DetectionEngine.MAX_HEADER_BYTES].
 */
@Singleton
class CommonsArchiveAnalyzer @Inject constructor(
    private val sourceFactory: ArchiveEntrySourceFactory,
    private val grouper: RomFileGrouper,
    private val engine: DetectionEngine,
    private val biosDetector: BiosDetector,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val texts: UserTexts,
) : ArchiveAnalyzer {

    // runInterruptible: on timeout/rescan the blocked read is interrupted
    // instead of lingering in the background and piling up threads/memory.
    override suspend fun analyze(archive: RomArchive): ArchiveAnalysis =
        runInterruptible(ioDispatcher) {
            // LZMA/Deflate decoding is CPU heavy; at normal priority it can
            // starve the UI thread on handhelds and make the app look frozen.
            runCatching {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            }
            try {
                analyzeBlocking(archive)
            } finally {
                runCatching {
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT)
                }
            }
        }

    private fun analyzeBlocking(archive: RomArchive): ArchiveAnalysis {
        if (!archive.type.supported) {
            return ArchiveAnalysis.Unsupported(archive)
        }
        val file = File(archive.path)
        val source = sourceFactory.forType(archive.type)

        return try {
            val entries = source.listEntries(file)

            // BIOS/firmware files are not games — keep them out of review.
            val (biosEntries, gameCandidates) = entries.partition { biosDetector.isBios(it.path) }
            // `.raw` is a game track only when a .gdi sits in the same folder.
            val gdiDirectories = gameCandidates
                .groupBy { it.path.entryDirectory() }
                .filterValues { inDir -> RomFileGrouper.hasGdiSheet(inDir.map { it.path }) }
                .keys
            val (romEntries, otherEntries) = gameCandidates.partition {
                engine.isRomFileName(it.path) ||
                    (RomFileGrouper.isGdiTrackName(it.path) && it.path.entryDirectory() in gdiDirectories)
            }

            // Extensions nobody claims — surfaced when nothing is detected.
            val otherExtensions = otherEntries
                .map { it.path.substringAfterLast('.', "").lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()

            // Name-based detection first; collect everything that needs
            // bytes from the archive (cue/m3u texts + magic-byte headers).
            // Folder hint: directory inside the archive first, then the folder
            // the archive itself lives in ("MD/", "SFC/", ...) as fallback.
            val outerHint = file.parentFile?.name?.takeIf { it.isNotEmpty() }
            val nameDetections = romEntries.associate { entry ->
                val hint = entry.path.entryDirectory().substringAfterLast('/')
                    .takeIf { it.isNotEmpty() } ?: outerHint
                entry.path to engine.detect(entry.path.entryFileName(), folderHint = hint)
            }
            val prefixRequests = buildMap {
                for (entry in romEntries) {
                    when {
                        entry.path.isDescriptor() &&
                            entry.sizeBytes in 1..MAX_TEXT_BYTES ->
                            put(entry.path, entry.sizeBytes.toInt())

                        nameDetections.getValue(entry.path).confidence != Confidence.CERTAIN ->
                            put(
                                entry.path,
                                minOf(
                                    DetectionEngine.MAX_HEADER_BYTES.toLong(),
                                    entry.sizeBytes.takeIf { it > 0 }
                                        ?: DetectionEngine.MAX_HEADER_BYTES.toLong(),
                                ).toInt(),
                            )
                    }
                }
            }
            // ONE pass over the archive — solid 7z blocks are decompressed
            // exactly once instead of once per ambiguous entry.
            val prefixes = source.readEntryPrefixes(file, prefixRequests)

            // Group per archive-internal directory: two discs in different
            // subfolders must not be merged, and equal file names in
            // different folders must not collide.
            val roms = romEntries
                .groupBy { it.path.entryDirectory() }
                .flatMap { (_, dirEntries) ->
                    val byName = dirEntries.associateBy { it.path.entryFileName() }

                    // Small text files steer grouping (exact cue/m3u/gdi references).
                    val textContents = dirEntries
                        .filter { it.path.isDescriptor() }
                        .mapNotNull { entry ->
                            prefixes[entry.path]
                                ?.let { entry.path.entryFileName() to it.decodeToString() }
                        }
                        .toMap()

                    grouper.group(byName.keys.toList(), textContents).map { group ->
                        val primaryEntry = byName.getValue(group.primary)
                        val detection = resolveDetection(
                            byName = nameDetections.getValue(primaryEntry.path),
                            entry = primaryEntry,
                            prefixes = prefixes,
                            outerHint = outerHint,
                        )
                        DetectedRom(
                            group = group,
                            memberEntryPaths = group.members.mapNotNull { byName[it]?.path },
                            detection = detection,
                            totalSizeBytes = group.members.sumOf {
                                byName[it]?.sizeBytes ?: 0L
                            },
                        )
                    }
                }
                .sortedBy { it.group.primary.lowercase() }

            // Arcade sets are full of `.bin`/`.rom` chip dumps. Splitting them would
            // destroy the set, so such an archive is offered as one item instead.
            val keepWhole = archive.type == ArchiveType.ZIP && looksLikeChipSet(roms, otherExtensions)
            val separateRoms = if (keepWhole) emptyList() else roms

            ArchiveAnalysis.Success(
                archive = archive,
                roms = separateRoms,
                ignoredBiosCount = biosEntries.size,
                otherExtensions = if (keepWhole) {
                    (otherExtensions + CHIP_DUMP_EXTENSIONS.filter { chip ->
                        romEntries.any { it.path.substringAfterLast('.', "").equals(chip, true) }
                    }).sorted()
                } else {
                    otherExtensions
                },
                fallbackMembers = if (separateRoms.isEmpty()) {
                    gameCandidates.map { ArchiveMember(it.path, it.sizeBytes) }
                } else {
                    emptyList()
                },
            )
        } catch (e: Throwable) {
            // Throwable, not Exception: a large/solid 7z can exhaust memory
            // while a header prefix is decompressed. That is an *Error*, not
            // an Exception — letting it escape crashed the whole scan on
            // big folders. Report the archive as failed instead.
            ArchiveAnalysis.Failed(archive, e.toUserMessage())
        }
    }

    /**
     * Nothing but unidentified chip dumps, and either several of them or
     * further files that are no documentation: typical for MAME/FBNeo sets.
     */
    private fun looksLikeChipSet(roms: List<DetectedRom>, otherExtensions: List<String>): Boolean =
        roms.isNotEmpty() &&
            roms.all {
                it.detection.confidence == Confidence.UNKNOWN &&
                    it.group.primary.substringAfterLast('.', "").lowercase() in CHIP_DUMP_EXTENSIONS
            } &&
            (roms.size > 1 || otherExtensions.any { it !in DOCUMENTATION_EXTENSIONS })

    /** Maps library throwables to actionable messages. */
    private fun Throwable.toUserMessage(): String {
        val name = javaClass.simpleName
        return when {
            this is OutOfMemoryError -> texts.get(R.string.error_analysis_memory)

            this is org.apache.commons.compress.MemoryLimitException ->
                texts.get(R.string.error_seven_zip_memory, memoryNeededInKb / 1024)

            this is org.apache.commons.compress.PasswordRequiredException ||
                "Encrypted" in name || "Password" in name ->
                texts.get(R.string.error_archive_password)

            this is UserFacingException -> texts.describe(this)

            else -> message ?: name
        }
    }

    /**
     * Detects by name first; reads the entry's header only when that could
     * actually improve the result (ambiguous extension with magic rules).
     */
    /** Upgrades a name-based detection with a pre-fetched header prefix. */
    private fun resolveDetection(
        byName: dev.thor.rombutler.domain.model.DetectionResult,
        entry: ArchiveEntry,
        prefixes: Map<String, ByteArray>,
        outerHint: String?,
    ): dev.thor.rombutler.domain.model.DetectionResult {
        if (byName.confidence == Confidence.CERTAIN) return byName
        val header = prefixes[entry.path] ?: return byName
        val folderHint = entry.path.entryDirectory().substringAfterLast('/')
            .takeIf { it.isNotEmpty() } ?: outerHint
        val byMagic = engine.detect(entry.path.entryFileName(), header, folderHint)

        // Keep the better of the two (magic can only upgrade, not downgrade).
        return if (byMagic.confidence.ordinal < byName.confidence.ordinal) byMagic else byName
    }

    companion object {
        /** Upper bound for cue/m3u text entries — larger files are no sheets. */
        private const val MAX_TEXT_BYTES = 64L * 1024

        private val CHIP_DUMP_EXTENSIONS = setOf("bin", "rom")
        private val DOCUMENTATION_EXTENSIONS =
            setOf("txt", "nfo", "diz", "sfv", "jpg", "jpeg", "png", "pdf", "htm", "html", "url", "xml")

        private fun String.entryFileName(): String =
            replace('\\', '/').substringAfterLast('/')

        private fun String.entryDirectory(): String =
            replace('\\', '/').substringBeforeLast('/', missingDelimiterValue = "")

        private fun String.isDescriptor(): Boolean =
            substringAfterLast('.', "").lowercase() in RomFileGrouper.DESCRIPTOR_EXTENSIONS
    }
}
