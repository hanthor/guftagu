package app.guftagu

import kotlin.random.Random

/** LISTEN: hear Urdu, get the meaning. SPEAK: see English, say the Urdu. WORD: a word the learner kept. SCENE: a clip they kept from a video. */
enum class Mode(val tag: String) { LISTEN("L"), SPEAK("P"), WORD("W"), SCENE("V") }
data class Card(val phrase: Phrase, val mode: Mode, val isNew: Boolean) { val key get() = "${phrase.id}:${mode.tag}" }

object Queue {
    const val MAX_REVIEWS = 40

    /**
     * Today's cards. Meaning comes before production: the SPEAK card of a phrase opens a day or more after its
     * LISTEN card was first passed. New phrases follow the course, starting from [unit] if the learner chose one, with its decks interleaved.
     * Words in [kept], and clips in [scenes], come back from the day after, and share the day's new cards: up to three in four, so that the course still moves.
     */
    fun build(content: Content, memory: Map<String, Memory>, playedDialogues: Set<String>, introducedToday: Int,
              newPerDay: Int, today: Long, random: Random = Random(today), unit: String = "", level: Int = 0, kept: Map<String, Kept> = emptyMap(), scenes: Map<String, Scene> = emptyMap(),
              phase: Int = 0, speakPhase: Int = 0, listenOnly: Boolean = false, spectrum: Int = -1,
              /** The day's share of reviews, and how many have been done. The rest wait for another day. */
              reviews: Int = MAX_REVIEWS, reviewed: Int = 0): List<Card> {
        val suppressSpeak = listenOnly || (phase in 1..2 && speakPhase in 0..2 && phase != 0)
        val due = memory.filter { it.value.due <= today }.entries
            .sortedBy { Fsrs.recall(it.value, today) }
            .mapNotNull { (k, _) ->
                val mode = Mode.entries.firstOrNull { it.tag == k.substringAfter(':') } ?: return@mapNotNull null
                if (suppressSpeak && mode == Mode.SPEAK) return@mapNotNull null
                val p = k.substringBefore(':').let { content.phrases[it] ?: kept[it]?.phrase ?: scenes[it]?.phrase } ?: return@mapNotNull null
                Card(p, mode, false)
            }
        val load = memory.values.count { it.due <= today || it.last == today && it.reps > 1 }
        val opened = if (suppressSpeak || load > reviews) emptyList() else memory.entries.filter { it.key.endsWith(":L") && it.value.last < today }.mapNotNull { (k, _) ->
            val p = content.phrases[k.substringBefore(':')] ?: return@mapNotNull null
            Card(p, Mode.SPEAK, false).takeIf { it.key !in memory }
        }
        // Never show both sides of one phrase on the same day: one gives away the other.
        val again = (due + opened).distinctBy { it.phrase.id }
            .filter { c -> Mode.entries.none { m -> m != c.mode && memory["${c.phrase.id}:${m.tag}"]?.last == today } }
            .take((reviews - reviewed).coerceAtLeast(0)).shuffled(random)
        // New cards wait while reviews pile up. What was reviewed today still counts, so that doing them doesn't bring new ones out.
        val day = if (load > reviews) 0 else if (load > reviews * 3 / 4) newPerDay / 2 else newPerDay
        val room = (day - introducedToday).coerceAtLeast(0)
        val phrases = if (phase == 1) emptyList() else newPhrases(content, memory, playedDialogues, unit, level, phase, spectrum).take(room)
        val own = kept.values.map { it.day to Card(it.phrase, Mode.WORD, true) } + scenes.values.map { it.day to Card(it.phrase, Mode.SCENE, true) }
        val words = own.filter { (day, c) -> c.key !in memory && day < today }.sortedWith(compareBy({ it.first }, { it.second.phrase.id })).map { it.second }.take(maxOf((room * 3 + 3) / 4, room - phrases.size))
        return weave(again, words + phrases.take(room - words.size).map { Card(it, Mode.LISTEN, true) })
    }

