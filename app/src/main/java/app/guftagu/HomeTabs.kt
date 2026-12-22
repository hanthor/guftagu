package app.guftagu

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable fun Tab(modifier: Modifier, body: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = body)

@Composable fun Welcome(env: Env) = Scaffold { pad ->
    Teach(env, "welcome")
    Tab(Modifier.padding(pad)) {
        Urdu("گفتگو", 44, Modifier.fillMaxWidth().padding(end = 12.dp), MaterialTheme.colorScheme.primary)
        if (!env.settings.urduOnly) Text(tr("Guftagu"), style = MaterialTheme.typography.headlineMedium)
        Text(tr("Conversation practice for someone who already speaks: Lucknow Urdu, with its courtesies, idioms and harder grammar."), style = MaterialTheme.typography.bodyLarge)
        Panel {
            Text(tr("Show Urdu in"), style = MaterialTheme.typography.titleMedium)
            ScriptPicker(env.store)
            Quiet("Leave them all on to read them side by side. You can drop one as your reading improves.")
        }
        Panel { ReadsPicker(env) }
        Panel { UrduOnlySwitch(env.store) }
        Panel { TeacherSwitch(env) }
        Panel {
            Text(tr("When I speak about myself, I say"), style = MaterialTheme.typography.titleMedium)
            GenderPicker(env.store)
        }
        Primary("Start") { env.store.update { it.copy(welcomed = true) } }
    }
}

@Composable private fun GenderPicker(store: Store) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    FilterChip(!store.settings.feminine, { store.update { it.copy(feminine = false) } }, { Text(tr("karta hoon")) })
    FilterChip(store.settings.feminine, { store.update { it.copy(feminine = true) } }, { Text(tr("karti hoon")) })
}

private val STEPS = listOf("under 15 seconds", "up to 35 seconds", "about a minute", "a minute and a half", "two minutes")
private const val LAST_STEP = 6

/** Who is talking: "Man · 18-30". The marks keep an age from turning round in right-to-left text. */
@Composable fun who(c: Clip) = c.who.split(", ").map { if (it[0].isDigit()) "\u2066$it\u2069" else tr(it) }.joinToString(" · ")

/** Least recently finished first; never-finished ones come first, in book order. */
private fun next(store: Store, ids: List<String>): String =
    ids.firstOrNull { store.finished[it] == store.day() } ?: ids.minBy { store.finished[it] ?: -1L }

