package app.guftagu

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.Path.Companion.toPath
import okio.buffer
import okio.source
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The content measured against the goals, by the app's own rules for levels, and written to docs/goals.md.
 * The same files always give the same report, and this test fails when the report is out of date.
 *
 *   GOALS_WRITE=1 gradle :core:jvmTest --tests app.guftagu.GoalsTest --rerun                      after changing content
 *   GOALS_PACKS=/folder/of/packs GOALS_WRITE=1 gradle :core:jvmTest --tests app.guftagu.GoalsTest --rerun   after changing packs or level rules
 */
class GoalsTest {
    private val content = Content { testFiles.getValue(it) }
    private val measured = File("../library/levels.tsv")
    private val report = File("../docs/goals.md")

    /** Hours of listening the framework gives each level (docs/approaches.md). Level 6 has no number. */
    private val hours = mapOf(1 to 100, 2 to 150, 3 to 250, 4 to 500, 5 to 500)

    /** Recordings, or videos, of one level, leaning and topic's unit. */
    private data class Row(val source: String, val level: Int, val side: String, val unit: String, val items: Int, val seconds: Int)

    private fun side(register: IntRange) = when { register.first >= 3 -> "Urdu"; register.last <= 1 -> "Hindi"; else -> "either" }
    private fun unit(clip: Clip) = content.course.find { clip.title in it.topics }?.id ?: "-"

    private fun rows(source: String, clips: List<Clip>) = clips.filter { !it.held && it.seconds >= Content.SHORT }
        .groupBy { Triple(Curriculum.clipPhase(it, content.common, content.pace), side(Curriculum.clipRegister(it, content.metadata).let { r -> r..r }), unit(it)) }
        .map { (k, v) -> Row(source, k.first, k.second, k.third, v.size, v.sumOf { it.seconds.toDouble() }.toInt()) }

    /** The downloadable packs, as last measured: each with the checksum it was measured at. */
    private fun catalog(): Map<String, String> = Json.parseToJsonElement(File("../library/catalog.json").readText()).jsonObject.getValue("packs").jsonArray
        .associate { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("sha256").jsonPrimitive.content }

    private fun measure(folder: File) {
        val dir = File("build/goals-packs").apply { deleteRecursively(); mkdirs() }
        val packs = Packs(dir.absolutePath.toPath()) { File(it).source().buffer() }.also { it.load() }
        val seen = HashSet<String>(); val out = StringBuilder("# Recordings in the downloadable packs, by the app's level rules. Written by GoalsTest.\n# pack\tsha256\tlevel\tside\tunit\trecordings\tseconds\n")
        for ((id, sha) in catalog().toSortedMap()) {
            val zip = folder.listFiles().orEmpty().filter { it.name.startsWith("$id-v") && it.extension == "zip" }.maxByOrNull { it.name } ?: error("No download for $id in $folder")
            packs.install(zip.source().buffer())
            val new = packs.heard(Settings()).filter { seen.add(it.id) }
            rows(id, new).sortedWith(compareBy({ it.level }, { it.side }, { it.unit })).forEach { out.appendLine("$id\t$sha\t${it.level}\t${it.side}\t${it.unit}\t${it.items}\t${it.seconds}") }
        }
        measured.writeText(out.toString())
    }

    private fun hrs(seconds: Int) = String.format(Locale.ROOT, "%.1f", seconds / 3600.0)
    private fun mark(met: Boolean) = if (met) "✅" else "❌"

    private fun write(): String {
        val lines = measured.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split("\t") }
        assertEquals(catalog().toSortedMap(), lines.associate { it[0] to it[1] }.toSortedMap(), "library/levels.tsv is out of date: measure the packs again with GOALS_PACKS (see GoalsTest)")
        val packs = lines.map { Row("packs", it[2].toInt(), it[3], it[4], it[5].toInt(), it[6].toInt()) }
        val all = packs +
            rows("app", content.clips) +
            content.watch.map { Row("videos", Curriculum.watchPhase(it, content.metadata), when (it.register) { "ur" -> "Urdu"; "both" -> "either"; else -> "Hindi" }, "-", 1, it.minutes * 60) } +
            content.books.map { Row("books", Curriculum.bookPhase(it.id, content.metadata), "Urdu", "-", 1, it.clip.seconds.toInt()) }
        fun at(level: Int, source: String? = null, side: String? = null) = all.filter { it.level == level && (source == null || it.source == source) && (side == null || it.side == side) }.sumOf { it.seconds }

