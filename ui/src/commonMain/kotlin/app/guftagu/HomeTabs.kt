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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp

/** The widest the four tabs get. Their pictures stand side by side, so they may be wider than a page. */
internal val TAB = 960.dp
@Composable fun Tab(modifier: Modifier, body: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).readable(TAB).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = body)

/** A few questions, one to a page, that set the starting level and what Today offers. Nothing here is a test, and all of it can be changed later. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable fun Welcome(env: Env, first: Boolean = true, onNurturer: (() -> Unit)? = null, done: () -> Unit) {
    val s = env.store
    val set = s.settings
    var at by rememberSaveable { mutableIntStateOf(0) }
    val last = 4; val d = env.downloads
    // Whether to share anonymous recording answers is opt-out on the last step; skipping leaves it off.
    val share = first && env.post.open; var gives by rememberSaveable { mutableStateOf(true) }; var telling by remember { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(true) }; val offered = first && d.left.isNotEmpty()
    var placing by rememberSaveable { mutableStateOf(false) }
    if (placing) { PlacementScreen(env) { placing = false }; return }
    if (first) Teach(env, "welcome")
    BackHandler(at > 0) { at-- }
    fun answer(f: (Settings) -> Settings) = s.update(f)
    Scaffold(bottomBar = {
        Column(Modifier.navigationBarsPadding().padding(16.dp)) {
            Primary(if (at == last) "Start" else "Next", enabled = when {
                at == 2 && first -> set.phase > 0 || set.level > 0
                else -> true
            }) { if (at == last) { s.update { it.copy(answered = true) }; if (share && gives) env.post.yes(); if (offered) { if (all) d.later(gather(env)); s.update { it.copy(askedMore = true, keepUp = it.keepUp || all) } }; done() } else at++ }
            if (at == 0 && first) TextButton({ if (set.phase == 0 && set.level == 0) answer { it.withPhase(1) }; done() }, Modifier.fillMaxWidth()) { Text(tr("Skip the questions")) }
        }
    }) { pad -> key(at) { Tab(Modifier.padding(pad)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (at > 0 || !first) IconButton({ if (at > 0) at-- else done() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) }
            LinearProgressIndicator({ (at + 1f) / (last + 1) }, Modifier.weight(1f), drawStopIndicator = {})
        }
        when (at) {
            0 -> {
                if (first) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        if (set.showHi) Text("गुफ़्तगू", fontFamily = Mukta, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (set.showUr) Urdu("گفتگو", 36, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(tr("Everyday Hindi and Urdu as people really speak it, across India and Pakistan — with recordings of real people."), style = MaterialTheme.typography.bodyLarge)
                }
                Text(tr("Where on the Hindi–Urdu spectrum?"), style = MaterialTheme.typography.headlineSmall)
                Panel { SpectrumPicker(env) }
                Quiet("Everyday speech is mostly the same. The difference is in some of the words, and in the writing.")
                if (first && onNurturer != null) {
                    OutlinedButton(onNurturer, Modifier.fillMaxWidth()) {
                        Text(tr("I'm helping someone learn"))
                    }
                }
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
                Text(tr("Where are you starting from?"), style = MaterialTheme.typography.headlineSmall)
                Phase.entries.forEach { p ->
                    Pick(set.phase == p.number, tr("Level %d: %s", p.number, tr(p.title)), p.canDo) {
                        answer { it.withPhase(p.number, pinned = false) }
                    }
                }
                if (set.phase in 1..2) Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Listening-only start"), style = MaterialTheme.typography.titleMedium)
                            Quiet("Just listen and understand at first, with no speaking or flashcard drills on Today. Everything stays open in the Library.")
                        }
                        Switch(set.listenOnly, { on -> answer { it.copy(listenOnly = on) } }, Modifier.padding(start = 12.dp))
                    }
                }
                if (set.phase in 3..6) Panel {
                    val split = set.speakPhase in 1 until set.phase
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("I understand more than I can say"), style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(split, { on -> answer { it.copy(speakPhase = if (on) (it.phase - 1).coerceAtLeast(2) else 0) } }, Modifier.padding(start = 12.dp))
                    }
                }
                OutlinedButton({ placing = true }, Modifier.fillMaxWidth()) { Text(tr("Check by ear")) }
                Quiet("A first guess is enough. The app adjusts as you go.")
            }
            3 -> {
                PlacePicker(env, showOffer = !first)
                Text(tr("What do you like to talk about?"), style = MaterialTheme.typography.headlineSmall)
                Quiet("Choose up to three, or none.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Course.INTERESTS.keys.filter { it in set.interests || env.packs.labels.count(it) > 0 }.forEach { k -> val on = k in set.interests; val n = env.packs.labels.count(k)
                        FilterChip(on, { answer { it.copy(interests = if (on) it.interests - k else it.interests + k) } }, { Text(tr(k) + if (n > 0) " · $n" else "", Modifier.padding(vertical = 10.dp)) }, enabled = on || set.interests.size < 3) }
                }
                Course.INTERESTS.keys.filter { it in set.interests }.forEach { k -> val n = env.packs.labels.count(k); if (n < Course.THIN) Text(tr("%s: only %d recordings so far, so you'll soon have heard them.", tr(k), n), style = MaterialTheme.typography.bodyMedium) }
                Quiet("Other subjects still come up, so that you hear a bit of everything.")
            }
            else -> {
                Text(tr("Last things"), style = MaterialTheme.typography.headlineSmall)
                if (offered) {
                    Text(tr("Real people to listen to"), style = MaterialTheme.typography.titleMedium)
                    Pick(all, tr("Download everything") + " · " + size(d.left), tr("%d recordings of real people. The more there are, the better each day can suit you.", d.left.sumOf { it.clips })) { all = true }
                    Pick(!all, "Not now", "You start with a few that come with the app") { all = false }
                    if (all) Quiet(if (d.metered) "You're on mobile data, so they'll wait for Wi-Fi." else "You can start right away. They arrive while you practise.")
                }
                Panel { Text(tr("When I speak about myself, I say"), style = MaterialTheme.typography.titleMedium); GenderPicker(s) }
                Text(tr("Is there someone to practise with?"), style = MaterialTheme.typography.titleMedium)
                Pick(!set.alone, "Yes, or there may be", "A teacher, a friend or a relative who speaks it") { answer { it.copy(alone = false) } }
                Pick(set.alone, "Nobody yet", "Today leaves out what takes two people.") { answer { it.copy(alone = true) } }
                Panel { UrduOnlySwitch(env) }
                Panel { TeacherSwitch(env) }
                if (share) {
                    Text(tr("Share how recordings go for you?"), style = MaterialTheme.typography.titleMedium)
                    Quiet("What you find easy or hard, without your name, shows how hard each recording really is. Everyone gets better ones.")
                    Pick(gives, "Yes, share", "Anonymous answers only — no name, voice, or personal recordings") { gives = true }
                    Pick(!gives, "No, don't share", "Everything works the same, and you can still send feedback anytime") { gives = false }
                    TextButton({ telling = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("See what is sent")) }
                    if (telling) AskVotes(yes = { telling = false; gives = true }, no = { telling = false; gives = false }, onDismiss = { telling = false })
                }
                Quiet("You can change all of this in Profile.")
            }
        }
    } } }
}

private val LEANS = listOf(Triple("ur", "More Urdu", "Its words, and Nastaliq first"), Triple("", "Both", "Whatever people really say"), Triple("hi", "More Hindi", "Its words, and Devanagari first"))

/** The answers to how well someone speaks. Choosing one also sets how much is new each day, unless they chose that themselves. */
@Composable private fun Levels(s: Store) = LEVELS.forEachIndexed { i, (name, sub) ->
    Pick(s.settings.level == i + 1, name, sub) { s.update { it.withPhase(Phase.fromLegacyLevel(i + 1).number) } }
}

