package dev.thor.rombutler.ui.review

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.domain.detection.RomFileGroup
import dev.thor.rombutler.domain.model.ArchiveAnalysis
import dev.thor.rombutler.domain.model.ArchiveType
import dev.thor.rombutler.domain.model.DetectedRom
import dev.thor.rombutler.domain.model.DetectionResult
import dev.thor.rombutler.domain.model.RomArchive
import org.junit.Test

class ReviewItemsTest {

    @Test
    fun `equal file names in one archive stay separate items`() {
        val analysis = ArchiveAnalysis.Success(
            archive = RomArchive("/dl/Skies.zip", "Skies.zip", 9, 0, ArchiveType.ZIP),
            roms = listOf("Disc 1", "Disc 2").map { dir ->
                DetectedRom(
                    group = RomFileGroup("disc.gdi", listOf("disc.gdi", "track01.bin")),
                    memberEntryPaths = listOf("$dir/disc.gdi", "$dir/track01.bin"),
                    detection = DetectionResult.UNKNOWN,
                    totalSizeBytes = 1,
                )
            },
        )

        val items = analysis.toReviewItems(sourceRoots = listOf("/dl"))

        assertThat(items.map { it.id }).containsNoDuplicates()
        assertThat(items.map { it.gameFolder })
            .containsExactly("Skies (Disc 1)", "Skies (Disc 2)").inOrder()
    }
}
