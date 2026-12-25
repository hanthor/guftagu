package app.guftagu

import java.io.File
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.time.measureTimedValue

/** How long searching takes over the published recordings: GUFTAGU_PACKS=folder of pack zips. Prints only, since computers differ. */
class SearchSpeed {
    @Test fun `each letter typed`() {
        val packs = File(System.getenv("GUFTAGU_PACKS") ?: return); val labels = Labels(File("../library/titles.txt").readText())
        val clips = packs.listFiles()!!.filter { it.extension == "zip" }.sorted().flatMap { z -> ZipFile(z).use { f -> Content.clips(f.getInputStream(f.getEntry("clips.txt")).reader().readText()) } }.map(labels::on)
        val book = Dictionary(File("../app/src/main/assets/languages/ur/dictionary/words.tsv").readText())
        println("clips ${clips.size}, lines ${clips.sumOf { it.segments.size }}")
        val common = File("../app/src/main/assets/languages/ur/common.txt").readLines().filter { it.isNotBlank() }.mapIndexed { i, w -> w to i }.toMap()
        for (w in listOf(Line("آپ", "आप", "aap", ""), Line("گھر", "घर", "ghar", ""), Line("ہاتھی", "हाथी", "haathi", ""))) repeat(2) {
            val (a, one) = measureTimedValue { Examples.find(w.ur, clips, common, 3000) }; val (b, all) = measureTimedValue { Examples.of(book.find(w)?.let(book::forms) ?: Forms(w), w, clips, common, 3000) }
            println("${w.ro} said as it stands $one (${a.size}), in any form $all (${b.size}), first ${b.take(3).map { it.clip.id }} ${a.hashCode() * 31 + b.hashCode()}")
        }
        repeat(3) {
            val (s, made) = measureTimedValue { Search.clips(clips) }
            val (_, first) = measureTimedValue { book.ready() }
            println("made $made, first word search $first")
            for (q in listOf("barsaat", "bahut achha", "train", "بارش", "रेलगाड़ी", "qwxyz")) println(q + " recordings " + q.indices.map { i -> measureTimedValue { s.find(q.take(i + 1)) }.duration.inWholeMicroseconds / 1000.0 } + " words " + q.indices.map { i -> measureTimedValue { book.search(q.take(i + 1)) }.duration.inWholeMicroseconds / 1000.0 } + " found ${s.find(q).size}")
        }
    }
}
