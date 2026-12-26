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

/** The learner's own words, as a part of the Library. */
const val MINE = "words"
/** A part of the Library: its drawing has the same name as its [id]. */
private class Room(val id: String, val title: String, val sub: String)
/** The first stands across the whole page. */
private val ROOMS = listOf(
    Room("voices", "Real voices", ""), Room("talks", "Conversations", "You take one side"), Room("stories", "Stories", "To hear and to read"), Room("speaking", "Speaking", "Tell it in your own words"),
    Room("phrases", "Phrases", "Ready to use, by subject"), Room(MINE, "My words", ""), Room("world", "Out in the world", "Shows and videos"),
)

/** The way in to everything there is, all in sight at once, or the part of it that is open. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable fun Library(env: Env, modifier: Modifier, open: (String) -> Unit) {
    Teach(env, "library")
    // The front page keeps its place while a part is open.
    val held = rememberSaveableStateHolder()
    held.SaveableStateProvider(env.part ?: "") {
        env.part?.let { id ->
            val leave = { env.part = null; held.removeState(id) }
            BackHandler { leave() }
            Box(modifier) { PartScreen(env, id, open, leave) }
        } ?: Front(env, modifier, open)
    }
}

@Composable private fun Front(env: Env, modifier: Modifier, open: (String) -> Unit) {
    Column(modifier) {
        SearchBar(if (env.course) "Search words, voices and stories" else "Search by word or title") { open("look") }
        Tab(Modifier) {
            if (env.downloads.running) DownloadBar(env, open)
            val library = env.library
            val built = env.clipsBuiltIn
            val wide = ROOMS[0]
            Wide(env, wide.id, wide.title, count(built.size + library.size), false) { env.part = wide.id }
            Tiles(ROOMS.drop(1).filter { env.course || it.id == MINE }) { p, m ->
                Tile(env, p.id, p.title, null, if (p.id != MINE) tr(p.sub) else if (env.store.kept.isEmpty()) tr("The ones you keep") else tr("Kept: %d", env.store.kept.size), false, m, 1.75f) { env.part = p.id }
            }
            if (env.course) Entry("By theme", null, tr("%d everyday themes to explore anytime", env.content.course.size), false, Pic(env, "welcome")) { open("course") }
            val aim = env.aim
            rememberUpNext(env, library, built, aim).firstOrNull()?.let {
                Text(tr("Next for you"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                Voice(env, it, open, aim, pictured = true)
            }
        }
    }
}

/** One part of the Library, by its id. */
@Composable fun PartScreen(env: Env, id: String, open: (String) -> Unit, back: () -> Unit) = Page(ROOMS.first { it.id == id }.title, env, back = back) {
    val s = env.store
    when (id) {
        "voices" -> Voices(env, open)
        MINE -> MyWords(env, open)
        "talks" -> Tiles(env.content.dialogues) { d, m -> "talk:${d.id}".let { Tile(env, Art.of(it), d.title, d.ur, tr(d.sub), it in s.finished, m) { open(it) } } }
        "speaking" -> {
            TellCard(env, open)
            Entry("Practise with someone", null, tr("A teacher, a friend or a relative beside you, and the app between you"), TOGETHER in s.finished, Pic(env, "friends")) { open(TOGETHER) }
            BarrierEntry(env, open)
            Entry("Three stories from your life", null, tr("Told now and every three months, to hear how far you've come"), false, Pic(env, "stories")) { open("stories3") }
            SketchEntry(env, open)
            Entry("Ask someone about their life", null, tr("Questions for a call to a friend or a relative"), false, Pic(env, "friends")) { open("asking") }
            InterviewsEntry(env, open)
            RealEntries(env, open)
            MakeEntry(env, open)
            Text(tr("Things to talk about"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            Quiet("Tell the same story three times, each time with less time. Fluency comes from the repetition.")
            env.content.topics.forEachIndexed { i, t -> Entry(env.gist(env.you(t.line)), null, if (env.settings.urduOnly) "" else t.line.ro, "topic:$i" in s.finished, Pic(env, Art.of("topic:$i"))) { open("topic:$i") } }
        }
        "stories" -> {
            @Composable fun shelf(list: List<Story>, sub: @Composable (Story) -> String) = Tiles(list) { d, m -> "story:${d.id}".let { Tile(env, it, d.title, d.ur, sub(d), it in s.finished, m) { open(it) } } }
            // Beginners need them first; the others still find them at the end.
            val early = s.settings.effectivePhase <= 2
            if (early) { Books(env, open); StripsEntry(env, open); PhonemesEntry(env, open); StructuredInputEntry(env, open); Text(tr("Short stories"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge) }
            shelf(env.content.stories) { tr(it.sub) }
            if (env.content.bridge.isNotEmpty()) {
                Text(tr("Familiar stories (Phase 3A)"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                Quiet("Well-known tales retold in everyday Hindi and Urdu, so you already know the plot before listening.")
                shelf(env.content.bridge) { tr(it.sub) + " · " + tr("Sentences: %d", it.lines.size) }
            }
            Text(tr("Longer stories, the easiest first"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            Quiet("Written for children, and good reading for learners. They come from Pratham Books.")
            shelf(env.content.longer) { tr(it.sub) + " · " + tr("Sentences: %d", it.lines.size) }
            Text(tr("Old tales, the easiest first"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            Quiet("From the Panchatantra and later tellings of it, known from India to Persia and beyond. We tell them in our own words.")
            shelf(env.content.fables) { tr(it.sub) + " · " + tr("Sentences: %d", it.lines.size) }
            if (!early) { Books(env, open); StripsEntry(env, open); PhonemesEntry(env, open); StructuredInputEntry(env, open) }
        }
        "phrases" -> Tiles(env.content.decks) { d, m ->
            val met = d.phrases.count { "${it.id}:L" in s.memory }
            Tile(env, Art.of("deck:${d.id}"), d.title, d.ur, tr(d.sub) + " · " + tr("Met %d of %d", met, d.phrases.size), met == d.phrases.size, m) { open("deck:${d.id}") }
        }
        "world" -> {
            val spec = s.settings.effectiveSpectrum
            Quiet("Assignments for when you're ready. Listen to a real show elsewhere, then come back and answer questions about it.")
            WatchEntry(env, open)
            SilentVideosEntry(env, open)
            Entry("Clips from YouTube", null, s.scenes.size.let { if (it == 0) tr("Keep sentences from any video, and practise them") else tr("Clips kept: %d", it) }, false, Pic(env, "world")) { open("videos") }
            SprintsEntry(env, open)
            val place = s.settings.place
            listOf(4, 5, 6).forEach { ph ->
                val p = Phase.of(ph)
                val group = env.content.shows.filter { Curriculum.showPhase(it.id, env.content.metadata) == ph }
                    .sortedWith(compareBy(
                        { if (Curriculum.varietyMatch("show", it.id, place, env.content.metadata)) 0 else 1 },
                        { if (spec in Curriculum.showRegister(it.id, env.content.metadata)) 0 else 1 },
                    ))
                if (group.isNotEmpty()) {
                    Text(tr("Phase %d: %s", p.number, tr(p.title)), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                    group.forEach { w -> "show:${w.id}".let { Entry(w.title, null, tr(w.sub), it in s.finished, Pic(env, Art.of(it))) { open(it) } } }
                }
            }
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
@Composable fun Banner(env: Env, picture: String) = Picture(env, picture, Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 480.dp).fillMaxWidth().aspectRatio(if (covered(env, picture)) 1.4f else 1.65f).clip(RoundedCornerShape(18.dp)))

private fun cover(env: Env, picture: String) = picture.substringAfter(':').let { id -> env.content.books.find { "book:${it.id}" == picture }?.cover ?: "covers/$id.jpg" }
/** Whether [picture] is a story or a book that came with a cover. */
private fun covered(env: Env, picture: String) = picture.startsWith("book:") || (picture.startsWith("story:") && picture.substringAfter(':') in env.content.taleIds)

/** A picture from the assets, filling its place. [says] is for a screen reader. */
@Composable fun Photo(env: Env, file: String, modifier: Modifier, says: String? = null) {
    val image by produceState<ImageBitmap?>(null, file) { value = withContext(slowly) { env.phone.image(file) } }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) { image?.let { Image(it, says, Modifier.matchParentSize(), contentScale = ContentScale.Crop) } }
}

/** The whole of a picture from the assets, in its own shape. A tall one is narrower, so that something is left of the screen. */
@Composable fun Whole(env: Env, file: String, says: String? = null) {
    val image by produceState<ImageBitmap?>(null, file) { value = withContext(slowly) { env.phone.image(file) } }
    val shape = image?.let { it.width.toFloat() / it.height } ?: 1f
    Box(Modifier.fillMaxWidth(), Alignment.Center) { Box(Modifier.widthIn(max = if (shape < 1f) 230.dp else 480.dp).fillMaxWidth().aspectRatio(shape).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) { image?.let { Image(it, says, Modifier.matchParentSize()) } } }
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
    val shapes = remember(art) { env.paths(art) }
    Canvas(modifier.clip(RoundedCornerShape(0.dp)).background(Color(art.back))) {
        val by = max(size.width / Art.WIDTH, size.height / Art.HEIGHT)
        withTransform({ translate((size.width - Art.WIDTH * by) / 2, (size.height - Art.HEIGHT * by) / 2); scale(by, by, Offset.Zero) }) {
            shapes.forEach { (s, path) -> if (s.width == 0f) drawPath(path, Color(s.color)) else drawPath(path, Color(s.color), style = Stroke(s.width, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        }
    }
}
