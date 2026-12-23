package dev.thor.rombutler.data.files

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.domain.model.AppSettings
import dev.thor.rombutler.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.reflect.Proxy

class FileArchiveScannerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun settings(value: AppSettings): SettingsRepository = Proxy.newProxyInstance(
        SettingsRepository::class.java.classLoader,
        arrayOf(SettingsRepository::class.java),
    ) { _, method, _ ->
        if (method.name == "getSettings") flowOf(value) else error("Unexpected call: ${method.name}")
    } as SettingsRepository

    @Test
    fun `scan empties old trash in subfolders and lists no trashed archive`() = runTest {
        val zip = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0, 0, 0, 0)
        val now = System.currentTimeMillis()
        val folders = listOf("", "gba", "a/b/c").map { File(temp.root, it).apply { mkdirs() } }
        for (dir in folders) {
            File(dir, "old.zip").run { writeBytes(zip); ArchiveTrash.put(this, now - ArchiveTrash.RETENTION_MILLIS - 1) }
            File(dir, "new.zip").run { writeBytes(zip); ArchiveTrash.put(this, now) }
            File(dir, "kept.zip").writeBytes(zip)
        }

        val found = FileArchiveScanner(
            settings(AppSettings(downloadPath = temp.root.path)),
            StandardTestDispatcher(testScheduler),
        ).scanForArchives()

        assertThat(found.map { it.fileName }).containsExactly("kept.zip", "kept.zip", "kept.zip")
        for (dir in folders) {
            assertThat(ArchiveTrash.index(dir).keys).containsExactly("new.zip")
        }
    }
}
