package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val KEEP = "Keep the talk going"
private const val ACTS = "Sorry, please, would you mind"
private const val TEN = "Ten real lines"
private const val SAYING = "A proverb for the moment"

/** The three of them, for the Library. */
@Composable fun RealEntries(env: Env, open: (String) -> Unit) {
    Entry(KEEP, null, tr("Short phrases from real phone calls, for when you'd otherwise fall silent"), false, Pic(env, "calls")) { open("keep") }
    Entry(TEN, null, tr("Hear one form in lines people really said, then tell something with it"), false, Pic(env, "voices")) { open("forms") }
}

/** Later than the other phrases: here it matters who is listening. */
@Composable fun ActsEntry(env: Env, open: (String) -> Unit) {
    Entry(ACTS, null, tr("Hear how people ask, agree, say no, apologise and promise, and how it changes with who they're talking to"), false, Pic(env, "friends")) { open("acts") }
}

/** Kept apart, since it comes a level after the other two from real calls. */
@Composable fun SayingsEntry(env: Env, open: (String) -> Unit) {
    Entry(SAYING, null, tr("A hundred moments, and what people say in them"), false, Pic(env, "poetry")) { open("sayings") }
}

@Composable private fun Env.heard() = library.let { l -> remember(l) { l.associateBy { it.id } } }

