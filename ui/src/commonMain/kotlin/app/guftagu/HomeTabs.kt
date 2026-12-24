package app.guftagu

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp

@Composable fun Tab(modifier: Modifier, body: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = body)

/** A few questions, one to a page, that set the starting level and what Today offers. Nothing here is a test, and all of it can be changed later. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable fun Welcome(env: Env, first: Boolean = true, done: () -> Unit) {
    val s = env.store
    val set = s.settings
    var at by rememberSaveable { mutableIntStateOf(0) }
    val last = 4
    if (first) Teach(env, "welcome")
    BackHandler(at > 0) { at-- }
    fun answer(f: (Settings) -> Settings) = s.update(f)
    Scaffold(bottomBar = {
        Column(Modifier.navigationBarsPadding().padding(16.dp)) {
            Primary(if (at == last) "Start" else "Next", enabled = at > 0 || set.level > 0) { if (at == last) done() else at++ }
            if (at == 0 && first) TextButton(done, Modifier.fillMaxWidth()) { Text(tr("Skip the questions")) }
        }
    }) { pad -> key(at) { Tab(Modifier.padding(pad)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (at > 0 || !first) IconButton({ if (at > 0) at-- else done() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) }
            LinearProgressIndicator({ (at + 1f) / (last + 1) }, Modifier.weight(1f), drawStopIndicator = {})
        }
        when (at) {
            0 -> {
                if (first) { Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("गुफ़्तगू", fontFamily = Mukta, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary); Urdu("گفتگو", 36, color = MaterialTheme.colorScheme.primary) }
                    Text(tr("Zabaan as people really speak it, in Lucknow and beyond: Hindi and Urdu alike, with recordings of real people."), style = MaterialTheme.typography.bodyLarge) }
                Text(tr("How well do you speak now?"), style = MaterialTheme.typography.headlineSmall)
                LEVELS.forEachIndexed { i, (name, sub) -> Pick(set.level == i + 1, name, sub) { answer { it.copy(level = i + 1, newPerDay = if (it.newPerDay in listOf(4, 8)) (if (i == 0) 4 else 8) else it.newPerDay) } } }
                Quiet("A first guess is enough. The app adjusts as you go.")
                if (set.level == 1) Quiet("Guftagu is made for people who can already say a little. You can start here, but take a beginners' course alongside it.")
            }
            1 -> {
                Text(tr("Can you read these?"), style = MaterialTheme.typography.headlineSmall)
                Panel { ReadsPicker(env) }
                if (set.learning.isNotEmpty()) {
                    Text(tr("Would you like to learn to read?"), style = MaterialTheme.typography.titleMedium)
                    Pick(!set.noReading, "Yes, a little each day", "Five minutes, a few letters at a time") { answer { it.copy(noReading = false) } }
                    Pick(set.noReading, "Not now", "Just listening and speaking") { answer { it.copy(noReading = true) } }
                }
            }
            2 -> {
                Text(tr("Which way would you like to lean?"), style = MaterialTheme.typography.headlineSmall)
                Quiet("Everyday speech is mostly the same. The difference is in some of the words, and in the writing.")
                LEANS.forEach { (k, name, sub) -> Pick(set.lean == k, name, sub) { answer { it.copy(lean = k, showUr = k != "hi" || it.readsUr, showHi = k != "ur" || it.readsHi || !it.readsUr) } } }
                PlacePicker(env)
            }
            3 -> {
                Text(tr("What do you like to talk about?"), style = MaterialTheme.typography.headlineSmall)
                Quiet("Choose up to three, or none.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Course.INTERESTS.keys.filter { it in set.interests || env.packs.labels.count(it) > 0 }.forEach { k -> val on = k in set.interests
                        FilterChip(on, { answer { it.copy(interests = if (on) it.interests - k else it.interests + k) } }, { Text(tr(k), Modifier.padding(vertical = 10.dp)) }, enabled = on || set.interests.size < 3) }
                }
                Course.INTERESTS.keys.filter { it in set.interests }.forEach { k -> val n = env.packs.labels.count(k); if (n < Course.THIN) Text(tr("%s: only %d recordings so far, so you'll soon have heard them.", tr(k), n), style = MaterialTheme.typography.bodyMedium) }
                Quiet("Other subjects still come up, so that you hear a bit of everything.")
            }
            else -> {
                Text(tr("Last things"), style = MaterialTheme.typography.headlineSmall)
                Panel { Text(tr("When I speak about myself, I say"), style = MaterialTheme.typography.titleMedium); GenderPicker(s) }
                Panel { UrduOnlySwitch(s) }
                Panel { TeacherSwitch(env) }
                Quiet("You can change all of this in Progress.")
            }
        }
    } } }
}

private val LEANS = listOf(Triple("ur", "More Urdu", "Its words, and Nastaliq first"), Triple("", "Both", "Whatever people really say"), Triple("hi", "More Hindi", "Its words, and Devanagari first"))

@Composable private fun Pick(on: Boolean, title: String, sub: String, onClick: () -> Unit) =
    Panel(Modifier.semantics { selected = on }, if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(tr(title), style = MaterialTheme.typography.titleMedium); Quiet(sub) }
            if (on) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
        }
    }

@Composable private fun GenderPicker(store: Store) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    FilterChip(!store.settings.feminine, { store.update { it.copy(feminine = false) } }, { Text(tr("karta hoon")) })
    FilterChip(store.settings.feminine, { store.update { it.copy(feminine = true) } }, { Text(tr("karti hoon")) })
}

/** Who is talking: "Man · 18-30". The marks keep an age from turning round in right-to-left text. */
@Composable fun who(c: Clip) = c.who.split(", ").map { if (it[0].isDigit()) "\u2066$it\u2069" else tr(it) }.joinToString(" · ")

