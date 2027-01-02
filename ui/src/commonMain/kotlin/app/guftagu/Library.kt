package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.withContext
import kotlin.math.max

/** The learner's own words, as a part of Practise. */
const val MINE = "words"

/** One tile, leading to a part with the same [id], or to a page of its own if [route] is set. */
class Room(val id: String, val title: String, val picture: String, val route: String? = null)

/**
 * Everything there is has one home here: what to take in is in the Library, and what to do is in Practise.
 * A new kind of content or activity joins one of these, or a part of one, rather than getting a way in of its own.
 */
val LIBRARY = listOf(
    Room("voices", "Real voices", "voices"), Room("films", "Videos", "world"), Room("books", "Picture books", "rain"), Room("strips", "Everyday scenes", "bazaar", "strips"),
    Room("stories", "Stories", "stories"), Room(Reads.PAGE, "Something to read", "newspaper", Reads.PAGE), Room("world", "Shows and podcasts", "city"), Room("phrases", "Phrases", "phrases"), Room("dictionary", "Dictionary", "language", "look"),
    Room(RECORDINGS, "Recordings and stories", "friends", RECORDINGS),
)
val PRACTISE = listOf(
    Room(MINE, "My words", "words"), Room("talks", "Conversations", "talks"), Room("speaking", "Speaking", "speaking"),
    Room("reading", "Learn to read", "poetry"), Room("ear", "By ear", "calls"), Room("together", "Together", "friends"),
)

/** The way in to everything to take in, or the part of it that is open. */
@Composable fun Library(env: Env, modifier: Modifier, open: (String) -> Unit) {
    Teach(env, "library")
    Parted(env, modifier, open) { LibraryFront(env, modifier, open) }
}

/** The way in to everything to do, or the part of it that is open. */
@Composable fun Practise(env: Env, modifier: Modifier, open: (String) -> Unit) = Parted(env, modifier, open) { PractiseFront(env, modifier, open) }

/** A front page, or the part opened from it. The front page keeps its place while a part is open. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable private fun Parted(env: Env, modifier: Modifier, open: (String) -> Unit, front: @Composable () -> Unit) {
    val held = rememberSaveableStateHolder()
    held.SaveableStateProvider(env.part ?: "") {
        env.part?.let { id ->
            val leave = { env.part = null; held.removeState(id) }
            BackHandler { leave() }
            Box(modifier) { PartScreen(env, id, open, leave) }
        } ?: front()
    }
}

@Composable private fun Rooms(env: Env, rooms: List<Room>, open: (String) -> Unit, sub: @Composable (Room) -> String) = Tiles(rooms) { r, m ->
    Tile(env, r.picture, r.title, null, sub(r), false, m, 1.75f) { r.route?.let(open) ?: run { env.part = r.id } }
}

@Composable private fun LibraryFront(env: Env, modifier: Modifier, open: (String) -> Unit) {
    Column(modifier) {
        Box(Modifier.readable(TAB)) { SearchBar(if (env.course) "Search words, voices and stories" else "Search by word or title") { open("look") } }
        Tab(Modifier) {
            if (env.downloads.running) DownloadBar(env, open)
            val library = env.library
            val built = env.clipsBuiltIn
            val c = env.content
            // Without a course there are only recordings, and the search above.
            Rooms(env, LIBRARY.filter { if (it.id == RECORDINGS) env.gathers else env.course || it.id == "voices" }, open) { r ->
                when (r.id) {
                    "voices" -> count(built.size + library.size)
                    "films" -> tr("Videos: %d", c.watch.size + c.silentVideos.size)
                    "books" -> tr("Books: %d", c.books.size)
                    "strips" -> tr("Scenes: %d", c.strips.size)
                    "stories" -> tr("Stories: %d", c.allStories.size)
                    Reads.PAGE -> tr("For grown-ups, from easy to hard")
                    "world" -> tr("Shows: %d", c.shows.size)
                    "phrases" -> tr("Phrases: %d", c.decks.sumOf { it.phrases.size })
                    RECORDINGS -> env.privateLibrary.clips.size.let { if (it == 0) tr("Yours, and only here") else count(it) }
                    else -> tr("Look up any word")
                }
            }
            if (!env.course) {
                val aim = env.aim
                rememberUpNext(env, library, built, aim).firstOrNull()?.let {
                    Text(tr("Next for you"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                    Voice(env, it, open, aim, pictured = true)
                }
            }
        }
    }
}

@Composable private fun PractiseFront(env: Env, modifier: Modifier, open: (String) -> Unit) = Tab(modifier) {
    val s = env.store
    Text(tr("Practise"), style = MaterialTheme.typography.headlineMedium)
    // Recall always has its place here, whether or not Today asks for it.
    val queue = Guide.queue(env.content, s); val new = queue.count { it.isNew }
    if (env.course || queue.isNotEmpty()) Entry("Recall", null, when { queue.isEmpty() -> tr("Nothing is due"); queue.size == new -> tr("%d phrases to meet", new); else -> tr("%d to review, %d new", queue.size - new, new) }, false) { open("review") }
    Rooms(env, PRACTISE.filter { env.course || it.id == MINE }, open) { r ->
        when (r.id) {
            MINE -> if (s.kept.isEmpty()) tr("The ones you keep") else tr("Kept: %d", s.kept.size)
            "talks" -> tr("You take one side")
            "speaking" -> tr("Tell it in your own words")
            "reading" -> tr("A few letters at a time")
            "ear" -> tr("Listen closely, then choose")
            else -> tr("With somebody beside you")
        }
    }
}

/**
 * The ways of speaking, each at the level where it starts, laid out as [Listing] does: what is at the learner's level first, then the rest by level,
 * so nothing is out of sight. Telling about the day heads the page for anyone who can hold a conversation.
 */
