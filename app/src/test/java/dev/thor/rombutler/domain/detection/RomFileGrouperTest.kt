package dev.thor.rombutler.domain.detection

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RomFileGrouperTest {

    private val grouper = RomFileGrouper()

    @Test
    fun `single files form their own groups`() {
        val groups = grouper.group(listOf("mario.gba", "zelda.nes"))
        assertThat(groups).hasSize(2)
        assertThat(groups.map { it.primary }).containsExactly("mario.gba", "zelda.nes")
    }

    @Test
    fun `bin and cue with same stem are grouped under the cue`() {
        val groups = grouper.group(listOf("Final Fantasy VII.bin", "Final Fantasy VII.cue"))
        assertThat(groups).hasSize(1)
        val group = groups.single()
        assertThat(group.primary).isEqualTo("Final Fantasy VII.cue")
        assertThat(group.members)
            .containsExactly("Final Fantasy VII.cue", "Final Fantasy VII.bin")
    }

    @Test
    fun `cue content references beat the stem heuristic`() {
        val cueContent = """
            FILE "Track 01.bin" BINARY
              TRACK 01 MODE2/2352
            FILE "Track 02.bin" BINARY
              TRACK 02 AUDIO
        """.trimIndent()

        val groups = grouper.group(
            fileNames = listOf("game.cue", "Track 01.bin", "Track 02.bin", "other.bin"),
            textContents = mapOf("game.cue" to cueContent),
        )

        val cueGroup = groups.first { it.primary == "game.cue" }
        assertThat(cueGroup.members).containsExactly("game.cue", "Track 01.bin", "Track 02.bin")
        // other.bin stays its own (unknown) group
        assertThat(groups.map { it.primary }).contains("other.bin")
    }

    @Test
    fun `m3u groups referenced cues with their bins`() {
        val m3uContent = """
            Final Fantasy VII (Disc 1).cue
            Final Fantasy VII (Disc 2).cue
        """.trimIndent()

        val files = listOf(
            "Final Fantasy VII.m3u",
            "Final Fantasy VII (Disc 1).cue",
            "Final Fantasy VII (Disc 1).bin",
            "Final Fantasy VII (Disc 2).cue",
            "Final Fantasy VII (Disc 2).bin",
        )
        val groups = grouper.group(files, mapOf("Final Fantasy VII.m3u" to m3uContent))

        assertThat(groups).hasSize(1)
        val group = groups.single()
        assertThat(group.primary).isEqualTo("Final Fantasy VII.m3u")
        assertThat(group.members).containsExactlyElementsIn(files)
    }

    @Test
    fun `m3u references with comments and blank lines are parsed`() {
        val refs = RomFileGrouper.parsePlaylistReferences(
            "# Playlist\n\nDisc 1.chd\n  Disc 2.chd  \n#end\n",
        )
        assertThat(refs).containsExactly("Disc 1.chd", "Disc 2.chd").inOrder()
    }

    @Test
    fun `cue reference parsing handles quoted names`() {
        val refs = RomFileGrouper.parseCueReferences(
            """FILE "My Game (Europe) (Rev 1).bin" BINARY""",
        )
        assertThat(refs).containsExactly("My Game (Europe) (Rev 1).bin")
    }

    @Test
    fun `cue reference parsing handles unquoted names`() {
        val refs = RomFileGrouper.parseCueReferences("FILE track01.bin BINARY")

        assertThat(refs).containsExactly("track01.bin")
    }

    @Test
    fun `references with path prefixes resolve to plain names`() {
        val groups = grouper.group(
            fileNames = listOf("game.cue", "game.bin"),
            textContents = mapOf("game.cue" to """FILE "CD\game.bin" BINARY"""),
        )
        assertThat(groups.single().members).containsExactly("game.cue", "game.bin")
    }

    @Test
    fun `reference matching is case insensitive`() {
        val groups = grouper.group(
            fileNames = listOf("GAME.CUE", "Game.Bin"),
            textContents = mapOf("GAME.CUE" to """FILE "game.bin" BINARY"""),
        )
        assertThat(groups.single().members).containsExactly("GAME.CUE", "Game.Bin")
    }

    @Test
    fun `gdi claims its bin and raw tracks`() {
        val gdi = """
            3
            1 0 4 2352 track01.bin 0
            2 450 0 2352 "track 02.raw" 0
            3 45000 4 2352 track03.bin 0
        """.trimIndent()
        assertThat(RomFileGrouper.parseGdiReferences(gdi))
            .containsExactly("track01.bin", "track 02.raw", "track03.bin").inOrder()

        val groups = grouper.group(
            listOf("track01.bin", "track 02.raw", "track03.bin", "Game.gdi", "other.gba"),
            mapOf("Game.gdi" to gdi),
        )
        assertThat(groups).hasSize(2)
        assertThat(groups.first().primary).isEqualTo("Game.gdi")
        assertThat(groups.first().members)
            .containsExactly("Game.gdi", "track01.bin", "track 02.raw", "track03.bin")
    }

    @Test
    fun `gdi track lines survive unquoted spaces and windows line ends`() {
        assertThat(RomFileGrouper.parseGdiReferences("1\r\n1 0 4 2352 My Game (Track 1).bin 0\r\n"))
            .containsExactly("My Game (Track 1).bin")
    }

    @Test
    fun `gdi without readable content falls back to track names`() {
        val groups = grouper.group(listOf("disc.gdi", "track01.bin", "track02.raw", "Pong.bin"))
        assertThat(groups.first { it.primary == "disc.gdi" }.members)
            .containsExactly("disc.gdi", "track01.bin", "track02.raw")
        assertThat(groups.map { it.primary }).contains("Pong.bin")
    }

    @Test
    fun `cue for the same tracks joins the gdi group`() {
        val groups = grouper.group(
            listOf("g.cue", "g.gdi", "track01.bin"),
            mapOf(
                "g.cue" to "FILE \"track01.bin\" BINARY",
                "g.gdi" to "1\n1 0 4 2352 track01.bin 0\n",
            ),
        )
        assertThat(groups.single().primary).isEqualTo("g.gdi")
        assertThat(groups.single().members).containsExactly("g.cue", "g.gdi", "track01.bin")
    }
}
