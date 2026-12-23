package dev.thor.rombutler.ui.log

import dev.thor.rombutler.domain.model.LogEntry

/** One row of the log screen. */
sealed interface LogItem {

    /** Unique and stable, also while new entries arrive at the top. */
    val key: String

    /**
     * Head of a sorting run.
     *
     * @property total revertible entries of the run.
     * @property open those not reverted yet.
     */
    data class Run(val runId: Long, val total: Int, val open: Int) : LogItem {
        override val key get() = "run-$runId"
    }

    data class Entry(val entry: LogEntry) : LogItem {
        override val key get() = "${entry.timestampMillis}-${entry.message.hashCode()}"
    }
}

/**
 * Puts a [LogItem.Run] above the newest entry of every run with at least two
 * revertible entries. A single ROM has its own undo button already.
 */
internal fun buildLogItems(entries: List<LogEntry>): List<LogItem> {
    val runs = entries.filter { it.runId != null && it.undo != null }
        .groupBy { it.runId }
        .filterValues { it.size > 1 }
    val headed = mutableSetOf<Long>()
    return buildList(entries.size + runs.size) {
        for (entry in entries) {
            val runId = entry.runId
            val revertible = runs[runId]
            if (runId != null && revertible != null && headed.add(runId)) {
                add(LogItem.Run(runId, total = revertible.size, open = revertible.count { !it.undone }))
            }
            add(LogItem.Entry(entry))
        }
    }.distinctBy { it.key }
}
