package dev.thor.rombutler.data.files

import dev.thor.rombutler.R
import dev.thor.rombutler.di.IoDispatcher
import dev.thor.rombutler.domain.detection.BiosDetector
import dev.thor.rombutler.domain.detection.DetectionEngine
import dev.thor.rombutler.domain.detection.RomFileGroup
import dev.thor.rombutler.domain.detection.RomFileGrouper
import dev.thor.rombutler.domain.library.M3uPlaylists
import dev.thor.rombutler.domain.detection.SystemRegistry
import dev.thor.rombutler.domain.library.VariantAdvisor
import dev.thor.rombutler.domain.model.Confidence
import dev.thor.rombutler.domain.model.DetectedRom
import dev.thor.rombutler.domain.repository.LibraryReport
import dev.thor.rombutler.domain.repository.LibraryRepository
import dev.thor.rombutler.domain.repository.ExactDuplicateReport
import dev.thor.rombutler.domain.repository.LibraryArchiveIssue
import dev.thor.rombutler.domain.repository.LibraryReferenceIssue
import dev.thor.rombutler.domain.repository.SettingsRepository
import dev.thor.rombutler.domain.repository.SystemStat
import dev.thor.rombutler.domain.text.UserFacingException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [LibraryRepository] on plain [java.io.File]: walks every known system
 * folder below the ROM base, counts ROMs per system and flags files whose
 * CERTAIN detection contradicts the folder they live in.
 *
 * Deliberately conservative: only CERTAIN detections are reported as
 * misplaced (a lone `.bin` in `roms/psx` is fine), and folder hints are
 * NOT used here — the current folder is exactly what is being questioned.
 */