/** Least recently finished first; never-finished ones come first, in book order. */
private fun next(store: Store, ids: List<String>): String =
    ids.firstOrNull { store.finished[it] == store.day() } ?: ids.minBy { store.finished[it] ?: -1L }

/** One thing to do today. [why] says what it's for. */
private class Task(val route: String, val kind: String, val name: String?, val sub: String, val why: String, val done: Boolean)

/** Today's practice, in order: what the unit needs, at the learner's level, with reading only for those who want it. */
@Composable private fun tasks(env: Env): Pair<DayPlan, List<Task>> {
    val s = env.store
    val c = env.content
    val today = s.day()
    val log = s.log()
    val set = s.settings
    val queue = Queue.build(c, s.memory, s.playedDialogues(), log.fresh, set.newPerDay, today, unit = set.unit, level = set.level, kept = s.kept, scenes = s.scenes)
    val plan = Course.plan(c, env.library, s)
    val out = mutableListOf<Task>()
    val new = queue.count { it.isNew }
    out += Task("review", "Recall", null, when {
        queue.isEmpty() -> "Done for today. Rest is part of the method."
        log.reviews == 0 && s.memory.isEmpty() -> tr("%d phrases to meet", new)
        else -> tr("%d to review, %d new", queue.size - new, new)
    }, "Phrases come back just before you'd forget them.", queue.isEmpty())
    val lesson = Reading.today(c.lessons, s.finished, today, Course.scripts(c, s))?.let { c.lessons.getValue(it) }?.let { l -> next(s, l.map { it.id }).let { id -> l.first { it.id == id } } }
    if (lesson != null) {
        val name = if (lesson.script == Script.NASTALIQ) "Urdu script" else "Hindi script"
        val again = Reading.due(c.lessons.getValue(lesson.script), s.memory, today).size
        val mixed = "${lesson.script.id}:-1"; val mixedNow = s.finished[mixed] == today
        val why = "Words you already know by ear, a few letters at a time. No reading needed to start."
        // Enough old words to reread come before anything new.
        out += if (mixedNow || again >= 10 && s.finished[lesson.id] != today) Task(mixed, "Learn to read", name, if (mixedNow) "Mixed practice" else tr("%d words are due again", again), why, mixedNow)
            else Task(lesson.id, "Learn to read", name, tr("Lesson %d", lesson.index + 1) + ": " + lesson.sample().let { if (lesson.script == Script.DEVANAGARI) "\u2066$it\u2069" else it }, why, s.finished[lesson.id] == today)
    }
    val clip = plan.clip
    out += Task("clip:${clip.id}", "Real voices", called(clip), clock(clip.seconds) + " · " + tr(clip.sub), tr("Why this one?") + " " + reason(env, plan.why), s.finished["clip:${clip.id}"] == today)
    val talk = c.dialogues.find { "talk:${it.id}" == plan.work }
    if (talk != null) out += Task("talk:${talk.id}", "Converse", talk.title, talk.sub, "Answer aloud before you look. That's what makes it stick.", s.finished["talk:${talk.id}"] == today)
    // Two minutes of talk alone is no place to begin.
    else if (set.level != 1) out += Task(plan.work, "Speak at length", null, env.gist(c.topics[plan.work.substringAfter(':').toInt()].line), "The same story three times, so that it comes more easily.", s.finished[plan.work] == today)
    val story = c.allStories.first { "story:${it.id}" == plan.story }
    val told = s.finished["story:${story.id}"] == today
    if (lesson == null || today % 2 == 0L || talk == null && set.level == 1 || told) out += Task("story:${story.id}", "Listen and read", story.title, story.sub, "Listen first, and then see how it's written.", told)
    return plan to out
}

