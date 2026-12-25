package app.guftagu

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CoreTest {
    private val content = Content { File("src/main/assets/languages/ur/$it").readText() }

    @Test fun everyEnglishTextHasItsUrdu() {
        val words = Words(File("src/main/assets/languages/ur/urdu.txt").readText())
        val need = LinkedHashSet<String>()
        content.decks.forEach { need += listOf(it.title, it.sub) }
        content.dialogues.forEach { d -> need += listOf(d.title, d.sub); need += d.turns.map { it.goal } }
        content.allStories.forEach { s -> need += listOf(s.title, s.sub); need += s.vocab.map { it.en }; s.questions.forEach { need += it.options } }
        content.clips.forEach { c -> need += listOf(c.title, c.sub) + c.roles + c.who.split(", ").filter { it.any(Char::isLetter) } + c.vocab.map { it.en }; c.questions.forEach { need += it.options } }
        content.lessons.values.flatten().forEach { l -> need += l.title; need += (l.letters.map { it.desc } + l.tip).filter { it.isNotEmpty() } }
        (content.topics + Telling.DAY).forEach { need += it.helpers }
        need += Slip.entries.map { it.label } + LEVELS.flatMap { it.toList() }
        need += Phase.entries.flatMap { listOf(it.title, it.canDo, it.summary) }
        need += Spectrum.entries.flatMap { listOf(it.label, it.sub) }
        need += File("src/main/assets/languages/ur/hindi.txt").readLines().filter { '|' in it && !it.startsWith("#") }.map { it.split('|')[0].trim() }
        need += content.phrases.keys
        need += listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") + Grade.entries.map { it.label } + Nudge.entries.map { it.title }
        need += Regex("-> \"([^\"]+)\"").findAll(File("../ui/src/commonMain/kotlin/app/guftagu/Ui.kt").readText().substringAfter("fun ReadsPicker").substringBefore("fun ScriptPicker")).map { it.groupValues[1] }.toList().also { assertEquals(4, it.size) }
        need += Regex("val voice(?:Help|Button): String get\\(\\) = \"([^\"]+)\"").findAll(File("../ui/src/commonMain/kotlin/app/guftagu/Phone.kt").readText()).map { it.groupValues[1] }.toList().also { assertEquals(2, it.size) }
        // Fixed texts in the code itself.
        val call = Regex("""(?:\btr|Quiet|Primary|Page|Step|Fact|Entry|PlayBar)\((?:if \([^"]*\) )?"((?:[^"\\$]|\\.)+)"(?:,|\)| else "((?:[^"\\$]|\\.)+)")""")
        listOf("src/main/java", "../core/src/commonMain", "../ui/src/commonMain").flatMap { File(it).walk() }.filter { it.extension == "kt" }.forEach { f -> call.findAll(f.readText()).forEach { m -> need += m.groupValues.drop(1).filter { it.isNotEmpty() }.map { it.replace("\\'", "'") } } }
        // Shown only while English is on.
        val englishOnly = setOf("Source", "Licence", "Guftagu", "Roman", "Say this aloud", "Show English", "Tap a sentence for its English.", "Tap a line to hear it again and see its English.", "%d:%02d")
        assertEquals("missing from urdu.txt", emptyList<String>(), need.filter { it !in words && it !in englishOnly })
        // And none of it holds stray markup. UrduTextTest in core looks for Latin letters.
        File("src/main/assets/languages/ur/urdu.txt").readLines().filter { '|' in it && !it.startsWith("#") }.forEach { l ->
            val (key, ur, hi) = l.split("|").map { it.trim() }
            assertEquals(l, ur.count { it == '{' }, hi.count { it == '{' })
            assertTrue(l, ur.any { it in '\u0621'..'\u06d3' }); assertTrue(l, key == "Urdu" || hi.any { it in '\u0900'..'\u097f' })
            listOf(ur, hi).forEach { t -> assertEquals(l, Regex("%[ds]").findAll(key).map { it.value }.toList(), Regex("%[ds]").findAll(t).map { it.value }.toList()) }
        }
    }

    @Test fun everyRecordingIsThere() = content.clips.forEach { c -> assertTrue(c.id, File("src/main/assets/languages/ur/voices/${c.id}.ogg").length() > 10_000) }
}
