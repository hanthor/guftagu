package app.guftagu

import java.text.Normalizer
import kotlin.test.*

/** [Match.fold] has its own short table of letters; Java's full one says whether it is complete. */
class FoldTest {
    @Test fun agreesWithUnicode() {
        val letters = ('\u0600'..'\u06FF') + ('\u0900'..'\u097F') + (' '..'~') + "àáâãäåçèéêëìíîïñòóôõöùúûüýÿāēīōūḍṭṇṛḥṣśṅṃġẓḳḵḫ".toList()
        val wrong = letters.filter { Match.fold("ب$it") != Match.fold(Normalizer.normalize("ب$it", Normalizer.Form.NFD)) }
        assertEquals(emptyList(), wrong.map { "U+%04X".format(it.code) })
    }
}