/** A word of welcome in the script the learner has on. */
@Composable private fun Greeting(env: Env, ur: String, hi: String, size: Int, modifier: Modifier = Modifier) =
    if (env.settings.showUr) Urdu(ur, size, modifier, MaterialTheme.colorScheme.primary, TextAlign.Center)
    else Text(hi, modifier, fontFamily = Mukta, fontSize = (size * 0.8f).sp, lineHeight = (size * 1.2f).sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)

/** Leads through today's practice, one thing after another. Each returns here, and the next is ready. */
@Composable fun DayScreen(env: Env, open: (String) -> Unit) {
    val (_, all) = tasks(env)
    var passed by rememberSaveable { mutableStateOf("") }
    val left = all.filter { !it.done && it.route !in passed.split('\n') }
    val next = left.firstOrNull()
    val n = all.count { it.done }
    Page("Today", env, n / all.size.toFloat(), bottom = {
        if (next != null) {
            Primary(if (n == 0) "Begin" else "Continue") { open(next.route) }
            TextButton({ passed += "\n${next.route}" }, Modifier.fillMaxWidth()) { Text(tr("Not this one today")) }
        } else Primary("Finish", onClick = env.back)
    }) {
        if (next != null) {
            Quiet(tr("%d of %d done", n, all.size))
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(tr(next.kind), style = MaterialTheme.typography.headlineSmall)
                next.name?.let { Text(tr(it), style = MaterialTheme.typography.titleMedium) }
                Text(tr(next.sub), style = MaterialTheme.typography.bodyLarge)
                Quiet(next.why)
            }
            if (left.size > 1) { Text(tr("After that"), style = MaterialTheme.typography.titleMedium); left.drop(1).forEach { Quiet(tr(it.kind) + (it.name?.let { x -> ": " + tr(x) } ?: "")) } }
        } else {
            Greeting(env, "شاباش!", "शाबाश!", 44, Modifier.fillMaxWidth())
            Text(tr("That's today's practice."), style = MaterialTheme.typography.headlineSmall)
            Quiet("Come back tomorrow, or carry on with anything in the Library.")
        }
    }
}