    /** At [level] 1 or 2 each unit starts with the phrases made of the commonest words. When [phase] is set (2..6), filters by phase and [spectrum]. */
    fun newPhrases(content: Content, memory: Map<String, Memory>, playedDialogues: Set<String>, unit: String = "", level: Int = 0, phase: Int = 0, spectrum: Int = -1): List<Phrase> {
        fun fits(p: Phrase): Boolean {
            if (phase in 1..6 && Curriculum.phrasePhase(p, content.common, content.metadata) > phase) return false
            if (spectrum in 0..4 && spectrum !in Curriculum.phraseRegister(p.deck, content.metadata)) return false
            return true
        }
        fun unseen(l: List<Phrase>) = l.filter { "${it.id}:L" !in memory && fits(it) }
        val talk = unseen(playedDialogues.flatMap { content.talkPhrases[it].orEmpty() })
        if (unit.isEmpty() && phase in 2..6) {
            val eligible = unseen(content.course.flatMap { u -> u.phrases.mapNotNull { content.phrases[it] } })
            if (phase == 2 || level in 1..2) {
                return talk.take(2) + eligible.sortedWith(compareBy({ it.deck != "survival" }, { Curriculum.phraseMaxRank(it, content.common) })) + talk.drop(2)
            }
            val meta = content.metadata
            val deckGroups = eligible.groupBy { it.deck }.entries.sortedWith(
                compareBy(
                    { (_, list) ->
                        val dp = meta.of("deck", list.first().deck)?.phase?.takeIf { it in 1..6 }
                            ?: list.minOf { Curriculum.phrasePhase(it, content.common, meta) }
                        if (dp == phase) 0 else 1
                    },
                    { (_, list) ->
                        val dp = meta.of("deck", list.first().deck)?.phase?.takeIf { it in 1..6 }
                            ?: list.minOf { Curriculum.phrasePhase(it, content.common, meta) }
                        phase - dp
                    },
                )
            ).map { it.value }
            val interleaved = (0 until (deckGroups.maxOfOrNull { it.size } ?: 0)).flatMap { i -> deckGroups.mapNotNull { it.getOrNull(i) } }
            return talk.take(2) + interleaved + talk.drop(2)
        }
        val rest = content.course.sortedBy { it.id != unit }.flatMap { u ->
            if (phase == 2 || level in 1..2) {
                return@flatMap unseen(u.phrases.mapNotNull { content.phrases[it] })
                    .sortedWith(compareBy({ it.deck != "survival" }, { Curriculum.phraseMaxRank(it, content.common) }))
            }
            val lists = unseen(u.phrases.mapNotNull { content.phrases[it] }).groupBy { it.deck }.values
            (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
        }
        // At most a couple of dialogue lines a day, so the decks keep moving too.
        return talk.take(2) + rest + talk.drop(2)
    }

    private fun weave(a: List<Card>, b: List<Card>): List<Card> {
        if (b.isEmpty()) return a
        val gap = a.size / b.size
        val it = a.iterator()
        return buildList {
            b.forEach { n -> repeat(gap) { _ -> if (it.hasNext()) add(it.next()) }; add(n) }
            it.forEach { add(it) }
        }
    }
}

/** Compares what the recogniser heard with the model answer, word by word and forgiving of spelling. */
object Match {
    data class Result(val heard: String, val words: List<Pair<String, Boolean>>) {
        val score get() = if (words.isEmpty()) 0f else words.count { it.second }.toFloat() / words.size
    }

    fun compare(heard: String, line: Line): Result {
        val target = if (heard.any { it in '\u0900'..'\u097F' }) line.hi else if (heard.any { it in '\u0600'..'\u06FF' }) line.ur else line.ro
        val pool = heard.split(SPLIT).map(::fold).filter { it.isNotEmpty() }.toMutableList()
        val words = target.split(SPLIT).filter { it.isNotBlank() && fold(it).isNotEmpty() }.map { word ->
            val f = fold(word)
            val hit = pool.withIndex().maxByOrNull { similarity(f, it.value) }?.takeIf { similarity(f, it.value) >= 0.7 }
            if (hit != null) pool.removeAt(hit.index)
            word to (hit != null)
        }
        return Result(heard, words)
    }

    /** Letters that Unicode also spells as a plain letter and a mark, without the mark. */
    private val PLAIN: Map<Char, Char> = listOf("آأؤإئۀۂۓ" to "ااواي\u06D5\u06C1\u06D2", "\u0929\u0931\u0934\u0958\u0959\u095A\u095B\u095C\u095D\u095E\u095F" to "नरळकखगजडढफय",
        "àáâãäåçèéêëìíîïñòóôõöùúûüýÿāēīōūḍṭṇṛḥṣśṅṃġẓḳḵḫ" to "aaaaaaceeeeiiiinooooouuuuyyaeioudtnrhssnmgzkkh").flatMap { (from, to) -> from.toList().zip(to.toList()) }.toMap()

    private val SPLIT = Regex("[\\s\\-]+")

    fun fold(s: String): String = s.lowercase().map { PLAIN[it] ?: it }.joinToString("")
        .replace(Regex("[\\u064B-\\u0655\\u0670\\u093C]"), "")   // Urdu vowel marks, nuqta
        .replace('\u0901', '\u0902').replace('ي', 'ی').replace('ك', 'ک').replace('ى', 'ی')
        .replace("ھ", "ہ").replace('ه', 'ہ')
        .filter { it.isLetterOrDigit() || it in '\u0900'..'\u0963' }

    private fun similarity(a: String, b: String): Double {
        val m = Array(a.length + 1) { i -> IntArray(b.length + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
        for (i in 1..a.length) for (j in 1..b.length)
            m[i][j] = minOf(m[i - 1][j] + 1, m[i][j - 1] + 1, m[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        return 1.0 - m[a.length][b.length].toDouble() / maxOf(a.length, b.length, 1)
    }
}
