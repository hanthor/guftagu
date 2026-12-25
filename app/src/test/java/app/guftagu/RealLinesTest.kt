package app.guftagu

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Every hand-picked line against the published recordings: GUFTAGU_PACKS=folder gradle testDebugUnitTest --tests "*RealLinesTest*" */
@RunWith(RobolectricTestRunner::class)
class RealLinesTest {
    private val real = Content { File("src/main/assets/languages/ur/$it").readText() }.real

    /** Every pack named is one that can be downloaded. */
    @Test fun packsAreInTheCatalogue() {
        val ids = Regex("\"id\":\\s*\"([^\"]+)\"").findAll(File("../library/catalog.json").readText()).map { it.groupValues[1] }.toSet()
        assertEquals(emptySet<String>(), (real.talk + real.forms).flatMap { it.lines }.map { it.pack }.toSet() - ids)
    }

    @Test fun everyLineIsWhereWeSay() {
        val zips = System.getenv("GUFTAGU_PACKS"); assumeTrue(zips != null)
        val packs = Packs(File(zips!!, "installed")).also { it.load() }
        val home = packs.installed.flatMap { p -> p.clips.map { it.id to (p.id to it) } }.toMap()
        val wrong = mutableListOf<String>()
        for (l in (real.talk + real.forms).flatMap { it.lines }) {
            val (pack, clip) = home[l.clip] ?: run { wrong += "${l.clip}: no such recording"; null } ?: continue
            if (pack != l.pack) wrong += "${l.clip} is in $pack, not ${l.pack}"
            if (clip.seconds < Content.SHORT) wrong += "${l.clip} is too short to be listed"
            for (s in listOfNotNull(l.said, l.before)) {
                if (s.from < 0 || s.to > clip.seconds + 0.5f) wrong += "${l.clip}: ${s.from}-${s.to} is outside it"
                val there = clip.segments.find { s.from >= it.start - 0.1f && s.to <= it.end + 0.1f }
                if (there == null) { wrong += "${l.clip}: nobody has one line at ${s.from}-${s.to}"; continue }
                // Ours corrects spelling, so a few letters may differ, and ours may be a part of the line.
                val a = letters(s.line.hi); val b = letters(there.line.hi)
                if (apart(a, b) > a.length / 6) wrong += "${l.clip} at ${s.from}: \"${s.line.hi}\" is \"${there.line.hi}\" there"
            }
        }
        assertEquals("", wrong.joinToString("\n"))
    }
    private fun letters(s: String) = s.filter { it in '\u0904'..'\u0939' || it in '\u093e'..'\u094c' }.replace('ँ', 'ं')
    /** The changes that turn [a] into the part of [b] most like it. */
    private fun apart(a: String, b: String): Int {
        var row = IntArray(b.length + 1)
        for (i in a.indices) { val next = IntArray(b.length + 1); next[0] = i + 1; for (j in b.indices) next[j + 1] = minOf(row[j + 1] + 1, next[j] + 1, row[j] + if (a[i] == b[j]) 0 else 1); row = next }
        return row.min()
    }
}
