package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.*
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** A day a learner and a guide shared: doing it, its photos, and telling each other about it the next time. */
class RememberScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 3, phase = 3, teacher = false, urduOnly = false) } }
    private var asked by mutableStateOf<String?>(null)
    private val lib = object : PrivateLibrary by NoPrivateLibrary {
        val all = mutableStateListOf<PrivateStory>()
        override val clips get() = all.map { it.toClip() }
        override val stories: List<PrivateStory> get() = all
        override fun story(id: String) = all.find { it.id == id }
        override fun saveStory(story: PrivateStory): PrivateStory { all.removeAll { it.id == story.id }; all += story; return story }
    }
    private val tape = object : StoryAudioRecorder {
        override val available = true
        override var recording by mutableStateOf(false)
        override var elapsedSeconds by mutableFloatStateOf(0f)
        override fun start(onError: (String) -> Unit): Boolean { elapsedSeconds = 0f; recording = true; return true }
        override fun stop(onDone: (Result<AudioImport>) -> Unit) { recording = false; onDone(Result.success(AudioImport("/tmp/day.m4a", "m4a", "day.m4a", 4096L, 30f))) }
        override fun cancel() { recording = false }
    }
    /** A recording that plays from wherever it is told to. */
    private val player = object : Playing by NoClips {
        var clip by mutableStateOf<Clip?>(null)
        override var playing by mutableStateOf(false); override var position by mutableFloatStateOf(0f)
        override fun on(clip: Clip) = this.clip == clip
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { this.clip = clip; position = from; playing = true }
        override fun stop() { clip = null; playing = false }
    }
    private val photos = DayPhotos()
    private val names = listOf("market", "kitchen", "garden").map(Shared::name)
    private val fake = FakePhone().apply { picked = names }
    private val drawn = app.resolve("assets/languages/ur/busy").listFiles()!!.filter { it.extension in setOf("webp", "jpg", "png") }.sorted()

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        val phone = object : Phone by fake { override fun image(path: String) = (names.indexOf(path).takeIf { it >= 0 }?.let { drawn[it] } ?: app.resolve("assets/languages/ur/$path")).takeIf { it.isFile }?.let { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() } }
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(400.dp, 900.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, Mute, Deaf, NoTape, player, NoDownloads, packs, NoPost, phone, language.dictionary, { f -> f() }, it, privateLibrary = lib, storyRecorder = tape, photos = photos) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes((hasText(text) or hasContentDescription(text)) and hasClickAction() and isEnabled()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun write(text: String) { ui.onNodeWithTag("cue").performTextInput(text); tap("Add") }
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs(); javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(300, it.width), minOf(675, it.height)) }, "png", File(dir, "remember-$name.png")) }
    private val day get() = store.ideas.values.single()

    @Test fun fromTheDayItselfToTheLearnersOwnTelling() {
        mount(); go(Shared.PAGE); assertTrue(shows("Things to do together")); assertTrue(shows("Story behind an old photo")); shot("start")
        tap("A picnic in the park"); assertEquals(ListKind.DAYS, day.kind); assertTrue(shows("What shall we do now?")); ui.onAllNodes(hasText("Say what happened") and hasClickAction()).assertCountEquals(0); shot("before")
        tap("We've done it"); assertTrue(store.event(day.id).lived); assertTrue(shows("Say what happened"))

        tap("Add photos of the day"); shot("no-photos"); tap("Add photos"); assertEquals(names, photos.of(day.id)); tap("Move photo 3 earlier"); assertEquals(listOf(names[0], names[2], names[1]), photos.of(day.id)); shot("photos")
        tap("They're in order"); assertTrue(shows("Change the photos")); shot("day")

        tap("Say what happened"); assertTrue(shows("What is happening here?")); listOf("bus", "samosa", "rain").forEach(::write); shot("list"); tap("That's the short version"); tap("Nothing is missing now".takeIf(::shows) ?: "Fill in the gaps"); if (shows("Nothing is missing now")) tap("Nothing is missing now")
        tap("Record it"); tap("Start recording"); assertTrue(shows("Photo 1 of 3")); tape.elapsedSeconds = 9f; tap("Next photo"); assertTrue(shows("Photo 2 of 3")); shot("recording"); tape.elapsedSeconds = 20f; tap("Next photo"); ui.onNodeWithText("Next photo").assertDoesNotExist(); tap("Stop recording"); tap("Keep this recording")
        assertEquals(photos.of(day.id).zip(listOf(0f, 9f, 20f)).map { Shown(it.first, it.second) }, lib.all.single().photos)
        tap("Clear it up"); ui.onNodeWithContentDescription("Photo 2").assertExists(); shot("clear"); tap("It's all clear now")

        store.event(day.id) { it.copy(done = EventStep.TELL.ordinal) }; ui.waitForIdle(); tap("Hear it with the photos"); tap("Photo 2"); assertEquals(9f, player.position); player.position = 21f; ui.waitForIdle(); shot("hear"); ui.onNode(hasContentDescription("Photo 3") and isSelected()).assertExists()
        tap("Now tell it yourself"); assertTrue(shows("Tell it your own way")); ui.onNodeWithText("Start talking").assertExists(); shot("tell")
    }

    @Test fun aDayTakenOffTheListTakesItsPhotosAlong() {
        store.list(Lists.idea(ListKind.DAYS, "Fair", 1L, emptyList())!!); photos.add(day.id, names); photos.add("own-99", listOf(Shared.name("somewhere")))
        mount(); go(Shared.PAGE); assertTrue(shows("aren't on your list any more: 1")); tap("Delete these photos"); assertEquals(listOf(Shared.name("somewhere")), fake.droppedPhotos); assertFalse(shows("aren't on your list any more"))
        go("${Shared.ALBUM}:${day.id}"); tap("Take out photo 1"); assertEquals(names.take(1), fake.droppedPhotos.drop(1)); assertEquals(names.drop(1), photos.of(day.id))
        go("${Lists.PAGE}:${ListKind.DAYS.wire}"); tap("Remove"); assertTrue(shows("Your own copies stay where they are.")); assertEquals(1, store.ideas.size); tap("Remove"); assertTrue(store.ideas.isEmpty()); assertTrue(photos.all.isEmpty()); assertEquals(names.toSet() + Shared.name("somewhere"), fake.droppedPhotos.toSet())
    }

    @Test fun aPhoneWithoutPhotosStillHasTheDay() {
        fake.picked = null; store.list(Lists.idea(ListKind.DAYS, "Fair", 1L, emptyList())!!); mount(); go("${Events.STEP}:${day.id}:${EventStep.RECORD.ordinal}"); assertTrue(shows("We've done it"), "no step opens before the day"); assertFalse(shows("Add photos"))
        tap("We've done it"); tap("Say what happened"); assertTrue(shows("That's the short version")); go("${Shared.HEAR}:${day.id}"); assertTrue(shows("Say what happened"))
    }
}