/** The recordings that would complete [sets], if too few of their lines are on the phone. */
@Composable private fun Missing(env: Env, sets: List<RealSet>, least: Int, open: (String) -> Unit) {
    val here = env.heard(); val d = env.downloads
    if (sets.all { Real.here(it, here).size >= least }) return
    val left = d.left.filter { o -> env.packs.installed.none { it.id == o.id } }
    fun of(s: List<RealSet>) = Real.fetch(s, here.keys, least, left.associate { it.id to it.bytes }).mapNotNull { id -> left.find { it.id == id } }
    val get = remember(left, here, sets) { of(sets) }
    // All of it may be a long download, so there's a smaller one that brings the next set.
    val some = remember(left, here, sets) { sets.filter { Real.here(it, here).size < least }.map { of(listOf(it)) }.filter { it.isNotEmpty() }.minByOrNull { l -> l.sumOf { it.bytes } }?.takeIf { l -> l.sumOf { it.bytes } < get.sumOf { it.bytes } * 2 / 3 } }
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        if (d.running && get.any { it.id in d.wanted }) {
            Text(tr("Downloading recordings"), style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator({ d.progress }, Modifier.fillMaxWidth(), drawStopIndicator = {})
            Text(tr("You can carry on meanwhile."), style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(tr("These lines come from recordings that aren't all on your phone yet."), style = MaterialTheme.typography.bodyLarge)
            if (get.isNotEmpty()) {
                Quiet(get.map { it.title }.distinct().map { tr(it) }.joinToString(" · "))
                if (d.metered) Quiet("You're on mobile data.")
                FilledTonalButton({ d.get(get) }) { Text(tr("Download") + " · " + size(get)) }
                some?.let { TextButton({ d.get(it) }) { Text(tr("Just the next one") + " · " + size(it)) } }
            } else FilledTonalButton({ open("places") }) { Text(tr("Get more recordings")) }
        }
        d.problem?.let { Text(tr(it), style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable private fun Sets(env: Env, title: String, intro: String, sets: List<RealSet>, least: Int, route: String, open: (String) -> Unit, more: @Composable () -> Unit = {}) = Page(title, env) {
    val here = env.heard()
    Text(tr(intro), style = MaterialTheme.typography.bodyLarge)
    if (!env.packs.loaded) { Quiet("One moment…"); return@Page }
    Missing(env, sets, least, open)
    sets.forEach { s -> val n = Real.here(s, here).size
        if (n >= least) Entry(env.gist(s.title), null, tr("%d lines", n), "$route:${s.id}" in env.store.finished) { open("$route:${s.id}") }
    }
    more()
}
@Composable fun KeepScreen(env: Env, open: (String) -> Unit) = Sets(env, KEEP, "What people really say on the phone to answer a greeting, get someone to go on, or put them off kindly. Hear them, then use your own.", env.content.real.talk, Real.TALK, "keep", open) {
    val seen = env.content.listening
    if (seen.isNotEmpty()) {
        Text(tr("Watch how they listen"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        seen.forEach { m -> Entry(tr(m.title), null, tr("Two people talk. Watch how the listener nods, looks and says small words."), "listen:${m.id}" in env.store.finished) { open("listen:${m.id}") } }
    }
}
@Composable fun ActsScreen(env: Env, open: (String) -> Unit) = Sets(env, ACTS, "The same thing is said one way to a boss and another way to a friend. Hear real people do it, and notice who they're talking to. Then say it yourself to two different people.", env.content.real.acts, Real.ACT, "act", open)
/** The forms this learner has tried for and missed come first, with what they wanted to say. The rest stay open to them below. */
@Composable fun FormsScreen(env: Env, open: (String) -> Unit) = Page(TEN, env) {
    val here = env.heard(); val sets = env.content.real.forms
    val reached = Reaches.of(env.store, sets.map { it.id }).mapNotNull { r -> sets.find { it.id == r.form }?.let { it to r } }
    Text(tr("Up to ten people use the same form, each in their own way. Hear them all, notice what they share, then tell something that needs it."), style = MaterialTheme.typography.bodyLarge)
    if (!env.packs.loaded) { Quiet("One moment…"); return@Page }
    fun ready(s: RealSet) = Real.here(s, here).size >= Real.FORM
    @Composable fun entry(s: RealSet, sub: String) = Entry(env.gist(s.title), null, sub, "form:${s.id}" in env.store.finished) { open("form:${s.id}") }
    if (reached.isEmpty()) {
        Quiet("The forms you try for and miss will come first here. To find them, talk for a minute, listen back, and write one thing you'd say better.")
        TextButton({ open("tell") }) { Text(tr("Tell me about your day")) }
    } else Text(tr("You've been reaching for these"), style = MaterialTheme.typography.titleLarge)
    // What they reach for is worth fetching before anything else.
    Missing(env, reached.map { it.first }.filterNot(::ready).ifEmpty { sets }, Real.FORM, open)
    reached.filter { ready(it.first) }.forEach { (s, r) ->
        entry(s, if (r.said.isEmpty()) tr("This stopped you while you were listening.") else if (env.settings.urduOnly) tr("%d lines", Real.here(s, here).size) else tr("You wanted to say:") + " " + r.said)
    }
    val others = sets.filter { s -> ready(s) && reached.none { it.first == s } }
    if (reached.isNotEmpty() && others.isNotEmpty()) Text(tr("The other forms"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    others.forEach { s -> entry(s, tr("%d lines", Real.here(s, here).size)) }
}

@Composable private fun Gone(env: Env, title: String) = Page(title, env) { Quiet(if (env.packs.loaded) "These recordings aren't on the phone any more." else "One moment…") }

/** The words of [s], followed as they're said in [clip]. */
@Composable private fun Words(env: Env, s: Spoken, clip: Clip, big: Boolean, mark: IntRange? = null) =
    CompositionLocalProvider(LocalSaid provides Example(clip, remember(s, clip) { Real.segment(s, clip) })) { Scripts(s.line, env.settings, big = big, mark = mark) }

/** Ways to do one thing: hear each and say it, then do it in one's own words. An [act] also says who is talking to whom, and is then done twice, for two people. */
@Composable fun PhrasesScreen(env: Env, id: String, act: Boolean = false) {
    val page = if (act) ACTS else KEEP
    val s = env.store; val p = env.clips
    val set = (if (act) env.content.real.acts else env.content.real.talk).find { it.id == id }
    // Settled on opening, so that nothing changes under the learner as they go.
    val lines = remember(env.packs.loaded) { set?.let { Real.here(it, env.library.associateBy { c -> c.id }) }.orEmpty() }
    if (set == null || lines.isEmpty()) { Gone(env, page); return }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var heard by rememberSaveable(at) { mutableStateOf(false) }
    val now = lines.getOrNull(at)
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, at, 180)
    Page(page, env, (at + 1f) / (lines.size + 1), bottom = {
        if (now != null) Primary("Next", enabled = heard || p.failed) { p.stop(); env.speaker.stop(); at++ }
        else Primary("Done") { s.finish(if (act) "act:$id" else "keep:$id"); env.back() }
    }) {
        Text(env.gist(set.title), style = MaterialTheme.typography.titleLarge)
        if (now != null) key(at) {
            val (l, clip) = now; val from = l.before?.from ?: l.said.from
            Quiet(tr("%d of %d", at + 1, lines.size) + " · " + tr(clip.sub))
            if (act) Text(tr(l.who), style = MaterialTheme.typography.titleMedium)
            if (l.before != null) Quiet("You'll hear what was said just before, and then the phrase.")
            PlayBar(env, clip, from, l.said.to) { heard = true }
            if (!heard && !p.failed) TextButton({ heard = true }) { Text(tr("Skip ahead")) }
            else {
                l.before?.let { b -> Panel { Words(env, b, clip, big = false) } }
                Panel(color = MaterialTheme.colorScheme.primaryContainer) { Words(env, l.said, clip, big = true) }
                if (l.before != null) TextButton({ env.speaker.stop(); p.play(clip, l.said.from, l.said.to) }) { Text(tr("Just the phrase")) }
                Text(tr("Say it the way they did"), style = MaterialTheme.typography.titleMedium)
                SayIt(env, l.said.line, true)
            }
        } else {
            Text(env.gist(set.notice), style = MaterialTheme.typography.bodyLarge)
            Text(tr(if (act) "Now it's your turn. Say it to one of them, then to the other." else "Now somebody says this to you. What do you say?"), style = MaterialTheme.typography.titleMedium)
            Panel(color = MaterialTheme.colorScheme.primaryContainer) { Scripts(set.task, s.settings); Listen(env, set.task) }
            Quiet("Use one of the phrases, or your own way of putting it. Then hear yourself back.")
            SayIt(env, set.task, false)
            Text(tr("What they said"), style = MaterialTheme.typography.titleMedium)
            lines.forEach { (l, clip) -> Panel(onClick = { env.speaker.stop(); p.play(clip, l.said.from, l.said.to) }) { if (act) Quiet(l.who); Words(env, l.said, clip, big = false) } }
        }
    }
}

/** Lines with one form: heard one after another, then looked at, then the learner tells something that needs it. */
@Composable fun FormScreen(env: Env, id: String, open: (String) -> Unit) {
    val s = env.store; val p = env.clips
    val set = env.content.real.forms.find { it.id == id }
    val lines = remember(env.packs.loaded) { set?.let { Real.here(it, env.library.associateBy { c -> c.id }) }.orEmpty() }
    if (set == null || lines.isEmpty()) { Gone(env, TEN); return }
    /** How many have been heard. */
    var heard by rememberSaveable { mutableIntStateOf(0) }
    var shown by rememberSaveable { mutableStateOf(false) }
    var talking by rememberSaveable { mutableStateOf(false) }
    if (talking) { TellScreen(env, null, open, env.content.real.prompts.first { it.id == "form-$id" }); return }
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, shown, 300)
    val all = heard >= lines.size
    fun run(n: Int) { env.speaker.stop(); lines.getOrNull(n)?.let { (l, clip) -> p.play(clip, l.said.from, l.said.to) { heard = maxOf(heard, n + 1); run(n + 1) } } }
    Page(TEN, env, if (shown) 1f else heard / (lines.size + 1f), bottom = {
        when {
            shown -> Primary("Tell it yourself", Icons.Filled.Mic) { p.stop(); s.finish("form:$id"); talking = true }
            all -> Primary("Show me what they share") { p.stop(); shown = true }
            p.playing -> Primary("Stop", Icons.Filled.Stop) { p.stop() }
            else -> Primary(if (heard == 0) "Play them all" else "Go on", Icons.Filled.PlayArrow) { run(heard) }
        }
    }) {
        if (!shown) {
            Text(tr("Every line has one thing in common. Listen for it."), style = MaterialTheme.typography.titleLarge)
            Quiet(if (all) "What did they all do? Say it to yourself, then look." else "Each line appears once you've heard it.")
            if (p.failed) Quiet("This recording didn't play. Try again, or restart the app.")
            if (!all) { Text(tr("Line %d of %d", heard + 1, lines.size), style = MaterialTheme.typography.titleMedium); if (!p.playing || p.failed) TextButton({ p.stop(); heard++ }) { Text(tr("Skip ahead")) } }
        } else {
            Text(env.gist(set.title), style = MaterialTheme.typography.titleLarge)
            Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(env.gist(set.notice), style = MaterialTheme.typography.bodyLarge) }
            Frames.of(id)?.let { frame ->
                Text(tr("Hear the contrast"), style = MaterialTheme.typography.titleMedium)
                Quiet("Listen first, then pick what the sentence meant.")
                frame.contrasts.forEachIndexed { idx, item ->
                    val picks = remember(id, idx) {
                        val right = item.rightOption; val foil = item.foilOption
                        if ((id.hashCode() + idx) and 1 == 0) listOf(right, foil) else listOf(foil, right)
                    }
                    var chosen by rememberSaveable(id, idx) { mutableStateOf<String?>(null) }
                    Panel {
                        Listen(env, item.spoken)
                        Text(env.gist(item.prompt), style = MaterialTheme.typography.titleSmall)
                        picks.forEach { opt ->
                            val label = env.gist(opt)
                            Choice(chosen, label, env.gist(item.rightOption)) { chosen = label; s.snag(Snags.form(id, idx), opt == item.rightOption) }
                        }
                        if (chosen != null) Scripts(item.spoken, s.settings, big = false)
                    }
                }
            }
            Text(tr("Your turn"), style = MaterialTheme.typography.titleMedium)
            Panel { Scripts(env.you(set.task), s.settings, big = false) }
            Quiet("Tap a line to hear it again.")
        }
        val seen = lines.take(heard).let { if (shown) it else it.asReversed() }
        seen.forEach { (l, clip) -> key(l) { Panel(onClick = { env.speaker.stop(); p.play(clip, l.said.from, l.said.to) }) { Quiet((if (clip.roles.isEmpty()) who(clip) + " · " else "") + tr(clip.sub)); Words(env, l.said, clip, big = false, mark = if (shown) l.mark else null) } } }
    }
}

/** A moment, and the proverb people say in it. */
@Composable fun SayingsScreen(env: Env) {
    val s = env.store; val all = env.content.real.proverbs
    var at by rememberSaveable { mutableIntStateOf((s.day() % all.size).toInt()) }
    var shown by rememberSaveable(at) { mutableStateOf(false) }
    val x = all[at]
    CountTime(s, at)
    Page(SAYING, env, bottom = {
        if (!shown) Primary("What do people say?") { shown = true; if (env.speaker.available) env.speaker.say(x.line) }
        else Primary("Another moment") { env.speaker.stop(); s.finish("say:${x.id}"); s.finish("sayings"); at = (at + 1) % all.size }
    }) {
        Panel { Scripts(x.moment, s.settings); Listen(env, x.moment) }
        if (!shown) Text(tr("Do you know a proverb that fits? Say it, or say what you'd say."), style = MaterialTheme.typography.bodyLarge)
        else {
            Panel(color = MaterialTheme.colorScheme.primaryContainer) { Scripts(x.line, s.settings); Listen(env, x.line) }
            Text(env.gist(x.meaning), style = MaterialTheme.typography.bodyLarge)
            Text(tr("When did this happen to you? Tell it in two or three sentences, and end with the proverb."), style = MaterialTheme.typography.titleMedium)
            SayIt(env, x.line, false)
        }
        Quiet("Six of the proverbs come from Gregory M. Bruce's list at the University of Texas (CC BY 4.0). The rest are traditional sayings and couplets by poets long out of copyright. The moments and explanations are ours.")
    }
}

/** A two-person video moment: watch it, see what the listener does, then give the same small words back. YouTube is asked for nothing until the learner taps. */
@Composable fun ListeningScreen(env: Env, id: String) {
    val m = env.content.listening.find { it.id == id }
    var w by remember { mutableStateOf<Watching?>(null) }
    LaunchedEffect(Unit) { env.told = null }
    if (m == null) { Gone(env, KEEP); return }
    CountTime(env.store, w?.told?.playing, 600)
    Page(m.title, env, top = w?.let { { Player(env, it) } }, bottom = { Primary("Done") { env.store.finish("listen:$id"); env.back() } }) {
        Offer(env, m.video, m.from, w, clip = true) { w = Watching(m.video, m.from, m.to) }
        Text(tr("What the listener does"), style = MaterialTheme.typography.titleLarge)
        m.cues.forEach { c ->
            Panel {
                Text(tr(c.kind.label) + " · " + span(c.from, c.to), style = MaterialTheme.typography.labelLarge)
                if (w?.problem == null) w?.let { OutlinedButton({ it.play(c.from, c.to) }) { Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Play this moment")) } }
                Scripts(c.line, env.settings, big = false)
                Listen(env, c.line)
            }
        }
        Text(tr("Now you listen"), style = MaterialTheme.typography.titleLarge)
        Quiet("Say it back at the same moment they did, in the same small voice.")
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { Scripts(m.giveBack, env.settings); Listen(env, m.giveBack) }
        SayIt(env, m.giveBack, false)
    }
}
