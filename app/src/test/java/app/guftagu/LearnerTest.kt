package app.guftagu

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Lives through two months as learners of each level, with the published recordings, and prints what each day brings. Only on request: GUFTAGU_PACKS=folder of pack zips. */
class LearnerTest {
    private val content = Content { File("src/main/assets/languages/ur/$it").readText() }

    @Test fun twoMonths() {
        val zips = System.getenv("GUFTAGU_PACKS"); assumeTrue(zips != null)
        val dir = File(zips!!, "installed"); val packs = Packs(dir)
        if (dir.list().orEmpty().isEmpty()) { dir.mkdirs(); File(zips).listFiles { f -> f.extension == "zip" }!!.forEach { f -> f.inputStream().use(packs::install) } } else packs.load()
        packs.label(File("../library/titles.txt").readText())
        val library = packs.clips.filter { it.seconds >= Content.SHORT }
        val out = StringBuilder("${library.size} recordings, ${library.count { it.file!!.contains("-hindi") }} Hindi\n")
        for (w in listOf(700, 900, 1100, 1500, 2600)) out.append("need up to $w and 5 to 30 s: ${library.count { it.need(content.common) <= w && it.seconds in 5f..30f }}, to 60 s: ${library.count { it.need(content.common) <= w && it.seconds in 5f..60f }}\n")
        // Words each really knows, which may differ from what they said.
        for ((name, level, knows, set) in listOf(
            Who("just starting", 1, 700, Settings(level = 1)), Who("getting by", 2, 1500, Settings(level = 2)),
            Who("comfortable, Urdu, history", 3, 2800, Settings(level = 3, lean = "ur", interests = setOf("History and language"))),
            Who("comfortable, Hindi, food and work", 3, 2800, Settings(level = 3, lean = "hi", interests = setOf("Food", "Work and study"))),
            Who("getting by, wants Ayodhya", 2, 1500, Settings(level = 2, place = "Ayodhya")), Who("comfortable, wants Ayodhya and food", 3, 2800, Settings(level = 3, place = "Ayodhya", interests = setOf("Food"))),
            Who("very comfortable", 4, 6000, Settings(level = 4)), Who("says comfortable, really a beginner", 3, 900, Settings(level = 3)), Who("skipped", 0, 2500, Settings()))) {
            // One run says little by itself, since a single recording changes all that follow; so begin on eight different days and write out the first.
            val runs = mutableListOf<Int>(); val causes = mutableMapOf<String, Int>(); val chosen = mutableMapOf<Why, Int>(); var easy = 0; val lengths = mutableListOf<Int>()
            for (start in 0 until 8) {
            var day = 20000L + start; val s = Store(null, { day }) {}; s.update { set }
            if (start == 0) out.append("\n== $name\n"); var hard = 0; var run = 0; var worst = 0; var repeats = 0; val places = mutableMapOf<String, Int>(); val whys = mutableMapOf<Why, Int>()
            repeat(60) { d ->
                val p = Course.plan(content, library, s); val c = p.clip; val aim = Ladder.aim(content, library, s); val need = aim.copy(fast = 1f).load(c)
                places.merge(Places.of(c.sub), 1, Int::plus); whys.merge(p.why.why, 1, Int::plus); org.junit.Assert.assertFalse("waits for a check: ${c.id}", c.held)
                val again = "clip:${c.id}" in s.finished; if (again) repeats++
                // A second listen is easier than the first, and they learn a little every day.
                val able = knows * (1 + d / 120f) * if (again) 1.4f else 1f
                val felt = if (need > able * 1.3 || c.seconds > able / 25f) Felt.HARD else if (need < able * 0.5) Felt.EASY else Felt.RIGHT
                chosen.merge(p.why.why, 1, Int::plus); if (felt == Felt.EASY) easy++; if (d == 59) lengths += c.seconds.toInt()
                if (felt == Felt.HARD) { causes.merge("${p.why.why} ${if (need > able * 1.3) "words" else "length"}", 1, Int::plus); hard++; run++; worst = maxOf(worst, run) } else run = 0
                if (start == 0 && (d < 14 || d % 6 == 0)) out.append("%2d %-26s %4.0fs need %4d (aim %3.0fs %4d) %s %-5s work %-14s unit %s\n".format(d + 1, (c.name?.en ?: c.title).take(26), c.seconds, need, aim.seconds, aim.words, if (c.file == null) "own  " else if (c.file!!.contains("-hindi")) "hindi" else "urdu ", felt, p.work, p.unit?.id))
                s.rate(c.id, felt, 1, 1); s.finish("clip:${c.id}"); s.finish(p.work); s.finish(p.story)
                Queue.build(content, s.memory, s.playedDialogues(), 0, s.settings.newPerDay, day, unit = "").forEach { s.grade(it, Grade.GOOD) }
                day++
            }
            runs += hard; if (start == 0) out.append("hard $hard of 60, longest run $worst, heard again $repeats, places ${places.entries.sortedByDescending { it.value }.take(4)}, why $whys\n")
            }
            out.append("hard over eight starts: ${runs.average()} of 60, from ${runs.min()} to ${runs.max()}\n")
            out.append("  hard, by why it was chosen and what made it so: ${causes.entries.sortedByDescending { it.value }}, chosen $chosen, too easy ${easy / 8f} of 60, last lengths $lengths\n")
        }
        File("build/learners.txt").writeText(out.toString())
    }
    /** Someone who knows some rare words and misses some common ones: does the app find out which, over three months of recordings? Prints how often it is right about a word they know against one they don't. */
    @Test fun findsOutWhichWords() {
        val zips = System.getenv("GUFTAGU_PACKS"); assumeTrue(zips != null)
        val packs = Packs(File(zips!!, "installed")).also { it.load() }; val library = packs.clips.filter { it.seconds >= Content.SHORT }; val common = content.common; val out = StringBuilder()
        for ((level, knows) in listOf(1 to 700, 2 to 1500, 3 to 2800, 4 to 5000)) { val rnd = kotlin.random.Random(level)
            fun normal() = kotlin.math.sqrt(-2 * kotlin.math.ln(1 - rnd.nextDouble())) * kotlin.math.cos(2 * Math.PI * rnd.nextDouble())
            val known = common.filter { it.value * kotlin.math.exp(0.7 * normal()) < knows }.keys
            var day = 20000L; val s = Store(null, { day }) {}; s.update { it.copy(level = level) }; val met = mutableSetOf<String>(); var hard = 0
            repeat(90) { val c = Course.plan(content, library, s).clip; var bad = 0; val words = Ladder.aim(content, library, s, reach = false).words
                c.segments.forEach { g -> val w = Content.words(g.line.ur).filter { it in common }.toSet(); met += w; val not = w.count { it !in known }
                    // A piece with one new word often passes; they don't always say what stopped them.
                    if (not == 0 || not == 1 && rnd.nextFloat() < 0.4f) Lexicon.followed(s, common, listOf(g.line)) else { bad++; if (rnd.nextFloat() < 0.6f) Lexicon.stopped(s, common, listOf(g.line), words) } }
                val felt = if (bad * 2 > c.segments.size) Felt.HARD else if (bad == 0) Felt.EASY else Felt.RIGHT; if (felt == Felt.HARD) hard++
                s.rate(c.id, felt, 1, 1); s.finish("clip:${c.id}"); day++ }
            val words = Ladder.aim(content, library, s, reach = false).words
            fun right(of: Collection<String>, score: (String) -> Float): Double { val a = of.filter { it in known }.map(score); val b = of.filter { it !in known }.map(score); return a.sumOf { x -> b.sumOf { y -> if (x > y) 1.0 else if (x == y) 0.5 else 0.0 } } / (a.size.toDouble() * b.size) }
            val by = right(met) { -common.getValue(it).toFloat() }; val now = right(met) { Lexicon.chance(common.getValue(it), words, s.words[it], day) }
            val learning = Lexicon.learning(s, common, words)
            out.append("knows $knows (${known.size} words): met ${met.size}, of them unknown ${met.count { it !in known }}; right by rank %.3f, by the engine %.3f; says ${Lexicon.size(s, common, words)} known, level guess $words; learning ${learning.size}, truly unknown ${learning.count { it !in known }}; hard $hard of 90\n".format(by, now)) }
        File("build/words.txt").writeText(out.toString())
    }
    /** The app and agent/corpus.py must spell alike. GUFTAGU_ROMAN=file of Devanagari, a tab and what the server makes of it. */
    @Test fun romanAgreesWithTheServer() {
        val f = System.getenv("GUFTAGU_ROMAN"); assumeTrue(f != null)
        val bad = File(f!!).readLines().filter { val (hi, ro) = it.split("\t"); Roman.of(hi) != ro }; org.junit.Assert.assertTrue("${bad.size}: ${bad.take(3).map { it + " / " + Roman.of(it.substringBefore("\t")) }}", bad.isEmpty())
    }
    private data class Who(val name: String, val level: Int, val knows: Int, val set: Settings)
}
