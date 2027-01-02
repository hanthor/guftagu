package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.*
import okio.Path.Companion.toOkioPath

/**
 * Goes through the shared screens as the iPhone shows them, with No English on, and fails on any Latin letter shown or read out.
 * It runs on the JVM with a phone, sound and downloads that stand in for the iPhone's.
 */
@OptIn(ExperimentalTestApi::class)
class UrduOnlyDevanagariTest : UrduOnlyWalk(devanagari = true)

@OptIn(ExperimentalTestApi::class)
class UrduOnlyNastaliqTest : UrduOnlyWalk(devanagari = false)

@OptIn(ExperimentalTestApi::class)
abstract class UrduOnlyWalk(private val devanagari: Boolean) {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta"))))
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val content = language.content
    private val day = 20810L
    private val store = Store(null, { day }) {}
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val sayFirst = SayFirst()
    private val phone = FakePhone(Nudge.ON_IPHONE).apply {
        voiceHelp = Prompts.VOICE; voiceButton = Prompts.SETTINGS; appSettings = {}; sayFirst = this@UrduOnlyWalk.sayFirst
    }
    private var asked by mutableStateOf<String?>(null)
    private var voice by mutableStateOf(false)
    private var privateLibrary: PrivateLibrary = NoPrivateLibrary
    private var problem by mutableStateOf<String?>(null)
    private var downloads = queue()
    private var reminding by mutableStateOf(Allowed.GRANTED)
    private lateinit var env: Env
    /** What was found, each once, with where. */
    private val found = LinkedHashMap<String, String>()

    /** A voice and ears, as an iPhone with a Hindi voice has; without them the screens say how to get one. */
    private val speaker = object : Speaking by Mute {
        override val voice get() = if (this@UrduOnlyWalk.voice) Voice.HINDI else Voice.NONE
        override val available get() = this@UrduOnlyWalk.voice
        override val audible get() = this@UrduOnlyWalk.voice
    }
    private val listener = object : Listening by Deaf {
        override val available get() = true
        override val problem get() = this@UrduOnlyWalk.problem
    }
    private val tape = object : Recording by NoTape {
        override fun record(name: String) = true
        override fun stopRecording() = true
        override fun has(name: String) = true
    }

    private fun queue(running: Boolean = false, problem: String? = null, metered: Boolean = false, all: Boolean = false): Downloading {
        val offers = listOf(Offer("a", "Delhi", 1, 20, 9, 5_000_000, "a.zip", "", mapOf("Delhi" to 20)), Offer("b", "Lucknow", 2, 30, 12, 6_000_000, "b.zip", "", mapOf("Lucknow" to 30)))
        val left = if (all) emptyList() else offers
        return object : Downloading by NoDownloads {
            override val online = true; override val running = running; override val problem = problem; override val metered = metered
            override val current = offers[0].takeIf { running }; override val progress = 0.4f
            override val wanted = if (running || problem != null) left.map { it.id } else emptyList()
            override val queued = if (running || problem != null) left else emptyList()
            override val left = left; override val towns = listOf("Delhi" to 20, "Lucknow" to 30)
            override val places get() = listOf("Delhi", "Lucknow").map { t -> Place(t, packs.installed.filter { it.title == t }, offers.filter { it.title == t }, left.filter { it.title == t }) }
            override fun from(place: String) = offers.filter { it.title == place }
            override fun progress(p: Place) = 0.4f
        }
    }

