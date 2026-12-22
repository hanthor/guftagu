package app.guftagu

import kotlin.math.abs
import kotlin.random.Random

/** The two ways of writing the language. [id] begins the ids of finished lessons, so it can't change. */
enum class Script(val id: String) { DEVANAGARI("deva"), NASTALIQ("script") }

/** A letter or sign with its sound in roman and in the other script. */
data class Letter(val glyph: String, val sound: String, val other: String, val desc: String) {
    /** Signs that only exist on top of, under or beside a letter. */
    val sign get() = glyph.length == 1 && (glyph[0] in '\u0900'..'\u0903' || glyph[0] in '\u093E'..'\u094D' || glyph[0] in '\u064B'..'\u0652')
}
data class ScriptWord(val ur: String, val hi: String, val ro: String) {
    fun written(s: Script) = if (s == Script.NASTALIQ) ur else hi
    /** What it says, for someone still learning [s]: in roman, or where no roman is wanted in the other script. */
    fun plain(s: Script, roman: Boolean) = if (roman) ro else if (s == Script.NASTALIQ) hi else ur
    val line get() = Line(ur, hi, ro, "")
}
data class ScriptLesson(val script: Script, val index: Int, val title: String, val tip: String, val letters: List<Letter>, val words: List<ScriptWord>) {
    val id get() = "${script.id}:$index"
}

/** One thing to do in a lesson. LETTER and READ go from the page to the sound, HEAR from the sound to the page. */
data class ReadTask(val kind: Kind, val letter: Letter? = null, val word: ScriptWord? = null) { enum class Kind { LETTER, READ, HEAR } }

object Reading {
    const val LINES = 6
    fun Letter.plain(roman: Boolean) = if (roman) sound else other

    /** New letters first, then every word read, then half of them picked out by ear. */
    fun tasks(letters: List<Letter>, words: List<ScriptWord>, random: Random = Random): List<ReadTask> =
        letters.shuffled(random).map { ReadTask(ReadTask.Kind.LETTER, letter = it) } +
            words.shuffled(random).map { ReadTask(ReadTask.Kind.READ, word = it) } +
            words.shuffled(random).take(6).map { ReadTask(ReadTask.Kind.HEAR, word = it) }

    /** [word] among three that look most like it and neither read nor sound the same. */
    fun lookAlikes(word: ScriptWord, script: Script, all: List<ScriptWord>, random: Random = Random): List<ScriptWord> {
        val mine = word.written(script)
        val near = all.shuffled(random).distinctBy { it.ur }.distinctBy { it.hi }.distinctBy { it.ro }.filter { it.ur != word.ur && it.hi != word.hi && it.ro != word.ro }
            .sortedByDescending { o -> o.written(script).let { it.toSet().intersect(mine.toSet()).size - abs(it.length - mine.length) } }
        return (near.take(3) + word).shuffled(random)
    }

    /** The sound of [letter] among three others, none of them the same in either spelling. */
    fun sounds(letter: Letter, all: List<Letter>, random: Random = Random): List<Letter> =
        (all.shuffled(random).filter { it.sound != letter.sound && it.other != letter.other }.distinctBy { it.sound }.distinctBy { it.other }.take(3) + letter).shuffled(random)

    /** Missed words first, then words from finished lessons. */
    fun mixed(lessons: List<ScriptLesson>, finished: Map<String, Long>, misses: Map<String, Int>, random: Random = Random): List<ScriptWord> {
        val hard = lessons.flatMap { it.words }.filter { it.written(lessons[0].script) in misses }.sortedByDescending { misses[it.written(lessons[0].script)] }
        return (hard + lessons.filter { it.id in finished }.flatMap { it.words }.shuffled(random)).distinct().take(12)
    }

    /** Every character the learner has met in finished lessons. */
    fun met(lessons: List<ScriptLesson>, finished: Map<String, Long>): Set<Char> =
        lessons.filter { it.id in finished }.flatMap { l -> l.letters.flatMap { it.glyph.toList() } + l.words.flatMap { it.written(l.script).toList() } }.toSet()

    private fun Phrase.text(s: Script) = line.forSpeaker(false).let { if (s == Script.NASTALIQ) it.ur else it.hi }

    /** Phrases written only with letters the learner has met. */
    fun readable(phrases: Collection<Phrase>, script: Script, met: Set<Char>): List<Phrase> =
        phrases.filter { p -> p.text(script).all { it in met || !(it.isLetter() || it in '\u0900'..'\u0963' || it in '\u064B'..'\u0652') } }

    /** Lines to read aloud, getting longer. Until enough are [readable], the shortest there are. */
    fun lines(phrases: Collection<Phrase>, script: Script, met: Set<Char>, random: Random = Random): List<Phrase> {
        val pool = readable(phrases, script, met).takeIf { it.size >= LINES } ?: phrases.sortedBy { it.text(script).length }.take(LINES * 3)
        return pool.shuffled(random).take(LINES).sortedBy { it.text(script).length }
    }

    /** The script to suggest today: of those being learnt, whichever has been started, or both in turn. Null if there's none to learn. */
    fun today(all: Map<Script, List<ScriptLesson>>, finished: Map<String, Long>, day: Long, learning: List<Script> = Script.entries): Script? {
        val begun = learning.filter { s -> all.getValue(s).any { it.id in finished } }.ifEmpty { learning }
        if (begun.isEmpty()) return null
        return begun[(day / 2 % begun.size).toInt()]
    }

    /** How a letter looks at the start, in the middle and at the end of a word, or null if it never changes. */
    fun shapes(l: Letter, script: Script): List<String>? {
        if (script != Script.NASTALIQ || l.sign || l.glyph.length != 1) return null
        val c = l.glyph
        return if (c in "آاأدڈذرڑزژوؤے") listOf(c, "$ZWJ$c") else if (c == "ں") listOf(c, "$ZWJ$c") else listOf("$c$ZWJ", "$ZWJ$c$ZWJ", "$ZWJ$c")
    }
    /** Invisible: makes a letter take the shape it has beside another. */
    private const val ZWJ = '\u200D'
}