        var met = 0; var goals = 0
        fun goal(ok: Boolean): String { goals++; if (ok) met++; return mark(ok) }

        val levels = StringBuilder("| Level | Goal, hours | Have | Short | Days at ${Flow.GOAL} min | Videos | Books | In the app | Packs | Urdu | Hindi | Either | Met |\n|---|---|---|---|---|---|---|---|---|---|---|---|---|\n")
        for ((level, want) in hours) {
            val have = at(level)
            levels.appendLine("| $level | $want | ${hrs(have)} | ${hrs(maxOf(0, want * 3600 - have))} | ${have / (Flow.GOAL * 60)} | ${hrs(at(level, "videos"))} | ${hrs(at(level, "books"))} | ${hrs(at(level, "app"))} | ${hrs(at(level, "packs"))} | ${hrs(at(level, side = "Urdu"))} | ${hrs(at(level, side = "Hindi"))} | ${hrs(at(level, side = "either"))} | ${goal(have >= want * 3600)} |")
        }

        val rules = StringBuilder("| Goal | Target | Have | Met |\n|---|---|---|---|\n")
        fun rule(name: String, want: Double, have: Double, unit: String) = rules.appendLine("| $name | ${String.format(Locale.ROOT, "%.0f", want)} $unit | ${String.format(Locale.ROOT, "%.1f", have)} $unit | ${goal(have >= want)} |")
        rule("Enough to hear before level 2 (levels 1 and 2 together)", 20.0, (at(1) + at(2)) / 3600.0, "h")
        rule("Picture book reading that works offline (levels 1 and 2)", 15.0, (at(1, "books") + at(2, "books")) / 60.0, "min")

        val units = StringBuilder("| Unit | Checked (3) | Downloadable (30) | Conversation (1) | Story (1) | Speaking topic (1) | Phrases (10) | Met |\n|---|---|---|---|---|---|---|---|\n")
        for (u in content.course) {
            val more = packs.filter { it.unit == u.id }.sumOf { it.items }
            val ok = u.clips.size >= 3 && more >= 30 && u.talks.isNotEmpty() && u.stories.isNotEmpty() && u.speaking.isNotEmpty() && u.phrases.size >= 10
            units.appendLine("| ${u.title} | ${u.clips.size} | $more | ${u.talks.size} | ${u.stories.size} | ${u.speaking.size} | ${u.phrases.size} | ${goal(ok)} |")
        }

        return """# Content against the goals

Written by [`GoalsTest`](../core/src/jvmTest/kotlin/app/guftagu/GoalsTest.kt) from the content itself. Don't edit it: change the content, then run `GOALS_WRITE=1 gradle :core:jvmTest --tests app.guftagu.GoalsTest --rerun`. The tests fail while it is out of date.

**$met of $goals goals met.**

## Listening at each level

Real people only, each recording or video counted once, at the level the app gives it. The hours are the framework's, for writing and finding content; learners never see them.

$levels
## Other goals

$rules
## Each unit of the course

As set out in [content-plan.md](content-plan.md#what-each-unit-should-have).

$units
## Not measured

- Whether anything is good: nobody has listened to all the packs, or watched all the videos.
- Shows and interviews outside the app, whose lengths we don't record.
- Lines read by the phone's voice, which aren't a person's.
- Whether learners learn. That needs learners.
"""
    }

    @Test fun theReportIsWhatTheContentSays() {
        System.getenv("GOALS_PACKS")?.let { measure(File(it)) }
        val now = write()
        if (System.getenv("GOALS_WRITE") != null) report.writeText(now)
        assertEquals(report.takeIf { it.isFile }?.readText(), now, "docs/goals.md is out of date: see GoalsTest")
    }
}
