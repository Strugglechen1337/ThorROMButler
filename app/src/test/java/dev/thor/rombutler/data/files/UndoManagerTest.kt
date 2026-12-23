package dev.thor.rombutler.data.files

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.domain.model.UndoInfo
import dev.thor.rombutler.domain.model.UndoKind
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UndoManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `extraction can be undone while source archive is in trash`() = runTest {
        val downloadDir = tempFolder.newFolder("downloads")
        val originalArchive = File(downloadDir, "game.zip")
        val trashDir = File(downloadDir, ".thor_trash").apply { mkdirs() }
        File(trashDir, originalArchive.name).writeBytes(byteArrayOf(1))
        val extracted = tempFolder.newFile("game.gba").apply { writeBytes(byteArrayOf(2)) }
        val manager = UndoManager(StandardTestDispatcher(testScheduler))

        val result = manager.undo(
            UndoInfo(
                kind = UndoKind.EXTRACTED,
                createdFiles = listOf(extracted.absolutePath),
                sourceArchivePath = originalArchive.absolutePath,
            ),
        )

        assertThat(result.isSuccess).isTrue()
        assertThat(extracted.exists()).isFalse()
    }

    @Test
    fun `undo removes a playlist that referenced the deleted discs`() = runTest {
        val downloadDir = tempFolder.newFolder("downloads")
        File(downloadDir, "game.zip").writeBytes(byteArrayOf(1)) // source still present
        val psxDir = tempFolder.newFolder("roms", "psx")
        val disc1 = File(psxDir, "Game (Disc 1).chd").apply { writeBytes(byteArrayOf(2)) }
        val disc2 = File(psxDir, "Game (Disc 2).chd").apply { writeBytes(byteArrayOf(3)) }
        val playlist = File(psxDir, "Game.m3u").apply {
            writeText("Game (Disc 1).chd\nGame (Disc 2).chd\n")
        }
        // An unrelated playlist in the same folder must survive.
        val otherPlaylist = File(psxDir, "Other.m3u").apply { writeText("Other (Disc 1).chd\n") }
        val manager = UndoManager(StandardTestDispatcher(testScheduler))

        val result = manager.undo(
            UndoInfo(
                kind = UndoKind.EXTRACTED,
                createdFiles = listOf(disc1.absolutePath, disc2.absolutePath),
                sourceArchivePath = File(downloadDir, "game.zip").absolutePath,
            ),
        )

        assertThat(result.isSuccess).isTrue()
        assertThat(disc1.exists()).isFalse()
        assertThat(disc2.exists()).isFalse()
        assertThat(playlist.exists()).isFalse() // dangling playlist removed
        assertThat(otherPlaylist.exists()).isTrue() // unrelated one kept
    }

    @Test
    fun `blocked move undo changes nothing and can be repeated`() = runTest {
        val downloads = tempFolder.newFolder("downloads")
        val target = tempFolder.newFolder("psx")
        val cue = File(target, "g.cue").apply { writeText("cue") }
        val bin = File(target, "g.bin").apply { writeText("bin") }
        val blocker = File(downloads, "g.bin").apply { writeText("other") }
        val info = UndoInfo(
            kind = UndoKind.MOVED,
            createdFiles = listOf(cue.path, bin.path),
            restoreTo = listOf(File(downloads, "g.cue").path, blocker.path),
        )
        val manager = UndoManager(StandardTestDispatcher(testScheduler))

        assertThat(manager.undo(info).isFailure).isTrue()
        assertThat(cue.isFile && bin.isFile).isTrue()
        assertThat(blocker.readText()).isEqualTo("other")

        blocker.delete()
        assertThat(manager.undo(info).isSuccess).isTrue()
        assertThat(File(downloads, "g.cue").readText()).isEqualTo("cue")
        assertThat(File(downloads, "g.bin").readText()).isEqualTo("bin")
    }

    @Test
    fun `half finished undo of an older version can be completed`() = runTest {
        val downloads = tempFolder.newFolder("downloads")
        val target = tempFolder.newFolder("psx")
        File(downloads, "g.cue").writeText("cue") // already back
        val bin = File(target, "g.bin").apply { writeText("bin") }

        val result = UndoManager(StandardTestDispatcher(testScheduler)).undo(
            UndoInfo(
                kind = UndoKind.MOVED,
                createdFiles = listOf(File(target, "g.cue").path, bin.path),
                restoreTo = listOf(File(downloads, "g.cue").path, File(downloads, "g.bin").path),
            ),
        )

        assertThat(result.isSuccess).isTrue()
        assertThat(File(downloads, "g.bin").readText()).isEqualTo("bin")
    }

    @Test
    fun `extraction undo does not mistake another archive of the same name`() = runTest {
        val downloads = tempFolder.newFolder("downloads")
        val archive = File(downloads, "game.zip").apply { writeBytes(ByteArray(5)) }
        ArchiveTrash.put(archive) // a different archive that happened to share the name
        val extracted = tempFolder.newFile("game.gba")
        fun info(bytes: Long) = UndoInfo(
            kind = UndoKind.EXTRACTED,
            createdFiles = listOf(extracted.path),
            sourceArchivePath = archive.path,
            sourceArchiveBytes = bytes,
        )
        val manager = UndoManager(StandardTestDispatcher(testScheduler))

        assertThat(manager.undo(info(bytes = 9)).isFailure).isTrue()
        assertThat(extracted.isFile).isTrue()
        assertThat(manager.undo(info(bytes = 5)).isSuccess).isTrue()
        assertThat(extracted.exists()).isFalse()
    }

    @Test
    fun `extraction undo brings the archive back from the trash`() = runTest {
        val downloads = tempFolder.newFolder()
        val archive = File(downloads, "duo.zip").apply { writeText("archive") }
        val roms = tempFolder.newFolder()
        val files = listOf("a.gba", "b.gba").map { File(roms, it).apply { writeText(it) } }
        assertThat(ArchiveTrash.put(archive)).isTrue()

        fun info(file: File) = UndoInfo(
            kind = UndoKind.EXTRACTED,
            createdFiles = listOf(file.absolutePath),
            sourceArchivePath = archive.absolutePath,
            sourceArchiveBytes = 7,
        )
        val manager = UndoManager(StandardTestDispatcher(testScheduler))

        // The trash is emptied after a few days, the archive must not stay there
        assertThat(manager.undo(info(files[0])).isSuccess).isTrue()
        assertThat(archive.readText()).isEqualTo("archive")
        assertThat(files.map { it.exists() }).containsExactly(false, true).inOrder()
        assertThat(File(downloads, ArchiveTrash.DIR_NAME).listFiles()).isEmpty()

        assertThat(manager.undo(info(files[1])).isSuccess).isTrue()
        assertThat(archive.isFile).isTrue()
    }

    @Test
    fun `restored archive never replaces a newer download`() = runTest {
        val downloads = tempFolder.newFolder()
        val archive = File(downloads, "game.zip").apply { writeText("old") }
        ArchiveTrash.put(archive)
        archive.writeText("another one")
        val rom = tempFolder.newFile("game.gba")

        val result = UndoManager(StandardTestDispatcher(testScheduler)).undo(
            UndoInfo(
                kind = UndoKind.EXTRACTED,
                createdFiles = listOf(rom.absolutePath),
                sourceArchivePath = archive.absolutePath,
                sourceArchiveBytes = 3,
            ),
        )

        assertThat(result.isSuccess).isTrue()
        assertThat(archive.readText()).isEqualTo("another one")
        assertThat(File(downloads, "game (1).zip").readText()).isEqualTo("old")
    }

    @Test
    fun `move undo removes only a folder the action created`() = runTest {
        val source = tempFolder.newFolder()
        val game = File(tempFolder.newFolder(), "Rez").apply { mkdirs() }
        val bios = tempFolder.newFolder()

        fun moved(dir: File, name: String, created: Boolean) = UndoInfo(
            kind = UndoKind.MOVED,
            createdFiles = listOf(File(dir, name).apply { writeText("x") }.absolutePath),
            restoreTo = listOf(File(source, name).absolutePath),
            createdDir = dir.absolutePath.takeIf { created },
        )
        val results = UndoManager(StandardTestDispatcher(testScheduler))
            .undoAll(listOf(moved(game, "disc.gdi", created = true), moved(bios, "bios.bin", created = false)))

        assertThat(results.all { it.isSuccess }).isTrue()
        assertThat(source.list()).asList().containsExactly("disc.gdi", "bios.bin")
        assertThat(game.exists()).isFalse()
        assertThat(bios.isDirectory).isTrue()
    }
}
