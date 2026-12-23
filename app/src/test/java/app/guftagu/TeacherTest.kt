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
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File
import java.util.Locale

/** The teacher who speaks the instructions, against a simulated Android voice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class TeacherTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<Application>() as GuftaguApp
    private val t get() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
    private fun way(m: String, i: Int = 0) = app.content.teacher.getValue(m)[i].ur

    @Before fun voice() { ShadowTextToSpeech.reset(); ShadowTextToSpeech.addLanguageAvailability(Locale("ur", "PK")); app.store.update { it.copy(welcomed = true) } }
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

    @Test fun teacherSpeaksThenThePhrase() {
        launch(); assertEquals("greets once", listOf(way("today")), said())
        tap("Recall"); val first = app.content.phrases.getValue("t01").line
        assertEquals(listOf(way("new"), first.ur), said())
        assertTrue("English stays on screen", has("Listen. What does it mean?"))
        tap("Show meaning"); assertEquals(listOf(way("repeat"), first.ur), said())
        tap("Good"); assertEquals("shorter the second time", way("new", 1), said().first())
        ui.onNodeWithContentDescription("What did the teacher say?").performClick(); ui.waitForIdle()
        assertEquals(listOf(way("new", 1)), said()); assertTrue(has("Another new phrase."))
        back(); assertTrue("no second greeting", said().isEmpty())
    }

    @Test fun conversationTellsYouWhatToAnswer() {
        launch(); said(); tap("The whole course"); tap("Come in, sit down"); said(); tap("An unexpected guest")
        val d = app.content.dialogues[0]; val turn = d.turns[0]
        assertEquals(listOf(way("scene"), turn.partner.forSpeaker(false).ur, app.words.find(turn.goal, false)), said())
        tap("I've said it"); assertEquals(listOf(way("choose")), said())
    }

    @Test fun readingAndStoryAreSpoken() {
        launch(); said(); tap("Library"); tap("Stories"); said(); tap("The first rain")
        val st = app.content.stories[1]; assertEquals(listOf(way("story")) + st.lines.map { it.ur }, said())
        tap("Now read it"); tap("Check my understanding"); assertEquals(listOf(way("questions"), st.questions[0].line.ur), said().takeLast(2)); back()
        tap("Reading"); tap("देवनागरी"); tap("Hanging from the line"); assertEquals(way("letters"), said().last())
        tap("Start reading"); assertEquals(way("trace"), said().last()); tap("Skip writing"); assertEquals(way("letter"), said().last())
    }

    @Test fun turnedOffThereIsNoTeacher() {
        app.store.update { it.copy(teacher = false) }; launch(); assertTrue(said().isEmpty())
        tap("Recall"); assertEquals(listOf(app.content.phrases.getValue("t01").line.ur), said())
        assertEquals(0, ui.onAllNodesWithContentDescription("What did the teacher say?").fetchSemanticsNodes().size)
    }

    /** Every moment used in the code has its words, and nothing is left over. */
    @Test fun everyMomentHasWords() {
        launch()
        val code = File("src/main/java/app/guftagu").listFiles()!!.joinToString("\n") { it.readText() }
        val used = app.content.teacher.keys.filter { "\"$it\"" in code }
        assertEquals(app.content.teacher.keys.toList(), used)
        app.content.teacher.values.flatten().forEach { l -> assertTrue(l.ur, l.ur.any { it in 'ا'..'ے' } && l.hi.any { it in 'ऀ'..'ॿ' } && l.ro.isNotBlank() && l.en.isNotBlank()) }
    }
}