@Composable private fun Speaking(env: Env, open: (String) -> Unit) {
    val level = env.settings.effectiveSpeakPhase
    val ways = buildList<Pair<Int, @Composable () -> Unit>> {
        if (level < 3) add(3 to { TellCard(env, open) })
        if (env.content.pointing.isNotEmpty()) add(1 to { SayEntry(env, open) })
        add(2 to { Entry("Routines", null, tr("Do it, say it, then teach it"), false, Pic(env, "chai")) { open("routines") } })
        add(3 to { Entry("Things to talk about", null, tr("A question, and your own answer"), false, Pic(env, "speaking")) { open("things") } })
        if (env.packs.installed.isNotEmpty()) add(3 to { Entry("One question, several voices", null, tr("Hear how different people answer it, then answer it yourself"), false, Pic(env, "voices")) { open("rounds") } })
        add(3 to { RealEntries(env, open) })
        add(4 to { Entry("Three stories from your life", null, tr("Told now and every three months, to hear how far you've come"), false, Pic(env, "stories")) { open("stories3") } })
        add(4 to { SketchEntry(env, open) })
        add(4 to { GuideStoriesEntry(env, open) })
        add(4 to { Entry("Ask someone about their life", null, tr("Questions for a call to a friend or a relative"), false, Pic(env, "friends")) { open("asking") } })
        add(4 to { SentencesEntry(env, open) })
        add(4 to { WeekEntry(env, open) })
        add(3 to { MeetingEntry(env, open) })
        add(5 to { GroupsEntry(env, open) })
        add(3 to { TalesEntry(env, open) })
        add(4 to { NoticingEntry(env, open) })
        add(4 to { PassOnEntry(env, open) })
        add(4 to { WritingEntry(env, open) })
        add(4 to { LifeListsEntry(env, open) })
        add(5 to { StretchEntry(env, open) })
        add(5 to { BehindEntry(env, open) })
        add(5 to { WaysEntry(env, open) })
        add(5 to { TenStepsEntry(env, open) })
        add(3 to { ListsEntry(env, open) })
        add(3 to { NewsEntry(env, open) })
        add(3 to { EventsEntry(env, open) })
        add(3 to { RememberEntry(env, open) })
        add(3 to { FamiliarEntry(env, open) })
        add(3 to { ToFriendEntry(env, open) })
        env.content.interviews.minOfOrNull { it.phase }?.let { add(it to { InterviewsEntry(env, open) }) }
        add(4 to { ActsEntry(env, open) })
        add(4 to { SayingsEntry(env, open) })
        add(6 to { GrowingEntry(env, open) })
        add(6 to { SprintsEntry(env, open) })
        add(6 to { WeeksEntry(env, open) })
        add(6 to { NewerEntry(env, open) })
    }
    if (level >= 3) TellCard(env, open)
    Levelled(ways, level)
}

/**
 * Lays [ways] out by the level where each starts: what is at the learner's [level] first, under "For your level", then every other level behind one fold,
 * so that nothing is out of sight.
 */
