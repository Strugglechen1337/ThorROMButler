package dev.thor.rombutler.ui.log

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.domain.model.LogEntry
import dev.thor.rombutler.domain.model.LogLevel
import dev.thor.rombutler.domain.model.UndoInfo
import dev.thor.rombutler.domain.model.UndoKind
import org.junit.Test

class LogItemTest {

    private var clock = 0L

    private fun entry(runId: Long?, undo: Boolean = true, undone: Boolean = false) = LogEntry(
        timestampMillis = ++clock,
        level = LogLevel.SUCCESS,
        message = "x",
        undo = UndoInfo(UndoKind.MOVED, listOf("/a")).takeIf { undo },
        undone = undone,
        runId = runId,
    )

    @Test
    fun `run is headed above its newest entry`() {
        val other = entry(null)
        val trashed = entry(1, undo = false)
        val a = entry(1)
        val b = entry(1, undone = true)

        assertThat(buildLogItems(listOf(other, trashed, a, b))).containsExactly(
            LogItem.Entry(other),
            LogItem.Run(runId = 1, total = 2, open = 1),
            LogItem.Entry(trashed),
            LogItem.Entry(a),
            LogItem.Entry(b),
        ).inOrder()
    }

    @Test
    fun `single rom needs no head`() {
        val items = buildLogItems(listOf(entry(1, undo = false), entry(1)))
        assertThat(items.filterIsInstance<LogItem.Run>()).isEmpty()
    }

    @Test
    fun `keys are unique even for identical entries`() {
        val twin = entry(1)
        val keys = buildLogItems(listOf(twin, twin, entry(1))).map { it.key }
        assertThat(keys).containsNoDuplicates()
    }
}
