package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.*
import okio.Path.Companion.toOkioPath

/** The screens without Android: Progress, the Library and Recall, small, with large text, in the light and in the dark. Pictures land in build/screens. */
@OptIn(ExperimentalTestApi::class)
class SharedScreensTest {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta")), Font(font("mukta_bold"), FontWeight.Bold)))
    private val content = Content { app.resolve("assets/languages/ur/$it").readText() }
    private val words = Words(app.resolve("assets/languages/ur/urdu.txt").readText())
    private val phone = FakePhone()
    private val store = Store(null, { 20810 }) {}.apply { update { it.copy(level = 2, welcomed = true) } }
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }
    private var left = 0
    private val opened = mutableListOf<String>()
    private val env = Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone,
        lazy { Dictionary(app.resolve("assets/languages/ur/dictionary/words.tsv").readText(), app.resolve("assets/languages/ur/dictionary/twins.tsv").readText()) }, { it() }, { left++ })

    private fun ComposeUiTest.show(dark: Boolean = false, scale: Float = 1f, tongue: Tongue = Tongue(words, false, false), openFold: Boolean = true, screen: @Composable () -> Unit) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, scale), LocalTongue provides tongue) {
            GuftaguTheme(fonts, dark) { Box(Modifier.requiredSize(360.dp, 640.dp).testTag("screen")) { Surface(color = MaterialTheme.colorScheme.background) { screen() } } }
        }
    }.also { waitForIdle(); if (openFold) openSettings() }
    /** Settings on You are shut until asked for. */
    private fun ComposeUiTest.openSettings() { val shut = onAllNodesWithTag("fold_shut"); if (shut.fetchSemanticsNodes().isNotEmpty()) { shut.onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() } }
    private fun ComposeUiTest.tap(text: String) { onAllNodes(hasText(text) and hasClickAction()).onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() }

    /** Goes over one screen in both themes with text half as large again. [last] stands at its end and must be reachable, inside the screen's width. */
    private fun holdsUp(name: String, last: String, screen: @Composable () -> Unit) = listOf(false, true).forEach { dark -> runComposeUiTest {
        show(dark, 1.5f, screen = screen)
        val picture = onNodeWithTag("screen").captureToImage()
        ImageIO.write(picture.toAwtImage(), "png", File("build/screens/$name-${if (dark) "dark" else "light"}.png").apply { parentFile.mkdirs() })
        val corner = picture.toPixelMap()[2, 2]
        assertEquals(dark, corner.red + corner.green + corner.blue < 1f, "the $name screen's background")
        val end = onAllNodesWithText(last, substring = true).onLast()
        runCatching { end.performScrollTo() }
        end.assertIsDisplayed()
        val screenAt = onNodeWithTag("screen").getBoundsInRoot(); val at = end.getUnclippedBoundsInRoot()
        assertTrue(at.left >= screenAt.left && at.right <= screenAt.right, "\"$last\" runs off the $name screen: $at")
    } }

    @Test fun `Progress holds up small, with large text, light and dark`() = holdsUp("progress", "Meanings from") { ProgressTab(env, Modifier) {} }
    @Test fun `the Library holds up small, with large text, light and dark`() = holdsUp("library", "Dictionary") { Library(env, Modifier) {} }
    @Test fun `Practise holds up small, with large text, light and dark`() = holdsUp("practise", "With somebody beside you") { Practise(env, Modifier) {} }
    @Test fun `themes hold up small, with large text, light and dark`() = holdsUp("themes", "All recordings") { PartScreen(env, "voices", {}) {} }
    @Test fun `stories hold up small, with large text, light and dark`() = holdsUp("stories", content.tales.last().title) { PartScreen(env, "stories", {}) {} }
    @Test fun `Recall holds up small, with large text, light and dark`() = holdsUp("recall", "Show meaning") { ReviewScreen(env) }

    @Test fun `a subject shows each recording with who speaks, its guide questions and the prompt to speak`() = listOf(Tongue(words, false, false), Tongue(words, true, false)).forEach { tongue -> runComposeUiTest {
        val s = content.subjects.first { it.topic != null }; val clips = s.clips.mapNotNull(env::clip)
        assertEquals(s.clips.size, clips.size, "every recording is there")
        opened.clear(); show(tongue = tongue, openFold = false) { SubjectScreen(env, s, { opened += it }) }
        fun ComposeUiTest.shows(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        clips.forEach { c ->
            val who = c.who.split(", ").joinToString(" · ") { if (it[0].isDigit()) "\u2066$it\u2069" else tongue.say(it) }
            assertTrue(shows(tongue.name(c)), "${c.id} is named"); assertTrue(shows("$who · "), "${c.id} says who speaks: $who")
        }
        assertTrue(shows(tongue.say("Questions for a guide"))); assertTrue(shows(tongue.say("Speak about it at length")))
        tap(tongue.name(clips[0])); assertEquals("clip:${clips[0].id}", opened.last())
        tap(tongue.say("Speak about it at length")); assertEquals("topic:${s.topic}", opened.last())
    } }

    @Test fun `a subject without a speaking prompt does not offer one`() = runComposeUiTest {
        val s = content.subjects.first { it.topic != null }.copy(topic = null)
        show(openFold = false) { SubjectScreen(env, s, {}) }
        onAllNodesWithText("Speak about it at length").assertCountEquals(0)
    }

    @Test fun `large text on Progress never breaks inside a word`() = runComposeUiTest {
        show(scale = 1.5f) { ProgressTab(env, Modifier) {} }
        listOf("Practised in the last 30 days", "Longest real recording finished", "Remembered at review").forEach { label ->
            val out = mutableListOf<TextLayoutResult>()
            onNodeWithText(label).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(out)
            val ends = (0 until out[0].lineCount - 1).map { label[out[0].getLineEnd(it) - 1] }
            assertTrue(ends.all { it == ' ' }, "\"$label\" breaks after $ends")
        }
    }

    @Test fun `every button that downloads on mobile data says so`() = runComposeUiTest {
        val offer = Offer("a", "Lucknow", 1, 2, 1, 1000, "a.zip", "", mapOf("Lucknow" to 2))
        var wanted by mutableStateOf(emptyList<String>())
        val mobile = object : Downloading by NoDownloads {
            override val metered = true
            override val wanted get() = wanted
            override fun from(place: String) = listOf(offer)
        }
        store.update { it.copy(place = "Lucknow") }
        val on = Env(content, store, Mute, Deaf, NoTape, NoClips, mobile, packs, NoPost, phone, env.dictionary, { it() }, {})
        show { PlaceOffer(on) }
        onNodeWithText("You're on mobile data.").assertIsDisplayed()
        wanted = listOf("a")
        onNodeWithText("Continue").assertIsDisplayed()
        onNodeWithText("You're on mobile data.").assertIsDisplayed()
    }

    @Test fun `the Library and Practise lead to everything there is`() {
        for ((rooms, page) in listOf<Pair<List<Room>, @Composable () -> Unit>>(LIBRARY to { Library(env, Modifier) { opened += it } }, PRACTISE to { Practise(env, Modifier) { opened += it } })) runComposeUiTest {
            opened.clear(); env.part = null; show { page() }
            for (r in rooms) {
                // Only on phones that can record, bring in or pair.
                if (r.id == RECORDINGS && !env.gathers) { onNodeWithText(r.title).assertDoesNotExist(); continue }
                tap(r.title)
                if (r.route == null) assertEquals(r.id, env.part, r.title) else assertEquals(r.route, opened.last())
                env.part = null; waitForIdle()
            }
        }
    }

    /** Each activity has one home. Adding one means adding it here, so that none is left with no way in. */
    @Test fun `each part leads to its practice`() {
        val c = content
        for ((part, title, to) in listOf(
            Triple("talks", c.dialogues[0].title, "talk:${c.dialogues[0].id}"), Triple("stories", c.stories[0].title, "story:${c.stories[0].id}"),
            Triple("stories", "Know the plot first", Plots.PAGE), Triple("stories", "Your guide tells one of the twenty familiar stories", "${Lists.PAGE}:${ListKind.PLOTS.wire}"), Triple("phrases", c.decks[0].title, "deck:${c.decks[0].id}"), Triple("books", c.books[0].title, "book:${c.books[0].id}"),
            Triple("films", "Videos for beginners", "watching"), Triple("films", "Wordless shorts to narrate", "silents"), Triple("films", "Clips from YouTube", "videos"),
            Triple("world", c.shows[0].title, "show:${c.shows[0].id}"), Triple("reading", "Something to read", Reads.PAGE), Triple("ear", "First words, one at a time", "point"), Triple("ear", "Yes or no?", YesNo.KEY), Triple("ear", "Who, where, when, why?", Questions.KEY), Triple("ear", "Now you ask", Questions.GAME), Triple("ear", "Heard first, seen later", Unseen.KIND), Triple("ear", "Hear it and do it", "do"), Triple("ear", "Put it there", "put"), Triple("ear", "Find the way", "way"), Triple("ear", "Days, the clock and the weather", When.KIND), Triple("ear", "Train your ear", "phonemes"), Triple("ear", "Listen and point", "si"), Triple("ear", "At the market", Market.KEY),
            Triple("together", "Practise with someone", TOGETHER), Triple("together", "Half the facts each", "partner"), Triple("together", "Role-plays for two", "roles"), Triple("together", "Be me for a while", Swaps.PAGE), Triple("together", "Watch a film together", Films.PAGE), Triple("together", "Number bingo", "bingo"), Triple("together", "Act it out", Acting.KEY), Triple("together", "At the market", Market.KEY), Triple("together", "Who finds it first?", "refresh:two"), Triple("together", "I'm helping someone learn", "nurturer"),
            Triple("speaking", "Say what you know by ear", Sayable.PAGE), Triple("speaking", "Start talking", "tell"), Triple("speaking", "Routines", "routines"), Triple("speaking", "Things to talk about", "things"),
            Triple("speaking", "Three stories from your life", "stories3"), Triple("speaking", "Sketch a life story", "sketch"), Triple("speaking", "Ask someone about their life", "asking"),
            Triple("speaking", "Tell it to your guide", Tales.PAGE), Triple("speaking", "Tell it to many people", PassOn.PAGE), Triple("speaking", Noticing.TITLE, Noticing.PAGE), Triple("speaking", "Lists of life", LifeLists.PAGE), Triple("speaking", "Talks that stretch you", Tales.STRETCH_PAGE), Triple("speaking", "What was really going on?", Behind.PAGE), Triple("speaking", "One thing, four ways", Ways.PAGE), Triple("speaking", "Sentence by sentence", Sentences.PAGE), Triple("speaking", "Lists to draw on", Lists.PAGE), Triple("speaking", "Follow a news story", News.PAGE), Triple("world", "Follow a news story", News.PAGE), Triple("speaking", "How a day goes", Events.PAGE), Triple("speaking", "Places and things we both know", Familiar.PAGE), Triple("speaking", "Interviews & walk-of-life tours", "interviews"), Triple("speaking", "Keep the talk going", "keep"), Triple("speaking", "Ten real lines", "forms"), Triple("speaking", "Sorry, please, would you mind", "acts"),
            Triple("speaking", "A proverb for the moment", "sayings"), Triple("speaking", "Focus sprints & lifestyle", "sprints"), Triple("speaking", Weeks.TITLE, Weeks.PAGE),
        )) runComposeUiTest {
            opened.clear(); show { PartScreen(env, part, { opened += it }) {} }; tap(title); assertEquals(listOf(to), opened, "$part: $title")
        }
    }

    @Test fun `things are put where the voice says, or by a helper`() = runComposeUiTest {
        val board = content.boards.first()
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { PlacesScreen(env, board) } } } }
        fun here(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        fun press(label: String) { onNodeWithContentDescription(label).performClick(); waitForIdle() }
        fun ring(p: Site) = "Place ${board.places.indexOf(p) + 1}"
        /** With no voice the words are there, so they say what is asked for. */
        fun asked() = board.things.flatMap { t -> board.places.map { t to it } }.first { (t, p) -> here(board.isAt(t, p).en) || here(board.put(t, p).en) || here(board.put(t, p, now = true).en) }
        assertTrue(here("Listen, then tap where it is")); onNodeWithContentDescription("Place 2").assertDoesNotExist()
        var steps = 0; var puts = 0; var missed = false
        while (!here("Finish")) {
            val (t, p) = asked()
            if (here("Tap the thing, then its place")) { puts++; press("Picture ${board.things.indexOf(t) + 1}"); press(ring(p)) }
            else if (here("Listen, and tap the right place") && !missed) { missed = true; press(ring(board.places.first { it != p })); assertTrue(here("Listen, then tap where it is")); assertEquals(p, asked().second) }
            else press(ring(p))
            assertTrue(++steps < 120, "never ends")
        }
        assertTrue(puts >= board.places.size); assertTrue(here("You found 7 of 8 by ear")); onNodeWithText("Finish").performClick(); assertTrue(board.key in env.store.finished)
    }

    @Test fun `a helper sees where things should be, and the learner uses real ones`() = runComposeUiTest {
        val board = content.boards.first()
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { PlacesScreen(env, board) } } } }
        onNodeWithText("With a guide").performClick(); onNodeWithText(board.needs).assertExists(); onNodeWithText("Put it there yourself, and say this.").assertExists()
        repeat(2) { onNodeWithText("Next").performClick() }; onNodeWithText(board.needs).assertDoesNotExist(); onNodeWithText("Say this. They point to the place.").assertExists()
        onNodeWithText("Not yet").performClick(); onNodeWithText("Next").performClick(); onNodeWithText("They got it right").performClick()
    }

    private fun ComposeUiTest.way(map: TownMap) = setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { WayScreen(env, map) } } } }
    /** With no voice the words are there. The map's own run, asked the same things, says what is right: the seed is the page's, so each stop is tried by what the words mean. */
    @Test fun `the car goes where the voice says, and a miss is shown`() = runComposeUiTest {
        val map = content.maps.first(); way(map); var car = map.start; var steps = 0; var missed = false; var shown = false
        fun here(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        fun press(h: Halt) { onNodeWithContentDescription("Place ${map.halts.indexOf(h) + 1}").performClick(); waitForIdle() }
        val one = map.ways.flatMap { w -> if (w.placed) map.places.map { Order(w, it) } else listOf(Order(w)) }
        fun asked(): List<Order> { for (a in one) if (here(map.say(listOf(a)).en)) return listOf(a)
            for (a in one) for (b in one) { val two = listOf(a, b); if (map.follow(car, two).isEmpty()) continue; if (here(map.say(two).en)) return two; for (c in one) if (map.follow(car, two + c).isNotEmpty() && here(map.say(two + c).en)) return two + c }
            error("nothing is asked") }
        while (!here("Finish")) {
            val goals = map.follow(car, asked())
            onAllNodesWithContentDescription("Place", substring = true).fetchSemanticsNodes().forEach { assertTrue(it.positionInRoot.y + it.size.height <= 640, "the map runs off a small phone's screen") }
            if (here("Listen, then tap the car")) { onAllNodesWithContentDescription("Place", substring = true).assertCountEquals(1); car = goals[0].to; press(car.at) }
            else if (!missed && steps > 5) { missed = true; press(map.halts.first { h -> h != car.at && goals.none { it.to.at == h } }); assertTrue(here("Listen, then tap the car")); shown = true }
            else { car = goals[0].to; press(car.at) }
            assertTrue(++steps < 120, "never ends")
        }
        assertTrue(shown); assertTrue(here("You found ${map.ways.size - 1} of ${map.ways.size} by ear")); onNodeWithText("Finish").performClick(); assertTrue(map.key in env.store.finished)
    }

    @Test fun `a guide sees where the car goes, and the learner drives a toy one`() = runComposeUiTest {
        val map = content.maps.first(); way(map)
        onNodeWithText("With a guide").performClick(); onNodeWithText(map.needs).assertExists(); onNodeWithText("Drive there yourself, and say this.").assertExists()
        fun drive() { do { onNodeWithText("Next").performClick(); waitForIdle() } while (onAllNodesWithText("Next").fetchSemanticsNodes().isNotEmpty()) }
        drive(); onNodeWithText(map.needs).assertDoesNotExist(); onNodeWithText("Say this. They drive the car.").assertExists()
        onNodeWithText("Not yet").performClick(); onNodeWithText("Drive there yourself, and say this.").assertExists(); drive(); onNodeWithText("They got it right").performClick()
    }

    /** The page of a game with a hidden half, on one phone. The seed is chosen by the page, so the tests go by what it shows. */
    private fun ComposeUiTest.game(title: String) { setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp).testTag("screen")) { Surface { BarrierScreen(env) } } } } }; tap(title) }
    private fun ComposeUiTest.here(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.keep(name: String) = ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File("build/screens/half-$name.png").apply { parentFile.mkdirs() })
    private fun ComposeUiTest.press(label: String) { onNodeWithContentDescription(label).run { runCatching { performScrollTo() }; performClick() }; waitForIdle() }

    @Test fun `four things are put where the other half says`() = runComposeUiTest {
        game("What goes where"); tap("Guide's half")
        // Which things and places these are is on the helper's half of the same phone.
        val lines = content.boards.flatMap { b -> b.things.flatMapIndexed { n, t -> b.places.mapIndexed { m, p -> Triple(b, t to n, p to m) } } }.filter { (b, t, p) -> onAllNodesWithText(b.put(t.first, p.first).read(if (env.settings.hindiFirst) "hi" else "ur")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(4, lines.size); keep("place-helper"); tap("Learner's half"); assertTrue(here("Tap the thing, then its place"))
        val board = lines[0].first; val order = lines.map { it.second.first }
        // The tray has them in an order of its own, so each is tried until all four are right.
        lines.forEachIndexed { n, (_, _, p) -> press("Picture ${n + 1}"); press("Place ${p.second + 1}") }
        keep("place"); tap("Check together"); assertTrue(here("You matched")); keep("place-end"); assertTrue("barrier:place" in env.store.finished); assertEquals(4, order.toSet().size); assertTrue(board in content.boards)
    }

    @Test fun `places that differ are marked, and both pictures are shown at the end`() = runComposeUiTest {
        game("Find the three differences"); onNodeWithText("Check together").assertIsNotEnabled()
        press("Place 1"); press("Place 2"); press("Place 3"); press("Place 4"); onNodeWithContentDescription("Place 3").assertIsSelected(); onNodeWithContentDescription("Place 4").assertIsNotSelected()
        press("Place 1"); press("Place 4"); onNodeWithContentDescription("Place 4").assertIsSelected(); keep("differ")
        tap("Check together"); assertTrue(here("of 3")); assertTrue(here("Your partner's picture")); keep("differ-end"); assertTrue("barrier:differ" in env.store.finished)
    }

    @Test fun `a drawing is seen by the one who describes it, and compared at the end`() = runComposeUiTest {
        game("Draw what you hear"); onNodeWithText("Undo").assertIsNotEnabled()
        val sheet = onNodeWithTag("sheet"); sheet.performScrollTo(); sheet.performTouchInput { swipe(percentOffset(.2f, .3f), percentOffset(.4f, .6f), 200) }; waitForIdle(); onNodeWithText("Undo").assertIsEnabled(); keep("draw")
        val script = if (env.settings.hindiFirst) "hi" else "ur"
        tap("Guide's half"); assertTrue(here(Line("ساتھی نے اب تک یہ بنایا ہے", "साथी ने अब तक यह बनाया है", "", "").read(script))); keep("draw-helper"); tap("Learner's half"); onNodeWithText("Undo").assertIsEnabled()
        tap("Check together"); assertTrue(here("You matched 0 of 4")); onAllNodes(hasClickAction() and hasText(if (script == "hi") "है" else "ہ", substring = true)).onLast().run { performScrollTo(); performClick() }; waitForIdle()
        assertTrue(here("You matched 1 of 4")); keep("draw-end"); assertTrue("barrier:draw" in env.store.finished)
    }

    @Test fun `yes or no waits until some pictures are known`() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { YesNoScreen(env) { opened += it } } } } }
        // Only pictures from the packs that are done.
        onNodeWithText("Yes").assertDoesNotExist(); onNodeWithText("First words, one at a time").performClick(); assertEquals(listOf(PointPack.KIND), opened)
    }

    @Test fun `a round of yes and no goes to its end, with a helper too`() = runComposeUiTest {
        env.store.meet(content.pointing.take(3).flatMap { it.items }.map { it.picture })
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { YesNoScreen(env) {} } } } }
        fun here(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        onNodeWithText("With a guide").performClick(); assertTrue(here("Say this aloud. They answer, and you tap what they said."))
        var steps = 0; var misses = 0
        while (!here("Finish")) { if (here("Next")) { misses++; assertTrue(here("Tell them how it is.")); onNodeWithText("Next").performClick() } else onNodeWithText("Yes").performClick(); assertTrue(++steps < 60, "never ends") }
        assertTrue(misses >= 4); assertTrue(YesNo.KEY in env.store.finished); onNodeWithText("Another round").performClick(); assertTrue(here("Is that true?"))
    }

    @Test fun `question words are heard with a guide and end in the game`() = runComposeUiTest {
        val opened = mutableListOf<String>()
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { QuestionsScreen(env) { opened += it } } } } }
        fun here(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        assertTrue(here("A question, and its answer")); onNodeWithText("With a guide").performClick(); assertTrue(here("Say this aloud, and point at the pictures as you go."))
        // Always the first picture: some are right, and the rest are shown and come back.
        var steps = 0; var misses = 0
        while (!here("Now you ask")) { if (here("Not quite. This is the answer:")) misses++; if (here("Next")) onNodeWithText("Next").performClick() else onNodeWithContentDescription("Picture 1").performClick(); assertTrue(++steps < 200, "never ends") }
        assertTrue(misses > 0); assertTrue(here("Hear these once more")); assertTrue(Questions.KEY in env.store.finished); onNodeWithText("Now you ask").performClick(); assertEquals(listOf(Questions.GAME), opened)
    }

    @Test fun `the learner asks until the journey is found`() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { AskGameScreen(env) } } } }
        fun here(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        fun word(en: String) = onNode(hasClickAction() and hasAnyDescendant(hasText(en)) or hasClickAction() and hasText(en))
        onNodeWithContentDescription("Journey 1").assertIsNotEnabled(); word("Who?").run { performScrollTo(); performClick() }; onNodeWithContentDescription("Journey 1").assertIsEnabled()
        // With a guide, they say whether it is the one.
        onNodeWithText("With a guide").run { performScrollTo(); performClick() }; assertTrue(here("Ask your guide"))
        repeat(AskGame.ROUNDS) { n ->
            onNodeWithContentDescription("Journey 1").performClick(); assertTrue(here("Is it this one?")); onNodeWithText("No").performClick(); onNodeWithContentDescription("Journey 1").assertIsNotEnabled()
            onNodeWithContentDescription("Journey 2").performClick(); onNodeWithText("Yes").performClick(); assertTrue(here("That's the one!")); onNodeWithText("Next").performClick(); waitForIdle()
            assertEquals(n == AskGame.ROUNDS - 1, Questions.GAME in env.store.finished)
        }
        assertTrue(here("You found all 4 by asking.")); onNodeWithText("Another game").performClick(); assertTrue(here("Ask your guide"))
    }

    @Test fun `one acts from a card only they see and the other says what it was`() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { ActingScreen(env) {} } } } }
        fun here(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        fun tap(text: String) = onNodeWithText(text).run { runCatching { performScrollTo() }; performClick() }
        tap("A woman"); tap("Start")
        val cards = ActGame.EACH * 2; val show = Acting.guide("show").hi; val hide = Acting.guide("hide").hi
        repeat(cards) { n -> val learner = n % 2 == 1
            assertTrue(here(if (learner) "Your turn to act" else "Your guide acts.")); tap(if (learner) "Show my card" else show)
            // The guide's card is in their script alone, and nothing of a card can be seen once it is hidden.
            assertEquals(learner, here("This card is only for you.")); assertEquals(!learner, here(Acting.guide("look").hi)); assertEquals(learner, here("I'm ")); tap(if (learner) "Hide it and act" else hide)
            assertTrue(here(Acting.asked.hi)); assertFalse(here("I'm ")); assertFalse(here("You're "))
            tap(when (n) { 0 -> "Guessed, with a thing to help"; 1 -> "Not guessed"; else -> "Guessed" }); assertTrue(here("You're ")); assertTrue(here("I'm "))
            assertTrue(here(if (learner) "Your guide says:" else "You can say:")); assertFalse(Acting.KEY in env.store.finished); tap("Next")
        }
        assertTrue(here("Together: 17 of 20 points")); assertTrue(here("Hear these once more")); assertTrue(Acting.KEY in env.store.finished); tap("Another game"); assertTrue(here("Your guide acts."))
    }

    @Test fun `the big review keeps what was heard when it is left halfway`() = runComposeUiTest {
        env.store.meet(content.pointing.take(3).flatMap { it.items }.map { it.picture })
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { RefreshScreen(env, false) {} } } } }
        fun here(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        onNodeWithText("With a guide").performClick(); assertTrue(here("Say this aloud, then let them tap the picture."))
        onNodeWithText("I don't know").performClick(); assertTrue(here("Listen, then tap this picture")); assertFalse(here("I don't know"))
        onNodeWithText("Enough for now").performClick(); assertTrue(here("You found 0 of 1 by ear")); assertTrue(here("Hear these once more"))
        assertTrue(here("Still to come: ${env.store.pictures.size - 1}. They will be the first ones next time.")); assertTrue(Refresh.KEY in env.store.finished)
        onNodeWithText("Go on with the review").performClick(); assertTrue(here("Listen, then tap this picture"))
    }

    @Test fun `what was missed comes back mixed, and each answer is kept`() = runComposeUiTest {
        val sounds = content.phonemes.first(); val scenes = content.structuredInput.first { it.id == "to_from_spatial" }
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) {
            var on by remember { mutableStateOf(false) }; if (on) SnagsScreen(env) {} else PhonemesScreen(env, sounds); androidx.compose.material3.TextButton({ on = true }) { androidx.compose.material3.Text("go") } } } } }
        fun here(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        fun press(m: SemanticsMatcher) { onAllNodes(m and hasClickAction())[0].run { runCatching { performScrollTo() }; performClick() }; waitForIdle() }
        // Two of four are the same, so one answer for all of them misses some. They are kept though the round is left halfway.
        repeat(4) { press(hasText("Same")); press(hasText("Next")) }; assertEquals(2, env.store.snags.size); assertTrue(env.store.snags.keys.all { it.startsWith("phonemes:retro_dental:") })
        scenes.items.take(3).forEach { env.store.snag(scenes.key(it), false) }; press(hasText("go"))
        assertTrue(here("What you missed comes back")); var steps = 0; val seen = mutableSetOf<String>()
        while (!here("Finish")) { val kind = listOf("Are these two the same sound or different?", "Which word did you hear?", "Tap the picture that matches what you hear").single(::here); seen += kind
            if (kind.startsWith("Tap")) press(hasContentDescription("Picture 1")) else if (kind.startsWith("Are")) press(hasText("Same")) else press(SemanticsMatcher("a word") { n -> n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }.any { t -> sounds.pairs.any { it.a.hi == t.text || it.b.hi == t.text } } })
            press(hasText("Next")); assertTrue(++steps < 60, "never ends") }
        assertTrue(seen.size >= 2); assertTrue(Snags.KEY in env.store.finished); assertTrue(here("Hear these once more")); assertTrue(here("Not settled yet: ${env.store.snags.size}. They come back by themselves over the next days."))
    }

    @Test fun `with nothing missed there is a way to the games`() = runComposeUiTest {
        show { SnagsScreen(env) { opened += it } }; tap("Train your ear"); assertEquals("phonemes", opened.last())
    }

    @Test fun `two players race for the pictures`() = runComposeUiTest {
        env.store.meet(content.pointing.take(3).flatMap { it.items }.map { it.picture })
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 760.dp)) { RefreshScreen(env, true) {} } } } }
        fun here(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        fun taps(player: Int) = onAllNodes(SemanticsMatcher("player $player") { n -> n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }.any { it.startsWith("Player $player, ") } })
        assertTrue(here("Player 1: 0")); assertTrue(here("Player 2: 0")); var steps = 0
        // Both tap the first picture, and then go on: somebody wins some of them, and it ends.
        while (!here("Another game")) { if (here("Next")) onNodeWithText("Next").performClick() else { taps(1 + steps % 2)[0].performClick(); if (!here("Next")) taps(2 - steps % 2)[0].performClick() }; assertTrue(++steps < 400, "never ends") }
        assertTrue("refresh:two" in env.store.finished); assertTrue(env.store.words.isEmpty(), "a game says nothing about one learner"); onNodeWithText("Another game").performClick(); assertTrue(here("Player 1: 0"))
    }

    @Test fun `commands go on by themselves, with time to move`() = runComposeUiTest {
        mainClock.autoAdvance = false
        fun pass(ms: Long) { mainClock.advanceTimeBy(ms); waitForIdle() }
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(words, false, false)) { GuftaguTheme(fonts, false) { Box(Modifier.requiredSize(360.dp, 640.dp).testTag("screen")) { CommandScreen(env, content.routines.first()) } } } }
        pass(500); onNodeWithText("Start").performClick(); pass(500)
        onNodeWithText("Listen, watch, and do the same").assertExists(); onNodeWithText("Stand up").assertExists()
        pass(3000); onNodeWithText("Stand up").assertExists(); pass(3000); onNodeWithText("Sit down").assertExists()
        pass(5000); onNodeWithText("Listen, and do it.").assertExists(); onNodeWithText("Not yet").assertDoesNotExist()
        pass(5000); onNodeWithText("This is what it was").assertExists(); onNodeWithText("Not yet").performSemanticsAction(SemanticsActions.OnClick)
        pass(500); onNodeWithText("Listen, watch, and do the same").assertExists()
        onNodeWithText("Pause").performClick(); pass(500); pass(60_000); onNodeWithText("Listen, watch, and do the same").assertExists(); onNodeWithText("Carry on").assertExists()
    }
    @Test fun `a routine of commands holds up small, with large text, light and dark`() = holdsUp("commands", "A chair") { CommandScreen(env, content.routines.first { it.id == "dont" }) }

    @Test fun `every question to answer aloud can be found`() = runComposeUiTest {
        show { ThingsScreen(env) { opened += it } }
        for (p in Telling.PROMPTS) tap(env.gist(env.you(p.line)))
        assertEquals(Telling.PROMPTS.map { "tell-prompt:${it.id}" }, opened)
    }

    @Test fun `a longer story names who made it, in every mode`() {
        val t = content.tales.first { it.credit!!.english.isNotEmpty() && it.credit!!.english != it.credit!!.author }; val c = t.credit!!
        runComposeUiTest {
            show { StoryScreen(env, t) {} }
            onNodeWithText("By ${c.author}. Hindi by ${c.hindi}. English by ${c.english}. Published by Pratham Books on StoryWeaver under CC BY 4.0.", substring = true).assertExists()
        }
        store.update { it.copy(urduOnly = true) }
        runComposeUiTest { show { StoryScreen(env, t) {} }; onNodeWithText("A story from Pratham Books. See the original and who made it").assertExists(); onNodeWithText(c.author, substring = true).assertDoesNotExist() }
    }

    @Test fun `a card is answered and remembered`() = runComposeUiTest {
        show { ReviewScreen(env) }
        tap("Show meaning"); tap("Good")
        assertEquals(1, store.memory.size); assertEquals(1, store.log().reviews)
    }

    /** A space stays on the letter before it, so two tiles of a two-word entry can look the same. Either is right. */
    @Test fun `either of two spelling tiles that look the same is right`() {
        for ((script, word) in listOf(Script.DEVANAGARI to "टिकट घर", Script.NASTALIQ to "بڑا امام باڑہ")) for (last in listOf(false, true)) runComposeUiTest {
            val lessons = content.lessons.getValue(script)
            val lesson = lessons.first { l -> l.words.any { it.written(script) == word } }
            var right: Boolean? = null
            show { SpellPage(env, "Spelling", lesson.words.first { it.written(script) == word }, script, lessons, lesson.index, 0f) { right = it } }
            Reading.pieces(word).map { it.trim() }.forEach { p ->
                // A vowel sign stands on a dotted circle.
                val tiles = onAllNodes((hasText(p) or hasText("◌$p")) and hasClickAction())
                tiles[if (last) tiles.fetchSemanticsNodes().lastIndex else 0].run { performScrollTo(); performClick() }
                waitForIdle()
            }
            onNodeWithText(word).assertExists()
            tap("Next")
            assertEquals(true, right, "$word, taking the ${if (last) "last" else "first"} of the look-alikes")
        }
    }

    @Test fun `a backup is saved and restored through the phone`() = runComposeUiTest {
        show { ProgressTab(env, Modifier) {} }
        tap("Save backup"); onNodeWithText("Backup saved.").assertExists(); assertEquals("guftagu-backup.json", phone.name)
        store.update { it.copy(newPerDay = 20) }
        tap("Restore"); tap("Replace"); onNodeWithText("Backup restored.").assertExists()
        assertEquals(8, store.settings.newPerDay); assertEquals(1, phone.reminded)
        phone.file = null; tap("Restore"); onNodeWithText("Couldn't open that file.").assertExists()
    }

    @Test fun `a backup merged in plans the reminders anew`() = runComposeUiTest {
        show { ProgressTab(env, Modifier) {} }
        tap("Save backup")
        tap("Restore"); tap("Merge"); onNodeWithText("Backup merged.").assertExists()
        assertEquals(1, phone.reminded)
    }

    @Test fun `a cloud backup file can be linked, synced, restored and unlinked`() = runComposeUiTest {
        phone.canLinkCloudBackup = true
        show { ProfileTab(env, Modifier) {} }
        tap("Link cloud backup file")
        onNodeWithText("Cloud backup linked and synced.").assertExists()
        assertEquals("guftagu-backup.json", phone.linkedBackupName)
        store.update { it.copy(newPerDay = 20) }
        tap("Sync now")
        onNodeWithText("Cloud backup synced.").assertExists()
        assertTrue(phone.cloudText!!.contains("\"new\":20"))
        store.update { it.copy(newPerDay = 4) }
        tap("Restore from cloud")
        tap("Replace")
        onNodeWithText("Backup restored.").assertExists()
        assertEquals(20, store.settings.newPerDay)
        tap("Unlink")
        onNodeWithText("Cloud backup unlinked.").assertExists()
        assertNull(phone.linkedBackupName)
    }

    @Test fun `inline interests can be edited directly in Profile`() = runComposeUiTest {
        packs.label("# version 1\np1 | food | Chai | چائے | चाय\n")
        show { ProfileTab(env, Modifier) {} }
        onNodeWithText("What do you like to talk about?").performScrollTo()
        tap("Food · 1")
        assertTrue("Food" in store.settings.interests)
        tap("Food · 1")
        assertFalse("Food" in store.settings.interests)
    }

    /** Every text on Today and Progress, where the help with voices stands. */
    private fun shown(tongue: Tongue): List<String> = listOf<@Composable () -> Unit>({ Today(env, Modifier) {} }, { ProgressTab(env, Modifier) {} }).flatMap { screen ->
        var texts = emptyList<String>()
        runComposeUiTest {
            show(tongue = tongue, screen = screen)
            texts = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
            assertEquals(1, texts.count { it == tongue.say(phone.voiceHelp) }, "the help on one of the screens"); assertTrue(tongue.say(phone.voiceButton) in texts); assertTrue(tongue.say("Check again") in texts)
        }
        texts
    }
    @Test fun `help with voices is in the phone's own words`() {
        phone.voiceHelp = Prompts.VOICE; phone.voiceButton = Prompts.SETTINGS
        val google = listOf("Google", "گوگل", "गूगल")
        for (tongue in listOf(Tongue(words, false, false), Tongue(words, true, false), Tongue(words, true, true))) {
            val texts = shown(tongue)
            assertTrue(texts.none { t -> google.any { it in t } }, "$texts"); assertFalse(tongue.say("Install a voice") in texts)
            if (tongue.urduOnly) assertTrue(texts.none { it == Prompts.VOICE || it == Prompts.SETTINGS }, "English in Urdu only")
        }
    }
    @Test fun `help with voices stays as it was on Android`() {
        assertTrue("Speech Services by Google" in phone.voiceHelp); assertTrue("Install a voice" in shown(Tongue(words, false, false)))
    }

    @Test fun `a report's text survives being put in a web address`() {
        val text = "a b\nनमस्ते + سلام & 100%"
        assertEquals(text, java.net.URLDecoder.decode(encoded(text), "UTF-8")); assertEquals("%0A%20-_.~", encoded("\n -_.~"))
    }

    /** YouTube asks for at least 200 by 200, 16 to 9 where there's room, and nothing in front of it. */
    @Test fun `the player keeps its size and stays clear`() {
        for ((wide, tall) in listOf(320 to 500, 360 to 640, 800 to 360, 1000 to 800)) runDesktopComposeUiTest(wide, tall) {
            phone.answer = "\"1,1,3,60,0\""
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(Words(app.resolve("assets/languages/ur/urdu.txt").readText()), false, false)) { GuftaguTheme(fonts, false) { ShowScreen(env, content.shows.first { it.video != null }) } } }
            onNodeWithTag("player").assertDoesNotExist(); tap("Watch it here. YouTube will see your visit")
            val at = onNodeWithTag("player").getUnclippedBoundsInRoot(); val w = (at.right - at.left).value; val h = (at.bottom - at.top).value
            assertTrue(w >= 200 && h >= 200 && w <= wide && at.bottom.value <= tall, "$wide by $tall: $at"); if (wide != 320) assertEquals(16 / 9f, w / h, 0.05f)
            if (wide == 1000) assertTrue(w >= 480 && h >= 270, "$at")
            // The page scrolls under it, not over it.
            onNodeWithText("one day", substring = true).performScrollTo(); assertEquals(at, onNodeWithTag("player").getUnclippedBoundsInRoot()); val text = onNodeWithText("one day", substring = true).getBoundsInRoot(); assertTrue(text.top >= at.bottom || text.left >= at.right, "$wide by $tall"); assertTrue(text.bottom.value <= tall)
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/screens/player-$wide.png").apply { parentFile.mkdirs() })
        }
    }

    @Test fun `questions by people who watched it are asked beside the player`() = runComposeUiTest {
        val sample = Quiz.read("# s | https://youtu.be/abcDEF123_- | 0:05 | 0:12 | Finish | a test\n? یہ کیا ہے؟ | यह क्या है? | yeh kya hai? | What is this?\n+ مثال | मिसाल | misaal | An example\n- کہانی | कहानी | kahaani | A story\n")
        phone.answer = "\"1,2,3,60,0\""; val w = Watching("abcDEF123_-"); val other = Watching("00000000000")
        show { Page("Finish", env, top = { Player(env, w) }) { Quizzes(env, w, sample); Quizzes(env, other, sample) } }
        onNodeWithText("Questions about", substring = true).assertExists(); waitUntil { phone.calls.isNotEmpty() }; tap("Play just this clip"); assertEquals("play(5.0,12.0)", phone.calls.last())
        tap("A story"); onNodeWithContentDescription("Not this one").assertExists(); assertTrue("quiz:s" in store.finished)
    }

    @Test fun `reviewed listener moments sit under the phone calls, and nothing shows when there are none`() = runComposeUiTest {
        // The screen keeps its sets back until the recordings are read, and the moments come after them.
        packs.load()
        try {
            content.listening("")
            show { KeepScreen(env) { opened += it } }
            onNodeWithText("Watch how they listen").assertDoesNotExist(); onNodeWithText("Keep the talk going").assertExists()
            content.listening("# two | https://youtu.be/abcDEF123_- | 0:05 | 0:30 | Finish | a test, 2027-01-02\n@ 0:10 | 0:12 | nod | سر ہلانا | सिर हिलाना | sir hilaana | A slow nod\n? ہاں | हाँ | haan | Yes\n")
            opened.clear(); show { KeepScreen(env) { opened += it } }
            onNodeWithText("Watch how they listen").assertExists(); tap("Finish"); assertEquals(listOf("listen:two"), opened)
            phone.answer = "\"1,2,3,60,0\""
            show { ListeningScreen(env, "two") }
            onNodeWithText("What the listener does").assertExists(); onNodeWithText("Now you listen").assertExists(); onNodeWithText("Yes").assertExists()
            tap("Play the clip. YouTube will see your visit"); waitUntil { phone.calls.isNotEmpty() }; tap("Play this moment"); assertEquals("play(10.0,12.0)", phone.calls.last())
            tap("Done"); assertTrue("listen:two" in store.finished)
        } finally { content.listening("") }
    }

    @Test fun `a phone without a player still opens videos outside`() = runComposeUiTest {
        phone.plays = false; show { ShowScreen(env, content.shows.first { it.video != null }) }
        onNodeWithText("on this phone yet", substring = true).assertExists(); onNodeWithText("Watch it here", substring = true).assertDoesNotExist(); onNodeWithText("Open it on YouTube instead").assertExists()
    }
    @Test fun `the video page holds up small, with large text, light and dark`() = holdsUp("video", "one day") { ShowScreen(env, content.shows.first { it.video != null }) }

    @Test fun `video study guide expands key words, tricky spots, and hidden transcript`() = runComposeUiTest {
        val v = "abcDEF123_-"
        val rich = Quiz.read(
            """
            # study1 | https://youtu.be/$v | 0:05 | 0:30 | Finish | a test
            ? یہ کیا ہے؟ | यह क्या है? | yeh kya hai? | What is this?
            + مثال | मिसाल | misaal | An example
            - کہانی | कहानी | kahaani | A story
            = 0:05 | 0:09.5 | نمستے دوست | नमस्ते दोस्त | namaste dost | Hello friend
            * مثال | मिसाल | misaal | example | common noun
            @ 0:10 | 0:14 | fast | آپ کیسے ہیں؟ | आप कैसे हैं? | aap kaise hain? | How are you? | spoken fast
            """.trimIndent()
        )
        phone.answer = "\"1,2,3,60,0\""
        val w = Watching(v)
        show { Page("Finish", env, top = { Player(env, w) }) { Quizzes(env, w, rich) } }
        waitUntil { phone.calls.isNotEmpty() }
        // Transcript hidden by default
        onNodeWithText("Hello friend", substring = true).assertDoesNotExist()
        // Key words toggle + dictionary tap
        tap("Key words (1)")
        onNodeWithText("common noun", substring = true).assertExists()
        tap("example")
        assertTrue(env.asked.isNotEmpty())
        env.asked.clear()
        // Tricky spots toggle + Play this spot
        tap("Tricky spots (1)")
        onNodeWithText("Fast speech", substring = true).assertExists()
        tap("Play this spot")
        assertEquals("play(10.0,14.0)", phone.calls.last())
        // Transcript reveal + tap line to replay
        tap("Show transcript")
        tap("Hello friend")
        assertEquals("play(5.0,9.5)", phone.calls.last())
    }

    @Test fun `lists put the learner's level first and keep the rest in sight`() = runComposeUiTest {
        store.update { Settings().withPhase(5).copy(welcomed = true) }
        show { PartScreen(env, "world", {}, {}) }
        onNodeWithText("For your level").assertExists()
        listOf(4, 6).forEach { onNodeWithText("Level $it: ${Phase.of(it).title}").assertExists() }
        assertTrue(onAllNodesWithText("Level 5: ${Phase.of(5).title}").fetchSemanticsNodes().isEmpty(), "their own level is the first section")
        onNodeWithText("Level 4").performClick(); waitForIdle()
        assertTrue(onAllNodesWithText("For your level").fetchSemanticsNodes().isEmpty())
        onNodeWithText("All levels").performClick(); waitForIdle()
        onNodeWithText("For your level").assertExists()
    }

    @Test fun `speaking shows the learner's level and tucks the other levels behind one fold`() = runComposeUiTest {
        store.update { Settings().withPhase(3).copy(welcomed = true) }
        show(openFold = false) { PartScreen(env, "speaking", {}, {}) }
        onNodeWithText("For your level").assertExists()
        onNodeWithText("Other levels").assertExists()
        assertTrue(onAllNodesWithText("Level 4", substring = true).fetchSemanticsNodes().isEmpty(), "other levels stay shut until asked for")
        onNodeWithText("Other levels").run { performScrollTo(); performClick() }; waitForIdle()
        onNodeWithText("Level 4: ${Phase.of(4).title}").assertExists()
    }

    @Test fun `by ear shows the learner's level and tucks the other levels behind one fold`() = runComposeUiTest {
        store.update { Settings().withPhase(1).copy(welcomed = true) }
        show(openFold = false) { PartScreen(env, "ear", {}, {}) }
        onNodeWithText("For your level").assertExists()
        onNodeWithText("First words, one at a time").assertExists()
        onNodeWithText("Other levels").assertExists()
        onNodeWithText("Find the way").assertDoesNotExist()
        assertTrue(onAllNodesWithText("Level 2", substring = true).fetchSemanticsNodes().isEmpty(), "other levels stay shut until asked for")
        onNodeWithText("Other levels").run { performScrollTo(); performClick() }; waitForIdle()
        onNodeWithText("Level 2: ${Phase.of(2).title}").assertExists()
        onNodeWithText("Find the way").assertExists()
    }

    @Test fun `together keeps the page for the helper outside the fold`() = runComposeUiTest {
        store.update { Settings().withPhase(3).copy(welcomed = true) }
        show(openFold = false) { PartScreen(env, "together", {}, {}) }
        onNodeWithText("Other levels").assertExists()
        onNodeWithText("Practise with someone").assertDoesNotExist()
        onNodeWithText("I'm helping someone learn").performScrollTo().assertExists()
    }

    @Test fun `what has been opened is marked, and can be left out`() = runComposeUiTest {
        store.update { Settings().withPhase(3).copy(welcomed = true) }
        store.begin("story:${content.stories[0].id}")
        show { PartScreen(env, "stories", {}, {}) }
        onAllNodesWithText("Started", substring = true).onFirst().assertExists()
        onNodeWithText("New to you").performClick(); waitForIdle()
        assertTrue(onAllNodesWithText("Started", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun `WordPage shows Hindi-Urdu twins by slider and opens tapped twin`() = runComposeUiTest {
        val prev = store.settings
        val kitab = env.dictionary.value.find(Line("کتاب", "किताब", "kitaab", ""))!!
        try {
            env.asked.clear()
            store.update { it.withSpectrum(0) }
            show { WordPage(env, Asked(kitab.head.line, kitab.head.line, found = kitab)) {} }
            onAllNodesWithText("Across Hindi and Urdu").fetchSemanticsNodes().let { assertTrue(it.isEmpty(), "hidden before opening meaning") }
            tap("Show the English")
            onNodeWithText("Also said").performScrollTo().assertExists()
            onNodeWithText("Across Hindi and Urdu").assertExists()
            assertTrue(onAllNodesWithText("More Hindi").fetchSemanticsNodes().isNotEmpty())
            val firstTwinHi = env.dictionary.value.twinsOf(kitab.head, spectrum = 0).first().line.hi
            onAllNodes(hasText(firstTwinHi) and hasClickAction()).onFirst().run { performScrollTo(); performClick() }
            waitForIdle()
            assertTrue(env.asked.any { it.word.hi == firstTwinHi }, "expected $firstTwinHi in ${env.asked.map { it.word.hi }}")

            env.asked.clear()
            store.update { it.withSpectrum(4) }
            val urFirst = env.dictionary.value.twinsOf(kitab.head, spectrum = 4).first().line.hi
            assertNotEquals(firstTwinHi, urFirst)
            assertTrue(env.dictionary.value.twinsOf(kitab.head, spectrum = 4).first().stop >= 3)
        } finally {
            env.asked.clear()
            store.update { prev }
        }
    }

    @Test fun `scene pictures toggle works and pilot screens render on and off`() {
        content.sceneArt.byKey.values.flatten().forEach {
            assertTrue(app.resolve("assets/languages/ur/${it.file}").exists(), "missing ${it.file}")
        }
        val story = content.stories.first { it.id == "chaay" }
        val dialogue = content.dialogues.first { it.id == "chai_shop" }
        val clip = content.clips.first { it.id == "order" }
        runComposeUiTest {
            show { ProfileTab(env, Modifier) {} }
            onNodeWithTag("scene_pics").performScrollTo().performClick()
            waitForIdle()
            assertFalse(store.settings.scenePics)
            onNodeWithTag("scene_pics").performClick()
            waitForIdle()
            assertTrue(store.settings.scenePics)
        }
        val voicedEnv = Env(content, store, object : Speaking by Mute { override val available = true }, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone, env.dictionary, { it() }, {})
        for (enabled in listOf(true, false)) {
            store.update { it.copy(scenePics = enabled) }
            runComposeUiTest {
                show { StoryScreen(voicedEnv, story) {} }
                if (enabled) {
                    onNodeWithText("Scene 1 of 3").assertExists()
                    tap("2")
                    onNodeWithText("Scene 2 of 3").assertExists()
                } else {
                    onNodeWithText("Scene 1 of 3").assertDoesNotExist()
                }
            }
            runComposeUiTest {
                show { StoryScreen(env, story) {} }
                onNodeWithText("Words to keep").assertExists()
            }
            runComposeUiTest {
                show { DialogueScreen(env, dialogue) }
                onNodeWithText(dialogue.sub).assertExists()
            }
            runComposeUiTest {
                show { ClipScreen(env, clip) }
                onNodeWithText(clip.sub).assertExists()
            }
        }
        store.update { it.copy(scenePics = true) }
    }

    @Test fun `the days of the week`() = assertEquals(listOf("Thu", "Sun", "Mon"), listOf(0L, 3L, 4L).map(::weekday))
}
