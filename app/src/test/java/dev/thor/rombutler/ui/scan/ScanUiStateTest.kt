package dev.thor.rombutler.ui.scan

import dev.thor.rombutler.domain.detection.RomFileGroup
import dev.thor.rombutler.domain.model.ArchiveAnalysis
import dev.thor.rombutler.domain.model.ArchiveMember
import dev.thor.rombutler.domain.model.ArchiveType
import dev.thor.rombutler.domain.model.Confidence
import dev.thor.rombutler.domain.model.DetectedRom
import dev.thor.rombutler.domain.model.DetectionResult
import dev.thor.rombutler.domain.model.RomArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanUiStateTest {

    @Test
    fun `counts match what the review will show`() {
        val state = ScanUiState.Found(
            items = listOf(
                item("sure", ArchiveAnalysis.Success(archive("sure"), listOf(rom("a", Confidence.CERTAIN)))),
                item(
                    "mixed",
                    ArchiveAnalysis.Success(
                        archive("mixed"),
                        listOf(rom("b", Confidence.CERTAIN), rom("c", Confidence.PROBABLE)),
                    ),
                ),
                // Arcade set without a known ROM: one entry for the whole archive
                item(
                    "arcade",
                    ArchiveAnalysis.Success(
                        archive("arcade"),
                        roms = emptyList(),
                        fallbackMembers = listOf(ArchiveMember("p1.bin", 1), ArchiveMember("c1.bin", 1)),
                    ),
                ),
                item("broken", ArchiveAnalysis.Failed(archive("broken"), "unreadable")),
            ),
            looseRoms = listOf(rom("d", Confidence.UNKNOWN)),
        )
        assertEquals(2, state.certainCount)
        assertEquals(3, state.openCount)
    }

    @Test
    fun `review waits for analyses and for a running refresh`() {
        val open = ScanUiState.Found(items = listOf(ArchiveListItem(archive("a"))))
        assertFalse(open.readyForReview)
        val done = open.copy(
            items = listOf(item("a", ArchiveAnalysis.Success(archive("a"), emptyList()))),
        )
        assertTrue(done.readyForReview)
        assertFalse(done.copy(refreshing = true).readyForReview)
    }

    private fun archive(name: String) =
        RomArchive("/dl/$name.zip", "$name.zip", 10, 1, ArchiveType.ZIP)

    private fun item(name: String, analysis: ArchiveAnalysis) = ArchiveListItem(archive(name), analysis)

    private fun rom(name: String, confidence: Confidence) = DetectedRom(
        group = RomFileGroup(name, listOf(name)),
        memberEntryPaths = listOf(name),
        detection = DetectionResult.UNKNOWN.copy(confidence = confidence),
        totalSizeBytes = 1,
    )
}