@Composable fun Today(env: Env, modifier: Modifier, open: (String) -> Unit) {
    val s = env.store
    val c = env.content
    val (plan, list) = tasks(env)
    Teach(env, "today")

    Tab(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Aadaab!"), style = MaterialTheme.typography.headlineMedium)
                val n = s.streak()
                Quiet(when { n == 0 -> "Fifteen minutes today is plenty."; n == 1 -> "1 day in a row"; else -> tr("%d days in a row", n) })
            }
            Greeting(env, "آداب", "आदाब", 32)
        }
        Week(s)
        if (env.speaker.voice == Voice.NONE || env.speaker.silent) VoiceHelp(env)
        val left = list.filter { !it.done }
        if (left.isNotEmpty()) Primary(if (left.size == list.size) "Start today's practice" else tr("Carry on: %d left", left.size), Icons.Filled.PlayArrow) { open("day\n${left[0].route}") }
        else Text(tr("That's today's practice."), style = MaterialTheme.typography.titleLarge)
        list.forEach { t -> Step(tr(t.kind) + (t.name?.let { ": " + tr(it) } ?: ""), t.sub, t.done) { open(t.route) } }
        if (s.settings.level == 0) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Make it yours"), style = MaterialTheme.typography.titleMedium)
            Text(tr("Five quick questions about your level, your reading and your interests, and Today will suit you better."), style = MaterialTheme.typography.bodyMedium)
            Button({ open("about") }) { Text(tr("Answer them")) }
        }
        TellAgain(env, open)
        LifeCard(env, open)
        remember(env.library, s.finished.toMap()) { Rounds.today(Rounds.all(c, env.library, env.aim), s) }?.let { if (it.key in s.finished) null else it }?.let { RoundCard(env, it, open) }
        plan.unit?.let { UnitCard(env, it, open) }
        if (env.reminders && !s.settings.nudges.offered && s.settings.nudges.practice < 0 && s.days.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Shall I remind you?"), style = MaterialTheme.typography.titleMedium)
            Text(tr("A daily nudge, phrase cards and lines to answer, right in your notifications."), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ open("nudges") }) { Text(tr("Choose reminders")) }
                TextButton({ s.update { it.copy(nudges = it.nudges.copy(offered = true)) } }) { Text(tr("No, thank you")) }
            }
        }
        if (env.downloads.running) DownloadBar(env, open)
        else if (env.packs.loaded && missing(env).isNotEmpty() && !s.settings.askedMore) PlaceOffer(env) { s.update { it.copy(askedMore = true) } }
        else if (env.packs.loaded && env.packs.installed.isEmpty() && env.downloads.left.isNotEmpty() && !s.settings.askedMore) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Hear many more people"), style = MaterialTheme.typography.titleMedium)
            Text(tr("%d recordings of real people are ready to download, place by place. Today and the course will use them.", env.downloads.left.sumOf { it.clips }), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ open("places") }) { Text(tr("Choose places")) }
                TextButton({ s.update { it.copy(askedMore = true) } }) { Text(tr("Not now")) }
            }
        }
        if (left.isEmpty()) ShelfEntry(env, open)
        Entry("The whole course", null, tr("%d units, each on one theme", c.course.size), false) { open("course") }
        Quiet("Want more? Everything is in the Library.")
    }
}

@Composable private fun Step(title: String, sub: String, done: Boolean, onClick: () -> Unit) = Panel(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.titleMedium)
            Quiet(sub)
        }
        Spacer(Modifier.width(12.dp))
        Icon(if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, tr(if (done) "Done" else "To do"),
            tint = if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline)
    }
}

@Composable private fun Week(s: Store) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    for (d in s.day() - 6..s.day()) {
        val l = s.log(d)
        val on = l.active
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr(weekday(d)), style = MaterialTheme.typography.labelMedium,
                color = if (d == s.day()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.size(width = 36.dp, height = 8.dp).background(if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape))
        }
    }
}

@Composable private fun VoiceHelp(env: Env) {
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr(if (env.speaker.silent) "The voice isn't ready" else "No Urdu or Hindi voice yet"), style = MaterialTheme.typography.titleMedium)
        Text(tr(env.phone.voiceHelp), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ env.phone.installVoice() }) { Text(tr(env.phone.voiceButton)) }
            TextButton({ env.speaker.connect() }) { Text(tr("Check again")) }
        }
    }
}

/** The learner's own words, in the Library. */
const val MINE = 6
/** The parts of the Library, in the order shown. The learner's own words stand second, where they can be seen without scrolling the row. */
private val SECTIONS = listOf(0 to "Real voices", MINE to "My words", 1 to "Conversations", 2 to "Speaking", 3 to "Stories", 4 to "Phrases", 5 to "Out in the world")