@Composable private fun Levelled(ways: List<Pair<Int, @Composable () -> Unit>>, level: Int) {
    @Composable fun heading(text: String) = Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    val levels = ways.map { it.first }.distinct().sorted()
    val mine = levels.lastOrNull { it <= level } ?: levels.first()
    heading(tr("For your level"))
    ways.filter { it.first == mine }.forEach { it.second() }
    if (levels.size > 1) Fold("Other levels") {
        (levels - mine).forEach { n ->
            heading(tr("Level %d: %s", n, tr(Phase.of(n).title)))
            ways.filter { it.first == n }.forEach { it.second() }
        }
    }
}

/**
 * Listening, each way at the level where it starts, laid out as [Speaking] does. The learner's listening level decides what comes first.
 * The sets of sounds and of sentences start where the content says they do.
 */
@Composable private fun ByEar(env: Env, open: (String) -> Unit) {
    val meta = env.content.metadata
    Levelled(buildList<Pair<Int, @Composable () -> Unit>> {
        add(1 to { PointEntry(env, open) })
        add(1 to { PictureBookEntry(env, open) })
        add(1 to { RefreshEntry(env, open) })
        add(1 to { YesNoEntry(env, open) })
        add(2 to { MarketEntry(env, open) })
        add(1 to { QuestionsEntry(env, open) })
        add(2 to { UnseenEntry(env, open) })
        add(1 to { CommandEntry(env, open) })
        add(2 to { PlacesEntry(env, open) })
        add(2 to { WayEntry(env, open) })
        add(2 to { WhenEntry(env, open) })
        add((env.content.phonemes.minOfOrNull { Curriculum.phonemePhase(it.id, meta) } ?: 1) to { PhonemesEntry(env, open) })
        add((env.content.structuredInput.minOfOrNull { Curriculum.siPhase(it, meta) } ?: 1) to { StructuredInputEntry(env, open) })
        add(1 to { SnagsEntry(env, open) })
    }, env.settings.effectivePhase)
}

/**
 * Practising with somebody, each way at the level where it starts, laid out as [Speaking] does. What the learner says with them decides what comes first.
 * What is for the person beside the learner is not part of any level, so it stays out of the fold.
 */
@Composable private fun WithSomebody(env: Env, open: (String) -> Unit) {
    Levelled(buildList<Pair<Int, @Composable () -> Unit>> {
        add(1 to { Entry("Practise with someone", null, tr("A teacher, a friend or a relative beside you, and the app between you"), TOGETHER in env.store.finished, Pic(env, "friends")) { open(TOGETHER) } })
        add(1 to { SessionsEntry(env, open) })
        add(1 to { LookBackEntry(env, open) })
        add(2 to { BarrierEntry(env, open) })
        add(2 to { RolePlaysEntry(env, open) })
        add(2 to { SwapsEntry(env, open) })
        add(2 to { FilmsEntry(env, open) })
        add(2 to { MarketEntry(env, open) })
        add(2 to { BingoEntry(env, open) })
        add(1 to { ActingEntry(env, open) })
        add(1 to { RefreshGameEntry(env, open) })
        add(1 to { AloneEntry(env, open) })
    }, env.settings.effectiveSpeakPhase)
    Entry("I'm helping someone learn", null, tr("For the person who already speaks the language"), false, Pic(env, "welcome")) { open("nurturer") }
}

