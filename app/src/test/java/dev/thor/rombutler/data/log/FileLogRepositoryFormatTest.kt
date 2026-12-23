package dev.thor.rombutler.data.log

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.data.log.FileLogRepository.Companion.retained
import dev.thor.rombutler.data.log.FileLogRepository.Companion.toEntryOrNull
import dev.thor.rombutler.data.log.FileLogRepository.Companion.toLine
import dev.thor.rombutler.domain.model.LogEntry
import dev.thor.rombutler.domain.model.LogLevel
import dev.thor.rombutler.domain.model.UndoInfo
import dev.thor.rombutler.domain.model.UndoKind
import org.junit.Test

class FileLogRepositoryFormatTest {

    private fun entry(n: Int, runId: Long? = null) =
        LogEntry(n.toLong(), LogLevel.SUCCESS, "entry $n", runId = runId)

    @Test
    fun `entries survive a round trip`() {
        val undo = UndoInfo(
            kind = UndoKind.EXTRACTED,
            createdFiles = listOf("/roms/a.gba"),
            sourceArchivePath = "/dl/a.zip",
            sourceArchiveBytes = 5,
            createdDir = "/roms",
        )
        listOf(
            LogEntry(1, LogLevel.SUCCESS, "a\nb", undo, undone = true, runId = 7),
            LogEntry(2, LogLevel.INFO, "trashed", runId = 7),
            LogEntry(3, LogLevel.ERROR, "plain"),
        ).forEach { assertThat(it.toLine().toEntryOrNull()).isEqualTo(it) }
    }

    @Test
    fun `lines of older versions can still be read`() {
        assertThat("5\tINFO\told".toEntryOrNull()).isEqualTo(LogEntry(5, LogLevel.INFO, "old"))
        val v2 = "6\tSUCCESS\t0\t{\"kind\":\"MOVED\",\"created\":[\"/r/a\"],\"restore\":[\"/d/a\"]}\tmoved"
        assertThat(v2.toEntryOrNull()).isEqualTo(
            LogEntry(6, LogLevel.SUCCESS, "moved", UndoInfo(UndoKind.MOVED, listOf("/r/a"), listOf("/d/a"))),
        )
    }

    @Test
    fun `rotation keeps the latest run complete`() {
        val newer = (1..10).map { entry(it) }
        val latest = (1..900).map { entry(it, runId = 2) }
        val older = (1..900).map { entry(it, runId = 1) }
        assertThat(retained(newer + latest + older)).isEqualTo(newer + latest)
    }

    @Test
    fun `rotation caps everything else at 500 entries`() {
        assertThat(retained((1..900).map { entry(it) })).hasSize(500)
        assertThat(retained((1..20).map { entry(it, runId = 1) } + (1..900).map { entry(it) })).hasSize(500)
        assertThat(retained((1..20_000).map { entry(it, runId = 1) })).hasSize(10_000)
    }
}
