package dev.thor.rombutler.extraction

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.TestTexts
import dev.thor.rombutler.data.files.ArchiveTrash
import dev.thor.rombutler.data.files.UndoManager
import dev.thor.rombutler.domain.model.LogEntry
import dev.thor.rombutler.domain.model.LogLevel
import dev.thor.rombutler.domain.model.UndoInfo
import dev.thor.rombutler.domain.model.UndoKind
import dev.thor.rombutler.domain.repository.LogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Reverting a whole sorting run on real files. */
class UndoRunnerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private class FakeLog : LogRepository {
        override val entries = MutableStateFlow<List<LogEntry>>(emptyList())
        val messages = mutableListOf<Pair<LogLevel, String>>()
        val undone = mutableListOf<LogEntry>()
        override suspend fun append(level: LogLevel, message: String, undo: UndoInfo?, runId: Long?) {
            messages += level to message
        }

        override suspend fun markUndone(entries: List<LogEntry>) {
            undone += entries
        }

        override suspend fun clear() = Unit
    }

    /** A sorted ROM whose archive went to the trash (or is gone for good). */
    private fun sorted(name: String, keepArchive: Boolean = true): LogEntry {
        val downloads = File(temp.root, "dl").apply { mkdirs() }
        val archive = File(downloads, "$name.zip").apply { writeText("zip of $name") }
        val rom = File(temp.root, "roms/gba/$name.gba").apply { parentFile!!.mkdirs(); writeText(name) }
        val bytes = archive.length()
        if (keepArchive) ArchiveTrash.put(archive) else archive.delete()
        return LogEntry(
            timestampMillis = name.hashCode().toLong(),
            level = LogLevel.SUCCESS,
            message = name,
            undo = UndoInfo(
                UndoKind.EXTRACTED,
                createdFiles = listOf(rom.path),
                sourceArchivePath = archive.path,
                sourceArchiveBytes = bytes,
            ),
            runId = 1,
        )
    }

    private fun exists(path: String) = File(temp.root, path).isFile

    @Test
    fun `run is reverted and archives without a copy keep their rom`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val log = FakeLog()
        val runner = UndoRunner(UndoManager(dispatcher), log, dispatcher, TestTexts.German)
        val a = sorted("a")
        val lost = sorted("lost", keepArchive = false)
        val b = sorted("b")

        runner.undo(listOf(b, lost, a))
        assertThat(runner.progress.value).isEqualTo(UndoProgress(0, 3))
        advanceUntilIdle()

        assertThat(runner.progress.value).isNull()
        assertThat(log.undone).containsExactly(a, b)
        assertThat(exists("dl/a.zip") && exists("dl/b.zip")).isTrue()
        assertThat(exists("roms/gba/a.gba") || exists("roms/gba/b.gba")).isFalse()
        assertThat(exists("roms/gba/lost.gba")).isTrue()
        assertThat(log.messages[0]).isEqualTo(LogLevel.INFO to "2 ROMs zurückgenommen")
        assertThat(log.messages[1].first).isEqualTo(LogLevel.ERROR)
        assertThat(log.messages[1].second).contains("Quellarchiv existiert nicht mehr")
    }

    @Test
    fun `cancel keeps what is not reverted yet`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val log = FakeLog()
        val runner = UndoRunner(UndoManager(dispatcher), log, dispatcher, TestTexts.German)
        val entries = listOf(sorted("a"), sorted("b"))

        runner.undo(entries)
        runner.cancel()
        advanceUntilIdle()

        assertThat(log.undone).containsExactly(entries[0])
        assertThat(exists("roms/gba/b.gba")).isTrue()
        assertThat(runner.progress.value).isNull()
    }

    @Test
    fun `single entry keeps its own messages and nothing runs twice`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val log = FakeLog()
        val runner = UndoRunner(UndoManager(dispatcher), log, dispatcher, TestTexts.German)
        val a = sorted("a")

        runner.undo(listOf(a))
        runner.undo(listOf(a))
        advanceUntilIdle()
        runner.undo(listOf(a.copy(undone = true)))
        advanceUntilIdle()

        assertThat(log.messages).containsExactly(LogLevel.INFO to "Rückgängig gemacht: a")
    }
}
