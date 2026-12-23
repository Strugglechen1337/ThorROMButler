package dev.thor.rombutler.data.files

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.domain.detection.BiosDetector
import dev.thor.rombutler.domain.detection.DetectionEngine
import dev.thor.rombutler.domain.detection.RomFileGrouper
import dev.thor.rombutler.domain.detection.SystemRegistry
import dev.thor.rombutler.domain.model.AppSettings
import dev.thor.rombutler.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.reflect.Proxy

/** Dreamcast GDI games outside of archives must keep all their tracks. */
class GdiLibraryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val registry = SystemRegistry()
    private val engine = DetectionEngine(registry)
    private val names = listOf("Game.gdi", "track01.bin", "track02.raw", "track03.bin")

    private fun settings(value: AppSettings): SettingsRepository = Proxy.newProxyInstance(
        SettingsRepository::class.java.classLoader,
        arrayOf(SettingsRepository::class.java),
    ) { _, method, _ ->
        if (method.name == "getSettings") flowOf(value) else error("unexpected ${method.name}")
    } as SettingsRepository

    private fun writeGame(dir: File) {
        dir.mkdirs()
        File(dir, names[0]).writeText(
            "3\n1 0 4 2352 track01.bin 0\n2 450 0 2352 track02.raw 0\n3 45000 4 2352 track03.bin 0\n",
        )
        names.drop(1).forEach { File(dir, it).writeText(it) }
    }

    @Test
    fun `loose gdi game is found as one unit`() = runBlocking<Unit> {
        val downloads = tempFolder.newFolder("downloads")
        writeGame(File(downloads, "Game"))
        File(downloads, "photo.raw").writeText("no game")

        val roms = LooseRomScanner(
            settings(AppSettings(downloadPath = downloads.path)),
            engine, RomFileGrouper(), BiosDetector(), Dispatchers.IO,
        ).scanAndDetect()

        assertThat(roms.single().group.members).containsExactlyElementsIn(names)
    }

    @Test
    fun `misplaced gdi game is reported with all tracks`() = runBlocking<Unit> {
        val base = tempFolder.newFolder("roms")
        writeGame(File(base, "psx/Game"))

        val report = LibraryChecker(
            settings(AppSettings(romBasePath = base.path)),
            registry, engine, RomFileGrouper(), BiosDetector(),
            ExactDuplicateFinder(Dispatchers.IO), Dispatchers.IO,
        ).check()

        val misplaced = report.misplaced.single()
        assertThat(misplaced.detection.system?.id).isEqualTo("dreamcast")
        assertThat(misplaced.memberEntryPaths.map { File(it).name }).containsExactlyElementsIn(names)
    }
}
