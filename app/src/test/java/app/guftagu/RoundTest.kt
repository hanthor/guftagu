package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowMediaPlayer
import java.io.File

/** One question, several voices, then the learner. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class RoundTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>() as GuftaguApp
    private var day = 20500L
    private val asked = File("src/main/assets/languages/ur/rounds.txt").readLines().run { get(indexOf("# chai") + 2).drop(2) }

    /** Three people who are surely different, one more who may be the first again, and a phone call. */
    private fun answers() = listOf("a" to "Lucknow | Woman, 18-30", "b" to "Lucknow | Man, 30-45", "c" to "Agra | Woman, 18-30", "d" to "Lucknow | Woman, 18-30").joinToString("") { (id, who) ->
        "# r$id | 1 | Cooking | $who | 9.0\n@ $asked | चाय\n= 0.2 | 8.5 | پہلے پانی گرم کرتے ہیں پھر ادرک ڈالتے ہیں | पहले पानी गरम करते हैं फिर अदरक डालते हैं | | \n" }
    private fun open() {
        app.packs.install(PacksTest.pack(clips = answers(), sounds = "ra" to "rb", all = listOf("ra", "rb", "rc", "rd")).inputStream())
        scenario = ActivityScenario.launch(MainActivity::class.java); ui.waitForIdle()
    }
    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { day }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(9_000, 0) }
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        app.store.update { it.copy(welcomed = true, level = 3, teacher = false) }
    }
    @After fun close() = scenario.close()
    private fun tap(k: String) { val n = ui.onAllNodes(hasText(k, substring = true) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    /** Practises what today offers to use, apart from the rounds themselves, so that each way of speaking gets its turn. */
    private fun practise() { app.store.offer?.items.orEmpty().filter { it.kind.stage == Stage.USE && it.kind != Act.VOICES }.forEach { app.store.finish(it.key) } }
    private fun has(k: String) = ui.onAllNodesWithText(k, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); scenario.onActivity { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("round-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z{}]").containsMatchIn(it)) } }
    }

    @Test fun fromTodayToAnswering() {
        open(); assertFalse("not on the first day", has("One question, several voices"))
        app.store.finish("clip:dar"); day++; scenario.recreate(); ui.waitForIdle()
        var days = 0; while (!has("One question, several voices") && days++ < 30) { practise(); day++; scenario.recreate(); ui.waitForIdle() }
        ui.onNodeWithText("One question, several voices").performScrollTo(); assertTrue(has("How do you make tea at home?")); shot("today"); tap("One question, several voices"); shot("start")
        tap("Listen to the first"); assertTrue(has("Voice 1 of 3")); assertFalse(has("What did you catch?"))
        ui.onNode(hasText("Next voice")).assertIsNotEnabled(); ui.onNode(hasText("Show me the words")).assertIsNotEnabled(); shot("unheard")
        tap("Play"); org.robolectric.shadows.ShadowLooper.idleMainLooper(12, java.util.concurrent.TimeUnit.SECONDS); ui.waitForIdle(); assertTrue(has("What did you catch?"))
        tap("I got lost"); assertTrue(has("Play it once more")); tap("Show me the words"); assertTrue(has("अदरक")); shot("words"); tap("Next voice")
        assertFalse("hidden again", has("अदरक")); tap("Skip ahead"); assertTrue(has("Beside the others")); tap("Much the same"); shot("second"); tap("Next voice")
        assertFalse("round:chai" in app.store.finished); tap("Skip ahead"); tap("Something different"); tap("That's everyone"); assertTrue("round:chai" in app.store.finished)
        assertTrue("a word they shared", has("अदरक")); shot("shared"); tap("Answer it yourself"); assertTrue(has("Words the others used")); shot("you")
        tap("Start talking"); File(app.cacheDir, "tell.m4a").writeText("mine"); tap("I've finished")
        val t = app.store.told.getValue(1); assertEquals("chai", t.round); assertTrue(has("Listen back")); assertTrue(has("How do you make tea at home?")); shot("mine")
        Store(app.store.export(), { day }) {}.let { assertEquals("kept in a backup", t, it.told.getValue(1)) }

        // The next day the same question is asked again, and no new round comes yet.
        day++; scenario.recreate(); ui.waitForIdle(); while (!has("Namaste!")) { scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
        assertTrue(has("Say it again")); assertTrue(has("How do you make tea at home?")); assertFalse(has("One question, several voices")); tap("Say it again"); assertTrue(has("Now you")); assertTrue(has("Last time you talked for"))
    }

    @Test fun withoutEnglishAndWhenTheRecordingsGo() {
        app.store.update { it.copy(urduOnly = true, showUr = true, showHi = false, showRo = false) }; app.store.finish("clip:dar"); day++; open()
        var days = 0; while (!has("ایک سوال") && days++ < 30) { practise(); day++; scenario.recreate(); ui.waitForIdle() }
        tap("ایک سوال"); shot("urdu-start"); tap("پہلا جواب سنیے"); tap("آگے بڑھیے"); tap("مطلب سمجھ"); shot("urdu-voice")
        scenario.onActivity { it.env.back() }; ui.waitForIdle(); app.store.update { it.copy(placesOff = setOf("Lucknow")) }; ui.waitForIdle(); assertFalse(has("ایک سوال"))
    }

    /** What learners of each level would be offered with real packs, for a person to read. Only on request, like [LearnerTest]. */
    @Test fun withRealPacks() {
        val zips = System.getenv("GUFTAGU_PACKS"); open(); Assume.assumeTrue(zips != null)
        val packs = Packs(File(zips!!, "installed")).also { it.load(); it.label(File("../library/titles.txt").readText()) }; val out = StringBuilder()
        val c = app.content; val used = c.prompts.flatMap { it.asked }.toSet(); val there = packs.clips.mapNotNull { it.ask }.map { Rounds.key(it.ur) }.toSet()
        out.append("questions no recording here was asked: ${(used - there).size} of ${used.size}\n")
        for (level in 1..4) { val s = Store(null, { 20500L }) {}; s.update { it.copy(level = level) }; val aim = Ladder.aim(c, packs.clips, s)
            val all = Rounds.all(c, packs.clips, aim); out.append("\nlevel $level: ${all.size} rounds\n")
            all.forEach { r -> out.append("${r.prompt.line.en} ${r.clips.map { it.seconds.toInt() }} shared: ${r.shared(c.common).joinToString { it.hi }}\n") } }
        File("build/rounds.txt").writeText(out.toString())
    }
}
