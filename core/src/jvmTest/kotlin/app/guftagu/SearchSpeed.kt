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
        val book = Dictionary(File("../app/src/main/assets/dictionary/words.tsv").readText())
        println("clips ${clips.size}, lines ${clips.sumOf { it.segments.size }}")
        repeat(3) {
            val (s, made) = measureTimedValue { Search.clips(clips) }
            val (_, first) = measureTimedValue { book.ready() }
            println("made $made, first word search $first")
            for (q in listOf("barsaat", "bahut achha", "train", "بارش", "रेलगाड़ी", "qwxyz")) println(q + " recordings " + q.indices.map { i -> measureTimedValue { s.find(q.take(i + 1)) }.duration.inWholeMicroseconds / 1000.0 } + " words " + q.indices.map { i -> measureTimedValue { book.search(q.take(i + 1)) }.duration.inWholeMicroseconds / 1000.0 } + " found ${s.find(q).size}")
        }
    }
}