/** Without a course the other questions don't apply: only the level, and the place to hear most. */
@Composable fun LevelScreen(env: Env) = Page(if (env.downloads.towns.isEmpty()) "Level" else "Level and place", env) {
    Text(tr("How well do you speak now?"), style = MaterialTheme.typography.headlineSmall)
    Levels(env.store)
    PlacePicker(env)
}

@Composable internal fun Pick(on: Boolean, title: String, sub: String, onClick: () -> Unit) =
    Panel(Modifier.semantics { selected = on }, if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(tr(title), style = MaterialTheme.typography.titleMedium); if (sub.isNotEmpty()) Quiet(sub) }
            if (on) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
        }
    }

@Composable private fun GenderPicker(store: Store) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    FilterChip(!store.settings.feminine, { store.update { it.copy(feminine = false) } }, { Text(tr("karta hoon")) })
    FilterChip(store.settings.feminine, { store.update { it.copy(feminine = true) } }, { Text(tr("karti hoon")) })
}

/** Who is talking: "Man · 18-30". The marks keep an age from turning round in right-to-left text. */
@Composable fun who(c: Clip) = c.who.split(", ").map { if (it[0].isDigit()) "\u2066$it\u2069" else tr(it) }.joinToString(" · ")

/** What the app has worked out about the learner's words, once there is something to go by. */
@Composable private fun Words(env: Env) { val s = env.store; val common = env.content.common; val n = s.lexicon
    if (s.words.size < 30) return
    val words = remember(n) { env.aim.words }; val learning = remember(n) { Lexicon.learning(s, common, words).take(8) }; val size = remember(n) { Lexicon.size(s, common, words) }
    Panel {
        Text(tr("Your words"), style = MaterialTheme.typography.titleMedium)
        Bar("Words you likely know", size, common.size)
        Quiet(tr("Worked out from what you follow, look up and remember, over the %d words people say most.", common.size))
        if (learning.isNotEmpty()) {
            Text(tr("Learning now"), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { learning.forEach { w -> val l = Line(w, "", "", ""); val f = env.book()?.find(l)
                AssistChip({ env.ask(Asked(f?.head?.line ?: l, f?.head?.line ?: l, found = f)) }, { Text(written(env, w)) }) } }
            // Only a course's choice of recordings looks for them.
            if (env.course) Quiet("Recordings with these words come up more often, so you hear them from other people too.")
        }
    }
}

/** All that is still to download, in the order it's most use: from the place the learner chose, then the easy ones for someone at an early level, then packs matching their Hindi–Urdu spectrum, then Lucknow's. */
internal fun gather(env: Env): List<Offer> {
    val place = env.settings.place
    val early = env.settings.level in 0..2
    val spec = env.settings.effectiveSpectrum
    return env.downloads.left.sortedWith(
        compareBy(
            { place.isEmpty() || place !in it.from },
            { early && "easy" !in it.id },
            { when { spec <= 1 -> "-hindi" !in it.id; spec >= 3 -> "-hindi" in it.id; else -> false } },
            { it.title != "Lucknow" },
        )
    )
}

/** One thing to do today. [why] says what brought it here. */
private class Task(val item: Item, val kind: String, val name: String?, val sub: String, val why: String, val minutes: Int, val done: Boolean) { val route get() = item.key }

/** Today's list, which [Guide] puts together for this learner, in words. */
@Composable private fun tasks(env: Env): List<Task> {
    val s = env.store; val c = env.content; val library = env.library; val set = s.settings
    val agenda = remember(s.day(), set, library, s.offer) { Guide.today(c, library, s) }
    LaunchedEffect(agenda) { s.offer(agenda) }
    return agenda.items.mapNotNull { i ->
        val id = i.key.substringAfter(':'); val done = Guide.done(c, s, i)
        fun task(kind: String, name: String?, sub: String, why: String) = Task(i, kind, name, sub, why, Guide.minutes(c, library, s, i), done)
        val told = s.told[id.toIntOrNull()]
        when (i.kind) {
            Act.RECALL -> { val q = Guide.queue(c, s); val new = q.count { it.isNew }
                task("Recall", null, when { q.isEmpty() -> "Done for today. Rest is part of the method."; s.log().reviews == 0 && s.memory.isEmpty() -> tr("%d phrases to meet", new); else -> tr("%d to review, %d new", q.size - new, new) }, "Phrases come back just before you'd forget them.") }
            Act.READ -> { val script = Script.entries.first { it.id == i.key.substringBefore(':') }; val lesson = c.lessons.getValue(script).find { it.id == i.key }
                task("Learn to read", if (script == Script.NASTALIQ) "Urdu script" else "Hindi script", if (lesson == null) (if (done) "Mixed practice" else tr("%d words are due again", Reading.due(c.lessons.getValue(script), s.memory, s.day()).size))
                    else tr("Lesson %d", lesson.index + 1) + ": " + lesson.sample().let { if (script == Script.DEVANAGARI) "\u2066$it\u2069" else it }, "Words you already know by ear, a few letters at a time. No reading needed to start.") }
            Act.HEAR, Act.AGAIN -> env.clip(id)?.let { x -> task(if (i.kind == Act.HEAR) "Real voices" else "Hear it again", called(x), clock(x.seconds) + " · " + tr(x.sub), "") }
            Act.VOICES -> c.prompts.find { it.id == id }?.let { task("One question, several voices", null, env.gist(env.you(it.line)), "Hear how different people answer it, then answer it yourself") }
            Act.BOOK -> c.books.find { it.id == id }?.let { task("Picture book", it.title, it.sub, "Look and listen. The pictures tell you what the words mean.") }
            Act.STORY -> c.allStories.find { it.id == id }?.let { task("Listen and read", it.title, it.sub, if (Plots.on(set) && Plots.known(id, s)) "You know what happens. Now hear it." else "Listen first, and then see how it's written.") }
            Act.CONVERSE -> c.dialogues.find { it.id == id }?.let { task("Converse", it.title, it.sub, "Answer aloud before you look. That's what makes it stick.") }
            Act.SPEAK -> c.topics.getOrNull(id.toInt())?.let { task("Speak at length", null, env.gist(it.line), "The same story three times, so that it comes more easily.") }
            Act.RETELL -> told?.let { task("Say it again", null, env.gist(env.about(it)), "You talked about this last time. Tell it once more, and then hear both.") }
            Act.LIFE -> Life.STORIES.find { it.id == id }?.let { task("Three months on", null, env.gist(env.you(it.line)), "You've told this story before. Tell it again, then hear how you told it then.") }
            Act.ASK -> task("Ask someone about their life", null, "A friend, a neighbour, a relative", "You're there to listen: one question, and then only about what they mention.")
            Act.WATCH -> c.watch.find { it.video == id }?.let { task("Videos for beginners", it.title, "\u2066${it.length}\u2069 · " + tr(it.by), "Slow talk about what you can see, almost without English") }
            Act.TOGETHER -> task("Practise with someone", null, "A teacher, a friend or a relative beside you, and the app between you", "Put the phone between you. It takes about 10 minutes, and your guide needs no English.")
            Act.MAKE -> {
                val (routineId, part) = if (i.key.startsWith("chai:")) "chai" to id else id.substringBefore(':') to id.substringAfter(':')
                val m = c.make(routineId)
                val stepName = when (part) { "do" -> "Do as you hear"; "say" -> "Say what's happening"; else -> "Teach it" }
                task(m.label, stepName, "Everyday routine in short steps", "Learn the steps by doing, before speaking.")
            }
            Act.STRIP -> c.strips.find { it.id == id }?.let { task("Everyday situations", it.title, "Four pictures, listened to by ear before seeing the words", "Listen first, put the four pictures in order, then read along.") }
            Act.UNSEEN -> Unseen.find(id)?.let { if (i.key == it.first) task("Heard first, seen later", it.title, "A story for your ears. The pictures come afterwards.", "Listen without seeing anything. Then find the picture each part belongs to.")
                else task("Heard first, seen later", it.title, "Now the whole story, told in the past", "You know what happens. Listen to how it's said now that it's over.") }
            Act.PLOT -> id.substringBefore(':').let { x -> if (Plots.on(set)) c.allStories.find { it.id == x } else null }?.let { task("Know the plot first", it.title, Plots.find(it.id)?.let { p -> tr("Part %d of %d", id.substringAfter(':').toInt() + 1, p.parts.size) }.orEmpty(), "A few lines a day. When you hear the story, you'll already know what happens.") }
            Act.PHONEMES -> c.phonemes.find { it.id == id }?.let { task("Train your ear", it.title, it.cue, "Hear two sounds, sort them, and match them by ear.") }
            Act.POINT -> c.pointing.find { it.id == id }?.let { task("First words, one at a time", it.title, it.sub, "Two pictures to begin with. Another joins when you know them by ear.") }
            Act.DO -> c.routines.find { it.id == id }?.let { task("Hear it and do it", it.title, it.sub, "Hear a command and do it. The body remembers what the ear alone forgets.") }
            Act.PUT -> c.boards.find { it.id == id }?.let { task("Put it there", it.title, it.sub, "Hear where something goes, and put it there.") }
            Act.WAY -> c.maps.find { it.id == id }?.let { task("Find the way", it.title, it.sub, "Turn right, go past the bank: drive a car where the voice says.") }
            Act.WHEN -> When.find(id)?.let { task("Days, the clock and the weather", it.title, it.sub, "Hear a day, a time or the weather, and find it on a calendar or a clock.") }
            Act.YESNO -> task("Yes or no?", null, "Hear a sentence about a picture you know. Is it true?", "Some sentences are true and some aren't. Only one thing is ever wrong.")
            Act.QUESTIONS -> if (i.key == Questions.GAME) task("Now you ask", null, "Six journeys, and one of them is meant. Ask until you know which.", "No one question is enough. Listen to each answer, and see which pictures it leaves.")
                else task("Who, where, when, why?", null, "Somebody is going somewhere. Hear a question, and tap its answer.", "Two question words to begin with, then one more at a time.")
            Act.REFRESH -> task("The big review", null, "Everything you've met so far, by ear", "What you haven't heard for longest comes first. Stop whenever you like.")
            Act.SNAGS -> task("What you missed comes back", null, "The sounds and sentences you miss most, until you have them", "A few at a time, mixed together. Three good days, and each one is settled.")
            Act.SI -> c.structuredInput.find { it.id == id }?.let { task("Listen and point", it.title, it.sub, "Hear a short sentence and tap one of four scenes.") }
            Act.REAL -> when {
                i.key == "sayings" -> task("A proverb for the moment", null, "A hundred moments, and what people say in them", "Hear what people say in everyday moments.")
                i.key.startsWith("form:") -> c.real.forms.find { it.id == id }?.let { task("Ten real lines", env.gist(it.title), "One form in real speech",
                    if (Reaches.of(env.store, listOf(id)).isEmpty()) "Hear one form in lines people really said, then tell something with it" else "You've been reaching for this one. Hear how people say it, then tell something with it.") }
                i.key.startsWith("act:") -> c.real.acts.find { it.id == id }?.let { task("Sorry, please, would you mind", env.gist(it.title), "One thing to say, to different people", "Hear how people ask, agree, say no, apologise and promise, and how it changes with who they're talking to") }
                else -> c.real.talk.find { it.id == id }?.let { task("Keep the talk going", env.gist(it.title), "Short phrases from real phone calls", "Short phrases from real phone calls, for when you'd otherwise fall silent") }
            }
            Act.TRACK -> task("Words that shrink away", null, "Your kept words in real lines", "Hear them in real lines, and take out each one as it gets easy")
            Act.TELL -> Telling.PROMPTS.find { it.id == id }?.let { task("Tell me about it", null, env.gist(env.you(it.line)), "A minute or two is enough. Listen back and keep what helps.") }
            Act.SHOW -> c.shows.find { it.id == id }?.let { task("Out in the world", it.title, it.sub, "Assignments for when you're ready. Listen to a real show elsewhere, then come back and answer questions about it.") }
            Act.LISTEN -> task(Flow.NAME, null, "Recordings at your level, one after another, until you stop", "Ten minutes of people talking. Walk or cook while it plays.")
            Act.SHELF -> task("Your listening shelf", null, "What you've already worked through, one after another", "These are yours already, so just listen. Walk, cook or rest, and let the words come round again.")
        }?.let { t -> cause(env, i)?.let { Task(i, t.kind, t.name, t.sub, it, t.minutes, t.done) } ?: t }
    }
}

/** Why [i] is on today's list, or null where what its kind is for says enough. */
@Composable private fun cause(env: Env, i: Item): String? { val n = i.note.toIntOrNull() ?: 0
    return when (i.cause) {
        Cause.KIND -> null
        Cause.PICK -> env.clip(i.key.substringAfter(':'))?.let { c -> Why.entries.find { it.name == i.note.substringBefore(':') }?.let { tr("Why this one?") + " " + reason(env, Pick(c, it, i.note.substringAfter(':', ""))) } }
        Cause.DUE -> if (n == 1) tr("One phrase is about to slip away.") else tr("%d phrases are about to slip away.", n)
        Cause.GAP -> if (i.kind.skill == Skill.SPEAK) tr("You haven't spoken aloud for %d days.", n) else if (i.kind.skill == Skill.READ) tr("You haven't read anything for %d days.", n) else tr("You haven't listened for %d days.", n)
        Cause.THEME -> tr("It's on the same theme as what you took in today.")
        Cause.UNIT -> tr("It goes with the unit you're on.")
        Cause.FAST -> tr("Fast talk has often stopped you. The second time, more of it opens up.")
        Cause.ASKED -> tr("You asked to hear this again.")
        Cause.HARD -> tr("It was hard a few days ago. Hear how much more you catch now.")
        Cause.NEW -> tr("Something you haven't tried yet.")
        Cause.WHILE -> tr("It's been a while since you did one of these.")
        Cause.LIKED -> tr("You nearly always finish one of these.")
    }
}

/** A word of welcome in the script the learner has on. */
@Composable private fun Greeting(env: Env, ur: String, hi: String, size: Int, modifier: Modifier = Modifier) =
    if (!env.settings.showUr || (env.settings.hindiFirst && env.settings.showHi))
        Text(hi, modifier, fontFamily = Mukta, fontSize = (size * 0.8f).sp, lineHeight = (size * 1.2f).sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
    else Urdu(ur, size, modifier, MaterialTheme.colorScheme.primary, TextAlign.Center)

@Composable private fun length(minutes: Int) = tr("About %d min", maxOf(1, minutes))

/** Leads through today's practice, one thing after another. Each returns here, and the next is ready. */
@Composable fun DayScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val all = tasks(env)
    val left = all.filter { !it.done }
    val next = left.firstOrNull()
    val n = all.count { it.done }
    Page("Today", env, n / maxOf(1, all.size).toFloat(), bottom = {
        if (next != null) {
            Primary(if (n == 0) "Begin" else "Continue") { open(next.route) }
            TextButton({ s.offer(Guide.swap(env.content, env.library, s, next.item)) }, Modifier.fillMaxWidth()) { Text(tr("Something else instead")) }
            if (next.item.kind == Act.TOGETHER) NobodyButton(env, open)
        } else {
            Primary("Finish", onClick = env.back)
            OneMore(env)
        }
    }) {
        if (next != null) {
            Quiet(tr("%d of %d done", n, all.size))
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(tr(stage(next.item.kind.stage)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(tr(next.kind), style = MaterialTheme.typography.headlineSmall)
                next.name?.let { Text(tr(it), style = MaterialTheme.typography.titleMedium) }
                Text(tr(next.sub), style = MaterialTheme.typography.bodyLarge)
                Quiet(next.why)
                Quiet(length(next.minutes))
            }
            if (left.size > 1) { Text(tr("After that"), style = MaterialTheme.typography.titleMedium); left.drop(1).forEach { Quiet(tr(it.kind) + (it.name?.let { x -> ": " + tr(x) } ?: "")) } }
        } else {
            Greeting(env, "شاباش!", "शाबाश!", 44, Modifier.fillMaxWidth())
            Text(tr("That's today's practice."), style = MaterialTheme.typography.headlineSmall)
            Quiet("Come back tomorrow, or carry on in the Library or Practise.")
        }
    }
}

/** What each of the day's three steps is called. */
internal fun stage(s: Stage) = when (s) { Stage.REMEMBER -> "Remember"; Stage.TAKE_IN -> "Take in"; Stage.USE -> "Use it" }

/** Once the day is done, there's always one more to be had, until there's nothing left that suits. */
@Composable private fun OneMore(env: Env) {
    val s = env.store
    val more = remember(s.offer, s.finished.size) { Guide.more(env.content, env.library, s) }
    if (more.items.size > (s.offer?.items?.size ?: 0)) OutlinedButton({ s.offer(more) }, Modifier.fillMaxWidth()) { Text(tr("One more")) }
}

@Composable fun Today(env: Env, modifier: Modifier, open: (String) -> Unit) {
    if (!env.course) { RecordingsToday(env, modifier, open); return }
    val s = env.store
    val c = env.content
    val set = s.settings
    val list = tasks(env)
    val status = remember(s.day(), s.finished.size, s.heard.size, set) { PhaseEngine.status(c, env.library, s) }
    LaunchedEffect(s.day(), s.finished.size, s.heard.size, set) { PhaseEngine.status(c, env.library, s, record = true) }
    Teach(env, "today")

    Tab(modifier) {
        val hi = set.hindiFirst
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val greet = when {
                    env.settings.place == "Pakistan" -> "Assalaam-o-Alaikum!"
                    hi -> "Namaste!"
                    else -> "Aadaab!"
                }
                Text(tr(greet), style = MaterialTheme.typography.headlineMedium)
                val n = s.streak()
                Quiet(when { n == 0 -> "A little every day is enough."; n == 1 -> "1 day in a row"; else -> tr("%d days in a row", n) })
            }
            Greeting(env, if (hi) "نمستے" else "آداب", if (hi) "नमस्ते" else "आदाब", 32)
        }
        Week(s)
        if (env.speaker.voice == Voice.NONE || env.speaker.silent) VoiceHelp(env)
        val curPhase = status.current
        val spec = Spectrum.of(set.effectiveSpectrum)
        val phaseSub = tr(spec.label) + if (set.listenOnly) " · " + tr("Listening-only") else ""
        Entry("Where you are", null, tr("Level %d of 6", curPhase.number) + " · " + tr(curPhase.title) + " · " + phaseSub, false) { open("phase") }
        ComebackCard(env, open)
        // Somebody just back from a long break is asked what they can still follow, and not sent on to the next level.
        status.readyFor?.takeIf { !Comeback.due(s) }?.let { next ->
            Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(tr("You're ready for Level %d: %s", next.number, tr(next.title)), style = MaterialTheme.typography.titleMedium)
                Quiet(next.summary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The first two moves up are earned by ear; later ones are the learner's to take.
                    if (LevelCheck.possible(c, env.library, s, curPhase.number)) Button({ open("check:${curPhase.number}") }) { Text(tr("Take the short check")) }
                    else Button({ PhaseEngine.moveUp(s, next.number) }) { Text(tr("Move up")) }
                    TextButton({ PhaseEngine.snooze(s, next.number) }) { Text(tr("Stay here a bit longer")) }
                }
            }
        }
        if (Growing.waiting(s)) GrowingEntry(env, open)
        val left = list.filter { !it.done }
        if (left.isNotEmpty()) Primary(if (left.size == list.size) "Start today's practice" else tr("Carry on: %d left", left.size), Icons.Filled.PlayArrow) { open("day\n${left[0].route}") }
        else { Text(tr("That's today's practice."), style = MaterialTheme.typography.titleLarge); OneMore(env) }
        if (left.isNotEmpty()) Quiet(tr("Chosen for you today") + " · " + length(left.sumOf { it.minutes }))
        var last: Stage? = null
        list.forEach { t ->
            if (t.item.kind.stage != last) Text(tr(stage(t.item.kind.stage)), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            last = t.item.kind.stage
            Step(tr(t.kind) + (t.name?.let { ": " + tr(it) } ?: ""), t.sub, t.done, t.why) { open(t.route) }
        }
        if (!set.answered && set.level <= 1 && set.place.isEmpty() && set.interests.isEmpty() && s.days.size < 7) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Make it yours"), style = MaterialTheme.typography.titleMedium)
            Text(tr("Five quick questions about your level, your reading and your interests, and Today will suit you better."), style = MaterialTheme.typography.bodyMedium)
            Button({ open("about") }) { Text(tr("Answer them")) }
        }
        if (env.reminders && !s.settings.nudges.offered && s.settings.nudges.practice < 0 && s.days.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Shall I remind you?"), style = MaterialTheme.typography.titleMedium)
            val kinds = env.phone.reminds
            val offer = if (Nudge.PHRASE !in kinds) "A daily nudge, an evening word for your run of days and a summary of the week."
                else if (Nudge.MESSAGE in kinds) "A daily nudge, phrase cards and lines to answer, right in your notifications."
                else "A daily nudge, phrase cards, an evening word for your run of days and a summary of the week."
            Text(tr(offer), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ open("nudges") }) { Text(tr("Choose reminders")) }
                TextButton({ s.update { it.copy(nudges = it.nudges.copy(offered = true)) } }) { Text(tr("No, thank you")) }
            }
        }
        if (env.downloads.running) DownloadBar(env, open)
        else if (env.packs.loaded && missing(env).isNotEmpty() && !s.settings.askedMore) PlaceOffer(env) { s.update { it.copy(askedMore = true) } }
        else if (env.packs.loaded && (env.packs.installed.isEmpty() || (env.packs.clips.size < 250 && env.downloads.left.sumOf { it.clips } >= 500)) && env.downloads.left.isNotEmpty() && !s.settings.askedMore) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Hear many more people"), style = MaterialTheme.typography.titleMedium)
            Text(tr("%d recordings of real people. The more there are, the better each day can suit you.", env.downloads.left.sumOf { it.clips }), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ env.downloads.later(gather(env)); s.update { it.copy(askedMore = true, keepUp = true) } }) { Text(tr("Download everything") + " · " + size(env.downloads.left)) }
                TextButton({ s.update { it.copy(askedMore = true) } }) { Text(tr("Not now")) }
            }
            TextButton({ open("places") }) { Text(tr("Choose places")) }
        }
        else if (env.downloads.wanted.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            val metered = env.downloads.metered; Text(tr(if (metered) "Your recordings are waiting for Wi-Fi." else "Your recordings are waiting for a connection."), style = MaterialTheme.typography.titleMedium)
            TextButton({ env.downloads.go() }) { Text(tr(if (metered) "Use mobile data" else "Try again") + " · " + size(env.downloads.queued)) }
        }
        MeetingCard(env, open)
        PassOnCard(env, open)
        NoticingCard(env, open)
        RateCard(env)
        AskFriendCard(env, open)
        TenStepsCard(env, open)
        if (set.alone) AloneEntry(env, open)
        // Early on, somebody beside you helps more than anything the app can do alone.
        else if (set.effectivePhase in 1..2 && list.none { it.item.kind == Act.TOGETHER }) Entry("Practise with someone", null, tr("A teacher, a friend or a relative beside you, and the app between you"), s.finished[TOGETHER] == s.day()) { open(TOGETHER) }
        if (!set.alone && Sessions.begun(s).isNotEmpty() && Sessions.next(s) != null) SessionsEntry(env, open)
        if (env.gathers) RecordingsEntry(env, open)
        if (left.isEmpty()) ShelfEntry(env, open)
        Quiet("Want more? Take something in from the Library, or try it in Practise.")
    }
}

