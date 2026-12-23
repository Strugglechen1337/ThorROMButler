package dev.thor.rombutler.data.archive

import dev.thor.rombutler.domain.detection.SystemRegistry
import dev.thor.rombutler.domain.model.ArchiveAnalysis
import dev.thor.rombutler.domain.model.RomArchive
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remembers analyses for the lifetime of the process, so returning to the
 * scan screen does not read thousands of unchanged archives again.
 *
 * A result only counts for exactly the same file (path, size, date, type) and
 * the same system list. Failed analyses are never kept: they may succeed on
 * the next try.
 */
@Singleton
class AnalysisCache @Inject constructor(private val registry: SystemRegistry) {

    private val results = HashMap<String, ArchiveAnalysis>()
    private var systems = registry.state.value

    @Synchronized
    fun find(archive: RomArchive): ArchiveAnalysis? {
        dropWhenSystemsChanged()
        return results[archive.path]?.takeIf { it.archive == archive }
    }

    /** The system list an analysis starting now is based on, for [put]. */
    fun currentSystems(): Any = registry.state.value

    /**
     * @param basedOn [currentSystems] from before the analysis. If the list
     *   changed in the meantime, the result is outdated and not kept.
     */
    @Synchronized
    fun put(analysis: ArchiveAnalysis, basedOn: Any) {
        dropWhenSystemsChanged()
        if (basedOn == systems && analysis !is ArchiveAnalysis.Failed) {
            results[analysis.archive.path] = analysis
        }
    }

    /** Forgets archives that are gone. */
    @Synchronized
    fun retain(archives: List<RomArchive>) {
        results.keys.retainAll(archives.mapTo(HashSet()) { it.path })
    }

    @Synchronized
    fun clear() = results.clear()

    private fun dropWhenSystemsChanged() {
        val current = registry.state.value
        if (current != systems) {
            systems = current
            results.clear()
        }
    }
}
