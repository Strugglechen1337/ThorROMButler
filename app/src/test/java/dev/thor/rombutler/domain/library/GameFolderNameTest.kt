package dev.thor.rombutler.domain.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GameFolderNameTest {

    private val roots = listOf("/storage/Download")

    private fun archive(
        primary: String,
        inside: String = "",
        archive: String = "/storage/Download/Shenmue (Europe).zip",
        onlyRom: Boolean = true,
    ) = GameFolderName.forArchive(primary, "$inside$primary", archive, onlyRom, roots)

    private fun loose(path: String) =
        GameFolderName.forLooseFile(path.substringAfterLast('/'), path, roots)

    @Test
    fun `a telling file name is kept`() {
        assertThat(archive("Crazy Taxi.gdi", inside = "whatever/")).isEqualTo("Crazy Taxi")
        assertThat(archive("Disc World.gdi")).isEqualTo("Disc World")
        assertThat(archive("Trackmania.cdi")).isEqualTo("Trackmania")
        assertThat(loose("/storage/Download/Crazy Taxi.gdi")).isEqualTo("Crazy Taxi")
    }

    @Test
    fun `disc gdi takes the name of its archive`() {
        assertThat(archive("disc.gdi")).isEqualTo("Shenmue (Europe)")
        assertThat(archive("disc.gdi", inside = "SHENM_EU/")).isEqualTo("Shenmue (Europe)")
        assertThat(archive("DISC.GDI", archive = "/storage/Download/Rez v1.0.7z")).isEqualTo("Rez v1.0")
    }

    @Test
    fun `several games in one archive take their folder names`() {
        assertThat(archive("disc.gdi", inside = "pack/Rez/", onlyRom = false)).isEqualTo("Rez")
        assertThat(archive("disc.gdi", inside = "pack\\Ikaruga\\", onlyRom = false)).isEqualTo("Ikaruga")
    }

    @Test
    fun `discs of one game stay apart`() {
        assertThat(archive("disc.gdi", inside = "Disc 1/", onlyRom = false))
            .isEqualTo("Shenmue (Europe) (Disc 1)")
        assertThat(archive("disc.gdi", inside = "CD2/", onlyRom = false))
            .isEqualTo("Shenmue (Europe) (Disc 2)")
        assertThat(archive("disc2.gdi", onlyRom = false)).isEqualTo("Shenmue (Europe) (Disc 2)")
        assertThat(archive("disc.gdi", archive = "/storage/Download/Shenmue (Disc 2).zip"))
            .isEqualTo("Shenmue (Disc 2)")
    }

    @Test
    fun `a generic archive takes the download folder it is in`() {
        assertThat(archive("disc.gdi", archive = "/storage/Download/Rez/disc.zip")).isEqualTo("Rez")
    }

    @Test
    fun `loose files take their folder but never the source folder`() {
        assertThat(loose("/storage/Download/Rez/disc.gdi")).isEqualTo("Rez")
        assertThat(loose("/storage/Download/disc.gdi")).isEqualTo("disc")
        assertThat(loose("/elsewhere/Rez/disc.gdi")).isEqualTo("disc")
    }

    @Test
    fun `unusable names are skipped`() {
        assertThat(archive("disc.gdi", inside = "Rez/../", onlyRom = false)).isEqualTo("Rez")
        assertThat(archive("disc.gdi", inside = "Rez. /", onlyRom = false)).isEqualTo("Rez")
        assertThat(archive("disc.gdi", archive = "/storage/Download/game.zip")).isEqualTo("disc")
    }
}
