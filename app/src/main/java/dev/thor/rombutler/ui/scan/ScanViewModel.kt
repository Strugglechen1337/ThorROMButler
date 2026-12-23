package dev.thor.rombutler.ui.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.thor.rombutler.R
import dev.thor.rombutler.data.archive.AnalysisCache
import dev.thor.rombutler.data.files.IncomingFilesSignal
import dev.thor.rombutler.data.patch.PatchPair
import dev.thor.rombutler.data.patch.PatchScanner
import dev.thor.rombutler.data.update.UpdateAvailability
import dev.thor.rombutler.domain.model.ArchiveAnalysis
import dev.thor.rombutler.domain.model.ArchiveType
import dev.thor.rombutler.domain.model.Confidence
import dev.thor.rombutler.domain.model.DetectedRom
import dev.thor.rombutler.domain.model.RomArchive
import dev.thor.rombutler.domain.repository.ArchiveAnalyzer
import dev.thor.rombutler.domain.repository.ArchiveRepository
import dev.thor.rombutler.domain.repository.LooseRomRepository
import dev.thor.rombutler.domain.text.UserTexts
import dev.thor.rombutler.ui.review.ReviewSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One archive in the list plus its analysis progress.
 *
 * @property analysis `null` while the analysis is still running.
 */
data class ArchiveListItem(
    val archive: RomArchive,
    val analysis: ArchiveAnalysis? = null,
)

/**
 * UI state of the scan screen.
 */
sealed interface ScanUiState {
    /** Directory scan in progress. */
    data object Scanning : ScanUiState

    /** All-files permission was revoked after setup — scanning is impossible. */
    data object PermissionMissing : ScanUiState

    /** The folder scan itself failed (I/O or permission problem). */
    data class Failed(val message: String) : ScanUiState

    /** Scan finished without finding any archives or loose ROMs. */
    data object Empty : ScanUiState

    /** Archives and/or loose ROM files found; analyses stream in. */
    data class Found(
        val items: List<ArchiveListItem>,
        val looseRoms: List<DetectedRom> = emptyList(),
        val patches: List<PatchPair> = emptyList(),
        /** Path of the patch currently being applied, null when idle. */
        val applyingPatch: String? = null,
        /** User-facing message of the last failed patch attempt. */
        val patchError: String? = null,
        /** Loose BIOS/firmware files found in the scan folders. */
        val biosFiles: List<String> = emptyList(),
        /** True when a BIOS target folder is configured in settings. */
        val biosFolderSet: Boolean = false,
        /** True while BIOS files are being moved. */
        val movingBios: Boolean = false,
        /** True while the folders are walked again behind the visible list. */
        val refreshing: Boolean = false,
    ) : ScanUiState {
        /** All analyses finished? */
        val analysisComplete: Boolean get() = items.all { it.analysis != null }

        /** Review may start: the list is current and completely analyzed. */
        val readyForReview: Boolean get() = analysisComplete && !refreshing

        /** Games the review assigns without asking. */
        val certainCount: Int
            get() = reviewableRoms().count { it.detection.confidence == Confidence.CERTAIN }

        /** Entries of the review that need a decision, including whole archives. */
        val openCount: Int
            get() = reviewableRoms().count { it.detection.confidence != Confidence.CERTAIN } +
                items.count { item ->
                    val success = item.analysis as? ArchiveAnalysis.Success
                    success != null && success.roms.isEmpty() && success.fallbackMembers.isNotEmpty()
                }

        private fun reviewableRoms(): List<DetectedRom> =
            items.flatMap { (it.analysis as? ArchiveAnalysis.Success)?.roms.orEmpty() } + looseRoms

        /** Number of archives whose analysis already finished. */
        val analyzedCount: Int get() = items.count { it.analysis != null }

        /**
         * Anything to review? Unknown non-BIOS archive members can be assigned
         * manually and are extracted unless the user selects a packed system.
         */
        val hasReviewableRoms: Boolean
            get() = looseRoms.isNotEmpty() ||
                items.any { item ->
                    val success = item.analysis as? ArchiveAnalysis.Success
                    success != null &&
                        (success.roms.isNotEmpty() || success.fallbackMembers.isNotEmpty())
                }
    }
}