@Composable fun Today(env: Env, modifier: Modifier, open: (String) -> Unit) {
    val s = env.store
    val c = env.content
    val today = s.day()
    val log = s.log()
    val queue = Queue.build(c, s.memory, s.playedDialogues(), log.fresh, s.settings.newPerDay, today, unit = s.settings.unit)
    val plan = Course.plan(c, env.library, s)
    val talk = c.dialogues.find { "talk:${it.id}" == plan.work }
    val story = c.stories.first { "story:${it.id}" == plan.story }
    val lesson = Reading.today(c.lessons, s.finished, today, s.settings.learning)?.let { c.lessons.getValue(it) }?.let { l -> next(s, l.map { it.id }).let { id -> l.first { it.id == id } } }
    val clip = plan.clip
    val odd = today % 2 == 1L
    Teach(env, "today", once = true)

    Tab(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Aadaab!"), style = MaterialTheme.typography.headlineMedium)
                val n = s.streak()
                Quiet(when { n == 0 -> "Fifteen minutes today is plenty."; n == 1 -> "1 day in a row"; else -> tr("%d days in a row", n) })
            }
            Urdu("آداب", 32, color = MaterialTheme.colorScheme.primary)
        }
        Week(s)
        if (env.speaker.voice == Voice.NONE || env.speaker.silent) VoiceHelp(env)
        plan.unit?.let { UnitCard(env, it, open) }
        val newCount = queue.count { it.isNew }
        Step("Recall", when {
            queue.isEmpty() -> "Done for today. Rest is part of the method."
            log.reviews == 0 && s.memory.isEmpty() -> tr("%d phrases to meet", newCount)
            else -> tr("%d to review, %d new", queue.size - newCount, newCount)
        }, queue.isEmpty()) { open("review") }
        Step(tr("Real voices") + ": " + tr(clip.title), clock(clip.seconds) + " · " + tr(clip.sub), s.finished["clip:${clip.id}"] == today) { open("clip:${clip.id}") }
        if (talk != null) Step(tr("Converse") + ": " + tr(talk.title), talk.sub, s.finished["talk:${talk.id}"] == today) { open("talk:${talk.id}") }
        else Step("Speak at length", env.gist(c.topics[plan.work.substringAfter(':').toInt()].line), s.finished[plan.work] == today) { open(plan.work) }
        val again = if (odd && lesson != null) Reading.due(c.lessons.getValue(lesson.script), s.memory, today).size else 0
        // Enough old words to reread come before anything new.
        if (odd && lesson != null && again >= 10 && s.finished[lesson.id] != today) Step(tr("Learn to read") + ": " + tr("Mixed practice"), tr("%d words are due again", again), false) { open("${lesson.script.id}:-1") }
        else if (odd && lesson != null) Step(tr("Learn to read") + ": " + tr(lesson.title), lesson.letters.joinToString("  ") { shown(it) }.ifEmpty { lesson.words.take(3).joinToString("  ") { it.written(lesson.script) } }.let { if (lesson.script == Script.DEVANAGARI) "\u2066$it\u2069" else it }, s.finished[lesson.id] == today) { open(lesson.id) }
        else Step(tr("Listen and read") + ": " + tr(story.title), story.sub, s.finished["story:${story.id}"] == today) { open("story:${story.id}") }
        if (!s.settings.nudges.offered && s.settings.nudges.practice < 0 && s.days.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Shall I remind you?"), style = MaterialTheme.typography.titleMedium)
            Text(tr("A daily nudge, phrase cards and lines to answer, right in your notifications."), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ open("nudges") }) { Text(tr("Choose reminders")) }
                TextButton({ s.update { it.copy(nudges = it.nudges.copy(offered = true)) } }) { Text(tr("No, thank you")) }
            }
        }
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
            Text(LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).let { tr(it) }, style = MaterialTheme.typography.labelMedium,
                color = if (d == s.day()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.size(width = 36.dp, height = 8.dp).background(if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape))
        }
    }
}

@Composable private fun VoiceHelp(env: Env) {
    val context = LocalContext.current
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr(if (env.speaker.silent) "The voice isn't ready" else "No Urdu or Hindi voice yet"), style = MaterialTheme.typography.titleMedium)
        Text(tr("Listening needs one. Install the Hindi (or Urdu) voice for Speech Services by Google, then come back. Until then, cards show text."), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
                    .onFailure { runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) } }
            }) { Text(tr("Install a voice")) }
            TextButton({ env.speaker.connect() }) { Text(tr("Check again")) }
        }
    }
}

