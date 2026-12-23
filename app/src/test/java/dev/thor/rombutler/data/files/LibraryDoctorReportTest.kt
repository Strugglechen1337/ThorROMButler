package dev.thor.rombutler.data.files

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.data.backup.BackupManifest
import dev.thor.rombutler.data.backup.LibraryBackup
import dev.thor.rombutler.domain.detection.BiosDetector
import dev.thor.rombutler.domain.detection.DetectionEngine
import dev.thor.rombutler.domain.detection.RomFileGrouper
import dev.thor.rombutler.domain.detection.SystemRegistry
import dev.thor.rombutler.domain.model.AppSettings
import dev.thor.rombutler.domain.repository.LibraryBackupState
import dev.thor.rombutler.domain.repository.LibraryReferenceType
import dev.thor.rombutler.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.reflect.Proxy

/** What the library doctor counts, compares and reports for real folders. */
class LibraryDoctorReportTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun settings(value: AppSettings): SettingsRepository = Proxy.newProxyInstance(
        SettingsRepository::class.java.classLoader,
        arrayOf(SettingsRepository::class.java),
    ) { _, method, _ ->
        if (method.name == "getSettings") flowOf(value) else error("unexpected ${method.name}")
    } as SettingsRepository

    private fun check(base: File, backup: File? = null) = runBlocking {
        val registry = SystemRegistry()
        LibraryChecker(
            settings(AppSettings(romBasePath = base.path, backupTargetPath = backup?.path)),
            registry, DetectionEngine(registry), RomFileGrouper(), BiosDetector(),
            ExactDuplicateFinder(Dispatchers.IO), Dispatchers.IO,
        ).check()
    }

    private fun write(base: File, path: String, content: String = "rom"): File =
        File(base, path).apply {
            parentFile!!.mkdirs()
            writeText(content)
        }

    @Test
    fun `discs of one game are no variants but regions of a disc are`() {
        val base = tempFolder.newFolder("roms")
        write(base, "psx/Saga (Europe) (Disc 1).chd")
        write(base, "psx/Saga (Europe) (Disc 2).chd")

        assertThat(check(base).duplicates).isEmpty()

        write(base, "psx/Saga (USA) (Disc 2).chd")

        assertThat(check(base).duplicates.single().variants)
            .containsExactly("Saga (Europe) (Disc 2).chd", "Saga (USA) (Disc 2).chd")
    }

    @Test
    fun `cue and bin count as one game`() {
        val base = tempFolder.newFolder("roms")
        write(base, "psx/Solo.cue", "FILE \"Solo.bin\" BINARY")
        write(base, "psx/Solo.bin")

        val report = check(base)

        assertThat(report.totalRoms).isEqualTo(1)
        assertThat(report.duplicates).isEmpty()
        assertThat(report.totalBytes).isEqualTo(File(base, "psx").listFiles()!!.sumOf { it.length() })
    }

    @Test
    fun `equally named gdi sheets of different games are no variants`() {
        val base = tempFolder.newFolder("roms")
        for (folder in listOf("Racer (Europe)", "Puzzle (Europe)", "Racer (USA)")) {
            write(base, "dreamcast/$folder/disc.gdi", "1\n1 0 4 2352 track01.bin 0\n")
            write(base, "dreamcast/$folder/track01.bin")
        }

        val report = check(base)

        assertThat(report.totalRoms).isEqualTo(3)
        assertThat(report.duplicates.single().variants)
            .containsExactly("Racer (Europe)/disc.gdi", "Racer (USA)/disc.gdi")
        assertThat(report.referenceIssues).isEmpty()
    }

    @Test
    fun `gdi with missing tracks is a problem`() {
        val base = tempFolder.newFolder("roms")
        write(base, "dreamcast/Game/Game.gdi", "2\n1 0 4 2352 track01.bin 0\n2 450 0 2352 track02.raw 0\n")
        write(base, "dreamcast/Game/track01.bin")

        val issue = check(base).referenceIssues.single()

        assertThat(issue.type).isEqualTo(LibraryReferenceType.GDI)
        assertThat(issue.missingReferences).containsExactly("track02.raw")
    }

    @Test
    fun `backup is outdated when a rom with an old date is missing in it`() {
        val base = tempFolder.newFolder("roms")
        val backup = tempFolder.newFolder("backup")
        write(base, "gba/first.gba")
        LibraryBackup.copy(base, backup, LibraryBackup.plan(base, backup))
        LibraryBackup.writeManifest(backup, BackupManifest(System.currentTimeMillis(), base.path, 1, 3))
        assertThat(check(base, backup).backupHealth.state).isEqualTo(LibraryBackupState.CURRENT)

        write(base, "gba/second.gba").setLastModified(1_600_000_000_000)

        assertThat(check(base, backup).backupHealth.state).isEqualTo(LibraryBackupState.OUTDATED)
    }
}