/** One part of the Library or of Practise, by its id. */
@Composable fun PartScreen(env: Env, id: String, open: (String) -> Unit, back: () -> Unit) = Page((LIBRARY + PRACTISE).first { it.id == id }.title, env, back = back) {
    val s = env.store
    @Composable fun heading(text: String) = Text(tr(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    when (id) {
        "voices" -> Voices(env, open)
        MINE -> MyWords(env, open)
        "talks" -> Listing(env, env.content.dialogues.map { d -> "talk:${d.id}".let { Listed(it, it, d.title, d.ur, tr(d.sub), Curriculum.dialoguePhase(d.id, env.content.metadata)) } }, open)
        "speaking" -> Speaking(env, open)
        "reading" -> ReadingLessons(env, open)
        "ear" -> ByEar(env, open)
        "together" -> WithSomebody(env, open)
        "books" -> Books(env, open)
        "stories" -> {
            val c = env.content
            PlotsEntry(env, open)
            @Composable fun shelf(list: List<Story>, kind: String) = list.map { d -> "story:${d.id}".let { Listed(it, it, d.title, d.ur, if (kind == "Short stories") tr(d.sub) else tr(d.sub) + " · " + tr("Sentences: %d", d.lines.size), Curriculum.storyPhase(d, c.common, c.metadata), kind) } }
            Listing(env, shelf(c.stories, "Short stories") + shelf(c.bridge, "Familiar stories") + shelf(c.longer, "Longer stories") + shelf(c.fables, "Old tales"), open, mapOf(
                "Familiar stories" to "Well-known tales retold in everyday Hindi and Urdu, so you already know the plot before listening.",
                "Longer stories" to "Written for children, and good reading for learners. They come from Pratham Books.",
                "Old tales" to "From the Panchatantra and later tellings of it, known from India to Persia and beyond. We tell them in our own words.",
            ))
            // Below the filters, so the chips stay where they were on a small screen with large text.
            val fit = KnownPlots.suggested(s, s.ideas.values)
            Entry("Your guide tells one of the twenty familiar stories", null, if (fit != null) tr("Good fit next: %s", env.gist(fit.title)) else tr("A guide tells it in their own words, and you clear it up together"), false, Pic(env, "tale")) { open("${Lists.PAGE}:${ListKind.PLOTS.wire}") }
        }
        "phrases" -> Listing(env, env.content.decks.map { d ->
            val met = d.phrases.count { "${it.id}:L" in s.memory }
            "deck:${d.id}".let { Listed(it, it, d.title, d.ur, tr(d.sub) + " · " + tr("Met %d of %d", met, d.phrases.size)) }
        }, open, done = { key -> env.content.decks.first { "deck:${it.id}" == key }.phrases.all { "${it.id}:L" in s.memory } },
            started = { key -> env.content.decks.first { "deck:${it.id}" == key }.phrases.any { "${it.id}:L" in s.memory } })
        "films" -> {
            WatchEntry(env, open)
            SilentVideosEntry(env, open)
            Entry("Clips from YouTube", null, s.scenes.size.let { if (it == 0) tr("Keep sentences from any video, and practise them") else tr("Clips kept: %d", it) }, false, Pic(env, "world")) { open("videos") }
        }
        "world" -> {
            val spec = s.settings.effectiveSpectrum; val place = s.settings.place; val meta = env.content.metadata
            Quiet("Assignments for when you're ready. Listen to a real show elsewhere, then come back and answer questions about it.")
            Quiet("How hard each one is, is our guess from what it is. Nobody here has listened to judge.")
            NewsEntry(env, open)
            // The learner's own place and way of speaking come first within each level.
            val shows = env.content.shows.sortedWith(compareBy(
                { if (Curriculum.varietyMatch("show", it.id, place, meta)) 0 else 1 },
                { if (spec in Curriculum.showRegister(it.id, meta)) 0 else 1 },
            ))
            Listing(env, shows.map { w -> "show:${w.id}".let { Listed(it, it, w.title, null, (listOf(w.sub) + w.notes).map { tr(it) }.joinToString(" · "), Curriculum.showPhase(w.id, meta)) } }, open)
        }
    }
}

/** A picture to stand beside a line of text. */
class Pic(val env: Env, val name: String)

@Composable fun Entry(title: String, ur: String?, sub: String, done: Boolean, pic: Pic? = null, onClick: () -> Unit) = Panel(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        pic?.let { Thumb(it.env, it.name) }
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.titleMedium)
            if (sub.isNotEmpty()) Quiet(sub)
        }
        if (ur != null) Urdu(ur, 19, Modifier.padding(start = 12.dp), MaterialTheme.colorScheme.primary)
        if (done) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
    }
}

/** Lays [items] out side by side, as many as there is room for: two on a phone, and one if the text is very large. */
@Composable fun <T> Tiles(items: List<T>, tile: @Composable (T, Modifier) -> Unit) {
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val across = (maxWidth / (145.dp * scale)).toInt().coerceIn(1, 5)
        CompositionLocalProvider(LocalAlone provides (across == 1)) { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.chunked(across).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } }
    }
}
/** Whether a tile has the whole width, so that its picture stands beside its title. */
private val LocalAlone = compositionLocalOf { false }

@Composable private fun Framed(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) =
    Surface(onClick, modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), content = content)

/** A picture with its title under it. */
@Composable fun Tile(env: Env, picture: String, title: String, ur: String?, sub: String, done: Boolean, modifier: Modifier = Modifier, shape: Float = 1.5f, onClick: () -> Unit) = if (LocalAlone.current) Wide(env, picture, title, sub, done, onClick) else Framed(modifier, onClick) {
    Column {
        Box {
            Picture(env, picture, Modifier.fillMaxWidth().aspectRatio(if (covered(env, picture)) 1f else shape))
            if (done) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.align(Alignment.TopEnd).padding(8.dp).background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape).padding(2.dp).size(22.dp), MaterialTheme.colorScheme.secondary)
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tr(title), style = MaterialTheme.typography.titleMedium)
            if (ur != null && !env.settings.urduOnly) {
                if (env.settings.showUr) {
                    Urdu(ur, 17, color = MaterialTheme.colorScheme.primary)
                } else if (env.settings.showHi) {
                    val words = LocalTongue.current.words
                    val hi = remember(title, words) { Tongue(words, urduOnly = true, devanagari = true, hindiRegister = true).say(title) }
                    if (hi.any { it in '\u0900'..'\u097f' }) Text(hi, fontFamily = Mukta, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (sub.isNotEmpty()) Quiet(sub)
        }
    }
}

