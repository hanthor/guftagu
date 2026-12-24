package app.guftagu

import kotlin.test.*

/** The word cutters read letter by letter to be quick. These are the rules they keep, spelled out. */
class CutTest {
    private val content = Content { testFiles.getValue(it) }
    private fun words(s: String) = Regex("[\u0600-\u06ff]+").findAll(s.replace(Regex("[\u064b-\u0655\u0670\u0640]"), "").replace(Regex("[۔،؟]"), " ").replace('ي', 'ی').replace('ك', 'ک').replace('ۂ', 'ہ').replace('ۓ', 'ے')).map { it.value }.toList()
    private val same = "يىكهةۂۀۓئؤأإ".toList().zip("ییکہہہہےیواا".toList()).toMap()
    private fun key(s: String) = s.replace("ا\u0653", "آ").map { same[it] ?: it }.joinToString("").replace(Regex("[\u064b-\u0670]"), "").replace(Regex("[^\u0621-\u06d3 ]"), "").trim()
    @Test fun cutsAsBefore() {
        val odd = listOf("", " ", "ا\u0653پ، کیا۔ ہے؟", "مُحبّت كے لیۓ", "ٹھـیک ۱۲ ok رانا-جی", "  آئیۂ\tدل\nمسئلہ ", "أإؤئۀة", "\u0653 ا \u064b")
        for (s in odd + (content.clips.flatMap { it.segments }.map { it.line } + content.phrases.values.map { it.line }).flatMap { listOf(it.ur, it.hi, it.ro) }) {
            assertEquals(words(s), Content.words(s), s); assertEquals(key(s), Dictionary.urKey(s), s)
            assertEquals(Regex("\\S+").findAll(s).map { it.range }.toList(), Follow.words(s), s)
        }
    }
}
