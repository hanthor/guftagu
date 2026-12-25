package app.guftagu

import okio.Buffer
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import kotlin.random.Random
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** The download queue as both phones use it. */
class DownloadsTest {
    private val fs = FileSystem.SYSTEM
    private val top = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "guftagu-queue-${Random.nextLong().toULong()}"
    private val file = top / "q.json"
    private val made = listOf("a", "b", "c", "d").associateWith { testPack(id = it) }
    private val list = """{"packs":[${made.entries.joinToString { (id, zip) ->
        """{"id":"$id","title":"Lucknow","version":1,"clips":2,"minutes":1,"bytes":${zip.size},"url":"$id.zip","sha256":"${Buffer().write(zip).sha256().hex()}"}""" }}]}"""

    @BeforeTest fun start() = fs.createDirectories(top)
    @AfterTest fun tidy() = fs.deleteRecursively(top)

    /** A queue that runs at once; [bad] files can't be fetched, and [fetching] hears of each that is asked for. */
    private inner class Rig(vararg bad: String, wifi: Boolean = true, bundled: String? = null, dir: Path = top / "packs", background: (() -> Unit) -> Unit = { it() }, fetching: Rig.(String) -> Unit = {}) {
        val bad = bad.toMutableSet()
        val asked = mutableListOf<String>()
        var onMobile = !wifi
        val packs = Packs(dir) { url ->
            val n = url.substringAfterLast('/').removeSuffix(".zip"); asked += n; fetching(n)
            if (n in this.bad) throw IOException("cut")
            if (n == "catalog.json") Buffer().writeUtf8(list) else Buffer().write(made.getValue(n))
        }
        val d = Downloads(packs, "https://example.org/catalog.json", file, bundled, { !onMobile }, { onMobile }, background = background)
        val here get() = packs.installed.map { it.id }
        init { packs.load(); d.load() }
    }

    @Test fun oneBadPackDoesntStopTheRest() {
        val r = Rig("b"); r.d.look(); r.d.get(r.d.left)
        assertEquals(listOf("a", "c", "d"), r.here); assertEquals(listOf("b"), r.d.wanted); assertFalse(r.d.running); assertEquals(Packs.FAILED, r.d.problem)
        r.bad.clear(); r.d.go()
        assertEquals(4, r.here.size); assertTrue(r.d.wanted.isEmpty()); assertNull(r.d.problem); assertEquals(1f, r.d.progress(r.d.places.single()))
    }

    @Test fun aQueueCutShortIsContinuedLater() {
        val cut = Rig("b", "c", "d"); cut.d.look(); cut.d.get(cut.d.left)
        assertEquals(listOf("catalog.json", "a", "b", "c"), cut.asked, "gives up after two"); assertEquals(listOf("b", "c", "d"), cut.d.wanted)
        val mobile = Rig(wifi = false); assertEquals(listOf("b", "c", "d"), mobile.d.wanted)
        mobile.d.wake(true, emptySet()); assertTrue(mobile.asked.isEmpty(), "not on mobile data"); assertFalse(mobile.d.running)
        val wifi = Rig(); wifi.d.wake(false, emptySet())
        assertEquals(listOf("a", "b", "c", "d"), wifi.here); assertFalse("a" in wifi.asked, "already here"); assertTrue(wifi.d.wanted.isEmpty())
        assertTrue(Rig().d.wanted.isEmpty())
    }

    /** What the welcome asks for waits for Wi-Fi, and then comes by itself. */
    @Test fun whatIsAskedForLaterWaitsForWifi() {
        val r = Rig(wifi = false, bundled = list); r.d.later(r.d.left); assertTrue(r.asked.isEmpty(), "no mobile data"); assertEquals(4, r.d.wanted.size); assertFalse(r.d.running); assertNull(r.d.problem)
        r.onMobile = false; r.d.wake(false, emptySet()); assertEquals(4, r.here.size)
        val wifi = Rig(bundled = list, dir = top / "wifi"); wifi.d.later(wifi.d.left); assertEquals(4, wifi.here.size)
    }

