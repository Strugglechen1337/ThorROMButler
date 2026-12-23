package dev.thor.rombutler.ui.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.thor.rombutler.domain.model.LogEntry
import dev.thor.rombutler.domain.repository.LogRepository
import dev.thor.rombutler.extraction.ExtractionManager
import dev.thor.rombutler.extraction.ExtractionRunState
import dev.thor.rombutler.extraction.UndoProgress
import dev.thor.rombutler.extraction.UndoRunner
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LogViewModel @Inject constructor(
    private val logRepository: LogRepository,
    private val undoRunner: UndoRunner,
    extractionManager: ExtractionManager,
) : ViewModel() {

    /** Log entries, newest first. */
    val entries: StateFlow<List<LogEntry>> = logRepository.entries
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** Progress of a running undo, else `null`. */
    val undoState: StateFlow<UndoProgress?> = undoRunner.progress

    /** Sorting and reverting at the same time would get in each other's way. */
    val undoEnabled: StateFlow<Boolean> =
        combine(extractionManager.state, undoRunner.progress) { run, undo ->
            run !is ExtractionRunState.Running && undo == null
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    /**
     * Reverts a sort action: extracted files are deleted (archive still
     * present), moved files go back. Outcome is logged either way.
     */
    fun undo(entry: LogEntry) {
        if (undoEnabled.value) undoRunner.undo(listOf(entry))
    }

    /** Reverts everything of one sorting run that is not reverted yet. */
    fun undoRun(runId: Long) {
        if (undoEnabled.value) undoRunner.undo(entries.value.filter { it.runId == runId })
    }

    fun cancelUndo() = undoRunner.cancel()

    fun clearLog() {
        viewModelScope.launch { logRepository.clear() }
    }
}