/** Results of the concurrent folder walks. */
private data class ScanResults(
    val archives: List<RomArchive>,
    val looseRoms: List<DetectedRom>,
    val patches: List<PatchPair>,
    val bios: dev.thor.rombutler.data.files.BiosScan,
)

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val archiveRepository: ArchiveRepository,
    private val archiveAnalyzer: ArchiveAnalyzer,
    private val looseRomRepository: LooseRomRepository,
    private val patchScanner: PatchScanner,
    private val biosSorter: dev.thor.rombutler.data.files.BiosSorter,
    private val reviewSession: ReviewSession,
    private val analysisCache: AnalysisCache,
    private val texts: UserTexts,
    incomingFiles: IncomingFilesSignal,
    updateAvailability: UpdateAvailability,
) : ViewModel() {

    /** Non-null when the (opt-in) start-up check found a newer release. */
    val updateAvailable = updateAvailability.available

    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Scanning)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null

    init {
        startScan()
        // Shared files are copied in the background and may finish late
        viewModelScope.launch {
            incomingFiles.arrivals.drop(1).collect { startScan(keepList = true) }
        }
    }

    /**
     * Hands the successful analyses over to the review flow.
     *
     * @return true when there is something to review.
     */
    fun prepareReview(): Boolean {
        val state = _uiState.value as? ScanUiState.Found ?: return false
        val successes = state.items.mapNotNull { item ->
            (item.analysis as? ArchiveAnalysis.Success)?.takeIf {
                it.roms.isNotEmpty() || it.fallbackMembers.isNotEmpty()
            }
        }
        if (successes.isEmpty() && state.looseRoms.isEmpty()) return false
        reviewSession.analyses = successes
        reviewSession.looseRoms = state.looseRoms
        return true
    }

    /**
     * Rescan unless a directory scan is already running — used when the
     * screen resumes (e.g. returning from review after a move run) so
     * moved archives disappear from the list.
     */
    fun rescanIfIdle() {
        val state = _uiState.value
        val walking = state == ScanUiState.Scanning || (state as? ScanUiState.Found)?.refreshing == true
        if (!walking) startScan(keepList = true)
    }

    /** Refresh requested by the user: reads every archive again. */
    fun rescan() {
        analysisCache.clear()
        startScan()
    }

    /**
     * Scans the download folder, then analyzes new and changed archives.
     *
     * @param keepList leaves the current list on screen until the folders
     *   have been walked, instead of flashing the scanning animation.
     */
    private fun startScan(keepList: Boolean = false) {
        scanJob?.cancel()
        // Permission can be revoked in the system settings at any time —
        // without it the scan would just look empty, which is misleading.
        if (!android.os.Environment.isExternalStorageManager()) {
            _uiState.value = ScanUiState.PermissionMissing
            return
        }
        _uiState.update { state ->
            if (keepList && state is ScanUiState.Found) {
                state.copy(refreshing = true)
            } else {
                ScanUiState.Scanning
            }
        }
        scanJob = viewModelScope.launch {
            // The four folder walks are independent and I/O bound — running
            // them concurrently cuts the wait on big libraries noticeably.
            // An unreadable folder or odd file must show an error card with
            // a retry button — never take the whole app down.
            val results = try {
                coroutineScope {
                    val a = async { archiveRepository.scanForArchives() }
                    val l = async { looseRomRepository.scanAndDetect() }
                    val p = async { patchScanner.findPairs() }
                    val b = async { biosSorter.scan() }
                    ScanResults(a.await(), l.await(), p.await(), b.await())
                }
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.value = ScanUiState.Failed(texts.describe(error))
                return@launch
            }
            val (archives, looseRoms, patches, biosScan) = results
            analysisCache.retain(archives)
            if (archives.isEmpty() && looseRoms.isEmpty() && patches.isEmpty() &&
                biosScan.files.isEmpty()
            ) {
                _uiState.value = ScanUiState.Empty
                return@launch
            }
            val items = archives.map { ArchiveListItem(it, analysisCache.find(it)) }
            _uiState.update { state ->
                // Actions started from the visible list keep running
                val visible = (state as? ScanUiState.Found)?.takeIf { keepList }
                ScanUiState.Found(
                    items = items,
                    looseRoms = looseRoms,
                    patches = patches,
                    applyingPatch = visible?.applyingPatch,
                    patchError = visible?.patchError,
                    biosFiles = biosScan.files,
                    biosFolderSet = biosScan.folderSet,
                    movingBios = visible?.movingBios ?: false,
                )
            }
            val open = items.filter { it.analysis == null }.map { it.archive }
            if (open.isEmpty()) return@launch

            // Two analyses in parallel: disk-bound, but one slow/broken
            // archive must not stall all the others. Each card fills in
            // as soon as its analysis finishes.
            //
            // On big libraries (thousands of archives) publishing every single
            // result re-diffed the whole grid per archive and froze the UI.
            // Results are therefore collected and flushed in batches.
            val semaphore = Semaphore(2)
            // Solid 7z/LZMA2 needs lots of RAM and CPU — never two at once.
            val sevenZipSemaphore = Semaphore(1)
            val pending = LinkedHashMap<String, ArchiveAnalysis>()
            fun flush() {
                val batch = synchronized(pending) {
                    if (pending.isEmpty()) return
                    HashMap(pending).also { pending.clear() }
                }
                _uiState.update { state ->
                    if (state !is ScanUiState.Found) return@update state
                    state.copy(
                        items = state.items.map { item ->
                            val done = batch[item.archive.path]
                            if (done != null) item.copy(analysis = done) else item
                        },
                    )
                }
            }
            coroutineScope {
                val flusher = launch {
                    while (true) {
                        delay(FLUSH_INTERVAL_MS)
                        flush()
                    }
                }
                val workers = open.map { archive ->
                    launch {
                        semaphore.withPermit {
                            val systems = analysisCache.currentSystems()
                            val analysis = if (archive.type == ArchiveType.SEVEN_ZIP) {
                                sevenZipSemaphore.withPermit { analyzeWithTimeout(archive) }
                            } else {
                                analyzeWithTimeout(archive)
                            }
                            analysisCache.put(analysis, basedOn = systems)
                            synchronized(pending) { pending[archive.path] = analysis }
                        }
                    }
                }
                workers.joinAll()
                flusher.cancel()
                flush()
            }
        }
    }

    /**
     * Applies one patch/ROM pair; the patched game is written next to the
     * ROM and appears with the automatic rescan afterwards. The source ROM
     * and the patch file stay untouched.
     */
    fun applyPatch(pair: PatchPair) {
        val state = _uiState.value as? ScanUiState.Found ?: return
        if (state.applyingPatch != null) return
        _uiState.value = state.copy(applyingPatch = pair.patchPath, patchError = null)

        viewModelScope.launch {
            runCatching { patchScanner.apply(pair) }
                .onSuccess { startScan() }
                .onFailure { error ->
                    _uiState.update { current ->
                        if (current !is ScanUiState.Found) return@update current
                        current.copy(
                            applyingPatch = null,
                            patchError = texts.describe(error),
                        )
                    }
                }
        }
    }

    /**
     * Moves all found BIOS files into the configured BIOS folder and
     * rescans; the log records one undoable entry for the whole run.
     */
    fun moveBiosFiles() {
        val state = _uiState.value as? ScanUiState.Found ?: return
        if (state.movingBios || state.biosFiles.isEmpty()) return
        _uiState.value = state.copy(movingBios = true)

        viewModelScope.launch {
            runCatching { biosSorter.moveAll(state.biosFiles) }
            startScan()
        }
    }

    /**
     * Guards against broken/pathological archives: after [ANALYSIS_TIMEOUT_MS]
     * the archive is reported as failed and the scan moves on. The blocked
     * read may finish in the background (blocking I/O is not interruptible),
     * but UI and remaining archives are no longer held hostage.
     */
    private suspend fun analyzeWithTimeout(archive: RomArchive): ArchiveAnalysis {
        val deferred = viewModelScope.async { archiveAnalyzer.analyze(archive) }
        // Safety net: the analyzer already maps errors to Failed, but a
        // stray Throwable (e.g. OOM surfacing at await) must never take
        // down the whole scan — one bad archive stays one failed card.
        return try {
            withTimeoutOrNull(ANALYSIS_TIMEOUT_MS) { deferred.await() }
                ?: run {
                    deferred.cancel()
                    ArchiveAnalysis.Failed(
                        archive,
                        texts.get(R.string.error_analysis_timeout),
                    )
                }
        } catch (cancellation: kotlinx.coroutines.CancellationException) {
            // Scan was cancelled (e.g. rescan): the result would be
            // discarded anyway, but signal the detached analysis to stop
            // so it doesn't keep churning in the background.
            deferred.cancel()
            throw cancellation
        } catch (error: Throwable) {
            deferred.cancel()
            ArchiveAnalysis.Failed(
                archive,
                texts.describe(error),
            )
        }
    }

    private companion object {
        const val ANALYSIS_TIMEOUT_MS = 90_000L
        const val FLUSH_INTERVAL_MS = 400L
    }
}