    @Test fun stoppingKeepsWhatArrived() {
        val r = Rig { if (it == "b") d.stop(d.queued) }; r.d.look(); r.d.get(r.d.left)
        assertEquals(listOf("a"), r.here); assertTrue(r.d.wanted.isEmpty()); assertFalse(r.d.running); assertNull(r.d.problem)
        assertTrue(Rig().d.wanted.isEmpty())
    }

    /** As Android's org.json wrote it up to version 1.11, slashes and all. */
    @Test fun aQueueSavedByAnOlderVersionStillLoads() {
        val old = list.replace("\"url\":\"", "\"url\":\"https://example.org/").replace("\"", "\\\"").replace("/", "\\/")
        fs.write(file) { writeUtf8("""{"checked":1700000000000,"catalog":"$old","wanted":["b","gone","d"]}""") }
        fs.write(top / "q.json.titles") { writeUtf8("# version 7\nxa | food | Rice at home | نام | नाम\n") }
        val r = Rig(); assertEquals(4, r.d.offers.size); assertEquals("https://example.org/a.zip", r.d.offers[0].url)
        assertEquals(listOf("b", "d"), r.d.wanted); assertEquals(7, r.packs.labels.version)
        r.d.go(); assertEquals(listOf("b", "d"), r.here)
    }

    @Test fun anUnreadableQueueIsEmpty() {
        for (text in listOf(null, "", "{\"wanted\":[\"a\"", "[]", "{}", """{"checked":"x","catalog":[],"wanted":"a"}""", """{"checked":null,"catalog":null,"wanted":[null,{}]}""")) {
            if (text != null) fs.write(file) { writeUtf8(text) }
            val r = Rig(bundled = list); assertTrue(r.d.wanted.isEmpty(), text); assertEquals(4, r.d.offers.size, text)
        }
    }

    /** The phone cuts the connection of an app that was left, and the worker hears of it only after the app is back. */
    @Test fun comingBackDuringADownloadTriesItAgain() {
        for (cut in listOf("a", "catalog.json")) {
            var once = false
            val r = Rig(bundled = list, dir = top / cut) { if (it == cut) if (!once) { once = true; bad += it; d.wake(false, emptySet()) } else bad -= it }
            r.d.get(r.d.left.take(1))
            assertEquals(2, r.asked.count { it == cut }, cut); assertEquals(listOf("a"), r.here, cut)
            assertTrue(r.d.wanted.isEmpty(), cut); assertFalse(r.d.running, cut); assertNull(r.d.problem, cut)
        }
    }

    @Test fun comingBackContinuesWhatWasAskedForOnMobileData() {
        var once = false
        val r = Rig(wifi = false, bundled = list) { if (it == "a") if (!once) { once = true; bad += it; d.wake(false, emptySet()) } else bad -= it }
        r.d.get(r.d.left.take(1))
        assertEquals(listOf("a"), r.here); assertFalse(r.d.running)
    }

    @Test fun comingBackTriesAgainOnlyOnceAndOnlyOnWifi() {
        val r = Rig("a", bundled = list) { if (it == "a" && asked.count { n -> n == "a" } == 1) d.wake(false, emptySet()) }
        r.d.get(r.d.left.take(1))
        assertEquals(2, r.asked.count { it == "a" }); assertFalse(r.d.running); assertEquals(Packs.FAILED, r.d.problem)
        val away = Rig("a", bundled = list, dir = top / "away") { if (it == "a") { onMobile = true; d.wake(false, emptySet()) } }
        away.d.go()
        assertEquals(listOf("catalog.json", "a"), away.asked); assertFalse(away.d.running)
    }

    /** Saves a queue of all four packs with nothing fetched. */
    private fun cutShort() = Rig("a", "b", "c", "d").run { d.look(); d.get(d.left) }

