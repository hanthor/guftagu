package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** Days, the clock and the weather: by ear on a calendar and a clock, and how a session with a guide opens with today. */
class WhenScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    /** Thursday, 31 December 2026. */
    private val today = LocalDate(2026, 12, 31).toEpochDays()
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 1, phase = 1, teacher = false, urduOnly = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    private val heard = mutableListOf<Line>()
    private val voice = object : Speaking by Mute {
        override val available = true; override val audible = true; override val voice = Voice.HINDI
        override fun say(line: Line, slow: Boolean, after: Boolean) { heard += line }
        override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) { heard += lines }
    }

    private fun env(back: () -> Unit = {}, transport: PeerTransport = NoPeerTransport, store: Store = this.store) = Env(language.content, store, voice, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, peerTransport = transport)
    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { env(it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun press(m: SemanticsMatcher) { ui.onAllNodes(m and hasClickAction() and isEnabled()).onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun tap(text: String) = press(hasText(text) or hasContentDescription(text))
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "when-$name.png")) }

    /** Goes through a set as someone who understands all of it, finding each thing by what was said. */
    private fun through(id: String, name: (PointItem) -> String) {
        val set = When.find(id)!!; go(set.key); assertTrue(shows("Listen, then tap this one"))
        val all = (0..200).asSequence().map { set.items(language.content.numbers, true, today, it) }.take(if (id == "dates") 200 else 1).flatten().toList(); var n = 0
        while (!shows("by ear")) { val said = heard.last(); if (n == 6) { shot(id); go("${set.key}") }
            tap(name(all.first { i -> (0..1).any { i.name(it) == said } || (0..3).any { i.ask(it) == said } })); assertTrue(++n < 300) }
        shot("$id-end"); tap("Finish"); assertTrue(set.key in store.finished, id)
    }

    @Test fun daysAreFoundOnACalendar() { mount(); through("days") { When.SHORT[it.picture.substringAfter('_').toInt()] } }
    @Test fun yesterdayAndTomorrowAreFoundOnACalendar() { mount(); through("near") { val by = it.picture.substringAfter(':').toInt(); "${LocalDate.fromEpochDays(today + by).day}" + if (by == 0) ", Today" else "" } }
    @Test fun monthsAreFoundInAYear() { mount(); through("months") { it.line.en } }
    @Test fun datesAreFoundInTheMonth() { mount(); through("dates") { it.picture.substringAfter('_').let { d -> if (d == "31") "31, Today" else d } } }

    @Test fun clocksAndTheWeatherArePictures() {
        mount(); go("when:halves"); assertTrue(heard.last().ro.contains("saarhe chaar baje hain")); tap("Picture 1"); assertTrue(heard.last().ro.contains("saarhe saat baje hain")); shot("halves")
        go("when:weather"); assertTrue("धूप" in heard.last().hi); tap("Picture 1"); assertTrue("बारिश" in heard.last().hi); shot("weather")
        tap("With a helper"); assertTrue(shows("Say this aloud, then let them tap it.")); assertTrue(shows("बारिश"))
        go("when:daytimes"); shot("daytimes")
        go(When.KIND); assertTrue(shows("Half past and quarter to")); shot("list")
        size = 1280 to 800; go("when:dates"); shot("dates-tablet"); go("when:today"); shot("today-tablet")
    }

    @Test fun todayIsHeardAndTheWeatherIsChosen() {
        mount(); go("when:today"); assertEquals("आज गुरुवार है, इकतीस दिसंबर।", heard[0].hi); assertEquals(2, heard.size); assertFalse(shows("इकतीस दिसंबर")); shot("today")
        tap("it's raining"); assertEquals("बाहर बारिश हो रही है।", heard.last().hi); tap("Show the words"); assertTrue(shows("बाहर बारिश हो रही है।")); assertTrue(shows("Today is Thursday, 31 December."))
    }

    @Test fun aSessionOpensWithTodayOnceAnyOfThisIsKnown() {
        mount(); go(TOGETHER); tap("Some words"); tap("Start"); assertTrue(shows("गपशप"), "not before")
        store.finish("when:days"); go(""); go(TOGETHER); tap("Some words"); tap("Start"); assertTrue(shows("आज गुरुवार है, इकतीस दिसंबर।")); assertFalse(shows("गपशप")); shot("opening")
        tap("it's foggy"); assertTrue(shows("बाहर धुंध छाई हुई है।")); tap("Next"); assertTrue(shows("गपशप"))
    }

    /** On two phones the guide's says what is true where the learner is. */
    @Test fun onTwoPhonesTheGuideReadsTheLearnersDay() {
        val sent = mutableListOf<PairProtocol.ControlFrame>(); store.finish("when:days")
        val line = object : PeerTransport by NoPeerTransport { override val state = PeerConnectionState.CONNECTED; override fun sendControl(frame: PairProtocol.ControlFrame, onResult: (Boolean, String?) -> Unit) { sent += frame } }
        val learner = env(transport = line); val guide = env(store = Store(null, { today + 1 }) {})
        val start = PairProtocol.ControlFrame.SessionStart("s1", "learner", "strip", "guest"); learner.startPairedSession(start, "learner"); guide.startPairedSession(start, "nurturer")
        fun arrive() { sent.forEach { f -> guide.liveSession = PairedSession.apply(guide.liveSession!!, PairProtocol.decodeFrame(PairProtocol.encodeFrame(f))!!) }; sent.clear() }
        var role by mutableStateOf("learner")
        ui.setContent { CompositionLocalProvider(LocalTongue provides Tongue(language.words, false, false, true)) { GuftaguTheme(fonts, false) { key(role) { PairedTogetherScreen(if (role == "learner") learner else guide, role) {} } } } }
        ui.waitForIdle(); assertFalse(shows("पूछिए"), "that is on the other phone"); tap("it's raining"); arrive()
        role = "nurturer"; ui.waitForIdle(); assertTrue(shows("आज गुरुवार है, इकतीस दिसंबर।")); assertTrue(shows("बाहर बारिश हो रही है।"))
        // The learner goes on to the small talk, and so does the guide's phone.
        role = "learner"; ui.waitForIdle(); tap("Next"); ui.mainClock.advanceTimeBy(500); ui.waitForIdle(); arrive(); role = "nurturer"; ui.waitForIdle(); assertTrue(shows("गपशप"))
    }
}