/** A tile as wide as the page, with its title beside the picture. */
@Composable private fun Wide(env: Env, picture: String, title: String, sub: String, done: Boolean, onClick: () -> Unit) = Framed(Modifier.fillMaxWidth(), onClick) {
    val alone = LocalAlone.current
    Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Picture(env, picture, Modifier.weight(if (alone) 0.55f else 0.75f).fillMaxHeight().heightIn(min = 104.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(tr(title), style = if (alone) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge); if (sub.isNotEmpty()) Quiet(sub)
            if (done) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(top = 4.dp).size(22.dp), MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable fun Thumb(env: Env, picture: String) = Picture(env, picture, Modifier.padding(end = 14.dp).size(if (LocalDensity.current.fontScale < 1.3f) 72.dp else 52.dp, 54.dp).clip(RoundedCornerShape(10.dp)))
/** What a page is about, across its top. */
@Composable fun Banner(env: Env, picture: String) = Picture(env, picture, Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = pictureWidth()).fillMaxWidth().aspectRatio(if (covered(env, picture)) 1.4f else 1.65f).clip(RoundedCornerShape(18.dp)))

private fun cover(env: Env, picture: String) = if (picture.endsWith(".jpg")) picture else picture.substringAfter(':').let { id -> env.content.books.find { "book:${it.id}" == picture }?.cover ?: "covers/$id.jpg" }
/** Whether [picture] is a story or a book that came with a cover. */
private fun covered(env: Env, picture: String) = picture.endsWith(".jpg") || picture.startsWith("book:") || (picture.startsWith("story:") && picture.substringAfter(':') in env.content.taleIds)

/** A picture from the assets, filling its place. [says] is for a screen reader. */
@Composable fun Photo(env: Env, file: String, modifier: Modifier, says: String? = null) {
    val image by produceState<ImageBitmap?>(null, file) { value = withContext(slowly) { env.phone.image(file) } }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) { image?.let { Image(it, says, Modifier.matchParentSize(), contentScale = ContentScale.Crop) } }
}

/** The whole of a picture from the assets, in its own shape. A tall one is narrower, so that something is left of the screen. */
@Composable fun Whole(env: Env, file: String, says: String? = null, over: @Composable BoxScope.() -> Unit = {}) {
    val image by produceState<ImageBitmap?>(null, file) { value = withContext(slowly) { env.phone.image(file) } }
    val shape = image?.let { it.width.toFloat() / it.height } ?: 1f
    Box(Modifier.fillMaxWidth(), Alignment.Center) { Box(Modifier.widthIn(max = if (shape < 1f && !roomy()) 230.dp else pictureWidth()).fillMaxWidth().aspectRatio(shape).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) { image?.let { Image(it, says, Modifier.matchParentSize()) }; over() } }
}

/** A drawing by its name, or what stands for an item such as "story:khat". It fills its place, and says nothing to a screen reader: the title beside it does. */
@Composable fun Picture(env: Env, picture: String, modifier: Modifier) {
    // The drawings come with a course.
    if (!env.course) { Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)); return }
    if (covered(env, picture)) {
        Photo(env, cover(env, picture), modifier)
        return
    }
    val art = remember(picture) { env.content.art.pictures.let { it[if (':' in picture) Art.of(picture) else picture] ?: it.getValue(Course.OTHER) } }
    Drawn(art, remember(art) { env.paths(art) }, modifier)
}

/** A drawing, given its [shapes] ready to paint. */
@Composable fun Drawn(art: ArtPicture, shapes: List<Pair<ArtShape, Path>>, modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(0.dp)).background(Color(art.back))) {
        val by = max(size.width / Art.WIDTH, size.height / Art.HEIGHT)
        withTransform({ translate((size.width - Art.WIDTH * by) / 2, (size.height - Art.HEIGHT * by) / 2); scale(by, by, Offset.Zero) }) {
            shapes.forEach { (s, path) -> if (s.width == 0f) drawPath(path, Color(s.color)) else drawPath(path, Color(s.color), style = Stroke(s.width, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        }
    }
}
