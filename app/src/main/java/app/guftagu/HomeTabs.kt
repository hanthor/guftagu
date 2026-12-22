package app.guftagu

import android.Manifest
import android.content.Intent
import android.os.Build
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
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable private fun Tab(modifier: Modifier, body: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = body)

@Composable fun Welcome(env: Env) = Scaffold { pad ->
    Tab(Modifier.padding(pad)) {
        Urdu("گفتگو", 44, Modifier.fillMaxWidth().padding(end = 12.dp), MaterialTheme.colorScheme.primary)
        if (!env.settings.urduOnly) Text(tr("Guftagu"), style = MaterialTheme.typography.headlineMedium)
        Text(tr("Conversation practice for someone who already speaks: Lucknow Urdu, with its courtesies, idioms and harder grammar."), style = MaterialTheme.typography.bodyLarge)
        Panel {
            Text(tr("Show Urdu in"), style = MaterialTheme.typography.titleMedium)
            ScriptPicker(env.store)
            Quiet("Leave them all on to read them side by side. You can drop one as your reading improves.")
        }
        Panel { UrduOnlySwitch(env.store) }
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
    val queue = Queue.build(c, s.memory, s.playedDialogues(), log.fresh, s.settings.newPerDay, today)
    val talk = c.dialogues.find { "talk:${it.id}" == next(s, c.dialogues.map { d -> "talk:${d.id}" }) }!!
    val story = c.stories.find { "story:${it.id}" == next(s, c.stories.map { d -> "story:${d.id}" }) }!!
    val topic = next(s, c.topics.indices.map { "topic:$it" }).substringAfter(':').toInt()
    val lesson = next(s, c.script.map { "script:${it.index}" }).substringAfter(':').toInt()
    // Shortest recordings first, so the ladder climbs by itself.
    val clip = Ladder.next(c.clips, env.packs.clips, s.finished, today)
    val odd = today % 2 == 1L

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
        val newCount = queue.count { it.isNew }
        Step("Recall", when {
            queue.isEmpty() -> "Done for today. Rest is part of the method."
            log.reviews == 0 && s.memory.isEmpty() -> tr("%d phrases to meet", newCount)
            else -> tr("%d to review, %d new", queue.size - newCount, newCount)
        }, queue.isEmpty()) { open("review") }
        Step(tr("Real voices") + ": " + tr(clip.title), clock(clip.seconds) + " · " + tr(clip.sub), s.finished["clip:${clip.id}"] == today) { open("clip:${clip.id}") }
        if (odd) Step(tr("Converse") + ": " + tr(talk.title), talk.sub, s.finished["talk:${talk.id}"] == today) { open("talk:${talk.id}") }
        else Step("Speak at length", env.gist(c.topics[topic].line), s.finished["topic:$topic"] == today) { open("topic:$topic") }
        if (odd) Step(tr("Read the script") + ": " + tr(c.script[lesson].title), c.script[lesson].words.take(4).joinToString("  ") { it.hi }, s.finished["script:$lesson"] == today) { open("script:$lesson") }
        else Step(tr("Listen and read") + ": " + tr(story.title), story.sub, s.finished["story:${story.id}"] == today) { open("story:${story.id}") }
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
        val on = l.reviews > 0 || l.done.isNotEmpty()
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
        Text(tr(if (env.speaker.silent) "The Urdu voice isn't ready" else "No Urdu or Hindi voice yet"), style = MaterialTheme.typography.titleMedium)
        Text(tr("Listening needs one. Install the Urdu (or Hindi) voice for Speech Services by Google, then come back. Until then, cards show text."), style = MaterialTheme.typography.bodyMedium)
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
    Column(modifier) {
        PrimaryScrollableTabRow(section, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Real voices", "Conversations", "Speaking", "Stories", "Script", "Phrases").forEachIndexed { i, t -> Tab(section == i, { env.section = i }, text = { Text(tr(t)) }) }
        }
        key(section) { Tab(Modifier) {
            when (section) {
                0 -> {
                    Quiet("People from Lucknow talking unscripted. Start short; each step is longer than the last.")
                    val more = env.packs.clips
                    Entry("More recordings", null, if (more.isEmpty()) tr("Add packs of recordings to the library") else tr("%d recordings, %d minutes", more.size, (more.sumOf { it.seconds.toDouble() } / 60).toInt()), false) { open("library") }
                    env.content.clips.groupBy { it.step }.forEach { (n, list) ->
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
                4 -> {
                    Quiet("You already know these words by ear. Learn to recognise them in Nastaliq, a few letters at a time.")
                    if (s.scriptMisses.isNotEmpty()) Entry("Tricky words", null, tr("%d you have missed", s.scriptMisses.size), false) { open("script:-1") }
                    env.content.script.forEach { l -> Entry("${l.index + 1}. ${tr(l.title)}", l.letters.joinToString(" ") { it.glyph }.ifEmpty { "چوک" }, l.words.take(3).joinToString(", ") { it.hi }, "script:${l.index}" in s.finished) { open("script:${l.index}") } }
                }
                5 -> env.content.decks.forEach { d ->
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

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ProgressTab(env: Env, modifier: Modifier) {
    val s = env.store
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) message = runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(s.export().encodeToByteArray()) } }
            .fold({ "Backup saved." }, { "Couldn't write that file. Try another folder." })
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
            .onSuccess { pending = it }.onFailure { message = "Couldn't open that file." }
    }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) message = "Notifications are off for Guftagu, so reminders won't appear. Allow them in the phone's app settings."
    }
    Tab(modifier) {
        Text(tr("Progress"), style = MaterialTheme.typography.headlineMedium)
        val month = (s.day() - 29..s.day()).map { s.log(it) }
        val reviews = month.sumOf { it.reviews }
        Panel {
            Fact("Days in a row", "${s.streak()}")
            Fact("Practised in the last 30 days", tr("%d days, %d min", month.count { it.reviews > 0 || it.done.isNotEmpty() }, month.sumOf { it.seconds } / 60))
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
            Text(tr("Show Urdu in"), style = MaterialTheme.typography.titleMedium); ScriptPicker(s)
            Text(tr("About myself I say"), style = MaterialTheme.typography.titleMedium); GenderPicker(s)
            Text(tr("New phrases a day"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 4, 8, 12, 20).forEach { n -> FilterChip(s.settings.newPerDay == n, { s.update { it.copy(newPerDay = n) } }, { Text("$n") }) } }
            Text(tr("Voice"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "Urdu first", "hi" to "Hindi first").forEach { (v, l) -> FilterChip(s.settings.voice == v, { s.update { it.copy(voice = v) }; env.speaker.choose() }, { Text(tr(l)) }) }
            }
            Quiet(when (env.speaker.voice) { Voice.URDU -> "Using the phone's Urdu voice."; Voice.HINDI -> "Using the phone's Hindi voice."; Voice.LOADING -> "Looking for voices…"; Voice.NONE -> "No Urdu or Hindi voice installed." })
            if (env.speaker.voice == Voice.NONE) VoiceHelp(env)
            Text(tr("Daily reminder"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(-1 to "Off", 7 to "7 am", 12 to "Noon", 18 to "6 pm", 21 to "9 pm").forEach { (h, l) -> FilterChip(s.settings.reminderHour == h, {
                    s.update { it.copy(reminderHour = h) }
                    Reminder.schedule(context, h)
                    if (h >= 0 && Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                }, { Text(tr(l)) }) }
            }
        }
        Panel {
            Text(tr("Backup"), style = MaterialTheme.typography.titleMedium)
            Quiet("Your progress lives only on this phone.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ save.launch("guftagu-backup.json") }) { Text(tr("Save backup")) }
                OutlinedButton({ open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text(tr("Restore")) }
            }
        }
        message?.let { Quiet(it) }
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
    pending?.let { json ->
        AlertDialog({ pending = null }, confirmButton = {
            TextButton({
                message = runCatching { s.restore(json) }.fold({ Reminder.schedule(context, s.settings.reminderHour); "Backup restored." }, { "That file isn't a Guftagu backup. Nothing was changed." })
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