@Singleton
class LibraryChecker @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val registry: SystemRegistry,
    private val engine: DetectionEngine,
    private val grouper: RomFileGrouper,
    private val biosDetector: BiosDetector,
    private val exactDuplicateFinder: ExactDuplicateFinder,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LibraryRepository {

    override suspend fun check(): LibraryReport = withContext(ioDispatcher) {
        val settings = settingsRepository.settings.first()
        val basePath = settings.romBasePath
            ?: throw UserFacingException(R.string.error_rom_folder_unset)
        val base = File(basePath)
        if (!base.isDirectory) throw UserFacingException(R.string.error_rom_folder_missing, basePath)

        // Effective folder name -> system (overrides win)
        val folderToSystem = registry.systems.associateBy { system ->
            (settings.folderOverrides[system.id] ?: system.esdeFolder).lowercase()
        }

        val stats = mutableListOf<SystemStat>()
        val misplaced = mutableListOf<DetectedRom>()
        val duplicates = mutableListOf<dev.thor.rombutler.domain.repository.DuplicateGroup>()
        val referenceIssues = mutableListOf<LibraryReferenceIssue>()
        val archiveIssues = mutableListOf<LibraryArchiveIssue>()

        for (dir in base.listFiles()?.filter { it.isDirectory }.orEmpty()) {
            val system = folderToSystem[dir.name.lowercase()] ?: continue
            val libraryFiles = mutableListOf<File>()
            collectLibraryFiles(dir, depth = 0, into = libraryFiles)
            val romFiles = libraryFiles.filter {
                (engine.isRomFileName(it.name) ||
                    (system.id in PACKED_ZIP_SYSTEMS && it.extension.equals("zip", true))) &&
                    !biosDetector.isBios(it.name)
            }
            referenceIssues += LibraryHealthInspector.inspectReferences(libraryFiles)
            if (system.id in PACKED_ZIP_SYSTEMS) {
                archiveIssues += LibraryHealthInspector.inspectPackedArchives(romFiles)
            }

            // Files of one game stay together everywhere below: they count once,
            // are no variants of each other and move as a unit.
            val games = groupGames(romFiles, libraryFiles)

            stats += SystemStat(
                systemId = system.id,
                displayName = system.displayName,
                romCount = games.size,
                totalBytes = games.sumOf { game -> game.files.sumOf { it.length() } },
            )

            // 1G1R view: same normalized title more than once in one system
            games
                .groupBy { variantTitle(it.primary, systemDir = dir, perGameFolder = system.gameSubfolder) }
                .filterValues { it.size > 1 && it.first().primary.extension.lowercase() != "bin" }
                .forEach { (title, sameTitle) ->
                    val variants = sameTitle.map { game ->
                        val folder = game.primary.parentFile
                        if (system.gameSubfolder && folder != dir) {
                            "${folder?.name}/${game.primary.name}"
                        } else {
                            game.primary.name
                        }
                    }.sorted()
                    val locale = Locale.getDefault()
                    duplicates += dev.thor.rombutler.domain.repository.DuplicateGroup(
                        title = title,
                        systemName = system.displayName,
                        variants = variants,
                        recommendation = VariantAdvisor.recommend(
                            variants = variants,
                            localeLanguage = locale.language,
                            localeCountry = locale.country,
                        ),
                    )
                }

            // Question only games with a CERTAIN detection that disagrees.
            for (game in games) {
                val detection = detect(game.primary)
                if (detection.confidence == Confidence.CERTAIN &&
                    detection.system != null &&
                    detection.system.id != system.id
                ) {
                    misplaced += DetectedRom(
                        group = game.group,
                        memberEntryPaths = game.files.map { it.absolutePath },
                        detection = detection,
                        totalSizeBytes = game.files.sumOf { it.length() },
                    )
                }
            }
        }

        LibraryReport(
            totalRoms = stats.sumOf { it.romCount },
            totalBytes = stats.sumOf { it.totalBytes },
            stats = stats.sortedByDescending { it.totalBytes },
            misplaced = misplaced.sortedBy { it.group.primary.lowercase() },
            duplicates = duplicates.sortedBy { it.title },
            referenceIssues = referenceIssues,
            archiveIssues = archiveIssues,
            biosHealth = LibraryHealthInspector.biosHealth(settings.biosFolderPath, biosDetector),
            datHealth = LibraryHealthInspector.datHealth(settings.datFolderPath),
            backupHealth = LibraryHealthInspector.backupHealth(
                romBase = base,
                backupPath = settings.backupTargetPath,
            ),
        )
    }

    override suspend fun findExactDuplicates(): ExactDuplicateReport = withContext(ioDispatcher) {
        val settings = settingsRepository.settings.first()
        val basePath = settings.romBasePath
            ?: throw UserFacingException(R.string.error_rom_folder_unset)
        val base = File(basePath)
        if (!base.isDirectory) throw UserFacingException(R.string.error_rom_folder_missing, basePath)

        val knownFolders = registry.systems.associateBy { system ->
            (settings.folderOverrides[system.id] ?: system.esdeFolder).lowercase()
        }
        val files = mutableListOf<File>()
        base.listFiles()
            .orEmpty()
            .filter { it.isDirectory && it.name.lowercase() in knownFolders.keys }
            .forEach { dir ->
                val system = knownFolders.getValue(dir.name.lowercase())
                val libraryFiles = mutableListOf<File>()
                collectLibraryFiles(dir, depth = 0, into = libraryFiles)
                files += libraryFiles.filter {
                    (engine.isRomFileName(it.name) ||
                        (system.id in PACKED_ZIP_SYSTEMS && it.extension.equals("zip", true))) &&
                        !biosDetector.isBios(it.name)
                }
            }
        exactDuplicateFinder.find(base, files)
    }

    /** One game of the library with all files that belong to it. */
    private class LibraryGame(val group: RomFileGroup, val primary: File, val files: List<File>)

    /**
     * Groups per directory with exact descriptor references. `.raw` tracks
     * are no ROMs of their own and only join in next to a `.gdi`.
     */
    private fun groupGames(romFiles: List<File>, libraryFiles: List<File>): List<LibraryGame> {
        val gdiDirs = romFiles.filter { it.extension.equals("gdi", true) }.mapTo(HashSet()) { it.parentFile }
        val rawTracks = if (gdiDirs.isEmpty()) {
            emptyList()
        } else {
            libraryFiles.filter { it.parentFile in gdiDirs && RomFileGrouper.isGdiTrackName(it.name) }
        }
        return (romFiles + rawTracks).distinct()
            .groupBy { it.parentFile }
            .flatMap { (_, dirFiles) ->
                val byName = dirFiles.associateBy { it.name }
                grouper.group(byName.keys.toList(), descriptorTexts(dirFiles))
                    .filterNot { RomFileGrouper.isGdiTrackName(it.primary) }
                    .map { group ->
                        LibraryGame(
                            group = group,
                            primary = byName.getValue(group.primary),
                            files = group.members.mapNotNull { byName[it] },
                        )
                    }
            }
    }

    private fun collectLibraryFiles(dir: File, depth: Int, into: MutableList<File>) {
        for (child in dir.listFiles().orEmpty()) {
            when {
                child.isDirectory && depth < MAX_DEPTH && !child.name.startsWith(".") ->
                    collectLibraryFiles(child, depth + 1, into)

                child.isFile && !child.name.startsWith(".") -> into += child
            }
        }
    }

    private fun descriptorTexts(files: List<File>): Map<String, String> = files
        .filter {
            it.extension.lowercase() in RomFileGrouper.DESCRIPTOR_EXTENSIONS &&
                it.length() <= MAX_DESCRIPTOR_BYTES
        }
        .mapNotNull { file -> runCatching { file.name to file.readText() }.getOrNull() }
        .toMap()

    /** Extension first, header only when needed — NO folder hint here. */
    private fun detect(file: File): dev.thor.rombutler.domain.model.DetectionResult {
        val byName = engine.detect(file.name)
        if (byName.confidence == Confidence.CERTAIN) return byName
        val maxBytes = minOf(DetectionEngine.MAX_HEADER_BYTES.toLong(), file.length()).toInt()
        val header = try {
            ByteArray(maxBytes).also { buffer -> file.inputStream().use { it.read(buffer) } }
        } catch (_: java.io.IOException) {
            return byName
        }
        val byMagic = engine.detect(file.name, header)
        return if (byMagic.confidence.ordinal < byName.confidence.ordinal) byMagic else byName
    }

    companion object {
        private const val MAX_DEPTH = 2 // system folder + per-game subfolders
        private const val MAX_DESCRIPTOR_BYTES = 64L * 1024
        private val PACKED_ZIP_SYSTEMS = setOf("arcade", "neogeo")

        /**
         * Title that variants of one game share. Different discs of a game are
         * no variants. With one folder per game the folder carries the title,
         * because the file itself is often just called `disc.gdi`.
         */
        internal fun variantTitle(primary: File, systemDir: File, perGameFolder: Boolean): String {
            val folder = primary.parentFile
            val name = if (perGameFolder && folder != null && folder != systemDir) {
                "${folder.name}.${primary.extension}"
            } else {
                primary.name
            }
            val title = normalizeTitle(name)
            val disc = M3uPlaylists.discNumberOf(name) ?: return title
            return "$title (disc $disc)"
        }

        private val TAG_GROUPS = Regex("""[(\[][^)\]]*[)\]]""")
        private val MULTI_SPACE = Regex("""\s+""")

        /**
         * Normalized game title per No-Intro naming: extension and all
         * `(...)`/`[...]` tag groups stripped, whitespace collapsed,
         * lowercase — "Game (Europe) (Rev 1).gba" == "Game (USA).gba".
         */
        fun normalizeTitle(fileName: String): String = fileName
            .substringBeforeLast('.')
            .replace(TAG_GROUPS, " ")
            .replace(MULTI_SPACE, " ")
            .trim()
            .lowercase()
    }
}
