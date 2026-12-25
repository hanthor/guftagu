package app.guftagu

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PacksTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun names(d: File) = d.list().orEmpty().toSet()

    /** Which script a person wrote decides which one the learner is told to doubt. */
    @Test fun hindiRecordingsSayWhichScriptIsMachineMade() {
        for ((id, made) in listOf("a" to "Urdu script", "b" to "Devanagari")) {
            val packs = Packs(tmp.newFolder()) { throw java.io.IOException() }
            packs.install(pack(id = id, more = ""","changes":"Shortened. $made made by machine."""").inputStream())
            assertTrue(packs.clips.isNotEmpty() && packs.clips.all { it.fromHindi == (id == "a") })
        }
    }

    @Test fun installReplaceReloadRemove() {
        val dir = tmp.newFolder(); val packs = Packs(dir)
        packs.install(pack().inputStream())
        assertEquals(2, packs.clips.size); assertTrue(File(packs.clips[0].file!!).exists())
        packs.install(pack(version = 2).inputStream())
        assertEquals(listOf(2), packs.installed.map { it.version }); assertEquals(setOf("test"), names(dir))
        assertEquals(2, Packs(dir).apply { load() }.clips.size)
        packs.remove("../"); packs.remove("test"); assertTrue(names(dir).isEmpty())
    }

    @Test fun badPacksChangeNothing() {
        val dir = tmp.newFolder(); val packs = Packs(dir).apply { install(pack().inputStream()) }
        val bad = mapOf(
            "escapes its folder" to pack(extra = "../evil.ogg"), "another file type" to pack(extra = "run.sh"), "missing sound" to pack(drop = "xa.ogg"),
            "no list" to pack(drop = "clips.txt"), "from the future" to pack(format = 99), "bad id" to pack(id = "../x"), "not a zip" to "hello".toByteArray(), "broken" to pack(clips = "# half | a line\n"),
        )
        for ((why, b) in bad) {
            assertTrue(why, runCatching { packs.install(b.inputStream()) }.isFailure)
            assertEquals(why, setOf("test"), names(dir)); assertEquals(why, 2, packs.clips.size)
        }
        assertFalse(File(dir.parentFile, "evil.ogg").exists())
    }

    @Test fun downloadChecksTheSum() {
        val zip = pack(); val sum = MessageDigest.getInstance("SHA-256").digest(zip).joinToString("") { "%02x".format(it) }
        fun packs(served: ByteArray) = Packs(tmp.newFolder()) { url ->
            when (url) {
                "https://example.org/lib/catalog.json" -> """{"packs":[{"id":"test","title":"T","version":1,"clips":2,"minutes":1,"bytes":${zip.size},"url":"test.zip","sha256":"$sum"}]}""".byteInputStream()
                "https://example.org/lib/test.zip" -> served.inputStream()
                else -> throw IOException(url)
            }
        }
        val good = packs(zip); val offer = good.offers("https://example.org/lib/catalog.json").single()
        var last = 0f; good.download(offer) { last = it }
        assertEquals(1f, last); assertEquals(2, good.clips.size)
        val spoilt = packs(zip.copyOf().also { it[60] = 1 })
        assertTrue(runCatching { spoilt.download(offer) }.isFailure); assertTrue(spoilt.installed.isEmpty())
    }

    /** Downloads the published packs with the app's own code. Slow and online, so only on request: GUFTAGU_LIVE=1 gradle testDebugUnitTest --tests "*published*" */
    @Test fun publishedPacksDownload() {
        org.junit.Assume.assumeTrue(System.getenv("GUFTAGU_LIVE") != null)
        val packs = Packs(tmp.newFolder())
        val offers = packs.offers(BuildConfig.CATALOG)
        assertTrue(offers.isNotEmpty())
        offers.forEach { o -> assertEquals(o.id, o.clips, packs.download(o).clips.size); println("downloaded ${o.id}, ${o.bytes} bytes") }
    }

    @Test fun plainHttpIsRefused() { assertTrue(runCatching { Packs(tmp.newFolder()).offers("http://example.org/catalog.json") }.exceptionOrNull() is IOException) }

    /** With 300 library recordings the suggested length keeps rising after the built-in ones are done. */
    @Test fun theLadderKeepsClimbing() {
        val built = Content { File("src/main/assets/languages/ur/$it").readText() }.clips
        val one = Content.clips(CLIPS).first()
        val library = (0 until 300).map { one.copy(id = "l$it", seconds = 8f + (it * 37 % 300)) }
        val done = HashMap<String, Long>(); val seen = ArrayList<Clip>()
        for (day in 0L until 80) { val c = Ladder.next(built, library, done, day); assertEquals(c, Ladder.next(built, library, done + ("clip:${c.id}" to day), day)); done["clip:${c.id}"] = day; seen += c }
        assertEquals(80, seen.map { it.id }.toSet().size); assertEquals("the app's own first", built.map { it.id }.toSet(), seen.take(built.size).map { it.id }.toSet())
        val lib = seen.drop(built.size).map { it.seconds }.chunked(11).filter { it.size == 11 }.map { it.average() }
        assertEquals("average length rises", lib.sorted(), lib); assertTrue(lib.last() > 200)
        assertNotNull(Ladder.next(built, emptyList(), built.associate { "clip:${it.id}" to 1L }, 99))
    }

    /** Packs that have been built on this machine, if any, must install and be complete. */
    @Test fun builtPacksInstall() {
        val zips = File("../dist").listFiles { f -> f.extension == "zip" }.orEmpty()
        val packs = Packs(tmp.newFolder())
        zips.forEach { z -> z.inputStream().use { packs.install(it) } }
        val words = Words(File("src/main/assets/languages/ur/urdu.txt").readText())
        packs.clips.forEach { c ->
            assertTrue(c.id, c.segments.isNotEmpty() && c.segments.all { it.start < it.end && it.end <= c.seconds + 0.01f && it.line.ur.isNotBlank() && it.line.hi.isNotBlank() })
            (listOf(c.title, c.sub) + c.roles + c.who.split(", ").filter { w -> w.any(Char::isLetter) }).forEach { assertTrue("no Urdu for $it", it in words) }
        }
        assertEquals("ids are unique", packs.clips.size, packs.clips.map { it.id }.toSet().size)
        println("${zips.size} packs, ${packs.clips.size} recordings, ${(packs.clips.sumOf { it.seconds.toDouble() } / 3600)} hours")
    }

    @Test fun placesCanBeTurnedOff() {
        val p = Packs(tmp.newFolder())
        p.install(pack().inputStream()); p.install(pack("hyd", title = "Hyderabad", clips = CLIPS.replace("# xa", "# ha").replace("# xb", "# hb"), sounds = "ha" to "hb").inputStream())
        assertEquals(setOf("Lucknow", "Hyderabad"), p.places.toSet()); assertEquals(4, p.heard(Settings()).size)
        val quiet = Settings(placesOff = setOf("Hyderabad"))
        assertEquals(listOf("xa", "xb"), p.heard(quiet).map { it.id }); assertEquals("nothing is deleted", 4, p.clips.size)
        // Kept in backups; an older backup without it hears everything.
        var saved = ""; Store(null, { 1L }) { saved = it }.update { quiet }
        assertEquals(setOf("Hyderabad"), Store(saved, { 1L }) {}.settings.placesOff)
    }

    @Test fun questionsFromTheRecordingItself() {
        val clips = Content.clips(CLIPS); val others = Content { File("src/main/assets/languages/ur/$it").readText() }.clips
        val q = heardLines(clips[0], others)
        assertTrue(q.isNotEmpty())
        q.forEach { o -> assertEquals(3, o.toSet().size); assertTrue(o[0] in clips[0].segments.map { it.line }); assertTrue(o.drop(1).none { it in clips[0].segments.map { s -> s.line } }) }
    }

    private val made = listOf(Triple("a", "Lucknow", numbered("a", "Lucknow", 1)), Triple("b", "Lucknow", numbered("b", "Lucknow", 2)), Triple("c", "Delhi", numbered("c", "Delhi", 3)), Triple("d", "Delhi", numbered("d", "Delhi", 4)))
    /** A queue that runs at once, on made-up packs; [bad] ones can't be fetched. */
    private inner class Rig(val dir: File = tmp.newFolder(), val file: File = File(tmp.newFolder(), "q.json"), val bad: MutableSet<String> = mutableSetOf(), val wifi: Boolean = true, var time: Long = 1_000_000_000, offered: List<Triple<String, String, ByteArray>> = made, bundled: String? = null) {
        val asked = ArrayList<String>()
        val packs = Packs(dir) { url -> val n = url.substringAfterLast('/').removeSuffix(".zip"); asked += n
            if (n in bad) throw IOException("cut"); if (n == "catalog.json") catalog(offered).byteInputStream() else offered.first { it.first == n }.third.inputStream() }
        val d = Downloads(packs, "https://example.org/catalog.json", file, bundled, { wifi }, now = { time }) { it() }
        init { packs.load(); d.load() }
        val here get() = packs.installed.map { it.id }
    }

    @Test fun oneBadPackDoesntStopTheRest() {
        val r = Rig(bad = mutableSetOf("b")); r.d.look(); assertEquals(listOf("Lucknow", "Delhi"), r.d.places.map { it.title })
        r.d.get(r.d.left)
        assertEquals(listOf("a", "c", "d"), r.here); assertEquals(listOf("b"), r.d.wanted); assertFalse(r.d.running); assertNotNull(r.d.problem); assertTrue(r.d.progress in 0.7f..0.8f)
        r.bad.clear(); r.d.go(); assertEquals(4, r.here.size); assertTrue(r.d.wanted.isEmpty()); assertNull(r.d.problem); assertTrue(r.d.places.all { it.left.isEmpty() && r.d.progress(it) == 1f })
    }

    @Test fun aLostConnectionIsRememberedAndContinuedOnWifi() {
        val r = Rig(bad = mutableSetOf("a", "b", "c", "d")); r.d.look(); r.d.get(r.d.left)
        assertEquals("gives up after two", 3, r.asked.size); assertEquals(4, r.d.wanted.size)
        val mobile = Rig(r.dir, r.file, wifi = false); assertEquals(4, mobile.d.wanted.size); mobile.d.wake(true, emptySet()); assertTrue("not on mobile data", mobile.asked.isEmpty())
        val wifi = Rig(r.dir, r.file); wifi.d.wake(false, emptySet()); assertEquals(4, wifi.here.size)
        val offline = Rig(r.dir, r.file, bad = mutableSetOf("catalog.json")); offline.d.look(); assertEquals("known from before", 4, offline.d.offers.size); assertNotNull(offline.d.problem)
    }

    @Test fun keepingUpFollowsThePlacesYouHave() {
        val r = Rig(); r.d.look(); r.d.get(r.d.offers.filter { it.id == "a" || it.id == "c" }); assertEquals(listOf("a", "c"), r.here)
        fun later(on: Boolean, off: Set<String>, days: Int) = Rig(r.dir, r.file, time = 1_000_000_000L + days * 86_400_000L).also { it.d.wake(on, off) }
        assertTrue("off unless asked for", later(false, emptySet(), 1).asked.isEmpty()); assertTrue("once a day", later(true, emptySet(), 0).asked.isEmpty())
        assertEquals(listOf("a", "b", "c"), later(true, setOf("Delhi"), 2).here)
        // A corrected version replaces the old one, and shows as such.
        val fixed = Rig(r.dir, r.file, offered = made.dropLast(1).map { if (it.first == "a") Triple("a", "Lucknow", numbered("a", "Lucknow", 1, 2)) else it }); fixed.d.look()
        assertTrue(fixed.d.places[0].onlyUpdates); fixed.d.get(fixed.d.places[0].left); assertEquals(2, fixed.packs.installed.first { it.id == "a" }.version)
        fixed.packs.remove(listOf("a", "b")); assertEquals(listOf("c"), fixed.here)
    }

    @Test fun stoppingKeepsWhatArrived() {
        lateinit var d: Downloads
        val packs = Packs(tmp.newFolder()) { url -> if (url.endsWith(".json")) catalog(made).byteInputStream() else { val n = url.substringAfterLast('/').removeSuffix(".zip"); if (n == "b") d.stop(d.queued); made.first { it.first == n }.third.inputStream() } }
        d = Downloads(packs, "https://example.org/catalog.json", File(tmp.newFolder(), "q"), catalog(made.take(1)), background = { it() }).also { it.load() }
        assertEquals("known without going online", 1, d.left.size); d.look(); d.get(d.left)
        assertEquals(listOf("a"), packs.installed.map { it.id }); assertTrue(d.wanted.isEmpty()); assertFalse(d.running); assertNull(d.problem)
    }

    /** Names come with the app, better ones with the list of packs, and a damaged or older file changes nothing. */
    @Test fun titlesArriveBesideTheList() {
        fun names(v: Int, n: String) = "# version $v\nn1a | food | $n | نام | नाम\nn3b | law! | A rule | اصول | नियम\n"
        val dir = tmp.newFolder(); val file = File(tmp.newFolder(), "q"); var there = names(2, "Rice at home"); var listed = there; var fetched = 0
        fun phone(withApp: String?) = Packs(dir) { u -> if (u.endsWith("catalog.json")) catalog(made, titles = listed).byteInputStream() else if (u.endsWith("titles.txt")) { fetched++; there.byteInputStream() } else made.first { u.endsWith("/${it.first}.zip") }.third.inputStream() }
            .let { p -> p.load(); p to Downloads(p, "https://example.org/catalog.json", file, titles = withApp, background = { it() }).also { it.load() } }
        val (p, d) = phone(names(1, "Rice")); d.look(); d.get(d.left)
        fun name(p: Packs) = p.clips.first { it.id == "n1a" }.name?.en
        assertEquals("Rice at home", name(p)); assertTrue(p.clips.first { it.id == "n3b" }.held); assertNull(p.clips.first { it.id == "n2a" }.name); assertEquals(1, fetched)
        val (again, _) = phone(names(1, "Rice")); assertEquals("kept for the next start, offline too", "Rice at home", name(again))
        val (newer, d3) = phone(names(3, "Biryani")); assertEquals("a newer app wins", "Biryani", name(newer)); d3.look(); assertEquals("nothing older is fetched", 1, fetched); assertEquals("Biryani", name(newer))
        listed = names(4, "Good"); there = names(4, "Tampered"); val (safe, d4) = phone(null); d4.look(); assertEquals("not what the list promised", "Rice at home", name(safe)); assertNull("and nobody is bothered with it", d4.problem)
    }

    @Test fun aPlaceIsKnownBeforeItsPackIsHere() {
        val zip = numbered("a", "Lucknow", 1); val offers = catalog(listOf(Triple("a", "Uttar Pradesh", zip), Triple("b", "Delhi", zip), Triple("c", "Delhi", zip), Triple("d", "Bihar", zip)), mapOf("a" to "Ayodhya", "b" to "Central Delhi", "c" to "New Delhi"), 20)
        val d = Downloads(Packs(tmp.newFolder()), "https://example.org/catalog.json", File(tmp.newFolder(), "q"), offers, background = { it() }).also { it.load() }
        assertEquals("a pack from an older list has no places", listOf("Delhi" to 40, "Ayodhya" to 20), d.towns); assertEquals(listOf("b", "c"), d.from("Delhi").map { it.id }); assertTrue(d.from("Mau").isEmpty())
    }

    /** The titles the app is built with: whole, short, in the right scripts, and careful. */
    @Test fun titlesAreInOrder() {
        val text = File("../library/titles.txt").readText(); val l = Labels(text); val rows = text.lines().filter { it.isNotBlank() && it[0] != '#' }
        assertTrue(l.version > 0); assertEquals("every line can be read, and none is there twice", rows.size, l.all.size)
        val known = Labels.TOPICS.values.flatten().toSet() + Course.INTERESTS.values.flatten() + Labels.SENSITIVE + "people"
        l.all.forEach { (id, t) -> assertTrue("$id ${t.name.en}", t.name.en.split(" ").size in 2..6); assertFalse("$id ${t.name.ur}", Regex("[A-Za-z\\u0900-\\u097f]").containsMatchIn(t.name.ur)); assertFalse("$id ${t.name.hi}", Regex("[A-Za-z\\u0600-\\u06ff]").containsMatchIn(t.name.hi)); assertTrue("$id ${t.tags - known}", known.containsAll(t.tags)) }
        assertEquals("no two alike", l.all.size, l.all.values.map { it.name.en.lowercase() }.toSet().size)
        val list = org.json.JSONObject(File("../library/catalog.json").readText()); val said = list.getJSONObject("titles")
        assertEquals("run titles.py stamp", l.version, said.getInt("version")); assertEquals("run titles.py stamp", MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }, said.getString("sha256"))
        val packs = list.getJSONArray("packs"); val words = Words(File("src/main/assets/languages/ur/urdu.txt").readText())
        for (i in 0 until packs.length()) packs.getJSONObject(i).let { p -> val f = p.getJSONObject("from"); assertEquals(p.getString("id"), p.getInt("clips"), f.keys().asSequence().sumOf { f.getInt(it) }) }
        val d = Downloads(Packs(tmp.newFolder()), "https://example.org/catalog.json", File(tmp.newFolder(), "q"), list.toString(), background = { it() }).also { it.load() }
        println(d.towns); assertTrue(d.towns.size > 5); d.towns.forEach { (p, _) -> assertTrue("no Urdu for $p", Places.shown(p) in words) }
        Course.INTERESTS.keys.forEach { println("$it: ${l.count(it)}") }
    }

    companion object {
        const val CLIPS = """# xa | 1 | Cooking | Lucknow | Woman, 18-30 | 12.0
@ آپ کو کیا پکانا پسند ہے؟ | आपको क्या पकाना पसंद है?
= 0.25 | 6.00 | مجھے بریانی پکانا بہت پسند ہے | मुझे बिरयानी पकाना बहुत पसंद है | | 
= 6.10 | 11.80 | سب سے پہلے پیاز کو اچھی طرح بھونتی ہوں | सबसे पहले प्याज़ को अच्छी तरह भूनती हूँ | | 
# xb | 4 | Phone call | Mau | Two people | 80.0 | First speaker | Second speaker
= 0.20 | 2.00 | A: ہیلو جی آپ کون بول رہے ہیں | A: हैलो जी आप कौन बोल रहे हैं | | 
= 2.10 | 79.00 | B: جی میں دکان سے بول رہا ہوں | B: जी मैं दुकान से बोल रहा हूँ | | 
"""
        /** A pack whose two recordings have ids of their own. */
        fun numbered(id: String, title: String, n: Int, version: Int = 1) = pack(id, version, title = title, clips = CLIPS.replace("# xa", "# n${n}a").replace("# xb", "# n${n}b"), sounds = "n${n}a" to "n${n}b")
        /** [from] says where each pack's recordings are from; [titles] is the file of titles beside the catalogue. */
        fun catalog(packs: List<Triple<String, String, ByteArray>>, from: Map<String, String> = emptyMap(), clips: Int = 2, titles: String? = null) = """{"packs":[${packs.joinToString { (id, title, zip) ->
            val v = Regex("\"version\":(\\d+)").find(java.util.zip.ZipInputStream(zip.inputStream()).run { nextEntry; readBytes().decodeToString() })!!.groupValues[1]
            """{"id":"$id","title":"$title","version":$v,"clips":$clips,${from[id]?.let { "\"from\":{\"$it\":$clips}," }.orEmpty()}"minutes":2,"bytes":${zip.size},"url":"$id.zip","sha256":"${sum(zip)}"}""" }}]${titles?.let { ""","titles":{"version":${Labels(it).version},"url":"titles.txt","sha256":"${sum(it.toByteArray())}"}""" }.orEmpty()}}"""
        private fun sum(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
        fun pack(id: String = "test", version: Int = 1, format: Int = 1, clips: String = CLIPS, extra: String? = null, drop: String = "", title: String = "Lucknow", more: String = "", sounds: Pair<String, String> = "xa" to "xb", all: List<String> = sounds.toList()): ByteArray {
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { z ->
                val files = linkedMapOf("pack.json" to """{"format":$format,"id":"$id","version":$version,"title":"$title","credit":"Someone","source":"https://example.org","licence":"CC BY 4.0"$more}""", "clips.txt" to clips)
                all.forEach { files["$it.ogg"] = "sound" }
                if (extra != null) files[extra] = "x"
                (files - drop).forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()) }
            }
            return out.toByteArray()
        }
    }
}