@Composable fun Library(env: Env, modifier: Modifier, open: (String) -> Unit) {
    val s = env.store
    val section = env.section
    Teach(env, "library", once = true)
    Column(modifier) {
        PrimaryScrollableTabRow(section, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Real voices", "Conversations", "Speaking", "Stories", "Phrases", "Out in the world").forEachIndexed { i, t -> Tab(section == i, { env.section = i }, text = { Text(tr(t)) }) }
        }
        key(section) { Tab(Modifier) {
            when (section) {
                0 -> {
                    Quiet("People from Lucknow talking unscripted. Start short; each step is longer than the last.")
                    val more = env.library
                    Entry("More recordings", null, if (more.isEmpty()) tr("Add packs of recordings to the library") else tr("%d recordings, %d minutes", more.size, (more.sumOf { it.seconds.toDouble() } / 60).toInt()), false) { open("library") }
                    env.clipsBuiltIn.groupBy { it.step }.forEach { (n, list) ->
                        Text(tr("Step") + " $n: " + tr(if (n == LAST_STEP) "a whole phone call" else STEPS[n - 1]), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                        list.forEach { d -> Entry(d.title, null, "${clock(d.seconds)} · ${who(d)} · ${tr(d.sub)}", "clip:${d.id}" in s.finished) { open("clip:${d.id}") } }
                    }
                }
                1 -> env.content.dialogues.forEach { d -> Entry(d.title, d.ur, d.sub, "talk:${d.id}" in s.finished) { open("talk:${d.id}") } }
                2 -> {
                    Quiet("Tell the same story three times, each time with less time. Fluency comes from the repetition.")
                    env.content.topics.forEachIndexed { i, t -> Entry(env.gist(env.you(t.line)), null, if (env.settings.urduOnly) "" else t.line.ro, "topic:$i" in s.finished) { open("topic:$i") } }
                }
                3 -> env.content.stories.forEach { d -> Entry(d.title, d.ur, d.sub, "story:${d.id}" in s.finished) { open("story:${d.id}") } }
                5 -> {
                    Quiet("Assignments for when you're ready. Listen to a real show elsewhere, then come back and answer questions about it.")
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
fun issue(s: Store) = "https://github.com/hanthor/guftagu/issues/new?title=" + Uri.encode("How the recordings went") +
    "&body=" + Uri.encode("```\n${s.report(ON_GITHUB)}\n```\n\nAnything to add? For example, which words are wrong:\n")

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ProgressTab(env: Env, modifier: Modifier, route: (String) -> Unit) {
    val s = env.store
    val context = LocalContext.current
    Teach(env, "progress", once = true)
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf(false) }
    val links = LocalUriHandler.current
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) message = runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(s.export().encodeToByteArray()) } }
            .fold({ "Backup saved." }, { "Couldn't write that file. Try another folder." })
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
            .onSuccess { pending = it }.onFailure { message = "Couldn't open that file." }
    }
    Tab(modifier) {
        Text(tr("Progress"), style = MaterialTheme.typography.headlineMedium)
        val month = (s.day() - 29..s.day()).map { s.log(it) }
        val reviews = month.sumOf { it.reviews }
        Panel {
            Fact("Days in a row", "${s.streak()}")
            Fact("Practised in the last 30 days", tr("%d days, %d min", month.count { it.active }, month.sumOf { it.seconds } / 60))
            Fact("Longest real recording finished", (env.content.clips + env.packs.clips).filter { "clip:${it.id}" in s.finished }.maxOfOrNull { it.seconds }?.let(::clock) ?: "None yet")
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
        Text(tr("Settings"), style = MaterialTheme.typography.titleLarge)
        Panel {
            UrduOnlySwitch(s)
            TeacherSwitch(env)
            Text(tr("Show Urdu in"), style = MaterialTheme.typography.titleMedium); ScriptPicker(s)
            ReadsPicker(env)
            Text(tr("About myself I say"), style = MaterialTheme.typography.titleMedium); GenderPicker(s)
            Text(tr("New phrases a day"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 4, 8, 12, 20).forEach { n -> FilterChip(s.settings.newPerDay == n, { s.update { it.copy(newPerDay = n) } }, { Text("$n") }) } }
            Text(tr("Voice"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "Hindi first", "ur" to "Urdu first").forEach { (v, l) -> FilterChip((s.settings.voice == "ur") == (v == "ur"), { s.update { it.copy(voice = v) }; env.speaker.choose() }, { Text(tr(l)) }) }
            }
            Quiet(when (env.speaker.voice) { Voice.URDU -> "Using the phone's Urdu voice."; Voice.HINDI -> "Using the phone's Hindi voice."; Voice.LOADING -> "Looking for voices…"; Voice.NONE -> "No Urdu or Hindi voice installed." })
            Quiet("The Hindi voice usually pronounces better, even Urdu words.")
            if (env.speaker.voice == Voice.NONE) VoiceHelp(env)
        }
        Entry("Reminders", null, tr(if (s.settings.nudges.practice < 0 && Planner.mostADay(s.settings.nudges) == 0) "Off" else "On"), false) { route("nudges") }
        Panel {
            Text(tr("Backup"), style = MaterialTheme.typography.titleMedium)
            Quiet("Your progress is kept on this phone, and in the phone's own backup if that's on.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ save.launch("guftagu-backup.json") }) { Text(tr("Save backup")) }
                OutlinedButton({ open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text(tr("Restore")) }
            }
        }
        message?.let { Quiet(it) }
        if (s.heard.isNotEmpty()) Panel {
            Text(tr("Help improve the recordings"), style = MaterialTheme.typography.titleMedium)
            Quiet("You can send the makers, or anyone else, how the recordings went for you. You'll see everything in it first.")
            OutlinedButton({ report = true }) { Text(tr("Share how it's going")) }
        }
        Panel {
            Text(tr("Privacy"), style = MaterialTheme.typography.titleMedium)
            Quiet("No account, no ads and no tracking. The full policy opens in your browser.")
            TextButton({ if (runCatching { links.openUri(PRIVACY) }.isFailure) message = "Nothing on this phone could open that link." }) { Text(tr("Privacy policy")) }
        }
        Panel {
            Text(tr("About the recordings"), style = MaterialTheme.typography.titleMedium)
            if (env.settings.urduOnly) Quiet("Credits and licences appear here in English when Urdu only is off.")
            else Text(buildAnnotatedString {
                append("From ")
                withLink(LinkAnnotation.Url("https://huggingface.co/datasets/ai4bharat/IndicVoices")) { append("IndicVoices by AI4Bharat") }
                append(", used under ")
                withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by/4.0/")) { append("CC BY 4.0") }
                append(". Shortened, cleaned of noise and compressed. Transcripts lightly corrected; Devanagari, roman and English added for this app.")
            }, style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (report) AlertDialog({ report = false }, confirmButton = {
        TextButton({
            report = false
            if (runCatching { links.openUri(issue(s)) }.isFailure) message = "Nothing on this phone could open that link."
        }) { Text(tr("Send to the makers")) }
        TextButton({
            report = false
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s.report()), null))
        }) { Text(tr("Share")) }
    }, dismissButton = { TextButton({ report = false }) { Text(tr("Cancel")) } }, title = { Text(tr("This is all it says")) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) { Text(tr("Each recording's number, how it felt, your first answers and any fault. No name, voice or dates."))
            Text(tr("Send to the makers opens GitHub with this filled in. You need an account there, and anyone can see it with your GitHub name. It isn't sent until you submit it."), Modifier.padding(vertical = 12.dp))
            if (s.heard.size > ON_GITHUB) Text(tr("GitHub gets only the first 120 lines, faults first. Share sends them all."), Modifier.padding(bottom = 12.dp))
            Text(s.report(), style = MaterialTheme.typography.bodySmall) }
    })
    pending?.let { json ->
        AlertDialog({ pending = null }, confirmButton = {
            TextButton({
                message = runCatching { s.restore(json) }.fold({ Reminder(context).schedule(); "Backup restored." }, { "That file isn't a Guftagu backup. Nothing was changed." })
                pending = null
            }) { Text(tr("Replace")) }
        }, dismissButton = { TextButton({ pending = null }) { Text(tr("Keep current")) } }, title = { Text(tr("Replace progress?")) },
            text = { Text(tr("Everything on this phone will be replaced by the backup.")) })
    }
}

@Composable private fun Fact(label: String, value: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(tr(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); Text(tr(value), style = MaterialTheme.typography.titleMedium)
}

@Composable private fun Bar(label: String, n: Int, total: Int) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Fact(label, "$n / $total")
    LinearProgressIndicator({ n.toFloat() / total }, Modifier.fillMaxWidth().height(8.dp), color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
}
