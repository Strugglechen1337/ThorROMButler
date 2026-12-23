package dev.thor.rombutler.data.archive

import dev.thor.rombutler.domain.detection.SystemRegistry
import dev.thor.rombutler.domain.model.ArchiveAnalysis
import dev.thor.rombutler.domain.model.ArchiveType
import dev.thor.rombutler.domain.model.RomArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnalysisCacheTest {

    private val cache = AnalysisCache(SystemRegistry())
    private val archive = RomArchive("/dl/game.zip", "game.zip", 100, 1_000, ArchiveType.ZIP)
    private val success = ArchiveAnalysis.Success(archive, roms = emptyList())

    private fun remember(analysis: ArchiveAnalysis) = cache.put(analysis, cache.currentSystems())

    @Test
    fun `unchanged archive is found again`() {
        remember(success)
        assertEquals(success, cache.find(archive))
    }

    @Test
    fun `changed size or date needs a new analysis`() {
        remember(success)
        assertNull(cache.find(archive.copy(sizeBytes = 101)))
        assertNull(cache.find(archive.copy(lastModifiedMillis = 2_000)))
    }

    @Test
    fun `failed analysis is tried again`() {
        remember(ArchiveAnalysis.Failed(archive, "unreadable"))
        assertNull(cache.find(archive))
    }

    @Test
    fun `result based on another system list is not kept`() {
        cache.put(success, basedOn = "older list")
        assertNull(cache.find(archive))
    }

    @Test
    fun `retain forgets archives that are gone and clear forgets all`() {
        val other = archive.copy(path = "/dl/other.zip", fileName = "other.zip")
        remember(success)
        remember(success.copy(archive = other))
        cache.retain(listOf(other))
        assertNull(cache.find(archive))
        assertEquals(other, cache.find(other)?.archive)
        cache.clear()
        assertNull(cache.find(other))
    }
}
