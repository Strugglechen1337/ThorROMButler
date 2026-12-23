package dev.thor.rombutler.extraction

import dev.thor.rombutler.R
import dev.thor.rombutler.data.files.UndoManager
import dev.thor.rombutler.di.IoDispatcher
import dev.thor.rombutler.domain.model.LogEntry
import dev.thor.rombutler.domain.model.LogLevel
import dev.thor.rombutler.domain.repository.LogRepository
import dev.thor.rombutler.domain.text.UserTexts
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Live progress of an undo. */
data class UndoProgress(val done: Int, val total: Int)

/**
 * Reverts log entries in an application-scoped coroutine. Leaving the log
 * screen must not stop halfway: the files would be back while the entry still
 * claims the opposite.
 */
@Singleton
class UndoRunner @Inject constructor(
    private val undoManager: UndoManager,
    private val logRepository: LogRepository,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
    private val texts: UserTexts,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _progress = MutableStateFlow<UndoProgress?>(null)

    /** `null` while nothing is being reverted. */
    val progress: StateFlow<UndoProgress?> = _progress.asStateFlow()

    @Volatile
    private var stopRequested = false

    /**
     * Reverts [entries] in the given order (newest first) and logs the
     * outcome. No-op while another undo is active.
     */
    fun undo(entries: List<LogEntry>) {
        val open = entries.filter { it.undo != null && !it.undone }
        if (open.isEmpty() || !_progress.compareAndSet(null, UndoProgress(0, open.size))) return
        stopRequested = false
        scope.launch {
            try {
                val results = undoManager.undoAll(open.mapNotNull { it.undo }) { done ->
                    _progress.update { UndoProgress(done, open.size) }
                    !stopRequested
                }
                report(open, results)
            } finally {
                _progress.value = null
            }
        }
    }

    /** Stops after the current entry; what is already back stays back. */
    fun cancel() {
        stopRequested = true
    }

    private suspend fun report(entries: List<LogEntry>, results: List<Result<Unit>>) {
        val undone = entries.zip(results).filter { it.second.isSuccess }.map { it.first }
        val errors = results.mapNotNull { it.exceptionOrNull() }
        if (undone.isNotEmpty()) {
            logRepository.markUndone(undone)
            logRepository.append(
                LogLevel.INFO,
                if (entries.size == 1) {
                    texts.get(R.string.log_undo_done, undone.single().message)
                } else {
                    texts.plural(R.plurals.log_run_undone, undone.size, undone.size)
                },
            )
        }
        val reason = errors.firstOrNull()?.let(texts::describe) ?: return
        logRepository.append(
            LogLevel.ERROR,
            if (entries.size == 1) {
                texts.get(R.string.log_undo_failed, reason)
            } else {
                texts.plural(R.plurals.log_run_undo_failed, errors.size, errors.size, reason)
            },
        )
    }
}
