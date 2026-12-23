package dev.thor.rombutler.domain.text

import com.google.common.truth.Truth.assertThat
import dev.thor.rombutler.R
import dev.thor.rombutler.TestTexts
import org.junit.Test
import java.io.IOException

class UserTextsTest {

    @Test
    fun `log and error texts exist in both languages`() {
        val error = UserFacingException(R.string.error_storage_full, 10L, 5L)

        assertThat(TestTexts.German.describe(error)).isEqualTo("Zu wenig Speicherplatz: benötigt 10 MB, frei 5 MB")
        assertThat(TestTexts.English.describe(error)).isEqualTo("Not enough storage: 10 MB needed, 5 MB free")
        assertThat(TestTexts.English.plural(R.plurals.log_sorted, 1, "a.gba", "/roms/gba", 1))
            .isEqualTo("a.gba → /roms/gba (1 file)")
    }

    @Test
    fun `other errors keep their message and never show nothing`() {
        assertThat(TestTexts.English.describe(IOException("disk"))).isEqualTo("disk")
        assertThat(TestTexts.English.describe(IOException())).isEqualTo("Unknown error")
    }
}
