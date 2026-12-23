package dev.thor.rombutler.data.files

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ArchiveTrashTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun archive(content: String) =
        File(tempFolder.root, "game.zip").apply { writeText(content) }

    @Test
    fun `retention counts from trashing, not from the download date`() {
        val file = archive("rom").apply { setLastModified(now - 30 * day) }
        assertThat(ArchiveTrash.put(file, now)).isTrue()
        assertThat(file.exists()).isFalse()

        ArchiveTrash.purge(tempFolder.root, now + 6 * day)
        assertThat(ArchiveTrash.candidatesFor(file)).hasSize(1)

        ArchiveTrash.purge(tempFolder.root, now + 8 * day)
        assertThat(ArchiveTrash.candidatesFor(file)).isEmpty()
    }

    @Test
    fun `archives with the same name never replace each other`() {
        val file = archive("first")
        assertThat(ArchiveTrash.put(file, now)).isTrue()
        archive("second")
        assertThat(ArchiveTrash.put(file, now)).isTrue() // even in the same millisecond

        assertThat(ArchiveTrash.candidatesFor(file).map { it.readText() })
            .containsExactly("second", "first").inOrder()
    }

    @Test
    fun `failed move leaves no empty slot behind`() {
        assertThat(ArchiveTrash.put(File(tempFolder.root, "missing.zip"), now)).isFalse()
        assertThat(File(tempFolder.root, ArchiveTrash.DIR_NAME).listFiles()).isEmpty()
    }

    @Test
    fun `files trashed by older versions are still found and purged`() {
        val root = File(tempFolder.root, ArchiveTrash.DIR_NAME).apply { mkdirs() }
        val legacy = File(root, "game.zip").apply { writeText("old"); setLastModified(now) }

        ArchiveTrash.purge(tempFolder.root, now + 6 * day)
        assertThat(ArchiveTrash.candidatesFor(File(tempFolder.root, "game.zip"))).containsExactly(legacy)
        ArchiveTrash.purge(tempFolder.root, now + 8 * day)
        assertThat(legacy.exists()).isFalse()
    }
}