@Composable fun Library(env: Env, modifier: Modifier, open: (String) -> Unit) {
    val s = env.store
    val section = env.section
    Teach(env, "library")
    Column(modifier) {
        LookUpBar { open("look") }
        PrimaryScrollableTabRow(SECTIONS.indexOfFirst { it.first == section }, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
            SECTIONS.forEach { (i, t) -> Tab(section == i, { env.section = i }, text = { Text(tr(t)) }) }
        }
        key(section) { Tab(Modifier) {
            when (section) {
                0 -> Voices(env, open)
                MINE -> MyWords(env, open)
                1 -> env.content.dialogues.forEach { d -> Entry(d.title, d.ur, d.sub, "talk:${d.id}" in s.finished) { open("talk:${d.id}") } }
                2 -> {
                    TellCard(env, open)
                    Entry("Three stories from your life", null, tr("Told now and every three months, to hear how far you've come"), false) { open("stories3") }
                    Entry("Ask someone about their life", null, tr("Questions for a call to a friend or a relative"), false) { open("asking") }
                    RealEntries(open)
                    MakeEntry(env, open)
                    Quiet("Tell the same story three times, each time with less time. Fluency comes from the repetition.")
                    env.content.topics.forEachIndexed { i, t -> Entry(env.gist(env.you(t.line)), null, if (env.settings.urduOnly) "" else t.line.ro, "topic:$i" in s.finished) { open("topic:$i") } }
                }
                3 -> {
                    env.content.stories.forEach { d -> Entry(d.title, d.ur, d.sub, "story:${d.id}" in s.finished) { open("story:${d.id}") } }
                    Text(tr("Longer stories, the easiest first"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                    Quiet("Written for children, and good reading for learners. They come from Pratham Books.")
                    env.content.tales.forEach { d -> Entry(d.title, d.ur, tr(d.sub) + " · " + tr("Sentences: %d", d.lines.size), "story:${d.id}" in s.finished) { open("story:${d.id}") } }
                }
                5 -> {
                    Quiet("Assignments for when you're ready. Listen to a real show elsewhere, then come back and answer questions about it.")
                    Entry("Clips from YouTube", null, s.scenes.size.let { if (it == 0) tr("Keep sentences from any video, and practise them") else tr("Clips kept: %d", it) }, false) { open("videos") }
                    env.content.shows.forEach { w -> Entry(w.title, null, tr(w.sub), "show:${w.id}" in s.finished) { open("show:${w.id}") } }
                }
                4 -> env.content.decks.forEach { d ->
                    val met = d.phrases.count { "${it.id}:L" in s.memory }
                    Entry(d.title, d.ur, tr(d.sub) + " · " + tr("Met %d of %d", met, d.phrases.size), met == d.phrases.size) { open("deck:${d.id}") }
                }
            }
        } }
    }
}

@Composable fun Entry(title: String, ur: String?, sub: String, done: Boolean, onClick: () -> Unit) = Panel(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.titleMedium)
            if (sub.isNotEmpty()) Quiet(sub)
        }
        if (ur != null) Urdu(ur, 19, Modifier.padding(start = 12.dp), MaterialTheme.colorScheme.primary)
        if (done) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
    }
}

const val PRIVACY = "https://github.com/hanthor/guftagu/blob/main/docs/privacy.md"
/** A web address can only be so long, so a report on GitHub holds this many recordings. */
const val ON_GITHUB = 120