/** Today without a course: the cards waiting in Recall, and recordings to hear next. */
@Composable private fun RecordingsToday(env: Env, modifier: Modifier, open: (String) -> Unit) {
    val s = env.store
    Tab(modifier) {
        Text(tr("Today"), style = MaterialTheme.typography.headlineMedium)
        Week(s)
        if (env.downloads.running) DownloadBar(env, open)
        if (s.settings.level == 0) Entry("How well do you speak now?", null, "", false) { open("about") }
        val queue = Guide.queue(env.content, s); val new = queue.count { it.isNew }
        if (queue.isNotEmpty()) Entry("Recall", null, tr("%d to review, %d new", queue.size - new, new), false) { open("review") }
        val aim = remember(env.library, s.finished.toMap()) { env.aim }
        upNext(env, about(env, ""), aim).forEach { Voice(env, it, open, aim) }
        ShelfEntry(env, open)
    }
}

@Composable private fun Step(title: String, sub: String, done: Boolean, why: String, onClick: () -> Unit) = Panel(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.titleMedium)
            Quiet(sub)
            if (!done) Text(tr(why), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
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

@Composable private fun VoiceInUse(env: Env) = Quiet(when (env.speaker.voice) {
    Voice.URDU -> "Using the phone's Urdu voice."
    Voice.HINDI -> "Using the phone's Hindi voice."
    Voice.BENGALI -> "Using the phone's Bengali voice."
    Voice.LOADING -> "Looking for voices…"
    Voice.NONE -> if (Voice.bengali(env.content.language.voices)) "No Bengali voice installed." else "No Urdu or Hindi voice installed."
})

@Composable private fun VoiceHelp(env: Env) {
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        val bengali = Voice.bengali(env.content.language.voices)
        Text(tr(if (env.speaker.silent) "The voice isn't ready" else if (bengali) "No Bengali voice yet" else "No Urdu or Hindi voice yet"), style = MaterialTheme.typography.titleMedium)
        Text(tr(if (bengali) env.phone.bengaliVoiceHelp else env.phone.voiceHelp), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ env.phone.installVoice() }) { Text(tr(env.phone.voiceButton)) }
            TextButton({ env.speaker.connect() }) { Text(tr("Check again")) }
        }
    }
}

