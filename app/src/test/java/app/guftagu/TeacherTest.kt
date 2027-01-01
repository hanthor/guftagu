package app.guftagu

import android.app.Application
import android.speech.tts.TextToSpeech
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
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File
import java.util.Locale

/** The teacher who speaks the instructions, against a simulated Android voice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TeacherTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<Application>() as GuftaguApp
    private val t get() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
    private fun way(m: String) = app.content.teacherFor(m, app.store.settings.effectiveSpectrum).ur

    @Before fun voice() { slowly = kotlinx.coroutines.Dispatchers.Unconfined; ShadowTextToSpeech.reset(); ShadowTextToSpeech.addLanguageAvailability(Locale("ur", "PK")); app.store.update { it.copy(welcomed = true) } }
    @After fun close() = scenario.close()
    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { t.onInitListener.onInit(TextToSpeech.SUCCESS) }; ui.waitForIdle()
    }
    private fun has(x: String) = ui.onAllNodesWithText(x, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(x: String) { val n = ui.onAllNodes(hasText(x, substring = true) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun back() { scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    /** What was said since the last look. */
    private var from = 0
    private fun said(): List<String> = t.spokenTextList.let { l -> l.drop(from).also { from = l.size } }

    private val pitch get() = TextToSpeech::class.java.getDeclaredField("mParams").apply { isAccessible = true }.get(ShadowTextToSpeech.getLastTextToSpeechInstance()).let { (it as android.os.Bundle).getInt("pitch", 100) } / 100f
    private fun hear(id: String, start: Int) { t.utteranceProgressListener.onRangeStart(id, start, start + 1, 0); shadowOf(android.os.Looper.getMainLooper()).idle(); ui.waitForIdle() }

    @Test fun introducesOnceThenKeepsQuiet() {
        launch(); assertEquals("greets once", listOf(way("today")), said())
        tap("Recall"); val first = app.content.phrases.getValue("t01").line
        assertEquals(listOf(way("new"), first.ur), said())
        assertTrue("English stays on screen", has("Listen. What does it mean?"))
        tap("Show meaning"); assertEquals("just the phrase", listOf(first.ur), said())
        tap("Good"); assertEquals("only the next phrase", 1, said().size)
        ui.onNodeWithContentDescription("What did the teacher say?").performClick(); ui.waitForIdle()
        assertEquals("on request", listOf(way("new")), said())
        back(); assertTrue("no second greeting", said().isEmpty())
        scenario.close(); from = 0; launch(); assertTrue("nor after a restart", said().isEmpty())
    }

    @Test fun turnedOffFromAnyPractice() {
        launch(); tap("Recall"); ui.onNodeWithContentDescription("What did the teacher say?").performClick(); ui.waitForIdle()
        tap("Turn the teacher off"); assertFalse(app.store.settings.teacher)
        assertEquals(0, ui.onAllNodesWithContentDescription("What did the teacher say?").fetchSemanticsNodes().size)
    }

    @Test fun conversationSpeaksOnlyItsLines() {
        launch(); said(); tap("Practise"); tap("Conversations"); tap("An unexpected guest")
        val turn = app.content.dialogues[0].turns[0]
        assertEquals(listOf(way("scene"), turn.partner.forSpeaker(false).ur), said())
        tap("I've said it"); assertTrue(said().isEmpty())
    }

    @Test fun menAndWomenSoundLikeIt() {
        assertEquals(listOf(true, true, false, false, null), listOf("hi-in-x-hid-local", "hi-in-x-hie-network", "hi-in-x-hia-local", "en-female-1", "ur-pk-x-abc-local").map(::manly))
        launch(); val p = app.content.dialogues.associate { it.id to it.turns[0].partner }
        lateinit var s: Speaker
        scenario.onActivity { s = it.speaker }
        s.say(p.getValue("mehmaan")); assertTrue("deeper without a man's voice", pitch < 1f)
        s.say(p.getValue("dost")); assertEquals(1f, pitch)
        ShadowTextToSpeech.addVoice(android.speech.tts.Voice("ur-pk-male-1", Locale("ur", "PK"), 400, 200, false, emptySet()))
        s.say(p.getValue("mehmaan")); assertEquals("ur-pk-male-1", t.currentVoice?.name); assertEquals(1f, pitch)
    }

    @Test fun marksTheWordBeingSpoken() {
        launch(); tap("Library"); tap("Stories"); tap("The first rain"); tap("Now read it")
        val l = app.content.stories[1].lines[0]
        lateinit var s: Speaker
        scenario.onActivity { s = it.speaker }
        s.say(l); var id = ""; for (b in 1..60) if (s.at == null) { id = "$b:0"; hear(id, l.ur.indexOf(' ') + 1) }
        assertEquals(l.ur, s.at!!.line.ur)
        val marked = ui.onAllNodesWithText(l.hi, substring = true).onFirst().fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].flatMap { x -> x.spanStyles.map { x.text.substring(it.start, it.end) } }
        val at = app.content.stories[1].lines[0].let { listOf(it.ur, it.hi, it.ro).map { x -> x.split(" ")[1] } }
        assertTrue("$marked", marked.containsAll(at))
        scenario.onActivity { a -> val v = a.window.decorView; val b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b)); File("build/screens").mkdirs(); File("build/screens/spoken-word.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        t.utteranceProgressListener.onDone(id); shadowOf(android.os.Looper.getMainLooper()).idle(); assertNull(s.at)
    }

    @Test fun readingAndStoryAreSpoken() {
        launch(); said(); tap("Library"); tap("Stories"); tap("The first rain")
        val st = app.content.stories[1]; assertEquals(listOf(way("story")) + st.lines.map { it.ur }, said())
        tap("Now read it"); tap("Check my understanding"); assertEquals(st.questions[0].line.ur, said().last()); back()
        tap("Practise"); tap("Learn to read"); assertEquals(way("reading"), said().last()); tap("देवनागरी"); tap("Hanging from the line"); assertTrue(said().isEmpty())
        tap("Start reading"); assertEquals(way("trace"), said().last()); tap("Skip writing"); assertTrue(way("letter") !in said())
    }

    @Test fun turnedOffThereIsNoTeacher() {
        app.store.update { it.copy(teacher = false) }; launch(); assertTrue(said().isEmpty())
        tap("Recall"); assertEquals(listOf(app.content.phrases.getValue("t01").line.ur), said())
        assertEquals(0, ui.onAllNodesWithContentDescription("What did the teacher say?").fetchSemanticsNodes().size)
    }

    /** Every moment used in the code has its words, and nothing is left over. */
    @Test fun everyMomentHasWords() {
        launch()
        val code = listOf("src/main/java/app/guftagu", "../ui/src/commonMain/kotlin/app/guftagu").flatMap { File(it).listFiles()!!.toList() }.joinToString("\n") { it.readText() }
        val used = app.content.teacher.keys.filter { "\"$it\"" in code }
        assertEquals(app.content.teacher.keys.toList(), used)
        app.content.teacher.values.forEach { l -> assertTrue(l.ur, l.ur.any { it in 'ا'..'ے' } && l.hi.any { it in 'ऀ'..'ॿ' } && l.ro.isNotBlank() && l.en.isNotBlank()) }
    }

    @Test fun spectrumSwitchesTeacherRegister() {
        launch()
        assertEquals(app.content.teacherHi.getValue("today"), app.content.teacherFor("today", 0))
        assertEquals(app.content.teacherHi.getValue("today"), app.content.teacherFor("today", 1))
        assertEquals(app.content.teacherBoth.getValue("today"), app.content.teacherFor("today", 2))
        assertEquals(app.content.teacher.getValue("today"), app.content.teacherFor("today", 3))
        assertEquals(app.content.teacher.getValue("today"), app.content.teacherFor("today", 4))
    }
}