/** A new issue on GitHub with the report filled in. Nothing is sent until the person submits it there. */
fun issue(s: Store) = "https://github.com/hanthor/guftagu/issues/new?title=" + encoded("How the recordings went") +
    "&body=" + encoded("```\n${s.report(ON_GITHUB)}\n```\n\nAnything to add? For example, which words are wrong:\n")

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ProgressTab(env: Env, modifier: Modifier, route: (String) -> Unit) {
    val s = env.store
    Teach(env, "progress")
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf(false) }
    val links = LocalUriHandler.current
    val save = env.phone.saver(s::export) { ok -> message = if (ok) "Backup saved." else "Couldn't write that file. Try another folder." }
    val open = env.phone.opener { json -> if (json != null) pending = json else message = "Couldn't open that file." }
    Tab(modifier) {
        Text(tr("Progress"), style = MaterialTheme.typography.headlineMedium)
        val month = (s.day() - 29..s.day()).map { s.log(it) }
        val reviews = month.sumOf { it.reviews }
        Panel {
            Fact("Days in a row", "${s.streak()}")
            Fact("Practised in the last 30 days", tr("%d days, %d min", month.count { it.active }, month.sumOf { it.seconds } / 60))
            Fact("Longest real recording finished", (env.content.clips + env.packs.clips).filter { "clip:${it.id}" in s.finished }.maxOfOrNull { it.seconds }?.let(::clock) ?: "None yet")
            if (s.kept.isNotEmpty()) Fact("Words kept", "${s.kept.size}")
            Fact("Remembered at review", if (reviews == 0) "No reviews yet" else "${month.sumOf { it.passed } * 100 / reviews}%")
        }
        Panel {
            val total = env.content.phrases.size
            fun strong(m: Mode) = s.memory.count { it.key.endsWith(":${m.tag}") && it.value.stability >= 21 }
            Bar("Phrases met", s.memory.keys.count { it.endsWith(":L") }, total)
            Bar("Understand for good", strong(Mode.LISTEN), total)
            Bar("Can say for good", strong(Mode.SPEAK), total)
            Quiet("“For good” means you're likely to still know it three weeks from now.")
        }
        s.stops().takeIf { it.isNotEmpty() }?.let { l ->
            Panel {
                Text(tr("What stops you in recordings"), style = MaterialTheme.typography.titleMedium)
                l.forEach { (v, n) -> Bar(STOPS.first { it.first == v }.second, n, l.sumOf { it.second }) }
                Quiet(when (l[0].first) {
                    Stop.WORD -> "Mostly new words. Keep one or two from each recording, and look for recordings on a theme you like, where the same words come back."
                    Stop.FAST -> "Mostly speed. Short recordings heard several times help more than new ones."
                    Stop.MEANING -> "Mostly the meaning. Several voices on one question helps, because each answer explains the others."
                })
            }
        }
        Text(tr("Settings"), style = MaterialTheme.typography.titleLarge)
        Entry("Level, reading, place and interests", null, tr("Change your answers from the start"), false) { route("about") }
        Panel {
            UrduOnlySwitch(s)
            TeacherSwitch(env)
            Text(tr("Show the words in"), style = MaterialTheme.typography.titleMedium); ScriptPicker(s)
            ReadsPicker(env)
            Text(tr("About myself I say"), style = MaterialTheme.typography.titleMedium); GenderPicker(s)
            Text(tr("New phrases and words a day"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 4, 8, 12, 20).forEach { n -> FilterChip(s.settings.newPerDay == n, { s.update { it.copy(newPerDay = n) } }, { Text("$n") }) } }
            Text(tr("Voice"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "Hindi first", "ur" to "Urdu first").forEach { (v, l) -> FilterChip((s.settings.voice == "ur") == (v == "ur"), { s.update { it.copy(voice = v) }; env.speaker.choose() }, { Text(tr(l)) }) }
            }
            Quiet(when (env.speaker.voice) { Voice.URDU -> "Using the phone's Urdu voice."; Voice.HINDI -> "Using the phone's Hindi voice."; Voice.LOADING -> "Looking for voices…"; Voice.NONE -> "No Urdu or Hindi voice installed." })
            Quiet("The Hindi voice usually pronounces better, even Urdu words.")
            if (env.speaker.voice == Voice.NONE) VoiceHelp(env)
        }
        if (env.reminders) Entry("Reminders", null, tr(if (s.settings.nudges.practice < 0 && Planner.mostADay(s.settings.nudges) == 0) "Off" else "On"), false) { route("nudges") }
        Panel {
            Text(tr("Backup"), style = MaterialTheme.typography.titleMedium)
            Quiet("Your progress is kept on this phone, and in the phone's own backup if that's on.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ save("guftagu-backup.json") }) { Text(tr("Save backup")) }
                OutlinedButton({ open() }) { Text(tr("Restore")) }
            }
        }
        message?.let { Quiet(it) }
        if (s.heard.isNotEmpty()) Panel {
            Text(tr("Help improve the recordings"), style = MaterialTheme.typography.titleMedium)
            Quiet("You can send the makers, or anyone else, how the recordings went for you. You'll see everything in it first.")
            OutlinedButton({ report = true }) { Text(tr("Share how it's going")) }
        }
        VotesPanel(env)
        Panel {
            Text(tr("Privacy"), style = MaterialTheme.typography.titleMedium)
            Quiet("No account, no ads of our own and no tracking. The full policy opens in your browser.")
            TextButton({ if (runCatching { links.openUri(PRIVACY) }.isFailure) message = "Nothing on this phone could open that link." }) { Text(tr("Privacy policy")) }
        }
        Panel {
            Text(tr("About the recordings"), style = MaterialTheme.typography.titleMedium)
            if (env.settings.urduOnly) Quiet("Credits and licences appear here in English when No English is off.")
            else Text(buildAnnotatedString {
                append("From ")
                withLink(LinkAnnotation.Url("https://huggingface.co/datasets/ai4bharat/IndicVoices")) { append("IndicVoices by AI4Bharat") }
                append(", used under ")
                withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by/4.0/")) { append("CC BY 4.0") }
                append(". Shortened, cleaned of noise and compressed. Transcripts lightly corrected; Devanagari, roman and English added for this app.\n\nThe longer stories are from ")
                withLink(LinkAnnotation.Url("https://storyweaver.org.in")) { append("Pratham Books' StoryWeaver") }
                append(", under the same licence. Each one names its writer and translators, and says what was changed.")
            }, style = MaterialTheme.typography.bodyMedium)
            if (!env.settings.urduOnly) FromWiktionary()
        }
    }
    if (report) AlertDialog({ report = false }, confirmButton = {
        TextButton({
            report = false
            if (runCatching { links.openUri(issue(s)) }.isFailure) message = "Nothing on this phone could open that link."
        }) { Text(tr("Send to the makers")) }
        TextButton({
            report = false
            env.phone.share(s.report())
        }) { Text(tr("Share")) }
    }, dismissButton = { TextButton({ report = false }) { Text(tr("Cancel")) } }, title = { Text(tr("This is all it says")) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) { Text(tr("Each recording's number, how it felt, your first answers, any fault, and how they sounded if you said. No name, voice or dates."))
            Text(tr("Send to the makers opens GitHub with this filled in. You need an account there, and anyone can see it with your GitHub name. It isn't sent until you submit it."), Modifier.padding(vertical = 12.dp))
            if (s.heard.size > ON_GITHUB) Text(tr("GitHub gets only the first 120 lines, faults first. Share sends them all."), Modifier.padding(bottom = 12.dp))
            Text(s.report(), style = MaterialTheme.typography.bodySmall) }
    })
    pending?.let { json ->
        AlertDialog({ pending = null }, confirmButton = {
            TextButton({
                message = runCatching { s.restore(json) }.fold({ env.phone.remind(); env.voiceNote.tidy(s.recordings()); "Backup restored." }, { "That file isn't a Guftagu backup. Nothing was changed." })
                pending = null
            }) { Text(tr("Replace")) }
        }, dismissButton = { TextButton({ pending = null }) { Text(tr("Keep current")) } }, title = { Text(tr("Replace progress?")) },
            text = { Text(tr("Everything on this phone will be replaced by the backup.")) })
    }
}

/** With large text the value goes to a line of its own, so that the label isn't squeezed until its words break. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Fact(label: String, value: String) = FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
    Text(tr(label), Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium); Text(tr(value), style = MaterialTheme.typography.titleMedium)
}

@Composable private fun Bar(label: String, n: Int, total: Int) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Fact(label, "$n / $total")
    LinearProgressIndicator({ n.toFloat() / total }, Modifier.fillMaxWidth().height(8.dp), color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
}