const val PRIVACY = "https://github.com/hanthor/guftagu/blob/main/docs/privacy.md"
/** A web address can only be so long, so a report on GitHub holds this many recordings. */
const val ON_GITHUB = 120

/** A new issue on GitHub with the report filled in. Nothing is sent until the person submits it there. */
fun issue(s: Store) = "https://github.com/hanthor/guftagu/issues/new?title=" + encoded("How the recordings went") +
    "&body=" + encoded("```\n${s.report(ON_GITHUB)}\n```\n\nAnything to add? For example, which words are wrong:\n")

@Composable fun ProfileTab(env: Env, modifier: Modifier, route: (String) -> Unit) = ProgressTab(env, modifier, route)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ProgressTab(env: Env, modifier: Modifier, route: (String) -> Unit) {
    val s = env.store
    Teach(env, "progress")
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var feedbackSent by remember { mutableStateOf(false) }
    val links = LocalUriHandler.current
    val save = env.phone.saver(s::export) { ok -> message = if (ok) "Backup saved." else "Couldn't write that file. Try another folder." }
    val linkCloud = env.phone.cloudLinker(s::export) { ok -> message = if (ok) "Cloud backup linked and synced." else "Couldn't link that file. Try Google Drive or another folder." }
    val open = env.phone.opener { json -> if (json != null) pending = json else message = "Couldn't open that file." }
    Box(modifier.fillMaxSize()) {
    Tab(Modifier.fillMaxSize()) {
        Text(tr("You"), style = MaterialTheme.typography.headlineMedium)
        val month = (s.day() - 29..s.day()).map { s.log(it) }
        val reviews = month.sumOf { it.reviews }
        Panel {
            Fact("Days in a row", "${s.streak()}")
            Fact("Practised in the last 30 days", tr("%d days, %d min", month.count { it.active }, month.sumOf { it.seconds } / 60))
            Fact("Longest real recording finished", (env.content.clips + env.packs.clips).filter { "clip:${it.id}" in s.finished }.maxOfOrNull { it.seconds }?.let(::clock) ?: "None yet")
            if (s.kept.isNotEmpty()) Fact("Words kept", "${s.kept.size}")
            Fact("Remembered at review", if (reviews == 0) "No reviews yet" else "${month.sumOf { it.passed } * 100 / reviews}%")
        }
        if (env.course) Panel {
            val total = env.content.phrases.size
            fun strong(m: Mode) = s.memory.count { it.key.endsWith(":${m.tag}") && it.value.stability >= 21 }
            Bar("Phrases met", s.memory.keys.count { it.endsWith(":L") }, total)
            Bar("Understand for good", strong(Mode.LISTEN), total)
            Bar("Can say for good", strong(Mode.SPEAK), total)
            Quiet("“For good” means you're likely to still know it three weeks from now.")
        }
        Words(env)
        s.stops().takeIf { it.isNotEmpty() }?.let { l ->
            Panel {
                Text(tr("What stops you in recordings"), style = MaterialTheme.typography.titleMedium)
                l.forEach { (v, n) -> Bar(STOPS.first { it.first == v }.second, n, l.sumOf { it.second }) }
                Quiet(when (l[0].first) {
                    // Without a course there are no themes to choose, and no questions with several voices.
                    Stop.WORD -> if (env.course) "Mostly new words. Keep one or two from each recording, and look for recordings on a theme you like, where the same words come back." else "Mostly new words. Keep one or two from each recording."
                    Stop.FAST -> "Mostly speed. Short recordings heard several times help more than new ones."
                    Stop.MEANING -> if (env.course) "Mostly the meaning. Several voices on one question helps, because each answer explains the others." else "Mostly the meaning. Hearing a line again with what came just before often settles it."
                    Stop.FRAME -> "Mostly how sentences were put together. Look at the short note on the form when a spot stops you."
                })
            }
        }
        Fold("Settings") {
            if (env.course) {
                Text(tr("Learning path"), style = MaterialTheme.typography.titleMedium)
                Entry("Where you are", null, tr("Level %d: %s", s.settings.effectivePhase, tr(Phase.of(s.settings.effectivePhase).title)), false) { route("phase") }
                Panel {
                    Text(tr("Where on the Hindi–Urdu spectrum?"), style = MaterialTheme.typography.titleMedium)
                    SpectrumPicker(env)
                    Text(tr("Focus variety"), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Variety.entries.forEach { v ->
                            FilterChip(
                                selected = s.settings.place.equals(v.place, ignoreCase = true),
                                onClick = { choosePlace(env, v.place) },
                                label = { Text(tr(v.label)) },
                            )
                        }
                    }
                    PakistanNote(env)
                    val visibleInterests = Course.INTERESTS.keys.filter { it in s.settings.interests || env.packs.labels.count(it) > 0 }
                    if (visibleInterests.isNotEmpty()) {
                        Text(tr("What do you like to talk about?"), style = MaterialTheme.typography.titleMedium)
                        Quiet("Choose up to three, or none.")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibleInterests.forEach { k ->
                                val on = k in s.settings.interests
                                val n = env.packs.labels.count(k)
                                FilterChip(
                                    selected = on,
                                    onClick = { s.update { it.copy(interests = if (on) it.interests - k else it.interests + k) } },
                                    label = { Text(tr(k) + if (n > 0) " · $n" else "") },
                                    enabled = on || s.settings.interests.size < 3,
                                )
                            }
                        }
                        Course.INTERESTS.keys.filter { it in s.settings.interests }.forEach { k ->
                            val n = env.packs.labels.count(k)
                            if (n < Course.THIN) Quiet(tr("%s: only %d recordings so far, so you'll soon have heard them.", tr(k), n))
                        }
                    }
                }
                SprintsEntry(env, route)
                Entry("Check by ear", null, tr("Here's a good starting place for you."), false) { route("placement") }
                Entry("Level, reading, place and interests", null, tr("Change your answers from the start"), false) { route("about") }
            } else {
                Entry(if (env.downloads.towns.isEmpty()) "Level" else "Level and place", null, LEVELS.getOrNull(s.settings.level - 1)?.let { tr(it.first) } ?: "", false) { route("about") }
            }
            Text(tr("Practice & voice"), style = MaterialTheme.typography.titleMedium)
            Panel {
                Text(tr(if (env.course) "New phrases and words a day" else "New words a day"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 4, 8, 12, 20).forEach { n -> FilterChip(s.settings.newPerDay == n, { s.update { it.copy(newPerDay = n) } }, { Text("$n") }) } }
                if (env.course) {
                    Text(tr("About myself I say"), style = MaterialTheme.typography.titleMedium)
                    Quiet("Hindi and Urdu verbs change with who is speaking.")
                    GenderPicker(s)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Listening-only start"), style = MaterialTheme.typography.titleMedium)
                            Quiet("Just listen and understand at first, with no speaking or flashcard drills on Today. Everything stays open in the Library.")
                        }
                        Switch(s.settings.listenOnly, { on -> s.update { it.copy(listenOnly = on) } }, Modifier.padding(start = 12.dp))
                    }
                    TeacherSwitch(env)
                    // The choice is between the Hindi voice and the Urdu one.
                    Text(tr("Voice"), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("auto" to "Hindi first", "ur" to "Urdu first").forEach { (v, l) -> FilterChip((s.settings.voice == "ur") == (v == "ur"), { s.update { it.copy(voice = v) }; env.speaker.choose() }, { Text(tr(l)) }) }
                    }
                    VoiceInUse(env)
                    Quiet("The Hindi voice usually pronounces better, even Urdu words.")
                    if (env.speaker.voice == Voice.NONE) VoiceHelp(env)
                } else if (Voice.bengali(env.content.language.voices)) {
                    Text(tr("Voice"), style = MaterialTheme.typography.titleMedium)
                    // Today has no help without a course, so a voice that didn't play gets it here, and isn't said to be in use.
                    if (!env.speaker.silent) VoiceInUse(env)
                    if (env.speaker.voice == Voice.NONE || env.speaker.silent) VoiceHelp(env)
                }
            }
            if (env.reminders) Entry("Reminders", null, tr(if (s.settings.nudges.only(env.phone.reminds).any) "On" else "Off"), false) { route("nudges") }
            Text(tr("Reading & display"), style = MaterialTheme.typography.titleMedium)
            Panel {
                Text(tr("Show the words in"), style = MaterialTheme.typography.titleMedium)
                ScriptPicker(s)
                if (env.course) {
                    ReadsPicker(env)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Show scene pictures"), style = MaterialTheme.typography.titleMedium)
                            Quiet("Illustrations for stories, conversations and recordings.")
                        }
                        Switch(s.settings.scenePics, { on -> s.update { it.copy(scenePics = on) } }, Modifier.padding(start = 12.dp).testTag("scene_pics"))
                    }
                }
                // The app's own words are in Urdu and Hindi. One left on, as by a backup, can still be turned off.
                if (env.course || s.settings.urduOnly) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    UrduOnlySwitch(env)
                }
            }
            Text(tr("Content & backup"), style = MaterialTheme.typography.titleMedium)
            if (env.course && (env.downloads.towns.isNotEmpty() || env.packs.installed.isNotEmpty())) {
                Entry("Get more recordings", null, tr("%d installed", env.packs.clips.size + env.content.clips.size), false) { route("places") }
            }
            Panel {
                Text(tr("Backup"), style = MaterialTheme.typography.titleMedium)
                Quiet(env.phone.cloudBackupHint)
                if (env.phone.canLinkCloudBackup) {
                    val linked = env.phone.linkedBackupName
                    if (linked == null) {
                        OutlinedButton({ linkCloud("guftagu-backup.json") }) { Text(tr(env.phone.cloudLinkLabel)) }
                    } else {
                        Fact("Linked cloud backup", linked)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({
                                message = if (env.phone.syncCloudBackup(s.export())) "Cloud backup synced." else "Couldn't sync that file. Try linking it again."
                            }) { Text(tr("Sync now")) }
                            OutlinedButton({
                                val json = env.phone.readCloudBackup()
                                if (json != null) pending = json else message = "Couldn't open that file."
                            }) { Text(tr("Restore from cloud")) }
                            TextButton({ env.phone.unlinkCloudBackup(); message = "Cloud backup unlinked." }) { Text(tr("Unlink")) }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ save("guftagu-backup.json") }) { Text(tr("Save backup")) }
                    OutlinedButton({ open() }) { Text(tr("Restore")) }
                    if (s.kept.isNotEmpty()) OutlinedButton({ env.phone.share(s.exportWordsCsv()) }) { Text(tr("Export words")) }
                }
            }
            message?.let { Quiet(it) }
            Text(tr("Feedback & about"), style = MaterialTheme.typography.titleMedium)
            if (s.heard.keys.any { !isPrivateClipId(it) }) Panel {
                Text(tr("Help improve the recordings"), style = MaterialTheme.typography.titleMedium)
                Quiet("You can send the makers, or anyone else, how the recordings went for you. You'll see everything in it first.")
                OutlinedButton({ report = true }) { Text(tr("Share how it's going")) }
            }
            if (env.post.open) {
                Panel {
                    Text(tr("Send feedback"), style = MaterialTheme.typography.titleMedium)
                    Quiet("Spot a typo, bad audio, or an idea? Tell us in a tap, with no account.")
                    OutlinedButton({ showFeedback = true; feedbackSent = false }) { Text(tr("Send feedback")) }
                    if (env.post.votes.notesLeft > 0) Quiet("Saved — will send when online.")
                    else if (feedbackSent) Quiet("Thanks — your feedback was sent.")
                }
            }
            if (env.course) RateEntry(env, route)
            VotesPanel(env)
            Panel {
                Text(tr("Privacy"), style = MaterialTheme.typography.titleMedium)
                Quiet("No account, no ads of our own and no tracking. The full policy opens in your browser.")
                TextButton({ if (runCatching { links.openUri(PRIVACY) }.isFailure) message = "Nothing on this phone could open that link." }) { Text(tr("Privacy policy")) }
            }
            if (env.course) Panel {
                Text(tr("About the recordings"), style = MaterialTheme.typography.titleMedium)
                if (env.settings.urduOnly) Quiet("Credits and licences appear here in English when No English is off.")
                else Text(buildAnnotatedString {
                    append("From ")
                    withLink(LinkAnnotation.Url("https://huggingface.co/datasets/ai4bharat/IndicVoices")) { append("IndicVoices by AI4Bharat") }
                    append(", used under ")
                    withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by/4.0/")) { append("CC BY 4.0") }
                    append(". Shortened, cleaned of noise and compressed. Transcripts lightly corrected; Devanagari, roman and English added for this app.\n\nThe longer stories are from ")
                    withLink(LinkAnnotation.Url("https://storyweaver.org.in")) { append("Pratham Books' StoryWeaver") }
                    append(", under the same licence. Each one names its writer and translators, and says what was changed.\n\nThe picture books are from ")
                    withLink(LinkAnnotation.Url("https://globalstorybooks.net")) { append("Global Storybooks") }
                    append(" and the African Storybook, each under the Creative Commons licence it names. Urdu by Samrina Sana, read aloud by Sadia Shad.")
                }, style = MaterialTheme.typography.bodyMedium)
                if (!env.settings.urduOnly) FromWiktionary()
            }
            else listOfNotNull(env.content.language.recordings, env.content.language.words).takeIf { it.isNotEmpty() }?.let { from -> Panel {
                Text(tr("About the recordings"), style = MaterialTheme.typography.titleMedium)
                if (env.settings.urduOnly) Quiet("Credits and licences appear here in English when No English is off.")
                else from.forEach { c ->
                    Text(c.text, style = MaterialTheme.typography.bodyMedium)
                    Row {
                        TextButton({ runCatching { links.openUri(c.url) } }) { Text("Source") }
                        TextButton({ runCatching { links.openUri(c.licenceUrl) } }) { Text("Licence") }
                    }
                }
            } }
        }
    }
    if (showFeedback && env.post.open) {
        FeedbackOverlay(env, FeedbackTarget("app", "progress"), onDismiss = { showFeedback = false }, onSent = { feedbackSent = true })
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
                message = runCatching { s.merge(json) }.fold({ env.phone.remind(); "Backup merged." }, { "That file isn't a Guftagu backup. Nothing was changed." })
                pending = null
            }) { Text(tr("Merge")) }
            TextButton({
                message = runCatching { s.restore(json) }.fold({ env.phone.remind(); env.voiceNote.tidy(s.recordings() + env.sights.sounds()); "Backup restored." }, { "That file isn't a Guftagu backup. Nothing was changed." })
                pending = null
            }) { Text(tr("Replace")) }
        }, dismissButton = { TextButton({ pending = null }) { Text(tr("Keep current")) } }, title = { Text(tr("Replace progress?")) },
            text = { Text(tr("Merge combines both devices and keeps your current settings. Replace overwrites everything on this phone.")) })
    }
}

/** Shut until asked for, so that You opens on how the learner is getting on. */
@Composable internal fun Fold(title: String, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    OutlinedCard({ open = !open }, Modifier.fillMaxWidth().testTag(if (open) "fold_open" else "fold_shut")) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Text(if (open) "−" else "+", style = MaterialTheme.typography.titleLarge)
        }
    }
    if (open) Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

/** With large text the value goes to a line of its own, so that the label isn't squeezed until its words break. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Fact(label: String, value: String) = FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
    Text(tr(label), Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium); Text(tr(value), style = MaterialTheme.typography.titleMedium)
}

@Composable private fun Bar(label: String, n: Int, total: Int) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Fact(label, "$n / $total")
    LinearProgressIndicator({ n.toFloat() / total }, Modifier.fillMaxWidth().height(8.dp), color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
}