    @Test fun aQueueThatContinuesByItselfStopsAtMobileData() {
        cutShort()
        val r = Rig { if (it == "a") onMobile = true }; r.d.wake(false, emptySet())
        assertEquals(listOf("a"), r.here); assertEquals(listOf("b", "c", "d"), r.d.wanted); assertFalse(r.d.running); assertNull(r.d.problem)
        r.d.go(); assertEquals(4, r.here.size, "asked for on mobile data")
    }

    @Test fun newRecordingsFetchedByThemselvesStopAtMobileData() {
        Rig().run { d.look(); d.get(d.left.take(1)) }
        fs.delete(file)
        val r = Rig { if (it == "b") onMobile = true }; r.d.wake(true, emptySet())
        assertEquals(listOf("a", "b"), r.here); assertEquals(listOf("c", "d"), r.d.wanted); assertFalse(r.d.running)
    }

    @Test fun onlyWhatWasAskedForOnMobileDataUsesIt() {
        val wifi = Rig(bundled = list) { if (it == "a") onMobile = true }; wifi.d.get(wifi.d.left)
        assertEquals(listOf("a"), wifi.here, "the learner saw no warning"); assertEquals(3, wifi.d.wanted.size); assertFalse(wifi.d.running)
        val mobile = Rig(wifi = false, bundled = list, dir = top / "mobile"); mobile.d.get(mobile.d.left)
        assertEquals(4, mobile.here.size)
    }

    @Test fun askingOnMobileDataDuringARunAllowsIt() {
        cutShort()
        val r = Rig { if (it == "a") { onMobile = true; d.go() } }; r.d.wake(false, emptySet())
        assertEquals(4, r.here.size)
    }

    @Test fun askingForOnePackOnMobileDataLeavesTheRestHeld() {
        cutShort()
        val r = Rig(wifi = false); r.d.stop(r.d.queued.filter { it.id == "c" })
        r.d.get(r.d.left.filter { it.id == "c" })
        assertEquals(listOf("c"), r.here); assertEquals(listOf("a", "b", "d"), r.d.wanted); assertFalse(r.d.running); assertNull(r.d.problem)
        r.d.go(); assertEquals(4, r.here.size, "Continue asks for all of them")
    }

    @Test fun askingForOnePackDuringARunLeavesTheRestHeld() {
        val r = Rig(bundled = list) { if (it == "a") { onMobile = true; d.get(d.left.filter { o -> o.id == "c" }) } }
        r.d.get(r.d.left.filter { it.id != "c" })
        assertEquals(listOf("a", "c"), r.here); assertEquals(listOf("b", "d"), r.d.wanted); assertFalse(r.d.running); assertNull(r.d.problem)
    }

    @Test fun aFailureAskedForOnMobileDataIsToldAndOnlyItIsTriedAgain() {
        cutShort()
        var once = false
        val r = Rig(wifi = false) { if (it == "c" && !once) { once = true; d.wake(false, emptySet()) }; if (it == "c") bad += it }
        r.d.stop(r.d.queued.filter { it.id == "c" }); r.d.get(r.d.left.filter { it.id == "c" })
        assertEquals(listOf("catalog.json", "c", "c"), r.asked); assertFalse(r.d.running); assertEquals(Packs.FAILED, r.d.problem)
    }

    /** What was stopped has to be asked for again. */
    @Test fun stoppingAPackTakesBackItsUseOfMobileData() {
        val r = Rig(wifi = false, bundled = list) {
            if (it == "a") { val b = d.left.filter { o -> o.id == "b" }; d.stop(b); onMobile = false; d.get(b); onMobile = true }
        }
        r.d.get(r.d.left.take(2))
        assertEquals(listOf("a"), r.here); assertEquals(listOf("b"), r.d.wanted); assertFalse(r.d.running)
    }

    /** With each phone's own threads. */
    @Test fun theQueueRunsInTheBackground() {
        val r = Rig(bundled = list, background = ::inBackground); r.d.get(r.d.left)
        val start = TimeSource.Monotonic.markNow()
        while (r.d.running && start.elapsedNow() < 20.seconds) { /* wait */ }
        assertFalse(r.d.running); assertEquals(4, r.here.size); assertNull(r.d.problem)
    }
}