    private fun pack(id: String = "test", clips: String = SOME, names: List<String> = listOf("xa", "xb")): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            (mapOf("pack.json" to """{"format":1,"id":"$id","version":1,"title":"Lucknow","credit":"Someone","source":"https://example.org","licence":"CC BY 4.0"}""", "clips.txt" to clips) + names.associate { "$it.ogg" to "sound" })
                .forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()) }
        }
        return out.toByteArray()
    }

    /** Recordings under the ids that the hand-picked lines name, and enough answers to one question to compare them, so that those pages have something on them. */
    private fun standIns() {
        val said = "مجھے چائے پسند ہے | मुझे चाय पसंद है | | "
        val lines = content.real.recorded.flatMap { it.lines }.map { it.clip }.distinct()
            .joinToString("") { "# $it | 1 | Cooking | Mau | Woman, 18-30 | 600.0\n= 0.0 | 600.0 | $said\n" }
        val question = content.prompts.first().line
        val answers = listOf("ra" to "Woman, 18-30", "rb" to "Man, 30-45", "rc" to "Man, 18-30")
        val round = answers.joinToString("") { (id, who) -> "# $id | 1 | Cooking | Mau | $who | 20.0\n@ ${content.prompts.first().asked.first()} | ${question.hi}\n= 0.0 | 20.0 | $said\n" }
        packs.install(okio.Buffer().write(pack("stand-ins", lines + round, Regex("(?m)^# (\\w+)").findAll(lines + round).map { it.groupValues[1] }.toList())))
    }

    @BeforeTest fun learner() {
        packs.install(okio.Buffer().write(pack()))
        store.update { Settings(urduOnly = true, showHi = devanagari, showUr = !devanagari, readsHi = devanagari, readsUr = !devanagari) }
    }

    /** Someone who has been at it a while, so that the pages for what they kept have something on them. */
    private fun welcomed() {
        store.update { it.copy(level = 2, welcomed = true) }
        val line = content.phrases.values.first().line
        store.keep(Kept(line, line, day))
        store.keep(Scene("abcdefghijk", 1f, 20f, "منظر", day))
        store.tell(Telling(1, day, 40f, 0))
        store.talked(Talk(1, day, "day"))
        store.finish("story:${content.stories[0].id}")
    }

    private fun walk(body: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) { Box(Modifier.requiredSize(360.dp, 800.dp)) {
                Practice(language.words, fonts, asked, { asked = null }, { RemindersPage(it, reminding, {}, {}) }) { back ->
                    Env(content, store, speaker, listener, tape, NoClips, downloads, packs, NoPost, phone, language.dictionary, { it() }, back, privateLibrary).also { env = it }
                }
            } }
        }
        waitForIdle(); body()
        assertTrue(found.isEmpty(), "Latin letters or markup shown or read out:\n" + found.entries.joinToString("\n") { "${it.value}: ${it.key}" })
    }

    /** Checks everything on screen, shown or read out. */
    private fun ComposeUiTest.look(where: String) {
        waitForIdle()
        val nodes = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
        nodes.forEach { n ->
            val said = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                listOfNotNull(n.config.getOrNull(SemanticsProperties.StateDescription), n.config.getOrNull(SemanticsActions.OnClick)?.label)
            said.filter { LATIN.containsMatchIn(it) || '{' in it || "null" in it }.forEach { found.getOrPut(it) { where } }
        }
    }

    private fun ComposeUiTest.go(route: String) { asked = route; waitForIdle() }

    /** Presses, one after another, whatever can be pressed that hasn't been, and looks after each. This goes through a practice and whatever it opens. */
    private fun ComposeUiTest.press(where: String, most: Int = 25) {
        val pressed = HashSet<String>()
        val before = store.settings
        repeat(most) {
            val all = onAllNodes(hasClickAction() and isEnabled())
            val names = all.fetchSemanticsNodes().map { n ->
                (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).joinToString("/") to
                    n.config.getOrNull(SemanticsProperties.TestTag)
            }
            val i = names.indices.firstOrNull { names[it].second != "no_english" && names[it].first !in pressed && names[it].first !in LEAVE.map(::said) } ?: return
            pressed += names[i].first
            all[i].performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            // A press may have changed the script.
            store.update { it.copy(showHi = before.showHi, showUr = before.showUr) }
            look("$where after ${names[i].first}")
        }
    }
    private fun said(en: String) = language.words.find(en, devanagari, store.settings.hindiFirst) ?: error("No Urdu for $en")

    @Test fun `the questions at the start`() = walk {
        for (page in 0..4) {
            look("welcome $page")
            if (page == 2) { onAllNodes(hasText(said("Level %d: %s").substringBefore('%'), substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick); waitForIdle(); look("welcome level") }
            if (page == 4) onNodeWithText(said(Prompts.SETTINGS)).assertExists()
            else { onNodeWithText(said("Next")).performClick(); waitForIdle() }
        }
    }

    @Test fun `the four tabs and their parts`() = walk {
        welcomed()
        for (tab in 0..3) {
            env.tab = tab; env.part = null; waitForIdle()
            onAllNodesWithTag("fold_shut").fetchSemanticsNodes().indices.forEach { _ -> onAllNodesWithTag("fold_shut").onFirst().performSemanticsAction(SemanticsActions.OnClick); waitForIdle() }
            look("tab $tab")
        }
        for (room in LIBRARY + PRACTISE) {
            if (room.route != null) continue
            env.tab = if (room in LIBRARY) 1 else 2; env.part = room.id
            look("part ${room.id}")
        }
        // The iPhone's settings, from You, where with a voice there is no other button that opens them.
        voice = true
        env.tab = 3; env.part = null; waitForIdle()
        onAllNodesWithTag("fold_shut").fetchSemanticsNodes().indices.forEach { _ -> onAllNodesWithTag("fold_shut").onFirst().performSemanticsAction(SemanticsActions.OnClick); waitForIdle() }
        onNodeWithText(said(Prompts.SETTINGS)).assertExists()
    }

    /** Every page there is to open, for everything there is to open it with. */
    @Test fun `every page`() = walk {
        welcomed(); standIns()
        val c = content
        c.structuredInput.take(1).forEach { s -> s.items.take(3).forEach { store.snag(s.key(it), false) } }; store.snag(c.phonemes[0].key(c.phonemes[0].pairs[0]), false)
        val scripts = Script.entries.filter { c.lessons[it].orEmpty().isNotEmpty() }
        val routes = buildList {
            addAll(listOf("review", "day", "about", "nudges", "watching", "videos", "library", "all", "look", "places", "tell", "shelf", RECORDINGS, "flow", "track", "stories3", TOGETHER, "asking", "keep", "acts", "forms", "sayings",
                "chai", "strips", "phonemes", "si", "rounds", "tellings", "routines", "things", "phase", Ratings.PAGE, "placement", Comeback.PAGE, "nurturer", "pair", "partner", "silents", "paired", "studio", "sketch", GuideStories.PAGE, TenSteps.PAGE, ToFriend.PAGE, GuideStories.HERE, GuideStories.AWAY, "interviews", Events.PAGE, Familiar.PAGE, Lists.PAGE, Sentences.PAGE, Tales.PAGE, Tales.STRETCH_PAGE, SmallTalk.PAGE, Meeting.PAGE, "${Meeting.ONE}:0", Week.PAGE, Week.ROOM, "${Week.PAGE}:home", PassOn.PAGE, Writing.PAGE, "${Writing.PAGE}:new", LifeLists.PAGE, Weeks.PAGE, Noticing.PAGE, Groups.PAGE, "${Groups.PAGE}:sport", Newer.PAGE, "${Newer.PAGE}:1", "${Newer.PAGE}:${Newer.ASK}", Alone.PAGE, "roles", Swaps.PAGE, Bingo.KEY, Acting.KEY, Market.KEY, "${Market.KEY}:sell:ear", "${Market.KEY}:buy:say", "${Market.KEY}:${Market.TWO}", YesNo.KEY, Questions.KEY, Questions.GAME, Snags.KEY, Refresh.KEY, "${Refresh.KEY}:${Refresh.TWO}", Sayable.PAGE, "sprints", Growing.PAGE,
                "word:${store.kept.keys.first()}", "scene:${store.scenes.keys.first()}", "told:1", "tell:1", "clip:xa", "clip:xb"))
            addAll(listOf(Reads.PAGE, Reads.all.first().key, Reads.find("waternews")!!.key, Reads.find("ghalib")!!.key))
            addAll(listOf(Ways.PAGE, Ways.all.first().key) + TalkSetting.entries.map { it.key })
            store.list(Lists.plot("sholay", 1)); addAll(listOf("${Lists.PAGE}:${ListKind.PLOTS.wire}", "${Events.STEP}:plot-sholay") + (0..3).map { "${Events.STEP}:plot-sholay:$it" })
            News.new("بارش", "weather", 5, emptyList())!!.let { store.news(it.copy(days = listOf(Followed(day - 3, "jang", "تیز"), Followed(day - 2), Followed(day - 1)))) }; store.news(News.new("चुनाव", "vote", 6, emptyList())!!.copy(days = listOf(Followed(day)))); addAll(listOf(News.PAGE, News.key("5"), News.key("6")))
            Behind.keep(store, "xa", "t_who"); Behind.keep(store, "", "s_teller", "فلم"); Behind.keep(store, "xb", at = 2f); Behind.told(store, 1, "ماموں"); Behind.clear(store, 3, true); addAll(listOf(Behind.PAGE, Behind.ASK) + listOf("xa", "story", "talk", "speech").map(Behind::key) + (1..3).map { "${Behind.ASK}:$it" })
            addAll(listOf(Films.PAGE, "${Films.PAGE}:piku", "${Films.PAGE}:piku:0", "${Films.PAGE}:piku:4"))
            add(Plots.PAGE); add(Unseen.KIND); Unseen.stories.forEach { add(it.key) }; add(When.KIND); add("${When.KIND}:${When.TODAY}"); When.SETS.forEach { add(it.key) }
            add(Board.KIND); c.boards.forEach { add(it.key) }
            add(TownMap.KIND); c.maps.forEach { add(it.key) }
            addAll(listOf(LookBack.PAGE, "${LookBack.PAGE}:${LookBack.TWO}", LookBack.MINUTES))
            addAll(listOf(Sessions.PAGE, "${Sessions.PAGE}:all") + listOf("36", "36:$CHOOSE", "1:hello", "1:point:people", "1:phonemes:retro_dental", "1:strip:farewell", "2:back", "18:busy:kitchen").map { "${Sessions.ONE}:$it" })
            c.dialogues.forEach { add("talk:${it.id}") }
            c.allStories.forEach { add("story:${it.id}") }
            c.books.forEach { add("book:${it.id}") }
            c.watch.forEach { add("watch:${it.video}"); add("video:${it.video}@0") }
            c.clips.forEach { add("clip:${it.id}") }
            c.shows.forEach { add("show:${it.id}") }
            c.course.forEach { add("phrases:${it.id}"); add("library:${it.id}") }
            add("library:${Course.OTHER}")
            scripts.forEach { s -> c.lessons.getValue(s).indices.forEach { add("${s.id}:$it") }; add("letters:$s"); add("lines:$s") }
            c.topics.indices.forEach { add("topic:$it") }
            c.subjects.forEach { add("subject:${it.id}") }
            Life.STORIES.forEach { add("life:${it.id}") }
            Asking.OPENERS.forEach { add("ask:${it.first}") }
            c.real.talk.forEach { add("keep:${it.id}") }
            c.real.acts.forEach { add("act:${it.id}") }
            c.real.forms.forEach { add("form:${it.id}") }
            c.makes.forEach { m -> add("make:${m.id}"); listOf("do", "say", "teach").forEach { add("make:${m.id}:$it") } }
            c.strips.forEach { add("strip:${it.id}") }
            c.phonemes.forEach { add("phonemes:${it.id}") }
            c.structuredInput.forEach { add("si:${it.id}") }
            c.prompts.forEach { add("round:${it.id}") }
            Telling.PROMPTS.forEach { add("tell-prompt:${it.id}") }
            (1..6).forEach { add("check:$it") }
            c.silentVideos.forEach { add("silent:${it.id}") }
            c.interviews.forEach { add("interview:${it.id}") }
            c.rolePlays.forEach { add(it.key); add(Swaps.key(it)) }
            c.decks.forEach { add("deck:${it.id}") }
        }
        for (hears in listOf(false, true)) {
            voice = hears
            for (r in routes) { go(r); look(r) }
            go("review"); go("day")
        }
        for (r in listOf("keep:${content.real.talk.first().id}", "act:${content.real.acts.first().id}", "form:${content.real.forms.first().id}", "round:${content.prompts.first().id}")) {
            go(r); press(r)
            go("day"); go(r)
            for (gone in listOf("These recordings aren't on the phone any more.", "One moment…")) onNodeWithText(said(gone)).assertDoesNotExist()
        }
    }

    /** One of each kind of page, pressing through it. */
    @Test fun `practice, recordings and what they lead to`() = walk {
        welcomed(); voice = true
        val c = content
        val script = Script.entries.first { c.lessons[it].orEmpty().isNotEmpty() }
        for (r in listOf("review", "day", "talk:${c.dialogues[0].id}", "story:${c.stories[0].id}", "story:${c.longer.last().id}", "book:${c.books[0].id}", "watching", "watch:${c.watch[0].video}", "videos",
            "scene:${store.scenes.keys.first()}", "clip:xa", "clip:xb", "clip:${c.clips[0].id}", "show:${c.shows[0].id}", "word:${store.kept.keys.first()}", "${script.id}:0", "letters:$script", "lines:$script",
            "topic:0", "tell", "told:1", "tell-prompt:${Telling.PROMPTS[0].id}", "life:${Life.STORIES[0].id}", "ask:day", "look", "shelf", "flow", "track", TOGETHER, "make:chai:teach", "strip:${c.strips[0].id}",
            "phonemes:${c.phonemes[0].id}", "si:${c.structuredInput[0].id}", "placement", "check:2", "phase", Ratings.PAGE, "nurturer", "sketch", GuideStories.HERE, "silent:${c.silentVideos[0].id}", "interview:${c.interviews.first { it.kind != InterviewKind.ROUTINE }.id}", "interview:${c.interviews.first { it.kind == InterviewKind.WORK }.id}", Events.PAGE, "interview:${c.interviews[0].id}", "sprints", "deck:${c.decks[0].id}")) {
            go(r); press(r); env.asked.clear()
        }
    }

    @Test fun `the six steps of an everyday event`() = walk {
        welcomed(); voice = true
        val id = Events.all(content)[0].id
        for (st in EventStep.entries) {
            store.event(id) { EventRun(true, listOf("ایک", "دو", "تین"), listOf("نیا"), "private_1", st.ordinal) }
            go("interview:$id"); look("event $st"); go("${Events.STEP}:$id:${st.ordinal}"); look("step $st")
        }
    }

    @Test fun `a place and a thing they both know`() = walk {
        welcomed(); voice = true
        go(Familiar.PAGE); press(Familiar.PAGE)
        for (id in listOf("place_street", "way_bus", "thing_lock")) for (st in EventStep.entries) {
            store.event(id) { EventRun(false, listOf("ایک", "دو", "تین"), listOf("نیا"), "private_1", st.ordinal) }
            go("interview:$id"); look("$id $st"); go("${Events.STEP}:$id:${st.ordinal}"); look("$id step $st")
        }
        go(Familiar.PAGE); look("known, begun"); go("sketch:${Sketches.PLACE}"); look("its map")
    }

    @Test fun `the lists to draw on`() = walk {
        welcomed(); voice = true
        for (k in ListKind.entries) {
            val i = Lists.idea(k, "میلہ", 1L, store.ideas.values)!!; store.list(i)
            go("${Lists.PAGE}:${k.wire}"); look("list ${k.wire}"); go("${Events.STEP}:${i.id}"); look("steps ${k.wire}")
            for (st in EventStep.entries.filter { it >= k.first }) { store.event(i.id) { EventRun(cues = listOf("ایک", "دو", "تین"), story = "private_1", done = st.ordinal) }; go("${Events.STEP}:${i.id}:${st.ordinal}"); look("${k.wire} $st") }
        }
        store.list(Lists.idea(content.rolePlays[0], 2L)); go("${Events.STEP}:play-${content.rolePlays[0].id}"); look("a role-play on the list"); go(Lists.PAGE); press(Lists.PAGE)
    }

    @Test fun `a day they shared, and its photos`() = walk {
        welcomed(); voice = true; val names = listOf("aaaaaa", "bbbbbb").map(Shared::name); phone.picked = names
        go(Shared.PAGE); look("no days yet"); val i = Lists.idea(ListKind.DAYS, "میلہ", 1L, emptyList())!!; store.list(i)
        go("${Events.STEP}:${i.id}"); look("before the day"); go("${Shared.ALBUM}:${i.id}"); look("no photos yet")
        env.photos.add(i.id, names); env.photos.add("own-9", listOf(Shared.name("cccccc"))); go("${Shared.ALBUM}:${i.id}"); look("its photos"); go(Shared.PAGE); look("a day, and lost photos")
        for (st in EventStep.entries) { store.event(i.id) { EventRun(true, listOf("ایک", "دو", "تین"), story = "private_1", done = st.ordinal) }; go("${Events.STEP}:${i.id}:${st.ordinal}"); look("day $st") }
        go("${Shared.HEAR}:${i.id}"); look("its recording")
    }

    @Test fun `a helper who plays the learner`() = walk {
        welcomed(); voice = true
        val r = content.rolePlays[0]
        for (round in 0..1) for (st in Swaps.STEPS) {
            store.event(Swaps.id(r, round)) { EventRun(words = listOf("نیا"), story = "private_1", done = st.ordinal) }
            go(Swaps.PAGE); look("swaps $round $st"); go(Swaps.key(r)); look("swap $round $st")
            go("${Swaps.key(r)}:$round:${st.ordinal}"); look("swap step $round $st"); press("${Swaps.key(r)}:$round:${st.ordinal}")
            store.event(Swaps.id(r, round)) { EventRun(story = "private_1", done = 5) }
        }
        go(Swaps.key(r)); look("swap over")
    }

    @Test fun `what is told to a helper`() = walk {
        welcomed(); voice = true; store.finish("story:${content.allStories[0].id}")
        for (k in TaleKind.entries) {
            go("${Tales.PAGE}:${k.wire}"); look("tell ${k.wire}")
            val t = Tales.new(k, "", Tales.ideas(k).firstOrNull()?.first ?: "story:${content.allStories[0].id}", 1L, store.tales.values)!!
            for (st in TaleStep.entries.map { it.ordinal } + TaleStep.entries.size) for (n in 1..if (k.more) 2 else 1) {
                val part = TalePart(st > 0, "گھر", if (st > 1) "private_1" else "", st > 2, 1)
                store.tale(t.copy(parts = List(n - 1) { TalePart(true, "گھر", "private_1", true, 1) } + part)); go("${Tales.ONE}:${t.id}"); look("${k.wire} $n $st")
                if (st < TaleStep.entries.size) { go("${Tales.ONE}:${t.id}:$st"); look("${k.wire} $n step $st") }
            }
            if (k.more) { store.tale(store.tales.getValue(t.id).copy(over = true)); go("${Tales.ONE}:${t.id}"); look("${k.wire} over") }
            go("${Tales.ONE}:${t.id}:${Tales.SELF}"); look("${k.wire} on one's own")
        }
        go(Tales.PAGE); press(Tales.PAGE); go(Tales.STRETCH_PAGE); look(Tales.STRETCH_PAGE); press(Tales.STRETCH_PAGE)
    }

    @Test fun `what is told to many people`() = walk {
        welcomed(); voice = true; val t = Tales.new(TaleKind.LIFE, "", "lost", 1L, emptyList())!!; store.tale(t); val b = Tales.new(TaleKind.BACK, "دادی کا گھر", "", 2L, emptyList())!!; store.tale(b)
        go(PassOn.PAGE); look("stories to tell"); go("${PassOn.PAGE}:${PassOn.key(t)}"); look("one's own, not told yet")
        env.passed.told(PassOn.key(t), "سلیم", day); go(PassOn.PAGE); look("stories, one told"); go("${PassOn.PAGE}:${PassOn.key(t)}"); look("one's own, told")
        go("${PassOn.PAGE}:${PassOn.key(b)}"); look("may it be told"); env.passed.allow(PassOn.key(b), "ایک گھر", ""); go("${PassOn.PAGE}:${PassOn.key(b)}"); look("theirs, to tell")
        env.passed.close(PassOn.key(b)); go(PassOn.PAGE); go("${PassOn.PAGE}:${PassOn.key(b)}"); look("private")
    }

    @Test fun `a page written to somebody`() = walk {
        welcomed(); env.journal.draft(Draft("سلیم", "آج بارش ہوئی۔")); go("${Writing.PAGE}:new"); look("writing"); env.journal.keep(day); go(Writing.PAGE); look("the journal"); go("${Writing.ONE}:1"); look("a page"); go("${Writing.ONE}:1:${Writing.READ}"); look("as they read it")
        env.journal.answer(1, "یہاں بھی!", "آج بہت بارش ہوئی۔", day); go(Writing.PAGE); go("${Writing.ONE}:1"); look("answered")
    }

    @Test fun `lists of life`() = walk {
        welcomed(); voice = true; val l = LifeLists.begin("کھانے کے بعد", "step", 1L, emptyList())!!; store.lifeList(l); go(LifeLists.PAGE); look("the lists of life"); go("${LifeLists.ONE}:1"); look("a new list")
        store.lifeList(l.add("چائے", 0).add("تاش", 0).ask("پڑوسی").add("ریڈیو", 1).add("سیر", 1)); go(LifeLists.PAGE); go("${LifeLists.ONE}:1"); look("a list with two people on it")
        store.lifeList(store.lifeLists.getValue(1).name("شام کے کام").name("فرصت")); look("a list with its name"); go(LifeLists.PAGE); look("the lists, one of them named")
        store.weeks(Weeks.begin(Weeks.picks[0], 1L)); store.weeks(Weeks.begin("سائیکل بیچنا", 2L, store.weeks.values)!!); go(Weeks.PAGE); look("weeks on one thing"); go("${Weeks.PAGE}:${Weeks.picks[0].id}"); look("one plan"); go("${Swaps.ONE}:w2"); look("acting out their own")
    }

    @Test fun `what is watched and then explained`() = walk {
        welcomed(); voice = true; val names = listOf(Shared.name("aaaaaa")); phone.picked = names; val id = env.sights.begin("چائے کی دکان", day)!!.id; fun page(what: String) { go(Noticing.PAGE); go("${Noticing.PAGE}:$id"); look(what) }
        page("nothing noted"); env.sights.note(id, NoteSort.SEEN, "ایک آدمی آیا"); env.sights.note(id, NoteSort.WONDER, "کیوں؟"); env.sights.note(id, NoteSort.VOICE, Noticing.sound(id, 3), 4f); env.sights.note(id, NoteSort.PHOTO, names[0]); page("notes"); go("${Noticing.ASK}:$id"); look("describing it")
        env.sights.explained(id, "سلیم", "private_1", day); page("one explained it"); go("${Noticing.ASK}:$id"); look("describing it again"); env.sights.explained(id, "ندا", "", day); page("two explained it"); go(Noticing.PAGE); look("places watched")
    }

    @Test fun `one thing said to four people`() = walk {
        welcomed(); store.update { it.copy(level = 5) }; go(Ways.PAGE); look(Ways.PAGE); val m = Ways.all.first()
        fun on(en: String) { onAllNodes(hasText(said(en)) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick); waitForIdle() }
        for (v in listOf(true, false)) {
            voice = v; go(Ways.PAGE); go(m.key)
            repeat(Hearer.entries.size) { n -> look("${m.key} $n"); on("A child"); look("${m.key} $n answered"); on("Next") }
            look("${m.key} all four"); on("Now you say it"); look("${m.key} to say"); press("${m.key} to say")
        }
    }

    @Test fun `one's own recording a sentence at a time`() = walk {
        welcomed(); voice = true; val t = Telling(1, day, 20f); go(Sentences.PAGE); look("sentences, none yet")
        store.tell(t); go(Sentences.PAGE); look("sentences"); go("${Sentences.PAGE}:1"); look("sentences, begun"); press("${Sentences.PAGE}:1")
        for (far in listOf(5f, 20f)) for (voice in listOf(0f, 2f)) {
            store.tell((1..3).fold(t) { x, n -> Sentences.put(x, Sentence(n, n * 2f, n * 2f + 2, day, "मैं घर गया", if (n == 1) "मैंने कहा" else "उसने कहा", "ने", voice)) }.copy(far = far))
            go("${Sentences.PAGE}:1"); look("sentences $far $voice"); press("${Sentences.PAGE}:1"); go("told:1"); look("told with sentences $far $voice"); go("tell:1"); look("tell with sentences $far $voice")
        }
    }

    /** As after a backup, or a choice made before No English was turned on. */
    @Test fun `a helper who had chosen roman letters is shown none`() {
        privateLibrary = object : PrivateLibrary by NoPrivateLibrary { override val profile = NurturerProfile("رہنما", "ro", true) }
        walk {
            welcomed()
            for (r in listOf("nurturer", "pair:nurturer", "paired:nurturer", "studio:record:0", "sketch")) { go(r); look(r) }
        }
    }

    @Test fun `what iOS refuses is explained`() = walk {
        welcomed(); voice = true
        for (why in listOf(Trouble.MICROPHONE, Trouble.SPEECH, Trouble.OFFLINE, Trouble.UNHEARD, Trouble.BROKEN)) {
            problem = why; go("review"); look(why)
            var n = 0
            while (onAllNodesWithText(said(why)).fetchSemanticsNodes().isEmpty()) {
                val next = onAllNodes(hasText(said("Show meaning")) or hasText(said("Show the answer"))).fetchSemanticsNodes()
                assertTrue(next.isNotEmpty() && n++ < 3, "$why isn't on the page")
                onAllNodes(hasText(said("Show meaning")) or hasText(said("Show the answer"))).onFirst().performClick(); waitForIdle(); look(why)
            }
            go("day")
        }
    }

    @Test fun `recordings and downloads`() {
        // The screens are handed the queue once, so each state of it starts the app anew.
        for ((name, state, shows) in listOf(Triple("offers", queue(), "Download everything"), Triple("mobile", queue(metered = true), "Download everything"),
            Triple("running", queue(running = true), "Stop"), Triple("stopped", queue(problem = STOPPED), STOPPED), Triple("all", queue(all = true), "You have every recording there is so far."))) {
            downloads = state
            // Pressing through the page before may have removed it.
            packs.install(okio.Buffer().write(pack()))
            walk {
                welcomed(); go("places")
                assertTrue(onAllNodesWithText(said(shows).substringBefore('%'), substring = true).fetchSemanticsNodes().isNotEmpty(), "$name: no \"$shows\"")
                press("places $name"); look("places $name")
            }
        }
    }

    @Test fun reminders() = walk {
        welcomed(); go("nudges")
        for (allowed in Allowed.entries) { reminding = allowed; look("reminders off, $allowed") }
        store.update { it.copy(nudges = it.nudges.withUsual(Nudge.ON_IPHONE).copy(weekly = true)) }
        for (allowed in Allowed.entries) { reminding = allowed; look("reminders on, $allowed") }
    }

    @Test fun `why the phone will ask, before it does`() = walk {
        welcomed(); go("review")
        var asks = 0
        for (reason in Prompts.reasons.values) {
            sayFirst.before(true, reason) { asks++ }
            waitForIdle()
            onNodeWithText(said(reason)).assertExists()
            look(reason)
            onNodeWithText(said("Continue")).performClick(); waitForIdle()
            onNodeWithText(said(reason)).assertDoesNotExist()
        }
        assertEquals(2, asks)
        // Sent elsewhere meanwhile, as by a tapped notification, they are asked nothing.
        sayFirst.before(true, Prompts.reasons.values.first()) { asks++ }
        waitForIdle(); go("day"); sayFirst.go()
        assertEquals(2, asks)
    }

    @Test fun `with No English a phone that has settings for the app offers them`() {
        var opened = 0
        for (has in listOf(true, false)) {
            phone.appSettings = if (has) ({ opened++; Unit }) else null
            // With a voice there is no other button by that name.
            voice = true
            walk {
                welcomed(); env.tab = 3; waitForIdle()
                onAllNodesWithTag("fold_shut").onFirst().performSemanticsAction(SemanticsActions.OnClick); waitForIdle()
                if (has) {
                    onNodeWithText(said(Prompts.SETTINGS)).performSemanticsAction(SemanticsActions.OnClick); waitForIdle(); assertEquals(1, opened)
                    store.update { it.copy(urduOnly = false) }; waitForIdle(); onNodeWithText(Prompts.SETTINGS).assertDoesNotExist()
                    store.update { it.copy(urduOnly = true) }
                } else onNodeWithText(said(Prompts.SETTINGS)).assertDoesNotExist()
            }
        }
    }

    private companion object {
        const val STOPPED = "The download stopped partway."
        const val SOME = """# xa | 1 | Cooking | Lucknow | Woman, 18-30 | 12.0
@ آپ کو کیا پکانا پسند ہے؟ | आपको क्या पकाना पसंद है?
= 0.25 | 6.00 | مجھے بریانی پکانا بہت پسند ہے | मुझे बिरयानी पकाना बहुत पसंद है | | 
= 6.10 | 11.80 | سب سے پہلے پیاز کو اچھی طرح بھونتی ہوں | सबसे पहले प्याज़ को अच्छी तरह भूनती हूँ | | 
# xb | 4 | Phone call | Mau | Two people | 80.0 | First speaker | Second speaker
= 0.20 | 2.00 | A: ہیلو جی آپ کون بول رہے ہیں | A: हैलो जी आप कौन बोल रहे हैं | | 
= 2.10 | 79.00 | B: جی میں دکان سے بول رہا ہوں | B: जी मैं दुकान से बोल रहा हूँ | | 
"""
        val LATIN = Regex("[A-Za-z\\u00C0-\\u024F]")
        /** What leads away from the page being gone through. */
        val LEAVE = listOf("Back", "Today", "Library", "Practise", "You")
    }
}
