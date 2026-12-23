package dev.thor.rombutler.ui.log

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HistoryToggleOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.thor.rombutler.R
import dev.thor.rombutler.domain.model.LogEntry
import dev.thor.rombutler.domain.model.LogLevel
import dev.thor.rombutler.ui.components.IconButton
import dev.thor.rombutler.ui.components.TextButton
import dev.thor.rombutler.ui.components.focusList
import dev.thor.rombutler.ui.components.formatDateTime
import dev.thor.rombutler.ui.components.listBelow
import dev.thor.rombutler.ui.components.thorFocusable

/**
 * Persistent action log: what was moved where, what failed and why.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogScreen(
    onBack: () -> Unit,
    viewModel: LogViewModel = hiltViewModel(),
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val undoState by viewModel.undoState.collectAsStateWithLifecycle()
    val undoEnabled by viewModel.undoEnabled.collectAsStateWithLifecycle()
    val items = remember(entries) { buildLogItems(entries) }
    val listFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()

    // The outcome of a reverted run is logged at the top. The list keeps its
    // position when entries arrive, so the message would stay out of sight.
    val undoingRun = undoState?.let { it.total > 1 } == true
    var wasUndoingRun by remember { mutableStateOf(false) }
    LaunchedEffect(undoingRun) {
        if (wasUndoingRun && !undoingRun) listState.scrollToItem(0)
        wasUndoingRun = undoingRun
    }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmRunId by rememberSaveable { mutableStateOf<Long?>(null) }

    val confirmRun = items.firstOrNull { it is LogItem.Run && it.runId == confirmRunId } as? LogItem.Run
    if (confirmRun != null && confirmRun.open > 0) {
        AlertDialog(
            onDismissRequest = { confirmRunId = null },
            title = {
                Text(pluralStringResource(R.plurals.log_run_confirm_title, confirmRun.open, confirmRun.open))
            },
            text = { Text(stringResource(R.string.log_run_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRunId = null
                        viewModel.undoRun(confirmRun.runId)
                    },
                ) { Text(stringResource(R.string.log_undo)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRunId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    // Modal: nothing else may touch the files until everything is back.
    undoState?.takeIf { it.total > 1 }?.let { progress ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.log_run_undoing)) },
            text = {
                Column {
                    LinearProgressIndicator(
                        progress = { progress.done.toFloat() / progress.total },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("${progress.done} / ${progress.total}")
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::cancelUndo) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (confirmClear) {
        // The log also holds the undo data, so clearing it is final
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.log_clear_confirm_title)) },
            text = { Text(stringResource(R.string.log_clear_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        viewModel.clearLog()
                    },
                ) { Text(stringResource(R.string.log_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                modifier = Modifier.listBelow(listFocus.takeIf { entries.isNotEmpty() }),
                title = { Text(stringResource(R.string.log_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (entries.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, resources.getString(R.string.log_share_subject))
                                    putExtra(Intent.EXTRA_TEXT, entries.toShareText())
                                }
                                context.startActivity(
                                    Intent.createChooser(
                                        sendIntent,
                                        resources.getString(R.string.log_share),
                                    ),
                                )
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.log_share),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { confirmClear = true }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.log_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Filled.HistoryToggleOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.log_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().focusList(listFocus),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { it.key }) { item ->
                    when (item) {
                        is LogItem.Run ->
                            LogRunCard(item, undoEnabled, onUndo = { confirmRunId = item.runId })

                        is LogItem.Entry -> LogEntryCard(item.entry, undoEnabled, onUndo = viewModel::undo)
                    }
                }
            }
        }
    }
}

private fun List<LogEntry>.toShareText(): String =
    // An intent holds about 1 MB, a log with a very long run can exceed that
    take(MAX_SHARED_ENTRIES).asReversed().joinToString(separator = "\n") { entry ->
        "${formatDateTime(entry.timestampMillis)} [${entry.level}] ${entry.message}"
    }

private const val MAX_SHARED_ENTRIES = 500

/** Heads the entries of one sorting run and reverts all of them at once. */
@Composable
private fun LogRunCard(run: LogItem.Run, undoEnabled: Boolean, onUndo: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = pluralStringResource(R.plurals.log_run_title, run.total, run.total),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = formatDateTime(run.runId),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (run.open == 0) {
                Text(
                    text = stringResource(R.string.log_undone),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                TextButton(onClick = onUndo, enabled = undoEnabled) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(pluralStringResource(R.plurals.log_run_undo, run.open, run.open))
                }
            }
        }
    }
}

@Composable
private fun LogEntryCard(entry: LogEntry, undoEnabled: Boolean, onUndo: (LogEntry) -> Unit) {
    val (icon, tint) = when (entry.level) {
        LogLevel.SUCCESS -> Icons.Filled.CheckCircle to MaterialTheme.colorScheme.primary
        LogLevel.ERROR -> Icons.Filled.Error to MaterialTheme.colorScheme.error
        LogLevel.INFO -> Icons.Filled.Info to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .thorFocusable(MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    text = formatDateTime(entry.timestampMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (entry.undo != null) {
                    if (entry.undone) {
                        Text(
                            text = stringResource(R.string.log_undone),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        TextButton(onClick = { onUndo(entry) }, enabled = undoEnabled) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.log_undo))
                        }
                    }
                }
            }
        }
    }
}
